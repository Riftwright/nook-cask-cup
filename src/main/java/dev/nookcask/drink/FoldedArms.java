package dev.nookcask.drink;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import dev.nookcask.drink.DrinkingPose.Raised;
import dev.nookcask.drink.DrinkingPose.Vessel;
import net.minecraft.util.Mth;

/**
 * How a villager holds a glass ({@link Treats}): before the chest, in the arms they keep folded - the game's own, so that whatever
 * a profession or a pack dresses them in fits. The arms go out with it to another's ({@link CheersPose}) and up with it under the
 * nose; the glass stays in the hands, and upright but for the lips.
 * <p>
 * Reckoned as {@link DrinkingPose} is, in the pixels of a villager's model, which are as large as a player's: x to their left, y
 * down, z to their back, from the neck. A test goes through all of it (TreatPoseTests).
 */
public final class FoldedArms {
    /** Where they hang from, and how they are turned as the game folds them, in radians. */
    public static final Vector3fc SHOULDERS = new Vector3f(0, 3, -1);
    private static final float FOLDED = -0.75F;
    /** Where the glass is held as they are folded: before the hands. The same place from the shoulders, in the arms' own directions. */
    private static final Vector3fc BEFORE = new Vector3f(0, 5.2F, -6);
    private static final Vector3fc HOLD = BEFORE.sub(SHOULDERS, new Vector3f()).rotateX(-FOLDED);
    /** Where it is as they go out or up: on the hands, so far back that its foot does not stick out of the sleeves; and how far that is. */
    private static final Vector3fc ON_THEM = new Vector3f(0, 4.2F, -2.8F);
    static final float LENGTH = ON_THEM.length();
    /** The top of the hands as they are up, where a saucer lies. */
    private static final Vector3fc TOP = new Vector3f(0, 4.2F, -2);
    /** How far over its foot it is held, a low cup by its middle; and how far the shoulders come with it, or go back. */
    private static final float OVER = 1.7F;
    static final float GIVE = 2.4F;
    private static final float BACK = 1;

    /** Where the rim is laid on to drink: just under the nose, whose tip is over what is in the glass. */
    private static final float LIPS = 1.2F;
    private static final float FACE = 5;

    private FoldedArms() {}

    /** The arms as they are turned, about x, y and z, and moved; and what takes the vessel's model, in blocks, to its place in them. */
    public record Pose(Vector3f turn, Vector3f moved, Matrix4f held) {}

    /** How high up its side {@code vessel} is held, in the pixels of its model. */
    static float heldAt(Vessel vessel) {
        return Math.min(OVER / vessel.scale(), vessel.rim() / 2);
    }

    /** {@code vessel}'s model, in blocks, as it stands in the folded arms: upright, its handle to their right. */
    private static Matrix4f rests(Vessel vessel) {
        return saucer(vessel, 0);
    }

    /**
     * The saucer of a cup that is {@code part} of the way up from it: from where the two stood, before the hands, it comes to lie on
     * them. What takes its model, in blocks, there, as {@link Pose#held} does the cup's.
     */
    public static Matrix4f saucer(Vessel cup, float part) {
        return new Matrix4f().translation(HOLD.lerp(TOP, part, new Vector3f()).div(16)).rotateX(Mth.lerp(part, -FOLDED, Mth.HALF_PI)).rotateZ(Mth.PI)
                .scale(cup.scale()).translate(-0.5F, -Mth.lerp(part, heldAt(cup), 0) / 16, -0.5F);
    }

    /**
     * The arms turned, from {@code shoulders}, so that what they hold is at {@code grip}.
     *
     * @param turn how the vessel is turned: its rim is at +y of its model, its handle at +x
     * @param at   how high up its middle it is held, in the pixels of its model ({@link #heldAt})
     */
    static Raised laid(Quaternionfc turn, float at, Vector3fc grip, Vector3fc shoulders) {
        Vector3f way = grip.sub(shoulders, new Vector3f());
        float far = Math.max(0.1F, way.length());
        float armX = (float) (Mth.atan2(-Math.hypot(way.x, way.z), way.y) - Mth.atan2(ON_THEM.z(), ON_THEM.y()));
        float armY = (float) Mth.atan2(-way.x, -way.z);
        return new Raised(turn, new Vector3f(8, at, 8), ON_THEM, armX, armY, way.mul(Math.clamp(far - LENGTH, -BACK, GIVE) / far));
    }

    /** How far {@code vessel} is tipped over the lips {@code time} ticks into a drink, in degrees: the nose is in the way of more. */
    private static float tilt(float time) {
        return 12 + 16 * DrinkingPose.drunk(time) + 2 * DrinkingPose.gulp(time);
    }

    /** How the head is held to drink, in degrees, down is more: level, and further back with every gulp. */
    public static float headPitch(float looking, float time) {
        return Math.clamp(looking, -10F, 0F) - 3 - 13 * DrinkingPose.drunk(time);
    }

    /** How it is turned from the body, in degrees: no further than the arms go. */
    public static float headYaw(float turned) {
        return Math.clamp(turned, -20F, 20F);
    }

    /**
     * {@code vessel} at the lips {@code time} ticks into a drink, the head held so, in degrees; {@code mouth}: the same one, as high
     * and as wide as where it is drunk from, which of a bottle is the end of its neck.
     */
    public static Raised drinking(Vessel vessel, Vessel mouth, float headPitch, float headYaw, float time) {
        float pitch = headPitch * Mth.DEG_TO_RAD, yaw = headYaw * Mth.DEG_TO_RAD;
        float lean = tilt(time) * Mth.DEG_TO_RAD + Math.max(0, -pitch);
        Vector3f lips = new Vector3f(0, LIPS, -FACE).rotateX(pitch).rotateY(yaw);
        Vector3f rise = new Vector3f(0, -Mth.cos(lean), Mth.sin(lean)).rotateY(yaw);
        Vector3f over = new Vector3f(0, Mth.sin(lean), Mth.cos(lean)).rotateY(yaw);
        Vector3f handle = new Vector3f(-1, 0, 0).rotateY(yaw);
        Quaternionf turn = new Quaternionf().setFromNormalized(new Matrix3f(handle, rise, new Vector3f(handle).cross(rise)));
        float at = heldAt(vessel);
        return laid(turn, at, lips.sub(over.mul(mouth.half() * mouth.scale())).sub(rise.mul((mouth.rim() - at) * mouth.scale())), SHOULDERS);
    }

    /**
     * {@code vessel} in the arms, so far {@code out} to where {@code others} has it, from the chest, and from there so far
     * {@code up} to {@code lips}.
     */
    public static Pose pose(Vessel vessel, @Nullable Raised others, float out, @Nullable Raised lips, float up) {
        Pose pose = new Pose(new Vector3f(FOLDED, 0, 0), new Vector3f(), rests(vessel));
        if (others != null) {
            pose = carried(pose, others, out);
        }
        return lips != null ? carried(pose, lips, up) : pose;
    }

    private static Pose carried(Pose from, Raised to, float part) {
        Vector3f turn = from.turn.lerp(new Vector3f(to.armX(), to.armY(), 0), part, new Vector3f());
        Matrix4f way = DrinkingPose.carried(to, true, part, from.held, turned(from.turn), turned(turn));
        return new Pose(turn, to.give().mul(part, new Vector3f()).add(from.moved), way.mul(from.held));
    }

    private static Quaternionf turned(Vector3f turn) {
        return new Quaternionf().rotationZYX(turn.z, turn.y, turn.x);
    }
}
