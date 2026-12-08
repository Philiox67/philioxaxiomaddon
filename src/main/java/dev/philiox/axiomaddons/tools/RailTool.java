package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;

/**
 * Working minecart tracks and roller coasters along clicked points. The curve is turned into a chain of rails that
 * Minecraft accepts: every rail gets the right straight, curved or ascending shape, slopes only happen on straight
 * parts and climb at most one block per block. Powered rails with a redstone block under them keep carts going,
 * and wherever the track is in the air it gets supports down to the ground.
 */
public class RailTool extends PathEditTool {

    private static final String[] STYLE_KEYS = {"minecart", "mine", "wooden_coaster", "steel_coaster", "monorail", "nether"};
    private static final int MINECART = 0;
    private static final int MINE = 1;
    private static final int WOODEN = 2;
    private static final int STEEL = 3;
    private static final int MONORAIL = 4;
    private static final int NETHER = 5;

    private static final String[] HEIGHT_KEYS = {"terrain", "points"};
    private static final int TERRAIN = 0;

    private final int[] style = {MINECART};
    private final int[] heightMode = {TERRAIN};
    private final int[] powered = {8};
    private final int[] supportSpacing = {4};
    private final int[] clearance = {2};
    private boolean sleepers = true;
    private final int[] colour = {6};

    /** Track materials: block under the rail, sleeper slab, support pillar, cross beam. */
    private record Palette(Block bed, Block sleeper, Block support, Block beam) {
    }

    @Override
    protected String id() {
        return "rails";
    }

    @Override
    public String name() {
        return t("tool.rails");
    }

    @Override
    public char iconChar() {
        return AddonIcons.RAILS;
    }

    @Override
    protected String historyKey() {
        return "history.rails";
    }

    private Palette palette() {
        return switch (this.style[0]) {
            case MINE -> new Palette(Blocks.OAK_PLANKS, Blocks.SPRUCE_SLAB, Blocks.OAK_FENCE, Blocks.OAK_LOG);
            case WOODEN -> new Palette(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE, Blocks.STRIPPED_SPRUCE_LOG);
            case STEEL -> new Palette(colourConcrete(this.colour[0]),
                Blocks.SMOOTH_STONE_SLAB, Blocks.POLISHED_BLACKSTONE_WALL, Blocks.IRON_BLOCK);
            case MONORAIL -> new Palette(Blocks.SMOOTH_QUARTZ, Blocks.SMOOTH_QUARTZ_SLAB, Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_QUARTZ);
            case NETHER -> new Palette(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_SLAB, Blocks.NETHER_BRICK_FENCE, Blocks.NETHER_BRICKS);
            default -> new Palette(Blocks.GRAVEL, Blocks.SPRUCE_SLAB, Blocks.COBBLESTONE_WALL, Blocks.STONE_BRICKS);
        };
    }

    private static Block colourConcrete(int index) {
        Block[] concrete = {Blocks.PURPLE_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.GREEN_CONCRETE,
            Blocks.YELLOW_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.RED_CONCRETE, Blocks.PINK_CONCRETE, Blocks.WHITE_CONCRETE,
            Blocks.LIGHT_BLUE_CONCRETE, Blocks.BLACK_CONCRETE};
        return concrete[Math.clamp(index, 0, concrete.length - 1)];
    }

