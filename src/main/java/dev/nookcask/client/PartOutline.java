package dev.nookcask.client;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.bar.ShownSlotsBlockEntity;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import dev.nookcask.machine.TallMachineBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;

/**
 * Aimed at a part of a drink machine that a click works by itself - its handle, the cup under its spout, its hopper -
 * the outline is drawn round that part, not round the machine: where one aims is what one works
 * ({@link DrinkMachineBlock.Part}). So too the place aimed at on a rack or shelf ({@link ShownSlotsBlockEntity#room}). In vanilla's lines and colours, its high-contrast option too.
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class PartOutline {
    private static final int HIGH_CONTRAST = -11010079;

    private PartOutline() {}

    @SubscribeEvent
    static void onOutline(ExtractBlockOutlineRenderStateEvent event) {
        if (!(Minecraft.getInstance().hitResult instanceof BlockHitResult hit) || !hit.getBlockPos().equals(event.getBlockPos())) {
            return;
        }
        BlockPos pos = event.getBlockPos();
        VoxelShape shape = aimedAt(event.getBlockState(), pos, hit);
        if (shape == null) {
            return;
        }
        float width = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
        event.addCustomRenderer((state, collector, pose, levelState) -> {
            Vec3 camera = levelState.cameraRenderState.pos;
            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            if (state.highContrast()) {
                collector.submitShapeOutline(pose, shape, RenderTypes.lines(), 0xFF000000, 7.0F, state.isTranslucent());
            }
            collector.submitShapeOutline(pose, shape, RenderTypes.lines(), state.highContrast() ? HIGH_CONTRAST : ARGB.black(102), width,
                    state.isTranslucent());
            pose.popPose();
            return true;
        });
    }

    /** The part or place {@code hit} is on, in the block; null for a block (or a spot on it) that is outlined whole. */
    private static @Nullable VoxelShape aimedAt(BlockState block, BlockPos pos, BlockHitResult hit) {
        if (block.getBlock() instanceof DrinkMachineBlock machine) {
            var level = Minecraft.getInstance().level;
            var player = Minecraft.getInstance().player;
            DrinkMachineBlock.Part part = null;
            // with something in hand that goes into a part (beans into the hopper, a cup onto the plate), that part,
            // wherever the machine is aimed at: where it goes is seen before it is put in
            if (level != null && player != null
                    && machine.machine(level, pos, block) instanceof dev.nookcask.machine.DrinkMachineBlockEntity entity) {
                part = machine.partFor(entity, player.getMainHandItem());
            }
            if (part == null) {
                part = machine.partAt(pos, block, hit.getLocation());
            }
            if (part == null || part.use() == DrinkMachineBlock.Use.HANDLE && !machine.handleDrawn(block)) {
                return machine.body(block); // not the handle's room with it, nor the cup's
            }
            AABB box = part.drawn();
            double down = block.getBlock() instanceof TallMachineBlock && TallMachineBlock.upper(block) ? 16 : 0;
            return Shapes.turn(net.minecraft.world.phys.shapes.Shapes.create(new AABB(box.minX / 16, (box.minY - down) / 16, box.minZ / 16,
                    box.maxX / 16, (box.maxY - down) / 16, box.maxZ / 16)), block.getValue(DrinkMachineBlock.FACING));
        }
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getBlockEntity(pos) instanceof ShownSlotsBlockEntity slots)) {
            return null;
        }
        // a rack's place: with something in it, or while the hand holds something to put there
        int place = slots.at(hit.getLocation());
        var player = Minecraft.getInstance().player;
        boolean gives = !slots.item(place).isEmpty();
        boolean takes = player != null && slots.holds(player.getMainHandItem());
        return gives || takes ? net.minecraft.world.phys.shapes.Shapes.create(slots.room(place)) : null;
    }
}
