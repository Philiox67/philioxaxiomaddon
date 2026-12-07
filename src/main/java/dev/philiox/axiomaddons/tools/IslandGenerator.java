package dev.philiox.axiomaddons.tools;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Random;

/**
 * Islands: tropical with beaches and palms, an atoll around a lagoon, rocky sea stacks, a volcano, a frozen
 * island, or a floating sky island with a rocky underside, hanging roots and a waterfall.
 */
public final class IslandGenerator {

    public static final String[] TYPE_KEYS = {"tropical", "atoll", "rocky", "volcanic", "frozen", "floating"};
    public static final int TROPICAL = 0;
    public static final int ATOLL = 1;
    public static final int ROCKY = 2;
    public static final int VOLCANIC = 3;
    public static final int FROZEN = 4;
    public static final int FLOATING = 5;

    public int type = TROPICAL;
    public int radius = 20;
    public int height = 12;
    public int beach = 3;
    public float vegetation = 0.5f;
    public float rocks = 0.3f;
    public int lift = 25;
    public boolean waterfall = true;
    public long seed = 1;

    private LiveEditTool.Canvas canvas;
    private Random random;

    public void generate(LiveEditTool.Canvas canvas, int ax, int ay, int az) {
        this.canvas = canvas;
        this.random = new Random(this.seed * 6007L + this.type);
        if (this.type == FLOATING) {
            this.floating(ax, ay + 1 + this.lift, az);
            return;
        }
        // Water level: the top of the water at the clicked spot, otherwise the clicked block
        int level = ay;
        for (int y = ay + 3; y > ay - 6; y--) {
            if (this.isWater(ax, y, az) && !this.isWater(ax, y + 1, az)) {
                level = y;
                break;
            }
        }
        this.seaIsland(ax, level, az);
    }

