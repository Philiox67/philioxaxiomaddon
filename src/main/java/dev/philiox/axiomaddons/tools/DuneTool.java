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
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Random;

/**
 * Sand dunes in the selection, shaped by the wind: sickle shaped barchans, long ridges along the wind, rows across
 * it, star dunes or a whole dune sea. Every dune has the gentle windward side and the steep slip face on the lee
 * side. The bottom of the selection is the ground, the top the highest crest. Deeper sand turns into sandstone, so
 * the dunes hold when blocks next to them change.
 */
public class DuneTool extends SelectionEditTool {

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
    private final float[] wind = {90f};
    private final float[] spacing = {28f};
    private final float[] coverage = {0.5f};
    private final float[] meander = {0.5f};
    private final float[] ripples = {0.3f};
    private final int[] core = {4};
    private boolean halfSteps = false;
    private boolean coverGround = true;
    private boolean plants = true;
    private final int[] variant = {1};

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

    /** Height of the dune field at (x, z), 0..1. */
    private double height(double x, double z, double[][] spots, long seed) {
        double angle = Math.toRadians(this.wind[0]);
        double wx = Math.cos(angle);
        double wz = Math.sin(angle);
        // u runs with the wind, v across it
        double u = x * wx + z * wz;
        double v = -x * wz + z * wx;
        double spacing = Math.max(6, this.spacing[0]);
        double h = switch (this.mode[0]) {
            case BARCHAN -> this.barchans(u, v, spots);
            case LINEAR -> this.linear(u, v, spacing, seed);
            case STAR -> this.stars(u, v, spots, seed);
            case SEA -> Math.max(this.linear(u, v, spacing * 2.2, seed) * 0.75 + this.transverse(u, v, spacing * 0.6, seed + 3) * 0.3,
                this.stars(u, v, spots, seed) * 0.9);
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

    /** Rows of dunes across the wind with wavy crests that sometimes split. */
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
        return ridge * Math.clamp(0.25 + along * 1.0, 0, 1);
    }

    /** Sickle dunes: a dome with a steep hollow on the lee side and two horns reaching downwind. */
    private double barchans(double u, double v, double[][] spots) {
        double best = 0;
        for (double[] s : spots) {
            double r = s[2];
            double du = u - s[0];
            double dv = v - s[1];
            if (Math.abs(du) > r * 2 || Math.abs(dv) > r * 1.3) {
                continue;
            }
            double a = du < 0 ? r * 1.5 : r * 0.75;
            double body = 1 - Build.sq(du / a) - Build.sq(dv / r);
            if (body > 0) {
                // Hollow of the slip face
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
            best = Math.max(best, Math.max(body, horn) * s[3]);
        }
        return best;
    }

    /** Star dunes: a high peak with three to five sharp arms. */
    private double stars(double u, double v, double[][] spots, long seed) {
        double best = 0;
        for (double[] s : spots) {
            double r = s[2] * 1.6;
            double du = u - s[0];
            double dv = v - s[1];
            double d = Math.sqrt(du * du + dv * dv);
            if (d > r) {
                continue;
            }
            int arms = 3 + (int) (s[4] * 3);
            double angle = Math.atan2(dv, du);
            double armAngle = Math.PI * 2 / arms;
            double rel = angle / armAngle + s[4] * 7;
            double off = (rel - Math.floor(rel) - 0.5) * armAngle;
            // Arms curve a little
            off += Fx.noise(d * 0.08, s[0], s[1], seed + 13) * 0.25 * this.meander[0];
            double across = Math.abs(Math.sin(off)) * d;
            double width = 1.5 + d * 0.22;
            double arm = Math.max(0, 1 - across / width) * (1 - d / r);
            double peak = Math.max(0, 1 - d / (r * 0.45));
            best = Math.max(best, Math.max(Math.pow(arm, 0.8), peak * peak) * s[3]);
        }
        return best;
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        long seed = this.variant[0] * 7919L + 17;
        int bottom = min.getY();
        int height = max.getY() - bottom + 1;
        int sandIndex = this.sand[0];
        BlockState sandState = SANDS[sandIndex].defaultBlockState();
        BlockState redState = Blocks.RED_SAND.defaultBlockState();
        BlockState coreState = CORES[sandIndex].defaultBlockState();
        BlockState slab = Build.slab(SLABS[sandIndex], SlabType.BOTTOM);

        double[][] spots = this.spots(min, max, seed);

        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                double h = this.height(x, z, spots, seed);
                double exact = bottom + h * (height - 1);
                int top = (int) Math.floor(exact);
                boolean half = this.halfSteps && exact - top >= 0.5 && top + 1 <= max.getY();
                // Find the ground surface so the sand starts on it; terrain higher than the dune is only covered
                int ground = bottom - 1;
                for (int y = max.getY(); y >= bottom; y--) {
                    if (canvas.solid(x, y, z)) {
                        ground = y;
                        break;
                    }
                }
                boolean mixedRed = sandIndex == 2 && Fx.fbm(x * 0.03, 0, z * 0.03, seed + 21, 3) > 0.15;
                BlockState surface = mixedRed ? redState : sandState;
                BlockState inner = mixedRed ? Blocks.RED_SANDSTONE.defaultBlockState() : coreState;
                for (int y = Math.max(bottom, ground + 1); y <= top; y++) {
                    if (!selection.contains(x, y, z) || !canvas.free(x, y, z)) {
                        continue;
                    }
                    boolean deep = this.core[0] > 0 && top - y >= this.core[0];
                    canvas.set(x, y, z, deep ? inner : surface);
                }
                if (half && selection.contains(x, top + 1, z) && canvas.free(x, top + 1, z)) {
                    canvas.set(x, top + 1, z, slab);
                }
                // The old ground surface under thin sand turns to sand too
                if (this.coverGround && ground >= bottom && ground >= top && selection.contains(x, ground, z)
                    && canvas.free(x, ground + 1, z) && coverable(canvas.get(x, ground, z))) {
                    canvas.set(x, ground, z, surface);
                }
                if (this.plants && !half) {
                    int surfaceY = Math.max(top, ground);
                    this.plant(canvas, selection, x, surfaceY, z, h, seed);
                }
            }
        }
    }

