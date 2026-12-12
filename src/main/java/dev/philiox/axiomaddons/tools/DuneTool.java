package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.Long2DoubleMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Paints sand dunes shaped by the wind: sickle shaped barchans, long ridges along the wind, rows across it, star
 * dunes or a whole dune sea. Every dune has the gentle windward side and the steep slip face on the lee side.
 *
 * The dune field belongs to the world coordinates, so strokes next to each other join up and painting over a dune
 * again does not pile it higher. The dunes rise from the height where the stroke started; the edge of the brush
 * fades them into the ground. Deeper sand turns into sandstone, so the dunes hold when blocks next to them change.
 */
public class DuneTool extends PaintBrushTool {

    private static final String[] MODE_KEYS = {"barchan", "linear", "transverse", "star", "sea"};
    private static final int BARCHAN = 0;
    private static final int LINEAR = 1;
    private static final int TRANSVERSE = 2;
    private static final int STAR = 3;
    private static final int SEA = 4;

    private static final String[] SAND_KEYS = {"sand", "red_sand", "mixed", "white"};
    private static final Block[] SANDS = {Blocks.SAND, Blocks.RED_SAND, Blocks.SAND, Blocks.WHITE_CONCRETE_POWDER};
    private static final Block[] CORES = {Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_QUARTZ};
    private static final Block[] SLABS = {Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.SMOOTH_RED_SANDSTONE_SLAB,
        Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.SMOOTH_QUARTZ_SLAB};

    private final int[] mode = {TRANSVERSE};
    private final int[] sand = {0};
    private final int[] duneHeight = {12};
    private final float[] wind = {90f};
    private final float[] spacing = {28f};
    private final float[] coverage = {0.5f};
    private final float[] meander = {0.5f};
    private final float[] ripples = {0.3f};
    private final float[] softEdge = {0.45f};
    private final int[] core = {4};
    private boolean halfSteps = false;
    private boolean coverGround = true;
    private boolean plants = true;
    private final int[] variant = {1};

    public DuneTool() {
        this.radius[0] = 16;
    }

    @Override
    protected String id() {
        return "dunes";
    }

    @Override
    public String name() {
        return t("tool.dunes");
    }

    @Override
    public char iconChar() {
        return AddonIcons.DUNES;
    }

    @Override
    protected String historyKey() {
        return "history.dunes";
    }

    @Override
    protected boolean shapesTerrain() {
        return true;
    }

    private long seed() {
        return this.variant[0] * 7919L + 17;
    }

    // ---- The dune field ----

    /** Height of the dune field at (x, z), 0..1. */
    private double height(double x, double z, long seed) {
        double angle = Math.toRadians(this.wind[0]);
        double wx = Math.cos(angle);
        double wz = Math.sin(angle);
        // u runs with the wind, v across it
        double u = x * wx + z * wz;
        double v = -x * wz + z * wx;
        double spacing = Math.max(6, this.spacing[0]);
        double h = switch (this.mode[0]) {
            case BARCHAN -> this.spots(u, v, spacing, seed, false);
            case LINEAR -> this.linear(u, v, spacing, seed);
            case STAR -> this.spots(u, v, spacing, seed, true);
            case SEA -> Math.max(this.linear(u, v, spacing * 2.2, seed) * 0.75 + this.transverse(u, v, spacing * 0.6, seed + 3) * 0.3,
                this.spots(u, v, spacing * 2.5, seed, true) * 0.9);
            default -> this.transverse(u, v, spacing, seed);
        };
        // Wind ripples, small waves across the wind
        if (this.ripples[0] > 0) {
            double ripple = Math.sin((u + Fx.noise(v * 0.08, 0, u * 0.02, seed + 11) * 3) * 1.6) * 0.5 + 0.5;
            h += ripple * this.ripples[0] * 0.035 * (0.3 + h);
        }
        return Math.clamp(h, 0, 1);
    }

    /** Asymmetric profile: rises gently over most of the period, then drops steeply on the slip face. */
    private static double asymmetric(double phase) {
        double p = phase - Math.floor(phase);
        if (p < 0.72) {
            double t = p / 0.72;
            return t * t * (3 - 2 * t);
        }
        double t = (p - 0.72) / 0.28;
        return 1 - Math.pow(t, 0.6);
    }

