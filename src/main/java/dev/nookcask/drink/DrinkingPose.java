package dev.nookcask.drink;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import dev.nookworks.decor.TablewareBlock;
import net.minecraft.util.Mth;

/**
 * How a glass or cup goes to the mouth ({@link HandDrinks}): when it is up, how far it is tipped, and, for whoever looks on,
 * where the drinker's arm, head and vessel are. It is carried upright from the side to the lips, tipped over them further with
 * every gulp, and the hand is on it, or on its handle, all the way (the user, 2026-12-25, of a drinker seen from outside:
 * 「ジョッキが逆さまかも。これじゃビール全部こぼれちゃう。」 - the arm was raised as for a horn, and the vessel lay on its side over
 * the fist).
 * <p>
 * Reckoned in the pixels of a player's model as it is drawn: x to their left, y down, z to their back, from the neck of one
 * who stands. Nothing of the client's in here: a test goes through every vessel, arm and tick of it (DrinkingPoseTests).
 */
public final class DrinkingPose {
    /** Ticks a vessel takes to come up, and to go down again. */
    private static final float UP = 6;
    private static final float DOWN = 4;

    /** The lips, under the middle of the head and a little before it, and the shoulders. */
    private static final float LIPS = 1.5F;
    private static final float FACE = 4.35F;
    static final float SHOULDER_OUT = 5;
    static final float SHOULDER_DOWN = 2;
    /** How far one who sneaks carries the head and the shoulders lower. */
    private static final float SNEAKING_HEAD = 4.2F;
    static final float SNEAKING_ARMS = 3.2F;
    /** The handle, or the side the hand is on: straight out to the arm's side, and this far round to the front. */
    private static final float ROUND = 20 * Mth.DEG_TO_RAD;
    /** Where along the arm the vessel is held, and how far the shoulder comes forward or goes back for it. */
    private static final float FIST = 9.3F;
    static final float GIVE = 2.5F;
    private static final Vector3fc UPWARD = new Vector3f(0, -1, 0);
    /** The furthest a vessel is ever tipped, in degrees: its foot no higher than its rim. */
    private static final float MOST = 85;

    private DrinkingPose() {}

    /** How far up it is, {@code time} ticks in: 0 at the side, 1 at the lips. */
    public static float up(float time) {
        return smooth(time / UP) * smooth((HandDrinks.TICKS - time) / DOWN);
    }

    /** How much of it is drunk by then, 0 to 1. */
    public static float drunk(float time) {
        return Math.clamp((time - UP) / (HandDrinks.TICKS - UP - DOWN), 0F, 1F);
    }

    /** The gulps, one every four ticks as they are heard: -1 to 1. */
    public static float gulp(float time) {
        return time > UP ? Mth.sin(time / 4 * Mth.TWO_PI) : 0;
    }

    /** How far it is tipped over the lips, in degrees. */
    public static float tilt(float time) {
        return 20 + 45 * drunk(time) + 2 * gulp(time);
    }

    /** How the head is held to drink, in degrees, down is more: about level, whatever is looked at, and further back with every gulp. */
    public static float headPitch(float looking, float time) {
        return Math.clamp(looking, -25F, 5F) - 12 * drunk(time);
    }

    /** How it is turned from the body, in degrees: no further than the arm reaches, for one whose seat holds the body. */
    public static float headYaw(float turned) {
        return Math.clamp(turned, -50F, 50F);
    }

    /** How far a drinker's head turns before the body comes round with it, in degrees: soon as little as behind a shield. */
    public static float neck(int ticks) {
        return Mth.lerp(smooth((ticks + 1) / UP), 50, 15);
    }

    static float smooth(float part) {
        float p = Math.clamp(part, 0F, 1F);
        return p * p * (3 - 2 * p);
    }

    /**
     * A vessel as the hand and the lips have it: how high its rim is and how far its side is from its middle, in the pixels of
     * its own model, whether it has a handle (at +x), and how large it is shown in the hand.
     */
    public record Vessel(float rim, float half, boolean handle, float scale) {
        /** Of one of the tableware's kinds: the box round one with a handle is wider than the vessel, which is four pixels. */
        public static Vessel of(TablewareBlock.Vessel kind, float scale) {
            return new Vessel((float) kind.rim(), Math.min((float) kind.half(), 2), kind.half() > 2.5, Math.max(scale, 0.1F));
        }

