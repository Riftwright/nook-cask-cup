package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.LinkedHashMap;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.nookcask.drink.DrinkingPose;
import dev.nookcask.drink.DrinkingPose.Drinker;
import dev.nookcask.drink.DrinkingPose.Raised;
import dev.nookcask.drink.DrinkingPose.Vessel;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * How a drinker is seen from outside ({@link DrinkingPose}; the user, 2026-12-25: 「ジョッキが逆さまかも。これじゃビール全部こぼれちゃう。」):
 * every vessel, ours and Nookworks', in either hand, of a wide arm and a slim one, standing, sneaking and in the air, looking
 * up, down and aside, gone through a quarter of a tick at a time - never upside down, upright until it is at the lips, its rim
 * on them there, and at no time out of the hand. The same steps as the client takes (DrinkerSeen, vanilla's ItemInHandLayer).
 */
final class DrinkingPoseTests {
    /** Not looking anywhere: gliding or swimming, where vanilla holds the head back whatever is looked at. */
    private static final int LYING = -45;

    private DrinkingPoseTests() {}

    static void register() {
        test("drinking_seen_from_outside_the_rim_is_at_the_lips", DrinkingPoseTests::atTheLips);
        test("drinking_seen_from_outside_the_body_faces_the_glass", DrinkingPoseTests::facesTheGlass);
    }

    /** The one-vessel models the items are drawn with: their hand transforms are what a vessel starts out from. */
    static Map<String, TablewareBlock> vessels() {
        Map<String, TablewareBlock> all = new LinkedHashMap<>();
        DrinkVessels.all().forEach(vessel -> all.put("/assets/nookcask/models/block/" + vessel.getId().getPath() + "_1.json", vessel.get()));
        all.put("/assets/nookworks/models/block/mug_1.json", (TablewareBlock) ModBlocks.MUG.get());
        all.put("/assets/nookworks/models/block/wine_glass_1.json", (TablewareBlock) ModBlocks.WINE_GLASS.get());
        return all;
    }

    static Vector3f three(JsonObject shown, String key) {
        var values = shown.getAsJsonArray(key);
        return new Vector3f(values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat());
    }

    /** From the shoulder to what is held at rest, as vanilla has it, shown in the hand so ({@code display} of its model). */
    static Matrix4f rests(JsonObject shown, boolean right) {
        int side = right ? 1 : -1;
        Vector3f turn = three(shown, "rotation").mul(Mth.DEG_TO_RAD);
        return new Matrix4f().rotateX(-Mth.HALF_PI).rotateY(Mth.PI).translate(side / 16F, 2 / 16F, -10 / 16F)
                .translate(three(shown, "translation").mul(side, 1, 1).div(16)).rotate(new Quaternionf().rotationXYZ(turn.x, side * turn.y, side * turn.z))
                .scale(three(shown, "scale")).translate(-0.5F, -0.5F, -0.5F);
    }

    /** How far the hand, the last pixels of an arm, is from a vessel, {@code inHand} from its model's pixels to the arm's. */
    static float fromTheHand(Vessel held, Matrix4f inHand, boolean right, boolean slim) {
        float off = 99;
        for (int place = 0; place < 125; place++) {
            Vector3f spot = inHand.transformPosition(new Vector3f(8 + held.half() * (place % 5 / 2F - 1), held.rim() * (place / 25) / 4,
                    8 + held.half() * (place / 5 % 5 / 2F - 1)));
            off = Math.min(off, new Vector3f(Math.max(0, Math.abs(spot.x + (slim ? 0 : right ? 1 : -1)) - (slim ? 1.5F : 2)),
                    Math.max(0, Math.max(6 - spot.y, spot.y - 10)), Math.max(0, Math.abs(spot.z) - 2)).length());
        }
        return off;
    }

    private static void atTheLips(GameTestHelper helper) {
        for (var vessel : vessels().entrySet()) {
            JsonObject display = JsonParser.parseString(AssetTests.read(vessel.getKey())).getAsJsonObject().getAsJsonObject("display");
            for (boolean right : new boolean[] {true, false}) {
                JsonObject shown = display.getAsJsonObject(!right && display.has("thirdperson_lefthand") ? "thirdperson_lefthand" : "thirdperson_righthand");
                Vessel held = Vessel.of(TablewareBlock.vessel(vessel.getValue().defaultBlockState()), three(shown, "scale").x);
                for (int who = 0; who < 4; who++) {
                    for (int look : new int[] {-90, LYING, 0, 30, 90}) {
                        for (int aside : new int[] {-75, -50, -15, 0, 15, 50, 75}) {
                            oneDrink(helper, held, shown, right, (who & 1) != 0, (who & 2) != 0, look, aside,
                                    vessel.getKey() + (right ? " right" : " left") + ((who & 1) != 0 ? " slim" : "") + ((who & 2) != 0 ? " sneaking" : "")
                                            + " looking " + look + ", " + aside);
                        }
                    }
                }
            }
        }
        helper.succeed();
    }

    private static void oneDrink(GameTestHelper helper, Vessel held, JsonObject shown, boolean right, boolean slim, boolean sneaking, int look, int aside,
            String what) {
        int side = right ? 1 : -1;
        Matrix4f rests = rests(shown, right);
        float hangs = -Mth.PI / 10 + (sneaking ? 0.4F : 0);
        Vector3f shoulder = new Vector3f(-side * 5, sneaking ? 5.2F : 2, 0);
        Vector3f before = null;
        Quaternionf beforeTurn = null;
        for (float time = 0; time <= HandDrinks.TICKS; time += 0.25F) {
            String when = what + ", " + time + " ticks in";
            float up = DrinkingPose.up(time);
            float pitch = (look == LYING ? LYING : DrinkingPose.headPitch(look, time)) * Mth.DEG_TO_RAD;
            float yaw = DrinkingPose.headYaw(aside) * Mth.DEG_TO_RAD;
            Raised raised = DrinkingPose.at(held, new Drinker(right, slim, sneaking, pitch, yaw), DrinkingPose.tilt(time));
            Quaternionf arm = new Quaternionf().rotationZYX(0, up * raised.armY(), Mth.lerp(up, hangs, raised.armX()));
            Matrix4f moved = DrinkingPose.carried(raised, right, up, rests, new Quaternionf().rotationX(hangs), arm);
            check(helper, up > 0 || moved.equals(new Matrix4f(), 0.001F), when + ": at the side it is held as ever: " + moved);
            Matrix4f inHand = new Matrix4f().scaling(16).mul(moved).mul(rests).scale(1 / 16F); // of its model's pixels, in the arm's

            // on it somewhere, or round its handle, which stands out a pixel from it; Nookworks' own are held as Nookworks has them,
            // about as far from the hand
            float off = fromTheHand(held, inHand, right, slim);
            check(helper, off <= (held.handle() || what.contains("/nookworks/") ? 1.25F : 0.5F), when + ": it is in the hand: " + off + " pixels from it");

            Matrix4f body = new Matrix4f().translate(shoulder).translate(slim ? side * 0.5F : 0, 0, 0).translate(new Vector3f(raised.give()).mul(up))
                    .rotate(arm).mul(inHand);
            float lean = new Vector3f(0, -1, 0).angle(body.transformDirection(new Vector3f(0, 1, 0))) * Mth.RAD_TO_DEG;
            check(helper, lean <= 86, when + ": never upside down: " + lean);
            check(helper, time > 6 || lean <= 24 + Math.max(0, -look) * up, when + ": upright on its way up: " + lean);
            if (up > 0.999F) {
                // the rim is round its middle: its edge at the lips
                Vector3f lips = new Vector3f(0, -1.5F, -4.35F).rotateX(pitch).rotateY(yaw).add(0, sneaking ? 4.2F : 0, 0);
                Vector3f across = lips.sub(body.transformPosition(new Vector3f(8, held.rim(), 8)));
                check(helper, Math.abs(across.length() - held.half() * held.scale()) < 0.05F
                        && Math.abs(across.dot(body.transformDirection(new Vector3f(0, 1, 0)).normalize())) < 0.05F, when + ": its rim is at the lips: " + across);
            }
            Vector3f foot = body.transformPosition(new Vector3f(8, 0, 8));
            Quaternionf turned = body.getUnnormalizedRotation(new Quaternionf());
            if (before != null) {
                float went = foot.distance(before);
                float round = 2 * (float) Math.acos(Math.min(1, Math.abs(turned.dot(beforeTurn)))) * Mth.RAD_TO_DEG;
                check(helper, went < 3 && round < 25, when + ": it goes smoothly: " + went + " pixels and " + round + " degrees at once");
            }
            before = foot;
            beforeTurn = turned;
        }
    }

    /** The head turned as far aside as it goes, the body comes round while one drinks, as behind a shield, and only then. */
    private static void facesTheGlass(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 2, 2.5));
        player.snapTo(at.x, at.y, at.z, 0, 0);
        ItemStack beer = HandDrinks.filled(new ItemStack(DrinkVessels.BEER_MUG.get()), DrinkLiquids.fluid(Liquid.BEER));
        for (boolean full : new boolean[] {false, true}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, full ? beer : HandDrinks.emptied(beer));
            player.yBodyRot = 45;
            player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            check(helper, player.isUsingItem() == full, "only a full one is drunk from");
            float before = 45;
            for (int tick = 1; tick <= 10; tick++) {
                player.doTick();
                check(helper, before - player.yBodyRot < 12, "the body does not jump round: from " + before + " to " + player.yBodyRot);
                before = player.yBodyRot;
            }
            check(helper, full ? before < 16 : before > 44, (full ? "drinking" : "holding an empty one") + ", the body is turned from the head by " + before);
            player.stopUsingItem();
        }
        helper.succeed();
    }
}
