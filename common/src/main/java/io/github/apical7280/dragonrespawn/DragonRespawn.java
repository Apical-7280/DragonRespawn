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
    public static final ResourceLocation STAR_BREATH_ID = new ResourceLocation(ID, "star_dragon_breath");
    public static final StarDragonBreathItem STAR_BREATH = new StarDragonBreathItem();
    static final int POWER_TICKS = 10 * 60 * 20;

    private DragonRespawn() {}

    public static void drink(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        DragonState state = DragonState.get(player.server);
        int charges = state.addCharge(player.getUUID());
        player.sendSystemMessage(Component.translatable("dragonrespawn.charged", charges, Component.keybind(LAY_KEY)));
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
        if (!state.spendCharge(id)) {
            player.displayClientMessage(Component.translatable("dragonrespawn.locked"), true);
        } else {
            player.getInventory().placeItemBackInInventory(new ItemStack(EGG));
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.CHICKEN_EGG,
                    SoundSource.PLAYERS, 1F, 0.65F);
            player.displayClientMessage(Component.translatable("dragonrespawn.laid", state.charges(id)), true);
        }
    }

    public static void endPowers(ServerPlayer player) {
        DragonState state = DragonState.get(player.server);
        if (state.endDragon(player.getUUID()) && !player.isCreative() && !player.isSpectator()) {
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
    }

    public static void maintainFlight(ServerPlayer player) {
        if (!player.isAlive()) return;
        DragonState state = DragonState.get(player.server);
        long end = state.expiresAt(player.getUUID());
        if (end == 0) return;
        long left = end - player.server.overworld().getGameTime();
        if (left <= 0) {
            endPowers(player);
            player.displayClientMessage(Component.translatable("dragonrespawn.expired"), true);
            return;
        }
        if (left == 1200 || left == 200 || (left <= 100 && left % 20 == 0)) {
            player.displayClientMessage(Component.translatable("dragonrespawn.warning", left / 20), true);
        }
        if (!player.getAbilities().mayfly) {
            state.recordFlightGrant(player.getUUID());
            player.getAbilities().mayfly = true;
            player.onUpdateAbilities();
        }
    }
}