        /** How high up its side the hand is: about the middle, and never over the rim (a hand is four pixels). */
        float heldAt() {
            return Math.min(rim * 0.54F, rim - 2.2F / scale);
        }
    }

    /** Who drinks: with which arm and how thick a one, whether they sneak, and how the head is held to drink, in radians. */
    public record Drinker(boolean right, boolean slim, boolean sneaking, float headPitch, float headYaw) {}

    /**
     * A vessel at the lips and the arm that holds it there.
     *
     * @param turn  how the vessel is turned: its rim is at +y of its model, its handle at +x
     * @param grip  the place on its side the hand is at, in the pixels of its model
     * @param held  where that place is from the shoulder, in the arm's own directions
     * @param armX  how the arm is turned, in radians
     * @param armY  the same
     * @param give  how far the shoulder comes with it
     */
    public record Raised(Quaternionfc turn, Vector3fc grip, Vector3fc held, float armX, float armY, Vector3fc give) {}

    /** {@code vessel} at the lips of {@code drinker}, tipped by {@code tilt} degrees and by as much as the head leans back. */
    public static Raised at(Vessel vessel, Drinker drinker, float tilt) {
        float side = drinker.right ? 1 : -1;
        float lean = Math.min(tilt + Math.max(0, -drinker.headPitch * Mth.RAD_TO_DEG), MOST) * Mth.DEG_TO_RAD;
        Vector3f lips = new Vector3f(0, -LIPS, -FACE).rotateX(drinker.headPitch).rotateY(drinker.headYaw)
                .add(0, drinker.sneaking ? SNEAKING_HEAD : 0, 0);
        // the vessel's own directions: up its side, over to the lips, and out to the hand
        Vector3f rise = new Vector3f(0, -Mth.cos(lean), Mth.sin(lean)).rotateY(drinker.headYaw);
        Vector3f over = new Vector3f(0, Mth.sin(lean), Mth.cos(lean)).rotateY(drinker.headYaw);
        Vector3f out = new Vector3f(-side, 0, 0).rotateY(drinker.headYaw).mul(Mth.cos(ROUND)).sub(new Vector3f(over).mul(Mth.sin(ROUND)));
        Quaternionf turn = new Quaternionf().setFromNormalized(new Matrix3f(out, rise, new Vector3f(out).cross(rise)));

        // the edge of its rim is on the lips; from there to the place on its side the hand is at
        float up = vessel.heldAt();
        Vector3f grip = new Vector3f(lips).sub(new Vector3f(over).mul(vessel.half * vessel.scale))
                .sub(new Vector3f(rise).mul((vessel.rim - up) * vessel.scale)).add(new Vector3f(out).mul(vessel.half * vessel.scale));
        float thick = drinker.slim ? 1.5F : 2;
        Vector3f hand = new Vector3f(out).mul(thick + (vessel.handle ? 0.35F : -0.3F)).add(grip);

        return laid(turn, new Vector3f(8 + vessel.half, up, 8), grip, hand,
                new Vector3f(-side * SHOULDER_OUT, SHOULDER_DOWN + (drinker.sneaking ? SNEAKING_ARMS : 0), 0), drinker.right, drinker.slim, FIST, GIVE);
    }

    /** How far {@code hand} is from {@code shoulder} along an arm laid to it, whose middle is beside the shoulder's own. */
    static float along(Vector3fc hand, Vector3fc shoulder, boolean slim) {
        float beside = slim ? 0.5F : 1;
        return Mth.sqrt(Math.max(0.01F, hand.distanceSquared(shoulder) - beside * beside));
    }

