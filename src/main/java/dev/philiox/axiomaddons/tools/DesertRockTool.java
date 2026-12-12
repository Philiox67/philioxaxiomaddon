package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Paints wind carved desert rock: natural arches, mushroom rocks on thin stems, balanced rocks, rounded inselbergs
 * with boulders at their foot, yardangs (streamlined ridges lying in the wind) and hoodoo pillars. Each formation
 * gets its own size between the smallest and largest height, shows horizontal sandstone bands and is roughened by
 * noise. Formations keep their distance from each other.
 */
public class DesertRockTool extends PaintBrushTool {

    private static final String[] FORM_KEYS = {"arch", "mushroom", "balanced", "inselberg", "yardangs", "hoodoo"};
    private static final int ARCH = 0;
    private static final int MUSHROOM = 1;
    private static final int BALANCED = 2;
    private static final int INSELBERG = 3;
    private static final int YARDANG = 4;
    private static final int HOODOO = 5;
    /** Footprint radius as a share of the height. */
    private static final double[] WIDTH = {0.9, 0.55, 0.45, 1.4, 1.6, 0.2};

    private static final String[] PALETTE_KEYS = {"sandstone", "red_rock", "badlands", "pale"};
    private static final Block[][] PALETTES = {
        {Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.YELLOW_TERRACOTTA,
            Blocks.SMOOTH_SANDSTONE, Blocks.WHITE_TERRACOTTA, Blocks.SANDSTONE},
        {Blocks.RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.ORANGE_TERRACOTTA, Blocks.RED_SANDSTONE, Blocks.RED_TERRACOTTA,
            Blocks.CUT_RED_SANDSTONE, Blocks.TERRACOTTA, Blocks.SMOOTH_RED_SANDSTONE},
        {Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.BROWN_TERRACOTTA, Blocks.RED_TERRACOTTA,
            Blocks.WHITE_TERRACOTTA, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.ORANGE_TERRACOTTA},
        {Blocks.SMOOTH_SANDSTONE, Blocks.CALCITE, Blocks.WHITE_TERRACOTTA, Blocks.SANDSTONE, Blocks.DIORITE,
            Blocks.SMOOTH_SANDSTONE, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.CALCITE},
    };
    private static final Block[] SANDS = {Blocks.SAND, Blocks.RED_SAND, Blocks.RED_SAND, Blocks.SAND};

    private final boolean[] forms = {true, true, true, false, true, true};
    private final int[] palette = {0};
    private final float[] amount = {0.3f};
    private final int[] minHeight = {8};
    private final int[] maxHeight = {18};
    private final float[] hole = {0.5f};
    private final float[] thickness = {0.5f};
    private final float[] rough = {0.4f};
    private final int[] bandHeight = {2};
    private final float[] wind = {90f};
    private boolean sandFoot = true;

    private final List<double[]> placed = new ArrayList<>();
    private long seed = 0;

    public DesertRockTool() {
        this.radius[0] = 10;
    }

    @Override
    protected String id() {
        return "desert_rocks";
    }

    @Override
    public String name() {
        return t("tool.desert_rocks");
    }

    @Override
    public char iconChar() {
        return AddonIcons.DESERT_ROCK;
    }

    @Override
    protected String historyKey() {
        return "history.desert_rocks";
    }

    @Override
    protected void startStroke() {
        this.placed.clear();
        this.seed = this.random.nextLong();
    }

    private BlockState band(int x, int y, int z) {
        Block[] colours = PALETTES[this.palette[0]];
        double warp = Fx.fbm(x * 0.02, 0, z * 0.02, this.seed, 2) * 3 + Fx.noise(x * 0.1, y * 0.05, z * 0.1, this.seed + 3) * 0.8;
        int layer = Math.floorDiv((int) Math.floor(y + warp), Math.max(1, this.bandHeight[0]));
        int index = Math.floorMod(layer * 5 + (int) (Fx.rand(layer, 0, 0, this.seed) * 3), colours.length);
        return colours[index].defaultBlockState();
    }

