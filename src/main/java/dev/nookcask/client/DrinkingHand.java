package dev.nookcask.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.drink.Cheers;
import dev.nookcask.drink.DrinkingPose;
import dev.nookcask.drink.HandDrinks;
import dev.nookworks.decor.TablewareBlock;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * A glass or cup seen going to the mouth as it is drunk from ({@link HandDrinks}): brought up before the drinker, its rim
 * tipped to them further with every gulp, and taken down empty (the user, 2026-12-20: 「ちゃんと、手に持って、口に運んで、ぐびぐび
 * 飲んで」). Vanilla's own motion for a drink is made for a flat bottle, and leaves a low cup under the edge of the screen.
 * What others see of it is {@link DrinkerSeen}'s. Held out to another's glass ({@link CheersSeen}) it goes to where the two meet
 * in the world, and on to the mouth from there; so does a bottle of the Bottler's, which is drunk as the game has it.
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class DrinkingHand implements IClientItemExtensions {
    /** How far over the hand a vessel's rim is, in blocks. */
    private static final float RIM = 0.14F;

    private DrinkingHand() {}

    /** Every tableware, Nookworks' too, and the bottled drinks; one that has a look of its own by then keeps it. */
    @SubscribeEvent
    static void register(RegisterClientExtensionsEvent event) {
        DrinkingHand hand = new DrinkingHand();
        for (Item item : BuiltInRegistries.ITEM) {
            if ((item instanceof BlockItem block && block.getBlock() instanceof TablewareBlock || item instanceof BottledDrinkItem)
                    && !event.isItemRegistered(item)) {
                event.registerItem(hand, item);
            }
        }
    }

    @Override
    public HumanoidModel.@Nullable ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return entity.isUsingItem() && entity.getUsedItemHand() == hand && HandDrinks.in(stack) != null
                || CheersSeen.holdsOut(entity.getId(), hand) && Cheers.drink(stack) != null ? DrinkerSeen.DRINKING.getValue() : null;
    }

    @Override
    public boolean applyCustomHandTransform(PoseStack pose, PlayerRenderState state, HumanoidArm arm, ItemStack stack, float partialTick,
            float equip, float swing) {
        var avatar = state.avatarRenderState;
        if (avatar == null) {
            return false;
        }
        int left = state.firstPersonHandsAndItems.useItemRemainingTicks;
        boolean uses = avatar.isUsingItem && left > 0 && avatar.useItemHand.asArm(avatar.mainArm) == arm;
        boolean drinks = uses && HandDrinks.in(stack) != null;
        CheersSeen.Out out = CheersSeen.out(avatar, arm);
        if (!drinks && out == null) {
            return false;
        }
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        boolean main = arm == avatar.mainArm;
        Vector3f rim = new Vector3f(side * 0.56F, -0.52F + RIM - (out == null ? 0 : equip * 0.6F), -0.72F);
        Quaternionf turned = new Quaternionf();
        float size = 1;
        if (uses && !drinks) { // drunk as the game has it, from the side: there from the others'
            float still = left - partialTick + 1;
            float part = Math.min(1, still / (main ? state.firstPersonHandsAndItems.mainHandUseDuration : state.firstPersonHandsAndItems.offHandUseDuration));
            float over = 1 - (float) Math.pow(part, 27);
            turned.rotationYXZ(side * over * Mth.HALF_PI, over * 10 * Mth.DEG_TO_RAD, side * over * 30 * Mth.DEG_TO_RAD);
            turned.transform(rim).add(side * over * 0.6F, over * -0.5F + (part < 0.8F ? Mth.abs(Mth.cos(still / 4 * Mth.PI)) * 0.1F : 0), 0);
        }
        if (out != null) {
            ItemTransform shown = DrinkerSeen.shown(main ? state.firstPersonHandsAndItems.mainHandRenderState : state.firstPersonHandsAndItems.offHandRenderState);
            // where in the hand the rim is that goes to meet the others: a bottle's shoulder is not as high as a glass's
            float height = (out.vessel().rim() / 16 - 0.5F) * shown.scale().y() + shown.translation().y();
            size = Mth.lerp(out.out(), 1, out.size() / shown.scale().x());
            turned.slerp(CheersSeen.seenTurned(out), out.out());
            rim.lerp(CheersSeen.seenAt(out), out.out()).add(turned.transform(new Vector3f(0, (RIM - height) * size * out.out(), 0)));
        }
        if (drinks) { // its rim stays at the mouth, and its foot rises
            float time = HandDrinks.TICKS - (left - partialTick + 1);
            float up = DrinkingPose.up(time);
            rim.lerp(new Vector3f(side * 0.02F, -0.2F + DrinkingPose.gulp(time) * 0.006F, -0.52F), up);
            turned.slerp(new Quaternionf().rotationX(DrinkingPose.tilt(time) * Mth.DEG_TO_RAD), up);
            size = Mth.lerp(up, size, 1);
        }
        pose.translate(rim.x, rim.y, rim.z);
        pose.rotate(turned);
        pose.scale(size, size, size);
        pose.translate(0, -RIM, 0);
        return true;
    }
}
