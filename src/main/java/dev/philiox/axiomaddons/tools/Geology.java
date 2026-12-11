package dev.philiox.axiomaddons.tools;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Rock layers for the strata and cliff tools: a palette of rock types, a random but repeatable sequence of
 * layers with their own thickness, and a layer field that can be tilted, folded, warped and broken by faults.
 */
public final class Geology {

    public static final String[] PALETTE_KEYS = {"alpine", "sandstone", "badlands", "granite", "volcanic", "chalk",
        "deepslate", "sea_cliff", "mossy", "custom"};
    public static final int CUSTOM = 9;

    /** One rock type: its block, how often it shows up and how thick its layers are compared to the others. */
    record Rock(Block block, double weight, double thickness) {
    }

    private Geology() {
    }

    static List<Rock> palette(int index) {
        List<Rock> r = new ArrayList<>();
        switch (index) {
            case 1 -> {
                r.add(new Rock(Blocks.SANDSTONE, 4, 1.2));
                r.add(new Rock(Blocks.SMOOTH_SANDSTONE, 2, 0.8));
                r.add(new Rock(Blocks.CUT_SANDSTONE, 1, 0.4));
                r.add(new Rock(Blocks.RED_SANDSTONE, 2, 1.0));
                r.add(new Rock(Blocks.SMOOTH_RED_SANDSTONE, 1, 0.6));
                r.add(new Rock(Blocks.TERRACOTTA, 1, 0.5));
                r.add(new Rock(Blocks.ORANGE_TERRACOTTA, 1, 0.4));
            }
            case 2 -> {
                r.add(new Rock(Blocks.TERRACOTTA, 4, 1.2));
                r.add(new Rock(Blocks.ORANGE_TERRACOTTA, 3, 1.0));
                r.add(new Rock(Blocks.RED_TERRACOTTA, 2, 0.8));
                r.add(new Rock(Blocks.YELLOW_TERRACOTTA, 1, 0.5));
                r.add(new Rock(Blocks.WHITE_TERRACOTTA, 1, 0.5));
                r.add(new Rock(Blocks.LIGHT_GRAY_TERRACOTTA, 2, 0.7));
                r.add(new Rock(Blocks.BROWN_TERRACOTTA, 2, 0.9));
                r.add(new Rock(Blocks.RED_SANDSTONE, 1, 0.6));
            }
            case 3 -> {
                r.add(new Rock(Blocks.GRANITE, 4, 1.2));
                r.add(new Rock(Blocks.POLISHED_GRANITE, 1, 0.5));
                r.add(new Rock(Blocks.STONE, 3, 1.0));
                r.add(new Rock(Blocks.DIORITE, 1, 0.6));
                r.add(new Rock(Blocks.TUFF, 1, 0.7));
                r.add(new Rock(Blocks.DRIPSTONE_BLOCK, 1, 0.5));
            }
            case 4 -> {
                r.add(new Rock(Blocks.BASALT, 4, 1.2));
                r.add(new Rock(Blocks.SMOOTH_BASALT, 2, 0.8));
                r.add(new Rock(Blocks.BLACKSTONE, 3, 1.0));
                r.add(new Rock(Blocks.TUFF, 2, 0.7));
                r.add(new Rock(Blocks.DEEPSLATE, 1, 0.8));
                r.add(new Rock(Blocks.MAGMA_BLOCK, 0.3, 0.25));
            }
            case 5 -> {
                r.add(new Rock(Blocks.CALCITE, 4, 1.3));
                r.add(new Rock(Blocks.DIORITE, 2, 0.8));
                r.add(new Rock(Blocks.WHITE_TERRACOTTA, 1, 0.5));
                r.add(new Rock(Blocks.SMOOTH_STONE, 1, 0.4));
                r.add(new Rock(Blocks.LIGHT_GRAY_TERRACOTTA, 1, 0.3));
                r.add(new Rock(Blocks.BONE_BLOCK, 0.4, 0.25));
            }
            case 6 -> {
                r.add(new Rock(Blocks.DEEPSLATE, 4, 1.2));
                r.add(new Rock(Blocks.COBBLED_DEEPSLATE, 2, 0.6));
                r.add(new Rock(Blocks.TUFF, 2, 0.8));
                r.add(new Rock(Blocks.SMOOTH_BASALT, 1, 0.6));
                r.add(new Rock(Blocks.POLISHED_DEEPSLATE, 1, 0.4));
                r.add(new Rock(Blocks.BLACKSTONE, 1, 0.5));
            }
            case 7 -> {
                r.add(new Rock(Blocks.STONE, 3, 1.0));
                r.add(new Rock(Blocks.ANDESITE, 3, 1.0));
                r.add(new Rock(Blocks.DIORITE, 1, 0.5));
                r.add(new Rock(Blocks.CALCITE, 1, 0.6));
                r.add(new Rock(Blocks.TUFF, 2, 0.8));
                r.add(new Rock(Blocks.SMOOTH_STONE, 1, 0.3));
            }
            case 8 -> {
                r.add(new Rock(Blocks.STONE, 3, 1.0));
                r.add(new Rock(Blocks.MOSSY_COBBLESTONE, 1, 0.5));
                r.add(new Rock(Blocks.ANDESITE, 2, 0.9));
                r.add(new Rock(Blocks.TUFF, 2, 0.8));
                r.add(new Rock(Blocks.COBBLESTONE, 1, 0.5));
                r.add(new Rock(Blocks.MOSS_BLOCK, 0.4, 0.3));
            }
            default -> {
                r.add(new Rock(Blocks.STONE, 4, 1.2));
                r.add(new Rock(Blocks.ANDESITE, 3, 1.0));
                r.add(new Rock(Blocks.TUFF, 2, 0.8));
                r.add(new Rock(Blocks.DIORITE, 1, 0.4));
                r.add(new Rock(Blocks.CALCITE, 1, 0.4));
                r.add(new Rock(Blocks.DEEPSLATE, 1, 0.7));
                r.add(new Rock(Blocks.COBBLESTONE, 0.5, 0.3));
            }
        }
        return r;
    }

