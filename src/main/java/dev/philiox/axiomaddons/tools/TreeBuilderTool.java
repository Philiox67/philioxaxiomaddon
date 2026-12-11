package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Builds custom trees the way tree builders do it by hand: the branches grow by space colonization towards
 * points scattered in the crown, so they spread, fork and fill the crown like a real tree. Branch thickness
 * follows the pipe model (thick where many twigs join), the trunk flares into roots, and the leaves sit in
 * clumps at the twig ends instead of one big ball.
 */
public class TreeBuilderTool extends PointEditTool {

    private static final String[] SHAPE_KEYS = {"round", "oval", "cone", "umbrella", "weeping", "wide", "columnar", "layered"};
    private static final int WEEPING = 4;

    private final int[] shape = {0};
    private final int[] height = {28};
    private final float[] crownWidth = {0.7f};
    private final float[] crownStart = {0.4f};
    private final float[] trunk = {1.6f};
    private final float[] flare = {0.5f};
    private final int[] roots = {5};
    private final float[] rootLength = {0.5f};
    private final float[] lean = {0f};
    private final float[] gnarl = {0.35f};
    private final int[] density = {600};
    private final float[] clumps = {0.5f};
    private final float[] segment = {2f};
    private final float[] tropism = {0.15f};
    private final float[] leafSize = {3.2f};
    private final float[] leafDensity = {0.75f};
    private final int[] hanging = {0};
    private final BlockListUi log = new BlockListUi(List.of(Blocks.OAK_LOG.defaultBlockState()), 1, 1, 5300);
    private final BlockListUi leaves = new BlockListUi(List.of(Blocks.OAK_LEAVES.defaultBlockState()), 1, 4, 5400);
    private final int[] variant = {1};

    // The crown of the tree being built, so the leaves can be trimmed to its shape
    private double crownH;
    private double crownBaseY;
    private double crownR;
    private double crownCx;
    private double crownCz;
    private long crownSeed;

    /** One branch node: position, parent index, the pipe radius. */
    private static final class Node {
        final double x;
        final double y;
        final double z;
        final int parent;
        int children = 0;
        double radius = 0;
        boolean trunk = false;

