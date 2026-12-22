package io.github.apical7280.dragonrespawn;

import java.util.List;
import java.util.function.Consumer;

import io.github.apical7280.dragonrespawn.Packets.Page;
import io.github.apical7280.dragonrespawn.Packets.Problem;
import io.github.apical7280.dragonrespawn.Packets.Request;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class Respawns {
    static void handle(ServerPlayer player, Request request, Consumer<Page> reply) {
        DragonState state = DragonState.get(player.server);
        List<DragonState.Egg> eggs = state.eggsOf(player.getUUID());
        Problem problem = Problem.NONE;
        if (request.action() == Packets.Action.HATCH) {
            // A client supplies only a placement ID. Never trust a client-provided destination.
            DragonState.Egg selected = eggs.stream().filter(e -> e.id().equals(request.egg())).findFirst().orElse(null);
            problem = selected == null ? Problem.MISSING : hatch(player, state, selected);
            if (problem == Problem.NONE) return;
            eggs = state.eggsOf(player.getUUID());
        }
        if (eggs.isEmpty()) {
            reply.accept(Page.empty(problem));
        } else {
            int index = Math.floorMod(request.index(), eggs.size());
            DragonState.Egg egg = eggs.get(index);
            reply.accept(new Page(index, eggs.size(), egg.id(), egg.location(), egg.name(), problem));
        }
    }

    static boolean isSafe(ServerLevel level, BlockPos pos) {
        if (!level.getWorldBorder().isWithinBounds(pos) || level.isOutsideBuildHeight(pos.above())
                || !level.isEmptyBlock(pos.above())) return false;
        BlockPos below = pos.below();
        BlockState floor = level.getBlockState(below);
        return floor.isFaceSturdy(level, below, Direction.UP) && !floor.is(Blocks.MAGMA_BLOCK)
                && !floor.is(Blocks.CACTUS) && floor.getFluidState().isEmpty();
    }

    private static Problem hatch(ServerPlayer dead, DragonState state, DragonState.Egg egg) {
        ServerLevel level = dead.server.getLevel(egg.location().dimension());
        if (level == null) return Problem.UNAVAILABLE;
        BlockPos pos = egg.location().pos();
        // Load only the chosen chunk, then verify the real block before spending it.
        if (!level.getBlockState(pos).is(DragonRespawn.EGG)) {
            state.remove(egg.location());
            return Problem.MISSING;
        }
        if (!isSafe(level, pos)) return Problem.UNSAFE;

        ResourceKey<Level> home = dead.getRespawnDimension();
        BlockPos bed = dead.getRespawnPosition();
        float angle = dead.getRespawnAngle();
        boolean forced = dead.isRespawnForced();
        var connection = dead.connection;
        try {
            // Let vanilla recreate the player directly in the target dimension without using an anchor charge.
            dead.setRespawnPosition(level.dimension(), pos, dead.getYRot(), true, false);
            if (!pos.equals(dead.getRespawnPosition()) || !level.dimension().equals(dead.getRespawnDimension())
                    || !dead.isRespawnForced()) return Problem.UNAVAILABLE;
            if (!level.removeBlock(pos, false)) return Problem.MISSING;
            connection.handleClientCommand(new ServerboundClientCommandPacket(
                    ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        } finally {
            connection.player.setRespawnPosition(home, bed, angle, forced, false);
        }
        ServerPlayer born = connection.player;
        if (born == dead || !born.isAlive() || born.level() != level || !born.blockPosition().equals(pos)) {
            if (level.isEmptyBlock(pos) && level.setBlockAndUpdate(pos, DragonRespawn.EGG.defaultBlockState())) {
                state.bind(egg.owner(), egg.location(), egg.name());
            }
            return Problem.UNAVAILABLE;
        }
        state.startDragon(born.getUUID(), born.server.overworld().getGameTime());
        DragonRespawn.maintainFlight(born);
        level.sendParticles(ParticleTypes.DRAGON_BREATH, born.getX(), born.getY() + 0.8, born.getZ(),
                80, 0.45, 0.65, 0.45, 0.03);
        level.playSound(null, pos, SoundEvents.ENDER_DRAGON_AMBIENT, SoundSource.PLAYERS, 0.7F, 1.4F);
        born.sendSystemMessage(Component.translatable("dragonrespawn.hatched",
                Component.keybind("key.jump"), Component.keybind(DragonRespawn.BREATH_KEY)));
        return Problem.NONE;
    }
}
