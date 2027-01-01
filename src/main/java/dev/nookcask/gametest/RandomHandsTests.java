package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nookcask.bar.BeerTapBlockEntity;
import dev.nookcask.bar.KegBlockEntity;
import dev.nookcask.bar.ShownSlotsBlockEntity;
import dev.nookcask.bar.StemwareRackBlock;
import dev.nookcask.bar.TeapotBlockEntity;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkMenu;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.Pouring;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkVessels;
import dev.nookcask.winery.OakCaskBlockEntity;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.carry.Carrying;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.machine.Readout;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Hands, the main one and the other, buckets, bottles, cups, hoppers, pipes, screens, breaking and setting down, carrying, saving and loading, all at random at
 * each machine, shelf and rack, while another player has a machine's screen open and clicks in it: no thing and no millibucket more or less than there was.
 * And no figure it says goes without its mark. (Its handle is not turned and no fire is under it; what a Malt Kiln malts over its own is
 * told as the grain and the water it was.)
 */
final class RandomHandsTests {
    private static final BlockPos AT = new BlockPos(3, 3, 3);
    /** So many at each machine; a night's run asks for more, from other seeds ({@code -PrandomHands=20000}). */
    private static final int STEPS = Integer.getInteger("nookcask.randomHands", 400);
    private static final long SEED = STEPS == 400 ? 7919L : System.nanoTime();
    /** The seed a failure told of, to have the very same run again ({@code -PrandomSeed=}, with as many steps). */
    private static final @Nullable Long AGAIN = Long.getLong("nookcask.randomSeed");

    private RandomHandsTests() {}

    static void register() {
        for (Supplier<? extends Block> block : List.<Supplier<? extends Block>>of(DrinkMachines.CRUSHER_DESTEMMER, DrinkMachines.BASKET_PRESS,
                DrinkMachines.FERMENTATION_TANK, DrinkMachines.OAK_CASK, DrinkMachines.MALT_KILN, DrinkMachines.BREW_KETTLE, DrinkMachines.POT_STILL,
                DrinkMachines.CHARCOAL_FILTER, DrinkCafe.COFFEE_ROASTER, DrinkCafe.COFFEE_MACHINE, DrinkCafe.SAMOVAR, DrinkCafe.COCOA_POT,
                DrinkCafe.TEA_ROLLER, DrinkCafe.TEA_TRAY, DrinkBottling.BOTTLER, DrinkBar.KEG, DrinkBar.BEER_TAP, DrinkBar.TEAPOT,
                DrinkBar.BACK_BAR_SHELVES.get("oak"), DrinkBar.WINE_RACKS.get("oak"), DrinkBar.STEMWARE_RACKS.get("oak"))) {
            String name = ((net.neoforged.neoforge.registries.DeferredBlock<?>) block).getId().getPath();
            test("random_hands_" + name, 200, helper -> new Run(helper, block.get(), AGAIN != null ? AGAIN : SEED + name.hashCode()).all());
        }
    }

    private static final class Run {
        final GameTestHelper helper;
        final ServerLevel level;
        final Block block;
        final long seed;
        final RandomSource random;
        final DrinkGameTests.Guest player;
        /** Who stands at its screen meanwhile. */
        final DrinkGameTests.Guest other;
        final BlockPos at;
        final BlockPos keg;
        final ArrayDeque<String> did = new ArrayDeque<>();
        /** mB outside: what pipes have brought (less) and taken (more). */
        int outside;
        String now = "";

        Run(GameTestHelper helper, Block block, long seed) {
            this.helper = helper;
            this.level = helper.getLevel();
            this.block = block;
            this.seed = seed;
            this.random = RandomSource.create(seed);
            this.player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
            this.other = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
            this.at = helper.absolutePos(AT);
            this.keg = this.at.below(2);
        }

        <T> T one(List<T> of) {
            return of.get(this.random.nextInt(of.size()));
        }

