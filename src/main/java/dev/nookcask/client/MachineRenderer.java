package dev.nookcask.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nookcask.NookCask;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookworks.client.render.CrankRenderer;
import dev.nookworks.machine.Crankable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A drink machine's moving and changing parts, as its {@link Look} lists them: its liquids where they show
 * ({@link LiquidViews}), their levels easing to where they stand; for a machine with a handle, the handle going round as Nookworks draws its own
 * ({@link CrankRenderer}); parts of its own that move with the work or come and go with what is in it ({@link Part}: a
 * roller, a drum, beans in a hopper); a thing standing in it as its own model shows it (the bottle under the Bottler's
 * filler: {@link ShownItem}); the cup under its spout ({@link CupView}); and what it stands on over a campfire ({@link FireStand}).
 */
public class MachineRenderer<T extends DrinkMachineBlockEntity> implements BlockEntityRenderer<T, MachineRenderer.State> {
    /** An item drawn on the machine: what it is, and where its foot stands (facing north, in pixels; its height by the machine). */
    public record ShownItem<T>(Function<T, ItemStack> stack, float x, ToDoubleFunction<T> y, float z) {}

    /** Where a part is this frame: moved by so many pixels, and turned about a point (in pixels) on an axis. */
    public static final class Placed {
        public float dx;
        public float dy;
        public float dz;
        public Axis axis = Axis.YP;
        public float px = 8;
        public float py = 8;
        public float pz = 8;
        public float degrees;
        /** How high it stands of its whole height, from {@link #foot} (in pixels) up. */
        public float height = 1;
        public float foot;

        void reset() {
            this.dx = this.dy = this.dz = this.degrees = 0;
            this.height = 1;
        }

        /** Squeezed down to {@code height} of itself over {@code foot}. */
        public void squeeze(float foot, float height) {
            this.foot = foot;
            this.height = height;
        }

        public void turn(Axis about, double x, double y, double z, float by) {
            this.axis = about;
            this.px = (float) x;
            this.py = (float) y;
            this.pz = (float) z;
            this.degrees = by;
        }
    }

    /** How a part is placed, each frame. */
    @FunctionalInterface
    public interface Moves<T> {
        void place(T machine, float partialTicks, Placed placed);
    }

    /**
     * A part with a model of its own (tools/models/*.py), drawn facing north with the block: which model, by what is in
     * the machine - null for none -, and how it moves.
     */
    public record Part<T>(Function<T, @Nullable StandaloneModelKey<BlockStateModelPart>> model, @Nullable Moves<T> moves) {}

    /** What there is to draw on a machine beside its block's model. */
    public static final class Look<T> {
        final List<LiquidViews.View> liquids = new ArrayList<>();
        final List<Part<T>> parts = new ArrayList<>();
        CrankRenderer.@Nullable Parts crank;
        @Nullable ShownItem<T> item;
        ToIntFunction<T> bubbles = machine -> 0;
        LiquidViews.@Nullable View dripped;
        ToIntFunction<T> drips = machine -> 0;
        boolean tall;
        boolean twin;
        boolean heated;

        /** A liquid's view ({@link LiquidViews.View}). */
        public Look<T> liquid(LiquidViews.View view) {
            this.liquids.add(view);
            return this;
        }

        /** How many bubbles are on their way up in its liquids at once. */
        public Look<T> bubbles(ToIntFunction<T> count) {
            this.bubbles = count;
            return this;
        }

        /** How many drops of what is in the view's tank are on their way down at once, through what stands in its box. */
        public Look<T> drips(LiquidViews.View view, ToIntFunction<T> count) {
            this.dripped = view;
            this.drips = count;
            return this;
        }

        /** Its spout has two mouths side by side, and two streams. */
        public Look<T> twin() {
            this.twin = true;
            return this;
        }

        public Look<T> crank(CrankRenderer.Parts parts) {
            this.crank = parts;
            return this;
        }

        public Look<T> part(Function<T, @Nullable StandaloneModelKey<BlockStateModelPart>> model, @Nullable Moves<T> moves) {
            this.parts.add(new Part<>(model, moves));
            return this;
        }

        public Look<T> item(ShownItem<T> shown) {
            this.item = shown;
            return this;
        }

        /** Two blocks high. */
        public Look<T> tall() {
            this.tall = true;
            return this;
        }

        /** Worked by heat from below: over a campfire it stands on a stand ({@link FireStand}). */
        public Look<T> heated() {
            this.heated = true;
            return this;
        }
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        final LiquidViews.Shown[] shown;
        final LiquidViews.Shown drips = new LiquidViews.Shown();
        CrankRenderer.@Nullable State crank;
        boolean handlePiped;
        final List<@Nullable StandaloneModelKey<BlockStateModelPart>> parts = new ArrayList<>();
        final List<Placed> placed = new ArrayList<>();
        final ItemStackRenderState item = new ItemStackRenderState();
        boolean hasItem;
        float itemY;
        boolean overFire;
        final CupView.State cup = new CupView.State();

