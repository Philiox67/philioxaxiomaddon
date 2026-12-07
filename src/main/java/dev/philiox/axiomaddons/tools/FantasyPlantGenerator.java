package dev.philiox.axiomaddons.tools;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Random;

/**
 * Giant mushrooms and fantasy plants: bell, umbrella, tiered and glowing mushrooms, alien flowers, bulb plants,
 * jellyfish trees, spiral trees, tentacle plants and giant ferns. One plant or a whole field.
 */
public final class FantasyPlantGenerator {

    public static final String[] TYPE_KEYS = {"bell", "umbrella", "tiered", "glow", "alien_flower", "bulbs", "jelly", "spiral", "tentacles", "fern", "mixed"};
    public static final int BELL = 0;
    public static final int UMBRELLA = 1;
    public static final int TIERED = 2;
    public static final int GLOW = 3;
    public static final int ALIEN_FLOWER = 4;
    public static final int BULBS = 5;
    public static final int JELLY = 6;
    public static final int SPIRAL = 7;
    public static final int TENTACLES = 8;
    public static final int FERN = 9;
    public static final int MIXED = 10;

    /** -1 natural colours, otherwise an {@link Fx} colour index. */
    public int colour = -1;
    public int type = BELL;
    public int height = 14;
    public float glow = 0.5f;
    public int count = 1;
    public int spread = 12;
    public long seed = 1;

    private LiveEditTool.Canvas canvas;
    private Random random;

    public void generate(LiveEditTool.Canvas canvas, int ax, int ay, int az) {
        this.canvas = canvas;
        this.random = new Random(this.seed * 4421L + this.type * 17L);
        for (int i = 0; i < Math.max(1, this.count); i++) {
            int x = ax;
            int z = az;
            if (i > 0) {
                double a = this.random.nextDouble() * Math.PI * 2;
                double d = Math.sqrt(this.random.nextDouble()) * this.spread;
                x = ax + (int) Math.round(Math.cos(a) * d);
                z = az + (int) Math.round(Math.sin(a) * d);
            }
            int y = this.ground(x, ay, z);
            int type = this.type == MIXED ? this.random.nextInt(MIXED) : this.type;
            int h = Math.max(4, (int) Math.round(this.height * (i == 0 ? 1 : 0.55 + this.random.nextDouble() * 0.6)));
            this.plant(type, x, y, z, h);
        }
    }

    private int ground(int x, int y, int z) {
        for (int k = y + 10; k > y - 20; k--) {
            if (this.canvas.solid(x, k, z)) {
                return k;
            }
        }
        return y;
    }

    // Colours

    private Fx.Colour col(int step) {
        return Fx.colour(Math.max(0, this.colour), step);
    }

    private boolean natural() {
        return this.colour < 0;
    }

    private BlockState glowBlock() {
        return (this.natural() ? Blocks.SHROOMLIGHT : this.col(0).glow()).defaultBlockState();
    }

    private void set(int x, int y, int z, Block block) {
        this.set(x, y, z, block.defaultBlockState());
    }

    private void set(int x, int y, int z, BlockState state) {
        if (state.hasProperty(BlockStateProperties.PERSISTENT)) {
            state = state.setValue(BlockStateProperties.PERSISTENT, true);
        }
        this.canvas.set(x, y, z, state);
    }

    private void setIfFree(int x, int y, int z, BlockState state) {
        if (this.canvas.free(x, y, z)) {
            this.set(x, y, z, state);
        }
    }

