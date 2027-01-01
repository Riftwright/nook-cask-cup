package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import dev.nookcask.bottling.Bottling;
import dev.nookcask.bottling.StandingBottlesBlock;
import dev.nookcask.bottling.StandingBottlesBlockEntity;
import dev.nookcask.cafe.TeaTrayBlockEntity;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkMenu;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/** What could close the game or throw a player out (review r1224, A): odd entries of a datapack, odd saves, a machine gone on the client. */
final class CrashTests {
    private static final BlockPos AT = new BlockPos(3, 1, 3);

    private CrashTests() {}

    static void register() {
        test("crashes_a_table_that_makes_nothing_is_refused", CrashTests::nothingIsNoResult);
        test("crashes_a_crusher_needs_a_liquid", CrashTests::crusherNeedsALiquid);
        test("crashes_a_batch_too_big_for_its_machine_is_refused", CrashTests::tooBig);
        test("crashes_a_machine_gone_on_the_client_opens_all_the_same", CrashTests::goneOnTheClient);
        test("crashes_bottles_more_than_their_block_says", CrashTests::moreBottlesThanSaid);
        test("crashes_a_trays_odd_progress_has_a_look", CrashTests::trayWithOddProgress);
    }

    // ---- 1: A1 ----

    /**
     * An entry whose result is no liquid ({@code minecraft:empty}) or no item ({@code minecraft:air}) is refused as the pack is
     * read, as one with an unknown name is: read, it was worked to its end and closed the game there ("Resource is empty but the
     * amount is positive"). Each entry is tried with a real one in the same place first, so that it is refused for that alone.
     */
    private static void nothingIsNoResult(GameTestHelper helper) {
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        String[] liquids = {"minecraft:water", "minecraft:empty"};
        String[] items = {"minecraft:stick", "minecraft:air"};
        for (DataMapType<?, ?> table : List.of(DrinkRecipes.FERMENTING, DrinkRecipes.AGING, DrinkRecipes.DISTILLING, DrinkRecipes.FILTERING)) {
            firstOnly(helper, ops, table, "{\"result\": \"%s\"}", liquids);
            firstOnly(helper, ops, table, "{\"result\": \"minecraft:water\", \"byproduct\": \"%s\"}", items);
        }
        firstOnly(helper, ops, DrinkRecipes.MASHING, "{\"result\": \"%s\"}", liquids);
        firstOnly(helper, ops, DrinkRecipes.MASHING, "{\"result\": \"minecraft:water\", \"hopped\": \"%s\", \"boil\": 20}", liquids);
        firstOnly(helper, ops, DrinkRecipes.CRUSHING, "{\"liquid\": \"%s\", \"amount\": 250}", liquids);
        firstOnly(helper, ops, DrinkRecipes.PRESSING, "{\"liquid\": \"%s\", \"amount\": 250}", liquids);
        firstOnly(helper, ops, DrinkRecipes.PRESSING, "{\"liquid\": \"minecraft:water\", \"amount\": 250, \"leftover\": \"%s\"}", items);
        for (DataMapType<?, ?> table : List.of(DrinkRecipes.MALTING, DrinkRecipes.ROASTING, DrinkRecipes.ROLLING, DrinkRecipes.OXIDIZING)) {
            firstOnly(helper, ops, table, "{\"result\": \"%s\"}", items);
        }
        firstOnly(helper, ops, Bottling.MAP, "{\"bottle\": \"minecraft:glass_bottle\", \"closure\": \"minecraft:stick\", \"result\": \"%s\", \"amount\": 250}", items);
        firstOnly(helper, ops, Bottling.MAP, "{\"bottle\": \"%s\", \"closure\": \"minecraft:stick\", \"result\": \"minecraft:honey_bottle\", \"amount\": 250}", items);
        helper.succeed();
    }

    /** {@code entry} is read with the first of {@code names} in it, and refused with the second. */
    private static void firstOnly(GameTestHelper helper, RegistryOps<JsonElement> ops, DataMapType<?, ?> table, String entry, String[] names) {
        check(helper, reads(ops, table, entry.formatted(names[0])), table.id() + " reads " + entry.formatted(names[0]));
        check(helper, !reads(ops, table, entry.formatted(names[1])), table.id() + " refuses " + entry.formatted(names[1]));
    }

    /** Whether {@code table} takes {@code entry} from a datapack. */
    private static boolean reads(RegistryOps<JsonElement> ops, DataMapType<?, ?> table, String entry) {
        return table.codec().parse(ops, JsonParser.parseString(entry)).isSuccess();
    }

    // ---- 2: A2 ----

    /**
     * What a press only shapes gives no liquid (curd into a wheel); a crusher has nothing but its must to give, so an entry without
     * a liquid is none of its. Read, it ate the fruit for nothing with the trough empty, and threw with must in it.
     */
    private static void crusherNeedsALiquid(GameTestHelper helper) {
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        String shaped = "{\"turns\": 8, \"leftover\": \"minecraft:stick\"}";
        check(helper, reads(ops, DrinkRecipes.PRESSING, shaped), "a press may only shape a thing");
        check(helper, !reads(ops, DrinkRecipes.CRUSHING, shaped), "a crusher's entry without a liquid is refused");
        helper.succeed();
    }