    private boolean isWater(int x, int y, int z) {
        return this.canvas.get(x, y, z).is(Blocks.WATER);
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private void seaIsland(int cx, int level, int cz) {
        int r = Math.max(4, this.radius);
        int reach = (int) Math.ceil(r * 1.35);
        long s = this.seed;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                double warp = Fx.fbm(x * 0.035, 0, z * 0.035, s, 3) * 0.35;
                double edge = Math.sqrt(dx * dx + dz * dz) / r + warp;
                if (edge > 1.35) {
                    continue;
                }
                // Sea floor below this column
                int floor = level;
                while (floor > level - 64 && !this.canvas.solid(x, floor, z)) {
                    floor--;
                }
                double p = 1 - edge;
                double hills = Fx.fbm(x * 0.08, 7, z * 0.08, s + 3, 3);
                double h;
                switch (this.type) {
                    case ATOLL -> {
                        double ring = 1 - Math.abs(edge - 0.7) / 0.3;
                        h = ring > 0 ? this.height * 0.35 * smooth(ring) + hills * 1.5 : -1;
                        if (edge < 0.45) {
                            h = -2 - (0.45 - edge) * 10; // lagoon
                        }
                    }
                    case ROCKY -> {
                        double stack = Fx.fbm(x * 0.11, 3, z * 0.11, s + 7, 2);
                        h = p > 0 ? this.height * Math.clamp((p - 0.1) * 3.5, 0, 1) * (0.7 + stack * 0.6) : -1;
                        h = Math.floor(h / 3) * 3 + (hills > 0.3 ? 1 : 0); // terraces
                    }
                    case VOLCANIC -> {
                        h = p > 0 ? this.height * Math.pow(p, 0.85) + hills * 1.5 : -1;
                        if (edge < 0.16) {
                            h = this.height * Math.pow(0.84, 0.85) - (0.16 - edge) * this.height * 2.2;
                        }
                    }
                    default -> h = p > 0 ? this.height * smooth(p * 1.4) * (0.75 + hills * 0.4) + hills * 2 : -1;
                }
                int top = level + (int) Math.round(h);
                if (h < 0 && edge <= 1) {
                    top = Math.max(level - 3, top);
                }
                if (edge > 1 || h < 0) {
                    // Shallow shelf around the island: sand sea floor rising towards the beach
                    if (this.type == TROPICAL || this.type == ATOLL || this.type == FROZEN) {
                        int shelf = edge > 1 ? level - 1 - (int) ((edge - 1) / 0.35 * 8) : top;
                        if (shelf > floor) {
                            for (int y = floor + 1; y <= shelf; y++) {
                                this.canvas.set(x, y, z, (this.type == FROZEN ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState());
                            }
                            for (int y = shelf + 1; y <= level; y++) {
                                if (this.canvas.air(x, y, z)) {
                                    this.canvas.set(x, y, z, Blocks.WATER.defaultBlockState());
                                }
                            }
                            if (this.random.nextDouble() < 0.06 * this.vegetation && shelf < level - 1) {
                                this.canvas.set(x, shelf + 1, z, Blocks.SEAGRASS.defaultBlockState());
                            }
                        }
                    }
                    continue;
                }
                int beachTop = level + this.beach;
                for (int y = floor + 1; y <= top; y++) {
                    this.canvas.set(x, y, z, this.material(x, y, z, top, level, beachTop, edge).defaultBlockState());
                }
                // Above the island: clear water and plants that were there
                for (int y = top + 1; y <= Math.max(top + 1, level); y++) {
                    if (y <= level && this.type != VOLCANIC) {
                        continue;
                    }
                    if (!this.canvas.get(x, y, z).isAir()) {
                        this.canvas.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
                if (top > level) {
                    this.decorate(x, top, z, top <= beachTop, edge);
                } else if (this.type == VOLCANIC && edge < 0.16) {
                    this.canvas.set(x, top, z, Blocks.LAVA.defaultBlockState());
                }
            }
        }
    }

    private Block material(int x, int y, int z, int top, int level, int beachTop, double edge) {
        int depthBelow = top - y;
        double r = Fx.rand(x, y, z, this.seed);
        return switch (this.type) {
            case ROCKY -> depthBelow == 0 && top > beachTop && r < 0.6 ? Blocks.GRASS_BLOCK
                : r < 0.25 ? Blocks.ANDESITE : r < 0.35 ? Blocks.TUFF : r < 0.42 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE;
            case VOLCANIC -> edge < 0.22 && depthBelow < 3 ? (r < 0.4 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE)
                : top <= beachTop && depthBelow < 2 ? Blocks.BLACK_CONCRETE_POWDER
                : depthBelow == 0 ? (r < 0.3 ? Blocks.TUFF : r < 0.6 ? Blocks.BASALT : Blocks.BLACKSTONE)
                : r < 0.5 ? Blocks.BASALT : Blocks.BLACKSTONE;
            case FROZEN -> depthBelow == 0 ? (top <= beachTop ? Blocks.SNOW_BLOCK : Blocks.SNOW_BLOCK)
                : depthBelow < 3 ? (top <= beachTop ? Blocks.GRAVEL : Blocks.DIRT)
                : r < 0.3 ? Blocks.PACKED_ICE : Blocks.STONE;
            default -> {
                if (top <= beachTop || y <= level) {
                    yield depthBelow < 4 ? Blocks.SAND : Blocks.SANDSTONE;
                }
                yield depthBelow == 0 ? Blocks.GRASS_BLOCK : depthBelow < 4 ? Blocks.DIRT : Blocks.STONE;
            }
        };
    }

    private void decorate(int x, int top, int z, boolean onBeach, double edge) {
        double r = this.random.nextDouble();
        double v = this.vegetation;
        if (r < this.rocks * 0.03) {
            this.boulder(x, top, z);
            return;
        }
        switch (this.type) {
            case TROPICAL, ATOLL -> {
                if (r < v * 0.035 && edge < 0.9) {
                    this.palm(x, top, z);
                } else if (!onBeach && r < v * 0.3) {
                    this.canvas.setIfFree(x, top + 1, z, (r < v * 0.06 ? Blocks.FERN : r < v * 0.09 ? Blocks.ORANGE_TULIP : Blocks.SHORT_GRASS).defaultBlockState());
                } else if (!onBeach && r < v * 0.36) {
                    this.bush(x, top, z, Blocks.JUNGLE_LEAVES);
                } else if (onBeach && r < v * 0.04) {
                    this.canvas.setIfFree(x, top + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
                }
            }
            case ROCKY -> {
                if (r < v * 0.012) {
                    this.tree(x, top, z, Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES, 5);
                } else if (r < v * 0.2 && this.canvas.get(x, top, z).is(Blocks.GRASS_BLOCK)) {
                    this.canvas.setIfFree(x, top + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
                }
            }
            case VOLCANIC -> {
                if (edge > 0.25 && r < v * 0.05) {
                    this.canvas.setIfFree(x, top + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
                } else if (edge < 0.3 && r < 0.05) {
                    this.canvas.setIfFree(x, top + 1, z, Blocks.FIRE.defaultBlockState());
                }
            }
            case FROZEN -> {
                if (r < v * 0.025) {
                    this.tree(x, top, z, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES, 7);
                } else if (r < 0.5) {
                    this.canvas.setIfFree(x, top + 1, z, Blocks.SNOW.defaultBlockState());
                } else if (r < 0.52 + this.rocks * 0.03) {
                    int tall = 2 + this.random.nextInt(5);
                    for (int k = 1; k <= tall; k++) {
                        this.canvas.setIfFree(x, top + k, z, Blocks.PACKED_ICE.defaultBlockState());
                    }
                }
            }
            default -> {
            }
        }
    }

    private static BlockState leaves(Block block) {
        BlockState state = block.defaultBlockState();
        return state.hasProperty(BlockStateProperties.PERSISTENT) ? state.setValue(BlockStateProperties.PERSISTENT, true) : state;
    }

    private void palm(int x, int y, int z) {
        int h = 6 + this.random.nextInt(6);
        double a = this.random.nextDouble() * Math.PI * 2;
        double lean = 0.25 + this.random.nextDouble() * 0.35;
        double px = x + 0.5;
        double pz = z + 0.5;
        int tx = x;
        int tz = z;
        for (int k = 1; k <= h; k++) {
            double bend = lean * k * k / h;
            tx = (int) Math.floor(px + Math.cos(a) * bend);
            tz = (int) Math.floor(pz + Math.sin(a) * bend);
            this.canvas.set(tx, y + k, tz, Blocks.JUNGLE_LOG.defaultBlockState());
        }
        int top = y + h;
        this.canvas.set(tx, top + 1, tz, leaves(Blocks.JUNGLE_LEAVES));
        int fronds = 6 + this.random.nextInt(3);
        for (int f = 0; f < fronds; f++) {
            double fa = Math.PI * 2 * f / fronds + this.random.nextDouble() * 0.3;
            int len = 3 + this.random.nextInt(3);
            for (int k = 1; k <= len; k++) {
                int fx = tx + (int) Math.round(Math.cos(fa) * k);
                int fz = tz + (int) Math.round(Math.sin(fa) * k);
                int fy = top + 1 - (k * k) / 5;
                this.canvas.setIfFree(fx, fy, fz, leaves(Blocks.JUNGLE_LEAVES));
            }
        }
        // Coconuts
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (this.random.nextDouble() < 0.4) {
                this.canvas.setIfFree(tx + d.getStepX(), top - 1, tz + d.getStepZ(),
                    Blocks.COCOA.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d.getOpposite())
                        .setValue(BlockStateProperties.AGE_2, 2));
            }
        }
    }

    private void tree(int x, int y, int z, Block log, Block leaf, int height) {
        int h = height - 1 + this.random.nextInt(3);
        for (int k = 1; k <= h; k++) {
            this.canvas.set(x, y + k, z, log.defaultBlockState());
        }
        boolean cone = leaf == Blocks.SPRUCE_LEAVES;
        for (int dy = cone ? -h + 2 : -2; dy <= 1; dy++) {
            int rr = cone ? Math.max(0, (1 - dy) / 2) : (dy == 1 ? 1 : 2);
            for (int dx = -rr; dx <= rr; dx++) {
                for (int dz = -rr; dz <= rr; dz++) {
                    if (dx * dx + dz * dz <= rr * rr + 1) {
                        this.canvas.setIfFree(x + dx, y + h + dy, z + dz, leaves(leaf));
                    }
                }
            }
        }
        this.canvas.setIfFree(x, y + h + 2, z, leaves(leaf));
    }

    private void bush(int x, int y, int z, Block leaf) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (Math.abs(dx) + Math.abs(dz) <= 1 || this.random.nextBoolean()) {
                    this.canvas.setIfFree(x + dx, y + 1, z + dz, leaves(leaf));
                }
            }
        }
        this.canvas.setIfFree(x, y + 2, z, leaves(leaf));
    }

