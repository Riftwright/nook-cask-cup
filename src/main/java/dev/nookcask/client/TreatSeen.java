package dev.nookcask.client;

import java.util.Map;
import java.util.WeakHashMap;

import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.nookcask.NookCask;
import dev.nookcask.drink.Cheers;
import dev.nookcask.drink.DrinkingPose;
import dev.nookcask.drink.DrinkingPose.Raised;
import dev.nookcask.drink.DrinkingPose.Vessel;
import dev.nookcask.drink.FoldedArms;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.drink.Treats;
import dev.nookcask.drink.Treats.Treat;
import dev.nookcask.registry.DrinkEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * A villager with the glass they are treated to ({@link Treats}), as {@link FoldedArms} reckons it: before the chest, out to
 * another's ({@link CheersSeen}), up under the nose and tipped there, the head back with the gulps. The folded arms are the model's
 * own, turned as it is posed (dev.nookcask.mixin.VillagerModelMixin); the glass is a layer of ours over it.
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class TreatSeen {
    private static final ContextKey<Held> HELD = new ContextKey<>(NookCask.id("villagers_glass"));

    /** The tick of its own at which each who drinks began: the world's clock, put right by the server now and then, would jump. */
    private static final Map<AbstractVillager, Integer> BEGAN = new WeakHashMap<>();

    /** What a villager holds as they are drawn, in the pose their arms have by then. */
    private record Held(ItemStackRenderState item, FoldedArms.Pose pose, CheersSeen.@Nullable Out out, @Nullable ItemStackRenderState saucer, Matrix4f under) {}

    private TreatSeen() {}

    @SubscribeEvent
    static void states(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(VillagerRenderer.class, TreatSeen::extract);
        event.registerEntityModifier(WanderingTraderRenderer.class, TreatSeen::extract);
    }

    @SubscribeEvent
    static void layers(EntityRenderersEvent.AddLayers event) {
        if (event.getRenderer(EntityTypes.VILLAGER) instanceof VillagerRenderer renderer) {
            renderer.addLayer(new Glass(renderer));
        }
        if (event.getRenderer(EntityTypes.WANDERING_TRADER) instanceof WanderingTraderRenderer renderer) {
            renderer.addLayer(new Glass(renderer));
        }
    }

    private static void extract(AbstractVillager villager, VillagerRenderState state) {
        Treat treat = villager.getExistingDataOrNull(DrinkEffects.TREAT);
        if (treat == null || treat.glass().isEmpty() || state.isBaby || state.hasPose(Pose.SLEEPING)) {
            return;
        }
        ItemStackRenderState item = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForLiving(item, treat.glass(), ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, villager);
        float scale = item.isEmpty() ? 1 : DrinkerSeen.shown(item).scale().x();
        Vessel vessel = Cheers.vessel(treat.glass(), scale), mouth = Cheers.mouth(treat.glass(), scale);
        if (item.isEmpty() || vessel == null || mouth == null) {
            return;
        }
        state.heldItem.clear(); // the goods of a trade: their arms are full
        CheersSeen.extract(villager, state, HumanoidArm.RIGHT, vessel); // first: it turns the body, and the head is reckoned from that
        CheersSeen.Out out = CheersSeen.out(state, HumanoidArm.RIGHT);
        float time = time(villager) + state.partialTick;
        float up = DrinkingPose.up(time);
        Raised lips = null;
        if (up > 0) {
            float pitch = FoldedArms.headPitch(state.xRot, time), yaw = FoldedArms.headYaw(state.yRot);
            state.xRot = Mth.lerp(up, state.xRot, pitch);
            state.yRot = Mth.lerp(up, state.yRot, yaw);
            lips = FoldedArms.drinking(vessel, mouth, pitch, yaw, time);
        }
        float outward = out == null ? 0 : out.out();
        state.setRenderData(HELD, new Held(item, FoldedArms.pose(vessel, out == null ? null : out.raised(), outward, lips, up), out,
                SaucerSeen.left(villager, InteractionHand.MAIN_HAND, treat.glass()), FoldedArms.saucer(vessel, Math.max(up, outward))));
    }

    /** For how many ticks {@code villager} has been drinking; none: far under 0. */
    public static int time(AbstractVillager villager) {
        if (!Treats.drinks(villager)) {
            BEGAN.remove(villager);
            return -HandDrinks.TICKS;
        }
        Treat treat = villager.getExistingDataOrNull(DrinkEffects.TREAT);
        return villager.tickCount - BEGAN.computeIfAbsent(villager, one -> one.tickCount - (int) (one.level().getGameTime() - treat.drinks()));
    }

    /** The model, posed as the game has it, with a glass in its arms. */
    public static void pose(VillagerRenderState state, ModelPart body, ModelPart head, ModelPart arms, ModelPart rightLeg, ModelPart leftLeg) {
        Held held = state.getRenderData(HELD);
        if (held == null) {
            return;
        }
        arms.xRot = held.pose.turn().x;
        arms.yRot = held.pose.turn().y;
        arms.zRot = held.pose.turn().z;
        CheersSeen.moved(arms, held.pose.moved());
        if (held.out != null) {
            CheersSeen.turn(held.out, rightLeg, leftLeg);
            CheersSeen.bend(held.out.trunk(), body, head, rightLeg, leftLeg);
            CheersSeen.moved(arms, held.out.trunk().shoulders().sub(FoldedArms.SHOULDERS));
        }
    }

    /** The glass in their arms. */
    private static final class Glass extends RenderLayer<VillagerRenderState, VillagerModel> {
        Glass(RenderLayerParent<VillagerRenderState, VillagerModel> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, VillagerRenderState state, float yRot, float xRot) {
            Held held = state.getRenderData(HELD);
            if (held == null) {
                return;
            }
            PoseStack.Pose shown = new PoseStack.Pose(); // how it is shown in a hand, which is not how it is held here
            DrinkerSeen.shown(held.item).apply(false, shown);
            pose.pushPose();
            this.getParentModel().translateToArms(state, pose);
            pose.mulPose(new Matrix4f(held.pose.held()).mul(new Matrix4f(shown.pose()).invertAffine()));
            held.item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
            if (held.saucer != null) {
                pose.pushPose();
                this.getParentModel().translateToArms(state, pose);
                pose.mulPose(held.under);
                SaucerSeen.submit(held.saucer, pose, collector, light, state.outlineColor);
                pose.popPose();
            }
        }
    }
}
