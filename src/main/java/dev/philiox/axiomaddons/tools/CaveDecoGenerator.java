package dev.philiox.axiomaddons.tools;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

import java.util.Map;

/**
 * Decorates caves, mines and dark rooms inside a selection: cobwebs in corners, hanging vines and roots,
 * stalactites and stalagmites, glow lichen, bones and skulls, moss, sculk, crystals and mine supports.
 * Only air that has a roof above it counts, so the open surface stays as it is.
 */
public final class CaveDecoGenerator {

    public static final String[] STYLE_KEYS = {"spooky", "lush", "dripstone", "deep_dark", "crystal", "mine", "mixed"};
    public static final int SPOOKY = 0;
    public static final int LUSH = 1;
    public static final int DRIPSTONE = 2;
    public static final int DEEP_DARK = 3;
    public static final int CRYSTAL = 4;
    public static final int MINE = 5;
    public static final int MIXED = 6;

    public interface Area {
        boolean contains(int x, int y, int z);
    }

    public int style = SPOOKY;
    public float cobwebs = 0.5f;
    public float ceiling = 0.5f;
    public float floor = 0.5f;
    public float walls = 0.4f;
    public boolean onlyCovered = true;
    public long seed = 1;

    private LiveEditTool.Canvas canvas;
    private Area area;

    private static final Map<Direction, BooleanProperty> FACE = Map.of(
        Direction.NORTH, BlockStateProperties.NORTH, Direction.SOUTH, BlockStateProperties.SOUTH,
        Direction.EAST, BlockStateProperties.EAST, Direction.WEST, BlockStateProperties.WEST,
        Direction.UP, BlockStateProperties.UP, Direction.DOWN, BlockStateProperties.DOWN);

