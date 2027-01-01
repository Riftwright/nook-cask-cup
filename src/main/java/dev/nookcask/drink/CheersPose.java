package dev.nookcask.drink;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import dev.nookcask.drink.DrinkingPose.Raised;
import dev.nookcask.drink.DrinkingPose.Vessel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * How glasses are clinked ({@link Cheers}): when each goes out, touches the others and is taken back; where they meet, in the
 * middle between those who hold them; and, for whoever looks on, how one reaches there - the body turned to it, the arm laid
 * out level with the glass upright before the fist, and from further off the shoulder brought round, the back bent and a step
 * made, so that two who can click on each other can clink. A villager, whose arms are folded and short, comes with them as they
 * are ({@link FoldedArms}); the others' reach the further for it.
 * <p>
 * Reckoned as {@link DrinkingPose} is, in the pixels of a player's model, from the neck; places in the world are in blocks.
 * Nothing of the client's in here: the server asks it whether two reach each other, and a test goes through all of it
 * (CheersPoseTests).
 */
public final class CheersPose {
    /** Ticks into a toast at which the glasses touch, until which they stay out, and that they take to go back. */
    public static final int CLINK = 6;
    public static final int STAY = 11;
    public static final int BACK = 6;
    /** A whole toast. */
    public static final int LASTS = STAY + BACK;

    /** A pixel of a player's model, in blocks. */
    public static final float PIXEL = 0.9375F / 16;
    /** The neck over the ground, in those: a model is drawn a hair higher than it stands. */
    private static final float NECK = 1.501F * 16;
    private static final float SNEAKING_DOWN = 2 / 16F;

    /** How far short of the others' a glass is held out, for one who is not ready yet. */
    private static final float SHORT = 2.5F;
    /** How far it leans to them, so that the rims touch and not the feet. */
    private static final float TIP = 10;
    /** Its rim over the middle of the fist, which holds it by its back or its handle. */
    private static final float OVER = 3;
    /**
     * How much of half its width a glass stands over to the side its holder's arm is on, and from how far round there it is
     * brought, in degrees: so each sees the other's beside their own as they ring, and not behind it.
     */
    private static final float ASIDE = 0.75F;
    private static final float ROUND = 40;

    /** The arm, from the shoulder to the end of the fist, and how much of what the shoulder gives is easily given. */
    private static final float ARM = 10;
    private static final float EASY = 1.5F;
    private static final float EASY_BACK = 1.2F;
    /** The hips, which the trunk bends and the legs turn on; and how far, in radians: round, back again, over and in a stride. */
    private static final float HIPS = 12;
    private static final float TWIST = 25 * Mth.DEG_TO_RAD;
    private static final float TWIST_BACK = 15 * Mth.DEG_TO_RAD;
    private static final float LEAN = 20 * Mth.DEG_TO_RAD;
    private static final float STRIDE = 27 * Mth.DEG_TO_RAD;
    /** One who sits turns above the hips, the legs staying as they are, so many degrees; and leans further over, across a table. */
    private static final float SEATED_TURN = 60;
    private static final float SEATED_LEAN = 30 * Mth.DEG_TO_RAD;
    /** Folded arms reach so much of a stretched one; those who have them bow no further than a long robe hides, or lean back. */
    private static final float FOLDED_REACH = 0.7F;
    private static final float FOLDED_LEAN = 14 * Mth.DEG_TO_RAD;
    private static final float FOLDED_BACK = 8 * Mth.DEG_TO_RAD;
    private static final float FOLDED_EASY = 0.8F;
    /** How far under level they stay, as they are folded, for one who stands close; and how much say they have in how high it is. */
    private static final float FOLDED_DOWN = 2.4F;
    private static final double FOLDED_SAY = 2;
    /** The least between two glasses side by side in a ring of many, in degrees. */
    private static final float ELBOW_ROOM = 60;

    private CheersPose() {}

    /** How far out a glass is, {@code time} ticks after it went: 0 at the side, 1 where it is held out to. */
    public static float out(float time) {
        return DrinkingPose.smooth(time / CLINK);
    }

    /** What is left of that, so many ticks after it began to go back. */
    public static float left(float time) {
        return 1 - DrinkingPose.smooth(time / BACK);
    }

    /**
     * How far it still is from the others', in pixels, {@code time} ticks into a toast (none yet: 0 or less): drawn back a
     * little, brought to them with a will, and thrown off a hair as they ring.
     */
    public static float gap(float time) {
        if (time >= CLINK) {
            return 0.15F * DrinkingPose.smooth((time - CLINK) / 2);
        }
        float part = Math.max(0, time) / CLINK;
        return SHORT * (1 - part * part) + 1.5F * Mth.sin(Mth.PI * part) * (1 - part);
    }

