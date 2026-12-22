package io.github.apical7280.dragonrespawn;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class DragonBreath {
    static final int COOLDOWN = 60;
    static final double RANGE = 12;
    static final float DAMAGE = 8F;

    static void spray(ServerPlayer player) {
        DragonState state = DragonState.get(player.server);
        long now = player.server.overworld().getGameTime();
        if (state.expiresAt(player.getUUID()) <= now) {
            player.displayClientMessage(Component.translatable("dragonrespawn.no_power"), true);
            return;
        }
        long remaining = state.nextBreath(player.getUUID()) - now;
        if (remaining > 0) {
            player.displayClientMessage(Component.translatable("dragonrespawn.breath_cooldown", (remaining + 19) / 20), true);
            return;
        }
        state.setNextBreath(player.getUUID(), now + COOLDOWN);

        ServerLevel level = player.serverLevel();
        Vec3 origin = player.getEyePosition();
        Vec3 forward = player.getLookAngle();
        Vec3 end = trace(player, origin, origin.add(forward.scale(RANGE))).getLocation();
        level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.PLAYERS, 0.8F, 1.3F);
        for (double d = 0.5; d <= origin.distanceTo(end); d += 0.5) {
            Vec3 p = origin.add(forward.scale(d));
            double spread = 0.04 + d * 0.055;
            level.sendParticles(ParticleTypes.DRAGON_BREATH, p.x, p.y, p.z, 6, spread, spread, spread, 0.01);
        }

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().expandTowards(forward.scale(RANGE)).inflate(3))) {
            if (target == player || !target.isAlive() || target.isSpectator() || player.isAlliedTo(target)) continue;
            if (target instanceof Player other && (!player.server.isPvpAllowed() || !player.canHarmPlayer(other))) continue;
            Vec3 center = target.getBoundingBox().getCenter();
            Vec3 offset = center.subtract(origin);
            double distance = forward.dot(offset);
            if (distance <= 0 || distance > RANGE) continue;
            double radius = 0.45 + distance * 0.20 + target.getBbWidth() * 0.5;
            if (offset.subtract(forward.scale(distance)).lengthSqr() > radius * radius) continue;
            if (trace(player, origin, center).getType() == HitResult.Type.MISS) {
                target.hurt(player.damageSources().indirectMagic(player, player), DAMAGE);
            }
        }
    }

    private static HitResult trace(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
    }
}
