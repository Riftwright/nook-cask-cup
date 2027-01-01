package dev.nookcask.machine;

import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

import org.jspecify.annotations.Nullable;

import dev.nookcask.bar.ShownSlotsBlockEntity;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.registry.DrinkParticles;
import dev.nookworks.block.MachineBlock;
import dev.nookworks.machine.Crankable;
import dev.nookworks.fluid.PipePorts;
import dev.nookworks.machine.Drive;
import dev.nookworks.machine.HandTurns;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import dev.nooktech.shaft.ShaftLine;
import dev.nookworks.rope.HeldClick;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A drink machine's block: it faces the player who sets it down, shows a lamp state while it works ({@link #RUNNING}:
 * a fire's glow, steam), and is worked where it is clicked (the user, 2026-12-20):
 * <ul>
 * <li>a bucket or bottle pours in or draws out ({@link Pouring});</li>
 * <li>what it works on goes in from the hand, a whole stack at a time, or sneaking one of it ({@link OneAtATime});</li>
 * <li>its handle, if it has one, goes round when it is clicked (or a Nookworks Motor turns it);</li>
 * <li>an empty cup is set under its spout, if it has one, its button there pressed, and the full cup taken in the hand
 * ({@link CupStand});</li>
 * <li>an empty hand takes up what it has made, where that is seen to lie: the bottle under its valve, the leaves on its table;</li>
 * <li>a sneaking empty hand takes out what the part it is aimed at holds ({@link Part}), else what it has made, then what
 * it was given;</li>
 * <li>anywhere else, or with anything else in hand, its screen opens ({@link DrinkMenu}).</li>
 * </ul>
 * <p>
 * A Nookworks pipe joined to it shows a port where the machine's body stands back from the block's face
 * ({@link #portSides}, Nookworks' {@link PipePorts}), so the pipe meets the machine instead of ending in the air (the
 * user, 2026-12-09: 「パイプも綺麗に繋がるように」).
 */
public abstract class DrinkMachineBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty RUNNING = MachineBlockEntity.RUNNING;

    protected DrinkMachineBlock(Properties properties) {
        super(properties);
        BlockState state = this.stateDefinition.any().setValue(FACING, Direction.NORTH);
        if (this.showsRunning()) {
            state = state.setValue(RUNNING, false);
        }
        if (this.cranked()) {
            state = state.setValue(Drive.PROPERTY, Drive.NONE);
        }
        this.registerDefaultState(this.extraDefaults(PipePorts.none(state)));
    }

    private static final Direction[] NO_PORTS = {};
    /** Every side: a machine that holds liquid, its pipes' ports drawn where its model says (the blockstate). */
    protected static final Direction[] PIPED = Direction.values();
    /** Every side but the top or the foot, where the machine is flush with the block's face and no neck is drawn. */
    protected static final Direction[] PIPED_NOT_UP = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    protected static final Direction[] PIPED_NOT_DOWN = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    /**
     * The world sides a joined pipe shows a port on: all of a machine's that holds liquid, since a pipe joins it at any
     * (none by default; tools/models/ports.py has the necks, and leaves out a side flush with the block's face). Asked while the block state is made, before a constructor's fields are
     * set: a constant.
     */
    protected Direction[] portSides() {
        return NO_PORTS;
    }

    /**
     * Whether its work is seen on its block ({@link #RUNNING}: a light, a glow, steam, bubbles). A machine that shows none
     * says no: each such property doubles a block's states, and each change of it has the chunk drawn again. A constant, as
     * {@link #portSides}.
     */
    protected boolean showsRunning() {
        return true;
    }

    /** Whether a pipe stands where its handle on the east side (facing north) would go round: then no handle is drawn. */
    public boolean handlePiped(BlockState state) {
        if (this.drivenVertically()) {
            return false;
        }
        var port = PipePorts.PORTS.get(state.getValue(FACING).getClockWise());
        return state.hasProperty(port) && state.getValue(port);
    }

    /** The defaults of the properties a machine adds ({@link #addProperties}). */
    protected BlockState extraDefaults(BlockState state) {
        return state;
    }

    /** More properties of a machine's own. */
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {}

    /** Whether the handle's drive comes from above or below (a vertical spindle), not from a side. */
    protected boolean drivenVertically() {
        return false;
    }

    @Override
    protected final void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        if (this.showsRunning()) {
            builder.add(RUNNING);
        }
        if (this.cranked()) {
            builder.add(Drive.PROPERTY);
        }
        PipePorts.add(builder, this.portSides());
        this.addProperties(builder);
    }

    /**
     * Marks a machine worked by a handle, so driven by a Nookworks Motor or Drive Wheel beside it too: its block state has
     * a {@link Drive}. (A mark on the class, not a flag: the block state is made before a constructor's fields are set.)
     */
    public interface Cranked {}

    private boolean cranked() {
        return this instanceof Cranked;
    }

    /**
     * Whether a drive on world side {@code side} meets what turns in this machine, as it stands ({@link Crankable#drivenFrom}):
     * any side by default (above or below, {@link #drivenVertically}). A machine whose work turns on a shaft one way -
     * rollers, a drum - is met only at that shaft's ends, as Nookworks' Hand Quern only from above or below (the user,
     * 2026-10-10: a shaft from the side met nothing).
     */
    public boolean drivenFrom(BlockState state, Direction side) {
        return side.getAxis().isVertical() == this.drivenVertically();
    }

    /**
     * The drive that turns it, as Nookworks' {@link Drive#at} finds one but only on a side it is {@link #drivenFrom}: a
     * Motor or a Drive Wheel first, then a line of Nook Technology's Shafts ending against it (as Tec's own mixin on
     * Drive.at orders them). Its axle is drawn there, turning with the drive.
     */
    public Drive driveAt(LevelReader level, BlockPos pos, BlockState state) {
        for (int pass = 0; pass < 2; pass++) {
            for (Drive drive : Drive.values()) {
                Direction side = drive.side();
                if (side == null || !this.drivenFrom(state, side)) {
                    continue;
                }
                BlockState next = level.getBlockState(pos.relative(side));
                if (pass == 0 ? Drive.drives(next, side) : ShaftLine.drives(next, side)) {
                    return drive;
                }
            }
        }
        return Drive.NONE;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        if (this.cranked()) {
            state = state.setValue(Drive.PROPERTY, this.driveAt(context.getLevel(), context.getClickedPos(), state));
        }
        return PipePorts.withPorts(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (this.cranked()) {
            state = state.setValue(Drive.PROPERTY, this.driveAt(level, pos, state));
        }
        state = PipePorts.updated(state, direction, neighborState);
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && this.machine(level, pos, state) instanceof DrinkMachineBlockEntity machine) {
            machine.setOwner(player.getUUID());
        }
    }

    /** The machine a click on {@code pos} reaches: its block entity (a tall machine's lower half's). */
    public @Nullable DrinkMachineBlockEntity machine(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof DrinkMachineBlockEntity machine ? machine : null;
    }

    // ---- its parts, as a hand finds them ----

    /** What a click on a part does: turns the handle, sets or takes the cup, presses the button, or as anywhere else on it. */
    public enum Use {
        HANDLE, CUP, BUTTON, OPEN
    }

    /**
     * A part of the machine a click tells from the rest, facing north, in pixels (a tall machine's upper half from y 16):
     * the box a click on it lands in, the one drawn round it while it is aimed at, what a click does there, and the slots whose
     * things lie there: an empty hand takes up what is made of them, a sneaking one what there is, the outline saying where it is aimed.
     */
    public record Part(AABB aim, AABB drawn, Use use, int... slots) {
        public static Part handle(AABB aim, AABB drawn) {
            return new Part(aim, drawn, Use.HANDLE);
        }

        public static Part holding(AABB box, int... slots) {
            return holding(box, box, slots);
        }

        public static Part holding(AABB aim, AABB drawn, int... slots) {
            return new Part(aim, drawn, Use.OPEN, slots);
        }

        public static Part button(AABB aim, AABB drawn) {
            return new Part(aim, drawn, Use.BUTTON);
        }

        /** Whether {@code slot} is one of the slots it holds. */
        public boolean holds(int slot) {
            for (int held : this.slots) {
                if (held == slot) {
                    return true;
                }
            }
            return false;
        }
    }

    protected static AABB px(double x0, double y0, double z0, double x1, double y1, double z1) {
        return new AABB(x0, y0, z0, x1, y1, z1);
    }

    /** Where a side handle goes round, on the east as the machine faces north: whatever is aimed at by it is the handle. */
    protected static final Part SIDE_HANDLE = Part.handle(px(13, -1, -1, 18, 17, 17), px(14, 2, 2, 17, 14, 14));

    /**
     * The cup on its plate, back to {@code back} where the body stands: as a hand finds it, a pixel round what is drawn and
     * up to the spout's mouth, so that a click on the body over it opens the screen and does not take a full cup.
     */
    protected static Part cup(double back) {
        return new Part(px(CupStand.X - 4, -0.1, -4, CupStand.X + 4, CupStand.SPOUT + 0.5, back),
                px(CupStand.X - 3, CupStand.FOOT, 0, CupStand.X + 3, CupStand.SPOUT, 6), Use.CUP);
    }

    /** Its parts, the first that a click lands in the one clicked; what is in none is the machine itself. */
    protected List<Part> parts() {
        return List.of();
    }

    /**
     * The part that {@code stack} in a hand would go into, wherever on the machine it is used: the hopper beans go in, the
     * plate a cup is set on; null when it goes into the machine as a whole, or not at all. Outlined while it is aimed at.
     */
    public @Nullable Part partFor(DrinkMachineBlockEntity machine, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (machine.cups() != null && CupStand.vessel(stack)) {
            return this.parts().stream().filter(part -> part.use() == Use.CUP).findFirst().orElse(null);
        }
        for (int slot = 0; slot < machine.getContainerSize(); slot++) {
            if (slot != machine.cupSlot() && machine.canPlaceItem(slot, stack)) {
                for (Part part : this.parts()) {
                    if (part.holds(slot)) {
                        return part;
                    }
                }
                return null;
            }
        }
        return null;
    }

    /** The part of it at {@code hit}, or null for the machine itself. */
    public @Nullable Part partAt(BlockPos pos, BlockState state, Vec3 hit) {
        Vec3 at = Shapes.pixels(hit, pos, state.getValue(FACING));
        double y = at.y + (this instanceof TallMachineBlock && TallMachineBlock.upper(state) ? 16 : 0);
        for (Part part : this.parts()) {
            AABB aim = part.aim().inflate(0.01);
            if (aim.contains(at.x, y, at.z)) {
                return part;
            }
        }
        return null;
    }

    // ---- used by hand ----

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        DrinkMachineBlockEntity machine = this.machine(level, pos, state);
        if (machine == null || stack.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (HandDrinks.in(stack) != null) {
            return InteractionResult.PASS; // a full glass in the hand is drunk, whatever is aimed at
        }
        if (machine.cups() != null && CupStand.vessel(stack)) {
            if (level instanceof ServerLevel server) {
                this.cupInHand(server, player, stack, machine, machine.cups());
            }
            return InteractionResult.SUCCESS;
        }
        boolean atHandle = !player.isSecondaryUseActive() && this.partAt(pos, state, hit.getLocation()) instanceof Part part && part.use() == Use.HANDLE;
        if (atHandle && hand == InteractionHand.MAIN_HAND && machine instanceof Crankable crankable && crankable.wantsTurn()
                && (Pouring.idle(machine, stack) || Pouring.heldOn(player))) {
            Pouring.pressed(player);
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        InteractionResult poured = Pouring.use(level, machine.getBlockPos(), player, hand, stack, machine);
        if (poured != null && poured != InteractionResult.PASS) {
            return poured;
        }
        Component refused = machine.refuses(stack);
        if (refused != null && atHandle && machine.all() > 0) {
            return hand == InteractionHand.MAIN_HAND ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS; // the handle is turned all the same
        }
        if (refused != null) {
            if (!level.isClientSide() && !HeldClick.repeats(player)) { // (nor by the press that took it up, held on)
                player.sendOverlayMessage(refused);
            }
            return InteractionResult.CONSUME;
        }
        if (machine.takes(stack)) {
            if (!level.isClientSide()) {
                if (HeldClick.repeats(player)) {
                    return InteractionResult.SUCCESS; // the press that took it out, held on
                }
                int giving = player.isSecondaryUseActive() ? 1 : stack.getCount();
                ItemStack wrong = machine.makeWay(stack);
                int left = machine.giveIn(stack.copyWithCount(giving)).getCount();
                if (left == giving) {
                    player.sendOverlayMessage(machine.noRoomFor(stack));
                } else {
                    level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6F, 1.0F);
                    stack.consume(giving - left, player);
                }
                if (!wrong.isEmpty()) {
                    ShownSlotsBlockEntity.give(player, wrong); // once the hand has given: with a full bag its slot is the one left
                    HeldClick.mark(player); // (and held on, the press is not to put them back)
                }
            }
            return InteractionResult.SUCCESS;
        }
        return hand == InteractionHand.MAIN_HAND ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
    }

    /**
     * Empty cups in hand at a machine that pours: one is set under its spout; with a full one there, that comes out and the
     * next is set in its place; with an empty one there, the machine's button is pressed - so a stack of cups clicked again
     * and again is served one after another.
     */
    private void cupInHand(ServerLevel level, Player player, ItemStack stack, DrinkMachineBlockEntity machine, CupStand cups) {
        if (cups.pouring()) {
            return;
        }
        if (!cups.isEmpty() && !cups.full()) {
            this.pressed(level, player, machine);
            return;
        }
        Component undrinkable = cups.isEmpty() ? machine.undrinkable() : null;
        if (undrinkable != null) {
            player.sendOverlayMessage(undrinkable); // the cup stays in the hand, rather than stand there empty for good
            return;
        }
        ItemStack full = cups.take();
        machine.setItem(machine.cupSlot(), stack.copyWithCount(1));
        stack.consume(1, player);
        if (!full.isEmpty()) {
            player.getInventory().placeItemBackInInventory(full, Prediction.SERVER_ONLY);
        }
    }

    /** Its button pressed by hand, or with none what it is waiting for: said when it does not do as asked. */
    private void pressed(ServerLevel level, Player player, DrinkMachineBlockEntity machine) {
        Component said = machine.hasButton() ? machine.press(level) : machine.said();
        if (said != null) {
            player.sendOverlayMessage(said);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        DrinkMachineBlockEntity machine = this.machine(level, pos, state);
        if (!(level instanceof ServerLevel server) || machine == null) {
            return InteractionResult.SUCCESS;
        }
        Part part = this.partAt(pos, state, hit.getLocation());
        if (player.isSecondaryUseActive()) {
            if (!player.getMainHandItem().isEmpty()) {
                return InteractionResult.PASS;
            }
            if (heldOn(player, machine)) {
                return InteractionResult.SUCCESS;
            }
            ItemStack out = takeOut(machine, part == null ? machine.takeOrder()
                    : part.use() == Use.CUP && machine.cups() != null ? new int[] {machine.cupSlot()} : machine.takeFrom(part.slots()));
            if (out.isEmpty()) {
                player.sendOverlayMessage(machine.said());
            } else {
                intoHand(level, pos, player, out);
            }
            return InteractionResult.SUCCESS;
        }
        if (part != null && part.use() == Use.OPEN && player.getMainHandItem().isEmpty()) {
            int[] made = Arrays.stream(part.slots()).filter(slot -> machine.makes(slot) && !machine.getItem(slot).isEmpty()).toArray();
            if (made.length > 0) {
                if (!heldOn(player, machine)) {
                    intoHand(level, pos, player, takeOut(machine, made));
                }
                return InteractionResult.SUCCESS;
            }
        }
        Use use = part == null ? Use.OPEN : part.use();
        if (use == Use.BUTTON && machine.hasButton()) {
            this.pressed(server, player, machine);
            return InteractionResult.SUCCESS;
        }
        if (use == Use.HANDLE && machine instanceof Crankable crankable) {
            if (player instanceof ServerPlayer hand) {
                HandTurns.byHand(hand, () -> crankable.turn(server));
            } else {
                crankable.turn(server);
            }
            player.sendOverlayMessage(machine.said());
            return InteractionResult.SUCCESS;
        }
        CupStand cups = machine.cups();
        if (use == Use.CUP && cups != null) {
            if (cups.pouring()) {
                return InteractionResult.SUCCESS; // a moment more
            }
            if (cups.full()) {
                ItemStack full = cups.take();
                level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.4F, 1.2F);
                if (player.getMainHandItem().isEmpty()) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, full);
                } else {
                    player.getInventory().placeItemBackInInventory(full, Prediction.SERVER_ONLY);
                }
                return InteractionResult.SUCCESS;
            }
            // an empty cup there: its button, if it does as asked; else, as with no cup, its screen shows what is wanting
            if (machine.hasButton() && !cups.isEmpty() && machine.press(server) == null) {
                return InteractionResult.SUCCESS;
            }
        }
        if (!heldOn(player, machine)) {
            DrinkMenu.open(player, machine);
        }
        return InteractionResult.SUCCESS;
    }

    /** Whether an empty hand's click is only the press before it, held on, and to do nothing: the one that put the last thing in, or took the rope off the machine. */
    protected static boolean heldOn(Player player, DrinkMachineBlockEntity machine) {
        if (machine.justSetDown()) {
            HeldClick.mark(player); // held longer still, its next clicks are told by this
            return true;
        }
        return HeldClick.emptied(player) || HeldClick.repeats(player);
    }

    /** What {@code slots} hold, the first that hold anything: all of it, taken out by hand. */
    private static ItemStack takeOut(DrinkMachineBlockEntity machine, int[] slots) {
        for (int slot : slots) {
            ItemStack held = machine.getItem(slot);
            if (held.isEmpty() || slot == machine.cupSlot() && machine.cups() != null && machine.cups().pouring()) {
                continue;
            }
            machine.setItem(slot, ItemStack.EMPTY);
            machine.takenByHand(slot);
            return held;
        }
        return ItemStack.EMPTY;
    }

    /** {@code out}, just taken out, in the empty hand that took it; the same press held on does nothing with it. */
    private static void intoHand(Level level, BlockPos pos, Player player, ItemStack out) {
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.6F, 1.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, out);
        HeldClick.mark(player);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        boolean client = level.isClientSide();
        return (tickLevel, tickPos, tickState, entity) -> {
            if (entity instanceof DrinkMachineBlockEntity machine) {
                if (client) {
                    DrinkMachineBlockEntity.clientTick(tickLevel, tickPos, tickState, machine);
                } else {
                    DrinkMachineBlockEntity.serverTick(tickLevel, tickPos, tickState, machine);
                }
            }
        };
    }

    /** Each tick on a client while it works: the steam, the bubbles and the smoke that come off it. */
    protected void workingTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}

    /** What it is heard by now and then at its work, as it stands there; null for one that stands idle, or is heard by its handle or its button. */
    public @Nullable SoundEvent workSound(Level level, BlockPos pos, BlockState state) {
        return null;
    }

    /** Whether it is seen to work, with something in it to work on: a fire of its own burns on when the work is done. */
    protected final boolean atWork(Level level, BlockPos pos, BlockState state) {
        return state.getOptionalValue(RUNNING).orElse(false) && this.machine(level, pos, state) instanceof DrinkMachineBlockEntity machine && machine.steams();
    }

    /** How often it is heard, of how often a machine of Nookworks' is: they stand side by side in a cellar or a café, and work for long. */
    private static final float SELDOM = 0.4F;

    /** {@link #workSound}, as loud and as often as the player's settings have Nookworks' machines heard. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() < SELDOM) {
            MachineBlock.soundNowAndThen(level, pos, random, this.workSound(level, pos, state));
        }
    }

    /** A wisp of steam from there - in pixels, the machine facing north -, rising at {@code speed}; past 0.03 a puff of vapour. */
    protected static void steam(BlockState state, Level level, BlockPos pos, double x, double y, double z, double speed) {
        double[] at = Shapes.point(state.getValue(FACING), x / 16, z / 16);
        level.addParticle((speed > 0.03 ? DrinkParticles.VAPOUR : DrinkParticles.STEAM).get(), pos.getX() + at[0], pos.getY() + y / 16, pos.getZ() + at[1], 0, speed, 0);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** A comparator reads how full what it has made is: its output tank, else its output slots. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        DrinkMachineBlockEntity machine = this.machine(level, pos, state);
        return machine == null ? 0 : machine.signal();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return driven(PipePorts.rotate(state, rotation), rotation::rotate).setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return driven(PipePorts.mirror(state, mirror), mirror::mirror).setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    /** {@code state} with the side it is driven from, one of the world's, turned as {@code turn} turns it: its axle stays at its shaft in a turned copy. */
    private static BlockState driven(BlockState state, UnaryOperator<Direction> turn) {
        Direction side = state.hasProperty(Drive.PROPERTY) ? state.getValue(Drive.PROPERTY).side() : null;
        for (Drive drive : Drive.values()) {
            if (side != null && drive.side() == turn.apply(side)) {
                return state.setValue(Drive.PROPERTY, drive);
            }
        }
        return state;
    }

    /** Its shape facing north, by its half and nothing else of {@code state}; turned for the others ({@link Shapes#turn}). */
    protected abstract VoxelShape shapeNorth(BlockState state);

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean cup = level.getBlockEntity(pos) instanceof DrinkMachineBlockEntity machine && machine.cups() != null && machine.cups().stands();
        int way = this.way(state) + (this.handleDrawn(state) ? 8 : 0) + (cup ? 16 : 0);
        VoxelShape shape = this.aimed[way];
        if (shape == null) {
            shape = this.aimedShape(state);
            this.aimed[way] = shape = cup ? net.minecraft.world.phys.shapes.Shapes.or(shape, Shapes.turn(CUP_ROOM, state.getValue(FACING))) : shape;
        }
        return shape;
    }

    /** The cup on its plate as it is drawn: found by a look at it, not the wall behind it, while one stands there. */
    private static final VoxelShape CUP_ROOM = Shapes.box(CupStand.X - 3, CupStand.FOOT, 0, CupStand.X + 3, CupStand.SPOUT, 6);

    /**
     * What a click finds: the machine and, where its handle stands free of it, all the room the handle goes round in. Aimed at as it
     * is seen, from the front, the handle was missed and the floor behind it clicked (a newcomer told to turn it; 2026-12-22).
     */
    private VoxelShape aimedShape(BlockState state) {
        VoxelShape shape = this.body(state);
        if (!this.handleDrawn(state)) {
            return shape;
        }
        for (Part part : this.parts()) {
            if (part.use() == Use.HANDLE) {
                AABB box = part.drawn();
                shape = net.minecraft.world.phys.shapes.Shapes.or(shape, Shapes.turn(net.minecraft.world.phys.shapes.Shapes.create(box.minX / 16,
                        box.minY / 16, box.minZ / 16, box.maxX / 16, box.maxY / 16, box.maxZ / 16), state.getValue(FACING)));
            }
        }
        return shape;
    }

    /** Whether its handle is there to be seen: no pipe and no drive where it goes round (a drive at its other end leaves it). */
    public boolean handleDrawn(BlockState state) {
        return this.cranked() && !this.handlePiped(state)
                && state.getValue(Drive.PROPERTY).side() != (this.drivenVertically() ? Direction.UP : state.getValue(FACING).getClockWise());
    }

    /** The machine without its handle: what it is outlined as, and what is walked into and stood on. */
    public VoxelShape body(BlockState state) {
        int way = this.way(state);
        VoxelShape shape = this.bodies[way];
        if (shape == null) {
            this.bodies[way] = shape = Shapes.turn(this.shapeNorth(state), state.getValue(FACING));
        }
        return shape;
    }

    /**
     * Its shapes, worked out once for each way it faces and each half - not once a state: with its pipes' ports a machine has
     * thousands, all asked for as the game starts. As it is aimed at: with its handle or without, a cup on its plate or none.
     */
    private final VoxelShape[] bodies = new VoxelShape[8];
    private final VoxelShape[] aimed = new VoxelShape[32];

    private int way(BlockState state) {
        return state.getValue(FACING).get2DDataValue() + (this.isUpper(state) ? 4 : 0);
    }

    /** Whether it is the upper half of a tall machine. */
    protected boolean isUpper(BlockState state) {
        return false;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.body(state);
    }

    /** Machines stand over a step high: no way through for mobs, as Nookworks' machines. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
