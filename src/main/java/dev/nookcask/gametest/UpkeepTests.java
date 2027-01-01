package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nookcask.NookCask;
import dev.nookcask.bar.BackBarShelfBlock;
import dev.nookcask.bar.BarCounterBlock;
import dev.nookcask.bar.KegBlock;
import dev.nookcask.bar.KegBlockEntity;
import dev.nookcask.bar.StemwareRackBlock;
import dev.nookcask.bar.WineRackBlock;
import dev.nookcask.brewery.BrewKettleBlockEntity;
import dev.nookcask.brewery.MaltKilnBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.crops.TeaBushBlock;
import dev.nookcask.crops.TrellisPostBlock;
import dev.nookcask.crops.TrellisWiresBlock;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkRegistries;
import dev.nookworks.block.FertileSoilBlock;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineAlerts;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** What the machines and plants do alike, held to it: where one of them had gone its own way without meaning to. */
final class UpkeepTests {
    private UpkeepTests() {}

    static void register() {
        test("upkeep_the_wrong_thing_in_hand_gets_a_word", UpkeepTests::theWrongThing);
        test("upkeep_an_unlock_goes_with_its_recipe", UpkeepTests::unlocksGoWithTheirRecipes);
        test("upkeep_a_signal_and_a_bell_reach_a_tall_machine_at_its_top", UpkeepTests::heardAtTheTop);
        test("upkeep_hops_grow_in_nourished_soil", UpkeepTests::nourishedHops);
        test("upkeep_short_of_water_a_machine_waits", UpkeepTests::shortOfWater);
        test("upkeep_a_cutting_says_what_ground_it_wants", UpkeepTests::cuttingSaysWhy);
        test("upkeep_every_part_is_found_by_a_look", UpkeepTests::partsAreSeen);
        test("upkeep_every_hook_finds_its_place", UpkeepTests::hooksFindTheirPlaces);
        test("upkeep_every_block_turns_as_it_is_drawn", UpkeepTests::blocksTurn);
        test("upkeep_a_bar_turned_or_mirrored_still_fits_together", UpkeepTests::copiesFit);
        test("upkeep_every_block_is_picked_and_has_its_tool", UpkeepTests::pickedAndMined);
        test("upkeep_what_keeps_a_liquid_is_not_lost", UpkeepTests::keepersKeep);
    }

    /** Broken no sooner by any tool than by a hand: glass, a cheese and low bushes, as vanilla's glass, cake and sweet berry bush, and a wire. */
    private static final Set<String> BY_HAND = Set.of("beer_mug", "whisky_glass", "shot_glass", "standing_bottles", "cheese_wheel", "coffee_shrub", "tea_bush", "trellis_wires");