    /** Dune centres for barchans and stars, spread evenly with some jitter. */
    private double[][] spots(BlockPos min, BlockPos max, long seed) {
        if (this.mode[0] != BARCHAN && this.mode[0] != STAR && this.mode[0] != SEA) {
            return new double[0][];
        }
        double angle = Math.toRadians(this.wind[0]);
        double wx = Math.cos(angle);
        double wz = Math.sin(angle);
        double spacing = Math.max(6, this.spacing[0]) * (this.mode[0] == SEA ? 2.5 : 1.0);
        double cell = spacing * (1.6 - this.coverage[0]);
        Random random = new Random(seed);
        java.util.List<double[]> list = new java.util.ArrayList<>();
        double pad = spacing * 2;
        for (double gx = min.getX() - pad; gx <= max.getX() + pad; gx += cell) {
            for (double gz = min.getZ() - pad; gz <= max.getZ() + pad; gz += cell) {
                if (random.nextDouble() > 0.35 + this.coverage[0] * 0.65) {
                    continue;
                }
                double px = gx + (random.nextDouble() - 0.5) * cell * 0.8;
                double pz = gz + (random.nextDouble() - 0.5) * cell * 0.8;
                double size = spacing * (0.3 + random.nextDouble() * 0.25);
                double strength = 0.55 + random.nextDouble() * 0.45;
                list.add(new double[] {px * wx + pz * wz, -px * wz + pz * wx, size, strength, random.nextDouble()});
                if (list.size() > 4000) {
                    return list.toArray(new double[0][]);
                }
            }
        }
        return list.toArray(new double[0][]);
    }

