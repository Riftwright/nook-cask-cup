package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nookcask.bar.StemwareRackBlock;
import dev.nookcask.bar.StemwareRackBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.cafe.TeaTrayBlockEntity;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.winery.CrusherDestemmerBlockEntity;
import dev.nookcask.winery.FermentationTankBlockEntity;
import dev.nookworks.fluid.PipePorts;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * What the machines cost, told by counting and never by the clock: how often the redstone round one is read, how often it
 * is marked changed, how many shapes are kept, how many questions a dry pipe asks. A bound here is a few times what the
 * mended code does, and a fraction of what the code did before.
 */
final class CostTests {
    private CostTests() {}

    static void register() {
        test("cost_a_machine_keeps_one_shape_a_facing", CostTests::oneShapeAFacing);
        test("cost_every_port_a_machine_has_is_drawn", CostTests::portsAreDrawn);
        test("cost_a_turn_of_the_crusher_rebuilds_nothing", CostTests::turnRebuildsNothing);
        test("cost_an_idle_tank_leaves_redstone_alone", CostTests::idleLeavesRedstoneAlone);
        test("cost_turning_tea_is_not_marked_each_tick", CostTests::turningTea);
        test("cost_brewing_tea_is_not_marked_each_tick", CostTests::brewingTea);
        test("cost_a_racks_shape_is_kept", CostTests::rackShapeIsKept);
    }

    // ---- E1: a dry pipe's questions ----

    /** A crusher that takes nothing on any side, as one's output side does, and counts the root transactions it is asked in. */
    private static final class Refusing extends CrusherDestemmerBlockEntity {
        private int roots;
        private final SnapshotJournal<Integer> journal = new SnapshotJournal<>() {
            @Override
            protected Integer createSnapshot() {
                Refusing.this.roots++; // once a depth in each transaction, so once for each one opened
                return 0;
            }

            @Override
            protected void revertToSnapshot(Integer snapshot) {}
        };

