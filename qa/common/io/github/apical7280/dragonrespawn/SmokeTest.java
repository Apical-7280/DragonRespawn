package io.github.apical7280.dragonrespawn;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import io.github.apical7280.dragonrespawn.client.DragonClient;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Opt-in integration run only. Drives a real integrated server and client in a fresh flat world. */
public final class SmokeTest {
    private static final BlockPos HOME = new BlockPos(0, 72, 0);
    private static final BlockPos A = HOME.east(3);
    private static final BlockPos B = HOME.west(3);
    private static int step, age, ticks;
    private static boolean stopped;
    private static CompletableFuture<?> work;
    private static Cow target;
    private static Cow behindWall;

    public static void tick(Minecraft mc) {
        if (stopped) return;
        try {
            if (++ticks > 4500) throw new AssertionError("Timeout at " + step + " screen=" + mc.screen);
            if (work != null && !work.isDone()) return;
            if (work != null) work.join();
            age++;
            if (step == 12 && age <= 4) mc.options.keyJump.setDown(age == 1 || age == 3);
            if (age < 6) return;
            if (!advance(mc)) return;
            System.out.println("DRAGON QA step " + step + " complete");
            step++;
            age = 0;
        } catch (Throwable error) {
            stopped = true;
            error.printStackTrace();
            System.err.println("DRAGON QA FAILED at step " + step);
            mc.stop();
        }
    }

