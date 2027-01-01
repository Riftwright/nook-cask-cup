package dev.nookcask.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.nookcask.NookCask;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookworks.Nookworks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A machine's liquid drawn where it shows - a sight glass's column, a tray's pool, a cup under a tap and the stream into it:
 * a box of the liquid's own still picture and colour, filled to how much the tank holds, bubbles rising in one that works.
 * Boxes are given in pixels as the machine's model is, facing north.
 */
public final class LiquidViews {
    /** A view: a box in pixels, filled up from {@code y0} to {@code y1} as the tank fills; its top drawn, and its sides. */
    public record View(int tank, float x0, float y0, float z0, float x1, float y1, float z1, boolean sides) {}

    /** What one view shows this frame. */
    public static final class Shown {
        @Nullable TextureAtlasSprite sprite;
        /** What its surface is drawn with, three pixels across, where not with the liquid's own picture. */
        @Nullable TextureAtlasSprite top;
        int colour;
        float fill;
        /** How many bubbles are on their way up in it at once; their colour; and the time they are drawn at. */
        int bubbles;
        int pale;
        double now;
    }

    /** What the drinks in set-down glasses are drawn with (tools/models/gen_vessels.py): pale greys, tinted. */
    private static final SpriteId PLAIN = Sheets.BLOCKS_MAPPER.apply(Nookworks.id("bottle_liquid"));
    private static final SpriteId TOP = Sheets.BLOCKS_MAPPER.apply(NookCask.id("kit/drink_top"));
    /** How full a view is with the least that is in it: what is there shows. */
    private static final float LEAST = 0.08F;
    /** A bubble's size in pixels, and the ticks one takes from the bottom of a sight glass to the top of its liquid. */
    private static final float BUBBLE = 0.5F;
    private static final double RISES = 34;
    /** A drop's width and length in pixels, the ticks one takes down through what it trickles through, and how often it turns aside there. */
    private static final float DROP = 0.5F;
    private static final float LONG = 1;
    private static final double SINKS = 46;
    private static final int TURNS = 5;
    /** How far a stream's picture runs down in a tick, in pixels. */
    private static final double RUNS = 1.7;

    private LiquidViews() {}

    /** The picture and colour of {@code stack}'s liquid, and {@code fill} of the view; null sprite for none. */
    public static void read(Shown shown, FluidStack stack, int capacity) {
        shown.sprite = shown.top = null;
        shown.bubbles = 0;
        shown.fill = 0;
        if (stack.isEmpty() || capacity <= 0) {
            return;
        }
        Fluid fluid = stack.getFluid();
        try {
            FluidModel model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
            shown.sprite = model.stillMaterial().sprite();
            int tint = model.fluidTintSource() != null ? model.fluidTintSource().color(fluid.defaultFluidState()) : -1;
            shown.colour = tint | 0xFF000000;
        } catch (RuntimeException unreadable) {
            shown.sprite = null; // another mod's liquid drawn some way not looked for: nothing rather than a wrong picture
        }
        shown.fill = Math.clamp(stack.getAmount() / (float) capacity, LEAST, 1.0F);
    }

    /** {@code count} bubbles rising in what was {@link #read}, drawn at {@code now}. */
    static void bubbling(Shown shown, Fluid fluid, int count, double now) {
        shown.bubbles = count;
        shown.now = now;
        shown.pale = ARGB.srgbLerp(0.5F, DrinkLiquids.colour(fluid), 0xFFFFFFFF);
    }

    /** All of the view in one colour, as a drink in a glass set down is drawn. */
    static void plain(Shown shown, int colour) {
        shown.sprite = Minecraft.getInstance().getAtlasManager().get(PLAIN);
        shown.top = Minecraft.getInstance().getAtlasManager().get(TOP);
        shown.colour = colour | 0xFF000000;
        shown.fill = 1;
        shown.bubbles = 0;
    }

