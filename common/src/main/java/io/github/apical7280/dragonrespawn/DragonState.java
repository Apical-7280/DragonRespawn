package io.github.apical7280.dragonrespawn;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.saveddata.SavedData;

/** One index per save, including eggs in unloaded chunks and other dimensions. */
final class DragonState extends SavedData {
    record Egg(UUID id, UUID owner, GlobalPos location, String name) {}

    private final Map<GlobalPos, Egg> eggs = new LinkedHashMap<>();
    private final Map<UUID, Integer> charges = new HashMap<>();
    private final Map<UUID, Long> dragonUntil = new HashMap<>();
    private final Set<UUID> grantedFlight = new HashSet<>();
    // Short-lived combat cooldowns need only survive dimension changes and reconnects.
    private final Map<UUID, Long> nextBreath = new HashMap<>();

    static DragonState get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(tag -> read(tag, server.overworld().getGameTime()), DragonState::new, DragonRespawn.ID);
    }

    void bind(UUID owner, GlobalPos location, String name) {
        eggs.put(location, new Egg(UUID.randomUUID(), owner, location, name));
        setDirty();
    }

    void remove(GlobalPos location) {
        if (eggs.remove(location) != null) setDirty();
    }

    List<Egg> eggsOf(UUID owner) {
        return eggs.values().stream().filter(egg -> egg.owner().equals(owner)).toList();
    }

    int charges(UUID player) {
        return charges.getOrDefault(player, 0);
    }

    int addCharge(UUID player) {
        setDirty();
        return charges.merge(player, 1, Integer::sum);
    }

    boolean spendCharge(UUID player) {
        int count = charges(player);
        if (count <= 0) return false;
        if (count == 1) charges.remove(player);
        else charges.put(player, count - 1);
        setDirty();
        return true;
    }

    void startDragon(UUID player, long now) {
        dragonUntil.put(player, now + DragonRespawn.POWER_TICKS);
        setDirty();
    }

    long expiresAt(UUID player) {
        return dragonUntil.getOrDefault(player, 0L);
    }

    void recordFlightGrant(UUID player) {
        if (grantedFlight.add(player)) setDirty();
    }

    // Only remove flight if this mod supplied it.
    boolean endDragon(UUID player) {
        if (dragonUntil.remove(player) == null) return false;
        nextBreath.remove(player);
        setDirty();
        return grantedFlight.remove(player);
    }

    long nextBreath(UUID player) {
        return nextBreath.getOrDefault(player, 0L);
    }

    void setNextBreath(UUID player, long tick) {
        nextBreath.put(player, tick);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag placed = new ListTag();
        for (Egg egg : eggs.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", egg.id());
            entry.putUUID("Owner", egg.owner());
            entry.putString("Dimension", egg.location().dimension().location().toString());
            entry.putLong("Pos", egg.location().pos().asLong());
            entry.putString("Name", egg.name());
            placed.add(entry);
        }
        tag.put("Eggs", placed);

        ListTag players = new ListTag();
        Set<UUID> ids = new HashSet<>(charges.keySet());
        ids.addAll(dragonUntil.keySet());
        for (UUID id : ids) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", id);
            entry.putInt("Charges", charges(id));
            entry.putLong("DragonUntil", expiresAt(id));
            entry.putBoolean("GrantedFlight", grantedFlight.contains(id));
            players.add(entry);
        }
        tag.put("Players", players);
        return tag;
    }

    static DragonState read(CompoundTag tag, long now) {
        DragonState state = new DragonState();
        for (Tag element : tag.getList("Eggs", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            ResourceLocation dimension = ResourceLocation.tryParse(entry.getString("Dimension"));
            if (dimension == null || !entry.hasUUID("Id") || !entry.hasUUID("Owner")) continue;
            GlobalPos pos = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dimension),
                    BlockPos.of(entry.getLong("Pos")));
            state.eggs.put(pos, new Egg(entry.getUUID("Id"), entry.getUUID("Owner"), pos, entry.getString("Name")));
        }
        for (Tag element : tag.getList("Players", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            if (!entry.hasUUID("Player")) continue;
            UUID id = entry.getUUID("Player");
            // v1.0's unlimited unlock (NextEgg) never grants a free charge.
            int count = entry.getInt("Charges");
            if (count > 0) state.charges.put(id, count);
            if (entry.getBoolean("Dragon")) {
                state.startDragon(id, now);
                state.recordFlightGrant(id);
            } else if (entry.getLong("DragonUntil") > 0) {
                state.dragonUntil.put(id, entry.getLong("DragonUntil"));
                if (entry.getBoolean("GrantedFlight")) state.grantedFlight.add(id);
            }
        }
        return state;
    }
}
