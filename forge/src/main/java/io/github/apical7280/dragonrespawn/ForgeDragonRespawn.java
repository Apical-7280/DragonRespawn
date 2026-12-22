package io.github.apical7280.dragonrespawn;

import io.github.apical7280.dragonrespawn.client.DragonClient;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.RegisterEvent;

@Mod(DragonRespawn.ID)
public final class ForgeDragonRespawn {
    private static final String PROTOCOL = "1";
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(DragonRespawn.ID, "network"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public ForgeDragonRespawn() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::register);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onDeath);
        MinecraftForge.EVENT_BUS.addListener(this::onTick);
        CHANNEL.messageBuilder(Packets.Request.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Packets.Request::write).decoder(Packets.Request::read)
                .consumerMainThread((request, context) -> {
                    ServerPlayer player = context.get().getSender();
                    DragonRespawn.handle(player, request, page ->
                            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), page));
                }).add();
        CHANNEL.messageBuilder(Packets.Page.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Packets.Page::write).decoder(Packets.Page::read)
                .consumerMainThread((page, context) -> DragonClient.receive(page)).add();
    }

    private void register(RegisterEvent event) {
        event.register(Registries.ITEM, DragonRespawn.STAR_BREATH_ID, () -> DragonRespawn.STAR_BREATH);
        event.register(Registries.BLOCK, DragonRespawn.EGG_ID, () -> DragonRespawn.EGG);
        event.register(Registries.ITEM, DragonRespawn.EGG_ID,
                () -> new BlockItem(DragonRespawn.EGG, new Item.Properties().stacksTo(16)));
    }

    private void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) DragonRespawn.endPowers(player);
    }

    private void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            DragonRespawn.maintainFlight(player);
        }
    }
}
