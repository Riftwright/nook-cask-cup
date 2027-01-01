package dev.nookcask.gametest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;

import dev.nookcask.NookCask;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.registries.BaseMappedRegistry;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * The add-on's headless tests: {@code .\tools\gradle.ps1 runGameTestServer} runs them all and fails the build if one
 * fails. Classes by theme, each registering its own; the arena (data/nookcask/structure/arena.nbt, Nookworks') is 7
 * wide, 10 high and 7 deep, a stone floor at y 0. {@code -PonlyTests=prefix_} runs only the tests named so.
 */
public final class DrinkGameTests {
    private static final Map<String, Integer> TIMEOUTS = new HashMap<>();
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, NookCask.MODID);

    static {
        LiquidTests.register();
        VesselTests.register();
        DrinkingPoseTests.register();
        CheersPoseTests.register();
        CheersTests.register();
        TreatTests.register();
        AssetTests.register();
        SoundTests.register();
        MachineTests.register();
        LineTests.register();
        KilnTests.register();
        StoveTests.register();
        BottlingTests.register();
        DriveTests.register();
        SnagTests.register();
        CropTests.register();
        BarTests.register();
        CafeTests.register();
        RecipeTests.register();
        RecipeViewTests.register();
        PathTests.register();
        ScreenTests.register();
        HandTests.register();
        KitchenTests.register();
        MixedTests.register();
        SaucerTests.register();
        NewcomerTests.register();
        RandomHandsTests.register();
        CrashTests.register();
        TrustTests.register();
        ServerPlayTests.register();
        CostTests.register();
        NeighbourTests.register();
        UpkeepTests.register();
        LooksTests.register();
        ShaderTests.register();
        SteamTests.register();
        CarryTests.register();
        TagTests.register();
    }

    private DrinkGameTests() {}

    public static void register(IEventBus modEventBus) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        FUNCTIONS.register(modEventBus);
        modEventBus.addListener(DrinkGameTests::onRegisterTests);
    }

    static void test(String name, Consumer<GameTestHelper> body) {
        FUNCTIONS.register(name, () -> helper -> {
            noon(helper.getLevel());
            body.accept(helper);
        });
    }

    /**
     * Each test begins at noon. The clock runs on from dawn while the first of them wait for their chunks, and on a busy computer it
     * was night before they began: the wandering trader was at their potion, and not at the toast (2027-01-01).
     */
    private static void noon(ServerLevel level) {
        level.dimensionTypeRegistration().value().defaultClock().ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, 6000));
    }

    static void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        TIMEOUTS.put(name, maxTicks);
        test(name, body);
    }

    private static void onRegisterTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(NookCask.id("default"));
        String only = System.getProperty("nookcask.onlyTests", "");
        List<String> prefixes = only.isBlank() ? List.of() : List.of(only.split(","));
        FUNCTIONS.getEntries().forEach(fn -> {
            ResourceKey<Consumer<GameTestHelper>> key = fn.key();
            String name = key.identifier().getPath();
            if (!prefixes.isEmpty() && prefixes.stream().noneMatch(name::startsWith)) {
                return;
            }
            event.registerTest(key.identifier(), new FunctionGameTestInstance(key,
                    new TestData<>(env, NookCask.id("arena"), TIMEOUTS.getOrDefault(name, 100), 0, true)));
        });
    }

    /**
     * A player in the level as a joining player is, with nobody behind the connection: the screens it opens open on the
     * server alone (a mod's screen is refused to a client that never said it knows it), and each line it is shown over its
     * hotbar goes into {@link #said}.
     */
    static final class Guest extends ServerPlayer {
        final List<Component> said;
        private int opened;

        private Guest(MinecraftServer server, net.minecraft.server.level.ServerLevel level, CommonListenerCookie cookie, List<Component> said) {
            super(server, level, cookie.gameProfile(), cookie.clientInformation());
            this.said = said;
        }

        @Override
        public void sendOverlayMessage(Component message) {
            this.said.add(message);
            super.sendOverlayMessage(message);
        }

        @Override
        public java.util.OptionalInt openMenu(net.minecraft.world.@org.jspecify.annotations.Nullable MenuProvider provider) {
            if (provider == null) {
                return java.util.OptionalInt.empty();
            }
            if (this.containerMenu != this.inventoryMenu) {
                this.doCloseContainer();
            }
            var menu = provider.createMenu(++this.opened, this.getInventory(), this);
            if (menu == null) {
                return java.util.OptionalInt.empty();
            }
            this.containerMenu = menu;
            return java.util.OptionalInt.of(this.opened);
        }
    }

    private static Guest guest(GameTestHelper helper, GameType mode, List<Component> said) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        Guest player = new Guest(server, helper.getLevel(), cookie, said);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(mode);
        faceSouth(player);
        afterTest(helper, () -> {
            if (server.getPlayerList().getPlayer(player.getUUID()) == player) {
                server.getPlayerList().remove(player);
            }
        });
        return player;
    }

    /** A player in creative until told otherwise, taken out of the level when the test ends, passed or failed. */
    static Guest serverPlayer(GameTestHelper helper) {
        return guest(helper, GameType.CREATIVE, new java.util.ArrayList<>());
    }

    /** A player in survival, putting each line it is shown over its hotbar into {@code said}; taken out as the other. */
    static Guest survivalPlayer(GameTestHelper helper, List<Component> said) {
        return guest(helper, GameType.SURVIVAL, said);
    }

    /**
     * Turns a new test player south, head and all, as Nookworks' own test players are. 26.4 turns a new living thing any
     * way round (26.3 at most 6 degrees), and a test aims its player with snapTo, which leaves the head - and the view,
     * which follows the head - where it was.
     */
    static void faceSouth(ServerPlayer player) {
        player.setYRot(0.0F);
        player.setYBodyRot(0.0F);
        player.setYHeadRot(0.0F);
        player.yHeadRotO = 0.0F;
        player.setOldPosAndRot();
    }

    /** Runs {@code undo} when the test ends, passed or failed. */
    static void afterTest(GameTestHelper helper, Runnable undo) {
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {}

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                undo.run();
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                undo.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {}
        });
    }

    static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            throw helper.assertionException(Component.literal(message));
        }
    }

    /** Runs {@code body} with {@code entry} for {@code of} in {@code map}, as a datapack would have it: all within this moment, so that no other test sees it. */
    @SuppressWarnings("unchecked")
    static <T, A> void withEntry(Registry<T> registry, DataMapType<T, A> map, T of, A entry, Runnable body) {
        var maps = ((BaseMappedRegistry<T>) registry).getDataMaps();
        var was = (Map<ResourceKey<T>, A>) maps.get(map);
        Map<ResourceKey<T>, A> with = new HashMap<>(was);
        with.put(registry.getResourceKey(of).orElseThrow(), entry);
        maps.put(map, with);
        try {
            body.run();
        } finally {
            maps.put(map, was);
        }
    }

    /**
     * What a look from {@code eye} towards {@code target} lands on, as a client finds it (the block's outline shape); both
     * in pixels of the block at {@code abs} as if it faced north, so its front is at z 0 and the player at z under 0.
     */
    static BlockHitResult look(GameTestHelper helper, BlockPos abs, Direction facing, Vec3 eye, Vec3 target) {
        double[] a = dev.nookcask.machine.Shapes.point(facing, eye.x / 16, eye.z / 16);
        double[] b = dev.nookcask.machine.Shapes.point(facing, target.x / 16, target.z / 16);
        Vec3 from = new Vec3(abs.getX() + a[0], abs.getY() + eye.y / 16, abs.getZ() + a[1]);
        Vec3 to = new Vec3(abs.getX() + b[0], abs.getY() + target.y / 16, abs.getZ() + b[1]);
        return helper.getLevel().clip(new ClipContext(from, from.add(to.subtract(from).scale(1.3)), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    /** Whether it lands on the block at {@code abs} at all (a miss names the block its end lies in, so the type is asked too). */
    static boolean on(BlockHitResult hit, BlockPos abs) {
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && hit.getBlockPos().equals(abs);
    }
}
