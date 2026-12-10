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

    public static final String[] TYPE_KEYS = {"bell", "umbrella", "tiered", "glow", "alien_flower", "bulbs", "jelly", "spiral", "tentacles", "fern", "mixed",
        "fly_agaric", "porcini", "chanterelle", "morel", "puffball", "inkcap", "bracket", "cluster", "parasol"};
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
    public static final int FLY_AGARIC = 11;
    public static final int PORCINI = 12;
    public static final int CHANTERELLE = 13;
    public static final int MOREL = 14;
    public static final int PUFFBALL = 15;
    public static final int INKCAP = 16;
    public static final int BRACKET = 17;
    public static final int CLUSTER = 18;
    public static final int PARASOL = 19;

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
            int type = this.type;
            if (type == MIXED) {
                type = this.random.nextInt(TYPE_KEYS.length - 1);
                type = type >= MIXED ? type + 1 : type;
            }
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
            case FLY_AGARIC -> this.flyAgaric(x, y, z, h);
            case PORCINI -> this.porcini(x, y, z, h);
            case CHANTERELLE -> this.chanterelle(x, y, z, h);
            case MOREL -> this.morel(x, y, z, h);
            case PUFFBALL -> this.puffball(x, y, z, h);
            case INKCAP -> this.inkcap(x, y, z, h);
            case BRACKET -> this.bracket(x, y, z, h);
            case CLUSTER -> this.cluster(x, y, z, h);
            case PARASOL -> this.parasol(x, y, z, h);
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

    // ---- More mushrooms ----

    private interface Voxel {
        Block at(double dx, double dy, double dz);
    }

    /** Fills a box around a centre with whatever the voxel function returns. */
    private void fill(double cx, double cy, double cz, int r, int down, int up, Voxel voxel) {
        int bx = (int) Math.floor(cx);
        int by = (int) Math.floor(cy);
        int bz = (int) Math.floor(cz);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -down; dy <= up; dy++) {
                    Block block = voxel.at(dx + bx + 0.5 - cx, dy + by + 0.5 - cy, dz + bz + 0.5 - cz);
                    if (block != null) {
                        this.set(bx + dx, by + dy, bz + dz, block);
                    }
                }
            }
        }
    }

    private Block pick(Block natural, int step, boolean light) {
        return this.natural() ? natural : light ? this.col(step).light() : this.col(step).core();
    }

    /** Red cap with white spots, white stem with a skirt. */
    private void flyAgaric(int x, int y, int z, int h) {
        double stemR = Math.max(1, h / 9.0);
        double[] top = this.stem(x, y, z, h, stemR, this.pick(Blocks.MUSHROOM_STEM, 2, true));
        // Skirt hanging from the upper stem
        double skirtY = y + 1 + h * 0.72;
        this.fill(top[0], skirtY, top[2], (int) Math.ceil(stemR * 2.2), 2, 0, (dx, dy, dz) -> {
            double r = Math.sqrt(dx * dx + dz * dz);
            return r > stemR && r <= stemR * 1.6 - dy * 0.3 && dy <= 0 ? this.pick(Blocks.WHITE_WOOL, 2, true) : null;
        });
        double r = h * 0.48;
        double capH = h * 0.38;
        this.fill(top[0], top[1] - capH * 0.25, top[2], (int) Math.ceil(r), 1, (int) Math.ceil(capH), (dx, dy, dz) -> {
            double d = Math.sqrt(dx * dx + dz * dz) / r;
            if (d > 1 || dy < 0) {
                return null;
            }
            double outer = capH * Math.pow(1 - d * d, 0.6);
            if (dy > outer || dy < outer - 2.2) {
                return dy < 1 && d < 0.95 ? this.pick(Blocks.MUSHROOM_STEM, 2, true) : null;
            }
            boolean spot = Fx.noise((top[0] + dx) / 2.2, (top[1] + dy) / 2.2, (top[2] + dz) / 2.2, this.seed + 70) > 0.45;
            return spot ? this.pick(Blocks.WHITE_WOOL, 2, true) : this.pick(Blocks.RED_MUSHROOM_BLOCK, 0, false);
        });
    }

    /** Fat bulging stem and a thick brown bun of a cap. */
    private void porcini(int x, int y, int z, int h) {
        double r = h * 0.42;
        double stemH = h * 0.72;
        Block stem = this.pick(Blocks.SMOOTH_SANDSTONE, 2, true);
        this.fill(x + 0.5, y + 1, z + 0.5, (int) Math.ceil(h * 0.3), 0, (int) Math.ceil(stemH), (dx, dy, dz) -> {
            double t = dy / stemH;
            double radius = h * (0.17 + 0.12 * Math.sin(Math.min(1, t * 1.6 + 0.2) * Math.PI) * (1 - t * 0.5));
            return Math.sqrt(dx * dx + dz * dz) <= radius ? stem : null;
        });
        double capH = h * 0.36;
        double capY = y + 1 + stemH - capH * 0.3;
        this.fill(x + 0.5, capY, z + 0.5, (int) Math.ceil(r), 0, (int) Math.ceil(capH), (dx, dy, dz) -> {
            double d = Math.sqrt(dx * dx + dz * dz) / r;
            if (d > 1) {
                return null;
            }
            double outer = capH * Math.pow(1 - Math.pow(d, 2.5), 0.5);
            if (dy > outer) {
                return null;
            }
            return dy < 1.2 ? this.pick(Blocks.YELLOW_TERRACOTTA, 1, true) : this.pick(Blocks.BROWN_TERRACOTTA, 0, false);
        });
    }

    /** An orange funnel with a wavy rim and ridges running down. */
    private void chanterelle(int x, int y, int z, int h) {
        double maxR = h * 0.5;
        this.fill(x + 0.5, y + 1, z + 0.5, (int) Math.ceil(maxR * 1.15), 0, h, (dx, dy, dz) -> {
            double t = dy / (double) h;
            double angle = Math.atan2(dz, dx);
            double radius = 0.9 + Math.pow(t, 1.7) * maxR * (1 + 0.14 * Math.sin(angle * 5 + this.seed));
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > radius) {
                return null;
            }
            // Hollow on top like a funnel
            double dip = Math.max(0, 1 - d / radius) * h * 0.25;
            if (dy > h - dip) {
                return null;
            }
            boolean ridge = Math.sin(angle * 14) > 0.5 && d > radius - 1.3;
            return ridge ? this.pick(Blocks.ORANGE_TERRACOTTA, 1, false) : this.pick(Blocks.ORANGE_CONCRETE, 0, false);
        });
    }

    /** A pale stem and a pointed honeycomb cap with dark pits. */
    private void morel(int x, int y, int z, int h) {
        double stemH = h * 0.35;
        double stemR = Math.max(1, h * 0.12);
        Block stem = this.pick(Blocks.SMOOTH_SANDSTONE, 2, true);
        this.tube(x + 0.5, y + 1, z + 0.5, x + 0.5, y + 1 + stemH, z + 0.5, stemR * 1.2, stemR, stem);
        double capH = h - stemH;
        double capR = h * 0.24;
        this.fill(x + 0.5, y + 1 + stemH - 1, z + 0.5, (int) Math.ceil(capR) + 1, 0, (int) Math.ceil(capH) + 1, (dx, dy, dz) -> {
            double t = dy / capH;
            if (t > 1) {
                return null;
            }
            double radius = capR * Math.pow(Math.sin(Math.min(1, t * 0.85 + 0.15) * Math.PI), 0.75);
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > radius) {
                return null;
            }
            double angle = Math.atan2(dz, dx) / (2 * Math.PI) * 7;
            double v = dy / 2.2;
            double u = angle + (Math.floor(v) % 2) * 0.5;
            boolean pit = Math.abs(u - Math.round(u)) > 0.18 && Math.abs(v - Math.round(v)) > 0.2;
            if (pit && d > radius - 1) {
                return null;
            }
            return pit ? this.pick(Blocks.BROWN_TERRACOTTA, 1, false) : this.pick(Blocks.TERRACOTTA, 0, false);
        });
    }

    /** A big round white puffball with little warts. */
    private void puffball(int x, int y, int z, int h) {
        double r = h * 0.45;
        this.fill(x + 0.5, y + 1 + r * 0.9, z + 0.5, (int) Math.ceil(r), (int) Math.ceil(r), (int) Math.ceil(r), (dx, dy, dz) -> {
            double d = Math.sqrt(dx * dx + dy * dy * 1.15 + dz * dz);
            if (d > r) {
                return null;
            }
            boolean wart = d > r - 1 && Fx.rand((int) Math.floor(dx * 3), (int) Math.floor(dy * 3), (int) Math.floor(dz * 3), this.seed) < 0.15;
            return wart ? this.pick(Blocks.WHITE_TERRACOTTA, 1, true) : this.pick(Blocks.WHITE_CONCRETE, 0, true);
        });
    }

    /** A tall shaggy bell that turns to black ink at the rim. */
    private void inkcap(int x, int y, int z, int h) {
        double stemR = Math.max(0.8, h / 14.0);
        double[] top = this.stem(x, y, z, h, stemR, this.pick(Blocks.MUSHROOM_STEM, 2, true));
        double capH = h * 0.45;
        double capR = Math.max(1.5, h * 0.15);
        this.fill(top[0], top[1] - capH, top[2], (int) Math.ceil(capR) + 1, 0, (int) Math.ceil(capH) + 1, (dx, dy, dz) -> {
            double t = dy / capH;
            if (t > 1) {
                return null;
            }
            double radius = capR * Math.sqrt(Math.max(0, 1 - Math.pow(t, 2.5)));
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > radius || d < radius - 1.6 && t < 0.85) {
                return null;
            }
            if (t < 0.18) {
                return this.pick(Blocks.BLACK_CONCRETE, 3, false);
            }
            boolean shag = Fx.rand((int) Math.floor(dx * 2), (int) Math.floor(dy), (int) Math.floor(dz * 2), this.seed + 4) < 0.3;
            return shag ? this.pick(Blocks.LIGHT_GRAY_WOOL, 1, true) : this.pick(Blocks.WHITE_WOOL, 0, true);
        });
        // Ink dripping from the rim
        int drips = 4 + h / 4;
        for (int i = 0; i < drips; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            int dx = (int) Math.floor(top[0] + Math.cos(a) * capR);
            int dz = (int) Math.floor(top[2] + Math.sin(a) * capR);
            int len = 1 + this.random.nextInt(3);
            for (int k = 1; k <= len; k++) {
                this.setIfFree(dx, (int) Math.floor(top[1] - capH) - k, dz,
                    (this.natural() ? Blocks.BLACK_STAINED_GLASS_PANE : this.col(3).pane()).defaultBlockState());
            }
        }
    }

    /** A dead trunk with shelf fungi in coloured rings growing out of it. */
    private void bracket(int x, int y, int z, int h) {
        double trunkR = Math.max(1.2, h * 0.13);
        Block wood = this.natural() ? Blocks.OAK_LOG : this.col(2).core();
        this.tube(x + 0.5, y + 1, z + 0.5, x + 0.5, y + 1 + h, z + 0.5, trunkR * 1.2, trunkR, wood);
        int shelves = 4 + h / 5;
        Block[] bands = this.natural()
            ? new Block[] {Blocks.ORANGE_TERRACOTTA, Blocks.BROWN_TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.WHITE_TERRACOTTA}
            : new Block[] {this.col(0).core(), this.col(1).core(), this.col(2).light(), this.col(3).core()};
        for (int i = 0; i < shelves; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double sy = y + 1 + h * (0.15 + 0.8 * this.random.nextDouble());
            double size = trunkR + 1.5 + this.random.nextDouble() * h * 0.2;
            double cx = x + 0.5 + Math.cos(a) * trunkR;
            double cz = z + 0.5 + Math.sin(a) * trunkR;
            double ca = Math.cos(a);
            double sa = Math.sin(a);
            this.fill(cx, sy, cz, (int) Math.ceil(size), 1, 1, (dx, dy, dz) -> {
                double out = dx * ca + dz * sa;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (out < 0 || d > size || dy > 0.5 || dy < -1.5 + d / size) {
                    return null;
                }
                return bands[Math.floorMod((int) Math.floor(d * 0.9), bands.length)];
            });
        }
    }

    /** A bunch of small mushrooms growing out of one spot. */
    private void cluster(int x, int y, int z, int h) {
        int count = 5 + this.random.nextInt(5);
        Block stem = this.pick(Blocks.MUSHROOM_STEM, 2, true);
        for (int i = 0; i < count; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double lean = h * (0.1 + this.random.nextDouble() * 0.3);
            double sh = h * (0.45 + this.random.nextDouble() * 0.55);
            double tx = x + 0.5 + Math.cos(a) * lean;
            double tz = z + 0.5 + Math.sin(a) * lean;
            double ty = y + 1 + sh;
            this.tube(x + 0.5, y + 1, z + 0.5, tx, ty, tz, Math.max(0.6, h / 18.0), Math.max(0.5, h / 22.0), stem);
            Block cap = this.natural() ? (i % 3 == 0 ? Blocks.ORANGE_TERRACOTTA : Blocks.BROWN_MUSHROOM_BLOCK) : this.col(i).core();
            this.cap(tx, ty, tz, Math.max(1.5, sh * 0.32), Math.max(1, sh * 0.12), cap, null);
        }
    }

    /** A very tall thin stem with a snake skin pattern and a flat, scaly cap. */
    private void parasol(int x, int y, int z, int h) {
        double stemR = Math.max(0.7, h / 16.0);
        double[] top = this.stem(x, y, z, h, stemR, this.pick(Blocks.MUSHROOM_STEM, 2, true));
        // Brown bands on the stem
        for (int k = 2; k < h * 0.8; k += 3) {
            this.fill(x + 0.5, y + 1 + k, z + 0.5, (int) Math.ceil(stemR * 1.4), 0, 0, (dx, dy, dz) -> {
                double d = Math.sqrt(dx * dx + dz * dz);
                return d <= stemR * 1.3 && d > stemR * 0.6 && Fx.rand((int) Math.floor(dx * 4), 0, (int) Math.floor(dz * 4), this.seed + 9) < 0.5
                    ? this.pick(Blocks.BROWN_TERRACOTTA, 1, false) : null;
            });
        }
        double r = h * 0.5;
        this.fill(top[0], top[1] - 1, top[2], (int) Math.ceil(r), 1, 3, (dx, dy, dz) -> {
            double d = Math.sqrt(dx * dx + dz * dz) / r;
            if (d > 1) {
                return null;
            }
            double outer = 1.5 + (d < 0.18 ? 1.5 : 0) - d * 1.2;
            if (dy > outer || dy < outer - 1.8) {
                return null;
            }
            if (d < 0.18) {
                return this.pick(Blocks.BROWN_MUSHROOM_BLOCK, 0, false);
            }
            boolean scale = Fx.rand((int) Math.floor(top[0] + dx), 0, (int) Math.floor(top[2] + dz), this.seed + 11) < 0.22 && dy > outer - 1;
            return scale ? this.pick(Blocks.BROWN_TERRACOTTA, 1, false) : this.pick(Blocks.WHITE_TERRACOTTA, 0, true);
        });
    }
}