    /** Draws {@code view} as {@code shown}, turned to the machine's {@code facing}. */
    public static void draw(View view, Shown shown, Direction facing, PoseStack pose, SubmitNodeCollector collector, int light) {
        TextureAtlasSprite sprite = shown.sprite;
        if (sprite == null || shown.fill <= 0) {
            return;
        }
        // (a pool, on its way to nothing, stays clear of the floor it lies on)
        float top = view.y0() + (view.y1() - view.y0()) * (view.sides() ? shown.fill : Math.max(shown.fill, LEAST));
        pose.pushPose();
        MachineRenderer.face(pose, facing);
        float x0 = view.x0() / 16, x1 = view.x1() / 16, z0 = view.z0() / 16, z1 = view.z1() / 16, y1 = top / 16;
        int colour = shown.colour;
        TextureAtlasSprite plain = shown.top;
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(sprite.atlasLocation()), (p, buffer) -> {
            // the surface
            float half = (view.x1() - view.x0()) / 2;
            quad(buffer, p, plain == null ? sprite : plain, colour, light, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0,
                    plain == null ? view.x0() : 1.5F - half, plain == null ? view.z0() : 1.5F - half,
                    plain == null ? view.x1() : 1.5F + half, plain == null ? view.z1() : 1.5F + half);
            if (view.sides()) {
                sides(buffer, p, sprite, colour, light, view.x0(), view.z0(), view.x1(), view.z1(), top, view.y0(), 0); // from its surface down: a tall glass took rows from past the picture's top
            }
        });
        if (shown.bubbles > 0 && top - view.y0() > 2 * BUBBLE) {
            bubbles(view, shown, top, pose, collector, light);
        }
        pose.popPose();
    }

    /** A box's four sides from {@code top} down to {@code foot}, in pixels, the picture's row {@code v} at their top. */
    private static void sides(VertexConsumer buffer, PoseStack.Pose p, TextureAtlasSprite sprite, int colour, int light,
            float px0, float pz0, float px1, float pz1, float top, float foot, float v) {
        float x0 = px0 / 16, x1 = px1 / 16, z0 = pz0 / 16, z1 = pz1 / 16, y0 = foot / 16, y1 = top / 16, v1 = v + top - foot;
        quad(buffer, p, sprite, colour, light, 0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 16 - px1, v, 16 - px0, v1);
        quad(buffer, p, sprite, colour, light, 0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, px0, v, px1, v1);
        quad(buffer, p, sprite, colour, light, -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, pz0, v, pz1, v1);
        quad(buffer, p, sprite, colour, light, 1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 16 - pz1, v, 16 - pz0, v1);
    }

    /** Bubbles on their way up behind the glass, each at its own pace and, each time it starts again, in its own place. */
    private static void bubbles(View view, Shown shown, float top, PoseStack pose, SubmitNodeCollector collector, int light) {
        TextureAtlasSprite plain = Minecraft.getInstance().getAtlasManager().get(PLAIN);
        double now = shown.now;
        int count = shown.bubbles, colour = shown.pale;
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(plain.atlasLocation()), (p, buffer) -> {
            for (int i = 0; i < count; i++) {
                double t = now / (RISES * (0.7 + 0.6 * chance(i, 1))) + chance(i, 2);
                long round = (long) Math.floor(t);
                float x = view.x0() + (float) (chance(i, round * 7 + 3) * (view.x1() - view.x0() - BUBBLE));
                float y = view.y0() + (float) ((t - round) * (top - view.y0() - BUBBLE));
                float z = (view.z0() - 0.02F) / 16; // a hair before the liquid's own front
                float x0 = x / 16, x1 = (x + BUBBLE) / 16, y0 = y / 16, y1 = (y + BUBBLE) / 16;
                quad(buffer, p, plain, colour, light, 0, 0, -1, x1, y1, z, x1, y0, z, x0, y0, z, x0, y1, z, 6, 6, 7, 7);
            }
        });
    }

    /** Drops on their way down before what stands in the view's box, from lump to lump: each a little to one side at every turn. */
    static void dripping(View view, Shown shown, Direction facing, PoseStack pose, SubmitNodeCollector collector, int light) {
        int count = shown.bubbles, colour = shown.pale;
        if (count <= 0) {
            return;
        }
        TextureAtlasSprite plain = Minecraft.getInstance().getAtlasManager().get(PLAIN);
        double now = shown.now;
        float wide = view.x1() - view.x0() - DROP, high = view.y1() - view.y0() - LONG;
        pose.pushPose();
        MachineRenderer.face(pose, facing);
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(plain.atlasLocation()), (p, buffer) -> {
            for (int i = 0; i < count; i++) {
                double t = now / (SINKS * (0.8 + 0.5 * chance(i, 1))) + chance(i, 2);
                long round = (long) Math.floor(t);
                double down = t - round;
                double aside = 1.5 * (chance(i, round * 31 + (int) (down * TURNS) + 11) - 0.5);
                float x = view.x0() + (float) Math.clamp(chance(i, round * 7 + 3) * wide + aside, 0.0, wide);
                float y = view.y0() + high * (float) (1 - down);
                float x0 = x / 16, x1 = (x + DROP) / 16, y0 = y / 16, y1 = (y + LONG) / 16, z = view.z0() / 16;
                quad(buffer, p, plain, colour, light, 0, 0, -1, x1, y1, z, x1, y0, z, x0, y0, z, x0, y1, z, 6, 6, 7, 7);
            }
        });
        pose.popPose();
    }

    /** 0 to 1, by chance, the same each time it is asked for the same two. */
    private static double chance(int i, long round) {
        long mixed = (i + 1) * 0x9E3779B97F4A7C15L ^ round * 0xC2B2AE3D27D4EB4FL;
        mixed = (mixed ^ mixed >>> 29) * 0xBF58476D1CE4E5B9L;
        return (mixed >>> 40 & 0xFFFF) / 65536.0;
    }

    /** A stream, {@code half} a side each way from {@code x, z}, from {@code top} down to {@code foot}: its picture runs down it. */
    static void stream(Shown shown, float x, float z, float half, float top, float foot, double now, Direction facing, PoseStack pose,
            SubmitNodeCollector collector, int light) {
        TextureAtlasSprite sprite = shown.sprite;
        if (sprite == null || top - foot < 0.05F) {
            return;
        }
        int colour = shown.colour;
        pose.pushPose();
        MachineRenderer.face(pose, facing);
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(sprite.atlasLocation()), (p, buffer) -> {
            float from = top;
            float v = (float) (16 - now * RUNS % 16); // the row at the stream's top: less and less, so what is drawn on it sinks
            while (from > foot) {
                float to = Math.max(foot, from - (16 - v)); // as far as the picture reaches, then from its first row again
                sides(buffer, p, sprite, colour, light, x - half, z - half, x + half, z + half, from, to, v);
                from = to;
                v = 0;
            }
            float x0 = (x - half) / 16, x1 = (x + half) / 16, z0 = (z - half) / 16, z1 = (z + half) / 16, y0 = foot / 16, y1 = top / 16;
            quad(buffer, p, sprite, colour, light, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 7, 7, 8, 8);
            quad(buffer, p, sprite, colour, light, 0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 7, 7, 8, 8);
        });
        pose.popPose();
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite sprite, int colour, int light,
            float nx, float ny, float nz, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
            float dx, float dy, float dz, float u0, float v0, float u1, float v1) {
        float su0 = sprite.getU(Math.clamp(u0 / 16, 0, 1)), su1 = sprite.getU(Math.clamp(u1 / 16, 0, 1));
        float sv0 = sprite.getV(Math.clamp(v0 / 16, 0, 1)), sv1 = sprite.getV(Math.clamp(v1 / 16, 0, 1));
        vertex(buffer, pose, ax, ay, az, su0, sv0, colour, light, nx, ny, nz);
        vertex(buffer, pose, bx, by, bz, su0, sv1, colour, light, nx, ny, nz);
        vertex(buffer, pose, cx, cy, cz, su1, sv1, colour, light, nx, ny, nz);
        vertex(buffer, pose, dx, dy, dz, su1, sv0, colour, light, nx, ny, nz);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int colour,
            int light, float nx, float ny, float nz) {
        buffer.addVertex(pose, x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
