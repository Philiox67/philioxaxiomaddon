package dev.philiox.axiomaddons.tools;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Random;

/**
 * Effects built around a marked object out of glass, panes and fitting blocks: a burning mountain, auras, heat
 * shimmer, mist, magic spirals, frost, corruption, electric arcs, lightning, a tornado, clouds, valley fog and
 * lava flows. The selection marks the object; tornado, cloud and fog use the selection box itself.
 */
public final class EffectGenerator {

    public static final int FIRE = 0;
    public static final int AURA = 1;
    public static final int HEAT = 2;
    public static final int MIST = 3;
    public static final int MAGIC = 4;
    public static final int FROST = 5;
    public static final int CORRUPTION = 6;
    public static final int ELECTRIC = 7;
    public static final int LIGHTNING = 8;
    public static final int TORNADO = 9;
    public static final int CLOUD = 10;
    public static final int FOG = 11;
    public static final int LAVA = 12;
    public static final String[] KEYS = {"fire", "aura", "heat", "mist", "magic", "frost", "corruption", "electric",
        "lightning", "tornado", "cloud", "fog", "lava"};

    /** Which options an effect uses, so the tool only shows those. */
    public static boolean usesColour(int effect) {
        return effect == AURA || effect == MAGIC || effect == ELECTRIC;
    }

    public static boolean usesCount(int effect) {
        return effect == MAGIC || effect == ELECTRIC || effect == LIGHTNING || effect == TORNADO || effect == LAVA;
    }

    public static boolean usesRadius(int effect) {
        return effect == AURA || effect == MIST || effect == FROST || effect == HEAT || effect == ELECTRIC
            || effect == LIGHTNING || effect == LAVA || effect == MAGIC;
    }

    public static boolean usesSurface(int effect) {
        return effect == FIRE || effect == HEAT || effect == FROST || effect == CORRUPTION || effect == LIGHTNING
            || effect == MAGIC;
    }

    public interface Selection {
        boolean contains(int x, int y, int z);
    }

    // ---- Settings ----
    public int effect = FIRE;
    public float intensity = 0.5f;
    public int radius = 6;
    public int height = 16;
    public int colour = 0;
    public int count = 3;
    public boolean surface = true;
    public boolean stormCloud = false;
    public float windX = 0;
    public float windZ = 0;
    public long seed = 1;

    private LiveEditTool.Canvas canvas;
    private int minX;
    private int minY;
    private int minZ;
    private int maxX;
    private int maxY;
    private int maxZ;
    private int sizeX;
    private int sizeY;
    private int sizeZ;
    private BitSet object;
    private Random random;