    @Override
    protected void touchColumn(Canvas canvas, int x, int z, double rel) {
        if (this.random.nextDouble() >= this.amount[0] * 0.012 * (1 - rel * 0.5)) {
            return;
        }
        List<Integer> enabled = new ArrayList<>();
        for (int i = 0; i < FORM_KEYS.length; i++) {
            if (this.forms[i]) {
                enabled.add(i);
            }
        }
        if (enabled.isEmpty()) {
            return;
        }
        int form = enabled.get(this.random.nextInt(enabled.size()));
        int low = Math.min(this.minHeight[0], this.maxHeight[0]);
        int high = Math.max(this.minHeight[0], this.maxHeight[0]);
        int height = low + this.random.nextInt(high - low + 1);
        double reach = Math.max(2, height * WIDTH[form] * (0.6 + this.thickness[0] * 0.8));
        for (double[] p : this.placed) {
            if (Math.sqrt(Build.sq(p[0] - x) + Build.sq(p[1] - z)) < reach + p[2] + 2) {
                return;
            }
        }
        int ground = groundNear(canvas, x, this.brushY, z, Math.max(4, this.radius[0]), Math.max(8, this.radius[0] * 2));
        if (ground == Integer.MIN_VALUE) {
            return;
        }
        this.placed.add(new double[] {x, z, reach});
        double angle;
        if (form == ARCH || form == YARDANG) {
            angle = Math.toRadians(this.wind[0]) + (this.random.nextDouble() - 0.5) * 0.5;
        } else {
            angle = this.random.nextDouble() * Math.PI * 2;
        }
        this.formation(canvas, form, x + 0.5, z + 0.5, ground, height, reach, angle);
    }

