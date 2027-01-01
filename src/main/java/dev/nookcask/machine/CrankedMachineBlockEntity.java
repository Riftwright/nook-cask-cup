package dev.nookcask.machine;

import dev.nookworks.machine.CrankMotion;
import dev.nookworks.machine.Crankable;
import dev.nookworks.machine.Drive;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.MotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A drink machine worked by a handle, as Nookworks' Oil Press and Hand Quern are: turned by an empty hand (held down, it
 * goes on turning), or by a Nookworks Motor or Drive Wheel set against it - so a line of them on one belt runs a press
 * house. Its handle is drawn going round by Nookworks' crank renderer. As Nookworks' Oil Press, redstone does not stop
 * its turning, only what it lets out ({@link #holdsOutput}).
 */
public abstract class CrankedMachineBlockEntity extends DrinkMachineBlockEntity implements Crankable {
    /** Ticks after its last turn from which it says again where its handle is. */
    private static final int UNTRIED = 100;

    private final CrankMotion motion = new CrankMotion();
    /** The kind of item the turns so far were on: another starts them over (not saved: loaded, it is what is in). */
    private @org.jspecify.annotations.Nullable Item turning;
    private boolean known;
    /** The game tick its turn sound last played in, and it was last turned (not saved). */
    private long soundAt = Long.MIN_VALUE;
    private long turnedAt = Long.MIN_VALUE;

    protected CrankedMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state, slots, 0, 0);
    }

    /** Whether a turn now would work something: there is something to work and room for what it makes. */
    protected abstract boolean ready();

    /** One turn's work, when {@link #ready}. */
    protected abstract void turned(ServerLevel level);

    protected abstract SoundEvent turnSound();

    /**
     * What it says while there is something to turn it for: the thing, how many of it, and the turns so far, as Nookworks' hand
     * machines count them - or, as long as nobody has begun, where its handle is (a newcomer looked for it in the screen; the
     * user, 2026-12-22), or that a pipe stands where it would be (another found no handle at all, and no word why; 2026-12-25).
     */
    protected final Component turns(Component thing, int count, int turned, int all) {
        if (turned == 0 && this.untried()) {
            return Component.translatable(((DrinkMachineBlock) this.getBlockState().getBlock()).handlePiped(this.getBlockState())
                    ? "nookcask.machine.handle_piped" : this.handle());
        }
        return Component.translatable("nookcask.machine.turns", thing, count,
                Component.translatable("nookworks.crank.turns", Math.min(turned, all), all));
    }

    /** Its line on where the handle is; as it faces you, the handle at its side is on the left. */
    protected String handle() {
        return "nookcask.machine.turn_side";
    }

    /** Whether it waits for a hand to turn it: no drive stands against it, and nothing has turned it for a while. */
    private boolean untried() {
        return this.level != null && this.getBlockState().getBlock() instanceof DrinkMachineBlock
                && this.getBlockState().getValue(Drive.PROPERTY) == Drive.NONE && !MotorBlockEntity.holdsHandOut(this)
                && (this.turnedAt == Long.MIN_VALUE || this.level.getGameTime() - this.turnedAt >= UNTRIED);
    }

    /** How loud a turn plays: Nookworks' recordings soft; a sound of our own is set loud in sounds.json's table instead. */
    protected float turnVolume() {
        return 0.35F;
    }

    /** Why it cannot be turned though it has something to work (its tank or output full), or null. */
    protected abstract @org.jspecify.annotations.Nullable MachineStatus stalled();

    /**
     * Whether the turns so far were on {@code worked}: false, and the machine starts its count over, when another kind
     * of item has come in since (Nookworks' machines start over so in {@code swapped}).
     */
    protected final boolean sameAsBefore(ItemStack worked) {
        Item now = worked.isEmpty() ? null : worked.getItem();
        boolean same = !this.known || now == this.turning;
        this.known = true;
        this.turning = now;
        return same;
    }

    @Override
    protected MachineStatus statusKind() {
        if (this.working()) {
            return MachineStatus.RUNNING;
        }
        MachineStatus stalled = this.stalled();
        if (stalled != null && this.heldIn()) {
            return MachineStatus.REDSTONE;
        }
        return stalled != null ? stalled : MachineStatus.IDLE;
    }

    /** Whether it is full because a redstone signal keeps what it has made in it. */
    protected boolean heldIn() {
        return this.stalled() == MachineStatus.TANK_FULL && this.holdsOutput();
    }

    /** Full because of a signal: the signal is why. */
    @Override
    public Component said() {
        return this.heldIn()
                ? Component.translatable("gui.nookworks.machine.status.redstone") : super.said();
    }

    /** Met by a drive only where its block says what turns in it is ({@link DrinkMachineBlock#drivenFrom}). */
    @Override
    public boolean drivenFrom(net.minecraft.core.Direction side) {
        BlockState state = this.getBlockState();
        return state.getBlock() instanceof DrinkMachineBlock block && block.drivenFrom(state, side);
    }

    @Override
    public boolean wantsTurn() {
        return this.ready() && !MotorBlockEntity.holdsHandOut(this);
    }

    @Override
    public void turn(ServerLevel level) {
        if (!this.ready()) {
            return;
        }
        CrankMotion.announce(level, this.worldPosition, this.getBlockState());
        if (level.getGameTime() != this.soundAt) { // one sound a tick, however often a sped-up motor turns it
            this.soundAt = level.getGameTime();
            level.playSound(null, this.worldPosition, this.turnSound(), SoundSource.BLOCKS, this.turnVolume(), 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
        this.turnedAt = level.getGameTime();
        this.turned(level);
        this.setChanged();
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {}

    /** From one turn to a Motor's next, however long the settings make that. */
    @Override
    protected boolean working() {
        return this.level != null && this.turnedAt != Long.MIN_VALUE && this.level.getGameTime() - this.turnedAt <= Math.max(10, MachineTuning.time(MotorBlockEntity.TICKS_PER_TURN));
    }

    @Override
    public CrankMotion motion() {
        return this.motion;
    }

    /** A turn announced by the server ({@link CrankMotion#announce}): the handle goes round. */
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == CrankMotion.EVENT) {
            if (this.level != null && this.level.isClientSide()) {
                this.motion.turned(this.level.getGameTime());
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }
}