    private static boolean coverable(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
            || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.MYCELIUM);
    }

    /** Dry plants in the low ground between the dunes, almost nothing on the crests. */
    private void plant(Canvas canvas, SelectionBuffer selection, int x, int y, int z, double h, long seed) {
        if (!selection.contains(x, y + 1, z) || !canvas.free(x, y + 1, z) || !canvas.solid(x, y, z)) {
            return;
        }
        double chance = Math.max(0, 0.35 - h) * 0.12;
        double r = Fx.rand(x, y, z, seed + 31);
        if (r >= chance) {
            return;
        }
        double pick = r / chance;
        if (pick < 0.08 && this.sand[0] != 3) {
            // A short cactus, with free sides as cacti need
            int tall = 1 + (int) (Fx.rand(x, 1, z, seed) * 3);
            for (int k = 1; k <= tall; k++) {
                if (!selection.contains(x, y + k, z) || !canvas.free(x, y + k, z)) {
                    break;
                }
                canvas.set(x, y + k, z, Blocks.CACTUS.defaultBlockState());
            }
            canvas.set(x, y, z, SANDS[this.sand[0] == 1 ? 1 : 0].defaultBlockState());
        } else if (pick < 0.45) {
            canvas.set(x, y + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
        } else if (pick < 0.85) {
            canvas.set(x, y + 1, z, Blocks.SHORT_DRY_GRASS.defaultBlockState());
        } else {
            canvas.set(x, y + 1, z, Blocks.TALL_DRY_GRASS.defaultBlockState());
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("dunes.mode", this.mode, MODE_KEYS, "dunes.mode.");
        changed |= TreeTool.combo("dunes.sand", this.sand, SAND_KEYS, "dunes.sand.");
        changed |= ImGui.sliderFloat(t("dunes.wind"), this.wind, 0f, 360f, "%.0f°");
        changed |= ImGui.sliderFloat(t("dunes.spacing"), this.spacing, 8f, 120f, "%.0f");
        changed |= ImGui.sliderFloat(t("dunes.coverage"), this.coverage, 0.05f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("dunes.meander"), this.meander, 0f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("dunes.ripples"), this.ripples, 0f, 1f, "%.2f");
        changed |= ImGui.sliderInt(t("dunes.core"), this.core, 0, 12);
        if (ImGui.checkbox(t("dunes.half_steps"), this.halfSteps)) {
            this.halfSteps = !this.halfSteps;
            changed = true;
        }
        if (ImGui.checkbox(t("dunes.cover_ground"), this.coverGround)) {
            this.coverGround = !this.coverGround;
            changed = true;
        }
        if (ImGui.checkbox(t("dunes.plants"), this.plants)) {
            this.plants = !this.plants;
            changed = true;
        }
        changed |= Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "dunes.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Mode", this.mode[0]);
        tag.putInt("Sand", this.sand[0]);
        tag.putFloat("Wind", this.wind[0]);
        tag.putFloat("Spacing", this.spacing[0]);
        tag.putFloat("Coverage", this.coverage[0]);
        tag.putFloat("Meander", this.meander[0]);
        tag.putFloat("Ripples", this.ripples[0]);
        tag.putInt("Core", this.core[0]);
        tag.putBoolean("HalfSteps", this.halfSteps);
        tag.putBoolean("CoverGround", this.coverGround);
        tag.putBoolean("Plants", this.plants);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.mode[0] = Math.clamp(tag.getIntOr("Mode", TRANSVERSE), 0, MODE_KEYS.length - 1);
        this.sand[0] = Math.clamp(tag.getIntOr("Sand", 0), 0, SAND_KEYS.length - 1);
        this.wind[0] = tag.getFloatOr("Wind", 90f);
        this.spacing[0] = Math.clamp(tag.getFloatOr("Spacing", 28f), 8f, 120f);
        this.coverage[0] = tag.getFloatOr("Coverage", 0.5f);
        this.meander[0] = tag.getFloatOr("Meander", 0.5f);
        this.ripples[0] = tag.getFloatOr("Ripples", 0.3f);
        this.core[0] = Math.clamp(tag.getIntOr("Core", 4), 0, 12);
        this.halfSteps = tag.getBooleanOr("HalfSteps", false);
        this.coverGround = tag.getBooleanOr("CoverGround", true);
        this.plants = tag.getBooleanOr("Plants", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }
}
