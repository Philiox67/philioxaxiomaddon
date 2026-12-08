package dev.philiox.axiomaddons.tools;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.WallSide;

/**
 * Small building helpers shared by the road, rail, farm, bridge and clutter tools: finding the ground, turning
 * stairs, setting slab halves and connecting fences and walls.
 */
public final class Build {

    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private Build() {
    }

    /** Highest solid block with free space above it, searched from fromY + up down to fromY - down; MIN_VALUE if none. */
    public static int ground(LiveEditTool.Canvas canvas, int x, int fromY, int z, int up, int down) {
        for (int y = fromY + up; y >= fromY - down; y--) {
            if (canvas.solid(x, y, z) && !canvas.solid(x, y + 1, z)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** Like ground, but falls back to fromY when nothing is found. */
    public static int groundOr(LiveEditTool.Canvas canvas, int x, int fromY, int z, int up, int down) {
        int y = ground(canvas, x, fromY, z, up, down);
        return y == Integer.MIN_VALUE ? fromY : y;
    }

    /** The horizontal direction closest to the vector. */
    public static Direction facing(double dx, double dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    public static BlockState stairs(Block block, Direction facing, Half half) {
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        }
        if (state.hasProperty(BlockStateProperties.HALF)) {
            state = state.setValue(BlockStateProperties.HALF, half);
        }
        return state;
    }

    public static BlockState slab(Block block, SlabType type) {
        BlockState state = block.defaultBlockState();
        return state.hasProperty(BlockStateProperties.SLAB_TYPE) ? state.setValue(BlockStateProperties.SLAB_TYPE, type) : state;
    }

    public static BlockState facing(BlockState state, Direction facing) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && facing.getAxis().isHorizontal()) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return state.setValue(BlockStateProperties.FACING, facing);
        }
        return state;
    }

    public static BlockState axis(BlockState state, Direction.Axis axis) {
        return state.hasProperty(BlockStateProperties.AXIS) ? state.setValue(BlockStateProperties.AXIS, axis) : state;
    }

    public static BlockState flag(BlockState state, BooleanProperty property, boolean value) {
        return state.hasProperty(property) ? state.setValue(property, value) : state;
    }

    public static BlockState withInt(BlockState state, IntegerProperty property, int value) {
        if (!state.hasProperty(property) || !property.getPossibleValues().contains(value)) {
            return state;
        }
        return state.setValue(property, value);
    }

    /** Sets fence, pane and wall connections towards neighbours that are in the set. */
    public static BlockState connect(BlockState state, LongOpenHashSet set, int x, int y, int z) {
        BooleanProperty[] fenceProperties = {BlockStateProperties.NORTH, BlockStateProperties.EAST,
            BlockStateProperties.SOUTH, BlockStateProperties.WEST};
        EnumProperty<?>[] wallProperties = {BlockStateProperties.NORTH_WALL, BlockStateProperties.EAST_WALL,
            BlockStateProperties.SOUTH_WALL, BlockStateProperties.WEST_WALL};
        for (int i = 0; i < SIDES.length; i++) {
            Direction side = SIDES[i];
            boolean neighbour = set.contains(BlockPos.asLong(x + side.getStepX(), y, z + side.getStepZ()));
            if (state.hasProperty(fenceProperties[i])) {
                state = state.setValue(fenceProperties[i], neighbour);
            } else if (state.hasProperty(wallProperties[i])) {
                state = wallSide(state, wallProperties[i], neighbour ? WallSide.LOW : WallSide.NONE);
            }
        }
        if (state.hasProperty(BlockStateProperties.UP)) {
            state = state.setValue(BlockStateProperties.UP, true);
        }
        return state;
    }

    @SuppressWarnings("unchecked")
    private static BlockState wallSide(BlockState state, EnumProperty<?> property, WallSide side) {
        return state.setValue((EnumProperty<WallSide>) property, side);
    }

    /** Places a fence or wall line and connects it afterwards. */
    public static void connectAll(LiveEditTool.Canvas canvas, LongOpenHashSet set) {
        for (long key : set.toLongArray()) {
            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            BlockState state = canvas.get(x, y, z);
            canvas.set(x, y, z, connect(state, set, x, y, z));
        }
    }

    /** Cumulative arc length along curve samples; the last entry is the total length. */
    public static double[] arcLengths(java.util.List<double[]> samples) {
        double[] lengths = new double[samples.size()];
        for (int i = 1; i < samples.size(); i++) {
            double[] a = samples.get(i - 1);
            double[] b = samples.get(i);
            lengths[i] = lengths[i - 1] + Math.sqrt(sq(b[0] - a[0]) + sq(b[1] - a[1]) + sq(b[2] - a[2]));
        }
        return lengths;
    }

    static double sq(double v) {
        return v * v;
    }

}