    /** Each block is picked (the middle button) as an item, whatever its state, and what takes time to break has a tool that breaks it sooner. */
    private static void pickedAndMined(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        TreeSet<String> wrong = new TreeSet<>();
        for (var entry : DrinkRegistries.BLOCKS.getEntries()) {
            Block block = entry.get();
            String name = entry.getId().getPath();
            if (block instanceof net.minecraft.world.level.block.LiquidBlock) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                for (boolean data : new boolean[] {false, true}) {
                    if (!name.equals("standing_bottles") && state.getCloneItemStack(pos, helper.getLevel(), data, player).isEmpty()) { // (one of its bottles)
                        wrong.add(name + ": nothing is picked");
                    }
                }
                if (state.getDestroySpeed(helper.getLevel(), pos) > 0 && BY_HAND.contains(name) != Stream.of(Items.IRON_PICKAXE, Items.IRON_AXE,
                        Items.IRON_SHOVEL, Items.IRON_HOE, Items.SHEARS).noneMatch(tool -> new ItemStack(tool).getDestroySpeed(state) > 1.0F)) {
                    wrong.add(name + ": a tool for it is " + (BY_HAND.contains(name) ? "not meant" : "wanting"));
                }
            }
        }
        check(helper, wrong.isEmpty(), wrong.size() + ": " + wrong);
        helper.succeed();
    }

    /**
     * Whatever keeps its liquid in its item when broken drops to an empty hand, its drink in it, and stands any explosion and fire (the user, 2026-10-01, of
     * Nookworks' tanks: its docs/decisions/liquids.md): ours had wanted a pickaxe, and a creeper took a full tank or an hour-old cask.
     */
    private static void keepersKeep(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        player.getAbilities().invulnerable = true;
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 1, 3);
        BlockPos abs = helper.absolutePos(at);
        TreeSet<String> kept = new TreeSet<>();
        for (var entry : DrinkRegistries.BLOCKS.getEntries()) {
            String name = entry.getId().getPath();
            helper.setBlock(at, entry.get().defaultBlockState());
            BlockEntity standing = level.getBlockEntity(abs);
            boolean keg = standing instanceof KegBlockEntity;
            if (!keg && !(standing instanceof DrinkMachineBlockEntity machine && !machine.tanks().isEmpty())) {
                helper.setBlock(at, Blocks.AIR);
                continue;
            }
            Tanks.set(keg ? ((KegBlockEntity) standing).tank() : ((DrinkMachineBlockEntity) standing).tanks().getFirst().handler(), DrinkLiquids.fluid(Liquid.WHISKY), 750);
            level.explode(null, abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() - 0.6, 2.0F, Level.ExplosionInteraction.TNT);
            check(helper, level.getBlockEntity(abs) == standing, name + ": still there after an explosion beside it");
            BlockState state = level.getBlockState(abs);
            check(helper, player.hasCorrectToolForDrops(state), name + ": no tool needed for it");
            check(helper, state.getIgniteOdds(level, abs, Direction.UP) == 0 && state.getBurnOdds(level, abs, Direction.UP) == 0 && !state.ignitedByLava(), name + ": no fire takes it");
            player.gameMode.destroyBlock(abs);
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3), drop -> drop.getItem().is(entry.get().asItem()));
            check(helper, drops.size() == 1 && drops.getFirst().getItem().getCount() == 1 && (keg ? drops.getFirst().getItem().get(ModDataComponents.FLUID_CONTENTS.get()) != null
                    : drops.getFirst().getItem().get(ModDataComponents.HELD_FLUIDS.get()) != null), name + ": drops itself once to an empty hand, its drink in it: " + drops);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(6)).forEach(ItemEntity::discard);
            kept.add(name);
        }
        check(helper, kept.size() == 13, "all thirteen that hold a liquid: " + kept);
        helper.succeed();
    }

    // ---- copied turned or mirrored (a structure block, /place template, a building tool) ----

    /** What stands the same way however a copy is turned: a wheel of cheese, as vanilla's cake. */
    private static final Set<String> UNTURNED = Set.of("cheese_wheel");

    /**
     * Each state of each block, turned and mirrored: four quarter turns and two mirrors lead back to it, and its shape turns along. (Not in a
     * mirror: a machine's handle stays at its right, as nothing of vanilla's is drawn the other way round.)
     */
    private static void blocksTurn(GameTestHelper helper) {
        TreeSet<String> wrong = new TreeSet<>();
        int states = 0;
        for (var entry : DrinkRegistries.BLOCKS.getEntries()) {
            String name = entry.getId().getPath();
            for (BlockState state : entry.get().getStateDefinition().getPossibleStates()) {
                states++;
                BlockState turned = state;
                for (int i = 0; i < 4; i++) {
                    turned = turned.rotate(Rotation.CLOCKWISE_90);
                }
                if (turned != state || state.rotate(Rotation.CLOCKWISE_90).rotate(Rotation.COUNTERCLOCKWISE_90) != state
                        || state.rotate(Rotation.CLOCKWISE_90).rotate(Rotation.CLOCKWISE_90) != state.rotate(Rotation.CLOCKWISE_180)) {
                    wrong.add(name + ": turned right round it is another");
                }
                for (Mirror mirror : Mirror.values()) {
                    if (state.mirror(mirror).mirror(mirror) != state) {
                        wrong.add(name + ": mirrored twice, " + mirror + ", it is another");
                    }
                }
                if (UNTURNED.contains(name) || state.hasOffsetFunction()) {
                    continue;
                }
                List<AABB> shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs();
                if (differs(shape.stream().map(box -> new AABB(1 - box.minZ, box.minY, box.minX, 1 - box.maxZ, box.maxY, box.maxX)).toList(), state.rotate(Rotation.CLOCKWISE_90))) {
                    wrong.add(name + ": its shape does not turn with it");
                }
            }
        }
        check(helper, wrong.isEmpty() && states > 1_000, states + " states; " + String.join("; ", wrong));
        helper.succeed();
    }

    private static boolean differs(List<AABB> boxes, BlockState state) {
        VoxelShape wanted = boxes.stream().map(Shapes::create).reduce(Shapes.empty(), Shapes::or);
        return Shapes.joinIsNotEmpty(wanted, state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), BooleanOp.NOT_SAME);
    }

    /**
     * A bar round a corner, shelves and racks in rows, a trellis, tea bushes, a Keg on a pipe and a Crusher-Destemmer at a Motor, copied each way round and in a
     * mirror: every block of the copy, asked what its neighbours make of it, stays as it is - the end of a counter is still at its end.
     */
    private static void copiesFit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos from = helper.absolutePos(new BlockPos(0, 1, 0));
        Vec3i size = new Vec3i(4, 4, 4);
        BlockState counter = DrinkBar.COUNTERS.get("oak").get().defaultBlockState();
        Map<BlockPos, BlockState> bar = new java.util.LinkedHashMap<>();
        // a floor of soil, the counter along the north and down the east side
        for (BlockPos at : BlockPos.betweenClosed(0, 0, 0, 3, 0, 3)) {
            bar.put(at.immutable(), Blocks.DIRT.defaultBlockState());
        }
        for (int x = 0; x < 4; x++) {
            bar.put(new BlockPos(x, 1, 0), counter.setValue(BarCounterBlock.FACING, Direction.NORTH));
        }
        bar.put(new BlockPos(3, 1, 1), counter.setValue(BarCounterBlock.FACING, Direction.EAST));
        bar.put(new BlockPos(3, 1, 2), counter.setValue(BarCounterBlock.FACING, Direction.EAST));
        // over it shelves and racks, two of each side by side
        for (int x = 0; x < 2; x++) {
            bar.put(new BlockPos(x, 2, 0), DrinkBar.BACK_BAR_SHELVES.get("oak").get().defaultBlockState().setValue(BackBarShelfBlock.FACING, Direction.SOUTH));
            bar.put(new BlockPos(x + 2, 2, 0), DrinkBar.WINE_RACKS.get("oak").get().defaultBlockState().setValue(WineRackBlock.FACING, Direction.NORTH));
        }
        for (int z = 1; z < 3; z++) {
            bar.put(new BlockPos(3, 3, z), Blocks.STONE.defaultBlockState());
            bar.put(new BlockPos(3, 2, z), DrinkBar.STEMWARE_RACKS.get("oak").get().defaultBlockState().setValue(StemwareRackBlock.AXIS, Direction.Axis.Z));
        }
        // a Keg on a pipe, a Crusher-Destemmer at a Motor, posts with their wires, and tea bushes grown together
        bar.put(new BlockPos(0, 1, 1), DrinkBar.KEG.get().defaultBlockState().setValue(KegBlock.FACING, Direction.WEST));
        bar.put(new BlockPos(1, 1, 1), ModBlocks.COPPER_PIPE.get().defaultBlockState());
        bar.put(new BlockPos(1, 2, 1), DrinkMachines.CRUSHER_DESTEMMER.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.SOUTH));
        bar.put(new BlockPos(2, 2, 1), dev.nookworks.registry.ModOil.MOTOR.get().defaultBlockState().setValue(dev.nookworks.block.MotorBlock.FACING, Direction.WEST));
        for (int x = 0; x < 3; x++) {
            for (DoubleBlockHalf half : DoubleBlockHalf.values()) {
                bar.put(new BlockPos(x, half == DoubleBlockHalf.UPPER ? 2 : 1, 3), x == 1
                        ? DrinkCrops.TRELLIS_WIRES.get().defaultBlockState().setValue(TrellisWiresBlock.AXIS, Direction.Axis.X).setValue(TrellisWiresBlock.HALF, half)
                        : DrinkCrops.TRELLIS_POST.get().defaultBlockState().setValue(TrellisPostBlock.HALF, half));
            }
        }
        for (int x = 0; x < 3; x++) {
            bar.put(new BlockPos(x, 1, 2), DrinkCrops.TEA_BUSH.get().defaultBlockState().setValue(TeaBushBlock.AGE, 3));
        }
        bar.forEach((at, state) -> level.setBlock(from.offset(at), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        for (int i = 0; i < 3; i++) { // (what one becomes tells the next)
            bar.keySet().forEach(at -> level.setBlock(from.offset(at), Block.updateFromNeighbourShapes(level.getBlockState(from.offset(at)), level, from.offset(at)),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        }
        Map<BlockPos, BlockState> stands = new java.util.LinkedHashMap<>();
        bar.keySet().forEach(at -> stands.put(at, level.getBlockState(from.offset(at))));
        check(helper, stands.values().stream().noneMatch(BlockState::isAir), "all of it stands: " + stands);
        long joined = stands.entrySet().stream().filter(here -> here.getValue() != bar.get(here.getKey())).count();
        check(helper, joined >= 12, "and is joined up: " + joined + " of " + stands);
        StructureTemplate template = StructureTemplate.createFromWorld(level, from, size, "?", false, List.of());
        BlockPos to = helper.absolutePos(new BlockPos(0, 1, 0));
        List<String> wrong = new ArrayList<>();
        for (Mirror mirror : Mirror.values()) {
            for (Rotation rotation : Rotation.values()) {
                for (BlockPos at : BlockPos.betweenClosed(to, to.offset(3, 3, 3))) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                }
                BlockPos corner = template.getZeroPositionWithTransform(to, mirror, rotation);
                template.placeInWorld(level, corner, corner, new StructurePlaceSettings().setMirror(mirror).setRotation(rotation).setKnownShape(true), level.getRandom(),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                int there = 0;
                for (BlockPos at : BlockPos.betweenClosed(to, to.offset(3, 3, 3))) {
                    BlockState state = level.getBlockState(at), asked = Block.updateFromNeighbourShapes(state, level, at);
                    there += state.isAir() ? 0 : 1;
                    if (asked != state) {
                        wrong.add(mirror + " " + rotation + ": " + state + " would be " + asked);
                    }
                }
                check(helper, there == stands.size(), mirror + " " + rotation + ": all of it is copied, " + there);
            }
        }
        check(helper, wrong.isEmpty(), wrong.size() + ": " + String.join("; ", wrong.subList(0, Math.min(6, wrong.size()))));
        helper.succeed();
    }

    // ---- the hooks into other classes (mixin/) ----

    /**
     * Each of our hooks finds what it goes into. One that finds nothing is left out without a word, and those into client classes no other test
     * would miss: a test server has none of them. So they are looked up in the classes as they lie in the jars.
     */
    private static void hooksFindTheirPlaces(GameTestHelper helper) {
        JsonObject config;
        try (InputStream in = Objects.requireNonNull(resource("nookcask.mixins.json"), "the list of our hooks")) {
            config = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<String> lost = new ArrayList<>();
        int hooks = 0;
        for (String side : List.of("mixins", "client")) {
            for (JsonElement named : config.getAsJsonArray(side)) {
                String mixin = named.getAsString();
                ClassNode ours = read("dev/nookcask/mixin/" + mixin);
                ClassNode into = read(target(ours));
                for (MethodNode method : ours.methods) {
                    for (AnnotationNode hook : annotations(method.visibleAnnotations, method.invisibleAnnotations)) {
                        if (!(value(hook, "method") instanceof List<?> places)) {
                            continue; // no injector: a @Shadow or an @Invoker stops the game by itself when it finds nothing
                        }
                        AnnotationNode at = (AnnotationNode) (value(hook, "at") instanceof List<?> several ? several.getFirst() : value(hook, "at"));
                        for (Object place : places) {
                            hooks++;
                            List<MethodNode> found = into.methods.stream().filter(there -> place.equals(there.name) || place.equals(there.name + there.desc)).toList();
                            if (found.isEmpty()) {
                                lost.add(mixin + " finds no " + place + " in " + into.name);
                            } else if (found.stream().noneMatch(there -> calls(there, at))) {
                                lost.add(mixin + ": " + place + " in " + into.name + " does not call " + value(at, "target"));
                            }
                        }
                    }
                }
            }
        }
        check(helper, lost.isEmpty() && hooks >= 11, hooks + " hooks; " + lost);
        helper.succeed();
    }

    /** Whether {@code there} has what {@code at} asks for: any method its head and its return, one that is to call something that call. */
    private static boolean calls(MethodNode there, AnnotationNode at) {
        if (!"INVOKE".equals(value(at, "value"))) {
            return true;
        }
        String target = (String) value(at, "target");
        for (AbstractInsnNode step : there.instructions) {
            if (step instanceof MethodInsnNode call && target.equals("L" + call.owner + ";" + call.name + call.desc)) {
                return true;
            }
        }
        return false;
    }

    private static String target(ClassNode mixin) {
        for (AnnotationNode found : annotations(mixin.visibleAnnotations, mixin.invisibleAnnotations)) {
            if (found.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")) {
                return value(found, "targets") instanceof List<?> names ? ((String) names.getFirst()).replace('.', '/')
                        : ((Type) ((List<?>) Objects.requireNonNull(value(found, "value"))).getFirst()).getInternalName();
            }
        }
        throw new IllegalStateException(mixin.name + " is no mixin");
    }

    private static List<AnnotationNode> annotations(@Nullable List<AnnotationNode> seen, @Nullable List<AnnotationNode> unseen) {
        List<AnnotationNode> all = new ArrayList<>(seen == null ? List.of() : seen);
        all.addAll(unseen == null ? List.of() : unseen);
        return all;
    }

    private static @Nullable Object value(AnnotationNode annotation, String key) {
        for (int i = 0; annotation.values != null && i < annotation.values.size(); i += 2) {
            if (annotation.values.get(i).equals(key)) {
                return annotation.values.get(i + 1);
            }
        }
        return null;
    }

    private static ClassNode read(String name) {
        try (InputStream in = Objects.requireNonNull(resource(name + ".class"), name)) {
            ClassNode node = new ClassNode();
            new ClassReader(in.readAllBytes()).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static @Nullable InputStream resource(String path) {
        return UpkeepTests.class.getClassLoader().getResourceAsStream(path);
    }

    // ---- helpers, as LineTests' and CropTests' ----

    private static DrinkMachineBlockEntity place(GameTestHelper helper, BlockPos at, DrinkMachineBlock block) {
        BlockState state = block.defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH);
        helper.setBlock(at.above(), Blocks.AIR);
        helper.setBlock(at, state);
        if (block instanceof TallMachineBlock) {
            helper.setBlock(at.above(), state.setValue(TallMachineBlock.HALF, DoubleBlockHalf.UPPER));
        }
        return (DrinkMachineBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(at));
    }

    private static void run(GameTestHelper helper, DrinkMachineBlockEntity machine, int n) {
        for (int i = 0; i < n; i++) {
            DrinkMachineBlockEntity.serverTick(helper.getLevel(), machine.getBlockPos(), machine.getBlockState(), machine);
        }
    }

    /** The player uses {@code held} on the top of the block at {@code at}. */
    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos at, ItemStack held) {
        BlockPos abs = helper.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
    }

    /** What is a step too early for a machine, or past it, gets a word in place of the machine's screen; what it takes gets none. */
    private static void theWrongThing(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        record Case(Block machine, Item wrong, String word, Item right) {}
        for (Case one : List.of(
                new Case(DrinkMachines.BASKET_PRESS.get(), DrinkCrops.MERLOT.grapes().get(), "nookcask.basket_press.crush_first", DrinkCrops.CHARDONNAY.grapes().get()),
                new Case(DrinkMachines.MALT_KILN.get(), DrinkMachines.MALT.get(), "nookcask.malt_kiln.malted", DrinkCrops.BARLEY_GRAIN.get()),
                new Case(DrinkMachines.BREW_KETTLE.get(), DrinkCrops.BARLEY_GRAIN.get(), "nookcask.brew_kettle.malt_first", DrinkMachines.MALT_GRIST.get()),
                new Case(DrinkMachines.BREW_KETTLE.get(), DrinkMachines.MALT.get(), "nookcask.brew_kettle.grind_first", DrinkMachines.MALT_GRIST.get()))) {
            helper.setBlock(at, one.machine());
            DrinkMachineBlockEntity machine = helper.getBlockEntity(at, DrinkMachineBlockEntity.class);
            Component said = machine.refuses(new ItemStack(one.wrong()));
            check(helper, said != null && said.getContents() instanceof TranslatableContents text && text.getKey().equals(one.word()),
                    one.machine() + " to " + one.wrong() + ": " + said);
            check(helper, !machine.takes(new ItemStack(one.wrong())), one.machine() + " does not take " + one.wrong());
            check(helper, machine.refuses(new ItemStack(one.right())) == null && machine.takes(new ItemStack(one.right())), one.machine() + " takes " + one.right());
        }
        // white grapes in the press and red ones in the hand: its handle turns, and the red ones are not lost
        helper.setBlock(at, DrinkMachines.BASKET_PRESS.get());
        DrinkMachineBlockEntity press = helper.getBlockEntity(at, DrinkMachineBlockEntity.class);
        press.giveIn(new ItemStack(DrinkCrops.CHARDONNAY.grapes().get(), 4));
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCrops.MERLOT.grapes().get(), 3));
        DrinkMachineBlock block = (DrinkMachineBlock) DrinkMachines.BASKET_PRESS.get();
        BlockPos abs = helper.absolutePos(at);
        Vec3 onHandle = null;
        for (int y = 15; y >= 0 && onHandle == null; y--) {
            for (int x = 0; x < 16 && onHandle == null; x++) {
                Vec3 spot = new Vec3(abs.getX() + (x + 0.5) / 16, abs.getY() + (y + 0.5) / 16, abs.getZ() + 0.5);
                var part = block.partAt(abs, press.getBlockState(), spot);
                onHandle = part != null && part.use() == DrinkMachineBlock.Use.HANDLE ? spot : null;
            }
        }
        check(helper, onHandle != null, "the press has a handle");
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(onHandle, Direction.UP, abs, false));
        check(helper, press.done() == 1 && player.getMainHandItem().getCount() == 3, "turned with red grapes in hand: " + press.done());
        helper.succeed();
    }

    // ---- J-0 ----

    /**
     * J-0 (S1). A recipe held by a condition has its recipe-book unlock held by the same one. In 26.4 an unlock names its recipe as a
     * registry holder: with the recipe left out and the unlock not, the holder is never bound, and no world loads. On 1afa523 thirteen
     * unlocks have none of it, in the working tree of 08:49 seventeen. (Every part of Nookworks is on in our test runs, so nothing else shows it.)
     */
    private static void unlocksGoWithTheirRecipes(GameTestHelper helper) {
        Map<String, JsonObject> recipes = ourFiles(helper, "recipe");
        List<String> apart = new ArrayList<>();
        ourFiles(helper, "advancement/recipes").forEach((path, unlock) -> {
            for (JsonElement name : unlock.getAsJsonObject("rewards").getAsJsonArray("recipes")) {
                JsonObject recipe = recipes.get(name.getAsString());
                if (recipe == null || !Objects.equals(recipe.get("neoforge:conditions"), unlock.get("neoforge:conditions"))) {
                    apart.add(name.getAsString());
                }
            }
        });
        check(helper, apart.isEmpty(), "unlocks without their recipe's condition: " + apart);
        helper.succeed();
    }

    /** Our data files in {@code folder}, by the id each is loaded under. */
    private static Map<String, JsonObject> ourFiles(GameTestHelper helper, String folder) {
        Map<String, JsonObject> files = new HashMap<>();
        helper.getLevel().getServer().getResourceManager()
                .listResources(folder, id -> id.getNamespace().equals(NookCask.MODID) && id.getPath().endsWith(".json"))
                .forEach((id, file) -> files.put(NookCask.MODID + ":" + id.getPath().substring(folder.length() + 1, id.getPath().length() - 5), json(file)));
        return files;
    }

    private static JsonObject json(Resource file) {
        try (var reader = file.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---- J-1 ----

    /**
     * J-1 (S2). A redstone block beside the upper half of a Fermentation Tank or a Pot Still - the half at eye level - holds the
     * machine as one at its foot does, and what a Machine Bell set there reads is the machine's state. Before its mend the tank ferments
     * on, and MachineAlerts.at finds no machine at the upper half.
     */
    private static void heardAtTheTop(GameTestHelper helper) {
        List<String> deaf = new ArrayList<>();
        for (DrinkMachineBlock block : List.<DrinkMachineBlock>of(DrinkMachines.FERMENTATION_TANK.get(), DrinkMachines.POT_STILL.get())) {
            boolean still = block == DrinkMachines.POT_STILL.get();
            BlockPos at = new BlockPos(still ? 5 : 1, 2, 3);
            if (still) {
                helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
            }
            DrinkMachineBlockEntity machine = place(helper, at, block);
            Tanks.set(machine.tanks().get(0).handler(), DrinkLiquids.fluid(still ? Liquid.WASH : Liquid.RED_MUST), 1_500);
            run(helper, machine, 2);
            check(helper, MachineAlerts.statusOf(machine) == MachineStatus.RUNNING, block + " works, no signal near: " + machine.said());
            helper.setBlock(at.above().north(), Blocks.REDSTONE_BLOCK);
            run(helper, machine, 2);
            if (MachineAlerts.statusOf(machine) != MachineStatus.REDSTONE) {
                deaf.add(block + ": a signal at its top does not hold it");
            }
            // the same said of the bell, whatever the signal did: the state read at the top is the machine's
            BlockEntity top = MachineAlerts.at(helper.getLevel(), helper.absolutePos(at.above()));
            if (top == null || MachineAlerts.statusOf(top) != MachineAlerts.statusOf(machine)) {
                deaf.add(block + ": a Machine Bell at its top hears no machine");
            }
            // and gone again, it goes on
            helper.setBlock(at.above().north(), Blocks.AIR);
            run(helper, machine, 2);
            check(helper, MachineAlerts.statusOf(machine) == MachineStatus.RUNNING, block + " goes on without it: " + machine.said());
        }
        check(helper, deaf.isEmpty(), String.join("; ", deaf));
        helper.succeed();
    }

    // ---- J-2 ----

    /**
     * J-2 (S3). A Hop Pole is set up in tilled Nourished Soil and a rhizome grows up it, as barley, the spices and Nookworks' corn
     * grow there. Before its mend the pole is refused without a word (tilled soil is 15 pixels high, and #nookcask:supports_hops
     * names farmland only).
     */
    private static void nourishedHops(GameTestHelper helper) {
        BlockPos soil = new BlockPos(2, 1, 2);
        helper.setBlock(soil, ModBlocks.FERTILE_SOIL.get().defaultBlockState().setValue(FertileSoilBlock.TILLED, true));
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        use(helper, player, soil, new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
        check(helper, helper.getBlockState(soil.above()).is(DrinkCrops.HOP_POLE.get())
                && helper.getBlockState(soil.above(2)).is(DrinkCrops.HOP_POLE.get()), "a pole in tilled Nourished Soil: " + helper.getBlockState(soil.above()));
        use(helper, player, soil.above(), new ItemStack(DrinkCrops.HOP_RHIZOME.get()));
        check(helper, helper.getBlockState(soil.above()).is(DrinkCrops.HOP_BINE.get()), "and hops up it: " + helper.getBlockState(soil.above()));
        check(helper, helper.getBlockState(soil).getValue(FertileSoilBlock.TILLED), "the bed stays tilled");
        helper.succeed();
    }

    // ---- J-3 ----

    /**
     * J-3 (S3). What a tank filled by a pipe or a bucket lacks is LOW_WATER, which waits (600 ticks before a bell rings), not
     * NO_WATER, a pump's want of a source (40 ticks). Before its mend all three say NO_WATER.
     */
    private static void shortOfWater(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        dry(helper, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.GRAIN, new ItemStack(DrinkMachines.MALT_GRIST.get(), 4), wrong);
        dry(helper, DrinkMachines.MALT_KILN.get(), MaltKilnBlockEntity.INPUT, new ItemStack(DrinkCrops.BARLEY_GRAIN.get(), 4), wrong);
        dry(helper, DrinkCafe.SAMOVAR.get(), SamovarBlockEntity.LEAVES, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get(), 4), wrong);
        check(helper, wrong.isEmpty(), "short of water, to be waited for: " + wrong);
        helper.succeed();
    }

    private static void dry(GameTestHelper helper, DrinkMachineBlock block, int slot, ItemStack work, List<String> wrong) {
        DrinkMachineBlockEntity machine = place(helper, new BlockPos(3, 1, 3), block);
        machine.setItem(slot, work);
        run(helper, machine, 2);
        MachineStatus status = MachineAlerts.statusOf(machine);
        if (status == null || !status.alerts() || !status.waits()) {
            wrong.add(block + " says " + status);
        }
    }

    // ---- J-4 ----

    /**
     * J-4 (S3). Wires strung over stone: the cutting used on them says what ground it wants, as the rhizome does on a pole that
     * stands on grass. Before its mend nothing happens and nothing is said.
     */
    private static void cuttingSaysWhy(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos ground = new BlockPos(2, 1, 2);
        helper.setBlock(ground, Blocks.STONE);
        DrinkCrops.TRELLIS_WIRES.get().string(helper.getLevel(), helper.absolutePos(ground.above()), Direction.Axis.X);
        said.clear();
        use(helper, player, ground.above(), new ItemStack(DrinkCrops.MERLOT.cutting().get()));
        check(helper, helper.getBlockState(ground.above()).is(DrinkCrops.TRELLIS_WIRES.get()), "no vine in stone");
        check(helper, said.size() == 1, "and a line to say so: " + said);
        helper.succeed();
    }

    // ---- J-6 ----

    /**
     * J-6 (S4, the tests). Each part a machine tells from the rest (handle, cup, button, a hopper of its own) is found by some look a
     * standing or a sneaking player can take at it - not by a point made up in a test. On 1afa523 it names the Samovar's cup
     * (I-1) and the Bottler's filler (I-8).
     */
    private static void partsAreSeen(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        BlockPos abs = helper.absolutePos(at);
        List<String> hidden = new ArrayList<>();
        for (DrinkMachineBlock block : ScreenTests.machines()) {
            place(helper, at, block);
            boolean tall = block instanceof TallMachineBlock;
            BlockState foot = helper.getBlockState(at);
            // every part there is, by asking at each half pixel (facing north a place in the block is a place in the world)
            TreeSet<String> left = new TreeSet<>();
            for (double x = -4; x <= 20; x += 0.5) {
                for (double y = 0; y <= (tall ? 32 : 16); y += 0.5) {
                    for (double z = -4; z <= 20; z += 0.5) {
                        DrinkMachineBlock.Part part = block.partAt(abs, foot, new Vec3(abs.getX() + x / 16, abs.getY() + y / 16, abs.getZ() + z / 16));
                        if (part != null) {
                            left.add(part.use() + " " + part.aim());
                        }
                    }
                }
            }
            seen(helper, block, abs, left);
            left.forEach(part -> hidden.add(block + ": " + part));
        }
        check(helper, hidden.isEmpty(), "parts no look finds: " + hidden);
        helper.succeed();
    }

    /** Takes out of {@code left} what looks from before it, from its sides and from over it land on; stops when none is left. */
    private static void seen(GameTestHelper helper, DrinkMachineBlock block, BlockPos abs, TreeSet<String> left) {
        double[][] stands = {{8, -24}, {-8, -20}, {24, -20}, {8, -10}, {36, 8}, {-20, 8}, {30, -10}, {-14, -10}, {8, 36}};
        for (double[] stand : stands) {
            for (double height : new double[] {1.62 * 16, 1.27 * 16, 2.62 * 16}) { // standing, sneaking, on a block
                Vec3 eye = new Vec3(stand[0], height, stand[1]);
                for (double x = -1; x <= 17; x += 1) {
                    for (double y = 0.5; y <= (block instanceof TallMachineBlock ? 31.5 : 16); y += 1) {
                        for (double z = -1; z <= 17; z += 3) {
                            if (left.isEmpty()) {
                                return;
                            }
                            BlockHitResult hit = DrinkGameTests.look(helper, abs, Direction.NORTH, eye, new Vec3(x, y, z));
                            BlockPos on = hit.getBlockPos();
                            if (DrinkGameTests.on(hit, abs) || block instanceof TallMachineBlock && DrinkGameTests.on(hit, abs.above())) {
                                DrinkMachineBlock.Part part = block.partAt(on, helper.getLevel().getBlockState(on), hit.getLocation());
                                if (part != null) {
                                    left.remove(part.use() + " " + part.aim());
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