    /** Rows of dunes across the wind with wavy crests. */
    private double transverse(double u, double v, double spacing, long seed) {
        double bend = Fx.fbm(v / spacing * 0.35, 0, u / spacing * 0.15, seed, 3) * this.meander[0] * spacing * 0.8;
        double phase = (u + bend) / spacing;
        double strength = 0.55 + 0.45 * (Fx.fbm(v / spacing * 0.25, phase * 0.4, 0, seed + 5, 2) * 0.5 + 0.5);
        return asymmetric(phase) * strength * (0.55 + this.coverage[0] * 0.45);
    }

    /** Long sharp ridges along the wind that wander, meet and fade out. */
    private double linear(double u, double v, double spacing, long seed) {
        double bend = Fx.fbm(u / spacing * 0.2, 0, v / spacing * 0.1, seed + 1, 3) * this.meander[0] * spacing * 0.6;
        double p = (v + bend) / spacing;
        p -= Math.floor(p);
        double ridge = 1 - Math.abs(p * 2 - 1);
        ridge = Math.pow(ridge, 1.8 - this.coverage[0] * 0.8);
        double along = Fx.fbm(u / spacing * 0.12, Math.floor((v + bend) / spacing), 0, seed + 2, 2) * 0.5 + 0.5;
        return ridge * Math.clamp(0.25 + along, 0, 1);
    }

    /**
     * Single dunes on a jittered grid in wind space: barchans or star dunes. Each grid cell may hold one dune,
     * decided by a hash, so the field is the same wherever it is painted.
     */
    private double spots(double u, double v, double spacing, long seed, boolean star) {
        double cell = spacing * (1.6 - this.coverage[0]);
        int ci = (int) Math.floor(u / cell);
        int cj = (int) Math.floor(v / cell);
        double best = 0;
        for (int i = ci - 2; i <= ci + 2; i++) {
            for (int j = cj - 2; j <= cj + 2; j++) {
                if (Fx.rand(i, j, 0, seed + 40) > 0.35 + this.coverage[0] * 0.65) {
                    continue;
                }
                double su = (i + 0.5 + (Fx.rand(i, j, 1, seed + 41) - 0.5) * 0.8) * cell;
                double sv = (j + 0.5 + (Fx.rand(i, j, 2, seed + 42) - 0.5) * 0.8) * cell;
                double size = spacing * (0.3 + Fx.rand(i, j, 3, seed + 43) * 0.25);
                double strength = 0.55 + Fx.rand(i, j, 4, seed + 44) * 0.45;
                double shape = Fx.rand(i, j, 5, seed + 45);
                double h = star ? this.star(u - su, v - sv, size, shape, seed) : barchan(u - su, v - sv, size);
                best = Math.max(best, h * strength);
            }
        }
        return best;
    }

    /** A dome with a steep hollow on the lee side and two horns reaching downwind. */
    private static double barchan(double du, double dv, double r) {
        if (Math.abs(du) > r * 2 || Math.abs(dv) > r * 1.3) {
            return 0;
        }
        double a = du < 0 ? r * 1.5 : r * 0.75;
        double body = 1 - Build.sq(du / a) - Build.sq(dv / r);
        if (body > 0) {
            double hollow = Math.sqrt(Build.sq((du - r * 0.55) / (r * 0.75)) + Build.sq(dv / (r * 0.62)));
            if (hollow < 1) {
                body *= Math.pow(hollow, 2.5);
            }
            body = Math.sqrt(body);
        }
        double horn = 0;
        double side = Math.abs(dv) - r * 0.68;
        if (du > -r * 0.2 && du < r * 1.7 && Math.abs(side) < r * 0.3) {
            horn = 0.45 * (1 - Math.max(0, du) / (r * 1.7)) * (1 - Build.sq(side / (r * 0.3)));
        }
        return Math.max(Math.max(body, 0), horn);
    }

