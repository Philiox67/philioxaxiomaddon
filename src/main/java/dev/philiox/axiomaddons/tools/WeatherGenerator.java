package dev.philiox.axiomaddons.tools;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import java.util.Random;

/**
 * Builds frozen weather around a marked object: rain or snowfall below it, a snow cover on top and snow that
 * spills over the edges and falls down. It only decides where which kind of particle goes; the tool turns the
 * kinds into glass, glass panes and snow.
 */
public final class WeatherGenerator {

    public static final int BELOW_NONE = 0;
    public static final int BELOW_RAIN = 1;
    public static final int BELOW_SNOW = 2;

    /** What goes at a position. Panes stay unconnected, so a pane is a thin upright streak. */
    public enum Particle {
        RAIN_PANE, RAIN_BLOCK, SPLASH,
        FLAKE_PANE, FLAKE_BLOCK,
        SNOW_PANE, SNOW_GLASS, SNOW_CHUNK, CORNICE,
        SNOW_LAYER
    }

    public interface World {
        /** True for a block of the marked object. */
        boolean object(int x, int y, int z);

        /** True if the position is free, so a particle may go there. */
        boolean air(int x, int y, int z);
    }

    public interface Sink {
        /** layers is only used for SNOW_LAYER (1 to 8). */
        void place(int x, int y, int z, Particle particle, int layers);
    }

    // ---- Settings ----
    public int below = BELOW_RAIN;
    public int fallDistance = 24;
    public float density = 0.35f;
    public int dropLength = 3;
    public float windX = 0;
    public float windZ = 0;
    public boolean thinOut = true;
    public boolean splashes = true;
    public float dropHeads = 0.25f;

    public boolean snowCover = true;
    public int coverThickness = 3;
    public boolean edgeSnow = true;
    public float edgeAmount = 0.6f;
    public int edgeLength = 12;
    public boolean cornices = true;
    public boolean snowPiles = true;

    public long seed = 1;

    private World world;
    private Sink sink;
    private final LongOpenHashSet used = new LongOpenHashSet();