    private static boolean advance(Minecraft mc) {
        switch (step) {
            case 0 -> {
                if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return false;
                mc.options.pauseOnLostFocus = false;
                mc.options.renderDistance().set(3);
                mc.options.simulationDistance().set(5);
                LevelSettings settings = new LevelSettings("Dragon QA", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                        true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("dragon-qa-" + UUID.randomUUID(), settings,
                        new WorldOptions(7280L, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                                .getOrThrow(WorldPresets.FLAT).createWorldDimensions());
            }
            case 1 -> {
                if (!playing(mc)) return false;
                server(mc, player -> {
                    ServerLevel world = player.serverLevel();
                    for (BlockPos floor : BlockPos.betweenClosed(HOME.offset(-6, -1, -3), HOME.offset(6, -1, 14))) {
                        world.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
                    }
                    player.teleportTo(world, 0.5, HOME.getY(), 0.5, 0, 0);
                    player.setRespawnPosition(Level.OVERWORLD, HOME, 17F, true, false);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DRAGON_BREATH, 2));
                    check(player.getMainHandItem().getUseAnimation() == UseAnim.DRINK, "drink animation");
                    check(player.getMainHandItem().getUseDuration() == 32, "drink duration");
                    player.getMainHandItem().finishUsingItem(world, player);
                });
            }
            case 2 -> {
                if (age < 50 || !playing(mc)) return false;
                server(mc, player -> {
                    check(player.getInventory().countItem(Items.GLASS_BOTTLE) == 1, "bottle returned");
                    check(player.getInventory().countItem(Items.DRAGON_BREATH) == 1, "one bottle consumed");
                    check(state(player).nextEgg(player.getUUID()) != null, "permanent unlock");
                });
                KeyMapping.click(DragonClient.LAY.getDefaultKey());
                KeyMapping.click(DragonClient.LAY.getDefaultKey());
            }
            case 3 -> {
                server(mc, player -> {
                    check(player.getInventory().countItem(DragonRespawn.EGG.asItem()) == 1, "lay cooldown");
                    check(player.getMainHandItem().is(Items.DRAGON_BREATH), "second bottle in hand");
                });
                mc.options.keyUse.setDown(true);
                KeyMapping.click(mc.options.keyUse.getDefaultKey());
            }
            case 4 -> {
                if (age < 42) return false;
                mc.options.keyUse.setDown(false);
                KeyMapping.click(DragonClient.LAY.getDefaultKey());
            }
            case 5 -> {
                mc.player.getInventory().selected = mc.player.getInventory().findSlotMatchingItem(new ItemStack(DragonRespawn.EGG));
                server(mc, player -> {
                    check(player.getInventory().countItem(DragonRespawn.EGG.asItem()) == 2, "refresh by drinking");
                    int slot = player.getInventory().findSlotMatchingItem(new ItemStack(DragonRespawn.EGG));
                    player.getInventory().selected = slot;
                    place(player, A);
                    check(state(player).eggsOf(player.getUUID()).size() == 1, "egg A bound");
                    ServerLevel nether = player.server.getLevel(Level.NETHER);
                    for (BlockPos pos : BlockPos.betweenClosed(B.offset(-2, -1, -2), B.offset(5, 3, 2))) {
                        nether.setBlockAndUpdate(pos, (pos.getY() < B.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState());
                    }
                    player.teleportTo(nether, B.getX() + 2.5, B.getY(), B.getZ() + 0.5, 0, 0);
                });
            }
            case 6 -> {
                if (!playing(mc) || mc.level.dimension() != Level.NETHER) return false;
                server(mc, player -> {
                    player.getMainHandItem().setHoverName(Component.literal("Nether"));
                    place(player, B);
                    check(state(player).eggsOf(player.getUUID()).size() == 2, "egg B bound");
                    check(state(player).eggsOf(UUID.randomUUID()).isEmpty(), "ownership");
                    // Replacing a block must invalidate its old ID, even at identical coordinates.
                    var old = state(player).eggsOf(player.getUUID()).get(1);
                    player.serverLevel().removeBlock(B, false);
                    check(state(player).eggsOf(player.getUUID()).size() == 1, "broken egg unbound");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DragonRespawn.EGG));
                    player.getMainHandItem().setHoverName(Component.literal("Nether"));
                    place(player, B);
                    check(!old.id().equals(state(player).eggsOf(player.getUUID()).get(1).id()), "new placement ID");
                    player.kill();
                    var stale = new Packets.Request(Packets.Action.HATCH, 1, old.id());
                    DragonRespawn.handle(player, stale, page -> check(page.problem() == Packets.Problem.MISSING,
                            "stale placement rejected"));
                    check(player.isDeadOrDying(), "cannot hatch stale egg");
                    player.serverLevel().setBlockAndUpdate(B.above(), Blocks.STONE.defaultBlockState());
                });
            }
            case 7 -> {
                if (!ready(mc, "dragonrespawn.hatch") || age < 36) return false;
                capture(mc, "death");
                button(mc, ">").onPress();
            }
            case 8 -> {
                if (!ready(mc, "dragonrespawn.hatch")) return false;
                check(button(mc, "dragonrespawn.hatch").getMessage().getString().contains("2/2"), "next egg");
                button(mc, "dragonrespawn.hatch").onPress();
            }
            case 9 -> {
                if (age < 15 || !ready(mc, "dragonrespawn.hatch")) return false;
                capture(mc, "unsafe");
                server(mc, player -> {
                    check(player.isDeadOrDying(), "blocked egg rejected");
                    check(state(player).eggsOf(player.getUUID()).size() == 2, "blocked egg retained");
                    player.serverLevel().removeBlock(B.above(), false);
                });
                button(mc, "<").onPress();
            }
            case 10 -> {
                if (!ready(mc, "dragonrespawn.hatch")) return false;
                button(mc, "dragonrespawn.hatch").onPress();
            }
            case 11 -> {
                if (!playing(mc) || mc.level.dimension() != Level.OVERWORLD || age < 20) return false;
                check(mc.player.getAbilities().mayfly, "client flight");
                server(mc, player -> {
                    verifyDragon(player, A, 1);
                    check(!player.serverLevel().getBlockState(A).is(DragonRespawn.EGG), "egg A consumed");
                    check(player.server.getLevel(Level.NETHER).getBlockState(B).is(DragonRespawn.EGG), "egg B remains");
                    player.teleportTo(player.serverLevel(), A.getX() + 0.5, A.getY(), 0.5, 0, 0);
                    target = cow(player, 4.5);
                    behindWall = cow(player, 9.5);
                    for (int y = 0; y < 3; y++) player.serverLevel().setBlockAndUpdate(A.south(7).above(y),
                            Blocks.STONE.defaultBlockState());
                });
            }
            case 12 -> {
                // The upward speed at take-off depends on frame timing. Aim between both targets
                // so that a miss on the second cow tests the wall, not the pitch of the cone.
                if (age == 6) {
                    double height = mc.player.getEyeY() - (A.getY() + 0.7);
                    mc.player.setXRot((float) Math.toDegrees(Math.atan2(height, 6.0)));
                }
                if (age < 11) return false;
                check(mc.player.getAbilities().flying, "double jump toggles flight");
                KeyMapping.click(DragonClient.BREATHE.getDefaultKey());
            }
            case 13 -> {
                capture(mc, "breath");
                server(mc, player -> {
                    check(target.getHealth() < target.getMaxHealth(), "breath damage");
                    check(behindWall.getHealth() == behindWall.getMaxHealth(), "wall blocks breath");
                    check(state(player).nextBreath(player.getUUID()) > player.server.overworld().getGameTime(), "cooldown");
                    player.kill();
                    check(!state(player).isDragon(player.getUUID()), "death resets dragon life");
                });
            }
            case 14 -> {
                if (!ready(mc, "dragonrespawn.hatch") || !ready(mc, "deathScreen.respawn")) return false;
                button(mc, "deathScreen.respawn").onPress();
            }
            case 15 -> {
                if (!playing(mc) || age < 20) return false;
                check(!mc.player.getAbilities().mayfly, "ordinary respawn with spare egg");
                server(mc, player -> {
                    check(state(player).eggsOf(player.getUUID()).size() == 1, "spare egg retained");
                    DragonBreath.spray(player);
                    check(state(player).nextBreath(player.getUUID()) == 0, "ordinary life has no breath");
                    player.kill();
                });
            }
            case 16 -> {
                if (!ready(mc, "dragonrespawn.hatch")) return false;
                button(mc, "dragonrespawn.hatch").onPress();
            }
            case 17 -> {
                if (!playing(mc) || mc.level.dimension() != Level.NETHER || age < 20) return false;
                server(mc, player -> {
                    verifyDragon(player, B, 0);
                    player.kill();
                });
            }
            case 18 -> {
                if (!ready(mc, "deathScreen.respawn")) return false;
                check(button(mc, "dragonrespawn.hatch") == null, "no remaining egg");
                button(mc, "deathScreen.respawn").onPress();
            }
            case 19 -> {
                if (!playing(mc) || age < 20) return false;
                check(!mc.player.getAbilities().mayfly, "client flight cleared");
                server(mc, player -> {
                    check(!player.getAbilities().mayfly && !state(player).isDragon(player.getUUID()), "ordinary life");
                    check(player.blockPosition().equals(HOME), "normal spawn preserved");
                    check(state(player).nextEgg(player.getUUID()) != null, "unlock survives deaths");
                });
            }
            case 20 -> {
                try {
                    java.nio.file.Files.writeString(mc.gameDirectory.toPath().resolve("qa.passed"), "DRAGON QA PASSED");
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
                System.out.println("DRAGON QA PASSED");
                stopped = true;
                mc.stop();
            }
            default -> throw new AssertionError("unexpected step");
        }
        return true;
    }

