package dev.nookcask.client;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nookcask.NookCask;
import dev.nookcask.drink.DrinkingPose;
import dev.nookcask.drink.DrinkingPose.Raised;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.mixin.ItemLayerAccessor;
import dev.nookcask.mixin.ItemLayersAccessor;
import dev.nookworks.decor.TablewareBlock;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Someone who drinks, seen from outside ({@link DrinkingPose} reckons it): the arm brings the glass or cup up to the lips, the
 * vessel is tipped there over them, and the head goes back with it. One who holds a glass out to another's ({@link CheersSeen})
 * is moved here too, and may go straight on to the lips from there. What the drinker sees is {@link DrinkingHand}'s.
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class DrinkerSeen {
    /** The arm of one who drinks or clinks: an arm pose of our own beside vanilla's (META-INF/enumextensions.json). */
    public static final EnumProxy<HumanoidModel.ArmPose> DRINKING = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false,
            (IArmPoseTransformer) DrinkerSeen::raise);

    /** How the head is held to drink, and turned from the body, once the vessel is up: in degrees. */
    private static final ContextKey<Vector2f> HEAD = new ContextKey<>(NookCask.id("drinkers_head"));
    /** How far the arms were turned from where they rest, for the vessel in them. */
    private static final ContextKey<Turned> RIGHT = new ContextKey<>(NookCask.id("drinkers_right_arm"));
    private static final ContextKey<Turned> LEFT = new ContextKey<>(NookCask.id("drinkers_left_arm"));

    /** An arm turned about x, y and z, in radians: held out to another's glass, and in the end, on to the lips from there. */
    private record Turned(Vector3f out, Vector3f all) {}

    private DrinkerSeen() {}

    /** The head level, and back with the gulps, whatever is looked at meanwhile. */
    @SubscribeEvent
    static void head(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                CheersSeen.extract(avatar, state); // first: it turns the body, and the head is reckoned from that
                if (state.isUsingItem && HandDrinks.in(avatar.getUseItem()) != null) {
                    float up = DrinkingPose.up(state.ticksUsingItem);
                    Vector2f head = new Vector2f(DrinkingPose.headPitch(state.xRot, state.ticksUsingItem), DrinkingPose.headYaw(state.yRot));
                    state.setRenderData(HEAD, head);
                    state.xRot = Mth.lerp(up, state.xRot, head.x);
                    state.yRot = Mth.lerp(up, state.yRot, head.y);
                }
            }
        });
    }

    /** The arm: from how it hangs with a thing in the hand out to another's glass, up to the lips, and the shoulder with it. */
    private static void raise(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart part = right ? model.rightArm : model.leftArm;
        part.xRot = part.xRot * 0.5F - Mth.PI / 10; // vanilla's own, with a thing in the hand (ArmPose.ITEM)
        part.yRot = 0;
        Vector3f rested = turn(part);
        CheersSeen.Out out = CheersSeen.out(state, arm);
        if (out != null) {
            CheersSeen.bend(model, state, out);
            turn(part, state, right, out.raised(), out.out());
        }
        Vector3f heldOut = turn(part).sub(rested);
        Raised raised = raised(state, arm);
        if (raised != null) {
            turn(part, state, right, raised, DrinkingPose.up(state.ticksUsingItem(arm)));
        }
        state.setRenderData(right ? RIGHT : LEFT, new Turned(heldOut, turn(part).sub(rested)));
    }

    private static Vector3f turn(ModelPart part) {
        return new Vector3f(part.xRot, part.yRot, part.zRot);
    }

    /** An arm turned so far {@code up} from where it is to where {@code raised} has it. */
    private static void turn(ModelPart part, HumanoidRenderState state, boolean right, Raised raised, float up) {
        part.xRot = Mth.lerp(up, part.xRot, raised.armX() - (state.isCrouching ? 0.4F : 0)); // which is added to it after this
        part.yRot = Mth.lerp(up, part.yRot, raised.armY());
        part.zRot = Mth.lerp(up, part.zRot, 0);
        AnimationUtils.bobModelPart(part, state.ageInTicks, right ? -up : up); // an arm at rest sways a little: not this one
        part.x += raised.give().x() * up;
        part.y += raised.give().y() * up;
        part.z += raised.give().z() * up;
    }

    /**
     * The vessel in that hand, before it is drawn ({@link dev.nookcask.mixin.ItemInHandLayerMixin}): {@code pose} is where
     * vanilla puts what is held, at the end of the arm and turned with it, which laid a glass on its side.
     */
    public static void hold(HumanoidModel<?> model, HumanoidRenderState state, ItemStackRenderState item, HumanoidArm arm, PoseStack pose) {
        boolean right = arm == HumanoidArm.RIGHT;
        Turned turned = state.getRenderData(right ? RIGHT : LEFT);
        if (turned == null || state.getArmPose(arm) != DRINKING.getValue()) {
            return;
        }
        CheersSeen.Out out = CheersSeen.out(state, arm);
        Raised raised = raised(state, arm);
        if (out == null && raised == null) {
            return;
        }
        ModelPart part = right ? model.rightArm : model.leftArm;
        PoseStack.Pose hand = new PoseStack.Pose(); // from the shoulder to what is held, as vanilla has it (ItemInHandLayer)
        hand.rotateDegrees(Axis.XP, -90);
        hand.rotateDegrees(Axis.YP, 180);
        hand.translate((right ? 1 : -1) / 16F, 2 / 16F, -10 / 16F);
        Matrix4f toHand = new Matrix4f(hand.pose());
        shown(item).apply(!right, hand);
        Vector3f rested = turn(part).sub(turned.all);
        Quaternionf from = turned(rested);
        Matrix4f carried = new Matrix4f();
        if (out != null) {
            Quaternionf heldOut = turned(rested.add(turned.out));
            carried = DrinkingPose.carried(out.raised(), right, out.out(), hand.pose(), from, heldOut);
            from = heldOut;
        }
        if (raised != null) {
            carried = DrinkingPose.carried(raised, right, DrinkingPose.up(state.ticksUsingItem(arm)), new Matrix4f(carried).mul(hand.pose()), from,
                    turned(turn(part))).mul(carried);
        }
        pose.mulPose(new Matrix4f(toHand).invertAffine().mul(carried).mul(toHand));
    }

    private static Quaternionf turned(Vector3f turn) {
        return new Quaternionf().rotationZYX(turn.z, turn.y, turn.x);
    }

    /** What {@code arm} of the one drawn as {@code state} raises to their lips; null for one who has no vessel in it. */
    private static @Nullable Raised raised(HumanoidRenderState state, HumanoidArm arm) {
        Vector2f head = state.getRenderData(HEAD);
        if (head == null || state.isBaby || !(state.getUseItemStackForArm(arm).getItem() instanceof BlockItem item)
                || !(item.getBlock() instanceof TablewareBlock vessel)) {
            return null;
        }
        float scale = shown(arm == HumanoidArm.RIGHT ? state.rightHandItemState : state.leftHandItemState).scale().x();
        float pitch = state.isFallFlying ? -45 : Mth.lerp(state.swimAmount, head.x, -45); // as vanilla holds the head there
        boolean slim = state instanceof AvatarRenderState avatar && avatar.skin.model() == PlayerModelType.SLIM;
        return DrinkingPose.at(DrinkingPose.Vessel.of(TablewareBlock.vessel(vessel.defaultBlockState()), scale),
                new DrinkingPose.Drinker(arm == HumanoidArm.RIGHT, slim, state.isCrouching, pitch * Mth.DEG_TO_RAD, head.y * Mth.DEG_TO_RAD),
                DrinkingPose.tilt(state.ticksUsingItem(arm)));
    }

    /** How {@code item} is shown in the hand it is in; its layers, the vessel and the drink, all alike. */
    static ItemTransform shown(ItemStackRenderState item) {
        return ((ItemLayerAccessor) ((ItemLayersAccessor) item).nookcask$layers()[0]).nookcask$shown();
    }
}