    /** A custom palette from chosen blocks, all the same weight and thickness. */
    static List<Rock> custom(List<BlockState> blocks) {
        List<Rock> r = new ArrayList<>();
        for (BlockState state : blocks) {
            r.add(new Rock(state.getBlock(), 1, 1));
        }
        return r;
    }

    /**
     * The layer sequence: layer k spans [bounds[k], bounds[k + 1]) of the layer coordinate and has block
     * blocks[k]. Neighbouring layers never repeat the same rock.
     */
    static final class Layers {
        private final double start;
        private final double[] bounds;
        private final BlockState[] blocks;

        Layers(List<Rock> rocks, double from, double to, double thickness, double variation, long seed) {
            Random random = new Random(seed);
            List<Double> b = new ArrayList<>();
            List<BlockState> s = new ArrayList<>();
            double total = 0;
            for (Rock rock : rocks) {
                total += rock.weight();
            }
            this.start = from - thickness * 2;
            double v = this.start;
            int last = -1;
            while (v < to + thickness * 2 && b.size() < 20000) {
                int pick = 0;
                for (int attempt = 0; attempt < 4; attempt++) {
                    double roll = random.nextDouble() * total;
                    pick = 0;
                    for (int i = 0; i < rocks.size(); i++) {
                        roll -= rocks.get(i).weight();
                        if (roll <= 0) {
                            pick = i;
                            break;
                        }
                    }
                    if (pick != last || rocks.size() == 1) {
                        break;
                    }
                }
                last = pick;
                b.add(v);
                s.add(rocks.get(pick).block().defaultBlockState());
                double t = thickness * rocks.get(pick).thickness() * (1 + (random.nextDouble() * 2 - 1) * variation);
                v += Math.max(0.6, t);
            }
            b.add(v);
            this.bounds = b.stream().mapToDouble(Double::doubleValue).toArray();
            this.blocks = s.toArray(new BlockState[0]);
        }

        BlockState at(double v) {
            if (this.blocks.length == 0) {
                return Blocks.STONE.defaultBlockState();
            }
            if (v <= this.bounds[0]) {
                return this.blocks[0];
            }
            int lo = 0;
            int hi = this.blocks.length - 1;
            while (lo < hi) {
                int mid = (lo + hi + 1) >>> 1;
                if (this.bounds[mid] <= v) {
                    lo = mid;
                } else {
                    hi = mid - 1;
                }
            }
            return this.blocks[lo];
        }
    }

    /** A vertical fault plane: everything on its positive side is moved up by offset. */
    record Fault(double x, double z, double nx, double nz, double offset) {
        double shift(double px, double pz) {
            return (px - this.x) * this.nx + (pz - this.z) * this.nz > 0 ? this.offset : 0;
        }
    }