    /** How far it leans to the others, in degrees: knocked upright for a moment as they ring. */
    public static float tip(float time) {
        return TIP - 5 * Mth.sin(Mth.PI * Math.clamp((time - CLINK) / 4, 0F, 1F));
    }

    /** How much one bends and steps to them: one who only holds a glass out stands where they are. */
    public static float bent(float time) {
        return DrinkingPose.smooth(time / CLINK);
    }

    /**
     * One who holds a glass out.
     *
     * @param at     where they stand or sit
     * @param turned how their body is turned, in degrees: they turn to the others, one who sits as far as the hips let them
     * @param scale  how large they are
     * @param steps  whether there is room to step forward
     * @param folded whether it is a villager, holding it in both arms before them
     */
    public record One(Vec3 at, float turned, float scale, boolean right, boolean slim, boolean sneaking, boolean seated, boolean steps, boolean folded) {
        /** The same one, with room to step forward or none. */
        public One stepping(boolean steps) {
            return new One(this.at, this.turned, this.scale, this.right, this.slim, this.sneaking, this.seated, steps, this.folded);
        }

        /** How far they reach, against others. */
        private float reach() {
            return this.folded ? this.scale * FOLDED_REACH : this.scale;
        }

        /** How the body is turned as the glass is out. */
        public float turnedTo(Place place) {
            return this.seated ? this.turned + Math.clamp(Mth.wrapDegrees(place.way - this.turned), -SEATED_TURN, SEATED_TURN) : place.way;
        }
    }

    /**
     * Where one's glass goes.
     *
     * @param middle  where they all meet, at the height of their rims
     * @param way     which way that is from where they stand, in degrees as a body is turned
     * @param heading which way the glass goes there: {@code way}, but for those who stand too close to a neighbour
     * @param apart   how far round the next one's glass is, in radians
     * @param side    to which side of its holder every glass stands: 1 the right, -1 the left
     */
    public record Place(Vec3 middle, float way, float heading, float apart, int side) {}

    /** A glass there, in the world: the middle of its rim's front, which way its side goes up, and which way its back is. */
    private record Stand(Vec3 front, Vec3 rise, Vec3 back) {
        /**
         * A {@code vessel} of one so large, {@code gap} pixels short of the others and leaning to them by {@code tip} degrees.
         * Touching, its front lies on the next one's side, all of them round the middle like the sails of a windmill; of two,
         * front on front.
         */
        static Stand of(Vessel vessel, float scale, Place place, float gap, float tip) {
            Vec3 ahead = towards(place.heading);
            Vec3 to = towards(place.heading - place.side * ROUND);
            float half = vessel.half() * vessel.scale();
            Vec3 front = towards(place.heading + place.side * 90).scale(ASIDE * half).subtract(ahead.scale((1 - ASIDE) * half / Math.tan(place.apart / 2)))
                    .subtract(to.scale(gap));
            Vec3 rise = to.scale(Mth.sin(tip * Mth.DEG_TO_RAD)).add(0, Mth.cos(tip * Mth.DEG_TO_RAD), 0);
            return new Stand(place.middle.add(front.scale(PIXEL * scale)), rise, rise.scale(ahead.dot(rise)).subtract(ahead).normalize());
        }
    }

    /** The way someone turned so faces. */
    public static Vec3 towards(float turned) {
        return new Vec3(-Mth.sin(turned * Mth.DEG_TO_RAD), 0, Mth.cos(turned * Mth.DEG_TO_RAD));
    }

    /** How someone at {@code from} is turned to {@code to}, in degrees. */
    public static float turnedTo(Vec3 from, Vec3 to) {
        return (float) Mth.atan2(from.x - to.x, to.z - from.z) * Mth.RAD_TO_DEG;
    }

