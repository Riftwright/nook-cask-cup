package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.drink.Cheers;
import dev.nookcask.drink.CheersPose;
import dev.nookcask.drink.CheersPose.One;
import dev.nookcask.drink.CheersPose.Place;
import dev.nookcask.drink.CheersPose.Reach;
import dev.nookcask.drink.CheersPose.Trunk;
import dev.nookcask.drink.DrinkingPose;
import dev.nookcask.drink.DrinkingPose.Drinker;
import dev.nookcask.drink.DrinkingPose.Raised;
import dev.nookcask.drink.DrinkingPose.Vessel;
import dev.nookcask.drink.FoldedArms;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.TablewareBlock;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * How a clink is seen from outside ({@link CheersPose}): every vessel and bottle, in either hand, of a wide arm and a slim one,
 * of people who stand, sneak and sit, near and far, one higher than the other, two of them and up to eight, gone through a
 * quarter of a tick at a time - the glasses touch as they ring and never go into each other, upright, never out of the hand,
 * and on to the lips from there. The same steps as the client takes (CheersSeen, DrinkerSeen, vanilla's ItemInHandLayer).
 */
final class CheersPoseTests {
    private CheersPoseTests() {}

    static void register() {
        test("cheers_seen_from_outside_the_glasses_touch_and_stay_in_the_hand", CheersPoseTests::two);
        test("cheers_seen_from_outside_those_who_sit_turn_to_one_another", CheersPoseTests::seated);
        test("cheers_four_at_a_table_all_reach_the_middle", CheersPoseTests::table);
        test("cheers_seen_from_outside_many_touch_round_the_middle", CheersPoseTests::many);
        test("cheers_whoever_is_near_enough_reaches", CheersPoseTests::reaches);
        test("cheers_with_a_villager_the_glasses_touch_and_stay_in_their_arms", CheersPoseTests::villager);
        test("treat_a_villager_drinks_with_the_rim_under_the_nose", CheersPoseTests::underTheNose);
        test("treat_a_villager_keeps_the_saucer_on_their_hands", CheersPoseTests::onTheirHands);
    }

    /** A vessel or a bottle, and how it is shown in a hand. */
    private record Kind(String name, @Nullable TablewareBlock vessel, @Nullable BottledDrinkItem bottle, JsonObject display) {
        JsonObject shown(boolean right) {
            return this.display.getAsJsonObject(!right && this.display.has("thirdperson_lefthand") ? "thirdperson_lefthand" : "thirdperson_righthand");
        }

        Vessel held(boolean right) {
            float scale = DrinkingPoseTests.three(this.shown(right), "scale").x;
            return this.bottle != null ? Cheers.vessel(new ItemStack(this.bottle), scale)
                    : Vessel.of(TablewareBlock.vessel(this.vessel.defaultBlockState()), scale);
        }

        /** As it is drunk from. */
        Vessel mouth() {
            return Cheers.mouth(new ItemStack(this.bottle != null ? this.bottle : this.vessel), this.held(true).scale());
        }

        /** How far off the hand it may be on its way: Nookworks' own start out a pixel from it, and a tea cup without its saucer is low for a hand. */
        float loose() {
            return this.name.contains("/nookworks/") ? 1.6F : 1.1F;
        }
    }

    private static List<Kind> kinds() {
        List<Kind> all = new ArrayList<>();
        DrinkingPoseTests.vessels().forEach((model, vessel) -> all.add(new Kind(model, vessel, null, display(model))));
        for (BottledDrinkItem bottle : List.of(DrinkBottling.BOTTLED_BEER.get(), DrinkBottling.BOTTLED_RED_WINE.get(), DrinkBottling.BOTTLED_WHISKY.get())) {
            String model = "/assets/nookcask/models/item/" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(bottle).getPath() + "_standing.json";
            all.add(new Kind(model, null, bottle, display(model)));
        }
        return all;
    }

    private static JsonObject display(String model) {
        return JsonParser.parseString(AssetTests.read(model)).getAsJsonObject().getAsJsonObject("display");
    }

    /** A glass as it is drawn: from the pixels of its model to the world's blocks, and to the pixels of the arm that holds it. */
    private record Drawn(Vessel vessel, float scale, Matrix4f world, Matrix4f inHand) {
        Vector3f rise() {
            return this.world.transformDirection(new Vector3f(0, 1, 0)).normalize();
        }

        float leans() {
            return this.rise().angle(new Vector3f(0, 1, 0)) * Mth.RAD_TO_DEG;
        }

        /** How far the rims of the two are from one another, level, in pixels of a player's: under 0, one is inside the other. */
        float from(Drawn other) {
            return Math.min(this.rimFrom(other), other.rimFrom(this));
        }

        private float rimFrom(Drawn other) {
            Matrix4f to = new Matrix4f(other.world).invert().mul(this.world);
            float least = 99;
            for (int i = 0; i < 80; i++) {
                float along = this.vessel.half() * (i % 20 / 10F - 1);
                float side = this.vessel.half() * (i / 40 * 2 - 1);
                Vector3f spot = to.transformPosition(i / 20 % 2 == 0 ? new Vector3f(8 + along, this.vessel.rim(), 8 + side)
                        : new Vector3f(8 + side, this.vessel.rim(), 8 + along));
                float x = Math.abs(spot.x - 8) - other.vessel.half(), z = Math.abs(spot.z - 8) - other.vessel.half();
                least = Math.min(least, x < 0 && z < 0 ? Math.max(x, z) : Mth.sqrt(Mth.square(Math.max(0, x)) + Mth.square(Math.max(0, z))));
            }
            return least * other.vessel.scale();
        }
    }

    /** What {@code one} holds {@code time} ticks into a toast, {@code drinks} of them into the drink they go on to (under 0: none). */
    private static Drawn drawn(Kind kind, One one, Place place, float time, float drinks) {
        if (one.folded()) {
            return folded(kind, one, place, time, drinks);
        }
        boolean right = one.right();
        int side = right ? 1 : -1;
        Vessel held = kind.held(right);
        Matrix4f rests = DrinkingPoseTests.rests(kind.shown(right), right);
        float hangs = -Mth.PI / 10 + (one.sneaking() ? 0.4F : one.seated() ? -Mth.PI / 10 : 0);
        float out = CheersPose.out(time) * CheersPose.left(time - CheersPose.STAY);
        Reach reach = CheersPose.reach(held, one, place, CheersPose.gap(time), CheersPose.tip(time), CheersPose.bent(time));
        Trunk trunk = reach.trunk().part(out);

        Vector3f turn = new Vector3f(Mth.lerp(out, hangs, reach.raised().armX()), out * reach.raised().armY(), 0);
        Quaternionf arm = new Quaternionf().rotationZYX(turn.z, turn.y, turn.x);
        Matrix4f carried = DrinkingPose.carried(reach.raised(), right, out, rests, new Quaternionf().rotationX(hangs), arm);
        Vector3f give = new Vector3f(reach.raised().give()).mul(out);
        if (drinks >= 0) {
            float up = DrinkingPose.up(drinks);
            Raised raised = DrinkingPose.at(held, new Drinker(right, one.slim(), one.sneaking(), 0, 0), DrinkingPose.tilt(drinks));
            Quaternionf drinking = new Quaternionf().rotationZYX(0, Mth.lerp(up, turn.y, raised.armY()), Mth.lerp(up, turn.x, raised.armX()));
            carried = DrinkingPose.carried(raised, right, up, new Matrix4f(carried).mul(rests), arm, drinking).mul(carried);
            give.add(new Vector3f(raised.give()).mul(up));
            arm = drinking;
        }
        Matrix4f inHand = new Matrix4f().scaling(16).mul(carried).mul(rests).scale(1 / 16F);

        Vector3f shoulder = one.sneaking() ? new Vector3f(-side * 5, 0, 0).rotateY(right ? -trunk.twist() : trunk.twist()).add(0, 5.2F, 0) : trunk.shoulder(right);
        float turned = Mth.rotLerp(out, one.turned(), one.turnedTo(place));
        Vec3 at = one.at().add(CheersPose.towards(turned).scale(trunk.forward() * CheersPose.PIXEL * one.scale()))
                .subtract(0, trunk.down() * CheersPose.PIXEL * one.scale(), 0);
        return new Drawn(held, one.scale(), new Matrix4f().translate(at.toVector3f()).mul(CheersPose.drawn(one, turned)).translate(shoulder)
                .translate(one.slim() ? side * 0.5F : 0, 0, 0).translate(give).rotate(arm).mul(inHand), inHand);
    }

    /** The same of a villager, by the steps of client/TreatSeen and the villager's model (dev.nookcask.mixin.VillagerModelMixin). */
    private static Drawn folded(Kind kind, One one, Place place, float time, float drinks) {
        Vessel held = kind.held(true);
        float out = CheersPose.out(time) * CheersPose.left(time - CheersPose.STAY), up = DrinkingPose.up(drinks);
        Reach reach = CheersPose.reach(held, one, place, CheersPose.gap(time), CheersPose.tip(time), CheersPose.bent(time));
        Trunk trunk = reach.trunk().part(out);
        Raised lips = up > 0 ? FoldedArms.drinking(held, kind.mouth(), FoldedArms.headPitch(0, drinks), 0, drinks) : null;
        FoldedArms.Pose pose = FoldedArms.pose(held, reach.raised(), out, lips, up);
        Matrix4f inArms = new Matrix4f().scaling(16).mul(pose.held()).scale(1 / 16F);
        float turned = Mth.rotLerp(out, one.turned(), one.turnedTo(place));
        Vec3 at = one.at().add(CheersPose.towards(turned).scale(trunk.forward() * CheersPose.PIXEL * one.scale()))
                .subtract(0, trunk.down() * CheersPose.PIXEL * one.scale(), 0);
        return new Drawn(held, one.scale(), new Matrix4f().translate(at.toVector3f()).mul(CheersPose.drawn(one, turned)).translate(trunk.shoulders())
                .translate(pose.moved()).rotate(new Quaternionf().rotationZYX(pose.turn().z, pose.turn().y, pose.turn().x)).mul(inArms), inArms);
    }

    /** How far a vessel is from the sleeve a villager's hands are in, {@code inArms} from its model's pixels to the arms'. */
    private static float fromTheArms(Vessel held, Matrix4f inArms) {
        float off = 99;
        for (int place = 0; place < 125; place++) {
            Vector3f spot = inArms.transformPosition(new Vector3f(8 + held.half() * (place % 5 / 2F - 1), held.rim() * (place / 25) / 4,
                    8 + held.half() * (place / 5 % 5 / 2F - 1)));
            off = Math.min(off, new Vector3f(Math.max(0, Math.abs(spot.x) - 8), Math.max(0, Math.abs(spot.y - 4) - 2), Math.max(0, Math.abs(spot.z) - 2)).length());
        }
        return off;
    }

    /** How far the foot of a vessel sticks out of that sleeve before the hands, under where they are. */
    private static float beforeTheHands(Vessel held, Matrix4f inArms) {
        float out = 0;
        for (int corner = 0; corner < 4; corner++) {
            Vector3f foot = inArms.transformPosition(new Vector3f(8 + held.half() * (corner % 2 * 2 - 1), 0, 8 + held.half() * (corner / 2 * 2 - 1)));
            out = Math.max(out, foot.z > -2 ? foot.y - 6 : 0);
        }
        return out;
    }

    private static One one(Vec3 at, float turned, float scale, int how) {
        return new One(at, turned, scale, (how & 1) == 0, (how & 2) != 0, how >> 2 == 1, how >> 2 == 2, how >> 2 == 3, false);
    }

    /** A villager, with room to step forward, without, or sitting. */
    private static One villager(Vec3 at, float turned, float scale, int how) {
        return new One(at, turned, scale, true, false, false, how == 2, how == 0, true);
    }

    /** Two of them: each vessel held out to a beer mug, however its holder stands. */
    private static void two(GameTestHelper helper) {
        List<Kind> kinds = kinds();
        Kind mug = kinds.stream().filter(kind -> kind.name.contains("beer_mug")).findFirst().orElseThrow();
        int toasts = 0;
        for (Kind kind : kinds) {
            for (int how = 0; how < 16; how++) { // either hand, wide or slim; standing, sneaking, sitting, with room for a step
                for (float far : new float[] {0.7F, 1.3F, 1.9F, 2.5F, 3.6F}) {
                    for (float up : new float[] {-0.6F, 0, 0.6F}) {
                        One one = one(Vec3.ZERO, how >> 2 == 2 ? -20 : 30, 1, how);
                        One other = one(new Vec3(0.2, up, far), 180, 1, 12);
                        List<Place> places = CheersPose.places(List.of(one, other));
                        boolean meet = CheersPose.reaches(kind.held(one.right()), one, places.get(0)) && CheersPose.reaches(mug.held(true), other, places.get(1));
                        toasts += meet ? 1 : 0;
                        toast(helper, kind, one, mug, other, places, meet, kind.name + " held by " + one + ", " + far + " off");
                    }
                }
            }
        }
        check(helper, toasts > 1000, "most of them reach: " + toasts);
        helper.succeed();
    }

    /** On chairs, which keep the legs their own way: across a table, askew across it, and side by side at a bar. */
    private static void seated(GameTestHelper helper) {
        List<Kind> kinds = kinds();
        for (int i = 0; i < kinds.size(); i++) {
            Kind kind = kinds.get(i), theirs = kinds.get((i + 3) % kinds.size());
            for (int how = 8; how < 12; how++) {
                for (int its = 8; its < 12; its++) {
                    for (Vec3 seat : List.of(new Vec3(2, 0, 0), new Vec3(2, 0, 1), new Vec3(2, 0, -1), new Vec3(0, 0, 1), new Vec3(0, 0, -1))) {
                        One one = one(Vec3.ZERO, -90, 1, how);
                        One other = one(seat, seat.x > 0 ? 90 : -90, 1, its);
                        List<Place> places = CheersPose.places(List.of(one, other));
                        boolean meet = CheersPose.reaches(kind.held(one.right()), one, places.get(0)) && CheersPose.reaches(theirs.held(other.right()), other, places.get(1));
                        String what = kind.name + " held by " + one + " to one who sits at " + seat;
                        check(helper, meet, what + " reaches");
                        toast(helper, kind, one, theirs, other, places, meet, what);
                    }
                }
            }
        }
        helper.succeed();
    }

    /** Two and two at a table: whoever joins in, all of them still reach, and the four meet over its middle. */
    private static void table(GameTestHelper helper) {
        List<Vec3> chairs = List.of(Vec3.ZERO, new Vec3(2, 0, 0), new Vec3(2, 0, 1), new Vec3(0, 0, 1));
        for (Kind kind : kinds()) {
            for (int how = 8; how < 12; how++) {
                List<One> all = new ArrayList<>();
                for (Vec3 chair : chairs) {
                    all.add(one(chair, chair.x > 0 ? 90 : -90, 1, how));
                    List<Place> places = CheersPose.places(all);
                    for (int i = 0; i < all.size() && all.size() > 1; i++) {
                        check(helper, CheersPose.reaches(kind.held(all.get(i).right()), all.get(i), places.get(i)),
                                kind.name + ": of " + all.size() + " at the table number " + i + " reaches the middle, " + places.get(i).middle());
                    }
                }
                Vec3 middle = CheersPose.places(all).getFirst().middle();
                check(helper, Math.abs(middle.x - 1) < 0.02 && Math.abs(middle.z - 0.5) < 0.02, "all four meet over the middle of the table: " + middle);
            }
        }
        helper.succeed();
    }

    private static void toast(GameTestHelper helper, Kind kind, One one, Kind other, One another, List<Place> places, boolean meet, String what) {
        Vec3 before = null;
        Quaternionf beforeTurn = null;
        for (float time = 0; time <= CheersPose.STAY + 12; time += 0.25F) {
            String when = what + ", " + time + " ticks in";
            float drinks = time - CheersPose.STAY;
            Drawn glass = drawn(kind, one, places.get(0), time, drinks);
            float off = one.folded() ? fromTheArms(glass.vessel, glass.inHand) : DrinkingPoseTests.fromTheHand(glass.vessel, glass.inHand, one.right(), one.slim());
            check(helper, off <= kind.loose(), when + ": it is in the hand: " + off + " pixels from it");
            if (one.folded() && time >= CheersPose.CLINK && drinks <= 0) {
                float out = beforeTheHands(glass.vessel, glass.inHand);
                check(helper, out < 0.35F, when + ": its foot is in the sleeve: " + out + " pixels out of it");
            }
            check(helper, glass.leans() <= (time < CheersPose.CLINK ? 32 : drinks < 0 ? 11 : 60), when + ": it is upright: " + glass.leans());
            if (meet && time >= CheersPose.CLINK && drinks <= 0) {
                Drawn theirs = drawn(other, another, places.get(1), time, -1);
                float apart = glass.from(theirs);
                check(helper, time > CheersPose.CLINK ? apart > -0.3F && apart < 0.7F : Math.abs(apart) < 0.3F, when + ": the glasses touch: " + apart);
            }
            Vec3 foot = new Vec3(glass.world.transformPosition(new Vector3f(8, 0, 8)));
            Quaternionf turned = glass.world.getUnnormalizedRotation(new Quaternionf());
            if (before != null) {
                double went = foot.distanceTo(before) / CheersPose.PIXEL;
                float round = 2 * (float) Math.acos(Math.min(1, Math.abs(turned.dot(beforeTurn)))) * Mth.RAD_TO_DEG;
                check(helper, went < 4 && round < 25, when + ": it goes smoothly: " + went + " pixels and " + round + " degrees at once");
            }
            before = foot;
            beforeTurn = turned;
        }
    }

    /** A villager's glass and a player's, whoever holds which; and two villagers', as when both have been treated. */
    private static void villager(GameTestHelper helper) {
        List<Kind> kinds = kinds();
        int toasts = 0;
        for (int i = 0; i < kinds.size(); i++) {
            Kind kind = kinds.get(i);
            for (int how = 0; how < 3; how++) { // with room for a step, without, sitting
                for (int theirs = 0; theirs < 16; theirs += 3) {
                    Kind other = kinds.get((i + theirs) % kinds.size());
                    for (float far : new float[] {0.8F, 1.2F, 1.6F, 2, 2.4F, 3.4F}) {
                        for (float up : new float[] {-0.5F, 0, 0.5F}) {
                            One one = villager(Vec3.ZERO, how == 2 ? -20 : 30, 1, how);
                            One another = theirs == 0 ? villager(new Vec3(0.2, up, far), 180, 1, 0) : one(new Vec3(0.2, up, far), 180, 1, theirs);
                            List<Place> places = CheersPose.places(List.of(one, another));
                            boolean meet = CheersPose.reaches(kind.held(true), one, places.get(0))
                                    && CheersPose.reaches(other.held(another.right()), another, places.get(1));
                            toasts += meet ? 1 : 0;
                            String what = kind.name + " held by " + one + " to " + another + " with " + other.name + ", " + far + " off";
                            toast(helper, kind, one, other, another, places, meet, what);
                            toast(helper, other, another, kind, one, places.reversed(), meet, what + ", from the other side");
                            check(helper, how != 0 || theirs != 12 || up != 0 || far > 2.3F || meet, what + ": near enough, they reach");
                            check(helper, far < 3 || !meet, what + ": too far off, they do not");
                        }
                    }
                }
            }
        }
        check(helper, toasts > 900, "most of them reach: " + toasts);
        helper.succeed();
    }

    /** The rim is laid on under the nose, whose tip is over what is in the glass, not in its side; nothing goes in through the chest. */
    /** The saucer of a cup they drink from: under it as they fold their arms, then flat on the hands, the cup's foot over it all the while. */
    private static void onTheirHands(GameTestHelper helper) {
        for (Kind kind : kinds()) {
            if (kind.vessel != DrinkVessels.TEA_CUP.get() && kind.vessel != DrinkVessels.COFFEE_CUP.get()) {
                continue;
            }
            Vessel cup = kind.held(true);
            check(helper, FoldedArms.saucer(cup, 0).equals(FoldedArms.pose(cup, null, 0, null, 0).held(), 1.0E-5F), kind.name + ": they stand as one in the folded arms");
            Matrix4f lies = new Matrix4f().scaling(16).mul(FoldedArms.saucer(cup, 1)).scale(1 / 16F);
            for (int corner = 0; corner < 4; corner++) {
                Vector3f spot = lies.transformPosition(new Vector3f(8 + 3 * (corner % 2 * 2 - 1), 0, 8 + 3 * (corner / 2 * 2 - 1)));
                check(helper, Math.abs(spot.x) < 4 && spot.y > 2 && spot.y < 6 && Math.abs(spot.z + 2) < 0.01F, kind.name + ": its saucer lies on the hands: " + spot);
            }
            Vector3f before = null;
            for (float time = 0; time <= HandDrinks.TICKS; time += 0.25F) {
                float up = DrinkingPose.up(time);
                Matrix4f saucer = FoldedArms.saucer(cup, up);
                Matrix4f held = FoldedArms.pose(cup, null, 0, FoldedArms.drinking(cup, kind.mouth(), FoldedArms.headPitch(0, time), 0, time), up).held();
                Vector3f foot = new Matrix4f(saucer).invert().mul(held).transformPosition(new Vector3f(0.5F, 0.5F / 16, 0.5F)).mul(16);
                check(helper, Math.abs(foot.x - 8) < 1 && Math.abs(foot.z - 8) < 2.5F && foot.y > -0.5F && foot.y < 4, kind.name + ", " + time + " ticks in: the cup is over its saucer: " + foot);
                Vector3f middle = saucer.transformPosition(new Vector3f(0.5F, 0, 0.5F)).mul(16);
                check(helper, before == null || middle.distance(before) < 1.2F, kind.name + ", " + time + " ticks in: it goes smoothly: " + (before == null ? 0 : middle.distance(before)));
                before = middle;
            }
        }
        helper.succeed();
    }

    private static void underTheNose(GameTestHelper helper) {
        for (Kind kind : kinds()) {
            Vessel held = kind.held(true), mouth = kind.mouth();
            for (int looking : new int[] {-60, -10, 0, 40}) {
                for (int aside : new int[] {-60, -20, 0, 20, 60}) {
                    Vector3f before = null;
                    for (float time = 0; time <= HandDrinks.TICKS; time += 0.25F) {
                        String when = kind.name + " drunk by one who looks " + looking + ", " + aside + ", " + time + " ticks in";
                        float up = DrinkingPose.up(time), pitch = FoldedArms.headPitch(looking, time), yaw = FoldedArms.headYaw(aside);
                        FoldedArms.Pose pose = FoldedArms.pose(held, null, 0, FoldedArms.drinking(held, mouth, pitch, yaw, time), up);
                        Matrix4f inArms = new Matrix4f().scaling(16).mul(pose.held()).scale(1 / 16F);
                        float off = fromTheArms(held, inArms);
                        check(helper, off <= 0.5F, when + ": it is in their arms: " + off + " pixels from them");
                        check(helper, pose.turn().x > -2.1F && pose.turn().x < -0.4F && Math.abs(pose.turn().y) < 0.5F, when + ": as arms go: " + pose.turn());
                        Matrix4f body = new Matrix4f().translate(FoldedArms.SHOULDERS).translate(pose.moved())
                                .rotate(new Quaternionf().rotationZYX(pose.turn().z, pose.turn().y, pose.turn().x)).mul(inArms);
                        float lean = new Vector3f(0, -1, 0).angle(body.transformDirection(new Vector3f(0, 1, 0))) * Mth.RAD_TO_DEG;
                        check(helper, lean < 58, when + ": never upside down: " + lean);
                        Vector3f foot = body.transformPosition(new Vector3f(8, 0, 8));
                        check(helper, before == null || foot.distance(before) < 1.5F, when + ": it goes up and down smoothly: " + (before == null ? 0 : foot.distance(before)));
                        check(helper, time > 0 && time < HandDrinks.TICKS || Math.abs(pose.turn().x + 0.75F) < 0.001F, when
                                + ": before and after, the arms are folded as ever: " + pose.turn());
                        before = foot;
                        if (up > 0.999F) {
                            float out = beforeTheHands(held, inArms);
                            check(helper, out < 0.1F, when + ": its foot is in the sleeve: " + out + " pixels out of it");
                            Matrix4f head = new Matrix4f().rotateY(yaw * Mth.DEG_TO_RAD).rotateX(pitch * Mth.DEG_TO_RAD);
                            Vector3f middle = body.transformPosition(new Vector3f(8, mouth.rim(), 8));
                            Vector3f edge = head.transformPosition(new Vector3f(0, 1.2F, -5));
                            check(helper, Math.abs(edge.distance(middle) - mouth.half() * mouth.scale()) < 0.05F, when + ": its rim is under the nose: " + edge + ", " + middle);
                            Vector3f tip = new Matrix4f(body).invert().transformPosition(head.transformPosition(new Vector3f(0, 1, -6)));
                            float dips = (mouth.rim() - tip.y) * mouth.scale();
                            check(helper, dips < 0.8F, when + ": the nose is hardly in it: " + dips);
                        }
                    }
                }
            }
        }
        helper.succeed();
    }

    /** Up to eight, all round or crowded on one side, whatever each holds: each touches a neighbour, and none is in another's glass. */
    private static void many(GameTestHelper helper) {
        List<Kind> kinds = kinds();
        for (int mix = 0; mix < 7 * kinds.size(); mix++) {
            int count = 2 + mix % 7, first = mix / 7;
            for (int crowd = 0; crowd < 3; crowd++) {
                List<One> all = new ArrayList<>();
                List<Kind> held = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    float round = (crowd == 0 ? 360F : crowd == 1 ? 240F : 300F) * i / count + (crowd == 2 ? 17 * (i % 3) : 0);
                    boolean villager = i % 3 == 1;
                    float scale = i % 4 == 3 && !villager ? 0.8F : 1;
                    all.add(villager ? villager(CheersPose.towards(round).scale(-0.8), round, scale, 0)
                            : one(CheersPose.towards(round).scale(-1.05 * scale), round, scale, 12 + i % 4));
                    held.add(kinds.get((i * 5 + count + first) % kinds.size()));
                }
                List<Place> places = CheersPose.places(all);
                List<Drawn> glasses = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    if (CheersPose.reaches(held.get(i).held(all.get(i).right()), all.get(i), places.get(i))) {
                        glasses.add(drawn(held.get(i), all.get(i), places.get(i), CheersPose.CLINK, -1));
                    }
                }
                check(helper, crowd > 0 || glasses.size() == count, count + " in a ring all reach the middle: " + glasses.size());
                for (Drawn glass : glasses) {
                    float nearest = 99;
                    for (Drawn other : glasses) {
                        if (other != glass) {
                            nearest = Math.min(nearest, glass.from(other));
                        }
                    }
                    check(helper, nearest > -1.2F && (nearest < 1.5F || crowd > 0), count + " of them, crowd " + crowd + ": a glass touches a neighbour's: "
                            + nearest + " of " + glass.vessel);
                }
            }
        }
        helper.succeed();
    }

    /** From how far off two can clink: about as far as one can click on another, with a step; sitting or sneaking not as far. */
    private static void reaches(GameTestHelper helper) {
        float[] most = {2.2F, 1.6F, 2.0F, 2.8F}; // standing with no room for a step, sneaking, sitting, with room
        for (Kind kind : kinds()) {
            for (int how = 0; how < 16; how++) {
                for (float far = 0.6F; far <= 4; far += 0.1F) {
                    One one = one(Vec3.ZERO, 0, 1, how);
                    One other = one(new Vec3(0, 0, far), 180, 1, how);
                    Vessel held = kind.held(one.right());
                    boolean reaches = CheersPose.reaches(held, one, CheersPose.places(List.of(one, other)).getFirst());
                    check(helper, far > most[how >> 2] || reaches, kind.name + " held by " + one + " reaches another's " + far + " off");
                    check(helper, far < 3.4F || !reaches, kind.name + " held by " + one + " does not reach another's " + far + " off");
                }
            }
        }
        helper.succeed();
    }
}
