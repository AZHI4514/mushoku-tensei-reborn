package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.IceBlade;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Survival client with real key dispatch, server event observations and a save/reopen cycle. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class IceBladeCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.iceBlade.report"));
    private static final InputConstants.Key R = InputConstants.getKey("key.keyboard.r");
    private static final List<String> TRACE = new CopyOnWriteArrayList<>();
    private static final boolean FRAMES_ONLY = Boolean.getBoolean("mushoku.iceBlade.frames");
    private static final long MASTERED = ChantMastery.THRESHOLD;
    private static boolean started, settingUp, done, reopening;
    private static int ticks, phase, age, deathTicks, starts;
    private static volatile boolean ready, loggedOut, dropped;
    private static volatile String failure;
    private static String shot;
    private static BlockPos base;
    private static UUID owner, first, second;
    private static ItemStack original;
    private static int attacks;
    private static long activated = -1, stopped = -1;

    private IceBladeCheck() {}

    private static void require(boolean ok, String detail) {
        if (!ok) throw new AssertionError(detail);
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> {
            try {
                var player = server.getPlayerList().getPlayer(id);
                require(player != null, "player missing");
                action.accept(player);
            } catch (Throwable error) {
                failure = error.toString();
            }
        });
    }

    private static void setup(ServerPlayer p) {
        var level = p.serverLevel();
        base = p.blockPosition();
        owner = p.getUUID();
        level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 9);
        original = new ItemStack(Items.DIAMOND, 3);
        p.getInventory().setItem(0, original);
        p.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
        PlayerMana.setCap(p, 100);
        PlayerMana.fill(p);
        level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4),
                "mushoku spell learn @s water_ice_blade");
        require(Spell.ICE_BLADE.equals(PlayerSpells.current(p).selected()), "grant/initial slot");
        if (!FRAMES_ONLY) {
            first = target(p, .5);
            second = target(p, 2.5);
        }
        ready = true;
    }

    private static UUID target(ServerPlayer p, double x) {
        var mob = EntityType.VILLAGER.create(p.serverLevel());
        require(mob != null, "cannot create target");
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setAge(0);
        mob.moveTo(base.getX() + x, base.getY(), base.getZ() + 3, 0, 0);
        require(p.serverLevel().addFreshEntity(mob), "cannot spawn target");
        return mob.getUUID();
    }

    private static void intact(ServerPlayer p, int count) {
        var inv = p.getInventory();
        require(inv.getItem(0).is(Items.DIAMOND) && inv.getItem(0).getCount() == count
                && inv.countItem(Items.DIAMOND) == count && inv.countItem(Items.IRON_SWORD) == 1
                && inv.getItem(1).is(Items.IRON_SWORD) && inv.getItem(1).getDamageValue() == 0,
                "original inventory changed " + inv.items);
        for (int i = 2; i < inv.getContainerSize(); i++) require(inv.getItem(i).isEmpty(), "extra stack " + i);
    }

    private static List<ItemEntity> ground(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(12));
    }

    private static void active(ServerPlayer p, String name) {
        require(IceBladeCast.active(p) && p.getInventory().selected == 0, "no blade before " + name);
        intact(p, 3);
        TRACE.add("active before " + name + " t=" + p.serverLevel().getGameTime());
    }

    @SubscribeEvent public static void view(IceBladeView.Received event) {
        var v = event.view;
        if (!v.caster().equals(owner)) return;
        TRACE.add("view " + v.started() + ".." + v.stopped() + " slot=" + v.slot());
        if (v.stopped() < 0) {
            activated = v.started();
            stopped = -1;
            starts++;
        } else if (v.started() == activated) stopped = v.stopped();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void melee(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.getUUID().equals(owner)) return;
        attacks++;
        var id = attacks < 3 ? first : second;
        if (!e.isCanceled() || !IceBladeCast.active(p) || !(e.getTarget() instanceof Villager mob)
                || !mob.getUUID().equals(id) || mob.getHealth() != 14 || attacks > 3) {
            failure = "unexpected server hit #" + attacks + " " + e.getTarget();
        } else TRACE.add("server swing #" + attacks + " target=" + id + " hp=" + mob.getHealth()
                + " t=" + p.serverLevel().getGameTime());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void observeDrop(PlayerTickEvent.Post e) {
        if (dropped || !(e.getEntity() instanceof ServerPlayer p) || !p.getUUID().equals(owner)
                || p.getMainHandItem() != original || original.getCount() != 2) return;
        try {
            intact(p, 2);
            var items = ground(p);
            require(!IceBladeCast.active(p) && items.size() == 1 && items.getFirst().getItem().is(Items.DIAMOND)
                    && items.getFirst().getItem().getCount() == 1, "Q first tick active=" + IceBladeCast.active(p)
                    + " hand=" + original + " nearby=" + items);
            TRACE.add("Q first server post t=" + p.serverLevel().getGameTime() + " hand=2 ground=1 active=false");
            dropped = true;
        } catch (Throwable error) { failure = error.toString(); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.getUUID().equals(owner)) {
            loggedOut = true;
            if (IceBladeCast.active(p)) failure = "still active after logout";
        }
    }

    private static void pressR() { KeyMapping.set(R, true); KeyMapping.click(R); }
    private static void releaseR() { KeyMapping.set(R, false); }
    private static void click(Minecraft mc, UUID id) {
        require(mc.hitResult instanceof EntityHitResult hit && hit.getEntity().getUUID().equals(id),
                "crosshair missed " + id + " hit=" + mc.hitResult + " pos=" + mc.player.position()
                + " yaw=" + mc.player.getYRot() + " pitch=" + mc.player.getXRot());
        KeyMapping.click(mc.options.keyAttack.getKey());
        TRACE.add("attack key on " + id);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        if (done) return;
        var mc = Minecraft.getInstance();
        try {
            if (failure != null) throw new AssertionError(failure);
            require(++ticks < 2500, "timeout screen=" + mc.screen);
            if (mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
                if (!started) {
                    started = true;
                    var settings = new LevelSettings("IceBlade", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                            false, new GameRules(), WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("IceBlade", settings, new WorldOptions(9132026L, false, false),
                            a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                    .value().createWorldDimensions(), title);
                } else if (reopening && loggedOut) {
                    reopening = false;
                    mc.createWorldOpenFlows().openWorld("IceBlade", () -> mc.setScreen(title));
                }
                return;
            }
            if (mc.screen instanceof DeathScreen && phase == 7) {
                if (++deathTicks == 8) shot = "death";
                if (deathTicks == 30) {
                    mc.player.respawn();
                    next();
                }
                return;
            }
            if (mc.player == null || mc.level == null || mc.screen != null || mc.getOverlay() != null) return;
            mc.setWindowActive(true);
            if (!ready) {
                if (!settingUp && mc.player.onGround()) {
                    settingUp = true;
                    server(mc, IceBladeCheck::setup);
                }
                return;
            }
            if (phase == 0 && age == 0 && ClientMana.current().orElse(-1) != 100) return;
            age++;
            switch (phase) {
                case 0 -> meleeAndExpiry(mc);
                case 1 -> switchSlot(mc);
                case 2 -> drop(mc);
                case 3 -> dimension(mc);
                case 4 -> returnHome(mc);
                case 5 -> leave(mc);
                case 6 -> rejoin(mc);
                case 7 -> die(mc);
                case 8 -> respawn(mc);
                case 9 -> finish(mc, "PASS Ice Blade");
                default -> throw new AssertionError("unknown phase");
            }
        } catch (Throwable error) {
            finish(mc, "FAIL " + error);
        }
    }

    private static void meleeAndExpiry(Minecraft mc) {
        if (age == 25) pressR();
        if (age == 58) shot = "growing";
        if (age == 105) {
            shot = "chant";
            server(mc, p -> require(!IceBladeCast.active(p), "damage enabled before cast"));
        }
        if (age == 132) releaseR();
        if (age == 143) {
            require(starts == 1, "missing active view");
            server(mc, p -> {
                active(p, "melee");
                require(p.getData(PlayerMana.MANA) == 96, "full cast did not cost four mana");
                if (FRAMES_ONLY) return;
                var a = (Villager) p.serverLevel().getEntity(first);
                var b = (Villager) p.serverLevel().getEntity(second);
                require(a.getHealth() == 20 && b.getHealth() == 20, "wrong target health");
                TRACE.add("command grant, full R, mana 100->96, first=20 second=20");
            });
            shot = "active";
        }
        if (age == 155 && FRAMES_ONLY) KeyMapping.click(mc.options.keyAttack.getKey());
        if (!FRAMES_ONLY && (age == 155 || age == 177)) click(mc, first);
        if (age == 157) {
            require(mc.player.swinging, "no vanilla swing");
            shot = "swing";
        }
        if (!FRAMES_ONLY && age == 186) server(mc, p -> {
            require(attacks == 2, "expected two attacks, got " + attacks);
            p.connection.teleport(base.getX() + 2.5, base.getY(), base.getZ() + .5, 0, 9);
        });
        if (!FRAMES_ONLY && age == 204) click(mc, second);
        if (!FRAMES_ONLY && age == 217) server(mc, p -> {
            var a = (Villager) p.serverLevel().getEntity(first);
            var b = (Villager) p.serverLevel().getEntity(second);
            require(attacks == 3 && a.getHealth() == 14 && b.getHealth() == 14 && p.getMainHandItem() == original,
                    "three attacks failed");
            active(p, "expiry");
        });
        // Keep both targets out of the front camera's line of sight.
        if (!FRAMES_ONLY && age == 225) server(mc, p ->
                p.connection.teleport(base.getX() + 8.5, base.getY(), base.getZ() + .5, 0, 9));
        if (age == 230) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        if (age == 245) shot = "third";
        if (age == 250) KeyMapping.click(mc.options.keyAttack.getKey());
        if (age == 252) shot = "third-swing";
        if (age == 260) mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        if (stopped < 0) return;
        require(starts == 1 && stopped - activated == IceBlade.DURATION_TICKS, "wrong lifetime");
        long elapsed = mc.level.getGameTime() - stopped;
        if (elapsed >= 1 && elapsed < 5 && !TRACE.contains("captured shatter.png")) shot = "shatter";
        if (elapsed > 14) {
            server(mc, p -> {
                require(!IceBladeCast.active(p) && p.getMainHandItem() == original, "expiry");
                intact(p, 3);
                TRACE.add("expiry 240 ticks, original stack x3");
                p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                        new ChantMastery(MASTERED, MASTERED, MASTERED)));
                PlayerSpells.sync(p);
            });
            shot = "expired";
            if (FRAMES_ONLY) phase = 9;
            else next();
        }
    }

    private static void silent(Minecraft mc, String label) {
        if (age == 16) pressR();
        if (age == 24) releaseR();
        if (age == 30) server(mc, p -> active(p, label));
    }

    private static void switchSlot(Minecraft mc) {
        silent(mc, "slot");
        if (age == 38) KeyMapping.click(mc.options.keyHotbarSlots[1].getKey());
        if (age == 51) {
            require(stopped >= 0, "missing slot stop");
            server(mc, p -> {
                require(!IceBladeCast.active(p) && p.getInventory().selected == 1
                        && p.getInventory().getItem(0) == original, "slot switch failed");
                intact(p, 3);
                TRACE.add("slot 2, original stack x3 untouched, iron sword intact");
            });
            shot = "slot";
        }
        if (age == 58) {
            KeyMapping.click(mc.options.keyHotbarSlots[0].getKey());
            next();
        }
    }

    private static void drop(Minecraft mc) {
        silent(mc, "Q");
        if (age == 38) KeyMapping.click(mc.options.keyDrop.getKey());
        if (age == 48) {
            require(dropped && stopped >= 0 && mc.player.getMainHandItem().getCount() == 2, "Q not observed");
            shot = "drop";
        }
        if (age == 88) server(mc, p -> {
            var pos = ground(p).getFirst().position();
            p.connection.teleport(pos.x, pos.y, pos.z, 0, 9);
        });
        if (age == 111) {
            server(mc, p -> {
                intact(p, 3);
                require(!IceBladeCast.active(p) && ground(p).isEmpty(), "pickup revived blade or left duplicates");
                TRACE.add("vanilla pickup back to 3, active=false");
            });
            next();
        }
    }

    private static void dimension(Minecraft mc) {
        silent(mc, "dimension");
        if (age == 38) {
            server(mc, p -> p.teleportTo(p.serverLevel().getServer().getLevel(Level.NETHER), .5, 129, .5, 0, 0));
            next();
        }
    }

    private static void returnHome(Minecraft mc) {
        if (mc.level.dimension() != Level.NETHER || age < 40) return;
        server(mc, p -> {
            require(p.level().dimension() == Level.NETHER && !IceBladeCast.active(p), "dimension cleanup");
            intact(p, 3);
            TRACE.add("Nether, active=false, stack x3");
            p.teleportTo(p.serverLevel().getServer().overworld(), base.getX() + .5, base.getY(), base.getZ() + .5, 0, 9);
        });
        shot = "nether";
        next();
    }

    private static void leave(Minecraft mc) {
        if (mc.level.dimension() != Level.OVERWORLD) { age = 0; return; }
        silent(mc, "logout");
        if (age == 36) shot = "before-logout";
        if (age == 45) {
            require(stopped < 0, "blade already gone before logout");
            next();
            reopening = true;
            mc.level.disconnect();
            mc.disconnect();
            mc.setScreen(new TitleScreen());
        }
    }

    private static void rejoin(Minecraft mc) {
        if (reopening || age < 30) return;
        require(loggedOut && mc.player.getUUID().equals(owner), "wrong player on rejoin");
        server(mc, p -> {
            intact(p, 3);
            require(!IceBladeCast.active(p) && ground(p).isEmpty(), "relog inherited blade or duplicates");
            TRACE.add("same UUID rejoined, active=false, x3, no drops");
        });
        shot = "rejoin";
        next();
    }

    private static void die(Minecraft mc) {
        silent(mc, "death");
        if (age == 38) server(mc, p -> {
            require(!p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY), "keepInventory enabled");
            p.kill();
            require(p.isDeadOrDying() && !IceBladeCast.active(p), "death did not end blade");
            checkDrops(p);
            TRACE.add("survival death, x3 and iron sword on ground");
        });
    }

    private static void checkDrops(ServerPlayer p) {
        var items = ground(p);
        require(items.size() == 2 && p.getInventory().isEmpty()
                && items.stream().anyMatch(i -> i.getItem().is(Items.DIAMOND) && i.getItem().getCount() == 3)
                && items.stream().anyMatch(i -> i.getItem().is(Items.IRON_SWORD) && i.getItem().getCount() == 1),
                "wrong death drops: " + items);
    }

    private static void respawn(Minecraft mc) {
        if (age == 20) {
            server(mc, p -> {
                require(p.isAlive() && !IceBladeCast.active(p), "respawn inherited blade");
                var items = p.serverLevel().getEntitiesOfClass(ItemEntity.class,
                        new net.minecraft.world.phys.AABB(base).inflate(12));
                int diamonds = p.getInventory().countItem(Items.DIAMOND);
                int swords = p.getInventory().countItem(Items.IRON_SWORD);
                for (var i : items) {
                    if (i.getItem().is(Items.DIAMOND)) diamonds += i.getItem().getCount();
                    else if (i.getItem().is(Items.IRON_SWORD)) swords += i.getItem().getCount();
                    else throw new AssertionError("unexpected drop");
                }
                require(diamonds == 3 && swords == 1, "respawn conservation");
                TRACE.add("respawn active=false, total diamonds=3 swords=1");
            });
            shot = "respawn";
        }
        if (age == 35) next();
    }

    private static void next() { phase++; age = 0; }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (done || shot == null) return;
        try (var image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling(shot + ".png"));
        }
        TRACE.add("captured " + shot + ".png");
        shot = null;
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        releaseR();
        Files.writeString(REPORT, result + " phase=" + phase + " age=" + age + "\n" + String.join("\n", TRACE));
        mc.stop();
    }
}