    /**
     * Where they all meet, and each one's place there: between two, the glass of the one who reaches further - who is larger, or
     * whose arms are not folded - coming further; of more, where the one who has it furthest has it nearest, not drawn to the side
     * where most of them are.
     */
    public static List<Place> places(List<One> all) {
        double x = 0, y = 0, z = 0, weights = 0;
        for (One one : all) {
            double weight = 1 / one.reach();
            x += one.at.x * weight;
            z += one.at.z * weight;
            weights += weight;
        }
        x /= weights;
        z /= weights;
        for (int step = 1; step < 200 && all.size() > 2; step++) { // to the furthest of them, less far each time
            One furthest = null;
            double most = -1;
            for (One one : all) {
                double far = Mth.lengthSquared(one.at.x - x, one.at.z - z) / Mth.square(one.reach());
                if (far > most) {
                    most = far;
                    furthest = one;
                }
            }
            x += (furthest.at.x - x) / (step + 1);
            z += (furthest.at.z - z) / (step + 1);
        }
        boolean folded = all.stream().anyMatch(One::folded);
        double says = 0;
        for (One one : all) { // folded arms go up and down the least
            double say = one.folded ? FOLDED_SAY : 1;
            y += rims(one, Math.hypot(one.at.x - x, one.at.z - z), folded) * say;
            says += say;
        }
        y /= says;
        Vec3 middle = new Vec3(x, y, z);

        int count = all.size();
        float[] ways = new float[count];
        for (int i = 0; i < count; i++) {
            One one = all.get(i);
            ways[i] = middle.distanceToSqr(one.at.x, y, one.at.z) < 1.0E-4 ? one.turned : turnedTo(one.at, middle);
        }
        // round the ring, each no closer to the next than there is room for a glass and a fist
        int[] round = IntStream.range(0, count).boxed().sorted(Comparator.comparingDouble(i -> Mth.positiveModulo(ways[i], 360))).mapToInt(i -> i).toArray();
        float[] headings = new float[count];
        for (int i = 0; i < count; i++) {
            headings[i] = Mth.positiveModulo(ways[round[i]], 360);
        }
        float room = Math.min(ELBOW_ROOM, 360F / count);
        for (int pass = 0; pass < 24; pass++) {
            for (int i = 0; i < count; i++) {
                float short_ = room - after(headings, i);
                if (short_ > 0) {
                    headings[i] -= short_ / 2;
                    headings[(i + 1) % count] += short_ / 2;
                }
            }
        }
        int side = all.stream().mapToInt(one -> one.folded ? 0 : one.right ? 1 : -1).sum() < 0 ? -1 : 1;
        Place[] places = new Place[count];
        for (int i = 0; i < count; i++) {
            float apart = Math.min(after(headings, i), after(headings, (i + count - 1) % count));
            places[round[i]] = new Place(middle, ways[round[i]], headings[i], Math.clamp(apart, 1, 180) * Mth.DEG_TO_RAD, side);
        }
        return new ArrayList<>(List.of(places));
    }

    /** How far round the ring the one after the {@code i}th is. */
    private static float after(float[] headings, int i) {
        boolean last = i == headings.length - 1;
        return headings[last ? 0 : i + 1] + (last ? 360 : 0) - headings[i];
    }

    /**
     * How high {@code one} would have the rims: the arm level, and up only when the others stand too near to hold it out - or down,
     * to one with {@code folded} arms among them, which are up before the face soon.
     */
    private static double rims(One one, double far, boolean folded) {
        float ahead = (float) Math.max(0, far / (PIXEL * one.scale) - 2.2);
        if (one.folded) {
            float down = Math.min(FOLDED_DOWN, Mth.sqrt(Math.max(0, Mth.square(FoldedArms.LENGTH) - Mth.square(ahead))));
            return one.at.y + (NECK - FoldedArms.SHOULDERS.y() - down + 2) * PIXEL * one.scale;
        }
        float up = Mth.sqrt(Math.clamp(81 - Mth.square(DrinkingPose.SHOULDER_OUT - 1) - Mth.square(ahead), 0F, 60F)) * (folded ? -1 : 1);
        float shoulder = NECK - DrinkingPose.SHOULDER_DOWN - (one.sneaking ? DrinkingPose.SNEAKING_ARMS + SNEAKING_DOWN / PIXEL : 0);
        return one.at.y + (shoulder + up + OVER) * PIXEL * one.scale;
    }

    /** From the pixels of a player's model, from the neck, to blocks from where they stand: as one who is turned so is drawn. */
    public static Matrix4f drawn(One one, float turned) {
        return new Matrix4f().translate(0, one.sneaking ? -SNEAKING_DOWN * one.scale : 0, 0).scale(one.scale)
                .rotateY((180 - turned) * Mth.DEG_TO_RAD).scale(-1, -1, 1).scale(PIXEL).translate(0, -NECK, 0);
    }

    /** How a trunk is held: turned about the spine, the shoulder of {@code right} forward; bent over; and the legs in a stride. */
    public record Trunk(boolean right, float twist, float lean, float stride) {
        /** So much of it. */
        public Trunk part(float part) {
            return new Trunk(this.right, this.twist * part, this.lean * part, this.stride * part);
        }

