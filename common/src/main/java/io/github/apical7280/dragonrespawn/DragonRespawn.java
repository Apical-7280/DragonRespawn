package io.github.apical7280.dragonrespawn;

import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

public final class DragonRespawn {
    public static final String ID = "dragonrespawn";
    public static final ResourceLocation EGG_ID = new ResourceLocation(ID, "rebirth_egg");
    public static final RebirthEggBlock EGG = new RebirthEggBlock();
    public static final String LAY_KEY = "key.dragonrespawn.lay";
    public static final String BREATH_KEY = "key.dragonrespawn.breathe";
    static final int EGG_COOLDOWN = 5 * 60 * 20;

    private DragonRespawn() {}

    public static void drink(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        DragonState state = DragonState.get(player.server);
        boolean first = state.nextEgg(player.getUUID()) == null;
        state.setNextEgg(player.getUUID(), 0);
        player.sendSystemMessage(Component.translatable(first ? "dragonrespawn.unlocked" : "dragonrespawn.refreshed",
                Component.keybind(LAY_KEY)));
        player.serverLevel().sendParticles(ParticleTypes.DRAGON_BREATH, player.getX(), player.getEyeY(),
                player.getZ(), 22, 0.3, 0.2, 0.3, 0.015);
    }

    /** The loader schedules all actions on the server thread. Reject packets from replaced player instances. */
    public static void handle(ServerPlayer player, Packets.Request request, Consumer<Packets.Page> reply) {
        if (player == null || player.hasDisconnected() || player.connection.player != player) return;
        if (player.isDeadOrDying()) {
            if (player.server.isHardcore() || player.isSpectator()) return;
            if (request.action() == Packets.Action.LIST || request.action() == Packets.Action.HATCH) {
                Respawns.handle(player, request, reply);
            }
            return;
        }
        if (!player.isAlive() || player.isSpectator()) return;
        switch (request.action()) {
            case LAY -> lay(player);
            case BREATHE -> DragonBreath.spray(player);
            default -> { }
        }
    }

    private static void lay(ServerPlayer player) {
        DragonState state = DragonState.get(player.server);
        UUID id = player.getUUID();
        Long ready = state.nextEgg(id);
        long now = player.server.overworld().getGameTime();
        if (ready == null) {
            player.displayClientMessage(Component.translatable("dragonrespawn.locked"), true);
        } else if (ready > now) {
            player.displayClientMessage(Component.translatable("dragonrespawn.egg_cooldown", (ready - now + 19) / 20), true);
        } else {
            state.setNextEgg(id, now + EGG_COOLDOWN);
            player.getInventory().placeItemBackInInventory(new ItemStack(EGG));
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.CHICKEN_EGG,
                    SoundSource.PLAYERS, 1F, 0.65F);
            player.displayClientMessage(Component.translatable("dragonrespawn.laid"), true);
        }
    }

    public static void onDeath(ServerPlayer player) {
        DragonState state = DragonState.get(player.server);
        if (!state.isDragon(player.getUUID())) return;
        state.setDragon(player.getUUID(), false);
        if (!player.isCreative() && !player.isSpectator()) {
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
    }

    // Vanilla resets abilities on game mode changes. Reapply only to the current dragon life.
    public static void maintainFlight(ServerPlayer player) {
        if (player.isAlive() && !player.getAbilities().mayfly && DragonState.get(player.server).isDragon(player.getUUID())) {
            player.getAbilities().mayfly = true;
            player.onUpdateAbilities();
        }
    }
}