    public void generate(LiveEditTool.Canvas canvas, Area area, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.canvas = canvas;
        this.area = area;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                // Height of the roof over each air block, scanned once per column from the top
                int roof = Integer.MIN_VALUE;
                for (int y = Math.min(maxY + 32, canvas.maxY()); y > maxY; y--) {
                    if (canvas.solid(x, y, z)) {
                        roof = y;
                        break;
                    }
                }
                for (int y = maxY; y >= minY; y--) {
                    boolean solid = canvas.solid(x, y, z);
                    if (solid) {
                        roof = y;
                        continue;
                    }
                    if (!area.contains(x, y, z) || !canvas.air(x, y, z)) {
                        continue;
                    }
                    if (this.onlyCovered && (roof == Integer.MIN_VALUE || roof - y > 32)) {
                        continue;
                    }
                    this.decorate(x, y, z);
                }
            }
        }
    }

    private int styleAt(int x, int y, int z) {
        if (this.style != MIXED) {
            return this.style;
        }
        double n = Fx.noise(x * 0.04, y * 0.04, z * 0.04, this.seed + 77);
        return n < -0.35 ? DEEP_DARK : n < -0.1 ? DRIPSTONE : n < 0.15 ? SPOOKY : n < 0.35 ? LUSH : CRYSTAL;
    }

    private void set(int x, int y, int z, BlockState state) {
        if (this.area.contains(x, y, z) && this.canvas.air(x, y, z)) {
            this.canvas.set(x, y, z, state);
        }
    }

    private void decorate(int x, int y, int z) {
        boolean up = this.canvas.solid(x, y + 1, z);
        boolean down = this.canvas.solid(x, y - 1, z);
        Direction wall = null;
        int wallCount = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (this.canvas.solid(x + d.getStepX(), y, z + d.getStepZ())) {
                wallCount++;
                if (wall == null) {
                    wall = d;
                }
            }
        }
        if (!up && !down && wall == null) {
            return;
        }
        int style = this.styleAt(x, y, z);
        double r = Fx.rand(x, y, z, this.seed);
        double r2 = Fx.rand(x, y, z, this.seed + 1);

        // Corners: cobwebs where a ceiling meets a wall
        if (up && wallCount > 0 && r < this.cobwebs * (style == SPOOKY || style == MINE ? 0.45 : 0.12) * wallCount) {
            this.set(x, y, z, Blocks.COBWEB.defaultBlockState());
            return;
        }
        if (up && r2 < this.ceiling * 0.18) {
            this.ceilingDecor(style, x, y, z, r2 / (this.ceiling * 0.18));
            return;
        }
        if (down && r2 > 1 - this.floor * 0.2) {
            this.floorDecor(style, x, y, z, (1 - r2) / (this.floor * 0.2));
            return;
        }
        if (wall != null && r < this.walls * 0.25) {
            this.wallDecor(style, x, y, z, wall, r / (this.walls * 0.25));
        }
        if (style == MINE && down && (x % 6 == 0 || z % 6 == 0)) {
            this.support(x, y, z);
        }
    }

    private BlockState multiface(Block block, Direction face) {
        BlockState state = block.defaultBlockState();
        BooleanProperty property = FACE.get(face);
        return state.hasProperty(property) ? state.setValue(property, true) : state;
    }

    private void ceilingDecor(int style, int x, int y, int z, double t) {
        switch (style) {
            case LUSH -> {
                if (t < 0.15) {
                    this.set(x, y, z, Blocks.SPORE_BLOSSOM.defaultBlockState());
                } else if (t < 0.6) {
                    int len = 1 + (int) (Fx.rand(x, y, z, this.seed + 5) * 6);
                    for (int k = 0; k < len; k++) {
                        boolean last = k == len - 1 || !this.canvas.air(x, y - k - 1, z);
                        boolean berries = Fx.rand(x, y - k, z, this.seed + 6) < 0.35;
                        this.set(x, y - k, z, (last ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                            .setValue(BlockStateProperties.BERRIES, berries));
                        if (last) {
                            break;
                        }
                    }
                } else {
                    this.set(x, y, z, Blocks.HANGING_ROOTS.defaultBlockState());
                }
            }
            case DRIPSTONE, SPOOKY, MINE -> {
                if (t < 0.6 || style == DRIPSTONE) {
                    this.dripstone(x, y, z, Direction.DOWN, 1 + (int) (Fx.rand(x, y, z, this.seed + 3) * (style == DRIPSTONE ? 5 : 3)));
                } else {
                    this.set(x, y, z, Blocks.HANGING_ROOTS.defaultBlockState());
                }
            }
            case DEEP_DARK -> this.set(x, y, z, this.multiface(Blocks.SCULK_VEIN, Direction.UP));
            case CRYSTAL -> this.set(x, y, z, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
            default -> {
            }
        }
    }

    private void floorDecor(int style, int x, int y, int z, double t) {
        switch (style) {
            case SPOOKY -> {
                Block block = t < 0.25 ? Blocks.BONE_BLOCK : t < 0.4 ? Blocks.SKELETON_SKULL : t < 0.55 ? Blocks.BROWN_MUSHROOM
                    : t < 0.7 ? Blocks.RED_MUSHROOM : t < 0.8 ? Blocks.CANDLE : Blocks.COBWEB;
                BlockState state = block.defaultBlockState();
                if (block == Blocks.CANDLE) {
                    state = state.setValue(BlockStateProperties.CANDLES, 1 + (int) (t * 10) % 4).setValue(BlockStateProperties.LIT, true);
                }
                if (block == Blocks.SKELETON_SKULL) {
                    state = state.setValue(BlockStateProperties.ROTATION_16, (int) (Fx.rand(x, y, z, this.seed + 8) * 16));
                }
                this.set(x, y, z, state);
            }
            case LUSH -> {
                if (t < 0.4) {
                    this.canvas.set(x, y - 1, z, Blocks.MOSS_BLOCK.defaultBlockState());
                    this.set(x, y, z, (t < 0.25 ? Blocks.MOSS_CARPET : Blocks.SHORT_GRASS).defaultBlockState());
                } else if (t < 0.55) {
                    this.canvas.set(x, y - 1, z, Blocks.MOSS_BLOCK.defaultBlockState());
                    this.set(x, y, z, (t < 0.48 ? Blocks.AZALEA : Blocks.FLOWERING_AZALEA).defaultBlockState());
                } else if (t < 0.7) {
                    this.canvas.set(x, y - 1, z, Blocks.CLAY.defaultBlockState());
                    this.set(x, y, z, Blocks.SMALL_DRIPLEAF.defaultBlockState());
                } else {
                    this.canvas.set(x, y - 1, z, Blocks.MOSS_BLOCK.defaultBlockState());
                    this.set(x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
                }
            }
            case DRIPSTONE -> {
                if (t < 0.6) {
                    this.dripstone(x, y, z, Direction.UP, 1 + (int) (Fx.rand(x, y, z, this.seed + 4) * 4));
                } else {
                    this.canvas.set(x, y - 1, z, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
                    if (t > 0.85 && this.canvas.solid(x + 1, y - 1, z) && this.canvas.solid(x - 1, y - 1, z)
                        && this.canvas.solid(x, y - 1, z + 1) && this.canvas.solid(x, y - 1, z - 1)) {
                        this.canvas.set(x, y - 1, z, Blocks.WATER.defaultBlockState());
                    }
                }
            }
            case DEEP_DARK -> {
                this.canvas.set(x, y - 1, z, Blocks.SCULK.defaultBlockState());
                if (t < 0.08) {
                    this.set(x, y, z, Blocks.SCULK_SENSOR.defaultBlockState());
                } else if (t < 0.12) {
                    this.set(x, y, z, Blocks.SCULK_SHRIEKER.defaultBlockState());
                } else if (t < 0.16) {
                    this.canvas.set(x, y - 1, z, Blocks.SCULK_CATALYST.defaultBlockState());
                }
            }
            case CRYSTAL -> {
                this.canvas.set(x, y - 1, z, (t < 0.3 ? Blocks.AMETHYST_BLOCK : Blocks.CALCITE).defaultBlockState());
                Block bud = t < 0.4 ? Blocks.AMETHYST_CLUSTER : t < 0.7 ? Blocks.LARGE_AMETHYST_BUD : Blocks.MEDIUM_AMETHYST_BUD;
                this.set(x, y, z, bud.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            }
            case MINE -> {
                Block block = t < 0.3 ? Blocks.COBWEB : t < 0.5 ? Blocks.RAIL : t < 0.6 ? Blocks.BARREL : t < 0.7 ? Blocks.CHEST : Blocks.COBBLESTONE;
                BlockState state = block.defaultBlockState();
                if (block == Blocks.CHEST) {
                    state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue((int) (t * 40) % 4));
                }
                this.set(x, y, z, state);
            }
            default -> {
            }
        }
    }

    private void wallDecor(int style, int x, int y, int z, Direction wall, double t) {
        switch (style) {
            case LUSH -> this.set(x, y, z, t < 0.5 ? this.multiface(Blocks.GLOW_LICHEN, wall)
                : Blocks.VINE.defaultBlockState().setValue(FACE.get(wall), true));
            case DEEP_DARK -> this.set(x, y, z, this.multiface(Blocks.SCULK_VEIN, wall));
            case CRYSTAL -> this.set(x, y, z, (t < 0.5 ? Blocks.AMETHYST_CLUSTER : Blocks.SMALL_AMETHYST_BUD).defaultBlockState()
                .setValue(BlockStateProperties.FACING, wall.getOpposite()));
            case MINE -> {
                if (t < 0.25) {
                    this.set(x, y, z, Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, wall.getOpposite()));
                }
            }
            case SPOOKY -> {
                if (t < 0.5) {
                    this.set(x, y, z, this.multiface(Blocks.GLOW_LICHEN, wall));
                } else if (t < 0.6) {
                    this.set(x, y, z, Blocks.SOUL_WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, wall.getOpposite()));
                }
            }
            default -> this.set(x, y, z, this.multiface(Blocks.GLOW_LICHEN, wall));
        }
    }

    private void dripstone(int x, int y, int z, Direction direction, int length) {
        int step = direction == Direction.DOWN ? -1 : 1;
        int free = 0;
        while (free < length && this.canvas.air(x, y + step * free, z) && this.area.contains(x, y + step * free, z)) {
            free++;
        }
        // Leave a gap so stalactites do not merge with the floor by accident
        int len = Math.min(length, free - 1);
        if (len <= 0) {
            return;
        }
        for (int k = 0; k < len; k++) {
            DripstoneThickness thickness = k == len - 1 ? DripstoneThickness.TIP : k == len - 2 ? DripstoneThickness.FRUSTUM
                : k == 0 && len > 2 ? DripstoneThickness.BASE : DripstoneThickness.MIDDLE;
            this.canvas.set(x, y + step * k, z, Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(BlockStateProperties.VERTICAL_DIRECTION, direction)
                .setValue(BlockStateProperties.DRIPSTONE_THICKNESS, thickness));
        }
        this.canvas.set(x, y - step, z, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
    }

    /** Mine support frame: posts on both walls of a tunnel and a beam under the roof. */
    private void support(int x, int y, int z) {
        for (boolean alongX : new boolean[] {true, false}) {
            if (alongX ? x % 6 != 0 : z % 6 != 0) {
                continue;
            }
            // The frame spans the tunnel across: along z when we stand on an x line, and the other way round
            int dx = alongX ? 0 : 1;
            int dz = alongX ? 1 : 0;
            int a = 0;
            while (a < 6 && this.canvas.air(x - dx * (a + 1), y, z - dz * (a + 1))) {
                a++;
            }
            int b = 0;
            while (b < 6 && this.canvas.air(x + dx * (b + 1), y, z + dz * (b + 1))) {
                b++;
            }
            int width = a + b + 1;
            if (width < 2 || width > 6 || !this.canvas.solid(x - dx * (a + 1), y, z - dz * (a + 1))
                || !this.canvas.solid(x + dx * (b + 1), y, z + dz * (b + 1))) {
                continue;
            }
            // The roof must be low and flat enough
            int h = 0;
            while (h < 6 && this.canvas.air(x, y + h + 1, z)) {
                h++;
            }
            if (h < 2 || h > 5) {
                continue;
            }
            int sx = x - dx * a;
            int sz = z - dz * a;
            int ex = x + dx * b;
            int ez = z + dz * b;
            for (int k = 0; k < h; k++) {
                this.set(sx, y + k, sz, Blocks.OAK_FENCE.defaultBlockState());
                this.set(ex, y + k, ez, Blocks.OAK_FENCE.defaultBlockState());
            }
            for (int i = 0; i < width; i++) {
                this.set(sx + dx * i, y + h, sz + dz * i, Blocks.OAK_PLANKS.defaultBlockState());
            }
            return;
        }
    }
}