    public void generate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Selection selection,
                         LiveEditTool.Canvas canvas) {
        this.canvas = canvas;
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
        this.sizeX = maxX - minX + 1;
        this.sizeY = maxY - minY + 1;
        this.sizeZ = maxZ - minZ + 1;
        this.random = new Random(this.seed * 1000003L + this.effect);
        this.object = new BitSet(this.sizeX * this.sizeY * this.sizeZ);
        if (this.effect != TORNADO && this.effect != CLOUD && this.effect != FOG) {
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        if (selection.contains(x, y, z) && canvas.solid(x, y, z)) {
                            this.object.set(this.index(x, y, z));
                        }
                    }
                }
            }
        }
        switch (this.effect) {
            case FIRE -> this.fire();
            case AURA -> this.aura();
            case HEAT -> this.heat();
            case MIST -> this.mist();
            case MAGIC -> this.magic();
            case FROST -> this.frost();
            case CORRUPTION -> this.corruption();
            case ELECTRIC -> this.electric();
            case LIGHTNING -> this.lightning();
            case TORNADO -> this.tornado();
            case CLOUD -> this.cloud();
            case FOG -> this.fog();
            case LAVA -> this.lava();
            default -> {
            }
        }
        this.canvas = null;
    }

    // ---- Object helpers ----

    private int index(int x, int y, int z) {
        return ((x - this.minX) * this.sizeY + (y - this.minY)) * this.sizeZ + (z - this.minZ);
    }

    private boolean obj(int x, int y, int z) {
        if (x < this.minX || y < this.minY || z < this.minZ || x > this.maxX || y > this.maxY || z > this.maxZ) {
            return false;
        }
        return this.object.get(this.index(x, y, z));
    }

    /** Object blocks with free space above them. */
    private List<int[]> tops() {
        List<int[]> list = new ArrayList<>();
        this.eachObject((x, y, z) -> {
            if (this.canvas.free(x, y + 1, z)) {
                list.add(new int[] {x, y, z});
            }
        });
        return list;
    }

    /** Object blocks with free space below them. */
    private List<int[]> bottoms() {
        List<int[]> list = new ArrayList<>();
        this.eachObject((x, y, z) -> {
            if (this.canvas.free(x, y - 1, z)) {
                list.add(new int[] {x, y, z});
            }
        });
        return list;
    }

    /** Object blocks with free space on at least one side: {x, y, z, dx, dy, dz} with the open direction. */
    private List<int[]> surfaces() {
        List<int[]> list = new ArrayList<>();
        this.eachObject((x, y, z) -> {
            for (Direction d : Direction.values()) {
                if (this.canvas.free(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ())) {
                    list.add(new int[] {x, y, z, d.getStepX(), d.getStepY(), d.getStepZ()});
                    break;
                }
            }
        });
        return list;
    }

    private interface Visit {
        void at(int x, int y, int z);
    }

    private void eachObject(Visit visit) {
        for (int i = this.object.nextSetBit(0); i >= 0; i = this.object.nextSetBit(i + 1)) {
            int z = i % this.sizeZ;
            int rest = i / this.sizeZ;
            int y = rest % this.sizeY;
            int x = rest / this.sizeY;
            visit.at(x + this.minX, y + this.minY, z + this.minZ);
        }
    }

    /**
     * Distance in blocks (6 neighbour steps) from the object for every free spot up to margin away. Returns a
     * field over the box grown by margin; 0 means not reached.
     */
    private final class Field {
        final int ox;
        final int oy;
        final int oz;
        final int fx;
        final int fy;
        final int fz;
        final byte[] distance;

        Field(int margin, int extraUp) {
            this.ox = EffectGenerator.this.minX - margin;
            this.oy = EffectGenerator.this.minY - margin;
            this.oz = EffectGenerator.this.minZ - margin;
            this.fx = EffectGenerator.this.sizeX + margin * 2;
            this.fy = EffectGenerator.this.sizeY + margin * 2 + extraUp;
            this.fz = EffectGenerator.this.sizeZ + margin * 2;
            long volume = (long) this.fx * this.fy * this.fz;
            // Large selections are fine, only the Java array size is a hard limit
            this.distance = new byte[(int) Math.min(volume, Integer.MAX_VALUE - 16)];
            if (volume > Integer.MAX_VALUE - 16) {
                return;
            }
            // Ring buffer: the BFS front is much smaller than the volume
            int[] queue = new int[(int) Math.min(volume, 32_000_000L)];
            long head = 0;
            long tail = 0;
            for (int i = EffectGenerator.this.object.nextSetBit(0); i >= 0; i = EffectGenerator.this.object.nextSetBit(i + 1)) {
                int z = i % EffectGenerator.this.sizeZ;
                int rest = i / EffectGenerator.this.sizeZ;
                int y = rest % EffectGenerator.this.sizeY;
                int x = rest / EffectGenerator.this.sizeY;
                int local = this.local(x + margin, y + margin, z + margin);
                this.distance[local] = -1;
                if (tail - head < queue.length) {
                    queue[(int) (tail++ % queue.length)] = local;
                }
            }
            int maxDistance = Math.min(margin + extraUp, 120);
            while (head < tail) {
                int cell = queue[(int) (head++ % queue.length)];
                int z = cell % this.fz;
                int rest = cell / this.fz;
                int y = rest % this.fy;
                int x = rest / this.fy;
                int d = this.distance[cell] == -1 ? 0 : this.distance[cell];
                if (d >= maxDistance) {
                    continue;
                }
                for (Direction dir : Direction.values()) {
                    int nx = x + dir.getStepX();
                    int ny = y + dir.getStepY();
                    int nz = z + dir.getStepZ();
                    if (nx < 0 || ny < 0 || nz < 0 || nx >= this.fx || ny >= this.fy || nz >= this.fz) {
                        continue;
                    }
                    int next = this.local(nx, ny, nz);
                    if (this.distance[next] != 0) {
                        continue;
                    }
                    if (!EffectGenerator.this.canvas.free(nx + this.ox, ny + this.oy, nz + this.oz)) {
                        continue;
                    }
                    this.distance[next] = (byte) (d + 1);
                    if (tail - head < queue.length) {
                        queue[(int) (tail++ % queue.length)] = next;
                    }
                }
            }
        }

        int local(int x, int y, int z) {
            return (x * this.fy + y) * this.fz + z;
        }

        interface Cell {
            void at(int x, int y, int z, int distance);
        }

        void each(Cell cell) {
            if (this.distance.length < (long) this.fx * this.fy * this.fz) {
                return;
            }
            for (int x = 0; x < this.fx; x++) {
                for (int y = 0; y < this.fy; y++) {
                    for (int z = 0; z < this.fz; z++) {
                        byte d = this.distance[this.local(x, y, z)];
                        if (d > 0) {
                            cell.at(x + this.ox, y + this.oy, z + this.oz, d);
                        }
                    }
                }
            }
        }
    }

    private void put(int x, int y, int z, Block block) {
        this.canvas.setIfFree(x, y, z, block.defaultBlockState());
    }

    private void put(int x, int y, int z, BlockState state) {
        this.canvas.setIfFree(x, y, z, state);
    }

    private double rnd() {
        return this.random.nextDouble();
    }

    private static <T> T pick(T[] options, Random random) {
        return options[random.nextInt(options.length)];
    }

    private static final Block[] SMOKE_PANES = {Blocks.GRAY_STAINED_GLASS_PANE, Blocks.LIGHT_GRAY_STAINED_GLASS_PANE,
        Blocks.BLACK_STAINED_GLASS_PANE, Blocks.GRAY_STAINED_GLASS_PANE};
    private static final Block[] SMOKE_GLASS = {Blocks.GRAY_STAINED_GLASS, Blocks.LIGHT_GRAY_STAINED_GLASS, Blocks.BLACK_STAINED_GLASS};
    private static final Block[] CHARRED = {Blocks.BLACKSTONE, Blocks.COAL_BLOCK, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE};

    /** A column of smoke rising and widening, drifting with the wind. */
    private void smoke(double x, int y, double z, int length, double density) {
        double drift = 0;
        for (int k = 0; k < length; k++) {
            double t = k / (double) length;
            double width = 0.6 + k * 0.12;
            drift += 0.03 + this.rnd() * 0.04;
            double cx = x + this.windX * k * 0.6 + Math.sin(k * 0.35 + x) * drift;
            double cz = z + this.windZ * k * 0.6 + Math.cos(k * 0.3 + z) * drift;
            int r = (int) Math.ceil(width);
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz > width * width + 0.5) {
                        continue;
                    }
                    if (this.rnd() < density * (1 - t * 0.8) * 0.55) {
                        int px = (int) Math.round(cx) + dx;
                        int pz = (int) Math.round(cz) + dz;
                        this.put(px, y + k, pz, this.rnd() < 0.2 ? pick(SMOKE_GLASS, this.random) : pick(SMOKE_PANES, this.random));
                    }
                }
            }
        }
    }

    // ---- Effects ----

    private void fire() {
        float amount = this.intensity;
        for (int[] top : this.tops()) {
            int x = top[0];
            int y = top[1];
            int z = top[2];
            double patch = Fx.fbm(x / 7.0, y / 7.0, z / 7.0, this.seed, 3);
            double local = amount * (0.55 + patch * 0.9);
            if (local <= 0.02) {
                continue;
            }
            boolean burning = this.rnd() < local * 0.75;
            if (this.surface && (burning || this.rnd() < local * 0.5)) {
                // Netherrack and magma burn forever, so the fire on them stays
                Block ground = burning ? (this.rnd() < 0.35 ? Blocks.MAGMA_BLOCK : Blocks.NETHERRACK) : pick(CHARRED, this.random);
                this.canvas.set(x, y, z, ground.defaultBlockState());
            }
            if (burning) {
                this.put(x, y + 1, z, Blocks.FIRE);
            }
            if (this.rnd() < local * 0.28) {
                this.flame(x, y + 2, z, 2 + (int) (this.rnd() * this.height * 0.35));
            }
            if (this.rnd() < local * 0.035) {
                this.smoke(x, y + 3 + (int) (this.height * 0.25), z, this.height, 0.8);
            }
            if (this.rnd() < local * 0.05) {
                // Embers flying off
                int ex = x + this.random.nextInt(5) - 2;
                int ez = z + this.random.nextInt(5) - 2;
                this.put(ex, y + 2 + this.random.nextInt(Math.max(1, this.height / 2)), ez,
                    this.rnd() < 0.5 ? Blocks.ORANGE_STAINED_GLASS_PANE : Blocks.RED_STAINED_GLASS_PANE);
            }
        }
    }

    /** A licking flame: yellow at the bottom, orange in the middle, red and thin at the top. */
    private void flame(int x, int y, int z, int length) {
        double phase = this.rnd() * 6;
        for (int k = 0; k < length; k++) {
            double t = k / (double) length;
            int px = x + (int) Math.round(Math.sin(k * 0.8 + phase) * 0.7 * t);
            int pz = z + (int) Math.round(Math.cos(k * 0.7 + phase) * 0.7 * t);
            Block block;
            if (t < 0.3) {
                block = this.rnd() < 0.2 ? Blocks.WHITE_STAINED_GLASS : Blocks.YELLOW_STAINED_GLASS;
            } else if (t < 0.65) {
                block = Blocks.ORANGE_STAINED_GLASS;
            } else {
                block = Blocks.RED_STAINED_GLASS;
            }
            if (t > 0.7) {
                block = t > 0.85 ? Blocks.RED_STAINED_GLASS_PANE : Blocks.ORANGE_STAINED_GLASS_PANE;
            }
            this.put(px, y + k, pz, block);
            if (t < 0.35 && this.rnd() < 0.5) {
                Direction side = Direction.from2DDataValue(this.random.nextInt(4));
                this.put(px + side.getStepX(), y + k, pz + side.getStepZ(), Blocks.ORANGE_STAINED_GLASS);
            }
        }
    }

    private void aura() {
        int r = Math.max(2, this.radius);
        Field field = new Field(r + 1, r);
        double peak = r * 0.55;
        double spread = Math.max(1.2, r * 0.38);
        field.each((x, y, z, d) -> {
            double shell = Math.exp(-Math.pow((d - peak) / spread, 2));
            double wisp = Fx.fbm(x / 5.0, y / 7.0, z / 5.0, this.seed, 3);
            double p = this.intensity * 0.3 * shell * (0.25 + 1.6 * Math.max(0, wisp + 0.25));
            if (Fx.rand(x, y, z, this.seed) >= p) {
                return;
            }
            Fx.Colour c = Fx.colour(this.colour, y / 3 + (int) (wisp * 4));
            double roll = this.rnd();
            if (roll < 0.03) {
                this.put(x, y, z, c.glow());
            } else if (roll < 0.3) {
                this.put(x, y, z, roll < 0.18 ? c.glass() : c.light());
            } else {
                this.put(x, y, z, c.pane());
                if (this.rnd() < 0.12) {
                    // Rising streak
                    int length = 2 + this.random.nextInt(5);
                    for (int k = 1; k <= length; k++) {
                        this.put(x, y + k, z, c.pane());
                    }
                }
            }
        });
    }

    private void heat() {
        int levels = Math.max(3, this.height);
        for (int[] top : this.tops()) {
            int x = top[0];
            int y = top[1];
            int z = top[2];
            if (this.surface) {
                this.dryOut(x, y, z);
            }
            this.shimmerColumn(x, y + 1, z, levels, 1.0);
        }
        // Shimmer over the ground around the object too
        int r = Math.max(1, this.radius);
        Field field = new Field(r, 0);
        field.each((x, y, z, d) -> {
            if (!this.canvas.solid(x, y - 1, z) || this.obj(x, y - 1, z)) {
                return;
            }
            if (this.surface && Fx.rand(x, y, z, this.seed + 5) < 0.6 * (1 - d / (double) (r + 1))) {
                this.dryOut(x, y - 1, z);
            }
            this.shimmerColumn(x, y, z, levels / 2, 1 - d / (double) (r + 1));
        });
    }

    private void dryOut(int x, int y, int z) {
        BlockState state = this.canvas.get(x, y, z);
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)) {
            double n = Fx.noise(x / 4.0, 0, z / 4.0, this.seed + 9);
            this.canvas.set(x, y, z, (n > 0.35 ? Blocks.RED_SAND : n > -0.2 ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT).defaultBlockState());
            BlockState above = this.canvas.get(x, y + 1, z);
            if (!above.isAir() && above.canBeReplaced()) {
                this.canvas.set(x, y + 1, z, (this.rnd() < 0.4 ? Blocks.DEAD_BUSH : Blocks.AIR).defaultBlockState());
            }
        }
    }

    /** Wavy sheets of glass panes that rise from a hot surface, orange near it and clear higher up. */
    private void shimmerColumn(int x, int y, int z, int levels, double strength) {
        for (int k = 0; k < levels; k++) {
            double t = k / (double) levels;
            double wave = Math.sin(x * 0.55 + z * 0.35 + k * 0.9 + Fx.noise(x / 6.0, k / 4.0, z / 6.0, this.seed) * 3.5);
            if (Math.abs(wave) > 0.18) {
                continue;
            }
            if (Fx.rand(x, y + k, z, this.seed + 3) >= this.intensity * 0.55 * (1 - t) * strength) {
                continue;
            }
            Block block = t < 0.25 ? Blocks.ORANGE_STAINED_GLASS_PANE
                : t < 0.5 ? Blocks.YELLOW_STAINED_GLASS_PANE
                : t < 0.75 ? Blocks.WHITE_STAINED_GLASS_PANE : Blocks.GLASS_PANE;
            this.put(x, y + k, z, block);
        }
    }

    private void mist() {
        int r = Math.max(2, this.radius);
        int[] range = this.objectHeightRange();
        Field field = new Field(r, 0);
        field.each((x, y, z, d) -> {
            double t = Math.clamp((y - range[0]) / (double) Math.max(1, range[1] - range[0]), 0, 1);
            double wisp = Fx.fbm(x / 6.0, y / 4.0, z / 6.0, this.seed, 3);
            double p = this.intensity * 0.4 * (1 - d / (double) (r + 1)) * (1 - 0.75 * t) * (0.3 + 1.4 * Math.max(0, wisp + 0.2));
            if (Fx.rand(x, y, z, this.seed) >= p) {
                return;
            }
            double roll = this.rnd();
            this.put(x, y, z, roll < 0.15 ? Blocks.WHITE_STAINED_GLASS
                : roll < 0.6 ? Blocks.WHITE_STAINED_GLASS_PANE : Blocks.LIGHT_GRAY_STAINED_GLASS_PANE);
        });
    }

    /** Lowest and highest y of the object. */
    private int[] objectHeightRange() {
        int[] range = {Integer.MAX_VALUE, Integer.MIN_VALUE};
        this.eachObject((x, y, z) -> {
            range[0] = Math.min(range[0], y);
            range[1] = Math.max(range[1], y);
        });
        if (range[0] == Integer.MAX_VALUE) {
            range[0] = this.minY;
            range[1] = this.maxY;
        }
        return range;
    }

    /** Middle of the object seen from above, its reach from the middle and its height range. */
    private double[] objectCentre() {
        double[] sum = new double[3];
        this.eachObject((x, y, z) -> {
            sum[0] += x;
            sum[1] += z;
            sum[2]++;
        });
        if (sum[2] == 0) {
            return new double[] {(this.minX + this.maxX) / 2.0, (this.minZ + this.maxZ) / 2.0, Math.max(this.sizeX, this.sizeZ) / 2.0};
        }
        double cx = sum[0] / sum[2];
        double cz = sum[1] / sum[2];
        double[] reach = {0};
        this.eachObject((x, y, z) -> reach[0] = Math.max(reach[0], Math.hypot(x - cx, z - cz)));
        return new double[] {cx, cz, reach[0]};
    }

    private void magic() {
        double[] centre = this.objectCentre();
        int[] range = this.objectHeightRange();
        double cx = centre[0] + 0.5;
        double cz = centre[1] + 0.5;
        double ring = centre[2] + 1.5 + this.radius * 0.3;
        int bottom = range[0];
        int top = range[1] + this.height;
        int spirals = Math.max(1, this.count);
        double twist = 0.22;

        // Spirals winding up around the object
        for (int i = 0; i < spirals; i++) {
            double start = Math.PI * 2 * i / spirals + this.rnd() * 0.3;
            for (double y = bottom; y <= top; y += 0.25) {
                double angle = start + (y - bottom) * twist;
                double t = (y - bottom) / Math.max(1, top - bottom);
                double r = ring * (1 - t * 0.55) + Math.sin(y * 0.3) * 0.6;
                int px = (int) Math.floor(cx + Math.cos(angle) * r);
                int pz = (int) Math.floor(cz + Math.sin(angle) * r);
                int py = (int) Math.floor(y);
                Fx.Colour c = Fx.colour(this.colour, py / 2 + i);
                if (Fx.rand(px, py, pz, this.seed) < 0.06) {
                    this.put(px, py, pz, c.glow());
                } else {
                    this.put(px, py, pz, c.glass());
                }
                if (this.rnd() < 0.12 * this.intensity * 2) {
                    // Sparks thrown off the spiral
                    double sa = angle + (this.rnd() - 0.5) * 0.6;
                    double sr = r + 1 + this.rnd() * 2.5;
                    this.put((int) Math.floor(cx + Math.cos(sa) * sr), py + this.random.nextInt(3) - 1,
                        (int) Math.floor(cz + Math.sin(sa) * sr), c.pane());
                }
            }
        }

        // Energy beam from the top straight up
        int beamBase = range[1] + 1;
        int beamTop = beamBase + this.height * 2;
        int bx = (int) Math.floor(cx);
        int bz = (int) Math.floor(cz);
        while (beamBase < beamTop && !this.canvas.free(bx, beamBase, bz)) {
            beamBase++;
        }
        for (int y = beamBase; y <= beamTop; y++) {
            Fx.Colour c = Fx.colour(this.colour, y / 3);
            this.put(bx, y, bz, (y - beamBase) % 4 == 0 ? c.glow() : c.light());
            double t = (y - beamBase) / (double) Math.max(1, beamTop - beamBase);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (this.rnd() < 0.55 * (1 - t)) {
                    this.put(bx + side.getStepX(), y, bz + side.getStepZ(), c.pane());
                }
            }
        }

        // Rune circle on the ground around the object
        double circle = ring + 3;
        int steps = (int) (circle * Math.PI * 2 * 2);
        for (int i = 0; i < steps; i++) {
            double angle = Math.PI * 2 * i / steps;
            int px = (int) Math.floor(cx + Math.cos(angle) * circle);
            int pz = (int) Math.floor(cz + Math.sin(angle) * circle);
            int ground = this.groundBelow(px, bottom + 2, pz, 24);
            if (ground == Integer.MIN_VALUE) {
                continue;
            }
            Fx.Colour c = Fx.colour(this.colour, i * 8 / Math.max(1, steps));
            boolean rune = i % Math.max(1, steps / 8) == 0;
            if (this.surface) {
                this.canvas.set(px, ground, pz, (rune ? c.glow() : c.core()).defaultBlockState());
            } else {
                this.put(px, ground + 1, pz, rune ? c.glow() : c.pane());
            }
        }

        // Floating orbs
        for (int i = 0; i < spirals * 2; i++) {
            double angle = this.rnd() * Math.PI * 2;
            double r = ring + 2 + this.rnd() * 3;
            int ox = (int) Math.floor(cx + Math.cos(angle) * r);
            int oz = (int) Math.floor(cz + Math.sin(angle) * r);
            int oy = bottom + this.random.nextInt(Math.max(1, top - bottom));
            Fx.Colour c = Fx.colour(this.colour, i);
            this.put(ox, oy, oz, c.glow());
            for (Direction d : Direction.values()) {
                this.put(ox + d.getStepX(), oy + d.getStepY(), oz + d.getStepZ(), c.glass());
            }
        }
    }

    /** Highest solid block at or below startY in this column, within depth blocks. */
    private int groundBelow(int x, int startY, int z, int depth) {
        for (int y = startY; y > startY - depth; y--) {
            if (this.canvas.solid(x, y, z) && this.canvas.free(x, y + 1, z)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private void frost() {
        for (int[] s : this.surfaces()) {
            int x = s[0];
            int y = s[1];
            int z = s[2];
            if (this.surface && s[4] != 1) {
                double n = Fx.fbm(x / 5.0, y / 5.0, z / 5.0, this.seed, 2);
                if (n > 0.5 - this.intensity * 0.6) {
                    this.canvas.set(x, y, z, (n > 0.45 ? Blocks.BLUE_ICE : n > 0.2 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK).defaultBlockState());
                }
            }
        }
        for (int[] top : this.tops()) {
            int layers = 1 + (int) (this.rnd() * 3 * this.intensity + this.intensity);
            this.put(top[0], top[1] + 1, top[2], Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.clamp(layers, 1, 8)));
            if (this.rnd() < this.intensity * 0.02) {
                this.iceSpike(top[0], top[1] + 1, top[2], 3 + (int) (this.rnd() * this.height * 0.6));
            }
        }
        for (int[] bottom : this.bottoms()) {
            if (this.rnd() >= this.intensity * 0.3) {
                continue;
            }
            // Icicle: ice at the root, thinner light blue panes towards the tip
            int length = 1 + (int) (this.rnd() * this.rnd() * this.height * 0.5);
            for (int k = 1; k <= length; k++) {
                double t = k / (double) length;
                Block block = t < 0.5 ? Blocks.ICE : t < 0.8 ? Blocks.LIGHT_BLUE_STAINED_GLASS_PANE : Blocks.WHITE_STAINED_GLASS_PANE;
                if (!this.canvas.free(bottom[0], bottom[1] - k, bottom[2])) {
                    break;
                }
                this.put(bottom[0], bottom[1] - k, bottom[2], block);
            }
        }
        int r = Math.max(1, this.radius / 2);
        Field field = new Field(r, 0);
        field.each((x, y, z, d) -> {
            if (Fx.rand(x, y, z, this.seed + 1) < this.intensity * 0.06 * (1 - d / (double) (r + 1))) {
                this.put(x, y, z, this.rnd() < 0.5 ? Blocks.WHITE_STAINED_GLASS_PANE : Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
            }
        });
    }

    private void iceSpike(int x, int y, int z, int height) {
        for (int k = 0; k < height; k++) {
            double t = k / (double) height;
            this.put(x, y + k, z, t > 0.85 ? Blocks.LIGHT_BLUE_STAINED_GLASS_PANE : Blocks.PACKED_ICE);
            if (height > 6 && t < 0.4) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    if (this.rnd() < 0.6 - t) {
                        this.put(x + side.getStepX(), y + k, z + side.getStepZ(), Blocks.PACKED_ICE);
                    }
                }
            }
        }
    }

    private void corruption() {
        for (int[] s : this.surfaces()) {
            int x = s[0];
            int y = s[1];
            int z = s[2];
            double n = Fx.fbm(x / 6.0, y / 6.0, z / 6.0, this.seed, 3);
            if (this.surface && n > 0.45 - this.intensity * 0.9) {
                Block block = n > 0.5 && this.rnd() < 0.15 ? Blocks.CRYING_OBSIDIAN : Blocks.SCULK;
                this.canvas.set(x, y, z, block.defaultBlockState());
            }
        }
        for (int[] top : this.tops()) {
            double roll = this.rnd();
            if (roll < this.intensity * 0.015) {
                Block feature = pick(new Block[] {Blocks.SCULK_SHRIEKER, Blocks.SCULK_SENSOR, Blocks.SCULK_CATALYST}, this.random);
                this.put(top[0], top[1] + 1, top[2], feature);
            } else if (roll < this.intensity * 0.08) {
                int length = 1 + this.random.nextInt(Math.max(1, this.height / 3));
                this.vine(top[0], top[1] + 1, top[2], length, 1, Blocks.TWISTING_VINES_PLANT, Blocks.TWISTING_VINES);
            }
            if (this.rnd() < this.intensity * 0.06) {
                // Dark motes rising
                int k = 2 + this.random.nextInt(Math.max(1, this.height));
                Block mote = pick(new Block[] {Blocks.BLACK_STAINED_GLASS_PANE, Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.CYAN_STAINED_GLASS_PANE}, this.random);
                this.put(top[0] + this.random.nextInt(3) - 1, top[1] + k, top[2] + this.random.nextInt(3) - 1, mote);
            }
        }
        for (int[] bottom : this.bottoms()) {
            if (this.rnd() < this.intensity * 0.12) {
                int length = 1 + this.random.nextInt(Math.max(1, this.height / 2));
                this.vine(bottom[0], bottom[1] - 1, bottom[2], length, -1, Blocks.WEEPING_VINES_PLANT, Blocks.WEEPING_VINES);
            }
        }
    }

    private void vine(int x, int y, int z, int length, int step, Block body, Block tip) {
        int placed = 0;
        for (int k = 0; k < length; k++) {
            if (!this.canvas.free(x, y + k * step, z)) {
                break;
            }
            placed++;
        }
        for (int k = 0; k < placed; k++) {
            this.put(x, y + k * step, z, k == placed - 1 ? tip : body);
        }
    }

    private void electric() {
        List<int[]> surfaces = this.surfaces();
        if (surfaces.isEmpty()) {
            return;
        }
        int arcs = Math.max(1, this.count) * 2;
        for (int i = 0; i < arcs; i++) {
            int[] a = surfaces.get(this.random.nextInt(surfaces.size()));
            double ax = a[0] + 0.5 + a[3] * 1.2;
            double ay = a[1] + 0.5 + a[4] * 1.2;
            double az = a[2] + 0.5 + a[5] * 1.2;
            double bx;
            double by;
            double bz;
            if (i % 3 == 2) {
                // Arc jumping to the ground nearby
                double angle = this.rnd() * Math.PI * 2;
                double reach = 2 + this.rnd() * Math.max(2, this.radius);
                bx = ax + Math.cos(angle) * reach;
                bz = az + Math.sin(angle) * reach;
                int ground = this.groundBelow((int) Math.floor(bx), (int) ay, (int) Math.floor(bz), 48);
                by = ground == Integer.MIN_VALUE ? ay - reach : ground + 1;
            } else {
                // Another surface spot within reach, so the arc hugs the object
                double maxLength = this.radius * 2.5 + 6;
                int[] b = null;
                for (int tries = 0; tries < 60 && b == null; tries++) {
                    int[] candidate = surfaces.get(this.random.nextInt(surfaces.size()));
                    double l = Math.sqrt(Math.pow(candidate[0] - a[0], 2) + Math.pow(candidate[1] - a[1], 2) + Math.pow(candidate[2] - a[2], 2));
                    if (l >= 3 && l <= maxLength) {
                        b = candidate;
                    }
                }
                if (b == null) {
                    continue;
                }
                bx = b[0] + 0.5 + b[3] * 1.2;
                by = b[1] + 0.5 + b[4] * 1.2;
                bz = b[2] + 0.5 + b[5] * 1.2;
            }
            int step = i;
            Fx.bolt(ax, ay, az, bx, by, bz, 0.55, 0, 0, 0.35 + this.intensity * 0.3, this.random,
                (x1, y1, z1, x2, y2, z2, depth) -> Fx.line(x1, y1, z1, x2, y2, z2, (x, y, z, t) -> {
                    Fx.Colour c = Fx.colour(this.colour, step);
                    this.put(x, y, z, depth == 0 ? (Fx.rand(x, y, z, this.seed) < 0.15 ? c.glow() : c.light()) : c.pane());
                }));
        }
    }

    private void lightning() {
        List<int[]> starts = this.bottoms();
        int bolts = Math.max(1, this.count);
        int reach = Math.max(8, this.height * 3);
        for (int i = 0; i < bolts; i++) {
            double sx;
            double sy;
            double sz;
            if (starts.isEmpty()) {
                sx = this.minX + this.rnd() * this.sizeX;
                sy = this.maxY;
                sz = this.minZ + this.rnd() * this.sizeZ;
            } else {
                int[] s = starts.get(this.random.nextInt(starts.size()));
                sx = s[0] + 0.5;
                sy = s[1] - 0.5;
                sz = s[2] + 0.5;
            }
            double angle = this.rnd() * Math.PI * 2;
            double off = this.rnd() * Math.max(1, this.radius);
            double ex = sx + Math.cos(angle) * off;
            double ez = sz + Math.sin(angle) * off;
            int ground = this.groundBelow((int) Math.floor(ex), (int) Math.floor(sy) - 1, (int) Math.floor(ez), reach);
            double ey = ground == Integer.MIN_VALUE ? sy - reach : ground + 0.5;
            Fx.bolt(sx, sy, sz, ex, ey, ez, 0.42, 0, 0, 0.55, this.random,
                (x1, y1, z1, x2, y2, z2, depth) -> Fx.line(x1, y1, z1, x2, y2, z2, (x, y, z, t) -> {
                    if (depth == 0) {
                        this.put(x, y, z, Blocks.WHITE_STAINED_GLASS);
                        for (Direction side : Direction.Plane.HORIZONTAL) {
                            if (Fx.rand(x + side.getStepX(), y, z + side.getStepZ(), this.seed) < 0.3) {
                                this.put(x + side.getStepX(), y, z + side.getStepZ(), Blocks.YELLOW_STAINED_GLASS);
                            }
                        }
                    } else {
                        this.put(x, y, z, depth == 1 ? Blocks.YELLOW_STAINED_GLASS : Blocks.YELLOW_STAINED_GLASS_PANE);
                    }
                }));
            if (ground != Integer.MIN_VALUE) {
                this.scorch((int) Math.floor(ex), ground, (int) Math.floor(ez), 2 + this.random.nextInt(3));
            }
        }
    }

    /** Burnt ground around an impact, with a few flames and glass where the sand melted. */
    private void scorch(int cx, int cy, int cz, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r + 0.3 || this.rnd() > 1.1 - d / (r + 1)) {
                    continue;
                }
                int ground = this.groundBelow(cx + dx, cy + 2, cz + dz, 5);
                if (ground == Integer.MIN_VALUE) {
                    continue;
                }
                if (this.surface) {
                    BlockState state = this.canvas.get(cx + dx, ground, cz + dz);
                    Block burnt = state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) ? Blocks.TINTED_GLASS
                        : d < 1 ? Blocks.MAGMA_BLOCK : pick(CHARRED, this.random);
                    this.canvas.set(cx + dx, ground, cz + dz, burnt.defaultBlockState());
                }
                if (this.rnd() < 0.3) {
                    this.put(cx + dx, ground + 1, cz + dz, Blocks.FIRE);
                }
            }
        }
        this.smoke(cx + 0.5, cy + 2, cz + 0.5, 6 + this.height / 3, 0.6);
    }

    private void tornado() {
        double cx = (this.minX + this.maxX + 1) / 2.0;
        double cz = (this.minZ + this.maxZ + 1) / 2.0;
        double top = Math.min(this.sizeX, this.sizeZ) / 2.0;
        double bottomRadius = Math.max(1.2, top * 0.12);
        int base = this.minY;
        int h = Math.max(4, this.sizeY);
        double phase = this.rnd() * 6;
        for (int y = base; y < base + h; y++) {
            double t = (y - base) / (double) h;
            double r = bottomRadius + (top - bottomRadius) * Math.pow(t, 1.6);
            double sway = Math.sin(t * 3 + phase) * top * 0.18 * t;
            double ox = cx + sway;
            double oz = cz + Math.cos(t * 2.3 + phase) * top * 0.12 * t;
            int steps = (int) Math.max(8, r * Math.PI * 2 * 1.4);
            for (int i = 0; i < steps; i++) {
                double angle = Math.PI * 2 * i / steps;
                double bands = Math.sin(angle * 3 + y * 0.35 + phase);
                double p = this.intensity * (0.3 + 0.55 * Math.max(0, bands));
                if (this.rnd() >= p) {
                    continue;
                }
                double rr = r + (this.rnd() - 0.5) * 1.6;
                int px = (int) Math.floor(ox + Math.cos(angle) * rr);
                int pz = (int) Math.floor(oz + Math.sin(angle) * rr);
                double roll = this.rnd();
                Block block = roll < 0.12 ? Blocks.GRAY_STAINED_GLASS
                    : roll < 0.2 ? Blocks.LIGHT_GRAY_STAINED_GLASS
                    : roll < 0.6 ? Blocks.LIGHT_GRAY_STAINED_GLASS_PANE
                    : roll < 0.9 ? Blocks.GRAY_STAINED_GLASS_PANE : Blocks.WHITE_STAINED_GLASS_PANE;
                this.put(px, y, pz, block);
            }
        }
        // Debris flying around the funnel, more near the ground
        Block[] debris = {Blocks.DIRT, Blocks.COBBLESTONE, Blocks.OAK_PLANKS, Blocks.OAK_LEAVES, Blocks.GRAVEL,
            Blocks.OAK_FENCE, Blocks.HAY_BLOCK, Blocks.OAK_LOG, Blocks.SPRUCE_PLANKS, Blocks.COARSE_DIRT};
        int pieces = Math.max(1, this.count) * 20;
        for (int i = 0; i < pieces; i++) {
            double t = Math.pow(this.rnd(), 1.8);
            double r = (bottomRadius + (top - bottomRadius) * Math.pow(t, 1.6)) * (1.15 + this.rnd() * 0.6);
            double angle = this.rnd() * Math.PI * 2;
            int y = base + (int) (t * h);
            double sway = Math.sin(t * 3 + phase) * top * 0.18 * t;
            Block block = pick(debris, this.random);
            BlockState state = block.defaultBlockState();
            if (block == Blocks.OAK_LEAVES) {
                state = state.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
            } else if (block == Blocks.OAK_LOG) {
                state = state.setValue(RotatedPillarBlock.AXIS, pick(Direction.Axis.values(), this.random));
            }
            this.put((int) Math.floor(cx + sway + Math.cos(angle) * r), y, (int) Math.floor(cz + Math.sin(angle) * r), state);
        }
        // Dust whirled up at the base
        for (int y = base; y < base + 4; y++) {
            double dustRadius = top * (0.45 + (y - base) * 0.12);
            for (int dx = (int) -dustRadius; dx <= dustRadius; dx++) {
                for (int dz = (int) -dustRadius; dz <= dustRadius; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz) / dustRadius;
                    if (d > 1 || this.rnd() > this.intensity * 0.35 * (1 - d) * (1 - (y - base) * 0.2)) {
                        continue;
                    }
                    Block block = this.rnd() < 0.5 ? Blocks.BROWN_STAINED_GLASS_PANE : Blocks.LIGHT_GRAY_STAINED_GLASS_PANE;
                    this.put((int) Math.floor(cx) + dx, y, (int) Math.floor(cz) + dz, block);
                }
            }
        }
    }

    private void cloud() {
        double cx = (this.minX + this.maxX + 1) / 2.0;
        double cy = (this.minY + this.maxY + 1) / 2.0;
        double cz = (this.minZ + this.maxZ + 1) / 2.0;
        double rx = this.sizeX / 2.0;
        double ry = this.sizeY / 2.0;
        double rz = this.sizeZ / 2.0;
        Block[] layers = this.stormCloud
            ? new Block[] {Blocks.GRAY_WOOL, Blocks.LIGHT_GRAY_WOOL, Blocks.LIGHT_GRAY_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS_PANE}
            : new Block[] {Blocks.WHITE_WOOL, Blocks.SNOW_BLOCK, Blocks.WHITE_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS_PANE};
        double scale = Math.max(4, Math.min(rx, rz) / 2.5);
        for (int x = this.minX; x <= this.maxX; x++) {
            for (int y = this.minY; y <= this.maxY; y++) {
                for (int z = this.minZ; z <= this.maxZ; z++) {
                    double nx = (x + 0.5 - cx) / rx;
                    double ny = (y + 0.5 - cy) / ry;
                    double nz = (z + 0.5 - cz) / rz;
                    double t = (ny + 1) / 2;
                    double widen = 1;
                    if (this.stormCloud) {
                        // Anvil: narrow tower that spreads out at the top
                        widen = t > 0.75 ? 1.0 : 0.55 + t * 0.4;
                    }
                    double shape = 1 - Math.sqrt((nx * nx + nz * nz) / (widen * widen) + ny * ny * (this.stormCloud ? 0.3 : 1));
                    // Flat bottom, puffy top
                    if (t < 0.18) {
                        shape -= (0.18 - t) * 4;
                    }
                    double puff = Fx.fbm(x / scale, y / scale, z / scale, this.seed, 4);
                    double f = shape + puff * 0.45 + (this.intensity - 0.5) * 0.3;
                    if (f <= 0) {
                        continue;
                    }
                    Block block;
                    if (f > 0.38) {
                        block = layers[0];
                    } else if (f > 0.2) {
                        block = layers[1];
                    } else if (f > 0.07) {
                        block = layers[2];
                    } else {
                        if (Fx.rand(x, y, z, this.seed) > 0.5) {
                            continue;
                        }
                        block = layers[3];
                    }
                    this.put(x, y, z, block);
                }
            }
        }
    }

    private void fog() {
        int[] ground = new int[this.sizeX * this.sizeZ];
        int lowest = Integer.MAX_VALUE;
        for (int x = 0; x < this.sizeX; x++) {
            for (int z = 0; z < this.sizeZ; z++) {
                int g = this.minY - 1;
                for (int y = this.maxY; y >= this.minY; y--) {
                    if (this.canvas.solid(this.minX + x, y, this.minZ + z)) {
                        g = y;
                        break;
                    }
                }
                ground[x * this.sizeZ + z] = g;
                lowest = Math.min(lowest, g);
            }
        }
        int fogTop = lowest + Math.max(2, this.height);
        for (int x = 0; x < this.sizeX; x++) {
            for (int z = 0; z < this.sizeZ; z++) {
                int g = ground[x * this.sizeZ + z];
                for (int y = g + 1; y <= Math.min(fogTop, this.maxY); y++) {
                    int wx = this.minX + x;
                    int wz = this.minZ + z;
                    double t = (y - lowest) / (double) Math.max(1, fogTop - lowest);
                    double wisp = Fx.fbm(wx / 9.0, y / 3.0, wz / 9.0, this.seed, 3);
                    double p = this.intensity * 0.45 * Math.pow(1 - t, 0.7) * (0.35 + 1.3 * Math.max(0, wisp + 0.25));
                    if (Fx.rand(wx, y, wz, this.seed) >= p) {
                        continue;
                    }
                    double roll = this.rnd();
                    this.put(wx, y, wz, roll < 0.12 ? Blocks.WHITE_STAINED_GLASS
                        : roll < 0.65 ? Blocks.WHITE_STAINED_GLASS_PANE : Blocks.LIGHT_GRAY_STAINED_GLASS_PANE);
                }
            }
        }
    }

    // ---- Lava ----

    private static final Block[] LAVA_EDGE = {Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.OBSIDIAN, Blocks.BASALT};

    private void lava() {
        List<int[]> tops = this.tops();
        if (tops.isEmpty()) {
            return;
        }
        tops.sort((a, b) -> Integer.compare(b[1], a[1]));
        int flows = Math.max(1, this.count);
        for (int i = 0; i < flows; i++) {
            int[] source = tops.get(Math.min(tops.size() - 1, this.random.nextInt(Math.max(1, Math.min(tops.size(), 6 + i * 4)))));
            this.flow(source[0], source[2], this.rnd() * Math.PI * 2, Math.max(8, this.height * 4), true);
        }
    }

    /** Surface height of a column: the highest solid block from a little above y downwards. */
    private int surfaceAt(int x, int fromY, int z) {
        for (int y = fromY + 4; y > fromY - 40; y--) {
            if (this.canvas.solid(x, y, z) && !this.canvas.solid(x, y + 1, z)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private void flow(int startX, int startZ, double heading, int length, boolean mayBranch) {
        double x = startX + 0.5;
        double z = startZ + 0.5;
        int y = this.surfaceAt(startX, this.maxY, startZ);
        if (y == Integer.MIN_VALUE) {
            return;
        }
        double width = Math.max(1, this.radius / 3.0);
        int flat = 0;
        for (int step = 0; step < length; step++) {
            double w = width * (0.8 + 0.4 * Fx.noise(step / 6.0, 0, 0, this.seed + 17)) * (1 + step / (double) length * 0.5);
            this.paintLava((int) Math.floor(x), y, (int) Math.floor(z), w);
            // Steepest way down, with a bit of momentum and noise
            double best = Double.MAX_VALUE;
            double bestHeading = heading;
            int bestY = y;
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * 2 * i / 16;
                int nx = (int) Math.floor(x + Math.cos(a) * 1.5);
                int nz = (int) Math.floor(z + Math.sin(a) * 1.5);
                int ny = this.surfaceAt(nx, y, nz);
                if (ny == Integer.MIN_VALUE) {
                    continue;
                }
                double turn = Math.abs(Math.atan2(Math.sin(a - heading), Math.cos(a - heading)));
                double score = ny + turn * 0.5 + this.rnd() * 0.9;
                if (score < best) {
                    best = score;
                    bestHeading = a;
                    bestY = ny;
                }
            }
            flat = bestY >= y ? flat + 1 : 0;
            if (flat > 6) {
                // Pools where it runs out
                this.paintLava((int) Math.floor(x), y, (int) Math.floor(z), w * 1.8);
                return;
            }
            heading = bestHeading;
            x += Math.cos(heading);
            z += Math.sin(heading);
            y = bestY;
            if (mayBranch && step > 6 && this.rnd() < 0.03) {
                this.flow((int) Math.floor(x), (int) Math.floor(z), heading + (this.rnd() < 0.5 ? 0.9 : -0.9), (length - step) / 2, false);
            }
        }
    }

    private void paintLava(int cx, int cy, int cz, double w) {
        int r = (int) Math.ceil(w);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / Math.max(0.5, w);
                if (d > 1.05) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                int y = this.surfaceAt(x, cy, z);
                if (y == Integer.MIN_VALUE) {
                    continue;
                }
                BlockState current = this.canvas.get(x, y, z);
                if (current.is(Blocks.LAVA) || !this.canvas.get(x, y + 1, z).getFluidState().isEmpty()) {
                    continue;
                }
                Block block;
                if (d < 0.4) {
                    block = Fx.rand(x, y, z, this.seed) < 0.55 ? Blocks.LAVA : Blocks.MAGMA_BLOCK;
                } else if (d < 0.7) {
                    block = Fx.rand(x, y, z, this.seed + 1) < 0.6 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE;
                } else {
                    if (current.is(Blocks.MAGMA_BLOCK)) {
                        continue;
                    }
                    block = LAVA_EDGE[Math.floorMod(Fx.hash(x, y, z, this.seed), LAVA_EDGE.length)];
                }
                BlockState state = block.defaultBlockState();
                if (block == Blocks.BASALT) {
                    state = state.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
                }
                this.canvas.set(x, y, z, state);
                // Burnt plants on top
                BlockState above = this.canvas.get(x, y + 1, z);
                if (!above.isAir() && above.canBeReplaced() && above.getFluidState().isEmpty()) {
                    this.canvas.set(x, y + 1, z, (d > 0.7 && this.rnd() < 0.3 ? Blocks.FIRE : Blocks.AIR).defaultBlockState());
                }
                if (d < 0.4 && this.rnd() < this.intensity * 0.012) {
                    this.smoke(x + 0.5, y + 2, z + 0.5, 6 + this.height / 2, 0.7);
                }
            }
        }
    }

}