    /** Runs over the box min..max (inclusive), which holds the object. */
    public void generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, World world, Sink sink) {
        this.world = world;
        this.sink = sink;
        this.used.clear();
        int sizeX = maxX - minX + 1;
        int sizeZ = maxZ - minZ + 1;
        int[] top = new int[sizeX * sizeZ];
        int[] bottom = new int[sizeX * sizeZ];
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                int lowest = Integer.MIN_VALUE;
                int highest = Integer.MIN_VALUE;
                for (int y = minY; y <= maxY; y++) {
                    if (world.object(minX + x, y, minZ + z)) {
                        if (lowest == Integer.MIN_VALUE) {
                            lowest = y;
                        }
                        highest = y;
                    }
                }
                bottom[x * sizeZ + z] = lowest;
                top[x * sizeZ + z] = highest;
            }
        }

        // Snow on top first, so the falling snow does not fill the spots of the cover
        if (this.snowCover) {
            Random random = new Random(this.seed * 31 + 1);
            for (int x = 0; x < sizeX; x++) {
                for (int z = 0; z < sizeZ; z++) {
                    int t = top[x * sizeZ + z];
                    if (t == Integer.MIN_VALUE) {
                        continue;
                    }
                    int drop = maxDrop(top, x, z, sizeX, sizeZ);
                    int layers = this.coverThickness + random.nextInt(3) - 1 - (drop >= 3 ? 1 : 0);
                    this.put(minX + x, t + 1, minZ + z, Particle.SNOW_LAYER, Math.clamp(layers, 1, 8));
                }
            }
        }

        if (this.edgeSnow) {
            Random random = new Random(this.seed * 31 + 2);
            for (int x = 0; x < sizeX; x++) {
                for (int z = 0; z < sizeZ; z++) {
                    int t = top[x * sizeZ + z];
                    if (t == Integer.MIN_VALUE) {
                        continue;
                    }
                    for (int[] d : DIRECTIONS) {
                        int nx = x + d[0];
                        int nz = z + d[1];
                        int neighbour = nx < 0 || nz < 0 || nx >= sizeX || nz >= sizeZ ? Integer.MIN_VALUE : top[nx * sizeZ + nz];
                        if (neighbour != Integer.MIN_VALUE && t - neighbour < 3) {
                            continue;
                        }
                        if (random.nextFloat() < this.edgeAmount) {
                            this.spill(minX + x, t, minZ + z, d[0], d[1], random);
                        }
                    }
                }
            }
        }

        if (this.below != BELOW_NONE) {
            Random random = new Random(this.seed * 31 + 3);
            for (int x = 0; x < sizeX; x++) {
                for (int z = 0; z < sizeZ; z++) {
                    int b = bottom[x * sizeZ + z];
                    if (b == Integer.MIN_VALUE) {
                        continue;
                    }
                    if (this.below == BELOW_RAIN) {
                        if (random.nextFloat() < this.density) {
                            this.rain(minX + x, b - 1 - random.nextInt(3), minZ + z, random);
                        }
                    } else {
                        this.snowfall(minX + x, b - 1, minZ + z, random);
                    }
                }
            }
        }
        this.world = null;
        this.sink = null;
    }

    private static final int[][] DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private static int maxDrop(int[] top, int x, int z, int sizeX, int sizeZ) {
        int t = top[x * sizeZ + z];
        int drop = 0;
        for (int[] d : DIRECTIONS) {
            int nx = x + d[0];
            int nz = z + d[1];
            int neighbour = nx < 0 || nz < 0 || nx >= sizeX || nz >= sizeZ ? Integer.MIN_VALUE : top[nx * sizeZ + nz];
            drop = Math.max(drop, neighbour == Integer.MIN_VALUE ? 99 : t - neighbour);
        }
        return drop;
    }

    /** A dashed streak of rain falling from the underside, drifting with the wind. */
    private void rain(int x, int startY, int z, Random random) {
        int length = Math.max(1, this.dropLength);
        int k = 0;
        int distance = Math.max(1, this.fallDistance);
        while (k < distance) {
            int segment = Math.max(1, length + random.nextInt(3) - 1);
            int gap = 1 + random.nextInt(length + 2);
            boolean skip = this.thinOut && random.nextFloat() < (float) k / distance * 0.8f;
            for (int i = 0; i < segment && k < distance; i++, k++) {
                int px = x + Math.round(this.windX * k);
                int pz = z + Math.round(this.windZ * k);
                int py = startY - k;
                if (!this.world.air(px, py, pz) || this.used.contains(key(px, py, pz))) {
                    if (!this.world.air(px, py, pz)) {
                        this.splash(px, py + 1, pz, random);
                        return;
                    }
                    continue;
                }
                if (!skip) {
                    boolean head = i == segment - 1 && random.nextFloat() < this.dropHeads;
                    this.put(px, py, pz, head ? Particle.RAIN_BLOCK : Particle.RAIN_PANE, 0);
                }
            }
            // Check the gap too, so a streak still splashes where it lands
            for (int i = 0; i < gap && k < distance; i++, k++) {
                int px = x + Math.round(this.windX * k);
                int pz = z + Math.round(this.windZ * k);
                int py = startY - k;
                if (!this.world.air(px, py, pz)) {
                    this.splash(px, py + 1, pz, random);
                    return;
                }
            }
        }
    }

    private void splash(int x, int y, int z, Random random) {
        if (!this.splashes || random.nextFloat() > 0.6f) {
            return;
        }
        this.put(x, y, z, Particle.SPLASH, 0);
        for (int[] d : DIRECTIONS) {
            if (random.nextFloat() < 0.35f) {
                this.put(x + d[0], y, z + d[1], Particle.SPLASH, 0);
            }
        }
    }

    /** Single flakes scattered below the object, more near it and fewer further down. */
    private void snowfall(int x, int startY, int z, Random random) {
        int distance = Math.max(1, this.fallDistance);
        for (int k = 0; k < distance; k++) {
            float chance = this.density * 0.22f;
            if (this.thinOut) {
                chance *= 1 - (float) k / distance * 0.75f;
            }
            if (random.nextFloat() >= chance) {
                continue;
            }
            int px = x + Math.round(this.windX * k + (random.nextFloat() - 0.5f) * 1.6f);
            int pz = z + Math.round(this.windZ * k + (random.nextFloat() - 0.5f) * 1.6f);
            int py = startY - k;
            this.put(px, py, pz, random.nextFloat() < 0.3f ? Particle.FLAKE_BLOCK : Particle.FLAKE_PANE, 0);
        }
    }

    /** Snow that slides over an edge: a cornice at the lip, then a curtain that falls and spreads out. */
    private void spill(int x, int top, int z, int dx, int dz, Random random) {
        int sx = x + dx;
        int sz = z + dz;
        if (this.cornices && random.nextFloat() < 0.55f) {
            this.put(sx, top, sz, Particle.CORNICE, 0);
            if (random.nextFloat() < 0.4f) {
                this.put(sx, top - 1, sz, Particle.SNOW_CHUNK, 0);
            }
        }
        int length = Math.max(2, this.edgeLength);
        float out = 1;
        float side = 0;
        for (int k = 1; k <= length; k++) {
            out += 0.08f + random.nextFloat() * 0.12f;
            side += (random.nextFloat() - 0.5f) * 0.6f;
            int px = x + Math.round(dx * out + dz * side);
            int pz = z + Math.round(dz * out + dx * side);
            int py = top - k;
            if (!this.world.air(px, py, pz)) {
                if (this.world.object(px, py, pz)) {
                    // Slid against the object itself, push further out
                    out += 1;
                    continue;
                }
                if (this.snowPiles) {
                    this.pile(px, py + 1, pz, Math.max(1, (length - k) / 3 + 1), random);
                }
                return;
            }
            float fade = 1 - (float) k / (length + 1);
            if (random.nextFloat() > 0.35f + fade * 0.6f) {
                continue;
            }
            Particle particle;
            float roll = random.nextFloat();
            if (k <= 2) {
                particle = roll < 0.5f ? Particle.SNOW_CHUNK : Particle.SNOW_GLASS;
            } else if (roll < 0.35f * fade + 0.1f) {
                particle = Particle.SNOW_GLASS;
            } else {
                particle = Particle.SNOW_PANE;
            }
            this.put(px, py, pz, particle, 0);
            // Loose bits beside the curtain
            if (random.nextFloat() < 0.25f * fade) {
                int bx = px + (random.nextBoolean() ? dz : -dz);
                int bz = pz + (random.nextBoolean() ? dx : -dx);
                this.put(bx, py - random.nextInt(2), bz, Particle.SNOW_PANE, 0);
            }
        }
    }

    /** A small heap of snow layers where falling snow lands. */
    private void pile(int x, int y, int z, int height, Random random) {
        int h = Math.clamp(height + 1, 1, 8);
        this.put(x, y, z, Particle.SNOW_LAYER, h);
        for (int[] d : DIRECTIONS) {
            if (random.nextFloat() < 0.8f) {
                this.put(x + d[0], y, z + d[1], Particle.SNOW_LAYER, Math.max(1, h - 1 - random.nextInt(2)));
            }
        }
    }

    private void put(int x, int y, int z, Particle particle, int layers) {
        if (!this.world.air(x, y, z)) {
            return;
        }
        long key = key(x, y, z);
        if (!this.used.add(key)) {
            return;
        }
        this.sink.place(x, y, z, particle, layers);
    }

    private static long key(int x, int y, int z) {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | (y & 0xFFF);
    }

}
