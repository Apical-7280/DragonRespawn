package io.github.apical7280.dragonrespawn.client;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import io.github.apical7280.dragonrespawn.DragonRespawn;
import io.github.apical7280.dragonrespawn.Packets.Action;
import io.github.apical7280.dragonrespawn.Packets.Page;
import io.github.apical7280.dragonrespawn.Packets.Problem;
import io.github.apical7280.dragonrespawn.Packets.Request;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

public final class DragonClient {
    private static final String CATEGORY = "key.categories.dragonrespawn";
    public static final KeyMapping LAY = new KeyMapping(DragonRespawn.LAY_KEY, GLFW.GLFW_KEY_G, CATEGORY);
    public static final KeyMapping BREATHE = new KeyMapping(DragonRespawn.BREATH_KEY, GLFW.GLFW_KEY_R, CATEGORY);
    private static EggMenu menu;

    public static void tooltip(ItemStack stack, List<Component> lines) {
        if (stack.is(Items.DRAGON_BREATH)) {
            lines.add(Component.translatable("dragonrespawn.ingredient").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(DragonRespawn.STAR_BREATH)) {
            lines.add(Component.translatable("dragonrespawn.drink", LAY.getTranslatedKeyMessage())
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    public static void tick(Consumer<Request> send) {
        Minecraft mc = Minecraft.getInstance();
        if (menu != null && menu.screen != mc.screen) menu = null;
        if (menu != null) menu.tick();
        boolean playing = mc.screen == null && mc.player != null && mc.player.isAlive();
        while (LAY.consumeClick()) if (playing) send.accept(Request.ability(Action.LAY));
        while (BREATHE.consumeClick()) if (playing) send.accept(Request.ability(Action.BREATHE));
    }

    public static void init(Screen screen, Consumer<Button> add, Consumer<Request> send) {
        Minecraft mc = Minecraft.getInstance();
        if (!(screen instanceof DeathScreen) || mc.level == null || mc.level.getLevelData().isHardcore()) return;
        menu = new EggMenu(screen, add, send);
        send.accept(new Request(Action.LIST, 0, null));
    }

    public static void receive(Page page) {
        if (menu != null && menu.screen == Minecraft.getInstance().screen) menu.receive(page);
    }

    public static void render(Screen screen, GuiGraphics graphics) {
        if (menu != null && menu.screen == screen) menu.draw(graphics);
    }

    private static final class EggMenu {
        final Screen screen;
        final Consumer<Request> send;
        final Button previous, hatch, next;
        final int y;
        Page page;
        int age;
        int pending;
        String destination;

        EggMenu(Screen screen, Consumer<Button> add, Consumer<Request> send) {
            this.screen = screen;
            this.send = send;
            int x = screen.width / 2 - 100;
            y = screen.height / 4 + 120;
            previous = button(add, x, 20, "<", () -> request(Action.LIST, -1));
            hatch = button(add, x + 24, 152, "", () -> request(Action.HATCH, 0));
            next = button(add, x + 180, 20, ">", () -> request(Action.LIST, 1));
            previous.setTooltip(Tooltip.create(Component.translatable("dragonrespawn.previous")));
            next.setTooltip(Tooltip.create(Component.translatable("dragonrespawn.next")));
        }

        Button button(Consumer<Button> add, int x, int width, String label, Runnable click) {
            Button button = Button.builder(Component.literal(label), b -> click.run())
                    .bounds(x, y, width, 20).build();
            button.visible = button.active = false;
            add.accept(button);
            return button;
        }

        void request(Action action, int offset) {
            if (pending > 0 || page == null || page.count() == 0) return;
            pending = 100;
            refresh();
            send.accept(new Request(action, page.index() + offset, page.egg()));
        }

        void tick() {
            age++;
            if (age == 20 || (pending > 0 && --pending == 0)) refresh();
        }

        void refresh() {
            boolean show = page != null && page.count() > 0;
            hatch.visible = show;
            previous.visible = next.visible = show && page.count() > 1;
            hatch.active = show && age >= 20 && pending == 0;
            previous.active = next.active = previous.visible && pending == 0;
        }

        void receive(Page update) {
            page = update;
            pending = 0;
            refresh();
            if (page.count() == 0) return;
            hatch.setMessage(Component.translatable("dragonrespawn.hatch", page.index() + 1, page.count())
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            ResourceLocation dim = page.location().dimension().location();
            Component world = switch (dim.toString()) {
                case "minecraft:overworld", "minecraft:the_nether", "minecraft:the_end" ->
                        Component.translatable("dragonrespawn." + dim.getPath());
                default -> Component.literal(dim.toString());
            };
            String position = world.getString() + "  " + page.location().pos().toShortString();
            String name = page.name().isBlank() ? "" : page.name() + " · ";
            var font = Minecraft.getInstance().font;
            int limit = screen.width - 28;
            destination = font.plainSubstrByWidth(name, Math.max(0, limit - font.width(position)))
                    + font.plainSubstrByWidth(position, limit, true);
            hatch.setTooltip(Tooltip.create(Component.literal(name + position).append("\n")
                    .append(Component.translatable("dragonrespawn.confirm"))));
        }

        void draw(GuiGraphics graphics) {
            if (page == null || (page.count() == 0 && page.problem() == Problem.NONE)) return;
            var font = Minecraft.getInstance().font;
            int center = screen.width / 2;
            int top = page.count() > 0 ? y + 22 : y;
            String error = page.problem() == Problem.NONE ? "" : Component.translatable(
                    "dragonrespawn.error." + page.problem().name().toLowerCase(Locale.ROOT)).getString();
            int width = Math.max(200, font.width(error) + 12);
            if (page.count() > 0) width = Math.max(width, font.width(destination) + 12);
            int height = (page.count() > 0 ? 13 : 0) + (error.isEmpty() ? 0 : 13);
            graphics.fill(center - width / 2, top, center + width / 2, top + height + 2, 0xDE160E20);
            if (page.count() > 0) {
                graphics.drawCenteredString(font, destination, center, top + 3, 0xF2CAFF);
                top += 13;
            }
            if (!error.isEmpty()) graphics.drawCenteredString(font, error, center, top + 3, 0xFF9999);
        }
    }
}
