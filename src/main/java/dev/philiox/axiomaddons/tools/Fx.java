package dev.philiox.axiomaddons.tools;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * Shared colours and drawing helpers for the effect, explosion and crystal tools.
 */
public final class Fx {

    private Fx() {
    }

    /** A colour as glass: solid core block, glass, lighter glass, pane and a light source. */
    public record Colour(String key, Block core, Block glass, Block light, Block pane, Block glow) {
    }

    public static final Colour[] COLOURS = {
        new Colour("purple", Blocks.AMETHYST_BLOCK, Blocks.PURPLE_STAINED_GLASS, Blocks.MAGENTA_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.PEARLESCENT_FROGLIGHT),
        new Colour("blue", Blocks.LAPIS_BLOCK, Blocks.BLUE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS_PANE, Blocks.SEA_LANTERN),
        new Colour("cyan", Blocks.DIAMOND_BLOCK, Blocks.CYAN_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS_PANE, Blocks.SEA_LANTERN),
        new Colour("green", Blocks.EMERALD_BLOCK, Blocks.GREEN_STAINED_GLASS, Blocks.LIME_STAINED_GLASS, Blocks.GREEN_STAINED_GLASS_PANE, Blocks.VERDANT_FROGLIGHT),
        new Colour("yellow", Blocks.GOLD_BLOCK, Blocks.YELLOW_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS_PANE, Blocks.GLOWSTONE),
        new Colour("orange", Blocks.OCHRE_FROGLIGHT, Blocks.ORANGE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS_PANE, Blocks.SHROOMLIGHT),
        new Colour("red", Blocks.REDSTONE_BLOCK, Blocks.RED_STAINED_GLASS, Blocks.PINK_STAINED_GLASS, Blocks.RED_STAINED_GLASS_PANE, Blocks.SHROOMLIGHT),
        new Colour("pink", Blocks.PINK_CONCRETE, Blocks.PINK_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.PINK_STAINED_GLASS_PANE, Blocks.PEARLESCENT_FROGLIGHT),
        new Colour("white", Blocks.QUARTZ_BLOCK, Blocks.WHITE_STAINED_GLASS, Blocks.GLASS, Blocks.WHITE_STAINED_GLASS_PANE, Blocks.SEA_LANTERN),
        new Colour("ice", Blocks.PACKED_ICE, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE, Blocks.SEA_LANTERN),
        new Colour("black", Blocks.CRYING_OBSIDIAN, Blocks.BLACK_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS, Blocks.BLACK_STAINED_GLASS_PANE, Blocks.CRYING_OBSIDIAN),
    };

    /** Index of the rainbow choice, right after the real colours. */
    public static final int RAINBOW = COLOURS.length;

    public static String[] colourKeys() {
        String[] keys = new String[COLOURS.length + 1];
        for (int i = 0; i < COLOURS.length; i++) {
            keys[i] = COLOURS[i].key();
        }
        keys[COLOURS.length] = "rainbow";
        return keys;
    }

    private static final int[] RAINBOW_ORDER = {6, 5, 4, 3, 2, 1, 0, 7};

    /** The chosen colour; for rainbow, step picks a colour along the rainbow. */
    public static Colour colour(int index, int step) {
        if (index >= 0 && index < COLOURS.length) {
            return COLOURS[index];
        }
        return COLOURS[RAINBOW_ORDER[Math.floorMod(step, RAINBOW_ORDER.length)]];
    }

    public static BlockState state(Block block) {
        return block.defaultBlockState();
    }

    public static double noise(double x, double y, double z, long seed) {
        return WaveGenerator.noise3(x, y, z, seed);
    }

    /** Fractal noise from -1 to 1 with a few octaves. */
    public static double fbm(double x, double y, double z, long seed, int octaves) {
        double sum = 0;
        double amplitude = 1;
        double total = 0;
        for (int i = 0; i < octaves; i++) {
            sum += noise(x, y, z, seed + i * 7919L) * amplitude;
            total += amplitude;
            x *= 2.03;
            y *= 2.03;
            z *= 2.03;
            amplitude *= 0.5;
        }
        return sum / total;
    }

    public static int hash(int x, int y, int z, long seed) {
        long h = x * 73856093L ^ y * 19349663L ^ z * 83492791L ^ seed * 668265263L;
        h ^= h >>> 29;
        h *= 0x5bd1e9955bd1e995L;
        h ^= h >>> 32;
        return (int) h;
    }

    /** A value from 0 to 1 that only depends on the position. */
    public static double rand(int x, int y, int z, long seed) {
        return (hash(x, y, z, seed) >>> 1) / (double) Integer.MAX_VALUE;
    }

    public interface Plot {
        void at(int x, int y, int z, double t);
    }

    /** Calls plot for every block on the straight line from a to b; t runs from 0 to 1. */
    public static void line(double ax, double ay, double az, double bx, double by, double bz, Plot plot) {
        double length = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        int steps = Math.max(1, (int) Math.ceil(length * 1.5));
        int lastX = Integer.MIN_VALUE;
        int lastY = 0;
        int lastZ = 0;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            int x = (int) Math.floor(ax + (bx - ax) * t);
            int y = (int) Math.floor(ay + (by - ay) * t);
            int z = (int) Math.floor(az + (bz - az) * t);
            if (x != lastX || y != lastY || z != lastZ) {
                plot.at(x, y, z, t);
                lastX = x;
                lastY = y;
                lastZ = z;
            }
        }
    }

    /**
     * A jagged bolt from a to b: the line is split again and again and every middle point is pushed sideways.
     * Each straight piece is handed to plot with its depth (0 for the main bolt).
     */
    public interface BoltPlot {
        void segment(double ax, double ay, double az, double bx, double by, double bz, int depth);
    }

    public static void bolt(double ax, double ay, double az, double bx, double by, double bz, double jitter,
                            int depth, int branchDepth, double branchChance, Random random, BoltPlot plot) {
        double length = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        if (length < 2.5 || depth > 9) {
            plot.segment(ax, ay, az, bx, by, bz, branchDepth);
            return;
        }
        double offset = length * jitter;
        double mx = (ax + bx) / 2 + (random.nextDouble() - 0.5) * offset;
        double my = (ay + by) / 2 + (random.nextDouble() - 0.5) * offset * 0.4;
        double mz = (az + bz) / 2 + (random.nextDouble() - 0.5) * offset;
        bolt(ax, ay, az, mx, my, mz, jitter, depth + 1, branchDepth, branchChance, random, plot);
        bolt(mx, my, mz, bx, by, bz, jitter, depth + 1, branchDepth, branchChance, random, plot);
        if (branchDepth < 3 && depth >= 1 && random.nextDouble() < branchChance) {
            // A branch leaves the middle point, roughly along the bolt but off to the side
            double dx = (bx - ax) * 0.7 + (random.nextDouble() - 0.5) * length;
            double dy = (by - ay) * 0.7 - random.nextDouble() * length * 0.2;
            double dz = (bz - az) * 0.7 + (random.nextDouble() - 0.5) * length;
            bolt(mx, my, mz, mx + dx, my + dy, mz + dz, jitter, depth + 1, branchDepth + 1, branchChance * 0.6, random, plot);
        }
    }

}