        void all() {
            for (BlockPos pos : BlockPos.betweenClosed(AT.offset(-1, -2, -1), AT.offset(1, 2, 1))) {
                if (!pos.equals(AT) && !pos.equals(AT.above())) {
                    this.helper.setBlock(pos.immutable(), Blocks.BARRIER);
                }
            }
            if (!(this.block instanceof TallMachineBlock)) {
                this.helper.setBlock(AT.above(), Blocks.BARRIER);
            }
            if (this.block == DrinkBar.BEER_TAP.get()) {
                this.level.setBlockAndUpdate(this.keg, DrinkBar.KEG.get().defaultBlockState());
            }
            List<ItemStack> pool = new ArrayList<>();
            for (Item item : List.of(Items.BUCKET, Items.GLASS_BOTTLE, Items.CHARCOAL, Items.SUGAR, Items.STICK, DrinkCafe.BLACK_TEA_LEAVES.get(),
                    DrinkVessels.TEA_CUP_ITEM.get(), DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get(), DrinkVessels.SAUCER_ITEM.get(), DrinkVessels.BEER_MUG_ITEM.get(),
                    DrinkCafe.GROUND_COFFEE.get(), DrinkCafe.COCOA_POWDER.get(),
                    DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), DrinkCrops.CHARDONNAY.grapes().get(), DrinkBottling.EMPTY_WINE_BOTTLE.get(),
                    DrinkBottling.EMPTY_BEER_BOTTLE.get(), DrinkBottling.CORK.get(), DrinkBottling.CROWN_CAP.get(), DrinkCafe.GREEN_COFFEE_BEANS.get(),
                    DrinkCafe.ROLLED_TEA_LEAVES.get(), DrinkCafe.WITHERED_TEA_LEAVES.get(), DrinkMachines.MALT_GRIST.get(), DrinkCrops.HOPS.get(),
                    DrinkCrops.BARLEY_GRAIN.get(), Items.MILK_BUCKET, Items.WATER_BUCKET, Items.LAVA_BUCKET)) {
                pool.add(new ItemStack(item, Math.min(item.getDefaultMaxStackSize(), 1 + this.random.nextInt(12))));
            }
            for (int i = 0; i < 4; i++) {
                var liquid = this.one(DrinkLiquids.all());
                pool.add(new ItemStack(liquid.bucket().get()));
            }
            for (int i = 0; i < pool.size(); i++) {
                this.player.getInventory().setItem(i, pool.get(i));
            }
            for (int i = 0; i < pool.size(); i += 2) {
                this.other.getInventory().setItem(i, pool.get(i).copy());
            }
            if (this.block instanceof StemwareRackBlock) {
                this.player.getInventory().setItem(pool.size(), new ItemStack(ModBlocks.WINE_GLASS.get(), 9));
            }
            this.player.getInventory().setItem(35, new ItemStack(this.block));
            this.set();
            for (int i = 0; i < STEPS; i++) {
                Map<String, Integer> before = this.census();
                int dregs = this.dregs();
                int maturing = this.maturing();
                this.now = "";
                if (this.random.nextInt(4) == 0) {
                    this.meanwhile();
                } else {
                    this.step();
                }
                this.did.add(this.now);
                if (this.did.size() > 6) {
                    this.did.removeFirst();
                }
                if (maturing > 0 && this.maturing() == 0) { // whisky by now: the angels have had their share, a cup of every two buckets and what is short of a cup
                    int cups = maturing / Bottles.AMOUNT;
                    dregs += maturing - Math.max(1, cups - cups / 8) * Bottles.AMOUNT;
                }
                this.compare(before, this.census(), dregs, i);
                this.figures(i);
            }
            this.helper.succeed();
        }

        void compare(Map<String, Integer> before, Map<String, Integer> after, int dregs, int step) {
            List<String> off = new ArrayList<>();
            java.util.TreeSet<String> keys = new java.util.TreeSet<>(before.keySet());
            keys.addAll(after.keySet());
            for (String key : keys) {
                int was = before.getOrDefault(key, 0);
                int is = after.getOrDefault(key, 0);
                if (was == is || key.equals("minecraft:charcoal") && is < was && this.block == DrinkMachines.CHARCOAL_FILTER.get()
                        || this.block == DrinkCafe.SAMOVAR.get() && is < was && key.equals("nookcask:black_tea_leaves")
                        || (this.block == DrinkCafe.SAMOVAR.get() || this.block == DrinkMachines.MALT_KILN.get()) && is < was
                                && List.of("minecraft:charcoal", "minecraft:stick", "lava").contains(key)
                        || key.equals("mB") && is < was && was - is <= dregs || key.equals("nookcask:fermented_pomace") && is > was) {
                    continue;
                }
                off.add(key + " " + was + " -> " + is);
            }
            if (!off.isEmpty()) {
                throw this.helper.assertionException(Component.literal(BuiltInRegistries.BLOCK.getKey(this.block).getPath() + " step " + step + " of seed " + this.seed + ": " + off
                        + " after " + this.did + "; holds " + this.holds()));
            }
        }

