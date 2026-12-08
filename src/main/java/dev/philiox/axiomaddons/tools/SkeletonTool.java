package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Giant skeletons of dragons, sea serpents, whales, dinosaurs, giants and mammoths. The bones are built from
 * capsules, rib arcs and a hollow skull with eye sockets and teeth, in bone, fossil, obsidian, crystal, ice or gold.
 * Standing, lying on the side or half buried: whatever ends up inside the ground stays hidden, so the skeleton
 * seems to break out of it. The head points the way you looked when you clicked.
 */
public class SkeletonTool extends PointEditTool {

    private static final String[] CREATURE_KEYS = {"dragon", "serpent", "whale", "dinosaur", "giant", "mammoth"};
    private static final int DRAGON = 0;
    private static final int SERPENT = 1;
    private static final int WHALE = 2;
    private static final int DINOSAUR = 3;
    private static final int GIANT = 4;
    private static final int MAMMOTH = 5;

    private static final String[] POSE_KEYS = {"standing", "lying", "buried"};
    private static final int LYING = 1;
    private static final int BURIED = 2;

    private static final String[] MATERIAL_KEYS = {"bone", "fossil", "obsidian", "crystal", "ice", "gold"};

    private static final int BONE = 0;
    private static final int JOINT = 1;
    private static final int TOOTH = 2;
    private static final int HORN = 3;

    private final int[] creature = {DRAGON};
    private final int[] pose = {0};
    private final int[] material = {0};
    private final float[] size = {1.0f};
    private final float[] burial = {0.4f};
    private final float[] weathering = {0.2f};
    private boolean wings = true;
    private final int[] variant = {1};

    private Long2IntOpenHashMap voxels;
    private double s;

    @Override
    protected String id() {
        return "skeleton";
    }

    @Override
    public String name() {
        return t("tool.skeleton");
    }

    @Override
    public char iconChar() {
        return AddonIcons.SKELETON;
    }

    @Override
    protected String historyKey() {
        return "history.skeleton";
    }

    // ---- Local building: f forward (to the head), y up, w to the side ----

    private void put(int f, int y, int w, int kind, int axis) {
        long key = BlockPos.asLong(f, y, w);
        int old = this.voxels.getOrDefault(key, -1);
        // Joints and teeth win over plain bone
        if (old < 0 || (old >> 2) == BONE) {
            this.voxels.put(key, kind << 2 | axis);
        }
    }

