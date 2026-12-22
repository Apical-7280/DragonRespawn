package io.github.apical7280.dragonrespawn;

import io.github.apical7280.dragonrespawn.client.DragonClient;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DragonRespawn.ID, value = Dist.CLIENT)
public final class ForgeDragonClient {
    @Mod.EventBusSubscriber(modid = DragonRespawn.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Keys {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(DragonClient.LAY);
            event.register(DragonClient.BREATHE);
        }
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        DragonClient.tooltip(event.getItemStack(), event.getToolTip());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) DragonClient.tick(ForgeDragonRespawn.CHANNEL::sendToServer);
    }

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        DragonClient.init(event.getScreen(), event::addListener, ForgeDragonRespawn.CHANNEL::sendToServer);
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Post event) {
        DragonClient.render(event.getScreen(), event.getGuiGraphics());
    }
}