        /** Nothing it says, to the hand or to Jade and its screen, has a figure of a thousand or more without its mark (Nookworks' Decimals). */
        void figures(int step) {
            List<Component> lines = new ArrayList<>(this.player.said);
            if (this.entity() instanceof Readout told) {
                told.readout(lines::add);
            }
            for (Component line : lines) {
                if (bare(line)) {
                    throw this.helper.assertionException(Component.literal(BuiltInRegistries.BLOCK.getKey(this.block).getPath() + " step " + step + " of seed " + this.seed
                            + " says a bare figure: " + line + " after " + this.did));
                }
            }
        }

        private static boolean bare(Component line) {
            if (line.getContents() instanceof TranslatableContents says) {
                for (Object arg : says.getArgs()) {
                    if (arg instanceof Number figure && Math.abs(figure.doubleValue()) >= 1_000 || arg instanceof Component inner && bare(inner)) {
                        return true;
                    }
                }
            }
            return line.getSiblings().stream().anyMatch(Run::bare);
        }

        // ---- what there is ----

        @Nullable BlockEntity entity() {
            return this.level.getBlockEntity(this.at);
        }

        /** What spirit matures in it, in mB. */
        int maturing() {
            return this.entity() instanceof OakCaskBlockEntity cask && cask.maturing() ? cask.tanks().getFirst().amount() : 0;
        }

        int dregs() {
            return this.entity() instanceof DrinkMachineBlockEntity machine
                    ? machine.tanks().stream().filter(tank -> tank.input() && tank.amount() > 0 && machine.washesOut(tank)).mapToInt(DrinkMachineBlockEntity.Tank::amount).sum() : 0;
        }

        String holds() {
            StringBuilder out = new StringBuilder();
            if (this.entity() instanceof DrinkMachineBlockEntity machine) {
                machine.tanks().forEach(t -> out.append(t.name()).append(' ').append(t.amount()).append(' ').append(t.fluid().getDescription().getString()).append("; "));
                for (int i = 0; i < machine.getContainerSize(); i++) {
                    out.append('[').append(machine.getItem(i)).append(']');
                }
            } else {
                out.append(this.entity());
            }
            return out.toString();
        }