        private Quaternionf bent() {
            return new Quaternionf().rotationX(this.lean).rotateY(this.right ? -this.twist : this.twist);
        }

        /** The trunk's turn, as a part of a model takes it: about x, y and z. */
        public Vector3f turn() {
            return this.bent().getEulerAnglesZYX(new Vector3f());
        }

        /** Where the neck comes to. */
        public Vector3f neck() {
            return new Vector3f(0, -HIPS, 0).rotateX(this.lean).add(0, HIPS, 0);
        }

        /** Where the shoulder on that side comes to, of one who does not sneak. */
        public Vector3f shoulder(boolean right) {
            return this.carried(new Vector3f(right ? -DrinkingPose.SHOULDER_OUT : DrinkingPose.SHOULDER_OUT, DrinkingPose.SHOULDER_DOWN, 0));
        }

        /** Where the shoulders of folded arms come to. */
        public Vector3f shoulders() {
            return this.carried(new Vector3f(FoldedArms.SHOULDERS));
        }

        /** Where a place on the trunk comes to with it. */
        private Vector3f carried(Vector3f place) {
            return this.bent().transform(place.sub(0, HIPS, 0)).add(0, HIPS, 0);
        }

        /** How far forward the stride takes one, and how far down: the foot behind stays where it is. */
        public float forward() {
            return HIPS * Mth.sin(this.stride);
        }

        public float down() {
            return HIPS * (1 - Mth.cos(this.stride));
        }

        /** As far as {@code much} goes: under 0 the shoulder back; to 1 forward; to 2 the back bent too; to 3 a stride. */
        private static Trunk of(One one, float much) {
            if (one.folded) { // no shoulder to bring forward: they lean back, or bow to 1; to 2 a stride
                return new Trunk(true, 0, much < 0 ? much * FOLDED_BACK : Math.min(much, 1) * FOLDED_LEAN, Math.clamp(much - 1, 0F, 1F) * STRIDE);
            }
            return new Trunk(one.right, much < 0 ? much * TWIST_BACK : Math.min(much, 1) * TWIST,
                    Math.clamp(much - 1, 0F, 1F) * (one.seated ? SEATED_LEAN : LEAN), Math.clamp(much - 2, 0F, 1F) * STRIDE);
        }
    }

    /**
     * A glass held out: it and the arm that holds it, from a shoulder where the trunk has it, the trunk, and how far back from
     * its place it stays, in blocks, where that is out of reach.
     */
    public record Reach(Raised raised, Trunk trunk, Vec3 back) {}

    /**
     * {@code one} holding {@code vessel} out to {@code place}, its rim {@code gap} pixels short of the others', or as far that way
     * as they reach: it does not leave the hand for someone who stands too far off, or walks away.
     *
     * @param tip  how far it leans to them, in degrees
     * @param bent how much of a bend and a step they make for it, 0 to 1 ({@link #bent(float)})
     */
    public static Reach reach(Vessel vessel, One one, Place place, float gap, float tip, float bent) {
        Held held = new Held(vessel, one, place, gap, tip);
        float most = one.folded ? most(one) * bent : 1 + (most(one) - 1) * bent;
        float arm = held.arm(), easy = one.folded ? FOLDED_EASY : EASY, easyBack = one.folded ? FOLDED_EASY : EASY_BACK;
        // as little as it takes to come to the glass with an arm easily stretched, or, too near, easily drawn in
        float much = 0;
        if (held.far(0) > arm + easy) {
            much = held.much(0, most, arm + easy);
        } else if (held.far(0) < arm - easyBack) {
            much = held.much(-1, 0, arm - easyBack);
        }
        Trunk trunk = Trunk.of(one, much);
        Vector3f shoulder = held.shoulder(trunk);
        Vector3f back = new Vector3f(shoulder).sub(held.moved(trunk)).sub(held.hand);
        float over = held.far(much) - held.most();
        back.mul(over > 0 ? over / back.length() : 0);
        Vector3f moved = held.moved(trunk).add(back);
        Vector3f grip = new Vector3f(held.grip).add(moved);
        Raised raised = one.folded ? FoldedArms.laid(held.turn, held.at, grip, shoulder)
                : DrinkingPose.laid(held.turn, new Vector3f(8 + vessel.half(), held.at, 8), grip, new Vector3f(held.hand).add(moved), shoulder,
                        one.right, one.slim, ARM, EASY_BACK);
        return new Reach(raised, trunk, new Vec3(drawn(one, one.turnedTo(place)).transformDirection(back)));
    }