        State(int views, int parts) {
            this.shown = new LiquidViews.Shown[views];
            for (int i = 0; i < views; i++) {
                this.shown[i] = new LiquidViews.Shown();
            }
            for (int i = 0; i < parts; i++) {
                this.parts.add(null);
                this.placed.add(new Placed());
            }
        }
    }

    private static final int[] NO_TINTS = new int[0];
    /** The names its liquids' levels go by ({@link DrinkMachineBlockEntity#eased}). */
    private static final String[] LEVELS = {"level_0", "level_1", "level_2"};
    static final StandaloneModelKey<BlockStateModelPart> NO_CRANK = key("no_crank");

    private final Look<T> look;
    private final @Nullable CrankRenderer<?> crank;
    /** The same with no handle, for a machine with a pipe where that would go round; null for an upright one. */
    private final @Nullable CrankRenderer<?> crankPiped;
    private final ItemModelResolver itemModels;

    public MachineRenderer(BlockEntityRendererProvider.Context context, Look<T> look) {
        this.look = look;
        this.crank = look.crank == null ? null : new CrankRenderer<>(context, look.crank);
        this.crankPiped = look.crank == null || look.crank.vertical() ? null : new CrankRenderer<>(context, new CrankRenderer.Parts(look.crank.machine(),
                look.crank.pivot(), false, NO_CRANK, look.crank.axle(), null, null, null));
        this.itemModels = context.itemModelResolver();
    }

    /** A part's model, by its name: {@code assets/nookcask/models/block/<name>.json} ({@link #register}). */
    public static StandaloneModelKey<BlockStateModelPart> key(String name) {
        return new StandaloneModelKey<>(() -> NookCask.MODID + ":" + name);
    }

