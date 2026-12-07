package dev.philiox.axiomaddons.tools;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Random;

/**
 * Big showcase trees: a giant oak with root flare and recursive branches, a redwood, a wide cherry, a giant
 * mushroom and a glowing fairy tree.
 */
public final class GiantTreeGenerator {

    public static final int GIANT_OAK = 0;
    public static final int REDWOOD = 1;
    public static final int CHERRY = 2;
    public static final int MUSHROOM = 3;
    public static final int FAIRY = 4;
    public static final int JUNGLE = 5;

    private final LiveEditTool.Canvas canvas;
    private final Random random;
    private Block log;
    private BlockState leaves;

    private GiantTreeGenerator(LiveEditTool.Canvas canvas, long seed) {
        this.canvas = canvas;
        this.random = new Random(seed);
    }

    /** Grows a tree of the type with its foot at x, y, z (the first air block above the ground). */
    public static void generate(LiveEditTool.Canvas canvas, int type, int x, int y, int z, int height, long seed) {
        GiantTreeGenerator g = new GiantTreeGenerator(canvas, seed);
        switch (type) {
            case REDWOOD -> g.redwood(x, y, z, height);
            case CHERRY -> g.cherry(x, y, z, height);
            case MUSHROOM -> g.mushroom(x, y, z, height);
            case FAIRY -> g.fairy(x, y, z, height);
            case JUNGLE -> g.giantOak(x, y, z, height, Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES, true);
            default -> g.giantOak(x, y, z, height, Blocks.OAK_LOG, Blocks.OAK_LEAVES, false);
        }
    }

    private static BlockState leafState(Block block) {
        BlockState state = block.defaultBlockState();
        return state.hasProperty(BlockStateProperties.PERSISTENT) ? state.setValue(BlockStateProperties.PERSISTENT, true) : state;
    }

    // ---- Building blocks ----

