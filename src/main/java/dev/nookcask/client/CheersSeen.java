package dev.nookcask.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.drink.Cheers;
import dev.nookcask.drink.CheersPose;
import dev.nookcask.drink.CheersPose.One;
import dev.nookcask.drink.CheersPose.Place;
import dev.nookcask.drink.CheersPose.Reach;
import dev.nookcask.drink.CheersPose.Trunk;
import dev.nookcask.drink.DrinkingPose.Raised;
import dev.nookcask.drink.DrinkingPose.Vessel;
import dev.nookcask.drink.Treats;
import dev.nookcask.registry.DrinkParticles;
import dev.nookcask.registry.DrinkSounds;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Glasses held out and clinked, as a client sees them ({@link Cheers} says who, {@link CheersPose} how): each goes out from
 * wherever its holder stands and walks in that moment, they ring where they meet, with a few drops of what is in them, and go
 * back - or on to the lips ({@link DrinkerSeen}, {@link DrinkingHand}; a villager's, {@link TreatSeen}). One's own goes out with
 * the click, before the server has answered.
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class CheersSeen {
    /** A glass held out, on the state someone is drawn from. */
    private static final ContextKey<Out> OUT = new ContextKey<>(NookCask.id("glass_held_out"));

    /** How large a glass is in a hand, of what it is set down, near enough: a display has it exactly. */
    private static final float HELD = 0.55F;

    private static final Cheers.Clicks CLICKS = new Cheers.Clicks();
    private static final Int2ObjectMap<Glass> GLASSES = new Int2ObjectOpenHashMap<>();
    private static final List<Toast> TOASTS = new ArrayList<>();
    private static long ticks;
    /** Whether the button is still down since a drink was given away with it. */
    private static boolean gave;

    private CheersSeen() {}

    /**
     * A glass on its way out, held there or on its way back.
     *
     * @param out   how far, 0 to 1
     * @param trunk how the one who holds it is bent for it by now
     * @param legs  how far the legs of one who sits stay behind the body, which turns to the others, in radians
     * @param rim   where the middle of its rim is, once out, in the world, and which way its side goes up there
     */
    record Out(HumanoidArm arm, float out, Vessel vessel, float size, Raised raised, Trunk trunk, float legs, Vec3 rim, Vec3 rise) {}

    /** One's glass: with which hand, to whom, for how long it has been out or going back, and the toast it is part of. */
    private static final class Glass {
        private final InteractionHand hand;
        private int to;
        private int out;
        private int back = -1;
        private @Nullable Toast toast;

        private Glass(InteractionHand hand) {
            this.hand = hand;
        }

        /** Out again, from as far as it still is. */
        private void raise() {
            if (this.back >= 0) {
                this.out = Math.max(0, CheersPose.BACK - this.back);
                this.back = -1;
            }
        }

        private void lower() {
            if (this.back < 0) {
                this.back = 0;
            }
        }

        /** How far out it is; a tick is counted at its end, and drawn from there to the next. */
        private float out(float partial) {
            return CheersPose.out(this.out - 1 + partial) * (this.back < 0 ? 1 : CheersPose.left(this.back - 1 + partial));
        }
    }

    /** Glasses brought together. */
    private static final class Toast {
        private final List<Cheers.Met.Part> parts;
        /** Where each stood when last seen: one who leaves the game in the middle of it takes no glass from its place. */
        private final One[] seen;
        private int age;

        private Toast(List<Cheers.Met.Part> parts) {
            this.parts = parts;
            this.seen = new One[parts.size()];
        }

        private int of(int who) {
            for (int i = 0; i < this.parts.size(); i++) {
                if (this.parts.get(i).who() == who) {
                    return i;
                }
            }
            return -1;
        }

        /** All of them as they stand; null if one of them never was seen here. */
        private @Nullable List<One> all(ClientLevel level, float partial) {
            for (int i = 0; i < this.seen.length; i++) {
                if (level.getEntity(this.parts.get(i).who()) instanceof LivingEntity who) {
                    this.seen[i] = one(who, this.parts.get(i).hand(), partial, this.parts.get(i).steps());
                } else if (this.seen[i] == null) {
                    return null;
                }
            }
            return List.of(this.seen);
        }
    }

    private static One one(LivingEntity who, InteractionHand hand, float partial, boolean steps) {
        return Cheers.one(who, hand, who.getPosition(partial), Mth.rotLerp(partial, who.yBodyRotO, who.yBodyRot),
                who instanceof ClientAvatarEntity avatar && avatar.getSkin().model() == PlayerModelType.SLIM, steps);
    }

    /**
     * A click with a drink on someone who has one: theirs to clink with, not to be drunk past them. On a villager who has none it is
     * a drink for them; and none of these clicks asks what they have to sell.
     */
    @SubscribeEvent
    static void onClick(PlayerInteractEvent.EntityInteract event) {
        LivingEntity to = Cheers.drinker(event.getTarget());
        if (!(event.getEntity() instanceof LocalPlayer player) || to == null || player.isSecondaryUseActive()) {
            return;
        }
        AbstractVillager villager = to instanceof AbstractVillager one ? one : null;
        InteractionResult result = InteractionResult.CONSUME;
        if (Cheers.drink(player.getItemInHand(event.getHand())) == null) {
            if (villager == null || !Treats.othersTurn(player, event.getHand(), villager)) {
                return;
            }
            result = InteractionResult.PASS;
        } else if (villager == null && Cheers.hand(to) == null) {
            return;
        } else {
            switch (CLICKS.click(ticks, to.getId())) {
                case DRINK -> {
                    if (villager == null) {
                        return;
                    }
                    result = InteractionResult.PASS;
                }
                case RAISE -> {
                    if (villager != null && Treats.drinks(villager)) {
                        break; // when they have done
                    }
                    if (Cheers.hand(to) != null) {
                        hold(player.getId(), event.getHand(), to.getId());
                    } else {
                        gave = true;
                        result = InteractionResult.SUCCESS;
                    }
                    ClientPacketDistributor.sendToServer(new Cheers.Raise(to.getId(), event.getHand()));
                }
                case WAIT -> {}
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(result);
    }

    /** The button held on after a drink is given away: the hand is empty by then, and would ask for a trade. */
    @SubscribeEvent
    static void onButton(InputEvent.InteractionKeyMappingTriggered event) {
        if (gave && event.isUseItem()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(Cheers.Held.TYPE, (held, context) -> {
            if (held.to() >= 0) {
                hold(held.who(), held.hand(), held.to());
                return;
            }
            Glass glass = GLASSES.get(held.who());
            if (glass != null && glass.toast == null) {
                glass.lower();
            }
            if (held.who() == context.player().getId()) {
                CLICKS.takenBack();
            }
        });
        event.register(Cheers.Met.TYPE, (met, context) -> {
            Toast toast = new Toast(met.parts());
            TOASTS.add(toast);
            met.parts().forEach(part -> glass(part.who(), part.hand()).toast = toast);
            if (toast.of(context.player().getId()) >= 0) {
                CLICKS.met(ticks, met.all());
            }
        });
    }

    private static void hold(int who, InteractionHand hand, int to) {
        Glass glass = glass(who, hand);
        glass.to = to;
        glass.toast = null;
    }

    /** {@code who}'s glass, going out if it is not out. */
    private static Glass glass(int who, InteractionHand hand) {
        Glass glass = GLASSES.get(who);
        if (glass == null || glass.hand != hand) {
            GLASSES.put(who, glass = new Glass(hand));
        }
        glass.raise();
        return glass;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        gave &= minecraft.options.keyUse.isDown();
        if (level == null) {
            GLASSES.clear();
            TOASTS.clear();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        ticks++;
        TOASTS.removeIf(toast -> {
            toast.age++;
            if (toast.age - 1 == CheersPose.CLINK) {
                ring(level, toast);
            }
            if (toast.age - 1 < CheersPose.STAY) {
                return false;
            }
            GLASSES.values().stream().filter(glass -> glass.toast == toast).forEach(Glass::lower);
            goOn(minecraft, toast);
            return true;
        });
        GLASSES.int2ObjectEntrySet().removeIf(entry -> {
            Glass glass = entry.getValue();
            if (glass.back < 0) {
                glass.out++;
                if (glass.toast == null && glass.out > Cheers.OFFER + 40) {
                    glass.lower(); // the server said nothing more of it
                }
            } else {
                glass.back++;
            }
            return glass.back > CheersPose.BACK || !(level.getEntity(entry.getIntKey()) instanceof LivingEntity);
        });
    }

    /**
     * The glasses part: whoever still has the button down drinks now, theirs going from the others' straight to the lips. The
     * next click would come up to four ticks later, their glass half way down again.
     */
    private static void goOn(Minecraft minecraft, Toast toast) {
        LocalPlayer player = minecraft.player;
        int mine = player == null ? -1 : toast.of(player.getId());
        if (mine < 0 || minecraft.gameMode == null || !minecraft.options.keyUse.isDown() || player.isUsingItem()) {
            return;
        }
        InteractionHand hand = toast.parts.get(mine).hand();
        if (CLICKS.goesOn(ticks, player.getItemInHand(hand)) && minecraft.gameMode.useItem(player, hand) instanceof InteractionResult.Success) {
            player.itemUsed(hand);
        }
    }

    /** They touch: each vessel rings in its own voice, and a drop or two of each drink jumps over the rims. */
    private static void ring(ClientLevel level, Toast toast) {
        List<One> all = toast.all(level, 1);
        if (all == null) {
            return;
        }
        List<Place> places = CheersPose.places(all);
        RandomSource random = level.getRandom();
        for (int i = 0; i < places.size(); i++) {
            ItemStack stack = level.getEntity(toast.parts.get(i).who()) instanceof LivingEntity who ? Cheers.held(who, toast.parts.get(i).hand()) : ItemStack.EMPTY;
            Fluid drink = Cheers.drink(stack);
            if (drink == null) {
                continue;
            }
            Vec3 at = places.get(i).middle();
            level.playLocalSound(at.x, at.y, at.z, Cheers.rings(stack) ? DrinkSounds.GLASS_CLINK.get() : DrinkSounds.CUP_CLINK.get(), SoundSource.PLAYERS,
                    1, Cheers.pitch(stack) * (0.97F + random.nextFloat() * 0.06F), false);
            Vec3 mouth = CheersPose.rim(Cheers.vessel(stack, HELD), all.get(i).scale(), places.get(i), 0, 0);
            for (int drop = 0; drop < 2; drop++) { // up over the rim, and back into one or the other
                Particle small = Minecraft.getInstance().particleEngine.createParticle(DrinkParticles.drop(drink), mouth.x, mouth.y, mouth.z,
                        (at.x - mouth.x) * 0.1 + (random.nextDouble() - 0.5) * 0.03, 0.035 + random.nextDouble() * 0.015,
                        (at.z - mouth.z) * 0.1 + (random.nextDouble() - 0.5) * 0.03);
                if (small != null) {
                    small.scale(0.6F);
                }
            }
        }
    }

    /** What {@code avatar} holds out, put on the state they are drawn from. */
    static void extract(Avatar avatar, AvatarRenderState state) {
        Glass glass = GLASSES.get(avatar.getId());
        if (glass != null) {
            HumanoidArm arm = glass.hand.asArm(state.mainArm);
            ItemTransform shown = DrinkerSeen.shown(arm == HumanoidArm.RIGHT ? state.rightHandItemState : state.leftHandItemState);
            extract(avatar, state, arm, Cheers.vessel(avatar.getItemInHand(glass.hand), shown.scale().x()));
        }
    }

    /** The {@code vessel} {@code who} holds out, if they do, put on their state: the body turned to it, and a step made if it takes one. */
    static void extract(LivingEntity who, LivingEntityRenderState state, HumanoidArm arm, @Nullable Vessel vessel) {
        Glass glass = GLASSES.get(who.getId());
        if (glass == null || vessel == null || state.isBaby || !(who.level() instanceof ClientLevel level)) {
            return;
        }
        float partial = state.partialTick;
        List<One> all;
        int which = 0;
        float time = -1;
        if (glass.toast != null) {
            all = glass.toast.all(level, partial);
            which = glass.toast.of(who.getId());
            time = glass.toast.age - 1 + partial;
        } else {
            all = level.getEntity(glass.to) instanceof LivingEntity to
                    ? List.of(one(who, glass.hand, partial, false), one(to, InteractionHand.MAIN_HAND, partial, false)) : null;
        }
        if (all == null) {
            return;
        }
        One one = all.get(which);
        Place place = CheersPose.places(all).get(which);
        float gap = CheersPose.gap(time);
        float tip = CheersPose.tip(time);
        Reach reach = CheersPose.reach(vessel, one, place, gap, tip, CheersPose.bent(time));
        float out = glass.out(partial);
        Trunk trunk = reach.trunk().part(out);
        float turned = Mth.rotLerp(out, state.bodyRot, one.turnedTo(place));
        float legs = Mth.wrapDegrees(state.bodyRot - turned);
        state.yRot = Mth.wrapDegrees(state.yRot + legs);
        state.bodyRot = turned;
        Vec3 step = CheersPose.towards(turned).scale(trunk.forward() * CheersPose.PIXEL * one.scale());
        state.x += step.x;
        state.y -= trunk.down() * CheersPose.PIXEL * one.scale();
        state.z += step.z;
        state.setRenderData(OUT, new Out(arm, out, vessel, vessel.scale() * CheersPose.PIXEL * 16 * one.scale(), reach.raised(), trunk,
                one.seated() ? legs * Mth.DEG_TO_RAD : 0, CheersPose.rim(vessel, one.scale(), place, gap, tip).add(reach.back()), CheersPose.rise(vessel, place, tip)));
    }

    /** What the one drawn as {@code state} holds out with {@code arm}; null for nothing. */
    static @Nullable Out out(LivingEntityRenderState state, HumanoidArm arm) {
        Out out = state.getRenderData(OUT);
        return out != null && out.arm == arm ? out : null;
    }

    /** Whether {@code hand} of {@code who} holds a glass out. */
    static boolean holdsOut(int who, InteractionHand hand) {
        Glass glass = GLASSES.get(who);
        return glass != null && glass.hand == hand;
    }

    /** The trunk turned and bent for it, the head and both shoulders with it, and the legs in the stride - or left as they sit. */
    static void bend(HumanoidModel<?> model, HumanoidRenderState state, Out out) {
        Trunk trunk = out.trunk;
        turn(out, model.rightLeg, model.leftLeg);
        if (state.isCrouching) { // bent over as it is, which the game sees to after this
            float twist = trunk.right() ? -trunk.twist() : trunk.twist();
            model.body.yRot += twist;
            round(model.rightArm, twist);
            round(model.leftArm, twist);
            return;
        }
        bend(trunk, model.body, model.head, model.rightLeg, model.leftLeg);
        Trunk upright = trunk.part(0);
        moved(model.rightArm, trunk.shoulder(true).sub(upright.shoulder(true)));
        moved(model.leftArm, trunk.shoulder(false).sub(upright.shoulder(false)));
    }

    /** The legs of one who sits left as they are, the body turned over them. */
    static void turn(Out out, ModelPart... legs) {
        for (ModelPart leg : legs) {
            round(leg, out.legs);
            leg.yRot += out.legs;
        }
    }

    /** The back bent, the head with it, and the legs in the stride. */
    static void bend(Trunk trunk, ModelPart body, ModelPart head, ModelPart rightLeg, ModelPart leftLeg) {
        Vector3f turn = trunk.turn();
        body.xRot += turn.x;
        body.yRot += turn.y;
        body.zRot += turn.z;
        Vector3f neck = trunk.neck();
        moved(body, neck);
        moved(head, neck);
        float stride = trunk.stride();
        if (stride > 0) {
            float walks = 1 - Math.min(1, stride * 10);
            ModelPart ahead = trunk.right() ? rightLeg : leftLeg;
            ModelPart behind = trunk.right() ? leftLeg : rightLeg;
            ahead.xRot = ahead.xRot * walks - stride;
            behind.xRot = behind.xRot * walks + stride;
        }
    }

    /** Carried round the spine. */
    private static void round(ModelPart part, float by) {
        Vector3f at = new Vector3f(part.x, 0, part.z).rotateY(by);
        part.x = at.x;
        part.z = at.z;
    }

    static void moved(ModelPart part, Vector3f by) {
        part.x += by.x;
        part.y += by.y;
        part.z += by.z;
    }

    /** Where one's own eyes see the middle of the rim of {@code out}, as things in the hand are drawn: those are seen narrower than the world. */
    static Vector3f seenAt(Out out) {
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
        Vector3f at = inView(camera, out.rim.subtract(camera.position()));
        at.z *= (float) (Math.tan(camera.getFov() / 2 * Mth.DEG_TO_RAD) / Math.tan(Camera.BASE_HUD_FOV / 2 * Mth.DEG_TO_RAD));
        return at;
    }

    /** How it is turned there: upright in the world, whichever way one looks. */
    static Quaternionf seenTurned(Out out) {
        return new Quaternionf().rotationTo(new Vector3f(0, 1, 0), inView(Minecraft.getInstance().gameRenderer.mainCamera(), out.rise));
    }

    private static Vector3f inView(Camera camera, Vec3 way) {
        return way.toVector3f().rotate(camera.rotation().conjugate(new Quaternionf()));
    }
}