        Refusing(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public ResourceHandler<FluidResource> fluids(@Nullable Direction side) {
            return new ResourceHandler<>() {
                @Override
                public int size() {
                    return 1;
                }

                @Override
                public FluidResource getResource(int index) {
                    return FluidResource.EMPTY;
                }

                @Override
                public long getAmountAsLong(int index) {
                    return 0;
                }

                @Override
                public long getCapacityAsLong(int index, FluidResource resource) {
                    return 1_000;
                }

                @Override
                public boolean isValid(int index, FluidResource resource) {
                    return false;
                }

                @Override
                public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
                    Refusing.this.journal.updateSnapshots(transaction);
                    return 0;
                }

                @Override
                public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
                    return 0;
                }
            };
        }
    }

    // ---- E3: block states and shapes ----

    private static List<DrinkMachineBlock> machines() {
        List<DrinkMachineBlock> all = new ArrayList<>();
        DrinkMachines.blocks().forEach(block -> all.add(block.get()));
        DrinkCafe.blocks().forEach(block -> all.add(block.get()));
        all.add(DrinkBottling.BOTTLER.get());
        return all;
    }

    /** One shape for each way a machine faces (and half of it), not one for each of its up to 7,168 states: each is built at every start. */
    private static void oneShapeAFacing(GameTestHelper helper) {
        List<String> many = new ArrayList<>();
        for (DrinkMachineBlock block : machines()) {
            Set<VoxelShape> shapes = Collections.newSetFromMap(new IdentityHashMap<>());
            List<BlockState> states = block.getStateDefinition().getPossibleStates();
            states.forEach(state -> shapes.add(block.body(state)));
            if (shapes.size() > (block instanceof TallMachineBlock ? 8 : 4)) {
                many.add(BuiltInRegistries.BLOCK.getKey(block).getPath() + " " + shapes.size() + " of " + states.size() + " states");
            }
        }
        check(helper, many.isEmpty(), "shapes kept: " + many);
        helper.succeed();
    }

    /** A side a machine has a port property for is a side its model draws a port on: each such property doubles its states. */
    private static void portsAreDrawn(GameTestHelper helper) {
        List<String> dead = new ArrayList<>();
        for (DrinkMachineBlock block : machines()) {
            String id = BuiltInRegistries.BLOCK.getKey(block).getPath();
            String drawn = AssetTests.read("/assets/nookcask/blockstates/" + id + ".json");
            for (BooleanProperty port : PipePorts.PORTS.values()) {
                if (block.defaultBlockState().hasProperty(port) && !drawn.contains(port.getName())) {
                    dead.add(id + " " + port.getName());
                }
            }
        }
        check(helper, dead.isEmpty(), "ports no model draws: " + dead);
        helper.succeed();
    }

    /**
     * A turn of the crusher's handle changes no block state: no model, light or particle of it goes by {@code running}, and
     * each change has every client near build that chunk section again, twice for a run of turns.
     */
    private static void turnRebuildsNothing(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkMachines.CRUSHER_DESTEMMER.get().defaultBlockState());
        CrusherDestemmerBlockEntity crusher = helper.getBlockEntity(at, CrusherDestemmerBlockEntity.class);
        crusher.setItem(CrusherDestemmerBlockEntity.INPUT, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), 8));
        BlockState before = helper.getBlockState(at);
        crusher.turn(helper.getLevel());
        helper.runAfterDelay(2, () -> {
            check(helper, crusher.guiStatus() == MachineStatus.RUNNING, "the turn was one: " + crusher.guiStatus());
            check(helper, helper.getBlockState(at) == before, "its block changed with nothing to see: " + before + ", then " + helper.getBlockState(at));
            helper.succeed();
        });
    }

    // ---- E4: redstone ----

    private static final class RedstoneCounted extends FermentationTankBlockEntity {
        private int reads;

        RedstoneCounted(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        protected boolean redstoneAllows() {
            this.reads++;
            return super.redstoneAllows();
        }
    }

    /** An empty Fermentation Tank does not read the redstone round it every tick (six block reads, six more a solid neighbour). */
    private static void idleLeavesRedstoneAlone(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        BlockState state = DrinkMachines.FERMENTATION_TANK.get().defaultBlockState();
        helper.setBlock(at, state);
        helper.setBlock(at.above(), state.setValue(TallMachineBlock.HALF, DoubleBlockHalf.UPPER));
        RedstoneCounted tank = new RedstoneCounted(helper.absolutePos(at), helper.getBlockState(at));
        helper.getLevel().setBlockEntity(tank);
        // real ticks: what is done each tenth tick goes by the clock
        helper.runAfterDelay(2, () -> {
            int from = tank.reads;
            helper.runAfterDelay(20, () -> {
                check(helper, helper.getLevel().getBlockEntity(tank.getBlockPos()) == tank, "the counted tank is the one that ticked");
                check(helper, tank.reads - from <= 4, "redstone read in 20 ticks with nothing in it: " + (tank.reads - from));
                helper.succeed();
            });
        });
    }

    // ---- E5: marked changed ----

    private static final class CountedTray extends TeaTrayBlockEntity {
        private int changes; // (no initializer: setChanged may come while it is made)

        CountedTray(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public void setChanged() {
            this.changes++;
            super.setChanged();
        }
    }

    private static final class CountedSamovar extends SamovarBlockEntity {
        private int changes;

        CountedSamovar(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public void setChanged() {
            this.changes++;
            super.setChanged();
        }
    }

    /** Leaves turning on a Tea Tray for two minutes mark it changed now and then, not each of 2,400 ticks (a comparator beside it is woken each time). */
    private static void turningTea(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkCafe.TEA_TRAY.get().defaultBlockState());
        CountedTray tray = new CountedTray(helper.absolutePos(at), helper.getBlockState(at));
        helper.getLevel().setBlockEntity(tray);
        tray.setItem(TeaTrayBlockEntity.INPUT, new ItemStack(DrinkCafe.ROLLED_TEA_LEAVES.get(), 4));
        helper.runAfterDelay(2, () -> {
            int from = tray.changes;
            int done = tray.done();
            helper.runAfterDelay(40, () -> {
                check(helper, tray.done() >= done + 39, "the leaves turn: " + done + ", then " + tray.done());
                check(helper, tray.changes - from <= 4, "marked changed in 40 ticks: " + (tray.changes - from));
                helper.succeed();
            });
        });
    }

    /** The same of a Samovar brewing. */
    private static void brewingTea(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkCafe.SAMOVAR.get().defaultBlockState());
        CountedSamovar samovar = new CountedSamovar(helper.absolutePos(at), helper.getBlockState(at));
        ServerLevel level = helper.getLevel();
        level.setBlockEntity(samovar);
        Tanks.set(samovar.tanks().get(0).handler(), Fluids.WATER, 1_000);
        samovar.setItem(SamovarBlockEntity.LEAVES, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get(), 2));
        samovar.setItem(SamovarBlockEntity.FUEL, new ItemStack(Items.CHARCOAL));
        for (int i = 0; i < SamovarBlockEntity.BOIL + 5; i++) {
            DrinkMachineBlockEntity.serverTick(level, samovar.getBlockPos(), samovar.getBlockState(), samovar);
        }
        helper.runAfterDelay(2, () -> {
            int from = samovar.changes;
            int done = samovar.done();
            helper.runAfterDelay(20, () -> {
                check(helper, samovar.done() >= done + 19, "the pot brews: " + done + ", then " + samovar.done());
                check(helper, samovar.changes - from <= 4, "marked changed in 20 ticks: " + (samovar.changes - from));
                helper.succeed();
            });
        });
    }

    // ---- E6: the rack ----

    /** A Stemware Rack's shape is made once for what hangs in it, not at each asking (two or three a frame while it is aimed at). */
    private static void rackShapeIsKept(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 3, 3);
        helper.setBlock(at.above(), Blocks.STONE);
        helper.setBlock(at, DrinkBar.STEMWARE_RACKS.get("oak").get().defaultBlockState());
        StemwareRackBlockEntity rack = helper.getBlockEntity(at, StemwareRackBlockEntity.class);
        BlockPos abs = rack.getBlockPos();
        VoxelShape bare = rack.getBlockState().getShape(level, abs);
        for (int place = 0; place < 6; place++) {
            check(helper, rack.put(place, new ItemStack(ModBlocks.WINE_GLASS.get())), "a glass hangs in place " + place);
        }
        VoxelShape full = rack.getBlockState().getShape(level, abs);
        check(helper, full.bounds().minY < bare.bounds().minY, "the glasses are part of it: " + full.bounds() + ", bare " + bare.bounds());
        check(helper, full == rack.getBlockState().getShape(level, abs), "asked again, the same shape, not one built anew");
        double[] spot = rack.spot(0);
        VoxelShape bowl = Block.box(spot[0] - 1, StemwareRackBlock.RIM + 1, spot[2] - 1, spot[0] + 1, StemwareRackBlock.RIM + 2, spot[2] + 1);
        check(helper, Shapes.joinIsNotEmpty(full, bowl, BooleanOp.AND), "the first glass is part of it");
        rack.take(0);
        VoxelShape five = rack.getBlockState().getShape(level, abs);
        check(helper, !Shapes.joinIsNotEmpty(five, bowl, BooleanOp.AND), "taken, it is not");
        helper.succeed();
    }
}