    /**
     * An arm laid from the shoulder to the hand, and what it holds: down its middle, which is beside the shoulder's own.
     *
     * @param turn     how what is held is turned
     * @param side     the place on its side the hand is at, in the pixels of its model
     * @param grip     where that place is
     * @param hand     where the arm's middle comes to, {@code fist} pixels down it
     * @param shoulder where the arm hangs from
     * @param back     how far at most the shoulder goes back for it (forward, {@link #GIVE})
     */
    static Raised laid(Quaternionfc turn, Vector3fc side, Vector3fc grip, Vector3fc hand, Vector3fc shoulder, boolean right, boolean slim,
            float fist, float back) {
        Vector3f way = hand.sub(shoulder, new Vector3f());
        float beside = (right ? 1 : -1) * (slim ? -0.5F : -1);
        float far = along(hand, shoulder, slim);
        float armX = -(float) Math.acos(Math.clamp(way.y / far, -1F, 1F));
        float ahead = far * Mth.sin(armX);
        float armY = (float) Math.atan2(ahead * way.x - beside * way.z, beside * way.x + ahead * way.z);
        Vector3f give = new Vector3f(0, Math.clamp(far - fist, -back, GIVE), 0).rotateX(armX).rotateY(armY);

        // a slim arm's hand holds things half a pixel further in (PlayerModel.translateToHand)
        Vector3f held = grip.sub(shoulder, new Vector3f()).sub(slim ? (right ? 0.5F : -0.5F) : 0, 0, 0).sub(give).rotateY(-armY).rotateX(-armX);
        return new Raised(turn, side, held, armX, armY, give);
    }

    /**
     * A vessel in the hand, on its way {@code up} from how it is held at rest to the lips, or out to another's: turned evenly from
     * the one to the other however the arm goes, so that it stays upright on the way, and never out of the hand.
     *
     * @param right     whether it is the right hand
     * @param rests     its model, in blocks, as it is held at rest, from the shoulder in the arm's own directions
     * @param armRested how the arm would be turned at rest
     * @param arm       how it is turned
     * @return the motion that takes it from {@code rests} to there
     */
    public static Matrix4f carried(Raised raised, boolean right, float up, Matrix4fc rests, Quaternionfc armRested, Quaternionfc arm) {
        Quaternionf inHand = rests.getUnnormalizedRotation(new Quaternionf());
        Quaternionf rested = new Quaternionf(armRested).mul(inHand);
        Vector3f rise = rise(rested).lerp(rise(raised.turn), up).normalize();
        Quaternionf turned = turned(rise, Mth.lerp(up, handle(rested, right), handle(raised.turn, right)), right);
        Vector3f from = rests.transformPosition(new Vector3f(raised.grip).div(16));
        Vector3f to = new Vector3f(raised.held).div(16);
        return new Matrix4f().translation(new Vector3f(from).lerp(to, up))
                .rotate(new Quaternionf(arm).conjugate().mul(turned).mul(inHand.conjugate())).translate(from.negate());
    }

    /** Which way the side of a vessel goes up. */
    private static Vector3f rise(Quaternionfc turn) {
        return turn.transform(new Vector3f(0, 1, 0));
    }

    /**
     * Which way its handle is, were it upright: 0 to the drinker's back, a quarter round at the arm's side, a half round in
     * front, and never counted the other way about, so that every handle goes round to the front by the arm's side.
     */
    private static float handle(Quaternionfc turn, boolean right) {
        Vector3f handle = new Quaternionf().rotationTo(rise(turn), UPWARD).transform(turn.transform(new Vector3f(1, 0, 0)));
        float round = (float) Math.atan2(right ? -handle.x : handle.x, handle.z);
        return round < -Mth.HALF_PI ? round + Mth.TWO_PI : round;
    }

    /** A vessel whose side goes up along {@code rise} and whose handle is {@code round} the drinker ({@link #handle}). */
    private static Quaternionf turned(Vector3fc rise, float round, boolean right) {
        Vector3f handle = new Vector3f(right ? -Mth.sin(round) : Mth.sin(round), 0, Mth.cos(round));
        return new Quaternionf().rotationTo(UPWARD, rise)
                .mul(new Quaternionf().setFromNormalized(new Matrix3f(handle, UPWARD, new Vector3f(handle).cross(UPWARD))));
    }
}