        Node(double x, double y, double z, int parent) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.parent = parent;
        }
    }

    @Override
    protected String id() {
        return "tree_builder";
    }

    @Override
    public String name() {
        return t("tool.tree_builder");
    }

    @Override
    public char iconChar() {
        return AddonIcons.TREE_BUILDER;
    }

    @Override
    protected String historyKey() {
        return "history.tree_builder";
    }

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        BlockPos base = face == Direction.DOWN ? anchor.below() : anchor.above();
        this.grow(canvas, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, this.variant[0] * 104729L);
    }

    void grow(Canvas canvas, double bx, double by, double bz, long seed) {
        Random random = new Random(seed);
        double h = Math.max(6, this.height[0]);
        double crownBase = h * this.crownStart[0];
        double radius = h * this.crownWidth[0] * 0.5;
        if (this.shape[0] == 2) {
            // Conifers: slim, with the crown reaching far down the trunk
            radius *= 0.6;
            crownBase *= 0.5;
        }
        double seg = Math.max(1, this.segment[0]);
        double leanAngle = Math.toRadians(this.lean[0]);
        double leanDir = random.nextDouble() * Math.PI * 2;
        double leanX = Math.sin(leanAngle) * Math.cos(leanDir);
        double leanZ = Math.sin(leanAngle) * Math.sin(leanDir);
        // The crown sits over the leaning trunk top
        double crownX = leanX * crownBase;
        double crownZ = leanZ * crownBase;

        List<double[]> attractors = this.attractors(random, h, crownBase, radius, crownX, crownZ, seed);
        this.crownH = h;
        this.crownBaseY = crownBase;
        this.crownR = radius;
        this.crownCx = crownX;
        this.crownCz = crownZ;
        this.crownSeed = seed;
        boolean leader = this.shape[0] == 2 || this.shape[0] == 6 || this.shape[0] == 7;
        if (attractors.isEmpty()) {
            return;
        }
        double influence = leader ? Math.max(seg * 4, radius * 0.45) : Math.max(seg * 5, radius * 0.6);
        double kill = seg * 2.1;

        // ---- Trunk: straight up with the lean and a little wobble, until the crown is in reach ----
        List<Node> nodes = new ArrayList<>();
        Node root = new Node(0, 0, 0, -1);
        root.trunk = true;
        nodes.add(root);
        double x = 0;
        double y = 0;
        double z = 0;
        while (y < h) {
            double wob = this.gnarl[0] * 0.35;
            x += leanX * seg + (random.nextDouble() - 0.5) * wob * seg;
            z += leanZ * seg + (random.nextDouble() - 0.5) * wob * seg;
            y += seg * Math.cos(leanAngle);
            Node node = new Node(x, y, z, nodes.size() - 1);
            node.trunk = true;
            nodes.add(node);
            // Conifers and columns keep one leading trunk up to the top, the others split into limbs
            if (leader ? y >= h * 0.92 : y >= crownBase - seg && this.nearestDistance(attractors, x, y, z) < influence) {
                break;
            }
        }

        // ---- Conifer: whorls of branches around the leader, longest at the bottom ----
        if (this.shape[0] == 2) {
            int trunkCount = nodes.size();
            for (int ti = 1; ti < trunkCount; ti++) {
                Node t = nodes.get(ti);
                double frac = (t.y - crownBase) / Math.max(1, h - crownBase);
                if (frac < 0 || frac > 0.97 || (ti % 2 == 1 && seg < 1.5)) {
                    continue;
                }
                int count = 4 + random.nextInt(3);
                double a0 = random.nextDouble() * Math.PI * 2;
                double reachR = radius * (1.02 - frac) * (0.85 + random.nextDouble() * 0.25);
                for (int b = 0; b < count; b++) {
                    double a = a0 + b * Math.PI * 2 / count + (random.nextDouble() - 0.5) * 0.5;
                    double droop = -0.12 - 0.25 * (1 - frac) + this.tropism[0] * 0.3;
                    int steps = Math.max(1, (int) Math.round(reachR / seg));
                    int parent = ti;
                    double px = t.x;
                    double py = t.y;
                    double pz = t.z;
                    for (int k = 0; k < steps; k++) {
                        double wiggle = this.gnarl[0] * 0.3;
                        double dx = Math.cos(a) + (random.nextDouble() - 0.5) * wiggle;
                        double dz = Math.sin(a) + (random.nextDouble() - 0.5) * wiggle;
                        double dy = droop * (1 + k * 0.15);
                        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        px += dx / len * seg;
                        py += dy / len * seg;
                        pz += dz / len * seg;
                        nodes.add(new Node(px, py, pz, parent));
                        parent = nodes.size() - 1;
                    }
                }
            }
            attractors.clear();
        }

        // ---- Space colonization ----
        Long2ObjectOpenHashMap<List<Integer>> grid = new Long2ObjectOpenHashMap<>();
        for (int i = 0; i < nodes.size(); i++) {
            this.addToGrid(grid, nodes.get(i), i, influence);
        }
        int cellReach = 1;
        for (int iteration = 0; iteration < 400 && !attractors.isEmpty(); iteration++) {
            double[][] pull = new double[nodes.size()][];
            for (double[] a : attractors) {
                int best = -1;
                double bestD = influence * influence;
                int cx = (int) Math.floor(a[0] / influence);
                int cy = (int) Math.floor(a[1] / influence);
                int cz = (int) Math.floor(a[2] / influence);
                for (int ox = -cellReach; ox <= cellReach; ox++) {
                    for (int oy = -cellReach; oy <= cellReach; oy++) {
                        for (int oz = -cellReach; oz <= cellReach; oz++) {
                            List<Integer> cell = grid.get(BlockPos.asLong(cx + ox, cy + oy, cz + oz));
                            if (cell == null) {
                                continue;
                            }
                            for (int i : cell) {
                                Node n = nodes.get(i);
                                double d = sq(n.x - a[0]) + sq(n.y - a[1]) + sq(n.z - a[2]);
                                if (d < bestD) {
                                    bestD = d;
                                    best = i;
                                }
                            }
                        }
                    }
                }
                if (best < 0) {
                    continue;
                }
                Node n = nodes.get(best);
                double len = Math.sqrt(bestD);
                if (len < 1e-6) {
                    continue;
                }
                if (pull[best] == null) {
                    pull[best] = new double[4];
                }
                pull[best][0] += (a[0] - n.x) / len;
                pull[best][1] += (a[1] - n.y) / len;
                pull[best][2] += (a[2] - n.z) / len;
                pull[best][3]++;
            }
            int before = nodes.size();
            for (int i = 0; i < before; i++) {
                double[] p = pull[i];
                if (p == null) {
                    continue;
                }
                Node n = nodes.get(i);
                double dx = p[0] / p[3];
                double dy = p[1] / p[3] + this.tropism[0] * 0.35 - (this.shape[0] == WEEPING ? 0.35 : 0);
                double dz = p[2] / p[3];
                double g = this.gnarl[0] * 0.45;
                dx += (random.nextDouble() - 0.5) * g;
                dy += (random.nextDouble() - 0.5) * g;
                dz += (random.nextDouble() - 0.5) * g;
                double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (len < 1e-6) {
                    continue;
                }
                Node child = new Node(n.x + dx / len * seg, n.y + dy / len * seg, n.z + dz / len * seg, i);
                if (child.y < 0.5 || this.hasCloseChild(nodes, before, i, child)) {
                    continue;
                }
                nodes.add(child);
                this.addToGrid(grid, child, nodes.size() - 1, influence);
            }
            if (nodes.size() == before) {
                break;
            }
            // Attractors reached by a branch are used up
            double killSq = kill * kill;
            attractors.removeIf(a -> {
                int cx = (int) Math.floor(a[0] / influence);
                int cy = (int) Math.floor(a[1] / influence);
                int cz = (int) Math.floor(a[2] / influence);
                for (int ox = -1; ox <= 1; ox++) {
                    for (int oy = -1; oy <= 1; oy++) {
                        for (int oz = -1; oz <= 1; oz++) {
                            List<Integer> cell = grid.get(BlockPos.asLong(cx + ox, cy + oy, cz + oz));
                            if (cell == null) {
                                continue;
                            }
                            for (int i : cell) {
                                Node n = nodes.get(i);
                                if (sq(n.x - a[0]) + sq(n.y - a[1]) + sq(n.z - a[2]) < killSq) {
                                    return true;
                                }
                            }
                        }
                    }
                }
                return false;
            });
        }

        // ---- Pipe model: a branch is as thick as all the twigs it carries ----
        for (Node n : nodes) {
            if (n.parent >= 0) {
                nodes.get(n.parent).children++;
            }
        }
        double exponent = 2.4;
        double[] sum = new double[nodes.size()];
        for (int i = nodes.size() - 1; i >= 0; i--) {
            Node n = nodes.get(i);
            double r = n.children == 0 ? 1 : Math.pow(sum[i], 1 / exponent);
            n.radius = r;
            if (n.parent >= 0) {
                sum[n.parent] += Math.pow(r, exponent);
            }
        }
        double rootRaw = Math.max(1.0001, root.radius);
        double tip = 0.35;
        double trunkRadius = Math.max(0.5, this.trunk[0]);
        for (Node n : nodes) {
            n.radius = tip + (trunkRadius - tip) * (n.radius - 1) / (rootRaw - 1);
        }
        double flareHeight = trunkRadius * 3.5;
        for (Node n : nodes) {
            if (n.trunk && n.y < flareHeight) {
                n.radius *= 1 + this.flare[0] * 1.3 * sq(1 - n.y / flareHeight);
            }
        }

        // ---- Blocks ----
        BlockState logState = this.log.blocks().getFirst();
        LongSetCanvas placedLogs = new LongSetCanvas();
        for (int i = 1; i < nodes.size(); i++) {
            Node n = nodes.get(i);
            Node p = nodes.get(n.parent);
            this.capsule(canvas, placedLogs, bx + p.x, by + p.y, bz + p.z, p.radius, bx + n.x, by + n.y, bz + n.z, n.radius,
                logState, seed, false);
        }
        this.roots(canvas, placedLogs, bx, by, bz, trunkRadius, logState, random, seed);
        this.foliage(canvas, nodes, bx, by, bz, random, seed, leader);
    }

    // ---- Crown points ----

    private List<double[]> attractors(Random random, double h, double crownBase, double radius, double cx, double cz, long seed) {
        int count = (int) Math.max(30, this.density[0] * Math.max(1, Math.pow(h / 28, 1.6)));
        List<double[]> points = new ArrayList<>();
        // Clump centres: crowns made of several cloud-like masses look more natural than one even blob
        int clumpCount = 3 + (int) (h / 10);
        List<double[]> centres = new ArrayList<>();
        for (int tries = 0; centres.size() < clumpCount && tries < 2000; tries++) {
            double[] c = this.randomInCrown(random, h, crownBase, radius, cx, cz);
            if (c != null && this.insideCrown(c[0], c[1], c[2], h, crownBase, radius, cx, cz, seed, 0.75)) {
                centres.add(c);
            }
        }
        double clumpRadius = Math.max(2.5, radius * 0.45);
        for (int tries = 0; points.size() < count && tries < count * 60; tries++) {
            double[] p;
            if (!centres.isEmpty() && random.nextDouble() < this.clumps[0]) {
                double[] c = centres.get(random.nextInt(centres.size()));
                double u = random.nextDouble() * 2 - 1;
                double a = random.nextDouble() * Math.PI * 2;
                double r = clumpRadius * Math.cbrt(random.nextDouble());
                double s = Math.sqrt(1 - u * u);
                p = new double[] {c[0] + r * s * Math.cos(a), c[1] + r * u * 0.7, c[2] + r * s * Math.sin(a)};
            } else {
                p = this.randomInCrown(random, h, crownBase, radius, cx, cz);
            }
            if (p != null && this.insideCrown(p[0], p[1], p[2], h, crownBase, radius, cx, cz, seed, 1)) {
                points.add(p);
            }
        }
        return points;
    }

    private double[] randomInCrown(Random random, double h, double crownBase, double radius, double cx, double cz) {
        double spread = radius * 1.6 + 2;
        return new double[] {cx + (random.nextDouble() * 2 - 1) * spread, crownBase * 0.6 + random.nextDouble() * (h - crownBase * 0.6 + 2),
            cz + (random.nextDouble() * 2 - 1) * spread};
    }

    private boolean insideCrown(double x, double y, double z, double h, double crownBase, double radius, double cx, double cz,
                                long seed, double scale) {
        double rx = x - cx;
        double rz = z - cz;
        double radial = Math.sqrt(rx * rx + rz * rz);
        double hh = Math.max(1, (h - crownBase) / 2);
        double centreY = crownBase + hh;
        double wobble = 1 + 0.22 * Fx.noise(x / 6.0, y / 6.0, z / 6.0, seed + 40);
        double v;
        switch (this.shape[0]) {
            case 1 -> v = sq(radial / (radius * 0.65)) + sq((y - centreY) / hh);
            case 2 -> {
                double t = (y - crownBase) / (h - crownBase);
                if (t < 0 || t > 1) {
                    return false;
                }
                double allowed = radius * (1.05 - t) * (t < 0.08 ? 0.6 + t * 5 : 1);
                v = radial / Math.max(0.5, allowed);
            }
            case 3 -> {
                double cy = h - hh * 0.45;
                v = sq(radial / (radius * 1.45)) + sq((y - cy) / (hh * 0.45));
            }
            case 4, 5 -> {
                double cy = centreY - hh * 0.1;
                v = sq(radial / (radius * 1.3)) + sq((y - cy) / (hh * 0.85));
            }
            case 6 -> v = sq(radial / (radius * 0.4)) + sq((y - centreY) / hh);
            case 7 -> {
                // Layered: separate flat discs, like a cedar or a bonsai
                double t = (y - crownBase) / (h - crownBase);
                if (t < 0 || t > 1.05) {
                    return false;
                }
                int layers = 3 + (int) (h / 22);
                double phase = t * layers;
                double inLayer = phase - Math.floor(phase);
                double allowed = radius * 1.2 * (1.05 - t * 0.6);
                v = Math.max(radial / allowed, Math.abs(inLayer - 0.5) / 0.22);
            }
            default -> v = sq(radial / radius) + sq((y - centreY) / hh);
        }
        return v <= scale * wobble;
    }

    // ---- Wood ----

    /** Remembers which blocks are wood, so leaves never replace a branch. */
    private static final class LongSetCanvas {
        final it.unimi.dsi.fastutil.longs.LongOpenHashSet set = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    }

    private void capsule(Canvas canvas, LongSetCanvas wood, double ax, double ay, double az, double ra, double bx, double by,
                         double bz, double rb, BlockState log, long seed, boolean soil) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double lenSq = dx * dx + dy * dy + dz * dz;
        Direction.Axis axis = Math.abs(dy) >= Math.abs(dx) && Math.abs(dy) >= Math.abs(dz) ? Direction.Axis.Y
            : Math.abs(dx) >= Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z;
        BlockState state = log.hasProperty(BlockStateProperties.AXIS) ? log.setValue(BlockStateProperties.AXIS, axis) : log;
        double r = Math.max(ra, rb);
        if (r < 0.55) {
            // Thin twigs as a connected line of blocks
            Fx.line(ax, ay, az, bx, by, bz, (x, y, z, tt) -> this.putWood(canvas, wood, x, y, z, state, soil));
            return;
        }
        int x0 = (int) Math.floor(Math.min(ax, bx) - r - 1);
        int x1 = (int) Math.ceil(Math.max(ax, bx) + r + 1);
        int y0 = (int) Math.floor(Math.min(ay, by) - r - 1);
        int y1 = (int) Math.ceil(Math.max(ay, by) + r + 1);
        int z0 = (int) Math.floor(Math.min(az, bz) - r - 1);
        int z1 = (int) Math.ceil(Math.max(az, bz) + r + 1);
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    double px = x + 0.5 - ax;
                    double py = y + 0.5 - ay;
                    double pz = z + 0.5 - az;
                    double t = lenSq < 1e-9 ? 0 : Math.clamp((px * dx + py * dy + pz * dz) / lenSq, 0, 1);
                    double qx = px - dx * t;
                    double qy = py - dy * t;
                    double qz = pz - dz * t;
                    double rr = ra + (rb - ra) * t;
                    // Bark ridges on thick wood
                    if (rr > 2) {
                        rr += 0.35 * Fx.noise(x / 2.0, y / 5.0, z / 2.0, seed + 50);
                    }
                    if (qx * qx + qy * qy + qz * qz <= rr * rr) {
                        this.putWood(canvas, wood, x, y, z, state, soil);
                    }
                }
            }
        }
    }

    private void putWood(Canvas canvas, LongSetCanvas wood, int x, int y, int z, BlockState state, boolean soil) {
        long key = BlockPos.asLong(x, y, z);
        if (wood.set.contains(key)) {
            return;
        }
        BlockState current = canvas.get(x, y, z);
        boolean replaceable = current.isAir() || current.canBeReplaced() || current.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
            || (soil && (current.is(Blocks.GRASS_BLOCK) || current.is(Blocks.DIRT) || current.is(Blocks.PODZOL)
            || current.is(Blocks.COARSE_DIRT) || current.is(Blocks.MOSS_BLOCK) || current.is(Blocks.SAND) || current.is(Blocks.MUD)));
        if (!replaceable) {
            return;
        }
        wood.set.add(key);
        canvas.set(x, y, z, state);
    }

    private void roots(Canvas canvas, LongSetCanvas wood, double bx, double by, double bz, double trunkRadius, BlockState log,
                       Random random, long seed) {
        int count = this.roots[0];
        double baseAngle = random.nextDouble() * Math.PI * 2;
        for (int k = 0; k < count; k++) {
            double angle = baseAngle + k * Math.PI * 2 / count + (random.nextDouble() - 0.5) * 0.6;
            double length = trunkRadius * (1.5 + random.nextDouble() * 1.5) * (0.5 + this.rootLength[0] * 1.5) + 1.5;
            double r0 = Math.max(0.7, trunkRadius * (0.55 + random.nextDouble() * 0.2) * (1 + this.flare[0] * 0.3));
            double px = bx;
            double py = by + trunkRadius * 0.9;
            double pz = bz;
            double pr = r0;
            int steps = Math.max(3, (int) (length / 1.5));
            for (int s = 1; s <= steps; s++) {
                double t = s / (double) steps;
                double a = angle + 0.5 * Fx.noise(k * 3.1, t * 3, 0, seed + 60);
                double dist = (trunkRadius * 0.6 + length * t);
                double nx = bx + Math.cos(a) * dist;
                double nz = bz + Math.sin(a) * dist;
                // Roots arch out of the trunk and dive into the ground towards their end
                int ground = Build.groundOr(canvas, (int) Math.floor(nx), (int) Math.floor(by), (int) Math.floor(nz), 3, 6);
                // Thick buttress at the trunk that sinks into the ground and thins out
                double nr = r0 * Math.pow(1 - t, 1.2) + 0.45;
                double ny = Math.min(py, ground + 0.5 + nr * 0.7 * Math.sqrt(1 - t) - t * 1.8);
                this.capsule(canvas, wood, px, py, pz, Math.max(0.6, pr), nx, ny, nz, Math.max(0.6, nr), log, seed, true);
                px = nx;
                py = ny;
                pz = nz;
                pr = nr;
            }
        }
    }

    // ---- Leaves ----

    private void foliage(Canvas canvas, List<Node> nodes, double bx, double by, double bz, Random random, long seed, boolean leader) {
        List<BlockState> leafStates = new ArrayList<>();
        for (BlockState state : this.leaves.blocks()) {
            leafStates.add(state.hasProperty(BlockStateProperties.PERSISTENT) ? state.setValue(BlockStateProperties.PERSISTENT, true) : state);
        }
        if (leafStates.isEmpty() || this.leafDensity[0] <= 0) {
            return;
        }
        double size = Math.max(1, this.leafSize[0]);
        boolean weeping = this.shape[0] == WEEPING;
        // Weeping crowns hang curtains down a third of the tree
        int hang = this.hanging[0] + (weeping ? (int) Math.max(6, this.crownH * 0.35) : 0);
        for (int i = 0; i < nodes.size(); i++) {
            Node n = nodes.get(i);
            boolean tipNode = n.children == 0;
            boolean twig = !n.trunk && n.radius < 1.1;
            // Conifers carry needles along every branch and up the leader
            boolean needles = leader && n.y > this.crownBaseY - 1 && (!n.trunk || i % 2 == 0);
            if (!tipNode && !twig && !needles) {
                continue;
            }
            double r = size * (tipNode ? 0.85 + random.nextDouble() * 0.35 : 0.55 + random.nextDouble() * 0.2);
            this.clump(canvas, bx, by, bz, bx + n.x, by + n.y + (weeping ? -r * 0.3 : r * 0.15), bz + n.z, r, leafStates, seed, hang, random);
        }
        // Strands hanging from the underside of the crown, after all clumps so they start at the real bottom
        if (hang > 0) {
            double chance = weeping ? 0.45 : 0.18;
            for (long key : this.placedLeaves.toLongArray()) {
                int x = BlockPos.getX(key);
                int y = BlockPos.getY(key);
                int z = BlockPos.getZ(key);
                if (!canvas.air(x, y - 1, z) || Fx.rand(x, y - 1, z, seed + 72) > chance) {
                    continue;
                }
                int len = 1 + (int) ((0.35 + 0.65 * Fx.rand(x, y - 2, z, seed + 73)) * hang);
                for (int k = 1; k <= len && canvas.air(x, y - k, z); k++) {
                    canvas.set(x, y - k, z, this.leafState(leafStates, x, y - k, z, seed));
                }
            }
        }
        this.placedLeaves.clear();
    }

    private final it.unimi.dsi.fastutil.longs.LongOpenHashSet placedLeaves = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

    private void clump(Canvas canvas, double bx, double by, double bz, double cx, double cy, double cz, double r,
                       List<BlockState> states, long seed, int hang, Random random) {
        int reach = (int) Math.ceil(r * 1.35) + 1;
        int ix = (int) Math.floor(cx);
        int iy = (int) Math.floor(cy);
        int iz = (int) Math.floor(cz);
        double density = this.leafDensity[0];
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    int x = ix + dx;
                    int y = iy + dy;
                    int z = iz + dz;
                    double px = x + 0.5 - cx;
                    double py = (y + 0.5 - cy) * 1.35;
                    double pz = z + 0.5 - cz;
                    double d = Math.sqrt(px * px + py * py + pz * pz) / r;
                    d += 0.3 * Fx.noise(x / 2.6, y / 2.6, z / 2.6, seed + 70);
                    if (d > 1) {
                        continue;
                    }
                    // Solid inside, ragged at the edge
                    if (d > 0.55 && Fx.rand(x, y, z, seed + 71) > density * (1.25 - d)) {
                        continue;
                    }
                    if (!canvas.air(x, y, z) && !(canvas.get(x, y, z).getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)) {
                        continue;
                    }
                    // Trimmed to the crown shape, so cones, discs and columns stay crisp
                    if (!this.insideCrown(x + 0.5 - bx, y + 0.5 - by, z + 0.5 - bz, this.crownH, this.crownBaseY, this.crownR,
                        this.crownCx, this.crownCz, this.crownSeed, 1.25)) {
                        continue;
                    }
                    canvas.set(x, y, z, this.leafState(states, x, y, z, seed));
                    this.placedLeaves.add(BlockPos.asLong(x, y, z));
                }
            }
        }
    }

    private BlockState leafState(List<BlockState> states, int x, int y, int z, long seed) {
        if (states.size() == 1) {
            return states.getFirst();
        }
        double v = Fx.fbm(x / 7.0, y / 7.0, z / 7.0, seed + 80, 2) * 0.5 + 0.5 + (Fx.rand(x, y, z, seed + 81) - 0.5) * 0.3;
        return states.get(Math.clamp((int) (v * states.size()), 0, states.size() - 1));
    }

    // ---- Helpers ----

    private double nearestDistance(List<double[]> points, double x, double y, double z) {
        double best = Double.MAX_VALUE;
        for (double[] p : points) {
            best = Math.min(best, sq(p[0] - x) + sq(p[1] - y) + sq(p[2] - z));
        }
        return Math.sqrt(best);
    }

    private void addToGrid(Long2ObjectOpenHashMap<List<Integer>> grid, Node n, int index, double cell) {
        long key = BlockPos.asLong((int) Math.floor(n.x / cell), (int) Math.floor(n.y / cell), (int) Math.floor(n.z / cell));
        grid.computeIfAbsent(key, k -> new ArrayList<>()).add(index);
    }

    /** Stops a node from growing the same child twice when two attractors pull it equally. */
    private boolean hasCloseChild(List<Node> nodes, int from, int parent, Node child) {
        for (int i = from; i < nodes.size(); i++) {
            Node n = nodes.get(i);
            if (n.parent == parent && sq(n.x - child.x) + sq(n.y - child.y) + sq(n.z - child.z) < 0.25) {
                return true;
            }
        }
        return false;
    }

    private static double sq(double v) {
        return v * v;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("tree_builder.shape", this.shape, SHAPE_KEYS, "tree_builder.shape.");
        changed |= ImGui.sliderInt(t("tree_builder.height"), this.height, 6, 120);
        changed |= ImGui.sliderFloat(t("tree_builder.crown_width"), this.crownWidth, 0.2f, 1.6f, "%.2f");
        changed |= ImGui.sliderFloat(t("tree_builder.crown_start"), this.crownStart, 0.1f, 0.85f, "%.2f");
        ImGuiHelper.separatorWithText(t("tree_builder.wood"));
        changed |= ImGui.sliderFloat(t("tree_builder.trunk"), this.trunk, 0.5f, 10f, "%.1f");
        changed |= ImGui.sliderFloat(t("tree_builder.flare"), this.flare, 0f, 1.5f, "%.2f");
        changed |= ImGui.sliderInt(t("tree_builder.roots"), this.roots, 0, 14);
        if (this.roots[0] > 0) {
            changed |= ImGui.sliderFloat(t("tree_builder.root_length"), this.rootLength, 0f, 1.5f, "%.2f");
        }
        changed |= ImGui.sliderFloat(t("tree_builder.lean"), this.lean, 0f, 35f, "%.0f°");
        changed |= ImGui.sliderFloat(t("tree_builder.gnarl"), this.gnarl, 0f, 1.5f, "%.2f");
        ImGuiHelper.separatorWithText(t("tree_builder.branches"));
        changed |= ImGui.sliderInt(t("tree_builder.density"), this.density, 50, 3000);
        changed |= ImGui.sliderFloat(t("tree_builder.clumps"), this.clumps, 0f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("tree_builder.segment"), this.segment, 1f, 4f, "%.1f");
        changed |= ImGui.sliderFloat(t("tree_builder.tropism"), this.tropism, -1f, 1f, "%.2f");
        ImGuiHelper.separatorWithText(t("tree_builder.leaves"));
        changed |= ImGui.sliderFloat(t("tree_builder.leaf_size"), this.leafSize, 0f, 8f, "%.1f");
        changed |= ImGui.sliderFloat(t("tree_builder.leaf_density"), this.leafDensity, 0f, 1f, "%.2f");
        changed |= ImGui.sliderInt(t("tree_builder.hanging"), this.hanging, 0, 12);
        ImGui.text(t("tree_builder.log_block"));
        changed |= this.log.display(t("gradient.add_block"));
        ImGui.text(t("tree_builder.leaf_blocks"));
        changed |= this.leaves.display(t("gradient.add_block"));
        changed |= Dice.slider(t("weather.variant"), this.variant, 1, 999);
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Shape", this.shape[0]);
        tag.putInt("Height", this.height[0]);
        tag.putFloat("CrownWidth", this.crownWidth[0]);
        tag.putFloat("CrownStart", this.crownStart[0]);
        tag.putFloat("Trunk", this.trunk[0]);
        tag.putFloat("Flare", this.flare[0]);
        tag.putInt("Roots", this.roots[0]);
        tag.putFloat("RootLength", this.rootLength[0]);
        tag.putFloat("Lean", this.lean[0]);
        tag.putFloat("Gnarl", this.gnarl[0]);
        tag.putInt("Density", this.density[0]);
        tag.putFloat("Clumps", this.clumps[0]);
        tag.putFloat("Segment", this.segment[0]);
        tag.putFloat("Tropism", this.tropism[0]);
        tag.putFloat("LeafSize", this.leafSize[0]);
        tag.putFloat("LeafDensity", this.leafDensity[0]);
        tag.putInt("Hanging", this.hanging[0]);
        this.log.write(tag, "Log");
        this.leaves.write(tag, "Leaves");
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.shape[0] = Math.clamp(tag.getIntOr("Shape", 0), 0, SHAPE_KEYS.length - 1);
        this.height[0] = Math.clamp(tag.getIntOr("Height", 28), 6, 120);
        this.crownWidth[0] = tag.getFloatOr("CrownWidth", 0.7f);
        this.crownStart[0] = tag.getFloatOr("CrownStart", 0.4f);
        this.trunk[0] = tag.getFloatOr("Trunk", 1.6f);
        this.flare[0] = tag.getFloatOr("Flare", 0.5f);
        this.roots[0] = Math.clamp(tag.getIntOr("Roots", 5), 0, 14);
        this.rootLength[0] = tag.getFloatOr("RootLength", 0.5f);
        this.lean[0] = tag.getFloatOr("Lean", 0f);
        this.gnarl[0] = tag.getFloatOr("Gnarl", 0.35f);
        this.density[0] = Math.clamp(tag.getIntOr("Density", 600), 50, 3000);
        this.clumps[0] = tag.getFloatOr("Clumps", 0.5f);
        this.segment[0] = tag.getFloatOr("Segment", 2f);
        this.tropism[0] = tag.getFloatOr("Tropism", 0.15f);
        this.leafSize[0] = tag.getFloatOr("LeafSize", 3.2f);
        this.leafDensity[0] = tag.getFloatOr("LeafDensity", 0.75f);
        this.hanging[0] = Math.clamp(tag.getIntOr("Hanging", 0), 0, 12);
        this.log.read(tag, "Log");
        this.leaves.read(tag, "Leaves");
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 999);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }
}