    /** Whether {@code one} reaches the others' glasses at {@code place}, however far they bend. */
    public static boolean reaches(Vessel vessel, One one, Place place) {
        Held held = new Held(vessel, one, place, 0, TIP);
        return Math.min(held.far(0), held.far(most(one))) <= held.most();
    }

    /** How far one can go ({@link Trunk#of}): one who sneaks is bent over as it is. */
    private static float most(One one) {
        if (one.folded) {
            return one.seated || !one.steps ? 1 : 2;
        }
        return one.sneaking ? 1 : one.seated || !one.steps ? 2 : 3;
    }

    /**
     * The middle of the rim of a {@code vessel} held out to {@code place} by one so large, in the world: where one's own eyes see it.
     */
    public static Vec3 rim(Vessel vessel, float scale, Place place, float gap, float tip) {
        Stand stand = Stand.of(vessel, scale, place, gap, tip);
        return stand.front.add(stand.back.scale(vessel.half() * vessel.scale() * PIXEL * scale));
    }

    /** Which way its side goes up there. */
    public static Vec3 rise(Vessel vessel, Place place, float tip) {
        return Stand.of(vessel, 1, place, 0, tip).rise;
    }

    /** A vessel at its place, in the pixels of the one who holds it there, turned to it but not bent yet. */
    private static final class Held {
        private final One one;
        private final Quaternionf turn;
        /** How high up it the hand is, in the pixels of its model; the place there on its back - in folded arms, in its middle; and the end of the arm. */
        private final float at;
        private final Vector3f grip;
        private final Vector3f hand;

        Held(Vessel vessel, One one, Place place, float gap, float tip) {
            this.one = one;
            Matrix4f toModel = drawn(one, one.turnedTo(place)).invertAffine();
            Stand stand = Stand.of(vessel, one.scale, place, gap, tip);
            Vector3f front = toModel.transformPosition(stand.front.subtract(one.at).toVector3f());
            Vector3f rise = toModel.transformDirection(stand.rise.toVector3f()).normalize();
            Vector3f back = toModel.transformDirection(stand.back.toVector3f()).normalize();
            this.turn = new Quaternionf().setFromNormalized(new Matrix3f(back, rise, new Vector3f(back).cross(rise)));
            if (one.folded) {
                this.at = FoldedArms.heldAt(vessel);
                this.grip = front.sub(rise.mul((vessel.rim() - this.at) * vessel.scale())).add(back.mul(vessel.half() * vessel.scale()));
                this.hand = this.grip;
                return;
            }
            this.at = vessel.rim() - OVER / vessel.scale();
            this.grip = front.sub(new Vector3f(rise).mul(OVER)).add(new Vector3f(back).mul(2 * vessel.half() * vessel.scale()));
            this.hand = new Vector3f(back).mul(vessel.handle() ? 0.35F : -0.3F).add(this.grip);
        }

        /** How far everything is moved for one who steps forward and comes down with it. */
        Vector3f moved(Trunk trunk) {
            return new Vector3f(0, -trunk.down(), trunk.forward());
        }

        /** How long the arm is, and the most it takes to a glass with the shoulder coming along. */
        float arm() {
            return this.one.folded ? FoldedArms.LENGTH : ARM;
        }

        float most() {
            return this.arm() + (this.one.folded ? FoldedArms.GIVE : DrinkingPose.GIVE);
        }

        Vector3f shoulder(Trunk trunk) {
            return this.one.folded ? trunk.shoulders() : this.one.sneaking ? new Vector3f(this.one.right ? -DrinkingPose.SHOULDER_OUT : DrinkingPose.SHOULDER_OUT, 0, 0)
                    .rotateY(this.one.right ? -trunk.twist : trunk.twist).add(0, DrinkingPose.SHOULDER_DOWN + DrinkingPose.SNEAKING_ARMS, 0)
                    : trunk.shoulder(this.one.right);
        }

        /** How long an arm it takes from there. */
        float far(float much) {
            Trunk trunk = Trunk.of(this.one, much);
            Vector3f hand = this.moved(trunk).add(this.hand), shoulder = this.shoulder(trunk);
            return this.one.folded ? hand.distance(shoulder) : DrinkingPose.along(hand, shoulder, this.one.slim);
        }

        /** How far one goes, between {@code least} and {@code most}, for an arm of {@code length}: all the way where that is too short. */
        float much(float least, float most, float length) {
            float low = least, high = most;
            for (int i = 0; i < 16; i++) {
                float half = (low + high) / 2;
                if (this.far(half) > length) {
                    low = half;
                } else {
                    high = half;
                }
            }
            return high;
        }
    }
}
