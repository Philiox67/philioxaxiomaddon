package dev.philiox.axiomaddons.tools;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * Realistic crystals: hexagonal prisms with pointed six sided tips, grown as a cluster from a rock base, or a
 * geode with a basalt crust, a calcite layer and a crystal lining full of points facing inwards, cut open so you
 * can look inside. Crystals are glass on the outside with a solid core you can see through it, lighter at the
 * tip and darker at the root.
 */
public final class CrystalGenerator {

    public static final int CLUSTER = 0;
    public static final int GEODE = 1;
    public static final int SPIRE = 2;
    public static final int FIELD = 3;
    public static final String[] MODE_KEYS = {"cluster", "geode", "spire", "field"};

    public int mode = CLUSTER;
    public int size = 14;
    public int count = 9;
    public float spread = 0.55f;
    public float thickness = 0.22f;
    public int colour = 0;
    public boolean base = true;
    public boolean buds = true;
    public boolean glowCore = false;
    public boolean cutOpen = true;
    public long seed = 1;

    private LiveEditTool.Canvas canvas;
    private Random random;
    private int crystalIndex;

    /**
     * @param nx normal of the clicked face, the main growth direction
     * @param vx direction towards the viewer, for cutting the geode open
     */
    public void generate(int x, int y, int z, double nx, double ny, double nz, double vx, double vy, double vz,
                         LiveEditTool.Canvas canvas) {
        this.canvas = canvas;
        this.random = new Random(this.seed * 7046029254386353131L + this.mode);
        this.crystalIndex = 0;
        double cx = x + 0.5;
        double cy = y + 0.5;
        double cz = z + 0.5;
        switch (this.mode) {
            case GEODE -> this.geode(cx - nx * this.size * 0.35, cy - ny * this.size * 0.35, cz - nz * this.size * 0.35, vx, vy, vz);
            case SPIRE -> this.spire(cx, cy, cz, nx, ny, nz);
            case FIELD -> this.field(cx, cy, cz, nx, ny, nz);
            default -> this.cluster(cx, cy, cz, nx, ny, nz, this.size, this.count, this.spread);
        }
        this.canvas = null;
    }

    // ---- Geometry ----

    /** A random direction within maxAngle (radians) of the axis. */
    private double[] tilt(double ax, double ay, double az, double maxAngle) {
        double[] u = perpendicular(ax, ay, az);
        double[] w = cross(ax, ay, az, u[0], u[1], u[2]);
        double angle = Math.sqrt(this.random.nextDouble()) * maxAngle;
        double around = this.random.nextDouble() * Math.PI * 2;
        double s = Math.sin(angle);
        double c = Math.cos(angle);
        double dx = ax * c + (u[0] * Math.cos(around) + w[0] * Math.sin(around)) * s;
        double dy = ay * c + (u[1] * Math.cos(around) + w[1] * Math.sin(around)) * s;
        double dz = az * c + (u[2] * Math.cos(around) + w[2] * Math.sin(around)) * s;
        double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return new double[] {dx / l, dy / l, dz / l};
    }

    private static double[] perpendicular(double x, double y, double z) {
        double[] other = Math.abs(y) < 0.9 ? new double[] {0, 1, 0} : new double[] {1, 0, 0};
        double[] p = cross(x, y, z, other[0], other[1], other[2]);
        double l = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
        return new double[] {p[0] / l, p[1] / l, p[2] / l};
    }

    private static double[] cross(double ax, double ay, double az, double bx, double by, double bz) {
        return new double[] {ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx};
    }