    /** Builds one formation standing on the ground at (cx, ground, cz). */
    private void formation(Canvas canvas, int form, double cx, double cz, int ground, int height, double reach, double angle) {
        double halfA = reach;
        double halfC = switch (form) {
            case ARCH -> reach * (0.3 + this.thickness[0] * 0.25);
            case YARDANG -> reach * 0.35;
            default -> reach;
        };
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        int r = (int) Math.ceil(Math.max(halfA, halfC)) + 1;
        long formSeed = this.random.nextLong();
        LongOpenHashSet footprint = new LongOpenHashSet();
        int bottom = ground - 2;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int x = (int) Math.floor(cx) + dx;
                int z = (int) Math.floor(cz) + dz;
                double px = x + 0.5 - cx;
                double pz = z + 0.5 - cz;
                double a = (px * cos + pz * sin) / halfA;
                double c = (-px * sin + pz * cos) / halfC;
                if (Math.abs(a) > 1.2 || Math.abs(c) > 1.2) {
                    continue;
                }
                for (int y = bottom; y <= ground + height; y++) {
                    double t = Math.max(0, (y - ground) / (double) height);
                    double n = Fx.fbm(x * 0.09, y * 0.09, z * 0.09, formSeed, 3) * this.rough[0];
                    boolean inside = switch (form) {
                        case ARCH -> this.arch(a, c, t, n, formSeed);
                        case MUSHROOM -> this.mushroom(a, c, t, n);
                        case BALANCED -> this.balanced(a, c, t, n);
                        case INSELBERG -> this.inselberg(a, c, t, n);
                        case YARDANG -> this.yardang(a, c, t, n);
                        default -> this.hoodoo(a, c, t, n);
                    };
                    if (inside) {
                        canvas.set(x, y, z, this.band(x, y, z));
                        if (y <= ground + 1) {
                            footprint.add(BlockPos.asLong(x, 0, z));
                        }
                    }
                }
            }
        }
        if (form == INSELBERG) {
            this.boulders(canvas, cx, cz, ground, halfA, height);
        }
        if (this.sandFoot && !footprint.isEmpty()) {
            this.sandAtFoot(canvas, footprint, ground, height);
        }
    }

    // ---- Shapes in local coordinates: a along the formation, c across, t height 0..1 ----

    /** A rock fin with an opening through it, the ends sloping down to the ground. */
    private boolean arch(double a, double c, double t, double n, long seed) {
        double abs = Math.abs(a);
        double top = Math.min(1, (1 - abs) * 3.2) * (0.9 + 0.1 * Fx.noise(a * 3, 0, 0, seed + 1));
        if (t > top + n * 0.15) {
            return false;
        }
        double half = (0.6 + this.thickness[0] * 0.4) * (1 - t * 0.35) * (1 - abs * 0.3);
        if (Math.abs(c) > half + n * 0.25) {
            return false;
        }
        double holeW = 0.2 + this.hole[0] * 0.45;
        double holeH = Math.min(top - 0.18, 0.3 + this.hole[0] * 0.5);
        if (holeH > 0.05 && Build.sq(a / holeW) + Build.sq(t / holeH) < 1 + n * 0.4) {
            return false;
        }
        return true;
    }

    /** A wide flat cap on a stem that the wind has worn thin near the top. */
    private boolean mushroom(double a, double c, double t, double n) {
        double r = Math.sqrt(a * a + c * c);
        double capStart = 0.55 + (1 - this.thickness[0]) * 0.15;
        if (t < capStart) {
            double rel = t / capStart;
            double stem = (0.3 + this.thickness[0] * 0.15) * (1 - 0.55 * rel * rel) + 0.06 * (1 - rel);
            return r < stem + n * 0.12;
        }
        double mid = (capStart + 1) / 2;
        double rel = (t - mid) / ((1 - capStart) / 2);
        double cap = Math.sqrt(Math.max(0, 1 - rel * rel * rel * rel)) * (0.75 + this.hole[0] * 0.25);
        return r < cap + n * 0.15;
    }

    /** A tapering pillar with a big boulder resting on a thin neck. */
    private boolean balanced(double a, double c, double t, double n) {
        double r = Math.sqrt(a * a + c * c);
        double pillarTop = 0.5 + (1 - this.hole[0]) * 0.1;
        if (t < pillarTop) {
            return r < (0.4 + this.thickness[0] * 0.2) * (1 - t * 0.4) + n * 0.1;
        }
        if (t < pillarTop + 0.05) {
            return r < 0.18 + n * 0.05;
        }
        double centre = (pillarTop + 0.05 + 1) / 2;
        double radiusT = (1 - pillarTop - 0.05) / 2;
        double size = 0.75 + this.hole[0] * 0.25;
        return Build.sq(a / size) + Build.sq(c / size) + Build.sq((t - centre) / radiusT) < 1 + n * 0.3;
    }

    /** A rounded dome of bare rock rising steeply out of the plain. */
    private boolean inselberg(double a, double c, double t, double n) {
        double r = Math.sqrt(a * a + c * c) * (1 + n * 0.25);
        if (r >= 1) {
            return false;
        }
        double p = 1.6 + this.thickness[0] * 2.4;
        return t <= Math.pow(1 - Math.pow(r, p), 1 / p);
    }

    /** A teardrop ridge: blunt and high into the wind, tapering away behind. */
    private boolean yardang(double a, double c, double t, double n) {
        double s = (a + 1) / 2;
        if (s < 0 || s > 1) {
            return false;
        }
        double w = s < 0.15 ? Math.sqrt(s / 0.15) : Math.pow(1 - (s - 0.15) / 0.85, 0.7);
        if (Math.abs(c) >= w + n * 0.15) {
            return false;
        }
        double h = s < 0.18 ? 1 : Math.pow(1 - (s - 0.18) / 0.82, 1.2);
        double across = 1 - Build.sq(c / Math.max(0.05, w));
        return t <= h * Math.sqrt(Math.max(0, across)) + n * 0.08;
    }

    /** A thin pillar with bulges and a harder cap stone. */
    private boolean hoodoo(double a, double c, double t, double n) {
        double r = Math.sqrt(a * a + c * c);
        double bulge = 0.75 + 0.25 * Math.sin(t * Math.PI * 3 + n * 4);
        double width = (0.55 + this.thickness[0] * 0.35) * bulge * (1 - t * 0.25);
        if (t > 0.88) {
            width = 0.95;
        }
        return r < width + n * 0.15;
    }

    /** Rounded boulders that broke off a dome, lying around its foot. */
    private void boulders(Canvas canvas, double cx, double cz, int ground, double reach, int height) {
        int count = 3 + this.random.nextInt(4) + (int) (this.rough[0] * 4);
        for (int i = 0; i < count; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2;
            double dist = reach * (0.95 + this.random.nextDouble() * 0.35);
            double bx = cx + Math.cos(angle) * dist;
            double bz = cz + Math.sin(angle) * dist;
            double radius = 1 + this.random.nextDouble() * Math.max(1, height * 0.12);
            int by0 = groundNear(canvas, (int) Math.floor(bx), ground, (int) Math.floor(bz), 3, 6);
            if (by0 == Integer.MIN_VALUE) {
                continue;
            }
            double by = by0 + radius * 0.6;
            int r = (int) Math.ceil(radius);
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.sqrt(dx * dx + dy * dy * 1.4 + dz * dz) > radius) {
                            continue;
                        }
                        int x = (int) Math.floor(bx) + dx;
                        int y = (int) Math.floor(by) + dy;
                        int z = (int) Math.floor(bz) + dz;
                        if (canvas.free(x, y, z)) {
                            canvas.set(x, y, z, this.band(x, y, z));
                        }
                    }
                }
            }
        }
    }

    /** Wind blown sand piled against the rock, highest right at the wall. */
    private void sandAtFoot(Canvas canvas, LongOpenHashSet footprint, int ground, int height) {
        BlockState sand = SANDS[this.palette[0]].defaultBlockState();
        int reach = Math.clamp(height / 5, 2, 4);
        LongOpenHashSet done = new LongOpenHashSet();
        for (long key : footprint.toLongArray()) {
            int fx = BlockPos.getX(key);
            int fz = BlockPos.getZ(key);
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    int x = fx + dx;
                    int z = fz + dz;
                    long column = BlockPos.asLong(x, 0, z);
                    if (footprint.contains(column) || !done.add(column)) {
                        continue;
                    }
                    double nearest = Double.MAX_VALUE;
                    for (int ex = -reach; ex <= reach; ex++) {
                        for (int ez = -reach; ez <= reach; ez++) {
                            if (footprint.contains(BlockPos.asLong(x + ex, 0, z + ez))) {
                                nearest = Math.min(nearest, Math.sqrt(ex * ex + ez * ez));
                            }
                        }
                    }
                    if (nearest > reach) {
                        continue;
                    }
                    int pile = (int) Math.round((reach + 0.5 - nearest) * 0.7 + Fx.rand(x, 0, z, this.seed + 7) * 0.8);
                    int y0 = groundNear(canvas, x, ground, z, 2, 4);
                    if (y0 == Integer.MIN_VALUE) {
                        continue;
                    }
                    for (int y = y0 + 1; y <= y0 + pile; y++) {
                        if (canvas.free(x, y, z)) {
                            canvas.set(x, y, z, sand);
                        }
                    }
                }
            }
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        this.radiusSlider();
        ImGui.sliderFloat(t("desert_rocks.amount"), this.amount, 0.02f, 1f, "%.2f");
        ImGui.sliderInt(t("desert_rocks.min_height"), this.minHeight, 3, 64);
        ImGui.sliderInt(t("desert_rocks.max_height"), this.maxHeight, 3, 64);
        ImGuiHelper.separatorWithText(t("desert_rocks.forms"));
        for (int i = 0; i < FORM_KEYS.length; i++) {
            if (ImGui.checkbox(t("desert_rocks.form." + FORM_KEYS[i]), this.forms[i])) {
                this.forms[i] = !this.forms[i];
            }
            if (i % 2 == 0 && i + 1 < FORM_KEYS.length) {
                ImGui.sameLine(ImGui.getWindowSizeX() * 0.5f);
            }
        }
        ImGuiHelper.separatorWithText(t("desert_rocks.look"));
        TreeTool.combo("desert_rocks.palette", this.palette, PALETTE_KEYS, "desert_rocks.palette.");
        ImGui.sliderFloat(t("desert_rocks.thickness"), this.thickness, 0f, 1f, "%.2f");
        ImGui.sliderFloat(t("desert_rocks.hole"), this.hole, 0f, 1f, "%.2f");
        ImGui.sliderFloat(t("desert_rocks.rough"), this.rough, 0f, 1f, "%.2f");
        ImGui.sliderInt(t("desert_rocks.band_height"), this.bandHeight, 1, 8);
        ImGui.sliderFloat(t("desert_rocks.wind"), this.wind, 0f, 360f, "%.0f°");
        if (ImGui.checkbox(t("desert_rocks.sand_foot"), this.sandFoot)) {
            this.sandFoot = !this.sandFoot;
        }
        this.brushHint("desert_rocks.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        this.writeRadius(tag);
        for (int i = 0; i < FORM_KEYS.length; i++) {
            tag.putBoolean("Form_" + FORM_KEYS[i], this.forms[i]);
        }
        tag.putInt("Palette", this.palette[0]);
        tag.putFloat("Amount", this.amount[0]);
        tag.putInt("MinHeight", this.minHeight[0]);
        tag.putInt("MaxHeight", this.maxHeight[0]);
        tag.putFloat("Hole", this.hole[0]);
        tag.putFloat("Thickness", this.thickness[0]);
        tag.putFloat("Rough", this.rough[0]);
        tag.putInt("BandHeight", this.bandHeight[0]);
        tag.putFloat("Wind", this.wind[0]);
        tag.putBoolean("SandFoot", this.sandFoot);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.readRadius(tag, 10);
        boolean[] defaults = {true, true, true, false, true, true};
        for (int i = 0; i < FORM_KEYS.length; i++) {
            this.forms[i] = tag.getBooleanOr("Form_" + FORM_KEYS[i], defaults[i]);
        }
        this.palette[0] = Math.clamp(tag.getIntOr("Palette", 0), 0, PALETTE_KEYS.length - 1);
        this.amount[0] = Math.clamp(tag.getFloatOr("Amount", 0.3f), 0.02f, 1f);
        this.minHeight[0] = Math.clamp(tag.getIntOr("MinHeight", 8), 3, 64);
        this.maxHeight[0] = Math.clamp(tag.getIntOr("MaxHeight", 18), 3, 64);
        this.hole[0] = tag.getFloatOr("Hole", 0.5f);
        this.thickness[0] = tag.getFloatOr("Thickness", 0.5f);
        this.rough[0] = tag.getFloatOr("Rough", 0.4f);
        this.bandHeight[0] = Math.clamp(tag.getIntOr("BandHeight", 2), 1, 8);
        this.wind[0] = tag.getFloatOr("Wind", 90f);
        this.sandFoot = tag.getBooleanOr("SandFoot", true);
    }
}
