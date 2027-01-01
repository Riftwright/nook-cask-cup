package dev.nookcask.client;

import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.TablewareDrinks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The cup under a machine's spout, drawn ({@link CupStand}): sliding in from the front as it is set; the stream falling
 * into it, its end falling after it as the tap shuts; the drink rising in it, its head ({@link Liquid#head}) on top - high
 * while it is poured, settling as it stands.
 */
public final class CupView {
    /** Where it comes from as it is set: this far out in front, and lifted. */
    private static final float FROM_Z = 9;
    private static final float FROM_Y = 3;
    /** Half a stream's thickness, and of each of two; how far apart from the middle those are. */
    private static final float STREAM = 0.5F;
    private static final float THIN = 0.25F;
    private static final float APART = 0.5F;

    /** The inside of a vessel, in pixels: half its width, the drink's foot and top in it, and how much of that is its head. */
    private record Inside(float half, float y0, float y1, float head) {}

    private static final class Insides {
        /** Ours and Nookworks', as their models' drinks are (tools/models/gen_vessels.py, Nookworks' gen_tableware.py). */
        static final Map<Block, Inside> KNOWN = Map.of(
                DrinkVessels.BEER_MUG.get(), new Inside(1.5F, 1, 6.25F, 1.25F), DrinkVessels.TEA_CUP.get(), new Inside(1.5F, 1, 2.75F, 0.25F),
                DrinkVessels.COFFEE_CUP.get(), new Inside(1.5F, 1, 3.75F, 0.25F), DrinkVessels.WHISKY_GLASS.get(), new Inside(1.5F, 1, 2.75F, 0.5F),
                DrinkVessels.SHOT_GLASS.get(), new Inside(0.75F, 1, 2.75F, 0.5F),
                DrinkVessels.SAUCERLESS_TEA_CUP.get(), new Inside(1.5F, 0.5F, 2.25F, 0.25F),
                DrinkVessels.SAUCERLESS_COFFEE_CUP.get(), new Inside(1.5F, 0.5F, 3.25F, 0.25F),
                dev.nookworks.registry.ModBlocks.WINE_GLASS.get(), new Inside(1, 4, 6.25F, 0),
                dev.nookworks.registry.ModBlocks.MUG.get(), new Inside(1, 4.5F, 4.85F, 0));
    }

    public static final class State {
        final ItemStackRenderState cup = new ItemStackRenderState();
        final LiquidViews.Shown drink = new LiquidViews.Shown();
        final LiquidViews.Shown head = new LiquidViews.Shown();
        final LiquidViews.Shown stream = new LiquidViews.Shown();
        boolean there;
        float slide;
        LiquidViews.View level = new LiquidViews.View(0, 0, 0, 0, 0, 0, 0, true);
        LiquidViews.View foam = this.level;
        /** The stream from where to where, in pixels up, and whether there are two of them side by side. */
        float from;
        float to;
        boolean twin;
        double now;
    }

    private CupView() {}

    public static void extract(CupStand cups, State state, ItemModelResolver models, Level level, long seed, float partialTicks, boolean twin) {
        ItemStack cup = cups.shown();
        state.there = !cup.isEmpty();
        state.drink.sprite = null;
        state.head.sprite = null;
        state.stream.sprite = null;
        if (!state.there) {
            return;
        }
        double now = level.getGameTime() + (double) partialTicks; // (a float keeps no part of a tick after 117 hours of play)
        state.slide = cups.slide(now);
        models.updateForTopItem(state.cup, cup, ItemDisplayContext.NONE, level, null, (int) seed);
        Fluid drink = cups.shownDrink();
        if (drink == null) {
            return;
        }
        Inside inside = inside(cup);
        float full = cups.level(now);
        float top = inside.y0 + (inside.y1 - inside.y0) * full;
        FluidStack poured = new FluidStack(drink, CupStand.CUP);
        if (full > 0) {
            // as the same glass shows it set down (tools/models/gen_vessels.py): the drink, and its head over it
            Liquid ours = DrinkLiquids.liquidOf(drink);
            float head = ours == null || !ours.headed() ? 0
                    : Math.min(top - inside.y0, inside.head * (1 + (float) Math.sin(Math.PI * full)));
            if (drink == Fluids.WATER) {
                LiquidViews.read(state.drink, poured, CupStand.CUP);
            } else {
                LiquidViews.plain(state.drink, TablewareDrinks.color(drink));
            }
            state.level = level(inside, inside.y0, top - head);
            if (top - head - inside.y0 < 0.02F) {
                state.drink.sprite = null; // nothing but head yet
            }
            if (head > 0) {
                LiquidViews.plain(state.head, DrinkTints.head(drink));
                state.foam = level(inside, top - head, top);
            }
        }
        if (cups.streams(now)) {
            LiquidViews.read(state.stream, poured, CupStand.CUP);
            float mouth = CupStand.SPOUT + 0.25F, drinkTop = CupStand.FOOT + (full > 0 ? top : inside.y0);
            state.from = Mth.lerp(cups.tail(now), mouth, drinkTop);
            state.to = Mth.lerp(cups.foot(now), mouth, drinkTop);
            state.twin = twin;
            state.now = now;
        }
    }

    /** The inside of the cup on its place, from {@code y0} to {@code y1} over its foot. */
    private static LiquidViews.View level(Inside inside, float y0, float y1) {
        return new LiquidViews.View(0, CupStand.X - inside.half, CupStand.FOOT + y0, CupStand.Z - inside.half,
                CupStand.X + inside.half, CupStand.FOOT + y1, CupStand.Z + inside.half, true);
    }

    private static Inside inside(ItemStack cup) {
        Block block = cup.getItem() instanceof BlockItem item ? item.getBlock() : null;
        Inside known = block == null ? null : Insides.KNOWN.get(block);
        if (known != null) {
            return known;
        }
        // another mod's tableware: its upper half
        TablewareBlock.Vessel vessel = block instanceof TablewareBlock ? TablewareBlock.vessel(block.defaultBlockState()) : TablewareBlock.Vessel.MUG;
        return new Inside((float) vessel.half() / 2, (float) vessel.top() / 2, (float) vessel.top() - 0.5F, 0);
    }

    public static void submit(State state, Direction facing, PoseStack pose, SubmitNodeCollector collector, int light) {
        if (!state.there) {
            return;
        }
        pose.pushPose();
        MachineRenderer.face(pose, facing);
        float out = 1 - state.slide;
        pose.translate(CupStand.X / 16, (CupStand.FOOT + FROM_Y * out) / 16 + 0.5F, (CupStand.Z - FROM_Z * out) / 16);
        state.cup.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        LiquidViews.draw(state.level, state.drink, facing, pose, collector, light);
        LiquidViews.draw(state.foam, state.head, facing, pose, collector, light);
        if (state.twin) {
            LiquidViews.stream(state.stream, CupStand.X - APART, CupStand.Z, THIN, state.from, state.to, state.now, facing, pose, collector, light);
            LiquidViews.stream(state.stream, CupStand.X + APART, CupStand.Z, THIN, state.from, state.to, state.now, facing, pose, collector, light);
        } else {
            LiquidViews.stream(state.stream, CupStand.X, CupStand.Z, STREAM, state.from, state.to, state.now, facing, pose, collector, light);
        }
    }
}
