package io.github.apical7280.dragonrespawn;

import io.github.apical7280.dragonrespawn.client.DragonClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.screens.DeathScreen;

public final class FabricDragonClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyBindingHelper.registerKeyBinding(DragonClient.LAY);
        KeyBindingHelper.registerKeyBinding(DragonClient.BREATHE);
        ItemTooltipCallback.EVENT.register((stack, context, lines) -> DragonClient.tooltip(stack, lines));
        ClientTickEvents.END_CLIENT_TICK.register(client -> DragonClient.tick(FabricDragonClient::send));
        ClientPlayNetworking.registerGlobalReceiver(FabricDragonRespawn.PAGE, (client, handler, buf, sender) -> {
            Packets.Page page = Packets.Page.read(buf);
            client.execute(() -> DragonClient.receive(page));
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof DeathScreen && ClientPlayNetworking.canSend(FabricDragonRespawn.ACTION)) {
                DragonClient.init(screen, Screens.getButtons(screen)::add, FabricDragonClient::send);
                ScreenEvents.afterRender(screen).register((current, graphics, x, y, delta) ->
                        DragonClient.render(current, graphics));
            }
        });
    }

    private static void send(Packets.Request request) {
        if (!ClientPlayNetworking.canSend(FabricDragonRespawn.ACTION)) return;
        var buf = PacketByteBufs.create();
        request.write(buf);
        ClientPlayNetworking.send(FabricDragonRespawn.ACTION, buf);
    }
}
