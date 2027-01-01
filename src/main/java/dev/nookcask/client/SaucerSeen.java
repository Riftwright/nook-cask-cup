package dev.nookcask.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;

import dev.nookcask.NookCask;
import dev.nookcask.drink.Saucers;
import dev.nookcask.drink.Treats;
import dev.nookcask.registry.DrinkVessels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * A cup carried with its saucer ({@link Saucers}): it stands on it in the hand as it did on the table. Drunk from, or held out to
 * another's glass, it goes up alone - its item's model asks {@code "property": "nookcask:off_its_saucer"} - and the saucer stays: to
 * the drinker's own eyes where it was, to others' in the other hand, where that is free. A villager's lies on their hands ({@link TreatSeen}).
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class SaucerSeen {
    private SaucerSeen() {}

    /** Whether the cup in {@code hand} of {@code who} is off its saucer just now. */
    private static boolean off(LivingEntity who, InteractionHand hand) {
        return who.isUsingItem() && who.getUsedItemHand() == hand || CheersSeen.holdsOut(who.getId(), hand)
                || who instanceof AbstractVillager villager && Treats.drinks(villager);
    }

    private static boolean leavesSaucer(LivingEntity who, InteractionHand hand, ItemStack cup) {
        return !Saucers.without(cup).isEmpty() && off(who, hand);
    }

    /** The saucer that the {@code cup} in {@code hand} of {@code who} is off just now, to be drawn by {@link #submit}; null where it is off none. */
    static @Nullable ItemStackRenderState left(LivingEntity who, InteractionHand hand, ItemStack cup) {
        if (!leavesSaucer(who, hand, cup)) {
            return null;
        }
        ItemStackRenderState saucer = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(saucer, new ItemStack(DrinkVessels.SAUCER.get()), ItemDisplayContext.NONE, who.level(), null, 0);
        return saucer;
    }

    /** Its model where {@code pose} is: from its own corner, in blocks. */
    static void submit(ItemStackRenderState saucer, PoseStack pose, SubmitNodeCollector collector, int light, int outline) {
        pose.translate(0.5F, 0.5F, 0.5F); // (the game takes half a block off)
        saucer.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, outline);
    }

    /** The same, asked by the cup's item model. */
    public record OffItsSaucer() implements ConditionalItemModelProperty {
        private static final MapCodec<OffItsSaucer> CODEC = MapCodec.unit(new OffItsSaucer());

        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext shown) {
            HumanoidArm arm = shown.leftHand() ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
            return owner != null && off(owner, owner instanceof AbstractVillager || arm == owner.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        }

        @Override
        public MapCodec<OffItsSaucer> type() {
            return CODEC;
        }
    }

    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(ClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE, types -> types.register(NookCask.id("off_its_saucer"), OffItsSaucer.CODEC));
    }

    /** One's own: under where the cup was carried. */
    @SubscribeEvent
    static void onHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStackRenderState saucer = player == null ? null : left(player, event.getHand(), event.getItemStack());
        if (saucer == null) {
            return;
        }
        var hands = event.getPlayerState().firstPersonHandsAndItems;
        ItemStackRenderState cup = event.getHand() == InteractionHand.MAIN_HAND ? hands.mainHandRenderState : hands.offHandRenderState;
        if (cup.isEmpty()) {
            return;
        }
        boolean left = event.getHand().asArm(player.getMainArm()) == HumanoidArm.LEFT;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate((left ? -1 : 1) * 0.56F, -0.52F - event.getEquipProgress() * 0.6F, -0.72F); // as the game holds what is in a hand
        DrinkerSeen.shown(cup).apply(left, pose.last());
        submit(saucer, pose, event.getSubmitNodeCollector(), event.getPackedLight(), 0);
        pose.popPose();
    }

    /** Another's: held in their other hand. */
    @SubscribeEvent
    static void states(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                for (InteractionHand hand : InteractionHand.values()) {
                    InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                    if (leavesSaucer(avatar, hand, avatar.getItemInHand(hand)) && avatar.getItemInHand(other).isEmpty()) {
                        boolean right = other.asArm(state.mainArm) == HumanoidArm.RIGHT;
                        ItemStack saucer = new ItemStack(DrinkVessels.SAUCER.get());
                        Minecraft.getInstance().getItemModelResolver().updateForLiving(right ? state.rightHandItemState : state.leftHandItemState, saucer,
                                right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, avatar);
                        if (right) {
                            state.rightHandItemStack = saucer;
                            state.rightArmPose = HumanoidModel.ArmPose.ITEM;
                        } else {
                            state.leftHandItemStack = saucer;
                            state.leftArmPose = HumanoidModel.ArmPose.ITEM;
                        }
                    }
                }
            }
        });
    }
}
