package io.github.apical7280.dragonrespawn;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RebirthEggBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public RebirthEggBlock() {
        super(Properties.of().strength(2.0F, 9.0F).sound(SoundType.AMETHYST)
                .pushReaction(PushReaction.BLOCK).noOcclusion().lightLevel(state -> 7));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!(placer instanceof ServerPlayer player) || !player.isAlive() || !level.getBlockState(pos).is(this)) return;
        String name = stack.hasCustomHoverName() ? stack.getHoverName().getString(64) : "";
        DragonState.get(player.server).bind(player.getUUID(), GlobalPos.of(level.dimension(), pos.immutable()), name);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1F, 0.7F);
        player.displayClientMessage(Component.translatable(Respawns.isSafe(player.serverLevel(), pos)
                ? "dragonrespawn.bound" : "dragonrespawn.bound_unsafe", pos.toShortString()), true);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && level instanceof ServerLevel serverLevel) {
            DragonState.get(serverLevel.getServer()).remove(GlobalPos.of(level.dimension(), pos));
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + random.nextDouble(),
                pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0.06, 0);
    }

    @Override
    public void appendHoverText(ItemStack stack, BlockGetter level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("dragonrespawn.tooltip").withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.translatable("dragonrespawn.space").withStyle(ChatFormatting.GRAY));
    }
}
