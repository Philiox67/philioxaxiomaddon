package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * A cliff along a drawn curve: the clicked points mark the foot of the wall, the rock rises on one side into a
 * plateau. The face gets vertical flutes, tiers with ledges, an overhang at the top, rock layers, scree at the
 * foot and soil and plants on the plateau and the ledges. Both ends of the curve taper down.
 */
public class CliffTool extends PathEditTool {

    private static final String[] TOPSOIL_KEYS = {"grass", "snow", "sand", "podzol", "none"};

    private final int[] height = {40};
    private final int[] plateau = {24};
    private final float[] backSlope = {0.8f};
    private final float[] lean = {0.15f};
    private final float[] overhang = {0.3f};
    private final int[] tiers = {2};
    private final float[] ledgeDepth = {4f};
    private final float[] flutes = {0.5f};
    private final float[] roughness = {0.5f};
    private final float[] heightNoise = {0.3f};
    private final float[] scree = {0.5f};
    private final int[] palette = {0};
    private final float[] layerThickness = {3f};
    private final float[] layerTilt = {4f};
    private final int[] topsoil = {0};
    private final float[] plants = {0.4f};
    private boolean vines = true;
    private boolean flip = false;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "cliff";
    }

    @Override
    public String name() {
        return t("tool.cliff");
    }

    @Override
    public char iconChar() {
        return AddonIcons.CLIFF;
    }

    @Override
    protected String historyKey() {
        return "history.cliff";
    }

    @Override
    protected void build(Canvas canvas, List<Point> points) {
        List<double[]> curve = curve(points, 1.0);
        int n = curve.size();
        if (n < 2) {
            return;
        }
        long seed = this.variant[0] * 7331L;
        double[] along = new double[n];
        for (int i = 1; i < n; i++) {
            along[i] = along[i - 1] + Math.hypot(curve.get(i)[0] - curve.get(i - 1)[0], curve.get(i)[2] - curve.get(i - 1)[2]);
        }
        double length = Math.max(1, along[n - 1]);
        double h = this.height[0];
        double depth = this.plateau[0];
        double slope = Math.max(0.15, this.backSlope[0]);
        double reachBack = depth + h / slope + 4;
        double reachFront = h * (this.overhang[0] * 0.3 + 0.1) + this.scree[0] * h * 0.35 + 4;
        double reach = Math.max(reachBack, reachFront);

        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (double[] p : curve) {
            minX = Math.min(minX, (int) Math.floor(p[0] - reach));
            maxX = Math.max(maxX, (int) Math.ceil(p[0] + reach));
            minZ = Math.min(minZ, (int) Math.floor(p[2] - reach));
            maxZ = Math.max(maxZ, (int) Math.ceil(p[2] + reach));
        }
        int sx = maxX - minX + 1;
        int sz = maxZ - minZ + 1;
        if ((long) sx * sz > 4_000_000L) {
            return;
        }

        // Nearest curve sample per column: signed distance (positive = into the cliff), position along, foot height
        Geology.Layers layers = new Geology.Layers(Geology.palette(this.palette[0]), -h - 40, h * 2 + 40,
            this.layerThickness[0], 0.6, seed);
        Geology.Field field = new Geology.Field(this.layerTilt[0], 25, 0, 60, 0.25, 0.3, List.of(), seed);
        int[] placedTop = new int[sx * sz];
        java.util.Arrays.fill(placedTop, Integer.MIN_VALUE);
        double sign = this.flip ? -1 : 1;

        // Ledge heights as fractions of the wall, a little random
        double[] ledges = new double[this.tiers[0]];
        for (int k = 0; k < ledges.length; k++) {
            ledges[k] = (k + 1.0) / (ledges.length + 1) + (Fx.rand(k, 3, 0, seed) - 0.5) * 0.12;
        }

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                double best = Double.MAX_VALUE;
                int bi = 0;
                for (int i = 0; i < n; i++) {
                    double[] p = curve.get(i);
                    double d = PathEditTool.sq(x + 0.5 - p[0]) + PathEditTool.sq(z + 0.5 - p[2]);
                    if (d < best) {
                        best = d;
                        bi = i;
                    }
                }
                double dist = Math.sqrt(best);
                if (dist > reach) {
                    continue;
                }
                double[] p = curve.get(bi);
                double[] a = curve.get(Math.max(0, bi - 1));
                double[] b = curve.get(Math.min(n - 1, bi + 1));
                double tx = b[0] - a[0];
                double tz = b[2] - a[2];
                double tl = Math.max(1e-6, Math.hypot(tx, tz));
                tx /= tl;
                tz /= tl;
                double rx = x + 0.5 - p[0];
                double rz = z + 0.5 - p[2];
                // Past the ends, measure only across the curve so the cliff ends with a rounded side
                double cross = (tx * rz - tz * rx) * sign;
                double s = cross;
                double u = along[bi] + (rx * tx + rz * tz);
                double endFade = smooth(Math.min(u, length - u) / Math.min(length * 0.25, 30));
                if (endFade <= 0) {
                    continue;
                }
                int foot = (int) Math.floor(p[1]) + 1;
                double localH = h * endFade * (1 + this.heightNoise[0] * 0.5 * Fx.fbm(u / 35.0, 0, 0, seed + 1, 3));
                if (localH < 2) {
                    continue;
                }
                double top = foot + localH;
                int ground = Build.groundOr(canvas, x, foot + 2, z, (int) h + 8, (int) h + 20);
                double flute = this.flutes[0] * (2.2 * Math.abs(Fx.noise(u / 4.5, 0, 0, seed + 2))
                    + 1.0 * Fx.noise(u / 11.0, 0, 3, seed + 3));
                int yMax = (int) Math.ceil(top + 2);
                for (int y = Math.min(ground + 1, foot); y <= yMax; y++) {
                    double t = (y - foot) / localH;
                    double face = this.faceOffset(t, localH, u, x, y, z, flute, ledges, seed);
                    double surface;
                    if (s < face) {
                        surface = Double.NEGATIVE_INFINITY;
                    } else {
                        // Plateau, then falling back down to the terrain behind it
                        double back = s - face;
                        double plateauTop = top + 1.5 * Fx.fbm(x / 18.0, 0, z / 18.0, seed + 4, 2);
                        surface = back <= depth ? plateauTop : plateauTop - (back - depth) * slope;
                    }
                    if (y > ground && y <= surface) {
                        canvas.set(x, y, z, layers.at(field.value(x, y, z)));
                        int ci = (x - minX) * sz + (z - minZ);
                        placedTop[ci] = Math.max(placedTop[ci], y);
                    }
                }
                // Scree fan at the foot of the wall
                if (this.scree[0] > 0 && s < 0) {
                    double width = this.scree[0] * localH * 0.35 + 1;
                    double rel = -s / width;
                    if (rel < 1) {
                        double pile = this.scree[0] * localH * 0.22 * PathEditTool.sq(1 - rel)
                            * (0.7 + 0.6 * Fx.noise(x / 5.0, 0, z / 5.0, seed + 5));
                        int pileTop = foot + (int) Math.round(pile) - 1;
                        for (int y = ground + 1; y <= pileTop; y++) {
                            if (canvas.free(x, y, z)) {
                                double r = Fx.rand(x, y, z, seed + 6);
                                canvas.set(x, y, z, (r < 0.45 ? Blocks.GRAVEL : r < 0.7 ? Blocks.COBBLESTONE
                                    : r < 0.9 ? Blocks.ANDESITE : Blocks.MOSSY_COBBLESTONE).defaultBlockState());
                            }
                        }
                    }
                }
            }
        }
        this.decorate(canvas, minX, minZ, sx, sz, placedTop, seed);
    }

    /** How far the wall is set back from the curve at height t (0 at the foot, 1 at the top). */
    private double faceOffset(double t, double localH, double u, int x, int y, int z, double flute, double[] ledges, long seed) {
        double off = this.lean[0] * t * localH;
        for (double ledge : ledges) {
            off += this.ledgeDepth[0] * smooth((t - ledge) / 0.04);
        }
        // Overhang: the upper part leans out over the wall, the lip at the top sticks out most
        off -= this.overhang[0] * localH * 0.22 * smooth((t - 0.55) / 0.4);
        off += flute * (0.4 + 0.6 * t);
        off += this.roughness[0] * 1.6 * Fx.fbm(x / 6.0, y / 6.0, z / 6.0, seed + 7, 3);
        // Horizontal cracks between the layers
        off += this.roughness[0] * 0.9 * Math.max(0, Fx.noise(u / 9.0, y / 2.2, 0, seed + 8));
        return off;
    }

    /** Soil on top of rock that faces the sky, plants on it, vines down the walls. */
    private void decorate(Canvas canvas, int minX, int minZ, int sx, int sz, int[] placedTop, long seed) {
        List<long[]> vineSpots = new ArrayList<>();
        int maxX = minX + sx - 1;
        int maxZ = minZ + sz - 1;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int from = placedTop[(x - minX) * sz + (z - minZ)];
                if (from == Integer.MIN_VALUE) {
                    continue;
                }
                for (int y = from + 1; y > from - 40; y--) {
                    BlockState state = canvas.get(x, y, z);
                    if (state.isAir()) {
                        continue;
                    }
                    if (!canvas.solid(x, y, z) || !Geology.natural(state)) {
                        break;
                    }
                    this.soil(canvas, x, y, z, seed);
                    break;
                }
            }
        }
        if (!this.vines) {
            return;
        }
        // Vines hang from ledges and the overhang onto open walls
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int from = placedTop[(x - minX) * sz + (z - minZ)];
                if (from == Integer.MIN_VALUE || Fx.rand(x, 0, z, seed + 20) > 0.05) {
                    continue;
                }
                vineSpots.add(new long[] {x, z, from});
            }
        }
        for (long[] spot : vineSpots) {
            int x = (int) spot[0];
            int z = (int) spot[1];
            int from = (int) spot[2];
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int ax = x + dir.getStepX();
                int az = z + dir.getStepZ();
                // Find a wall block of this column with air beside it, high up
                for (int y = from; y > from - 160; y--) {
                    if (canvas.solid(x, y, z) && canvas.air(ax, y, az) && canvas.air(ax, y - 1, az)) {
                        int len = 3 + (int) (Fx.rand(x, y, z, seed + 21) * 10);
                        BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(dir.getOpposite()), true);
                        for (int k = 0; k < len && canvas.air(ax, y - k, az) && canvas.solid(x, y - k, z); k++) {
                            canvas.set(ax, y - k, az, vine);
                        }
                        break;
                    }
                    if (canvas.solid(x, y, z) && !canvas.air(ax, y, az)) {
                        break;
                    }
                }
            }
        }
    }

    private void soil(Canvas canvas, int x, int y, int z, long seed) {
        int kind = this.topsoil[0];
        if (kind == 4) {
            return;
        }
        // Edges of real drops stay bare rock, gentle steps get soil
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            int nx = x + dir.getStepX();
            int nz = z + dir.getStepZ();
            if (canvas.free(nx, y, nz) && canvas.free(nx, y - 1, nz) && canvas.free(nx, y - 2, nz)) {
                return;
            }
        }
        double r = Fx.rand(x, y, z, seed + 31);
        switch (kind) {
            case 1 -> {
                canvas.set(x, y, z, Blocks.SNOW_BLOCK.defaultBlockState());
                canvas.setIfFree(x, y + 1, z, Blocks.SNOW.defaultBlockState());
            }
            case 2 -> {
                canvas.set(x, y, z, Blocks.SAND.defaultBlockState());
                canvas.set(x, y - 1, z, Blocks.SANDSTONE.defaultBlockState());
                if (r < this.plants[0] * 0.08) {
                    canvas.setIfFree(x, y + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
                }
            }
            case 3 -> {
                canvas.set(x, y, z, (r < 0.6 ? Blocks.PODZOL : r < 0.85 ? Blocks.COARSE_DIRT : Blocks.MOSS_BLOCK).defaultBlockState());
                canvas.set(x, y - 1, z, Blocks.DIRT.defaultBlockState());
                if (Fx.rand(x, y + 1, z, seed + 32) < this.plants[0] * 0.5) {
                    canvas.setIfFree(x, y + 1, z, (r < 0.5 ? Blocks.FERN : Blocks.SWEET_BERRY_BUSH).defaultBlockState());
                }
            }
            default -> {
                double patch = Fx.noise(x / 7.0, 0, z / 7.0, seed + 33);
                canvas.set(x, y, z, (patch > 0.45 ? Blocks.COARSE_DIRT : patch < -0.55 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK).defaultBlockState());
                canvas.set(x, y - 1, z, Blocks.DIRT.defaultBlockState());
                canvas.set(x, y - 2, z, Blocks.DIRT.defaultBlockState());
                double p = Fx.rand(x, y + 1, z, seed + 34);
                if (p < this.plants[0] * 0.55) {
                    BlockState plant = p < this.plants[0] * 0.03 ? Blocks.BUSH.defaultBlockState()
                        : p < this.plants[0] * 0.06 ? Blocks.FERN.defaultBlockState()
                        : p < this.plants[0] * 0.09 ? (patch > 0 ? Blocks.CORNFLOWER : Blocks.OXEYE_DAISY).defaultBlockState()
                        : Blocks.SHORT_GRASS.defaultBlockState();
                    canvas.setIfFree(x, y + 1, z, plant);
                }
            }
        }
    }

    private static double smooth(double v) {
        double c = Math.clamp(v, 0, 1);
        return c * c * (3 - 2 * c);
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = ImGui.sliderInt(t("cliff.height"), this.height, 6, 160);
        changed |= ImGui.sliderInt(t("cliff.plateau"), this.plateau, 0, 120);
        changed |= ImGui.sliderFloat(t("cliff.back_slope"), this.backSlope, 0.15f, 3f, "%.2f");
        changed |= ImGui.sliderFloat(t("cliff.height_noise"), this.heightNoise, 0f, 1f, "%.2f");
        if (ImGui.checkbox(t("cliff.flip"), this.flip)) {
            this.flip = !this.flip;
            changed = true;
        }
        ImGuiHelper.separatorWithText(t("cliff.face"));
        changed |= ImGui.sliderFloat(t("cliff.lean"), this.lean, -0.2f, 1.2f, "%.2f");
        changed |= ImGui.sliderFloat(t("cliff.overhang"), this.overhang, 0f, 1f, "%.2f");
        changed |= ImGui.sliderInt(t("cliff.tiers"), this.tiers, 0, 6);
        if (this.tiers[0] > 0) {
            changed |= ImGui.sliderFloat(t("cliff.ledge_depth"), this.ledgeDepth, 1f, 16f, "%.1f");
        }
        changed |= ImGui.sliderFloat(t("cliff.flutes"), this.flutes, 0f, 1.5f, "%.2f");
        changed |= ImGui.sliderFloat(t("cliff.roughness"), this.roughness, 0f, 1.5f, "%.2f");
        changed |= ImGui.sliderFloat(t("cliff.scree"), this.scree, 0f, 1f, "%.2f");
        ImGuiHelper.separatorWithText(t("cliff.material"));
        changed |= TreeTool.combo("strata.palette", this.palette, java.util.Arrays.copyOf(Geology.PALETTE_KEYS, Geology.CUSTOM),
            "strata.palette.");
        changed |= ImGui.sliderFloat(t("strata.thickness"), this.layerThickness, 1f, 12f, "%.1f");
        changed |= ImGui.sliderFloat(t("strata.tilt"), this.layerTilt, 0f, 40f, "%.0f°");
        changed |= TreeTool.combo("cliff.topsoil", this.topsoil, TOPSOIL_KEYS, "cliff.topsoil.");
        changed |= ImGui.sliderFloat(t("cliff.plants"), this.plants, 0f, 1f, "%.2f");
        if (ImGui.checkbox(t("cliff.vines"), this.vines)) {
            this.vines = !this.vines;
            changed = true;
        }
        changed |= Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed);
        ImGui.textWrapped(t("cliff.hint"));
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Height", this.height[0]);
        tag.putInt("Plateau", this.plateau[0]);
        tag.putFloat("BackSlope", this.backSlope[0]);
        tag.putFloat("Lean", this.lean[0]);
        tag.putFloat("Overhang", this.overhang[0]);
        tag.putInt("Tiers", this.tiers[0]);
        tag.putFloat("LedgeDepth", this.ledgeDepth[0]);
        tag.putFloat("Flutes", this.flutes[0]);
        tag.putFloat("Roughness", this.roughness[0]);
        tag.putFloat("HeightNoise", this.heightNoise[0]);
        tag.putFloat("Scree", this.scree[0]);
        tag.putInt("Palette", this.palette[0]);
        tag.putFloat("LayerThickness", this.layerThickness[0]);
        tag.putFloat("LayerTilt", this.layerTilt[0]);
        tag.putInt("Topsoil", this.topsoil[0]);
        tag.putFloat("Plants", this.plants[0]);
        tag.putBoolean("Vines", this.vines);
        tag.putBoolean("Flip", this.flip);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.height[0] = Math.clamp(tag.getIntOr("Height", 40), 6, 160);
        this.plateau[0] = Math.clamp(tag.getIntOr("Plateau", 24), 0, 120);
        this.backSlope[0] = tag.getFloatOr("BackSlope", 0.8f);
        this.lean[0] = tag.getFloatOr("Lean", 0.15f);
        this.overhang[0] = tag.getFloatOr("Overhang", 0.3f);
        this.tiers[0] = Math.clamp(tag.getIntOr("Tiers", 2), 0, 6);
        this.ledgeDepth[0] = tag.getFloatOr("LedgeDepth", 4f);
        this.flutes[0] = tag.getFloatOr("Flutes", 0.5f);
        this.roughness[0] = tag.getFloatOr("Roughness", 0.5f);
        this.heightNoise[0] = tag.getFloatOr("HeightNoise", 0.3f);
        this.scree[0] = tag.getFloatOr("Scree", 0.5f);
        this.palette[0] = Math.clamp(tag.getIntOr("Palette", 0), 0, Geology.CUSTOM - 1);
        this.layerThickness[0] = tag.getFloatOr("LayerThickness", 3f);
        this.layerTilt[0] = tag.getFloatOr("LayerTilt", 4f);
        this.topsoil[0] = Math.clamp(tag.getIntOr("Topsoil", 0), 0, TOPSOIL_KEYS.length - 1);
        this.plants[0] = tag.getFloatOr("Plants", 0.4f);
        this.vines = tag.getBooleanOr("Vines", true);
        this.flip = tag.getBooleanOr("Flip", false);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }
}
