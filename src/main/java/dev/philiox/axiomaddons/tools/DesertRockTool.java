package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wind carved desert rock that fills the selection: a natural arch, a mushroom rock on a thin stem, a balanced rock,
 * a rounded inselberg with boulders at its foot, or a field of yardangs, long streamlined ridges lying in the wind.
 * The rock shows horizontal sandstone bands and its outline is roughened by noise. The bottom of the selection is
 * the ground, the top the highest rock.
 */
public class DesertRockTool extends SelectionEditTool {

    private static final String[] FORM_KEYS = {"arch", "mushroom", "balanced", "inselberg", "yardangs"};
    private static final int ARCH = 0;
    private static final int MUSHROOM = 1;
    private static final int BALANCED = 2;
    private static final int INSELBERG = 3;
    private static final int YARDANGS = 4;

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

    private final int[] form = {ARCH};
    private final int[] palette = {0};
    private final float[] hole = {0.5f};
    private final float[] thickness = {0.5f};
    private final float[] rough = {0.4f};
    private final int[] bandHeight = {2};
    private final float[] wind = {90f};
    private final float[] spacing = {14f};
    private boolean sandFoot = true;
    private final int[] variant = {1};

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

    private BlockState band(int x, int y, int z, long seed) {
        Block[] colours = PALETTES[this.palette[0]];
        double warp = Fx.fbm(x * 0.02, 0, z * 0.02, seed, 2) * 3 + Fx.noise(x * 0.1, y * 0.05, z * 0.1, seed + 3) * 0.8;
        int layer = Math.floorDiv((int) Math.floor(y + warp), Math.max(1, this.bandHeight[0]));
        int index = Math.floorMod(layer * 5 + (int) (Fx.rand(layer, 0, 0, seed) * 3), colours.length);
        return colours[index].defaultBlockState();
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        long seed = this.variant[0] * 3571L + 11;
        int sizeX = max.getX() - min.getX() + 1;
        int sizeZ = max.getZ() - min.getZ() + 1;
        int bottom = min.getY();
        int height = max.getY() - bottom + 1;
        boolean alongX = sizeX >= sizeZ;
        double cx = (min.getX() + max.getX() + 1) / 2.0;
        double cz = (min.getZ() + max.getZ() + 1) / 2.0;
        double halfA = (alongX ? sizeX : sizeZ) / 2.0;
        double halfC = (alongX ? sizeZ : sizeX) / 2.0;
        int[][] tops = new int[sizeX][sizeZ];

        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                int top = Integer.MIN_VALUE;
                double a = ((alongX ? x : z) + 0.5 - (alongX ? cx : cz)) / halfA;
                double c = ((alongX ? z : x) + 0.5 - (alongX ? cz : cx)) / halfC;
                double yardTop = this.form[0] == YARDANGS ? this.yardang(x, z, seed) : 0;
                for (int y = bottom; y <= max.getY(); y++) {
                    double t = height <= 1 ? 0 : (y - bottom) / (double) (height - 1);
                    double n = Fx.fbm(x * 0.09, y * 0.09, z * 0.09, seed + 5, 3) * this.rough[0];
                    boolean inside = switch (this.form[0]) {
                        case ARCH -> this.arch(a, c, t, n, x, z, seed);
                        case MUSHROOM -> this.mushroom(a, c, t, n);
                        case BALANCED -> this.balanced(a, c, t, n, halfA, halfC, height);
                        case INSELBERG -> this.inselberg(a, c, t, n);
                        default -> t <= yardTop + n * 0.08 && yardTop > 0.02;
                    };
                    if (inside && selection.contains(x, y, z)) {
                        canvas.set(x, y, z, this.band(x, y, z, seed));
                        top = y;
                    }
                }
                tops[x - min.getX()][z - min.getZ()] = top;
            }
        }
        if (this.form[0] == INSELBERG) {
            this.boulders(canvas, selection, min, max, cx, cz, halfA, halfC, alongX, seed);
        }
        if (this.sandFoot) {
            this.sandAtFoot(canvas, selection, min, max, tops, seed);
        }
    }

    /** A rock fin with an opening through it, the ends sloping down to the ground. */
    private boolean arch(double a, double c, double t, double n, int x, int z, long seed) {
        double abs = Math.abs(a);
        double top = Math.min(1, (1 - abs) * 3.2) * (0.9 + 0.1 * Fx.noise(a * 3, 0, 0, seed + 1));
        if (t > top + n * 0.15) {
            return false;
        }
        // The fin gets thinner towards the top
        double half = (0.35 + this.thickness[0] * 0.6) * (1 - t * 0.35) * (1 - abs * 0.3);
        if (Math.abs(c) > half + n * 0.25) {
            return false;
        }
        double holeW = 0.2 + this.hole[0] * 0.45;
        double holeH = Math.min(top - 0.18, 0.3 + this.hole[0] * 0.5);
        if (holeH > 0.05) {
            double e = Build.sq(a / holeW) + Build.sq(t / holeH);
            if (e < 1 + n * 0.4) {
                return false;
            }
        }
        return true;
    }

    /** A wide flat cap on a stem that the wind has worn thin near the top. */
    private boolean mushroom(double a, double c, double t, double n) {
        double r = Math.sqrt(a * a + c * c);
        double capStart = 0.55 + (1 - this.thickness[0]) * 0.15;
        if (t < capStart) {
            double rel = t / capStart;
            double stem = (0.25 + this.thickness[0] * 0.2) * (1 - 0.55 * rel * rel) + 0.06 * (1 - rel);
            return r < stem + n * 0.12;
        }
        double mid = (capStart + 1) / 2;
        double halfH = (1 - capStart) / 2;
        double rel = (t - mid) / halfH;
        double cap = Math.sqrt(Math.max(0, 1 - rel * rel * rel * rel)) * (0.75 + this.hole[0] * 0.25);
        return r < cap + n * 0.15;
    }

    /** A tapering pillar with a big boulder resting on a thin neck. */
    private boolean balanced(double a, double c, double t, double n, double halfA, double halfC, int height) {
        double r = Math.sqrt(a * a + c * c);
        double pillarTop = 0.5 + (1 - this.hole[0]) * 0.1;
        if (t < pillarTop) {
            return r < (0.22 + this.thickness[0] * 0.15) * (1 - t * 0.4) + n * 0.1;
        }
        if (t < pillarTop + 0.05) {
            return r < 0.1 + n * 0.05;
        }
        double centre = (pillarTop + 0.05 + 1) / 2;
        double radiusT = (1 - pillarTop - 0.05) / 2;
        double bx = 0.55 * (1 + n * 0.3);
        double e = Build.sq(a / bx) + Build.sq(c / bx) + Build.sq((t - centre) / radiusT);
        return e < 1 + n * 0.3;
    }

    /** A rounded dome of bare rock rising steeply out of the plain. */
    private boolean inselberg(double a, double c, double t, double n) {
        double r = Math.sqrt(a * a + c * c) * (1 + n * 0.25);
        if (r >= 1) {
            return false;
        }
        double p = 1.6 + this.thickness[0] * 2.4;
        double top = Math.pow(1 - Math.pow(r, p), 1 / p);
        return t <= top;
    }

    /** Height (0..1) of the yardang field at this column: teardrop ridges, blunt into the wind, tapering behind. */
    private double yardang(int x, int z, long seed) {
        double angle = Math.toRadians(this.wind[0]);
        double wx = Math.cos(angle);
        double wz = Math.sin(angle);
        double u = x * wx + z * wz;
        double v = -x * wz + z * wx;
        double spacing = Math.max(4, this.spacing[0]);
        double row = Math.floor(v / spacing);
        double local = v - (row + 0.5) * spacing;
        double length = spacing * (2.5 + this.thickness[0] * 2.5);
        double period = length * 1.35;
        double offset = Fx.rand((int) row, 0, 0, seed) * period;
        double segment = Math.floor((u + offset) / period);
        double s = ((u + offset) - segment * period) / length;
        if (s > 1) {
            return 0;
        }
        double jitter = Fx.rand((int) row, (int) segment, 0, seed + 1);
        double width = spacing * (0.25 + this.thickness[0] * 0.2) * (0.7 + jitter * 0.6);
        double w = s < 0.15 ? width * Math.sqrt(s / 0.15) : width * Math.pow(1 - (s - 0.15) / 0.85, 0.7);
        if (Math.abs(local) >= w || w <= 0) {
            return 0;
        }
        double h = s < 0.18 ? 1 : Math.pow(1 - (s - 0.18) / 0.82, 1.2);
        double across = 1 - Build.sq(local / w);
        return h * Math.sqrt(across) * (0.55 + jitter * 0.45);
    }

    /** Rounded boulders that broke off the dome, lying around its foot. */
    private void boulders(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max, double cx, double cz,
                          double halfA, double halfC, boolean alongX, long seed) {
        java.util.Random random = new java.util.Random(seed + 9);
        int count = 3 + random.nextInt(4) + (int) (this.rough[0] * 6);
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = 0.75 + random.nextDouble() * 0.25;
            double bx = cx + Math.cos(angle) * dist * (alongX ? halfA : halfC);
            double bz = cz + Math.sin(angle) * dist * (alongX ? halfC : halfA);
            double radius = 1 + random.nextDouble() * Math.max(1, Math.min(halfA, halfC) * 0.12);
            int ground = Build.groundOr(canvas, (int) Math.floor(bx), min.getY() + 2, (int) Math.floor(bz), 2, 4);
            double by = ground + radius * 0.6;
            int r = (int) Math.ceil(radius);
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        double d = Math.sqrt(dx * dx + dy * dy * 1.4 + dz * dz);
                        int x = (int) Math.floor(bx) + dx;
                        int y = (int) Math.floor(by) + dy;
                        int z = (int) Math.floor(bz) + dz;
                        if (d <= radius && selection.contains(x, y, z) && canvas.free(x, y, z)) {
                            canvas.set(x, y, z, this.band(x, y, z, seed));
                        }
                    }
                }
            }
        }
    }

    /** Wind blown sand piled against the rock, highest right at the wall. */
    private void sandAtFoot(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max, int[][] tops, long seed) {
        BlockState sand = SANDS[this.palette[0]].defaultBlockState();
        int sizeX = tops.length;
        int sizeZ = tops[0].length;
        int reach = 3;
        for (int i = 0; i < sizeX; i++) {
            for (int k = 0; k < sizeZ; k++) {
                if (tops[i][k] != Integer.MIN_VALUE) {
                    continue;
                }
                double nearest = Double.MAX_VALUE;
                for (int di = -reach; di <= reach; di++) {
                    for (int dk = -reach; dk <= reach; dk++) {
                        int ni = i + di;
                        int nk = k + dk;
                        if (ni >= 0 && nk >= 0 && ni < sizeX && nk < sizeZ && tops[ni][nk] != Integer.MIN_VALUE) {
                            nearest = Math.min(nearest, Math.sqrt(di * di + dk * dk));
                        }
                    }
                }
                if (nearest > reach) {
                    continue;
                }
                int x = min.getX() + i;
                int z = min.getZ() + k;
                int pile = (int) Math.round((reach + 0.5 - nearest) * 0.7 + Fx.rand(x, 0, z, seed + 7) * 0.8);
                int ground = Build.groundOr(canvas, x, min.getY(), z, 0, 3);
                for (int y = ground + 1; y <= ground + pile && y <= max.getY(); y++) {
                    if (selection.contains(x, y, z) && canvas.free(x, y, z)) {
                        canvas.set(x, y, z, sand);
                    }
                }
            }
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("desert_rocks.form", this.form, FORM_KEYS, "desert_rocks.form.");
        changed |= TreeTool.combo("desert_rocks.palette", this.palette, PALETTE_KEYS, "desert_rocks.palette.");
        switch (this.form[0]) {
            case ARCH -> changed |= ImGui.sliderFloat(t("desert_rocks.hole"), this.hole, 0f, 1f, "%.2f");
            case MUSHROOM -> changed |= ImGui.sliderFloat(t("desert_rocks.cap"), this.hole, 0f, 1f, "%.2f");
            case BALANCED -> changed |= ImGui.sliderFloat(t("desert_rocks.boulder"), this.hole, 0f, 1f, "%.2f");
            case YARDANGS -> {
                changed |= ImGui.sliderFloat(t("desert_rocks.wind"), this.wind, 0f, 360f, "%.0f°");
                changed |= ImGui.sliderFloat(t("desert_rocks.spacing"), this.spacing, 4f, 60f, "%.0f");
            }
            default -> {
            }
        }
        changed |= ImGui.sliderFloat(t(this.form[0] == INSELBERG ? "desert_rocks.steepness" : this.form[0] == YARDANGS
            ? "desert_rocks.length" : "desert_rocks.thickness"), this.thickness, 0f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("desert_rocks.rough"), this.rough, 0f, 1f, "%.2f");
        changed |= ImGui.sliderInt(t("desert_rocks.band_height"), this.bandHeight, 1, 8);
        if (ImGui.checkbox(t("desert_rocks.sand_foot"), this.sandFoot)) {
            this.sandFoot = !this.sandFoot;
            changed = true;
        }
        changed |= Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "desert_rocks.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Form", this.form[0]);
        tag.putInt("Palette", this.palette[0]);
        tag.putFloat("Hole", this.hole[0]);
        tag.putFloat("Thickness", this.thickness[0]);
        tag.putFloat("Rough", this.rough[0]);
        tag.putInt("BandHeight", this.bandHeight[0]);
        tag.putFloat("Wind", this.wind[0]);
        tag.putFloat("Spacing", this.spacing[0]);
        tag.putBoolean("SandFoot", this.sandFoot);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.form[0] = Math.clamp(tag.getIntOr("Form", ARCH), 0, FORM_KEYS.length - 1);
        this.palette[0] = Math.clamp(tag.getIntOr("Palette", 0), 0, PALETTE_KEYS.length - 1);
        this.hole[0] = tag.getFloatOr("Hole", 0.5f);
        this.thickness[0] = tag.getFloatOr("Thickness", 0.5f);
        this.rough[0] = tag.getFloatOr("Rough", 0.4f);
        this.bandHeight[0] = Math.clamp(tag.getIntOr("BandHeight", 2), 1, 8);
        this.wind[0] = tag.getFloatOr("Wind", 90f);
        this.spacing[0] = Math.clamp(tag.getFloatOr("Spacing", 14f), 4f, 60f);
        this.sandFoot = tag.getBooleanOr("SandFoot", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }
}
