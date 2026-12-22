package io.github.apical7280.dragonrespawn.mixin;

import io.github.apical7280.dragonrespawn.DragonRespawn;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Vanilla registers dragon's breath as a plain Item. Keep its registry ID and brewing recipes.
@Mixin(Item.class)
abstract class DragonBreathItemMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void dragonrespawn$start(Level world, Player player, InteractionHand hand,
                                     CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if ((Object) this == Items.DRAGON_BREATH) {
            cir.setReturnValue(ItemUtils.startUsingInstantly(world, player, hand));
        }
    }

    @Inject(method = "getUseAnimation", at = @At("HEAD"), cancellable = true)
    private void dragonrespawn$action(ItemStack stack, CallbackInfoReturnable<UseAnim> cir) {
        if ((Object) this == Items.DRAGON_BREATH) cir.setReturnValue(UseAnim.DRINK);
    }

    @Inject(method = "getUseDuration", at = @At("HEAD"), cancellable = true)
    private void dragonrespawn$duration(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if ((Object) this == Items.DRAGON_BREATH) cir.setReturnValue(32);
    }

    @Inject(method = "finishUsingItem", at = @At("HEAD"), cancellable = true)
    private void dragonrespawn$finish(ItemStack stack, Level world, LivingEntity user,
                                      CallbackInfoReturnable<ItemStack> cir) {
        if ((Object) this != Items.DRAGON_BREATH || !(user instanceof Player player)) return;
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.awardStat(Stats.ITEM_USED.get(Items.DRAGON_BREATH));
            DragonRespawn.drink(serverPlayer);
        }
        cir.setReturnValue(player.isCreative() ? stack :
                ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
    }
}