    private static Cow cow(ServerPlayer player, double z) {
        Cow cow = new Cow(EntityType.COW, player.level());
        cow.setNoAi(true);
        cow.moveTo(player.getX(), player.getY(), z);
        player.serverLevel().addFreshEntity(cow);
        return cow;
    }

    private static void verifyDragon(ServerPlayer player, BlockPos pos, int remaining) {
        check(player.blockPosition().equals(pos), "spawned at " + pos);
        check(player.getAbilities().mayfly && !player.isCreative(), "survival flight");
        check(player.getRespawnPosition().equals(HOME) && player.getRespawnDimension() == Level.OVERWORLD, "home retained");
        DragonState restored = DragonState.read(state(player).save(new CompoundTag()));
        check(restored.isDragon(player.getUUID()), "dragon life persisted");
        check(restored.eggsOf(player.getUUID()).size() == remaining, "one egg spent");
    }

    private static DragonState state(ServerPlayer player) {
        return DragonState.get(player.server);
    }

    private static void place(ServerPlayer player, BlockPos pos) {
        ItemStack stack = player.getMainHandItem();
        check(stack.is(DragonRespawn.EGG.asItem()), "holding egg " + stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
        BlockPlaceContext context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit);
        check(((BlockItem) stack.getItem()).place(context).consumesAction(), "place " + pos);
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        work = server.submit(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
    }

    private static void capture(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), message -> {});
    }

    private static boolean playing(Minecraft mc) {
        return mc.screen == null && mc.player != null && mc.player.isAlive() && mc.getSingleplayerServer() != null;
    }

    private static boolean ready(Minecraft mc, String key) {
        Button button = button(mc, key);
        return button != null && button.active;
    }

    private static Button button(Minecraft mc, String key) {
        if (!(mc.screen instanceof DeathScreen)) return null;
        for (var child : mc.screen.children()) {
            if (!(child instanceof Button b) || !b.visible) continue;
            if (b.getMessage().getContents() instanceof TranslatableContents t && key.equals(t.getKey())) return b;
            if (key.equals(b.getMessage().getString())) return b;
        }
        return null;
    }

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }
}