        Map<String, Integer> census() {
            Map<String, Integer> all = new TreeMap<>();
            all.merge("mB", this.outside, Integer::sum);
            for (DrinkGameTests.Guest who : List.of(this.player, this.other)) {
                for (int i = 0; i < who.getInventory().getContainerSize(); i++) {
                    add(all, who.getInventory().getItem(i));
                }
                add(all, who.containerMenu.getCarried());
                if (who.containerMenu instanceof DrinkMenu open) { // the bucket's own slots, given back when it shuts
                    open.slots.stream().filter(slot -> slot.container != who.getInventory() && !(slot.container instanceof DrinkMachineBlockEntity))
                            .forEach(slot -> add(all, slot.getItem()));
                }
            }
            for (ItemEntity lying : this.lying()) {
                add(all, lying.getItem());
            }
            BlockEntity entity = this.entity();
            if (this.level.getBlockState(this.at).is(this.block)) {
                add(all, new ItemStack(this.block));
            }
            if (entity instanceof DrinkMachineBlockEntity machine) {
                for (int i = 0; i < machine.getContainerSize(); i++) {
                    add(all, machine.getItem(i));
                }
                machine.tanks().forEach(tank -> all.merge("mB", tank.amount(), Integer::sum));
            } else if (entity instanceof TeapotBlockEntity pot) {
                all.merge("mB", pot.contents().getAmount(), Integer::sum);
                if (pot.leaves() > 0) {
                    add(all, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get(), pot.leaves()));
                }
            } else if (entity instanceof KegBlockEntity cask) {
                all.merge("mB", cask.amount(), Integer::sum);
            } else if (entity instanceof BeerTapBlockEntity tap) {
                add(all, tap.glass().cup());
            } else if (entity instanceof ShownSlotsBlockEntity shown) {
                for (int place = 0; place < shown.size(); place++) {
                    add(all, shown.item(place));
                }
            }
            if (this.level.getBlockEntity(this.keg) instanceof KegBlockEntity under) {
                all.merge("mB", under.amount(), Integer::sum);
            }
            return all;
        }

        static void add(Map<String, Integer> all, ItemStack stack) {
            if (stack.isEmpty()) {
                return;
            }
            int n = stack.getCount();
            Item item = stack.getItem();
            int mb = 0;
            if (stack.is(Items.LAVA_BUCKET)) { // fuel: burnt, it leaves its bucket
                item = Items.BUCKET;
                all.merge("lava", n, Integer::sum);
            } else if (item == DrinkMachines.MALT.get()) {
                item = DrinkCrops.BARLEY_GRAIN.get();
                mb = java.util.Objects.requireNonNull(DrinkRecipes.of(DrinkRecipes.MALTING, new ItemStack(item))).water();
            } else if (Pouring.bucketed(stack) != null || stack.is(Items.MILK_BUCKET)) {
                item = Items.BUCKET;
                mb = 1_000;
            } else if (Bottles.fluidOf(stack) != null) {
                item = Items.GLASS_BOTTLE;
                mb = Bottles.AMOUNT;
            } else if (stack.has(ModDataComponents.POURED.get())) {
                mb = 250;
            }
            String key = BuiltInRegistries.ITEM.getKey(item).toString();
            if (item == DrinkCafe.ROLLED_TEA_LEAVES.get() || item == DrinkCafe.OXIDIZED_TEA_LEAVES.get()) {
                key = "tea on the tray";
            }
            var one = stack.get(ModDataComponents.FLUID_CONTENTS.get());
            if (one != null) {
                mb += one.copy().getAmount();
            }
            var many = stack.get(ModDataComponents.HELD_FLUIDS.get());
            if (many != null) {
                mb += many.stream().mapToInt(f -> f.copy().getAmount()).sum();
            }
            all.merge(key, n, Integer::sum);
            all.merge("mB", mb * n, Integer::sum);
        }

        List<ItemEntity> lying() {
            return this.level.getEntitiesOfClass(ItemEntity.class, new AABB(this.at).inflate(6), ItemEntity::isAlive);
        }

        // ---- what is done ----

        void step() {
            if (!this.level.getBlockState(this.at).is(this.block)) {
                this.set();
                return;
            }
            switch (this.random.nextInt(21)) {
                case 0, 1, 2, 3, 4, 5, 6 -> this.click(this.one(List.of(true, true, true, false)));
                case 7, 8 -> this.tick();
                case 9, 10 -> this.pipe();
                case 11, 12 -> this.hopper();
                case 13, 14 -> this.menu();
                case 15 -> this.saved();
                case 16 -> this.taken();
                case 17 -> this.gather();
                case 18 -> this.click(false);
                case 19 -> this.carried();
                default -> this.click(true);
            }
        }

        /** Something of the inventory in the other hand, what was there in its place. */
        void otherHand() {
            int slot = 1 + this.random.nextInt(35);
            ItemStack was = this.player.getOffhandItem();
            this.player.setItemInHand(InteractionHand.OFF_HAND, this.player.getInventory().getItem(slot));
            this.player.getInventory().setItem(slot, was);
        }

        /** Something of the inventory, or nothing, in the hand. */
        ItemStack hand(boolean something) {
            var inventory = this.player.getInventory();
            inventory.setSelectedSlot(0);
            int from = -1;
            for (int tries = 0; tries < 60 && from < 0; tries++) {
                int slot = this.random.nextInt(36);
                if (inventory.getItem(slot).isEmpty() != something) {
                    from = slot;
                }
            }
            if (from > 0) {
                ItemStack other = inventory.getItem(from);
                inventory.setItem(from, inventory.getItem(0));
                inventory.setItem(0, other);
            }
            return this.player.getMainHandItem();
        }

        BlockHitResult hit(BlockPos pos) {
            AABB box = this.level.getBlockState(pos).getShape(this.level, pos).isEmpty() ? new AABB(0, 0, 0, 1, 1, 1)
                    : this.level.getBlockState(pos).getShape(this.level, pos).bounds();
            Direction face = Direction.getRandom(this.random);
            Vec3 on = new Vec3(box.minX + this.random.nextDouble() * box.getXsize(), box.minY + this.random.nextDouble() * box.getYsize(),
                    box.minZ + this.random.nextDouble() * box.getZsize());
            return new BlockHitResult(on.add(Vec3.atLowerCornerOf(pos)), face, pos, false);
        }

        void click(boolean something) {
            BlockPos pos = this.block instanceof TallMachineBlock && this.random.nextBoolean() ? this.at.above()
                    : this.block == DrinkBar.BEER_TAP.get() && this.random.nextInt(3) == 0 ? this.keg : this.at;
            ItemStack held = this.hand(something);
            BlockHitResult hit = this.hit(pos);
            if (this.level.getBlockState(pos).getBlock() instanceof DrinkMachineBlock block) {
                var part = block.partAt(pos, this.level.getBlockState(pos), hit.getLocation());
                if (part != null && part.use() == DrinkMachineBlock.Use.HANDLE) {
                    return; // not turned: it works on nothing here
                }
            }
            boolean sneaking = this.random.nextInt(3) == 0;
            this.player.setShiftKeyDown(sneaking);
            this.player.snapTo(this.at.getX() + 0.5, this.at.getY() + 4, this.at.getZ() + 0.5);
            this.now = (sneaking ? "sneaking click with " : "click with ") + held;
            this.player.said.clear();
            boolean both = this.random.nextInt(5) == 0;
            if (both) {
                this.otherHand();
                this.now += " and " + this.player.getOffhandItem() + " in the other hand";
            }
            // the other hand has its turn when this one has done nothing, as a client goes about it - or alone, a client's word for it
            boolean other = both && this.random.nextInt(3) == 0;
            if (!other) {
                InteractionResult did = this.player.gameMode.useItemOn(this.player, this.level, held, InteractionHand.MAIN_HAND, hit);
                other = both && !did.consumesAction() && !(did instanceof InteractionResult.Fail);
                this.now += " -> " + this.player.getMainHandItem();
            }
            if (other) {
                this.player.gameMode.useItemOn(this.player, this.level, this.player.getOffhandItem(), InteractionHand.OFF_HAND, hit);
                this.now += " -> the other " + this.player.getOffhandItem() + ", the hand " + this.player.getMainHandItem();
            }
            this.player.setShiftKeyDown(false);
            this.now += " " + this.player.said;
            if (this.player.containerMenu != this.player.inventoryMenu) {
                this.player.doCloseContainer();
            }
        }

        void tick() {
            int ticks = this.one(List.of(1, 5, 12, 30, 700));
            this.now = ticks + " ticks";
            for (int i = 0; i < ticks; i++) {
                if (this.entity() instanceof DrinkMachineBlockEntity machine) {
                    DrinkMachineBlockEntity.serverTick(this.level, this.at, machine.getBlockState(), machine);
                } else if (this.entity() instanceof BeerTapBlockEntity tap) {
                    BeerTapBlockEntity.serverTick(this.level, this.at, tap.getBlockState(), tap);
                } else if (this.entity() instanceof TeapotBlockEntity pot) {
                    TeapotBlockEntity.serverTick(this.level, this.at, pot);
                }
            }
        }

        void pipe() {
            Direction side = Direction.getRandom(this.random);
            BlockPos pos = this.block instanceof TallMachineBlock && this.random.nextBoolean() ? this.at.above()
                    : this.block == DrinkBar.BEER_TAP.get() ? this.keg : this.at;
            ResourceHandler<FluidResource> handler = this.level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
            if (handler == null) {
                return;
            }
            int amount = this.one(List.of(1, 37, 250, 333, 1_000, 1_000, 5_000));
            try (Transaction transaction = Transaction.openRoot()) {
                if (this.random.nextInt(3) > 0) {
                    Fluid fluid = this.random.nextInt(5) == 0 ? Fluids.WATER : this.one(DrinkLiquids.all()).source().get();
                    int in = handler.insert(FluidResource.of(fluid), amount, transaction);
                    this.now = "a pipe " + side + " brings " + amount + " " + fluid.getDescription().getString() + ", " + in + " goes in";
                    if (this.random.nextInt(4) == 0) {
                        this.now += ", rolled back";
                        return;
                    }
                    this.outside -= in;
                } else {
                    int index = this.random.nextInt(Math.max(1, handler.size()));
                    FluidResource held = handler.size() == 0 ? FluidResource.EMPTY : handler.getResource(index);
                    if (held.isEmpty()) {
                        return;
                    }
                    int out = handler.extract(index, held, amount, transaction);
                    this.now = "a pipe " + side + " draws " + out;
                    if (this.random.nextInt(4) == 0) {
                        this.now += ", rolled back";
                        return;
                    }
                    this.outside += out;
                }
                transaction.commit();
            }
        }

        void hopper() {
            Direction side = Direction.getRandom(this.random);
            BlockPos pos = this.block instanceof TallMachineBlock && this.random.nextBoolean() ? this.at.above() : this.at;
            ResourceHandler<ItemResource> handler = this.level.getCapability(Capabilities.Item.BLOCK, pos, side);
            if (this.random.nextInt(3) > 0) {
                ItemStack held = this.hand(true);
                if (this.entity() instanceof Container into && this.random.nextBoolean()) {
                    ItemStack one = held.split(1);
                    ItemStack left = HopperBlockEntity.addItem(null, into, one, side);
                    this.now = "a hopper " + side + " brings " + one + ", left " + left;
                    this.give(left);
                } else if (handler != null) {
                    ItemStack was = held.copy();
                    try (Transaction transaction = Transaction.openRoot()) {
                        int in = handler.insert(ItemResource.of(held), held.getCount(), transaction);
                        this.now = "a belt " + side + " brings " + was + ", " + in + " go in";
                        if (this.random.nextInt(4) == 0) {
                            this.now += ", rolled back";
                            return;
                        }
                        transaction.commit();
                        held.shrink(in);
                    }
                }
            } else if (handler != null && handler.size() > 0) {
                int index = this.random.nextInt(handler.size());
                ItemResource there = handler.getResource(index);
                if (there.isEmpty()) {
                    return;
                }
                try (Transaction transaction = Transaction.openRoot()) {
                    int out = handler.extract(index, there, 1 + this.random.nextInt(8), transaction);
                    this.now = "a hopper " + side + " takes " + out + " " + there;
                    transaction.commit();
                    if (out > 0) {
                        this.give(there.toStack(out));
                    }
                }
            }
        }

        void give(ItemStack stack) {
            if (!stack.isEmpty() && !this.player.getInventory().add(stack)) {
                ItemEntity lying = new ItemEntity(this.level, this.at.getX() + 0.5, this.at.getY() + 1.5, this.at.getZ() + 0.5, stack);
                this.level.addFreshEntity(lying);
            }
        }

        void menu() {
            if (!(this.entity() instanceof DrinkMachineBlockEntity machine)) {
                return;
            }
            DrinkMenu.open(this.player, machine);
            String clicks = this.clicks(this.player, machine, 12);
            this.player.doCloseContainer();
            this.now = clicks;
        }

        /** The other player at the screen, open while the first one does what they do: clicked in as the game lets it, shut when it does not. */
        void meanwhile() {
            this.other.snapTo(this.at.getX() + 0.5, this.at.getY() + 4, this.at.getZ() + 0.5);
            if (this.other.containerMenu != this.other.inventoryMenu && !this.other.containerMenu.stillValid(this.other)) {
                this.other.doCloseContainer();
                this.now = "the other's screen shuts";
            } else if (!(this.entity() instanceof DrinkMachineBlockEntity machine)) {
                return;
            } else if (this.other.containerMenu == this.other.inventoryMenu) {
                DrinkMenu.open(this.other, machine);
                this.now = "the other opens the screen";
            } else {
                this.now = "the other's " + this.clicks(this.other, machine, 4);
            }
        }

        /** So many clicks of every kind in {@code who}'s open screen. */
        private String clicks(DrinkGameTests.Guest who, DrinkMachineBlockEntity machine, int many) {
            StringBuilder clicks = new StringBuilder("screen:");
            for (int id = this.random.nextInt(4); id > 0; id--) {
                who.containerMenu.clickMenuButton(who, 2 + this.random.nextInt(40)); // its tabs, the Liquids' too
            }
            ContainerInput[] kinds = {ContainerInput.PICKUP, ContainerInput.QUICK_MOVE, ContainerInput.SWAP, ContainerInput.PICKUP_ALL, ContainerInput.THROW};
            for (int i = 0; i < many; i++) {
                ContainerInput kind = kinds[this.random.nextInt(kinds.length)];
                int slot = this.random.nextInt(who.containerMenu.slots.size());
                if (this.random.nextInt(3) == 0) {
                    slot = this.random.nextInt(2) == 0 ? who.containerMenu.slots.size() - 1 - this.random.nextInt(3) : this.random.nextInt(Math.max(1, machine.layout().spots().size()));
                }
                int button = kind == ContainerInput.SWAP ? this.random.nextInt(9) : this.random.nextInt(2);
                who.containerMenu.clicked(slot, button, kind, who);
                clicks.append(' ').append(kind).append(slot).append('/').append(button);
                if (this.random.nextInt(4) == 0) {
                    DrinkMachineBlockEntity.serverTick(this.level, this.at, machine.getBlockState(), machine);
                }
            }
            return clicks.toString();
        }

        /** Written to a save and read back. */
        void saved() {
            BlockEntity entity = this.entity();
            if (entity == null) {
                return;
            }
            this.now = "saved and loaded";
            CompoundTag tag = entity.saveWithFullMetadata(this.level.registryAccess());
            BlockState state = entity.getBlockState();
            this.level.removeBlockEntity(this.at);
            BlockEntity again = BlockEntity.loadStatic(this.at, state, tag, this.level.registryAccess());
            this.level.setBlockEntity(again);
        }

        void taken() {
            this.now = "broken, holding " + this.holds();
            if (this.block instanceof TallMachineBlock && this.random.nextBoolean()) {
                this.level.destroyBlock(this.at.above(), true, this.player);
                this.level.destroyBlock(this.at, true, this.player);
            } else {
                this.level.destroyBlock(this.at, true, this.player);
            }
        }

        /** Taken up whole, as a rope or a Hand Truck takes it, and put down turned: nobody's screen is left open on what is gone. */
        void carried() {
            if (!this.level.getBlockState(this.at).is(Carrying.CARRIABLE)) {
                return;
            }
            this.now = "carried, holding " + this.holds();
            CarriedBlock load = Carrying.takeAnySize(this.level, this.at, this.player).orElse(null);
            if (load == null || !this.level.getBlockState(this.at).isAir()) {
                throw this.helper.assertionException(Component.literal(this.block + " would not be taken up; " + this.now));
            }
            if (this.other.containerMenu != this.other.inventoryMenu && this.other.containerMenu.stillValid(this.other)) {
                throw this.helper.assertionException(Component.literal(this.block + " is carried off, and its screen stays open"));
            }
            if (!Carrying.put(this.level, this.at, Rotation.getRandom(this.random), load, this.player).placed()) {
                throw this.helper.assertionException(Component.literal(this.block + " would not be put down; " + this.now));
            }
        }

        void gather() {
            for (ItemEntity lying : this.lying()) {
                ItemStack stack = lying.getItem().copy();
                if (this.player.getInventory().add(stack)) {
                    lying.discard();
                } else {
                    lying.setItem(stack);
                }
            }
            this.now = "gathered";
        }

        /** Set down again, from the hand. */
        void set() {
            this.gather();
            var inventory = this.player.getInventory();
            inventory.setSelectedSlot(0);
            for (ItemEntity lying : this.lying()) { // the inventory full: something put down for it
                if (lying.getItem().is(this.block.asItem())) {
                    ItemStack down = inventory.getItem(0);
                    inventory.setItem(0, lying.getItem().copy());
                    lying.setItem(down);
                    break;
                }
            }
            for (int i = 0; i < 36; i++) {
                if (inventory.getItem(i).is(this.block.asItem())) {
                    ItemStack item = inventory.getItem(i);
                    inventory.setItem(i, inventory.getItem(0));
                    inventory.setItem(0, item);
                    this.player.snapTo(this.at.getX() + 0.5, this.at.getY() + 4, this.at.getZ() + 0.5);
                    this.player.setShiftKeyDown(true); // a teapot is set down sneaking
                    this.player.gameMode.useItemOn(this.player, this.level, item, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atBottomCenterOf(this.at), Direction.UP, this.at.below(), false));
                    this.player.setShiftKeyDown(false);
                    break;
                }
            }
            this.now = "set down: " + this.level.getBlockState(this.at).getBlock();
            if (!this.level.getBlockState(this.at).is(this.block)) {
                throw this.helper.assertionException(Component.literal(this.block + " would not be set down; " + this.did));
            }
            if (this.block instanceof TallMachineBlock && this.level.getBlockState(this.at).getValue(TallMachineBlock.HALF) != DoubleBlockHalf.LOWER) {
                throw this.helper.assertionException(Component.literal(this.block + " stands on its head"));
            }
        }
    }
}
