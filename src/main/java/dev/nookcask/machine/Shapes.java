package dev.nookcask.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Shapes drawn facing north and turned to the way a block faces. */
public final class Shapes {
    private Shapes() {}

    /** {@code shape}, made facing north, turned to face {@code facing} (about the block's upright middle). */
    public static VoxelShape turn(VoxelShape shape, Direction facing) {
        if (facing == Direction.NORTH) {
            return shape;
        }
        VoxelShape out = net.minecraft.world.phys.shapes.Shapes.empty();
        for (AABB box : shape.toAabbs()) {
            double x0 = box.minX, x1 = box.maxX, z0 = box.minZ, z1 = box.maxZ;
            AABB turned = switch (facing) {
                case SOUTH -> new AABB(1 - x1, box.minY, 1 - z1, 1 - x0, box.maxY, 1 - z0);
                case EAST -> new AABB(1 - z1, box.minY, x0, 1 - z0, box.maxY, x1);
                case WEST -> new AABB(z0, box.minY, 1 - x1, z1, box.maxY, 1 - x0);
                default -> box;
            };
            out = net.minecraft.world.phys.shapes.Shapes.or(out, net.minecraft.world.phys.shapes.Shapes.create(turned));
        }
        return out.optimize();
    }

    /** A point given facing north (x, z in blocks), turned to {@code facing} about the block's middle. */
    public static double[] point(Direction facing, double x, double z) {
        return switch (facing) {
            case SOUTH -> new double[] {1 - x, 1 - z};
            case EAST -> new double[] {1 - z, x};
            case WEST -> new double[] {z, 1 - x};
            default -> new double[] {x, z};
        };
    }

    /** The place {@code at} of the world in the block at {@code pos}, in pixels, as it is with the block facing north. */
    public static Vec3 pixels(Vec3 at, BlockPos pos, Direction facing) {
        double x = at.x - pos.getX(), z = at.z - pos.getZ();
        double[] north = switch (facing) {
            case SOUTH -> new double[] {1 - x, 1 - z};
            case EAST -> new double[] {z, 1 - x};
            case WEST -> new double[] {1 - z, x};
            default -> new double[] {x, z};
        };
        return new Vec3(north[0] * 16, (at.y - pos.getY()) * 16, north[1] * 16);
    }

    /** A box in pixels, as {@link Block#box}. */
    public static VoxelShape box(double x0, double y0, double z0, double x1, double y1, double z1) {
        return Block.box(x0, y0, z0, x1, y1, z1);
    }

    public static VoxelShape or(VoxelShape... shapes) {
        VoxelShape out = net.minecraft.world.phys.shapes.Shapes.empty();
        for (VoxelShape shape : shapes) {
            out = net.minecraft.world.phys.shapes.Shapes.or(out, shape);
        }
        return out.optimize();
    }
}