    /** Has the models of parts and cranks loaded, though no block's state names them. */
    public static void register(ModelEvent.RegisterStandalone event, Stream<StandaloneModelKey<BlockStateModelPart>> keys) {
        keys.filter(Objects::nonNull).forEach(key -> event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(
                NookCask.id("block/" + key.getName().substring(NookCask.MODID.length() + 1)))));
    }

    /** The models a crank is drawn of. */
    public static Stream<StandaloneModelKey<BlockStateModelPart>> models(CrankRenderer.Parts parts) {
        return Stream.of(parts.crank(), parts.axle(), parts.crankDriven(), parts.axleUp());
    }

    @Override
    public State createRenderState() {
        State state = new State(this.look.liquids.size(), this.look.parts.size());
        if (this.crank != null) {
            state.crank = this.crank.createRenderState();
        }
        return state;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void extractRenderState(T machine, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(machine, state, partialTicks, camera, breakProgress);
        state.facing = machine.getBlockState().getOptionalValue(DrinkMachineBlock.FACING).orElse(Direction.NORTH);
        state.overFire = this.look.heated && FireStand.under(machine.getLevel(), machine.getBlockPos());
        double now = machine.getLevel() == null ? 0 : machine.getLevel().getGameTime() + (double) partialTicks;
        int bubbles = machine.getLevel() == null ? 0 : this.look.bubbles.applyAsInt(machine);
        for (int i = 0; i < this.look.liquids.size(); i++) {
            int tank = this.look.liquids.get(i).tank();
            FluidStack in;
            if (tank >= 0) {
                in = machine.shown(tank);
            } else {
                // every tank as one: what they hold together, in the colour of the one that holds most
                int total = 0;
                FluidStack most = FluidStack.EMPTY;
                for (int t = 0; t < machine.tanks().size(); t++) {
                    FluidStack held = machine.shown(t);
                    total += held.getAmount();
                    if (held.getAmount() > most.getAmount()) {
                        most = held;
                    }
                }
                in = most.isEmpty() ? most : most.copyWithAmount(total);
            }
            int capacity = machine.tanks().get(Math.max(tank, 0)).capacity();
            LiquidViews.read(state.shown[i], in, capacity);
            if (machine.getLevel() != null) { // rising and sinking to where it stands, not there at a jump; the last of it too
                float level = machine.eased(LEVELS[i], state.shown[i].fill, 0.2, now);
                FluidStack last = machine.lastSeen(LEVELS[i], in);
                if (in.isEmpty() && level > 0.01F) {
                    LiquidViews.read(state.shown[i], last, capacity);
                }
                state.shown[i].fill = level;
            }
            if (bubbles > 0 && !in.isEmpty()) {
                LiquidViews.bubbling(state.shown[i], in.getFluid(), bubbles, now);
            }
        }
        state.drips.bubbles = 0;
        if (this.look.dripped != null && machine.getLevel() != null) {
            FluidStack through = machine.shown(this.look.dripped.tank());
            LiquidViews.bubbling(state.drips, through.isEmpty() ? machine.shown(0).getFluid() : through.getFluid(), this.look.drips.applyAsInt(machine), now);
        }
        if (this.crank != null && state.crank != null && machine instanceof Crankable) {
            state.handlePiped = this.crankPiped != null && machine.getBlockState().getBlock() instanceof DrinkMachineBlock block && block.handlePiped(machine.getBlockState());
            ((CrankRenderer) this.crank).extractRenderState(machine, state.crank, partialTicks, camera, breakProgress); // a drive's turn is taken up here first
        }
        for (int i = 0; i < this.look.parts.size(); i++) {
            Part<T> part = this.look.parts.get(i);
            state.parts.set(i, part.model().apply(machine));
            Placed placed = state.placed.get(i);
            placed.reset();
            if (part.moves() != null && machine.getLevel() != null) {
                part.moves().place(machine, partialTicks, placed);
            }
        }
        if (this.look.item != null) {
            ItemStack stack = this.look.item.stack().apply(machine);
            state.hasItem = !stack.isEmpty();
            state.itemY = (float) this.look.item.y().applyAsDouble(machine);
            if (state.hasItem) {
                this.itemModels.updateForTopItem(state.item, stack, ItemDisplayContext.NONE, machine.getLevel(), null,
                        (int) machine.getBlockPos().asLong());
            }
        }
        if (machine.cups() != null && machine.getLevel() != null) {
            CupView.extract(machine.cups(), state.cup, this.itemModels, machine.getLevel(), machine.getBlockPos().asLong(), partialTicks, this.look.twin);
        }
    }

    /** How far round a cranked machine's handle is, in degrees: the hand's count and where a drive left it. */
    public static float turned(Crankable machine, @Nullable Level level, float partialTicks) {
        return level == null ? 0 : machine.motion().degrees(level.getGameTime(), partialTicks) + machine.motion().offset();
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.overFire) {
            FireStand.submit(pose, collector, state.lightCoords);
        }
        for (int i = 0; i < state.parts.size(); i++) {
            part(state.parts.get(i), state.placed.get(i), state.facing, NO_TINTS, pose, collector, state.lightCoords);
        }
        for (int i = 0; i < this.look.liquids.size(); i++) {
            LiquidViews.draw(this.look.liquids.get(i), state.shown[i], state.facing, pose, collector, state.lightCoords);
        }
        if (this.look.dripped != null) {
            LiquidViews.dripping(this.look.dripped, state.drips, state.facing, pose, collector, state.lightCoords);
        }
        if (this.crank != null && state.crank != null) {
            ((CrankRenderer) (state.handlePiped ? this.crankPiped : this.crank)).submit(state.crank, pose, collector, camera);
        }
        if (this.look.item != null && state.hasItem) {
            // the model's own middle at the spot, its foot on the floor there
            pose.pushPose();
            face(pose, state.facing);
            pose.translate(this.look.item.x() / 16, state.itemY / 16 + 0.5F, this.look.item.z() / 16);
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        CupView.submit(state.cup, state.facing, pose, collector, state.lightCoords);
    }

    /** A part drawn where it is placed, its tinted faces in {@code tints}; nothing for no part. */
    public static void part(@Nullable StandaloneModelKey<BlockStateModelPart> key, Placed at, Direction facing, int[] tints, PoseStack pose,
            SubmitNodeCollector collector, int light) {
        BlockStateModelPart model = key == null ? null : Minecraft.getInstance().getModelManager().getStandaloneModel(key);
        if (model == null) {
            return;
        }
        pose.pushPose();
        face(pose, facing);
        pose.translate((at.dx + at.px) / 16, (at.dy + at.py) / 16, (at.dz + at.pz) / 16);
        if (at.degrees != 0) {
            pose.rotate(at.axis.rotationDegrees(at.degrees));
        }
        pose.translate(-at.px / 16, -at.py / 16, -at.pz / 16);
        if (at.height != 1) {
            pose.translate(0, at.foot * (1 - at.height) / 16, 0);
            pose.scale(1, at.height, 1);
        }
        collector.submitMultiLayerBlockModel(pose, List.of(model), false, tints, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** Turned with the machine, whose models are drawn facing north. */
    static void face(PoseStack pose, Direction facing) {
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-((facing.toYRot() + 180) % 360)));
        pose.translate(-0.5F, -0.5F, -0.5F);
    }

    @Override
    public AABB getRenderBoundingBox(T machine) {
        AABB box = new AABB(machine.getBlockPos()).inflate(0.5);
        box = this.look.tall ? box.expandTowards(0, 1, 0) : box;
        return this.look.heated ? FireStand.reaching(box, machine.getBlockPos()) : box;
    }
}