    /** A bone from a to b with the given radius (in blocks, before scaling). */
    private void bone(double f1, double y1, double w1, double f2, double y2, double w2, double radius, int kind) {
        double df = f2 - f1;
        double dy = y2 - y1;
        double dw = w2 - w1;
        double length = Math.sqrt(df * df + dy * dy + dw * dw);
        int axis = Math.abs(dy) >= Math.abs(df) && Math.abs(dy) >= Math.abs(dw) ? 1 : Math.abs(df) >= Math.abs(dw) ? 0 : 2;
        int steps = Math.max(1, (int) Math.ceil(length * 2));
        double r = radius * this.s;
        int ri = (int) Math.ceil(r);
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double cf = f1 + df * t;
            double cy = y1 + dy * t;
            double cw = w1 + dw * t;
            if (r < 0.75) {
                this.put((int) Math.floor(cf), (int) Math.floor(cy), (int) Math.floor(cw), kind, axis);
                continue;
            }
            for (int a = -ri; a <= ri; a++) {
                for (int b = -ri; b <= ri; b++) {
                    for (int c = -ri; c <= ri; c++) {
                        if (a * a + b * b + c * c <= r * r + 0.5) {
                            this.put((int) Math.floor(cf) + a, (int) Math.floor(cy) + b, (int) Math.floor(cw) + c, kind, axis);
                        }
                    }
                }
            }
        }
        // Knobby ends
        if (r >= 0.75 && kind == BONE) {
            this.ball(f1, y1, w1, radius * 1.35, JOINT);
            this.ball(f2, y2, w2, radius * 1.35, JOINT);
        }
    }

    private void ball(double f, double y, double w, double radius, int kind) {
        double r = Math.max(0.6, radius * this.s);
        int ri = (int) Math.ceil(r);
        for (int a = -ri; a <= ri; a++) {
            for (int b = -ri; b <= ri; b++) {
                for (int c = -ri; c <= ri; c++) {
                    if (a * a + b * b + c * c <= r * r) {
                        this.put((int) Math.floor(f) + a, (int) Math.floor(y) + b, (int) Math.floor(w) + c, kind, 1);
                    }
                }
            }
        }
    }

    /** A chain of bones through the points (f, y, w triples). */
    private void chain(double radius, double... p) {
        for (int i = 0; i + 5 < p.length; i += 3) {
            this.bone(p[i], p[i + 1], p[i + 2], p[i + 3], p[i + 4], p[i + 5], radius, BONE);
        }
    }

    /** A pair of ribs hanging from the spine at (f, y, w), curving out to the sides and down. */
    private void ribs(double f, double y, double w, double radius, double sweep) {
        int steps = Math.max(8, (int) (radius * 3));
        for (int side = -1; side <= 1; side += 2) {
            double pf = f;
            double py = y;
            double pw = w;
            for (int i = 1; i <= steps; i++) {
                double a = i / (double) steps * Math.PI * 0.86;
                double nf = f - Math.sin(a * 0.5) * radius * sweep;
                double ny = y - radius * 0.95 * (1 - Math.cos(a));
                double nw = w + side * radius * Math.sin(a) * 0.9;
                this.bone(pf, py, pw, nf, ny, nw, 0.3, BONE);
                pf = nf;
                py = ny;
                pw = nw;
            }
        }
    }

    /** A hollow skull: an egg shaped shell with eye sockets, a jaw and teeth. */
    private void skull(double f, double y, double w, double rf, double ry, double rw, boolean teeth, boolean horns) {
        int bf = (int) Math.ceil(rf);
        int by = (int) Math.ceil(ry);
        int bw = (int) Math.ceil(rw);
        for (int a = -bf; a <= bf; a++) {
            for (int b = -by; b <= by; b++) {
                for (int c = -bw; c <= bw; c++) {
                    // Narrower towards the snout
                    double taper = 1 - Math.max(0, a / rf) * 0.45;
                    double d = Build.sq(a / rf) + Build.sq(b / (ry * taper)) + Build.sq(c / (rw * taper));
                    double inner = Build.sq(a / Math.max(0.5, rf - 1.3)) + Build.sq(b / Math.max(0.5, ry * taper - 1.3))
                        + Build.sq(c / Math.max(0.5, rw * taper - 1.3));
                    if (d <= 1 && (inner > 1 || rf < 2.5)) {
                        this.put((int) Math.floor(f) + a, (int) Math.floor(y) + b, (int) Math.floor(w) + c, BONE, 0);
                    }
                }
            }
        }
        // Eye sockets
        double er = Math.max(0.8, Math.min(ry, rw) * 0.38);
        for (int side = -1; side <= 1; side += 2) {
            double ef = f + rf * 0.1;
            double ey = y + ry * 0.35;
            double ew = w + side * rw * 0.62;
            int ri = (int) Math.ceil(er);
            for (int a = -ri; a <= ri; a++) {
                for (int b = -ri; b <= ri; b++) {
                    for (int c = -ri; c <= ri; c++) {
                        if (a * a + b * b + c * c <= er * er) {
                            this.voxels.remove(BlockPos.asLong((int) Math.floor(ef) + a, (int) Math.floor(ey) + b, (int) Math.floor(ew) + c));
                        }
                    }
                }
            }
            if (horns) {
                this.bone(f - rf * 0.6, y + ry * 0.7, w + side * rw * 0.5, f - rf * 1.6, y + ry * 1.8, w + side * rw * 1.1, 0.5, HORN);
                this.bone(f - rf * 1.6, y + ry * 1.8, w + side * rw * 1.1, f - rf * 2.3, y + ry * 2.0, w + side * rw * 0.9, 0.3, HORN);
            }
        }
        // Lower jaw, slightly open
        for (int side = -1; side <= 1; side += 2) {
            this.bone(f - rf * 0.7, y - ry * 0.5, w + side * rw * 0.6, f + rf * 1.05, y - ry * 1.15, w + side * rw * 0.3, 0.35, BONE);
        }
        if (teeth) {
            int count = Math.max(2, (int) (rf * 1.2));
            for (int i = 0; i < count; i++) {
                double tf = f + rf * (0.15 + 0.8 * i / count);
                for (int side = -1; side <= 1; side += 2) {
                    double tw = w + side * rw * (0.55 - 0.25 * i / count);
                    this.put((int) Math.floor(tf), (int) Math.floor(y - ry * 0.75), (int) Math.floor(tw), TOOTH, 1);
                }
            }
        }
    }

    // ---- Creatures ----

    private void dragon(double s) {
        double hip = 8 * s;
        // Tail with a wave, back, neck and head
        double[] spine = new double[3 * 14];
        for (int i = 0; i < 8; i++) {
            double t = i / 7.0;
            spine[i * 3] = -26 * s + t * 20 * s;
            spine[i * 3 + 1] = 2 * s + t * (hip - 2 * s);
            spine[i * 3 + 2] = Math.sin(t * Math.PI * 1.5) * 4 * s * (1 - t);
        }
        double[] front = {0, hip + 0.5 * s, 0, 6 * s, hip + 1 * s, 0, 11 * s, hip + 5 * s, 0, 14 * s, hip + 9 * s, 0,
            17 * s, hip + 11 * s, 0, 20 * s, hip + 11 * s, 0};
        System.arraycopy(front, 0, spine, 24, front.length);
        this.chain(0.55, spine);
        for (double f = -4 * s; f <= 6 * s; f += Math.max(1.5, 1.6 * s)) {
            double r = 4.2 * s * (1 - Build.sq((f - 1 * s) / (7 * s)) * 0.5);
            this.ribs(f, hip + 0.5 * s, 0, r, 0.25);
        }
        for (int side = -1; side <= 1; side += 2) {
            // Hind leg: hip, knee forward, ankle back, foot
            this.chain(0.55, -5 * s, hip, side * 2.5 * s, -3 * s, hip * 0.5, side * 3.5 * s, -6 * s, 1.5 * s, side * 3.5 * s, -4 * s, 0, side * 3.5 * s);
            this.claws(-4 * s, 0, side * 3.5 * s, s);
            // Front leg
            this.chain(0.45, 5 * s, hip + 0.5 * s, side * 2.5 * s, 7 * s, hip * 0.5, side * 3.8 * s, 6 * s, 1.5 * s, side * 3.8 * s, 8 * s, 0, side * 3.8 * s);
            this.claws(8 * s, 0, side * 3.8 * s, s);
            if (this.wings) {
                // Arm up to the wrist, then four long fingers fanning out backwards
                double wf = 2 * s;
                double wy = hip + 10 * s;
                double ww = side * 12 * s;
                this.chain(0.45, 5 * s, hip + 1.5 * s, side * 2 * s, wf, wy, ww);
                double[][] tips = {{-10, 4, 23}, {-14, 8, 19}, {-16, 13, 14}, {-6, 1, 24}};
                for (double[] tip : tips) {
                    this.bone(wf, wy, ww, tip[0] * s, hip + tip[1] * s, side * tip[2] * s, 0.25, BONE);
                }
                this.bone(wf, wy, ww, wf + 1.5 * s, wy + 2 * s, ww + side * s, 0.3, HORN);
            }
        }
        this.skull(22.5 * s, hip + 11.5 * s, 0, 3.6 * s, 1.9 * s, 1.9 * s, true, true);
    }

    private void serpent(double s) {
        int n = 40;
        double[] spine = new double[3 * n];
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            spine[i * 3] = -30 * s + t * 52 * s;
            spine[i * 3 + 1] = 2.5 * s + Math.sin(t * Math.PI * 3) * 1.5 * s * t;
            spine[i * 3 + 2] = Math.sin(t * Math.PI * 2.4) * 7 * s * (1 - t * 0.6);
        }
        this.chain(0.5, spine);
        for (int i = 6; i < n - 4; i += 1) {
            double r = 2.6 * s * Math.sin(Math.PI * (i - 3) / (n - 4));
            if (r > 0.8) {
                this.ribs(spine[i * 3], spine[i * 3 + 1], spine[i * 3 + 2], r, 0.2);
            }
        }
        double hf = spine[(n - 1) * 3] + 2.5 * s;
        double hy = spine[(n - 1) * 3 + 1];
        double hw = spine[(n - 1) * 3 + 2];
        this.skull(hf, hy + 0.5 * s, hw, 3 * s, 1.5 * s, 1.8 * s, true, false);
        // Fin spikes along the back
        for (int i = 4; i < n - 3; i += 3) {
            this.bone(spine[i * 3], spine[i * 3 + 1], spine[i * 3 + 2], spine[i * 3] - 1.2 * s, spine[i * 3 + 1] + 2.4 * s, spine[i * 3 + 2], 0.2, HORN);
        }
    }

    private void whale(double s) {
        double back = 6 * s;
        this.chain(0.7, -24 * s, 2 * s, 0, -14 * s, back * 0.8, 0, -4 * s, back, 0, 6 * s, back, 0, 12 * s, back * 0.9, 0);
        for (double f = -6 * s; f <= 8 * s; f += Math.max(1.5, 1.7 * s)) {
            this.ribs(f, back, 0, 5.2 * s, 0.15);
        }
        this.skull(19 * s, back * 0.85, 0, 7.5 * s, 2.6 * s, 3.8 * s, false, false);
        // Long curved jaw bones under the skull
        for (int side = -1; side <= 1; side += 2) {
            this.chain(0.55, 12 * s, back * 0.45, side * 3 * s, 19 * s, back * 0.2, side * 3.6 * s, 27 * s, back * 0.4, side * 1.5 * s);
            // Flipper bones
            this.chain(0.4, 8 * s, back * 0.6, side * 3 * s, 7 * s, back * 0.2, side * 7 * s, 4 * s, 0.5 * s, side * 9 * s);
        }
        // Tail fluke
        this.bone(-24 * s, 2 * s, 0, -28 * s, 2 * s, 6 * s, 0.4, BONE);
        this.bone(-24 * s, 2 * s, 0, -28 * s, 2 * s, -6 * s, 0.4, BONE);
    }

    private void dinosaur(double s) {
        double hip = 12 * s;
        this.chain(0.6, -24 * s, 2 * s, 0, -16 * s, 6 * s, 0, -8 * s, 10 * s, 0, 0, hip, 0, 6 * s, hip + 1.5 * s, 0,
            10 * s, hip + 4 * s, 0, 12 * s, hip + 6 * s, 0);
        for (double f = 0; f <= 7 * s; f += Math.max(1.5, 1.5 * s)) {
            this.ribs(f, hip + 0.5 * s, 0, 3.6 * s, 0.3);
        }
        for (int side = -1; side <= 1; side += 2) {
            this.chain(0.75, 0, hip - 1 * s, side * 2.5 * s, 3 * s, hip * 0.5, side * 3 * s, -1.5 * s, 2 * s, side * 3 * s, 1.5 * s, 0, side * 3 * s);
            this.claws(1.5 * s, 0, side * 3 * s, s);
            // The tiny arms
            this.chain(0.3, 7 * s, hip + 1 * s, side * 2 * s, 8.5 * s, hip - 1.5 * s, side * 2.5 * s, 10 * s, hip - 1 * s, side * 2.2 * s);
        }
        this.skull(15.5 * s, hip + 6.5 * s, 0, 4.2 * s, 2.3 * s, 2 * s, true, false);
    }

    private void giant(double s) {
        // Always lies on its back
        double y = 1.5 * s;
        this.chain(0.6, 0, y, 0, 8 * s, y, 0, 16 * s, y, 0);
        for (double f = 6 * s; f <= 14 * s; f += Math.max(1.5, 1.6 * s)) {
            // Ribs arch up from the spine on the ground
            int steps = 12;
            for (int side = -1; side <= 1; side += 2) {
                double pf = f;
                double py = y;
                double pw = 0;
                for (int i = 1; i <= steps; i++) {
                    double a = i / (double) steps * Math.PI * 0.9;
                    double nf = f - Math.sin(a * 0.5) * 1.2 * s;
                    double ny = y + Math.sin(a) * 4 * s;
                    double nw = side * (1 - Math.cos(a)) * 2.6 * s;
                    this.bone(pf, py, pw, nf, ny, nw, 0.3, BONE);
                    pf = nf;
                    py = ny;
                    pw = nw;
                }
            }
        }
        this.ball(0, y + 0.5 * s, 0, 2.2, JOINT);
        for (int side = -1; side <= 1; side += 2) {
            this.chain(0.6, 15 * s, y, side * 4.5 * s, 8 * s, y, side * 9 * s, 1 * s, y, side * 10 * s);
            this.claws(0, y, side * 10 * s, s);
            this.chain(0.75, 0, y, side * 2.5 * s, -10 * s, y, side * 3.5 * s, -20 * s, y, side * 4 * s);
            this.bone(-20 * s, y, side * 4 * s, -22 * s, y + 2 * s, side * 4 * s, 0.5, BONE);
            this.bone(16 * s, y + 0.5 * s, 0, 15 * s, y + 0.5 * s, side * 4.5 * s, 0.45, BONE);
        }
        this.skull(20.5 * s, y + 3 * s, 0, 3.6 * s, 3.4 * s, 3.2 * s, true, false);
    }

    private void mammoth(double s) {
        double back = 13 * s;
        this.chain(0.7, -12 * s, back - 2 * s, 0, -4 * s, back, 0, 5 * s, back + 1 * s, 0, 9 * s, back - 1 * s, 0);
        for (double f = -6 * s; f <= 6 * s; f += Math.max(1.5, 1.6 * s)) {
            this.ribs(f, back, 0, 4.8 * s, 0.15);
        }
        for (int side = -1; side <= 1; side += 2) {
            this.chain(0.9, 5 * s, back - 2 * s, side * 3 * s, 5.5 * s, back * 0.45, side * 3.2 * s, 5 * s, 0, side * 3.2 * s);
            this.chain(0.9, -9 * s, back - 3 * s, side * 3 * s, -9.5 * s, back * 0.45, side * 3.2 * s, -9 * s, 0, side * 3.2 * s);
            // Tusks curling forward and up
            this.chain(0.6, 12 * s, back - 5 * s, side * 1.5 * s, 16 * s, back - 9 * s, side * 3.5 * s, 20.5 * s, back - 7 * s, side * 3 * s,
                21.5 * s, back - 3 * s, side * 1.2 * s);
        }
        this.skull(12.5 * s, back - 1 * s, 0, 3.4 * s, 3.4 * s, 2.8 * s, false, false);
        // Fix the tusk colour to the joint material
        for (Long2IntMap.Entry e : this.voxels.long2IntEntrySet()) {
            int f = BlockPos.getX(e.getLongKey());
            int y = BlockPos.getY(e.getLongKey());
            if (f > 14 * s && y < back - 2 * s) {
                e.setValue(HORN << 2 | (e.getIntValue() & 3));
            }
        }
    }

    private void claws(double f, double y, double w, double s) {
        for (int k = -1; k <= 1; k++) {
            this.bone(f, y, w, f + 1.8 * s, y, w + k * 0.9 * s, 0.2, HORN);
        }
    }

    // ---- Placing ----

    private Block[] materials() {
        return switch (this.material[0]) {
            case 1 -> new Block[] {Blocks.BONE_BLOCK, Blocks.TUFF, Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK};
            case 2 -> new Block[] {Blocks.POLISHED_BASALT, Blocks.CRYING_OBSIDIAN, Blocks.BLACKSTONE, Blocks.OBSIDIAN};
            case 3 -> new Block[] {Blocks.AMETHYST_BLOCK, Blocks.CALCITE, Blocks.AMETHYST_CLUSTER, Blocks.PURPUR_PILLAR};
            case 4 -> new Block[] {Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.ICE, Blocks.SNOW_BLOCK};
            case 5 -> new Block[] {Blocks.RAW_GOLD_BLOCK, Blocks.GOLD_BLOCK, Blocks.GOLD_BLOCK, Blocks.RAW_GOLD_BLOCK};
            default -> new Block[] {Blocks.BONE_BLOCK, Blocks.CALCITE, Blocks.QUARTZ_BLOCK, Blocks.BONE_BLOCK};
        };
    }

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        this.voxels = new Long2IntOpenHashMap();
        this.s = this.size[0];
        double s = this.size[0];
        switch (this.creature[0]) {
            case SERPENT -> this.serpent(s);
            case WHALE -> this.whale(s);
            case DINOSAUR -> this.dinosaur(s);
            case GIANT -> this.giant(s);
            case MAMMOTH -> this.mammoth(s);
            default -> this.dragon(s);
        }

        // Pose: lying turns it onto its side
        boolean lying = this.pose[0] == LYING && this.creature[0] != GIANT;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        Long2IntOpenHashMap posed = new Long2IntOpenHashMap();
        for (Long2IntMap.Entry e : this.voxels.long2IntEntrySet()) {
            int f = BlockPos.getX(e.getLongKey());
            int y = BlockPos.getY(e.getLongKey());
            int w = BlockPos.getZ(e.getLongKey());
            int axis = e.getIntValue() & 3;
            if (lying) {
                int ny = w;
                w = y;
                y = ny;
                axis = axis == 1 ? 2 : axis == 2 ? 1 : 0;
            }
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            posed.put(BlockPos.asLong(f, y, w), (e.getIntValue() & ~3) | axis);
        }
        if (posed.isEmpty()) {
            return;
        }
        // The lowest bones touch the ground
        int lift = -minY;
        if (this.pose[0] == BURIED) {
            lift -= (int) Math.round((maxY - minY) * this.burial[0]);
        }

        // Head points away from the player
        double dx = anchor.getX() + 0.5 - this.viewFrom.x;
        double dz = anchor.getZ() + 0.5 - this.viewFrom.z;
        Direction forward = Build.facing(dx, dz);
        Direction right = forward.getClockWise();
        Block[] mat = this.materials();
        long seed = this.variant[0] * 6151L;
        int baseY = anchor.getY() + 1;
        for (Long2IntMap.Entry e : posed.long2IntEntrySet()) {
            int f = BlockPos.getX(e.getLongKey());
            int y = BlockPos.getY(e.getLongKey()) + lift;
            int w = BlockPos.getZ(e.getLongKey());
            int kind = e.getIntValue() >> 2;
            int axis = e.getIntValue() & 3;
            int x = anchor.getX() + forward.getStepX() * f + right.getStepX() * w;
            int z = anchor.getZ() + forward.getStepZ() * f + right.getStepZ() * w;
            int wy = baseY + y;
            // Hidden in the ground
            if (canvas.solid(x, wy, z)) {
                continue;
            }
            // Broken off pieces
            if (Fx.rand(x, wy, z, seed) < this.weathering[0] * 0.22) {
                continue;
            }
            BlockState state;
            if (kind == TOOTH) {
                state = this.tooth(mat[2]);
            } else {
                Block block = kind == JOINT ? mat[1] : kind == HORN ? mat[3] : mat[0];
                if (kind == BONE && this.material[0] == 1 && Fx.rand(x, wy, z, seed + 1) < 0.25) {
                    block = Blocks.DIORITE;
                }
                state = block.defaultBlockState();
                Direction.Axis worldAxis = axis == 1 ? Direction.Axis.Y
                    : (axis == 0) == (forward.getAxis() == Direction.Axis.X) ? Direction.Axis.X : Direction.Axis.Z;
                state = Build.axis(state, worldAxis);
            }
            canvas.set(x, wy, z, state);
        }
        // Moss and vines on the old bones
        if (this.weathering[0] > 0.05) {
            for (Long2IntMap.Entry e : posed.long2IntEntrySet()) {
                int f = BlockPos.getX(e.getLongKey());
                int y = BlockPos.getY(e.getLongKey()) + lift;
                int w = BlockPos.getZ(e.getLongKey());
                int x = anchor.getX() + forward.getStepX() * f + right.getStepX() * w;
                int z = anchor.getZ() + forward.getStepZ() * f + right.getStepZ() * w;
                int wy = baseY + y;
                if (canvas.solid(x, wy, z) && canvas.air(x, wy + 1, z) && Fx.rand(x, wy, z, seed + 3) < this.weathering[0] * 0.35) {
                    canvas.set(x, wy + 1, z, Blocks.MOSS_CARPET.defaultBlockState());
                }
            }
        }
    }

    private BlockState tooth(Block block) {
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return state.setValue(BlockStateProperties.FACING, Direction.DOWN);
        }
        return state;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("skeleton.creature", this.creature, CREATURE_KEYS, "skeleton.creature.");
        changed |= TreeTool.combo("skeleton.pose", this.pose, POSE_KEYS, "skeleton.pose.");
        changed |= TreeTool.combo("skeleton.material", this.material, MATERIAL_KEYS, "skeleton.material.");
        changed |= ImGui.sliderFloat(t("skeleton.size"), this.size, 0.4f, 4.0f, "%.1f");
        if (this.pose[0] == BURIED) {
            changed |= ImGui.sliderFloat(t("skeleton.burial"), this.burial, 0.0f, 0.9f, "%.2f");
        }
        changed |= ImGui.sliderFloat(t("skeleton.weathering"), this.weathering, 0.0f, 1.0f, "%.2f");
        if (this.creature[0] == DRAGON && ImGui.checkbox(t("skeleton.wings"), this.wings)) {
            this.wings = !this.wings;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        ImGui.textWrapped(t("skeleton.hint"));
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Creature", this.creature[0]);
        tag.putInt("Pose", this.pose[0]);
        tag.putInt("Material", this.material[0]);
        tag.putFloat("Size", this.size[0]);
        tag.putFloat("Burial", this.burial[0]);
        tag.putFloat("Weathering", this.weathering[0]);
        tag.putBoolean("Wings", this.wings);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.creature[0] = Math.clamp(tag.getIntOr("Creature", DRAGON), 0, CREATURE_KEYS.length - 1);
        this.pose[0] = Math.clamp(tag.getIntOr("Pose", 0), 0, POSE_KEYS.length - 1);
        this.material[0] = Math.clamp(tag.getIntOr("Material", 0), 0, MATERIAL_KEYS.length - 1);
        this.size[0] = Math.clamp(tag.getFloatOr("Size", 1.0f), 0.4f, 4.0f);
        this.burial[0] = tag.getFloatOr("Burial", 0.4f);
        this.weathering[0] = tag.getFloatOr("Weathering", 0.2f);
        this.wings = tag.getBooleanOr("Wings", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