    /** A high peak with three to five sharp arms. */
    private double star(double du, double dv, double size, double shape, long seed) {
        double r = size * 1.6;
        double d = Math.sqrt(du * du + dv * dv);
        if (d > r) {
            return 0;
        }
        int arms = 3 + (int) (shape * 3);
        double armAngle = Math.PI * 2 / arms;
        double rel = Math.atan2(dv, du) / armAngle + shape * 7;
        double off = (rel - Math.floor(rel) - 0.5) * armAngle;
        off += Fx.noise(d * 0.08, shape * 50, 0, seed + 13) * 0.25 * this.meander[0];
        double across = Math.abs(Math.sin(off)) * d;
        double width = 1.5 + d * 0.22;
        double arm = Math.max(0, 1 - across / width) * (1 - d / r);
        double peak = Math.max(0, 1 - d / (r * 0.45));
        return Math.max(Math.pow(arm, 0.8), peak * peak);
    }

    /** 1 inside the brush, fading to 0 at its edge. */
    private double fade(double rel) {
        double soft = Math.max(0.01, this.softEdge[0]);
        double t = Math.clamp((1 - rel) / soft, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // ---- Painting ----

    @Override
    protected boolean shapeColumn(Canvas canvas, int x, int z, double dist, double rel) {
        long seed = this.seed();
        int maxHeight = Math.max(1, this.duneHeight[0]);
        int ground = groundNear(canvas, x, this.strokeY, z, maxHeight + 8, maxHeight + 16);
        if (ground == Integer.MIN_VALUE) {
            return false;
        }
        double h = this.height(x, z, seed) * this.fade(rel);
        // Dunes rise from the stroke height, so painting over them again changes nothing; in hollows below
        // that height they rise from the hollow's floor instead of filling it up
        int base = Math.min(ground, this.strokeY);
        double exact = base + h * maxHeight;
        int top = (int) Math.floor(exact);
        boolean half = this.halfSteps && exact - top >= 0.5 && h > 0.02;

        int sandIndex = this.sand[0];
        boolean mixedRed = sandIndex == 2 && Fx.fbm(x * 0.03, 0, z * 0.03, seed + 21, 3) > 0.15;
        BlockState surface = mixedRed ? Blocks.RED_SAND.defaultBlockState() : SANDS[sandIndex].defaultBlockState();
        BlockState inner = mixedRed ? Blocks.RED_SANDSTONE.defaultBlockState() : CORES[sandIndex].defaultBlockState();

        for (int y = ground + 1; y <= top; y++) {
            if (!canvas.free(x, y, z)) {
                continue;
            }
            boolean deep = this.core[0] > 0 && top - y >= this.core[0];
            canvas.set(x, y, z, deep ? inner : surface);
        }
        int surfaceY = Math.max(top, ground);
        if (half && canvas.free(x, surfaceY + 1, z)) {
            canvas.set(x, surfaceY + 1, z, Build.slab(SLABS[sandIndex], SlabType.BOTTOM));
        }
        // Grass and dirt where the sand is thin turn into sand too
        if (this.coverGround && top <= ground && rel < 1 - this.softEdge[0] * 0.5 && coverable(canvas.get(x, ground, z))) {
            canvas.set(x, ground, z, surface);
        }
        return true;
    }

    private static boolean coverable(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
            || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.MYCELIUM);
    }

    /** Dry plants in the low ground between the dunes, almost nothing on the crests. */
    @Override
    protected void finishStroke(Canvas canvas, Long2DoubleOpenHashMap reach, int radius) {
        if (!this.plants || this.halfSteps) {
            return;
        }
        long seed = this.seed();
        int maxHeight = Math.max(1, this.duneHeight[0]);
        for (Long2DoubleMap.Entry entry : reach.long2DoubleEntrySet()) {
            int x = BlockPos.getX(entry.getLongKey());
            int z = BlockPos.getZ(entry.getLongKey());
            double h = this.height(x, z, seed);
            double chance = Math.max(0, 0.35 - h) * 0.12;
            double r = this.random.nextDouble();
            if (r >= chance) {
                continue;
            }
            int y = groundNear(canvas, x, this.strokeY, z, maxHeight + 8, maxHeight + 16);
            if (y == Integer.MIN_VALUE || !canvas.free(x, y + 1, z)) {
                continue;
            }
            double pick = r / chance;
            if (pick < 0.08 && this.sand[0] != 3) {
                int tall = 1 + this.random.nextInt(3);
                for (int k = 1; k <= tall && canvas.free(x, y + k, z); k++) {
                    canvas.set(x, y + k, z, Blocks.CACTUS.defaultBlockState());
                }
                if (!canvas.get(x, y, z).is(Blocks.SAND) && !canvas.get(x, y, z).is(Blocks.RED_SAND)) {
                    canvas.set(x, y, z, SANDS[this.sand[0] == 1 ? 1 : 0].defaultBlockState());
                }
            } else if (pick < 0.45) {
                canvas.set(x, y + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
            } else if (pick < 0.85) {
                canvas.set(x, y + 1, z, Blocks.SHORT_DRY_GRASS.defaultBlockState());
            } else {
                canvas.set(x, y + 1, z, Blocks.TALL_DRY_GRASS.defaultBlockState());
            }
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        this.radiusSlider();
        ImGui.sliderInt(t("dunes.height"), this.duneHeight, 2, 48);
        ImGui.sliderFloat(t("brush.soft_edge"), this.softEdge, 0f, 1f, "%.2f");
        ImGuiHelper.separatorWithText(t("dunes.section.shape"));
        TreeTool.combo("dunes.mode", this.mode, MODE_KEYS, "dunes.mode.");
        TreeTool.combo("dunes.sand", this.sand, SAND_KEYS, "dunes.sand.");
        ImGui.sliderFloat(t("dunes.wind"), this.wind, 0f, 360f, "%.0f°");
        ImGui.sliderFloat(t("dunes.spacing"), this.spacing, 8f, 120f, "%.0f");
        ImGui.sliderFloat(t("dunes.coverage"), this.coverage, 0.05f, 1f, "%.2f");
        ImGui.sliderFloat(t("dunes.meander"), this.meander, 0f, 1f, "%.2f");
        ImGui.sliderFloat(t("dunes.ripples"), this.ripples, 0f, 1f, "%.2f");
        ImGui.sliderInt(t("dunes.core"), this.core, 0, 12);
        if (ImGui.checkbox(t("dunes.half_steps"), this.halfSteps)) {
            this.halfSteps = !this.halfSteps;
        }
        if (ImGui.checkbox(t("dunes.cover_ground"), this.coverGround)) {
            this.coverGround = !this.coverGround;
        }
        if (ImGui.checkbox(t("dunes.plants"), this.plants)) {
            this.plants = !this.plants;
        }
        Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.brushHint("dunes.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        this.writeRadius(tag);
        tag.putInt("Mode", this.mode[0]);
        tag.putInt("Sand", this.sand[0]);
        tag.putInt("DuneHeight", this.duneHeight[0]);
        tag.putFloat("Wind", this.wind[0]);
        tag.putFloat("Spacing", this.spacing[0]);
        tag.putFloat("Coverage", this.coverage[0]);
        tag.putFloat("Meander", this.meander[0]);
        tag.putFloat("Ripples", this.ripples[0]);
        tag.putFloat("SoftEdge", this.softEdge[0]);
        tag.putInt("Core", this.core[0]);
        tag.putBoolean("HalfSteps", this.halfSteps);
        tag.putBoolean("CoverGround", this.coverGround);
        tag.putBoolean("Plants", this.plants);
        tag.putInt("Variant", this.variant[0]);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.readRadius(tag, 16);
        this.mode[0] = Math.clamp(tag.getIntOr("Mode", TRANSVERSE), 0, MODE_KEYS.length - 1);
        this.sand[0] = Math.clamp(tag.getIntOr("Sand", 0), 0, SAND_KEYS.length - 1);
        this.duneHeight[0] = Math.clamp(tag.getIntOr("DuneHeight", 12), 2, 48);
        this.wind[0] = tag.getFloatOr("Wind", 90f);
        this.spacing[0] = Math.clamp(tag.getFloatOr("Spacing", 28f), 8f, 120f);
        this.coverage[0] = tag.getFloatOr("Coverage", 0.5f);
        this.meander[0] = tag.getFloatOr("Meander", 0.5f);
        this.ripples[0] = tag.getFloatOr("Ripples", 0.3f);
        this.softEdge[0] = tag.getFloatOr("SoftEdge", 0.45f);
        this.core[0] = Math.clamp(tag.getIntOr("Core", 4), 0, 12);
        this.halfSteps = tag.getBooleanOr("HalfSteps", false);
        this.coverGround = tag.getBooleanOr("CoverGround", true);
        this.plants = tag.getBooleanOr("Plants", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
    }
}