    @Override
    protected void build(Canvas canvas, List<Point> points) {
        List<double[]> path = curve(points, 0.25);
        // A chain of cells where each one touches the last by a side, never only by a corner
        List<int[]> cells = new ArrayList<>();
        List<Double> targets = new ArrayList<>();
        for (double[] p : path) {
            int x = (int) Math.floor(p[0]);
            int z = (int) Math.floor(p[2]);
            if (!cells.isEmpty()) {
                int[] last = cells.getLast();
                if (last[0] == x && last[1] == z) {
                    continue;
                }
                // Step towards the sample one axis at a time
                while (Math.abs(last[0] - x) + Math.abs(last[1] - z) > 1) {
                    int nx = last[0] + Integer.signum(x - last[0]);
                    int nz = last[0] != x ? last[1] : last[1] + Integer.signum(z - last[1]);
                    last = new int[] {nx, nz};
                    cells.add(last);
                    targets.add(p[1] - 0.5);
                }
            }
            cells.add(new int[] {x, z});
            targets.add(p[1] - 0.5);
        }
        int n = cells.size();
        if (n < 2) {
            return;
        }

        // Wanted height: the ground (one above it) or the clicked heights
        double[] want = new double[n];
        for (int i = 0; i < n; i++) {
            int[] c = cells.get(i);
            int from = (int) Math.round(targets.get(i));
            want[i] = this.heightMode[0] == TERRAIN ? Build.groundOr(canvas, c[0], from, c[1], 12, 32) + 1 : targets.get(i) + 1;
        }
        want = RoadTool.smooth(want, this.heightMode[0] == TERRAIN ? 3 : 1);

        // Real rail heights: one block per step at most and only where the track runs straight
        int[] y = new int[n];
        y[0] = (int) Math.round(want[0]);
        for (int i = 1; i < n; i++) {
            int target = (int) Math.round(want[i]);
            boolean straight = i + 1 < n && i >= 2 && sameDir(cells, i - 2, i - 1, i) && sameDir(cells, i - 1, i, i + 1);
            // Never a dip right before a climb, a rail cannot slope both ways
            boolean afterDescent = i >= 2 && y[i - 2] > y[i - 1];
            boolean afterClimb = i >= 2 && y[i - 2] < y[i - 1];
            if (straight) {
                int low = afterClimb ? y[i - 1] : y[i - 1] - 1;
                int high = afterDescent ? y[i - 1] : y[i - 1] + 1;
                y[i] = Math.clamp(target, low, high);
            } else {
                y[i] = y[i - 1];
            }
        }

        Palette palette = this.palette();
        BlockState air = Blocks.AIR.defaultBlockState();
        LongOpenHashSet supports = new LongOpenHashSet();
        LongOpenHashSet track = new LongOpenHashSet();
        for (int[] c : cells) {
            track.add(BlockPos.asLong(c[0], 0, c[1]));
        }
        for (int i = 0; i < n; i++) {
            int[] c = cells.get(i);
            int x = c[0];
            int z = c[1];
            int ry = y[i];
            int[] in = i > 0 ? dir(cells, i - 1, i) : dir(cells, i, i + 1);
            int[] out = i + 1 < n ? dir(cells, i, i + 1) : in;

            // Shape of the rail
            RailShape shape;
            boolean slope = false;
            if (i + 1 < n && y[i + 1] > ry) {
                shape = ascending(out[0], out[1]);
                slope = true;
            } else if (i > 0 && y[i - 1] > ry) {
                shape = ascending(-in[0], -in[1]);
                slope = true;
            } else if (in[0] == out[0] && in[1] == out[1]) {
                shape = in[0] != 0 ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
            } else {
                shape = curve(-in[0], -in[1], out[0], out[1]);
            }
            boolean straightShape = shape != RailShape.NORTH_EAST && shape != RailShape.NORTH_WEST
                && shape != RailShape.SOUTH_EAST && shape != RailShape.SOUTH_WEST;
            boolean power = this.powered[0] > 0 && straightShape && (i % this.powered[0] == 0 || slope && i % 2 == 0);

            // Clear the way
            for (int k = 0; k <= this.clearance[0]; k++) {
                if (!canvas.get(x, ry + k, z).isAir()) {
                    canvas.set(x, ry + k, z, air);
                }
            }
            BlockState rail;
            if (power) {
                rail = Blocks.POWERED_RAIL.defaultBlockState()
                    .setValue(BlockStateProperties.RAIL_SHAPE_STRAIGHT, shape)
                    .setValue(BlockStateProperties.POWERED, true);
                canvas.set(x, ry - 1, z, Blocks.REDSTONE_BLOCK.defaultBlockState());
            } else {
                rail = Blocks.RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE, shape);
                canvas.set(x, ry - 1, z, palette.bed().defaultBlockState());
            }
            canvas.set(x, ry, z, rail);

            // Sleepers left and right of a flat straight rail
            if (this.sleepers && !slope && straightShape && i % 2 == 0) {
                int sx = in[1] != 0 ? 1 : 0;
                int sz = in[0] != 0 ? 1 : 0;
                for (int s = -1; s <= 1; s += 2) {
                    int px = x + sx * s;
                    int pz = z + sz * s;
                    if (canvas.free(px, ry, pz) && !track.contains(BlockPos.asLong(px, 0, pz))) {
                        canvas.set(px, ry, pz, Build.slab(palette.sleeper(), SlabType.BOTTOM));
                        if (canvas.free(px, ry - 1, pz)) {
                            canvas.set(px, ry - 1, pz, palette.bed().defaultBlockState());
                        }
                    }
                }
            }

            // Supports down to the ground
            if (!canvas.solid(x, ry - 2, z) && this.supportSpacing[0] > 0 && i % this.supportSpacing[0] == 0) {
                int ground = Build.ground(canvas, x, ry - 2, z, 0, 128);
                int bottom = ground == Integer.MIN_VALUE ? ry - 32 : ground + 1;
                for (int py = ry - 2; py >= bottom; py--) {
                    BlockState support = (this.style[0] == WOODEN || this.style[0] == MINE) && (ry - 2 - py) % 6 == 5
                        ? palette.beam().defaultBlockState() : palette.support().defaultBlockState();
                    canvas.set(x, py, z, support);
                    supports.add(BlockPos.asLong(x, py, z));
                }
                // Wooden coasters get the classic slanted bracing
                if (this.style[0] == WOODEN) {
                    int sx = in[1] != 0 ? 1 : 0;
                    int sz = in[0] != 0 ? 1 : 0;
                    for (int s = -1; s <= 1; s += 2) {
                        for (int py = ry - 2, k = 1; py >= bottom && k < 6; py--, k++) {
                            int px = x + sx * s * Math.min(k, 3);
                            int pz = z + sz * s * Math.min(k, 3);
                            if (canvas.free(px, py, pz)) {
                                canvas.set(px, py, pz, palette.support().defaultBlockState());
                                supports.add(BlockPos.asLong(px, py, pz));
                            }
                        }
                    }
                }
            }
        }
        if (!supports.isEmpty()) {
            Build.connectAll(canvas, supports);
        }
    }

    private static int[] dir(List<int[]> cells, int a, int b) {
        int[] p = cells.get(a);
        int[] q = cells.get(b);
        return new int[] {Integer.signum(q[0] - p[0]), Integer.signum(q[1] - p[1])};
    }

    private static boolean sameDir(List<int[]> cells, int a, int b, int c) {
        int[] d1 = dir(cells, a, b);
        int[] d2 = dir(cells, b, c);
        return d1[0] == d2[0] && d1[1] == d2[1];
    }

    private static RailShape ascending(int dx, int dz) {
        if (dx > 0) {
            return RailShape.ASCENDING_EAST;
        }
        if (dx < 0) {
            return RailShape.ASCENDING_WEST;
        }
        return dz > 0 ? RailShape.ASCENDING_SOUTH : RailShape.ASCENDING_NORTH;
    }

    /** Curved rail joining the two sides (given as steps from the rail towards them). */
    private static RailShape curve(int ax, int az, int bx, int bz) {
        boolean north = az < 0 || bz < 0;
        boolean south = az > 0 || bz > 0;
        boolean east = ax > 0 || bx > 0;
        boolean west = ax < 0 || bx < 0;
        if (south && east) {
            return RailShape.SOUTH_EAST;
        }
        if (south && west) {
            return RailShape.SOUTH_WEST;
        }
        if (north && west) {
            return RailShape.NORTH_WEST;
        }
        if (north && east) {
            return RailShape.NORTH_EAST;
        }
        return ax != 0 ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("rails.style", this.style, STYLE_KEYS, "rails.style.");
        changed |= TreeTool.combo("rails.height", this.heightMode, HEIGHT_KEYS, "rails.height.");
        if (this.style[0] == STEEL) {
            String[] keys = Fx.colourKeys();
            changed |= TreeTool.combo("effect.colour", this.colour, java.util.Arrays.copyOf(keys, keys.length - 1), "colour.");
        }
        changed |= ImGui.sliderInt(t("rails.powered"), this.powered, 0, 32);
        changed |= ImGui.sliderInt(t("rails.supports"), this.supportSpacing, 0, 16);
        changed |= ImGui.sliderInt(t("rails.clearance"), this.clearance, 0, 4);
        if (ImGui.checkbox(t("rails.sleepers"), this.sleepers)) {
            this.sleepers = !this.sleepers;
            changed = true;
        }
        ImGui.textWrapped(t("rails.hint"));
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Style", this.style[0]);
        tag.putInt("HeightMode", this.heightMode[0]);
        tag.putInt("Powered", this.powered[0]);
        tag.putInt("Supports", this.supportSpacing[0]);
        tag.putInt("Clearance", this.clearance[0]);
        tag.putBoolean("Sleepers", this.sleepers);
        tag.putInt("Colour", this.colour[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.style[0] = Math.clamp(tag.getIntOr("Style", MINECART), 0, STYLE_KEYS.length - 1);
        this.heightMode[0] = Math.clamp(tag.getIntOr("HeightMode", TERRAIN), 0, HEIGHT_KEYS.length - 1);
        this.powered[0] = Math.clamp(tag.getIntOr("Powered", 8), 0, 32);
        this.supportSpacing[0] = Math.clamp(tag.getIntOr("Supports", 4), 0, 16);
        this.clearance[0] = Math.clamp(tag.getIntOr("Clearance", 2), 0, 4);
        this.sleepers = tag.getBooleanOr("Sleepers", true);
        this.colour[0] = Math.clamp(tag.getIntOr("Colour", 6), 0, Fx.COLOURS.length - 1);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
