package io.github.apical7280.dragonrespawn;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

public final class FabricDragonRespawn implements ModInitializer {
    static final ResourceLocation ACTION = new ResourceLocation(DragonRespawn.ID, "action");
    static final ResourceLocation PAGE = new ResourceLocation(DragonRespawn.ID, "page");

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.ITEM, DragonRespawn.STAR_BREATH_ID, DragonRespawn.STAR_BREATH);
        Registry.register(BuiltInRegistries.BLOCK, DragonRespawn.EGG_ID, DragonRespawn.EGG);
        Registry.register(BuiltInRegistries.ITEM, DragonRespawn.EGG_ID,
                new BlockItem(DragonRespawn.EGG, new Item.Properties().stacksTo(16)));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) DragonRespawn.endPowers(player);
        });
        ServerTickEvents.END_SERVER_TICK.register(server ->
                server.getPlayerList().getPlayers().forEach(DragonRespawn::maintainFlight));
        ServerPlayNetworking.registerGlobalReceiver(ACTION, (server, player, handler, buf, sender) -> {
            Packets.Request request = Packets.Request.read(buf);
            server.execute(() -> DragonRespawn.handle(player, request, page -> {
                var out = PacketByteBufs.create();
                page.write(out);
                ServerPlayNetworking.send(player, PAGE, out);
            }));
        });
    }
}
