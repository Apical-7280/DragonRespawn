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
    // Absence means the player has never drunk dragon's breath.
    private final Map<UUID, Long> nextEgg = new HashMap<>();
    private final Set<UUID> dragons = new HashSet<>();
    // Short-lived combat cooldowns need only survive dimension changes and reconnects.
    private final Map<UUID, Long> nextBreath = new HashMap<>();

    static DragonState get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(DragonState::read, DragonState::new, DragonRespawn.ID);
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

    Long nextEgg(UUID player) {
        return nextEgg.get(player);
    }

    void setNextEgg(UUID player, long tick) {
        nextEgg.put(player, tick);
        setDirty();
    }

    boolean isDragon(UUID player) {
        return dragons.contains(player);
    }

    void setDragon(UUID player, boolean active) {
        if (active ? dragons.add(player) : dragons.remove(player)) setDirty();
        if (!active) nextBreath.remove(player);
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
        Set<UUID> ids = new HashSet<>(nextEgg.keySet());
        ids.addAll(dragons);
        for (UUID id : ids) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", id);
            if (nextEgg.containsKey(id)) entry.putLong("NextEgg", nextEgg.get(id));
            entry.putBoolean("Dragon", dragons.contains(id));
            players.add(entry);
        }
        tag.put("Players", players);
        return tag;
    }

    static DragonState read(CompoundTag tag) {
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
            if (entry.contains("NextEgg")) state.nextEgg.put(id, entry.getLong("NextEgg"));
            if (entry.getBoolean("Dragon")) state.dragons.add(id);
        }
        return state;
    }
}