    /** Thick line, used for stems and stalks. */
    private void tube(double ax, double ay, double az, double bx, double by, double bz, double ra, double rb, Block block) {
        double length = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        int steps = Math.max(1, (int) Math.ceil(length * 2));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double cx = ax + (bx - ax) * t;
            double cy = ay + (by - ay) * t;
            double cz = az + (bz - az) * t;
            double r = ra + (rb - ra) * t;
            int ri = (int) Math.ceil(r);
            for (int dx = -ri; dx <= ri; dx++) {
                for (int dy = -ri; dy <= ri; dy++) {
                    for (int dz = -ri; dz <= ri; dz++) {
                        if (dx * dx + dy * dy + dz * dz <= r * r + 0.3) {
                            this.set((int) Math.floor(cx) + dx, (int) Math.floor(cy) + dy, (int) Math.floor(cz) + dz, block);
                        }
                    }
                }
            }
        }
    }

    private void plant(int type, int x, int y, int z, int h) {
        switch (type) {
            case UMBRELLA -> this.umbrella(x, y, z, h);
            case TIERED -> this.tiered(x, y, z, h);
            case GLOW -> this.glowShroom(x, y, z, h);
            case ALIEN_FLOWER -> this.alienFlower(x, y, z, h);
            case BULBS -> this.bulbs(x, y, z, h);
            case JELLY -> this.jelly(x, y, z, h);
            case SPIRAL -> this.spiral(x, y, z, h);
            case TENTACLES -> this.tentacles(x, y, z, h);
            case FERN -> this.fern(x, y, z, h);
            default -> this.bell(x, y, z, h);
        }
    }

    /** Curved stem from the ground to the top; returns the top position. */
    private double[] stem(int x, int y, int z, int h, double radius, Block block) {
        double a = this.random.nextDouble() * Math.PI * 2;
        double lean = this.random.nextDouble() * h * 0.15;
        double px = x + 0.5;
        double py = y + 1;
        double pz = z + 0.5;
        int steps = Math.max(2, h / 3);
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            double nx = x + 0.5 + Math.cos(a) * lean * t * t;
            double ny = y + 1 + h * t;
            double nz = z + 0.5 + Math.sin(a) * lean * t * t;
            this.tube(px, py, pz, nx, ny, nz, radius * (1.25 - t * 0.35), radius * (1.25 - t * 0.35), block);
            px = nx;
            py = ny;
            pz = nz;
        }
        // Roots spreading at the base
        for (int i = 0; i < 4; i++) {
            double ra = this.random.nextDouble() * Math.PI * 2;
            this.tube(x + 0.5, y + 1, z + 0.5, x + 0.5 + Math.cos(ra) * (radius + 2), y, z + 0.5 + Math.sin(ra) * (radius + 2), radius * 0.6, 0.3, block);
        }
        return new double[] {px, py, pz};
    }

    private Block stemBlock() {
        return this.natural() ? Blocks.MUSHROOM_STEM : Blocks.WHITE_CONCRETE;
    }

    private Block capBlock(int step) {
        return this.natural() ? Blocks.RED_MUSHROOM_BLOCK : this.col(step).core();
    }

    private void bell(int x, int y, int z, int h) {
        double[] top = this.stem(x, y, z, h, Math.max(1, h / 10.0), this.stemBlock());
        double r = h * 0.42;
        double capH = h * 0.5;
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) {
            for (int dz = -ri; dz <= ri; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / r;
                if (d > 1) {
                    continue;
                }
                // Bell profile: high in the middle, the rim hangs down
                double outer = capH * Math.sqrt(1 - d * d) - capH * 0.35;
                double inner = outer - 1.6;
                for (int dy = (int) Math.floor(inner); dy <= outer; dy++) {
                    int bx = (int) Math.floor(top[0]) + dx;
                    int by = (int) Math.floor(top[1]) + dy;
                    int bz = (int) Math.floor(top[2]) + dz;
                    boolean spot = this.natural() && Fx.rand(bx, by, bz, this.seed) < 0.12 && dy > outer - 1;
                    this.set(bx, by, bz, spot ? Blocks.WHITE_CONCRETE : this.capBlock(0));
                }
                // Glowing gills under the rim
                if (d > 0.55 && Fx.rand(dx, 3, dz, this.seed) < this.glow * 0.5) {
                    this.setIfFree((int) Math.floor(top[0]) + dx, (int) Math.floor(top[1] + inner) - 1, (int) Math.floor(top[2]) + dz, this.glowBlock());
                }
            }
        }
    }

    private void cap(double cx, double cy, double cz, double r, double thickness, Block block, Block spots) {
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) {
            for (int dz = -ri; dz <= ri; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / r;
                if (d > 1) {
                    continue;
                }
                double dome = thickness * (1 - d * d);
                int bx = (int) Math.floor(cx) + dx;
                int bz = (int) Math.floor(cz) + dz;
                int base = (int) Math.floor(cy - (d > 0.85 ? 1 : 0));
                for (int dy = 0; dy <= dome; dy++) {
                    boolean spot = spots != null && Fx.rand(bx, base + dy, bz, this.seed + 1) < 0.1;
                    this.set(bx, base + dy, bz, spot ? spots : block);
                }
                if (d < 0.9 && Fx.rand(bx, 1, bz, this.seed + 2) < this.glow * 0.15) {
                    this.setIfFree(bx, base - 1, bz, this.glowBlock());
                }
            }
        }
    }

    private void umbrella(int x, int y, int z, int h) {
        double[] top = this.stem(x, y, z, h, Math.max(1, h / 9.0), this.stemBlock());
        Block cap = this.natural() ? Blocks.RED_MUSHROOM_BLOCK : this.col(0).core();
        this.cap(top[0], top[1], top[2], h * 0.6, Math.max(2, h * 0.18), cap, this.natural() ? Blocks.WHITE_CONCRETE : this.col(2).light());
    }

    private void tiered(int x, int y, int z, int h) {
        double[] top = this.stem(x, y, z, h, Math.max(1, h / 11.0), this.stemBlock());
        int tiers = 3 + h / 12;
        for (int i = 0; i < tiers; i++) {
            double t = (i + 1) / (double) tiers;
            double cy = y + 1 + h * (0.35 + 0.65 * t);
            double r = h * 0.45 * (1.15 - t * 0.7);
            Block cap = this.natural() ? (i % 2 == 0 ? Blocks.BROWN_MUSHROOM_BLOCK : Blocks.MUSHROOM_STEM) : this.col(i).core();
            this.cap(top[0], cy, top[2], r, Math.max(1, r * 0.25), cap, null);
        }
    }

    private void glowShroom(int x, int y, int z, int h) {
        double[] top = this.stem(x, y, z, h, Math.max(1, h / 10.0), this.natural() ? Blocks.WARPED_STEM : Blocks.WHITE_CONCRETE);
        Block cap = this.natural() ? Blocks.WARPED_WART_BLOCK : this.col(0).core();
        this.cap(top[0], top[1], top[2], h * 0.5, Math.max(2, h * 0.22), cap, this.natural() ? Blocks.SEA_LANTERN : this.col(0).glow());
        // Glowing threads hanging down
        int threads = 6 + h / 3;
        for (int i = 0; i < threads; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double d = h * 0.45 * Math.sqrt(this.random.nextDouble());
            int tx = (int) Math.floor(top[0] + Math.cos(a) * d);
            int tz = (int) Math.floor(top[2] + Math.sin(a) * d);
            int len = 1 + this.random.nextInt(Math.max(2, h / 3));
            for (int k = 1; k <= len; k++) {
                this.setIfFree(tx, (int) Math.floor(top[1]) - k, tz, (k == len && this.random.nextDouble() < this.glow
                    ? (this.natural() ? Blocks.SEA_LANTERN : this.col(1).glow())
                    : this.natural() ? Blocks.TWISTING_VINES_PLANT : this.col(1).pane()).defaultBlockState());
            }
        }
    }

    private void alienFlower(int x, int y, int z, int h) {
        double[] top = this.stem(x, y, z, h, Math.max(1, h / 14.0), this.natural() ? Blocks.GREEN_CONCRETE : this.col(3).core());
        // Leaves along the stem
        for (int i = 0; i < 3; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double ly = y + 2 + h * (0.2 + i * 0.2);
            this.tube(x + 0.5, ly, z + 0.5, x + 0.5 + Math.cos(a) * h * 0.3, ly + h * 0.12, z + 0.5 + Math.sin(a) * h * 0.3, 1, 0.3,
                this.natural() ? Blocks.LIME_CONCRETE : this.col(3).glass());
        }
        // Petals: tilted discs around the centre
        int petals = 5 + this.random.nextInt(3);
        double pr = h * 0.35;
        Block petal = this.natural() ? Blocks.MAGENTA_STAINED_GLASS : this.col(0).glass();
        Block petalEdge = this.natural() ? Blocks.PINK_STAINED_GLASS : this.col(0).light();
        for (int p = 0; p < petals; p++) {
            double a = Math.PI * 2 * p / petals;
            for (double l = 1; l <= pr; l += 0.5) {
                double w = Math.sin(l / pr * Math.PI) * pr * 0.35;
                double lift = l * l / pr * 0.5;
                for (double s = -w; s <= w; s += 0.5) {
                    double px = top[0] + Math.cos(a) * l - Math.sin(a) * s;
                    double pz = top[2] + Math.sin(a) * l + Math.cos(a) * s;
                    this.set((int) Math.floor(px), (int) Math.floor(top[1] + lift), (int) Math.floor(pz), Math.abs(s) > w - 0.8 ? petalEdge : petal);
                }
            }
        }
        // Glowing pistil
        this.tube(top[0], top[1], top[2], top[0], top[1] + Math.max(2, h * 0.15), top[2], 1.2, 0.6, this.natural() ? Blocks.YELLOW_CONCRETE : this.col(4).core());
        this.set((int) Math.floor(top[0]), (int) Math.floor(top[1] + Math.max(2, h * 0.15)) + 1, (int) Math.floor(top[2]), this.glowBlock());
    }

    private void bulbs(int x, int y, int z, int h) {
        int stalks = 3 + this.random.nextInt(4);
        Block stalk = this.natural() ? Blocks.MOSS_BLOCK : this.col(3).core();
        for (int i = 0; i < stalks; i++) {
            double a = Math.PI * 2 * i / stalks + this.random.nextDouble() * 0.5;
            double sh = h * (0.6 + this.random.nextDouble() * 0.4);
            double out = h * 0.3;
            double px = x + 0.5;
            double py = y + 1;
            double pz = z + 0.5;
            int steps = 8;
            for (int k = 1; k <= steps; k++) {
                double t = k / (double) steps;
                double nx = x + 0.5 + Math.cos(a) * out * Math.sin(t * Math.PI * 0.75);
                double ny = y + 1 + sh * t;
                double nz = z + 0.5 + Math.sin(a) * out * Math.sin(t * Math.PI * 0.75);
                this.tube(px, py, pz, nx, ny, nz, 0.7, 0.5, stalk);
                px = nx;
                py = ny;
                pz = nz;
            }
            double br = Math.max(1.5, h * 0.12);
            int bri = (int) Math.ceil(br);
            for (int dx = -bri; dx <= bri; dx++) {
                for (int dy = -bri; dy <= bri + 1; dy++) {
                    for (int dz = -bri; dz <= bri; dz++) {
                        double d = Math.sqrt(dx * dx + (dy * 0.8) * (dy * 0.8) + dz * dz);
                        if (d <= br) {
                            Block block = d < br - 1.2 && this.random.nextDouble() < this.glow + 0.2
                                ? (this.natural() ? Blocks.OCHRE_FROGLIGHT : this.col(i).glow())
                                : (this.natural() ? Blocks.ORANGE_STAINED_GLASS : this.col(i).glass());
                            this.set((int) Math.floor(px) + dx, (int) Math.floor(py) + dy + bri, (int) Math.floor(pz) + dz, block);
                        }
                    }
                }
            }
        }
    }

    private void jelly(int x, int y, int z, int h) {
        double[] top = this.stem(x, y, z, h, Math.max(1, h / 16.0), this.natural() ? Blocks.CRIMSON_STEM : Blocks.WHITE_CONCRETE);
        double r = h * 0.45;
        Block glass = this.natural() ? Blocks.MAGENTA_STAINED_GLASS : this.col(0).glass();
        Block light = this.natural() ? Blocks.PINK_STAINED_GLASS : this.col(0).light();
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) {
            for (int dz = -ri; dz <= ri; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / r;
                if (d > 1) {
                    continue;
                }
                double dome = r * 0.6 * Math.sqrt(1 - d * d);
                int bx = (int) Math.floor(top[0]) + dx;
                int bz = (int) Math.floor(top[2]) + dz;
                int by = (int) Math.floor(top[1]);
                for (int dy = (int) Math.max(0, dome - 1.5); dy <= dome; dy++) {
                    this.set(bx, by + dy, bz, dy >= dome - 0.6 ? light : glass);
                }
                if (d < 0.5 && Fx.rand(bx, 2, bz, this.seed) < this.glow * 0.3) {
                    this.set(bx, by + (int) (dome / 2), bz, this.glowBlock());
                }
                // Tendrils from the rim
                if (d > 0.75 && Fx.rand(bx, 9, bz, this.seed) < 0.35) {
                    int len = 2 + (int) (Fx.rand(bx, 8, bz, this.seed) * h * 0.6);
                    for (int k = 1; k <= len; k++) {
                        int sway = (int) Math.round(Math.sin(k * 0.5 + bx) * 0.8);
                        this.setIfFree(bx + sway, by - k, bz, (k == len && this.glow > 0.2 ? this.glowBlock()
                            : (this.natural() ? Blocks.PINK_STAINED_GLASS_PANE : this.col(0).pane()).defaultBlockState()));
                    }
                }
            }
        }
    }

    private void spiral(int x, int y, int z, int h) {
        Block wood = this.natural() ? Blocks.PALE_OAK_WOOD : this.col(0).core();
        double radius = Math.max(1.5, h * 0.12);
        double px = x + 0.5 + radius;
        double py = y + 1;
        double pz = z + 0.5;
        int steps = h * 2;
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            double a = t * Math.PI * 4;
            double rr = radius * (1 - t * 0.6);
            double nx = x + 0.5 + Math.cos(a) * rr;
            double ny = y + 1 + h * t;
            double nz = z + 0.5 + Math.sin(a) * rr;
            this.tube(px, py, pz, nx, ny, nz, Math.max(0.6, 1.4 - t), Math.max(0.6, 1.4 - t), wood);
            px = nx;
            py = ny;
            pz = nz;
        }
        // Puffball crowns
        int puffs = 3 + h / 8;
        Block leaf = this.natural() ? Blocks.FLOWERING_AZALEA_LEAVES : this.col(1).glass();
        for (int i = 0; i < puffs; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double d = this.random.nextDouble() * h * 0.25;
            double cy = py - this.random.nextDouble() * h * 0.25;
            double pr = Math.max(2, h * 0.14 + this.random.nextDouble() * 2);
            this.blob(px + Math.cos(a) * d, cy, pz + Math.sin(a) * d, pr, leaf);
        }
        this.set((int) Math.floor(px), (int) Math.floor(py) + 1, (int) Math.floor(pz), this.glowBlock());
    }

    private void blob(double cx, double cy, double cz, double r, Block block) {
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) {
            for (int dy = -ri; dy <= ri; dy++) {
                for (int dz = -ri; dz <= ri; dz++) {
                    double d = dx * dx + dy * dy + dz * dz;
                    int bx = (int) Math.floor(cx) + dx;
                    int by = (int) Math.floor(cy) + dy;
                    int bz = (int) Math.floor(cz) + dz;
                    if (d <= r * r * (0.85 + Fx.rand(bx, by, bz, this.seed) * 0.3)) {
                        if (this.canvas.free(bx, by, bz)) {
                            this.set(bx, by, bz, block);
                        }
                    }
                }
            }
        }
    }

    private void tentacles(int x, int y, int z, int h) {
        int arms = 4 + this.random.nextInt(4);
        Block body = this.natural() ? Blocks.PURPLE_CONCRETE : this.col(0).core();
        Block tip = this.natural() ? Blocks.MAGENTA_CONCRETE : this.col(2).core();
        for (int i = 0; i < arms; i++) {
            double a = Math.PI * 2 * i / arms + this.random.nextDouble() * 0.4;
            double armH = h * (0.6 + this.random.nextDouble() * 0.4);
            double curl = 2 + this.random.nextDouble() * 2;
            double px = x + 0.5;
            double py = y + 1;
            double pz = z + 0.5;
            int steps = (int) (armH * 1.5);
            for (int k = 1; k <= steps; k++) {
                double t = k / (double) steps;
                double out = h * 0.25 * Math.sin(t * Math.PI * 0.8) + (t > 0.7 ? Math.sin((t - 0.7) * curl * Math.PI) * h * 0.12 : 0);
                double nx = x + 0.5 + Math.cos(a) * out;
                double ny = y + 1 + armH * t - (t > 0.8 ? (t - 0.8) * armH * 0.6 : 0);
                double nz = z + 0.5 + Math.sin(a) * out;
                double r = Math.max(0.4, 1.6 * (1 - t));
                this.tube(px, py, pz, nx, ny, nz, r, r, t > 0.75 ? tip : body);
                if (k % 4 == 0 && this.random.nextDouble() < this.glow) {
                    this.setIfFree((int) Math.floor(nx) + 1, (int) Math.floor(ny), (int) Math.floor(nz),
                        (this.natural() ? Blocks.PEARLESCENT_FROGLIGHT : this.col(1).glow()).defaultBlockState());
                }
                px = nx;
                py = ny;
                pz = nz;
            }
        }
    }

    private void fern(int x, int y, int z, int h) {
        int fronds = 6 + this.random.nextInt(4);
        Block leaf = this.natural() ? Blocks.JUNGLE_LEAVES : this.col(3).glass();
        Block rib = this.natural() ? Blocks.GREEN_CONCRETE : this.col(3).core();
        this.tube(x + 0.5, y + 1, z + 0.5, x + 0.5, y + 1 + h * 0.15, z + 0.5, 1.5, 1.0, rib);
        for (int f = 0; f < fronds; f++) {
            double a = Math.PI * 2 * f / fronds + this.random.nextDouble() * 0.3;
            double length = h * (0.8 + this.random.nextDouble() * 0.4);
            for (double l = 0; l <= length; l += 0.5) {
                double t = l / length;
                double out = l * 0.75;
                double up = h * 0.15 + Math.sin(t * Math.PI * 0.9) * h * 0.55 - t * t * h * 0.2;
                double cx = x + 0.5 + Math.cos(a) * out;
                double cz = z + 0.5 + Math.sin(a) * out;
                double cy = y + 1 + up;
                this.set((int) Math.floor(cx), (int) Math.floor(cy), (int) Math.floor(cz), rib);
                double w = Math.sin(t * Math.PI) * h * 0.18;
                for (double s = 0.5; s <= w; s += 0.5) {
                    for (int side : new int[] {-1, 1}) {
                        double lx = cx - Math.sin(a) * s * side;
                        double lz = cz + Math.cos(a) * s * side;
                        this.setIfFree((int) Math.floor(lx), (int) Math.floor(cy - s * 0.3), (int) Math.floor(lz), leaf.defaultBlockState());
                    }
                }
            }
        }
        // Curled fiddleheads in the middle
        this.set(x, y + 1 + (int) (h * 0.15) + 1, z, this.glow > 0.3 ? this.glowBlock() : Blocks.MOSS_BLOCK.defaultBlockState());
    }
}