    /** A batch that needs more, or gives more, than its machine's tanks hold would stand there for good: refused as the pack is read. */
    private static void tooBig(GameTestHelper helper) {
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        record Holds(DataMapType<?, ?> table, String key, int most) {}
        for (Holds one : List.of(new Holds(DrinkRecipes.FERMENTING, "in", 4_000), new Holds(DrinkRecipes.FERMENTING, "out", 4_000),
                new Holds(DrinkRecipes.AGING, "in", 4_000), new Holds(DrinkRecipes.AGING, "out", 4_000),
                new Holds(DrinkRecipes.DISTILLING, "in", 3_000), new Holds(DrinkRecipes.DISTILLING, "out", 1_500),
                new Holds(DrinkRecipes.FILTERING, "in", 2_000), new Holds(DrinkRecipes.FILTERING, "out", 2_000),
                new Holds(DrinkRecipes.MASHING, "amount", 2_000), new Holds(DrinkRecipes.MASHING, "water", 2_000),
                new Holds(DrinkRecipes.MALTING, "water", 2_000))) {
            String entry = "{\"result\": \"" + (one.table() == DrinkRecipes.MALTING ? "minecraft:stick" : "minecraft:water") + "\", \"" + one.key() + "\": %d}";
            check(helper, reads(ops, one.table(), entry.formatted(one.most())), one.table().id() + " reads " + entry.formatted(one.most()));
            check(helper, !reads(ops, one.table(), entry.formatted(one.most() + 1)), one.table().id() + " refuses " + entry.formatted(one.most() + 1));
        }
        helper.succeed();
    }

    // ---- 3: A3 ----

    /**
     * A machine opened and, before the server's answer is back, broken on the client (a creative player's block goes at once): the
     * screen that then opens has every slot the server sends. With two fewer, the packet behind it ran past them and the player
     * was thrown out of the world.
     */
    private static void goneOnTheClient(GameTestHelper helper) {
        var player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        for (DrinkMachineBlock block : ScreenTests.machines()) {
            BlockState state = block.defaultBlockState();
            helper.setBlock(AT.above(), Blocks.AIR);
            helper.setBlock(AT, state);
            if (block instanceof TallMachineBlock) {
                helper.setBlock(AT.above(), state.setValue(TallMachineBlock.HALF, DoubleBlockHalf.UPPER));
            }
            DrinkMachineBlockEntity machine = (DrinkMachineBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(AT));
            DrinkMenu.open(player, machine);
            List<ItemStack> sent = player.containerMenu.getItems(); // the contents packet right behind the screen's
            // what the screen's own packet says (DrinkMenu.open)
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            buf.writeVarInt(machine.layout().ordinal());
            buf.writeBlockPos(machine.getBlockPos());
            player.closeContainer();
            helper.setBlock(AT.above(), Blocks.AIR);
            helper.setBlock(AT, Blocks.AIR);
            DrinkMenu client = DrinkMenu.client(1, player.getInventory(), buf);
            check(helper, client.slots.size() == sent.size(), block + ": gone on the client, its screen has " + client.slots.size()
                    + " slots, and the server sends " + sent.size());
            client.initializeContents(0, sent, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    // ---- 4: A4 ----

    /**
     * Three bottles stand, and their block says one (the debug stick, a command, a structure's file): a fourth is not set down, and
     * the click throws nobody out.
     */
    private static void moreBottlesThanSaid(GameTestHelper helper) {
        var player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        ServerLevel level = helper.getLevel();
        helper.setBlock(AT, Blocks.OAK_PLANKS);
        BlockPos table = helper.absolutePos(AT);
        BlockPos stand = table.above();
        player.snapTo(table.getX() + 0.5, table.getY() + 1, table.getZ() + 2.5, 180, 30);
        player.setShiftKeyDown(true);
        for (int i = 0; i < StandingBottlesBlock.MOST; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkBottling.BOTTLED_BEER.get()));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(table).add(0, 0.5, 0), Direction.UP, table, false));
        }
        player.setShiftKeyDown(false);
        StandingBottlesBlockEntity bottles = helper.getBlockEntity(AT.above(), StandingBottlesBlockEntity.class);
        check(helper, bottles.count() == StandingBottlesBlock.MOST, "three stand there: " + bottles.count());
        level.setBlock(stand, level.getBlockState(stand).setValue(StandingBottlesBlock.COUNT, 1), Block.UPDATE_ALL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkBottling.BOTTLED_BEER.get()));
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(stand), Direction.NORTH, stand, false));
        check(helper, bottles.count() == StandingBottlesBlock.MOST && player.getMainHandItem().getCount() == 1,
                "no room for a fourth: " + bottles.count() + " stand, in the hand " + player.getMainHandItem());
        helper.succeed();
    }

    // ---- 5: A5 ----

    /**
     * A tray's saved progress below nothing, or far past its end (a command, an item with block entity data): what it tells clients of
     * its leaves is one of the looks they have a model for. Below 0, every client that saw the tray crashed as it drew it.
     */
    private static void trayWithOddProgress(GameTestHelper helper) {
        helper.setBlock(AT, DrinkCafe.TEA_TRAY.get());
        TeaTrayBlockEntity tray = helper.getBlockEntity(AT, TeaTrayBlockEntity.class);
        for (int progress : new int[] {-1_000_000, 1_000_000_000}) { // the second overflows as it is multiplied
            CompoundTag saved = new CompoundTag();
            saved.putInt("progress", progress);
            saved.putInt("turning", 1);
            tray.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved));
            tray.setItem(TeaTrayBlockEntity.INPUT, new ItemStack(DrinkCafe.ROLLED_TEA_LEAVES.get()));
            int look = tray.seenLook();
            check(helper, look >= 1 && look <= TeaTrayBlockEntity.SHADES, "leaves turning, their progress " + progress + ": look " + look);
        }
        helper.succeed();
    }
}