    /**
     * Where in the layer sequence a block sits: the height, tilted, folded, warped and shifted by faults.
     */
    static final class Field {
        private final double tiltX;
        private final double tiltZ;
        private final double cosTilt;
        private final double foldAmplitude;
        private final double foldWave;
        private final double foldDirX;
        private final double foldDirZ;
        private final double warp;
        private final double rough;
        private final List<Fault> faults;
        private final long seed;

        Field(double tiltDegrees, double directionDegrees, double foldAmplitude, double foldWavelength, double warp,
              double rough, List<Fault> faults, long seed) {
            double tilt = Math.toRadians(tiltDegrees);
            double dir = Math.toRadians(directionDegrees);
            this.tiltX = Math.sin(tilt) * Math.cos(dir);
            this.tiltZ = Math.sin(tilt) * Math.sin(dir);
            this.cosTilt = Math.cos(tilt);
            this.foldAmplitude = foldAmplitude;
            this.foldWave = Math.max(4, foldWavelength);
            // Folds run across the tilt direction
            this.foldDirX = Math.cos(dir);
            this.foldDirZ = Math.sin(dir);
            this.warp = warp;
            this.rough = rough;
            this.faults = faults;
            this.seed = seed;
        }

        double value(int x, int y, int z) {
            double v = y * this.cosTilt + x * this.tiltX + z * this.tiltZ;
            if (this.foldAmplitude > 0) {
                double along = x * this.foldDirX + z * this.foldDirZ;
                v += this.foldAmplitude * Math.sin(along / this.foldWave * Math.PI * 2
                    + Fx.noise(x / 60.0, 0, z / 60.0, this.seed + 3) * 1.5);
            }
            if (this.warp > 0) {
                v += this.warp * 6 * Fx.fbm(x / 28.0, y / 40.0, z / 28.0, this.seed + 5, 3);
            }
            for (Fault fault : this.faults) {
                v += fault.shift(x, z);
            }
            if (this.rough > 0) {
                v += this.rough * (Fx.rand(x, y, z, this.seed + 7) - 0.5) * 1.6
                    + this.rough * 0.8 * Fx.noise(x / 3.0, y / 2.0, z / 3.0, this.seed + 8);
            }
            return v;
        }
    }

    static List<Fault> faults(int count, double offset, double centreX, double centreZ, double spread, long seed) {
        List<Fault> list = new ArrayList<>();
        Random random = new Random(seed * 31 + 17);
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI;
            double ox = centreX + (random.nextDouble() - 0.5) * spread;
            double oz = centreZ + (random.nextDouble() - 0.5) * spread;
            double shift = offset * (0.5 + random.nextDouble()) * (random.nextBoolean() ? 1 : -1);
            list.add(new Fault(ox, oz, Math.cos(angle), Math.sin(angle), shift));
        }
        return list;
    }

    /** Natural rock and soil, so builds inside a selection stay untouched. */
    static boolean natural(BlockState state) {
        Block b = state.getBlock();
        return b == Blocks.STONE || b == Blocks.ANDESITE || b == Blocks.DIORITE || b == Blocks.GRANITE || b == Blocks.TUFF
            || b == Blocks.DEEPSLATE || b == Blocks.CALCITE || b == Blocks.COBBLESTONE || b == Blocks.MOSSY_COBBLESTONE
            || b == Blocks.SANDSTONE || b == Blocks.RED_SANDSTONE || b == Blocks.SMOOTH_SANDSTONE || b == Blocks.SMOOTH_RED_SANDSTONE
            || b == Blocks.CUT_SANDSTONE || b == Blocks.TERRACOTTA || b == Blocks.BASALT || b == Blocks.SMOOTH_BASALT
            || b == Blocks.BLACKSTONE || b == Blocks.NETHERRACK || b == Blocks.DIRT || b == Blocks.COARSE_DIRT
            || b == Blocks.GRAVEL || b == Blocks.SAND || b == Blocks.RED_SAND || b == Blocks.DRIPSTONE_BLOCK
            || b == Blocks.COBBLED_DEEPSLATE || b == Blocks.SMOOTH_STONE || b == Blocks.CLAY || b == Blocks.PACKED_ICE
            || b == Blocks.GRASS_BLOCK || b == Blocks.PODZOL || b == Blocks.MYCELIUM || b == Blocks.MUD
            || b == Blocks.ROOTED_DIRT || b == Blocks.MOSS_BLOCK || b == Blocks.SNOW_BLOCK || b == Blocks.BONE_BLOCK
            || b.defaultBlockState().is(net.minecraft.tags.BlockTags.TERRACOTTA)
            || b.defaultBlockState().is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD);
    }
}