    private void boulder(int x, int y, int z) {
        int r = 1 + this.random.nextInt(2);
        Block block = this.type == VOLCANIC ? Blocks.BASALT : this.type == FROZEN ? Blocks.PACKED_ICE : Blocks.COBBLESTONE;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = 0; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy * 1.5 + dz * dz <= r * r + 0.5) {
                        this.canvas.set(x + dx, y + dy, z + dz, (this.random.nextBoolean() ? block : Blocks.MOSSY_COBBLESTONE).defaultBlockState());
                    }
                }
            }
        }
    }

    // Floating island

    private void floating(int cx, int cy, int cz) {
        int r = Math.max(4, this.radius);
        int reach = (int) Math.ceil(r * 1.3);
        long s = this.seed + 11;
        double underside = r * 1.2 + this.height * 0.5;
        int[] tops = new int[(2 * reach + 1) * (2 * reach + 1)];
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                double edge = Math.sqrt(dx * dx + dz * dz) / r + Fx.fbm(x * 0.05, 0, z * 0.05, s, 3) * 0.35;
                int index = (dx + reach) * (2 * reach + 1) + dz + reach;
                tops[index] = Integer.MIN_VALUE;
                if (edge > 1) {
                    continue;
                }
                double p = 1 - edge;
                int top = cy + (int) Math.round(this.height * 0.35 * smooth(p * 1.6) * (0.6 + Fx.fbm(x * 0.09, 1, z * 0.09, s + 2, 2)));
                double spike = Fx.fbm(x * 0.18, 5, z * 0.18, s + 4, 2);
                int bottom = cy - (int) Math.round(underside * Math.pow(p, 0.65) * (0.8 + spike * 0.5)) - 1;
                tops[index] = top;
                for (int y = bottom; y <= top; y++) {
                    int below = top - y;
                    double rr = Fx.rand(x, y, z, s);
                    Block block = below == 0 ? Blocks.GRASS_BLOCK : below < 3 ? Blocks.DIRT
                        : rr < 0.012 ? Blocks.IRON_ORE : rr < 0.03 ? Blocks.COAL_ORE : rr < 0.04 ? Blocks.COPPER_ORE
                        : rr < 0.2 ? Blocks.ANDESITE : rr < 0.3 ? Blocks.TUFF : y - bottom < 2 && rr < 0.6 ? Blocks.COBBLESTONE : Blocks.STONE;
                    this.canvas.set(x, y, z, block.defaultBlockState());
                }
                // Hanging roots and vines under the rim
                if (this.random.nextDouble() < 0.08 * this.vegetation) {
                    int len = 1 + this.random.nextInt(4);
                    for (int k = 1; k <= len; k++) {
                        this.canvas.setIfFree(x, bottom - k, z, (k == len ? Blocks.HANGING_ROOTS : Blocks.ROOTED_DIRT).defaultBlockState());
                    }
                }
                this.decorateFloating(x, top, z, edge);
            }
        }
        // Waterfalls over the edge
        if (this.waterfall) {
            int falls = 1 + r / 12;
            for (int i = 0; i < falls; i++) {
                double a = this.random.nextDouble() * Math.PI * 2;
                for (double d = r * 0.6; d < r * 1.3; d += 0.5) {
                    int dx = (int) Math.round(Math.cos(a) * d);
                    int dz = (int) Math.round(Math.sin(a) * d);
                    int index = (dx + reach) * (2 * reach + 1) + dz + reach;
                    if (Math.abs(dx) > reach || Math.abs(dz) > reach) {
                        break;
                    }
                    int nx = (int) Math.round(Math.cos(a) * (d + 1));
                    int nz = (int) Math.round(Math.sin(a) * (d + 1));
                    boolean lastColumn = Math.abs(nx) > reach || Math.abs(nz) > reach
                        || tops[(nx + reach) * (2 * reach + 1) + nz + reach] == Integer.MIN_VALUE;
                    if (tops[index] != Integer.MIN_VALUE && lastColumn) {
                        int x = cx + dx;
                        int z = cz + dz;
                        int y = tops[index];
                        this.canvas.set(x, y, z, Blocks.WATER.defaultBlockState());
                        int fx = cx + nx;
                        int fz = cz + nz;
                        int length = (int) (underside * 1.5) + 8;
                        for (int k = 0; k < length; k++) {
                            if (!this.canvas.free(fx, y - k, fz) && k > 0) {
                                break;
                            }
                            this.canvas.set(fx, y - k, fz, (k % 7 == 3 ? Blocks.WHITE_STAINED_GLASS : Blocks.WATER).defaultBlockState());
                        }
                        break;
                    }
                }
            }
        }
    }

    private void decorateFloating(int x, int top, int z, double edge) {
        double r = this.random.nextDouble();
        double v = this.vegetation;
        if (r < v * 0.02 && edge < 0.75) {
            this.tree(x, top, z, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 5);
        } else if (r < v * 0.25) {
            Block plant = r < v * 0.05 ? Blocks.POPPY : r < v * 0.08 ? Blocks.CORNFLOWER : r < v * 0.1 ? Blocks.OXEYE_DAISY : Blocks.SHORT_GRASS;
            this.canvas.setIfFree(x, top + 1, z, plant.defaultBlockState());
        } else if (r < v * 0.27 + this.rocks * 0.02) {
            this.boulder(x, top, z);
        }
    }
}