    private void logAt(int x, int y, int z, Direction.Axis axis) {
        BlockState current = this.canvas.get(x, y, z);
        if (!current.isAir() && !current.canBeReplaced() && !current.is(this.leaves.getBlock())) {
            return;
        }
        BlockState state = this.log.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            state = state.setValue(BlockStateProperties.AXIS, axis);
        }
        this.canvas.set(x, y, z, state);
    }

    /** A tapered limb from a to b, radius going from r0 to r1. */
    private void limb(double ax, double ay, double az, double bx, double by, double bz, double r0, double r1) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        Direction.Axis axis = Math.abs(dy) >= Math.abs(dx) && Math.abs(dy) >= Math.abs(dz) ? Direction.Axis.Y
            : Math.abs(dx) >= Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z;
        int steps = Math.max(1, (int) Math.ceil(length * 2));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double r = r0 + (r1 - r0) * t;
            double px = ax + dx * t;
            double py = ay + dy * t;
            double pz = az + dz * t;
            if (r < 0.7) {
                this.logAt((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz), axis);
                continue;
            }
            int reach = (int) Math.ceil(r);
            for (int ox = -reach; ox <= reach; ox++) {
                for (int oy = -reach; oy <= reach; oy++) {
                    for (int oz = -reach; oz <= reach; oz++) {
                        if (ox * ox + oy * oy + oz * oz <= r * r + 0.3) {
                            this.logAt((int) Math.floor(px) + ox, (int) Math.floor(py) + oy, (int) Math.floor(pz) + oz, axis);
                        }
                    }
                }
            }
        }
    }

    /** A noisy, lumpy leaf cluster. */
    private void blob(double cx, double cy, double cz, double r, double flat) {
        int reach = (int) Math.ceil(r * 1.3);
        long seed = this.random.nextLong();
        for (int ox = -reach; ox <= reach; ox++) {
            for (int oy = -reach; oy <= reach; oy++) {
                for (int oz = -reach; oz <= reach; oz++) {
                    int x = (int) Math.floor(cx) + ox;
                    int y = (int) Math.floor(cy) + oy;
                    int z = (int) Math.floor(cz) + oz;
                    double d = Math.sqrt(ox * ox + oy * oy / (flat * flat) + oz * oz) / r;
                    double edge = 1 + 0.3 * Fx.noise(x / 2.5, y / 2.5, z / 2.5, seed);
                    if (d > edge || (d > edge - 0.25 && this.random.nextDouble() < 0.35)) {
                        continue;
                    }
                    this.canvas.setIfFree(x, y, z, this.leaves);
                }
            }
        }
    }

    /** Branch that splits again and again, leaf clusters at the ends. */
    private void branch(double x, double y, double z, double dx, double dy, double dz, double length, double radius,
                        int depth, double leafSize) {
        double ex = x + dx * length;
        double ey = y + dy * length;
        double ez = z + dz * length;
        this.limb(x, y, z, ex, ey, ez, radius, radius * 0.7);
        if (depth <= 0 || length < 2.5) {
            this.blob(ex, ey + 0.5, ez, leafSize, 0.65);
            return;
        }
        int children = 2 + (this.random.nextDouble() < 0.35 ? 1 : 0);
        for (int i = 0; i < children; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2;
            double spread = 0.45 + this.random.nextDouble() * 0.35;
            double nx = dx + Math.cos(angle) * spread;
            double ny = dy + 0.25 + this.random.nextDouble() * 0.25;
            double nz = dz + Math.sin(angle) * spread;
            double l = Math.sqrt(nx * nx + ny * ny + nz * nz);
            this.branch(ex, ey, ez, nx / l, ny / l, nz / l, length * (0.6 + this.random.nextDouble() * 0.15),
                Math.max(0.4, radius * 0.62), depth - 1, leafSize);
        }
    }

    /** Roots that flare out from the trunk and dig into the ground. */
    private void roots(double x, double y, double z, double radius, int count, double reach) {
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count + this.random.nextDouble() * 0.5;
            double length = reach * (0.7 + this.random.nextDouble() * 0.5);
            double ex = x + Math.cos(angle) * length;
            double ez = z + Math.sin(angle) * length;
            this.limb(x + Math.cos(angle) * radius * 0.5, y + radius * 0.8, z + Math.sin(angle) * radius * 0.5,
                ex, y - 1.5, ez, radius * 0.55, 0.4);
        }
    }

    // ---- Tree types ----

    private void giantOak(int x, int y, int z, int height, Block logBlock, Block leafBlock, boolean jungle) {
        this.log = logBlock;
        this.leaves = leafState(leafBlock);
        double h = Math.max(10, height);
        double radius = Math.max(1, h / 13);
        double cx = x + 0.5;
        double cz = z + 0.5;
        double lean = this.random.nextDouble() * Math.PI * 2;
        double topX = cx + Math.cos(lean) * h * 0.06;
        double topZ = cz + Math.sin(lean) * h * 0.06;
        double trunkTop = y + h * (jungle ? 0.7 : 0.5);
        this.roots(cx, y, cz, radius, 5 + this.random.nextInt(3), radius * 3.5);
        this.limb(cx, y - 1, cz, topX, trunkTop, topZ, radius * 1.15, radius * 0.75);
        int branches = 4 + this.random.nextInt(3);
        for (int i = 0; i < branches; i++) {
            double angle = Math.PI * 2 * i / branches + this.random.nextDouble() * 0.6;
            double up = jungle ? 0.5 : 0.35 + this.random.nextDouble() * 0.3;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            double l = Math.sqrt(1 + up * up);
            double start = trunkTop - this.random.nextDouble() * h * 0.12;
            double t = (start - y) / (trunkTop - y);
            this.branch(cx + (topX - cx) * t, start, cz + (topZ - cz) * t, dx / l, up / l, dz / l,
                h * (jungle ? 0.22 : 0.28), radius * 0.6, 2, 2.6 + h / 14);
        }
        this.blob(topX, trunkTop + h * 0.15, topZ, 3 + h / 9, 0.7);
        if (jungle) {
            this.hangingVines(topX, trunkTop, topZ, h * 0.5);
        }
    }

    private void hangingVines(double cx, double cy, double cz, double reach) {
        for (int i = 0; i < reach * 3; i++) {
            int x = (int) Math.floor(cx + (this.random.nextDouble() - 0.5) * reach * 2);
            int z = (int) Math.floor(cz + (this.random.nextDouble() - 0.5) * reach * 2);
            for (int y = (int) cy + (int) reach; y > cy - reach; y--) {
                if (this.canvas.get(x, y, z).is(this.leaves.getBlock()) && this.canvas.air(x, y - 1, z)) {
                    int length = 2 + this.random.nextInt(6);
                    for (int k = 1; k <= length && this.canvas.air(x, y - k, z); k++) {
                        this.canvas.set(x, y - k, z, Blocks.VINE.defaultBlockState().setValue(BlockStateProperties.NORTH, true));
                    }
                    break;
                }
            }
        }
    }

    private void redwood(int x, int y, int z, int height) {
        this.log = Blocks.SPRUCE_LOG;
        this.leaves = leafState(Blocks.SPRUCE_LEAVES);
        double h = Math.max(16, height * 1.6);
        double radius = Math.max(1.2, h / 16);
        double cx = x + 0.5;
        double cz = z + 0.5;
        this.roots(cx, y, cz, radius, 6, radius * 2.5);
        this.limb(cx, y - 1, cz, cx, y + h, cz, radius, 0.5);
        // Short drooping branches and cone shaped foliage in the top half
        for (double k = h * 0.45; k < h; k += 1.5 + this.random.nextDouble()) {
            double t = (k - h * 0.45) / (h * 0.55);
            double reach = (1 - t) * h * 0.18 + 1.5;
            int arms = 3 + this.random.nextInt(3);
            for (int i = 0; i < arms; i++) {
                double angle = this.random.nextDouble() * Math.PI * 2;
                double ex = cx + Math.cos(angle) * reach;
                double ez = cz + Math.sin(angle) * reach;
                this.limb(cx, y + k, cz, ex, y + k - reach * 0.25, ez, 0.4, 0.4);
                this.blob(ex, y + k - reach * 0.2, ez, 1.6 + reach * 0.3, 0.5);
            }
        }
        this.blob(cx, y + h, cz, 2, 1.4);
    }

    private void cherry(int x, int y, int z, int height) {
        this.log = Blocks.CHERRY_LOG;
        this.leaves = leafState(Blocks.CHERRY_LEAVES);
        double h = Math.max(8, height);
        double cx = x + 0.5;
        double cz = z + 0.5;
        // Curved trunk that splits into a wide umbrella crown
        double angle = this.random.nextDouble() * Math.PI * 2;
        double midX = cx + Math.cos(angle) * h * 0.15;
        double midZ = cz + Math.sin(angle) * h * 0.15;
        this.limb(cx, y - 1, cz, midX, y + h * 0.45, midZ, 1, 0.8);
        int arms = 4 + this.random.nextInt(2);
        for (int i = 0; i < arms; i++) {
            double a = Math.PI * 2 * i / arms + this.random.nextDouble() * 0.5;
            double reach = h * (0.45 + this.random.nextDouble() * 0.2);
            double ex = midX + Math.cos(a) * reach;
            double ez = midZ + Math.sin(a) * reach;
            double ey = y + h * (0.7 + this.random.nextDouble() * 0.15);
            this.limb(midX, y + h * 0.45, midZ, ex, ey, ez, 0.7, 0.4);
            this.blob(ex, ey + 1, ez, 2.5 + h / 7, 0.55);
        }
        this.blob(midX, y + h * 0.85, midZ, 2.5 + h / 6, 0.5);
        // Petals on the ground below the crown
        int petals = (int) (h * h * 0.6);
        for (int i = 0; i < petals; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(this.random.nextDouble()) * h * 0.8;
            int px = (int) Math.floor(midX + Math.cos(a) * d);
            int pz = (int) Math.floor(midZ + Math.sin(a) * d);
            for (int py = y + 3; py > y - 5; py--) {
                if (this.canvas.solid(px, py - 1, pz) && this.canvas.air(px, py, pz)) {
                    this.canvas.set(px, py, pz, Blocks.PINK_PETALS.defaultBlockState()
                        .setValue(BlockStateProperties.FLOWER_AMOUNT, 1 + this.random.nextInt(4))
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(this.random.nextInt(4))));
                    break;
                }
            }
        }
    }

    private void mushroom(int x, int y, int z, int height) {
        boolean red = this.random.nextBoolean();
        double h = Math.max(6, height * 0.9);
        double cx = x + 0.5;
        double cz = z + 0.5;
        double bend = this.random.nextDouble() * Math.PI * 2;
        double topX = cx + Math.cos(bend) * h * 0.15;
        double topZ = cz + Math.sin(bend) * h * 0.15;
        double stem = Math.max(0.8, h / 9);
        // Stem
        int steps = (int) (h * 2);
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double curve = Math.sin(t * Math.PI / 2);
            double px = cx + (topX - cx) * curve;
            double pz = cz + (topZ - cz) * curve;
            double py = y + h * t;
            double r = stem * (1.2 - t * 0.3);
            int reach = (int) Math.ceil(r);
            for (int ox = -reach; ox <= reach; ox++) {
                for (int oz = -reach; oz <= reach; oz++) {
                    if (ox * ox + oz * oz <= r * r + 0.3) {
                        this.canvas.setIfFree((int) Math.floor(px) + ox, (int) Math.floor(py), (int) Math.floor(pz) + oz,
                            Blocks.MUSHROOM_STEM.defaultBlockState());
                    }
                }
            }
        }
        // Cap: a dome, red with white spots or a flat brown one, glow underneath
        double capR = h * (red ? 0.55 : 0.75);
        double capH = red ? capR * 0.7 : capR * 0.3;
        int reach = (int) Math.ceil(capR);
        BlockState cap = (red ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK).defaultBlockState();
        for (int ox = -reach; ox <= reach; ox++) {
            for (int oz = -reach; oz <= reach; oz++) {
                double d = Math.sqrt(ox * ox + oz * oz) / capR;
                if (d > 1) {
                    continue;
                }
                int top = (int) Math.round(capH * Math.sqrt(1 - d * d));
                int px = (int) Math.floor(topX) + ox;
                int pz = (int) Math.floor(topZ) + oz;
                int base = (int) Math.floor(y + h);
                for (int k = Math.max(0, top - 1); k <= top; k++) {
                    boolean spot = red && k == top && Fx.rand(px, 0, pz, 77) < 0.12;
                    this.canvas.setIfFree(px, base + k, pz, spot ? Blocks.MUSHROOM_STEM.defaultBlockState() : cap);
                }
                if (d > 0.85) {
                    // Rim hanging down a little
                    this.canvas.setIfFree(px, base - 1, pz, cap);
                } else if (Fx.rand(px, 1, pz, 78) < 0.06) {
                    this.canvas.setIfFree(px, base - 1, pz, Blocks.SHROOMLIGHT.defaultBlockState());
                }
            }
        }
    }

    private void fairy(int x, int y, int z, int height) {
        this.log = Blocks.PALE_OAK_LOG;
        this.leaves = leafState(Blocks.FLOWERING_AZALEA_LEAVES);
        double h = Math.max(10, height);
        double cx = x + 0.5;
        double cz = z + 0.5;
        this.roots(cx, y, cz, 1.2, 6, 5);
        // Twisted trunk: a spiral of two limbs
        double prevX = cx;
        double prevZ = cz;
        double prevY = y - 1;
        for (int i = 1; i <= 8; i++) {
            double t = i / 8.0;
            double a = t * Math.PI * 2.5;
            double nx = cx + Math.cos(a) * 1.2;
            double nz = cz + Math.sin(a) * 1.2;
            double ny = y + h * 0.55 * t;
            this.limb(prevX, prevY, prevZ, nx, ny, nz, 1.1 - t * 0.4, 1.1 - t * 0.4);
            prevX = nx;
            prevY = ny;
            prevZ = nz;
        }
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5 + this.random.nextDouble();
            double up = 0.5 + this.random.nextDouble() * 0.3;
            double l = Math.sqrt(1 + up * up);
            this.branch(prevX, prevY, prevZ, Math.cos(a) / l, up / l, Math.sin(a) / l, h * 0.25, 0.6, 2, 2.5);
        }
        // Glowing fruit and hanging glow berries
        int lights = (int) (h * 1.5);
        for (int i = 0; i < lights; i++) {
            int px = (int) Math.floor(prevX + (this.random.nextDouble() - 0.5) * h);
            int pz = (int) Math.floor(prevZ + (this.random.nextDouble() - 0.5) * h);
            for (int py = (int) (y + h * 1.3); py > y + h * 0.3; py--) {
                if (this.canvas.get(px, py, pz).is(this.leaves.getBlock())) {
                    if (this.random.nextBoolean()) {
                        this.canvas.set(px, py, pz, Blocks.SHROOMLIGHT.defaultBlockState());
                    } else if (this.canvas.air(px, py - 1, pz)) {
                        int length = 1 + this.random.nextInt(4);
                        for (int k = 1; k <= length && this.canvas.air(px, py - k, pz); k++) {
                            this.canvas.set(px, py - k, pz, (k == length ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT)
                                .defaultBlockState().setValue(BlockStateProperties.BERRIES, true));
                        }
                    }
                    break;
                }
            }
        }
    }

}