    /**
     * One crystal: a hexagonal prism from the root along the direction, with a six sided pyramid as tip.
     * The root starts a bit inside the rock so it looks grown out of it.
     */
    private void crystal(double rx, double ry, double rz, double dx, double dy, double dz, double length, double radius,
                         boolean replace) {
        Fx.Colour c = Fx.colour(this.colour, this.crystalIndex++);
        double[] u = perpendicular(dx, dy, dz);
        double[] w = cross(dx, dy, dz, u[0], u[1], u[2]);
        double twist = this.random.nextDouble() * Math.PI / 3;
        double tip = Math.min(length * 0.45, radius * 1.6 + 1);
        double embed = radius * 0.8;
        double reach = length + radius + 2;
        int minX = (int) Math.floor(Math.min(rx, rx + dx * length) - radius - 2);
        int maxX = (int) Math.ceil(Math.max(rx, rx + dx * length) + radius + 2);
        int minY = (int) Math.floor(Math.min(ry, ry + dy * length) - radius - 2);
        int maxY = (int) Math.ceil(Math.max(ry, ry + dy * length) + radius + 2);
        int minZ = (int) Math.floor(Math.min(rz, rz + dz * length) - radius - 2);
        int maxZ = (int) Math.ceil(Math.max(rz, rz + dz * length) + radius + 2);
        if ((long) (maxX - minX) * (maxY - minY) * (maxZ - minZ) > 3_000_000L || reach <= 0) {
            return;
        }
        double apothem = radius * Math.cos(Math.PI / 6);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    double px = x + 0.5 - rx;
                    double py = y + 0.5 - ry;
                    double pz = z + 0.5 - rz;
                    double along = px * dx + py * dy + pz * dz;
                    if (along < -embed || along > length) {
                        continue;
                    }
                    double a = px * u[0] + py * u[1] + pz * u[2];
                    double b = px * w[0] + py * w[1] + pz * w[2];
                    // Hexagon: distance to the furthest of the three face normals
                    double hex = 0;
                    for (int k = 0; k < 3; k++) {
                        double angle = twist + k * Math.PI / 3;
                        hex = Math.max(hex, Math.abs(a * Math.cos(angle) + b * Math.sin(angle)));
                    }
                    double allowed = apothem;
                    if (along > length - tip) {
                        allowed = apothem * (length - along) / tip;
                    }
                    if (hex > allowed + 0.15) {
                        continue;
                    }
                    double t = (along + embed) / (length + embed);
                    boolean outside = hex > allowed - 0.9;
                    Block block;
                    if (t > 0.8) {
                        block = outside ? c.light() : c.glass();
                    } else if (outside) {
                        block = c.glass();
                    } else if (this.glowCore && t > 0.25 && t < 0.7) {
                        block = c.glow();
                    } else {
                        block = c.core();
                    }
                    if (replace || this.canvas.free(x, y, z) || this.canvas.get(x, y, z).is(Blocks.CALCITE)
                        || this.canvas.get(x, y, z).is(Blocks.TUFF) || this.canvas.get(x, y, z).is(Blocks.SMOOTH_BASALT)) {
                        this.canvas.set(x, y, z, block.defaultBlockState());
                    }
                }
            }
        }
    }

    /** A rock blob the crystals grow out of: calcite, tuff and smooth basalt, like real crystal matrix. */
    private void baseRock(double cx, double cy, double cz, double r) {
        int reach = (int) Math.ceil(r * 1.3);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    int x = (int) Math.floor(cx) + dx;
                    int y = (int) Math.floor(cy) + dy;
                    int z = (int) Math.floor(cz) + dz;
                    double d = Math.sqrt(dx * dx + dy * dy * 1.6 + dz * dz) / (r * (1 + 0.3 * Fx.fbm(x / 3.0, y / 3.0, z / 3.0, this.seed + 4, 2)));
                    if (d > 1 || !this.canvas.free(x, y, z) && !this.canvas.solid(x, y, z)) {
                        continue;
                    }
                    double n = Fx.noise(x / 2.5, y / 2.5, z / 2.5, this.seed + 6);
                    Block block = n > 0.25 ? Blocks.CALCITE : n > -0.2 ? Blocks.TUFF : Blocks.SMOOTH_BASALT;
                    if (this.canvas.free(x, y, z) || d < 0.8) {
                        this.canvas.set(x, y, z, block.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Small buds on the base rock around the crystals. */
    private void scatterBuds(double cx, double cy, double cz, double r) {
        int reach = (int) Math.ceil(r * 1.6);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    int x = (int) Math.floor(cx) + dx;
                    int y = (int) Math.floor(cy) + dy;
                    int z = (int) Math.floor(cz) + dz;
                    if (!this.canvas.free(x, y, z) || this.random.nextDouble() > 0.18) {
                        continue;
                    }
                    for (Direction d : Direction.values()) {
                        if (this.canvas.solid(x - d.getStepX(), y - d.getStepY(), z - d.getStepZ())) {
                            this.bud(x, y, z, d);
                            break;
                        }
                    }
                }
            }
        }
    }

    private void bud(int x, int y, int z, Direction facing) {
        if (this.colour == 0) {
            Block bud = switch (this.random.nextInt(4)) {
                case 0 -> Blocks.SMALL_AMETHYST_BUD;
                case 1 -> Blocks.MEDIUM_AMETHYST_BUD;
                case 2 -> Blocks.LARGE_AMETHYST_BUD;
                default -> Blocks.AMETHYST_CLUSTER;
            };
            this.canvas.set(x, y, z, bud.defaultBlockState().setValue(AmethystClusterBlock.FACING, facing));
        } else {
            Fx.Colour c = Fx.colour(this.colour, this.random.nextInt(8));
            this.canvas.set(x, y, z, (this.random.nextBoolean() ? c.pane() : c.glass()).defaultBlockState());
        }
    }

    // ---- Modes ----

    private void cluster(double cx, double cy, double cz, double nx, double ny, double nz, double size, int count, double spread) {
        double baseRadius = Math.max(1.5, size * 0.28);
        if (this.base) {
            this.baseRock(cx - nx * baseRadius * 0.3, cy - ny * baseRadius * 0.3, cz - nz * baseRadius * 0.3, baseRadius);
        }
        double[] u = perpendicular(nx, ny, nz);
        double[] w = cross(nx, ny, nz, u[0], u[1], u[2]);
        int crystals = Math.max(1, count);
        for (int i = 0; i < crystals; i++) {
            // The first crystal is the big one in the middle, the rest get smaller towards the edge
            double rank = i == 0 ? 0 : 0.25 + this.random.nextDouble() * 0.75;
            double length = size * (i == 0 ? 1 : 0.85 - rank * 0.6) * (0.85 + this.random.nextDouble() * 0.3);
            double radius = Math.max(0.7, length * this.thickness * (0.8 + this.random.nextDouble() * 0.4));
            double[] dir = i == 0 ? this.tilt(nx, ny, nz, spread * 0.25) : this.tilt(nx, ny, nz, spread * (0.4 + rank) * 1.2);
            double offset = i == 0 ? 0 : baseRadius * rank * 0.9;
            double around = this.random.nextDouble() * Math.PI * 2;
            double rx = cx + (u[0] * Math.cos(around) + w[0] * Math.sin(around)) * offset;
            double ry = cy + (u[1] * Math.cos(around) + w[1] * Math.sin(around)) * offset;
            double rz = cz + (u[2] * Math.cos(around) + w[2] * Math.sin(around)) * offset;
            this.crystal(rx, ry, rz, dir[0], dir[1], dir[2], length, radius, false);
        }
        if (this.buds) {
            this.scatterBuds(cx, cy, cz, baseRadius);
        }
    }

    /** One huge crystal tower with a ring of smaller ones at its foot. */
    private void spire(double cx, double cy, double cz, double nx, double ny, double nz) {
        double length = this.size * 2.2;
        double radius = Math.max(1.2, length * this.thickness * 0.6);
        if (this.base) {
            this.baseRock(cx, cy, cz, radius * 2.2);
        }
        double[] dir = this.tilt(nx, ny, nz, this.spread * 0.15);
        this.crystal(cx, cy, cz, dir[0], dir[1], dir[2], length, radius, false);
        this.cluster(cx, cy, cz, nx, ny, nz, this.size * 0.6, Math.max(3, this.count), Math.max(0.6, this.spread));
    }

    /** Several clusters scattered over the ground around the spot. */
    private void field(double cx, double cy, double cz, double nx, double ny, double nz) {
        int clusters = Math.max(2, this.count / 2 + 2);
        double area = this.size * 1.6;
        for (int i = 0; i < clusters; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2;
            double dist = i == 0 ? 0 : Math.sqrt(this.random.nextDouble()) * area;
            int x = (int) Math.floor(cx + Math.cos(angle) * dist);
            int z = (int) Math.floor(cz + Math.sin(angle) * dist);
            int y = (int) Math.floor(cy);
            // Find the ground there
            int ground = Integer.MIN_VALUE;
            for (int k = y + 8; k > y - 16; k--) {
                if (this.canvas.solid(x, k, z) && this.canvas.free(x, k + 1, z)) {
                    ground = k;
                    break;
                }
            }
            if (ground == Integer.MIN_VALUE) {
                continue;
            }
            double scale = i == 0 ? 1 : 0.35 + this.random.nextDouble() * 0.55;
            this.cluster(x + 0.5, ground + 0.5, z + 0.5, 0, 1, 0, this.size * scale, 2 + this.random.nextInt(Math.max(1, this.count)), this.spread);
        }
    }

    private void geode(double cx, double cy, double cz, double vx, double vy, double vz) {
        double r = Math.max(4, this.size);
        int reach = (int) Math.ceil(r * 1.25);
        double vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (vl > 0) {
            vx /= vl;
            vy /= vl;
            vz /= vl;
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        java.util.List<double[]> lining = new java.util.ArrayList<>();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    int x = (int) Math.floor(cx) + dx;
                    int y = (int) Math.floor(cy) + dy;
                    int z = (int) Math.floor(cz) + dz;
                    double wobble = 1 + 0.12 * Fx.fbm(x / 4.0, y / 4.0, z / 4.0, this.seed + 2, 3);
                    double d = Math.sqrt(dx * dx + dy * dy * 1.15 + dz * dz) / wobble;
                    if (d > r) {
                        continue;
                    }
                    // Cut open towards the viewer, with a broken edge
                    double facing = (dx * vx + dy * vy + dz * vz) / r;
                    boolean cut = this.cutOpen && facing > 0.25 + 0.12 * Fx.noise(x / 2.0, y / 2.0, z / 2.0, this.seed + 3);
                    double depth = r - d;
                    Block block;
                    if (depth < 1.2) {
                        block = Blocks.SMOOTH_BASALT;
                    } else if (depth < 2.4) {
                        block = Blocks.CALCITE;
                    } else if (depth < 3.6) {
                        Fx.Colour c = Fx.colour(this.colour, (int) ((dy + reach) / 3.0));
                        double roll = this.random.nextDouble();
                        block = this.colour == 0 && roll < 0.25 ? Blocks.BUDDING_AMETHYST : roll < 0.55 ? c.core() : c.glass();
                        if (!cut) {
                            lining.add(new double[] {x + 0.5, y + 0.5, z + 0.5});
                        }
                    } else {
                        block = null;
                    }
                    if (cut) {
                        // The cut face shows the layers, the half towards the viewer is gone
                        if (facing > 0.4 || block == null) {
                            this.canvas.set(x, y, z, air);
                            continue;
                        }
                    }
                    this.canvas.set(x, y, z, block == null ? air : block.defaultBlockState());
                }
            }
        }
        // Crystals from the lining pointing to the middle
        int points = (int) Math.min(lining.size() * 0.12, 60 + this.count * 25L);
        for (int i = 0; i < points && !lining.isEmpty(); i++) {
            double[] p = lining.get(this.random.nextInt(lining.size()));
            double dx = cx - p[0];
            double dy = cy - p[1];
            double dz = cz - p[2];
            double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (l < 1) {
                continue;
            }
            double[] dir = this.tilt(dx / l, dy / l, dz / l, this.spread * 0.6);
            double length = (r - 3.6) * (0.2 + this.random.nextDouble() * 0.45);
            if (length < 1.2) {
                continue;
            }
            double radius = Math.max(0.6, length * this.thickness);
            this.crystal(p[0], p[1], p[2], dir[0], dir[1], dir[2], length, radius, false);
        }
        if (this.buds) {
            for (double[] p : lining) {
                if (this.random.nextDouble() > 0.15) {
                    continue;
                }
                int x = (int) Math.floor(p[0]);
                int y = (int) Math.floor(p[1]);
                int z = (int) Math.floor(p[2]);
                for (Direction d : Direction.values()) {
                    if (this.canvas.free(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ())) {
                        this.bud(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ(), d);
                        break;
                    }
                }
            }
        }
    }

}
