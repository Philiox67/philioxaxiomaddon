package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Mountain range brush: click points along a ridge and a whole range rises from the ground, with sharp ridges,
 * several peaks, side ridges, cliffs, scree at the foot and snow above the snow line. One click makes a single
 * mountain. Materials follow the steepness: grass on gentle slopes, rock on steep ones.
 */
public class MountainTool extends PathEditTool {

    private static final String[] PALETTE_KEYS = {"alpine", "dolomite", "desert", "volcanic", "badlands", "nordic", "mossy"};

    private static final String[] TYPE_KEYS = {"classic", "stacked_rocks"};
    private static final int STACKED = 1;

    private final int[] type = {0};
    private final int[] stoneSize = {7};
    private final float[] gaps = {0.4f};
    private final int[] height = {40};
    private final int[] width = {28};
    private final float[] peaks = {0.6f};
    private final float[] sharpness = {0.6f};
    private final float[] roughness = {0.5f};
    private final float[] snowLine = {0.7f};
    private final int[] palette = {0};
    private boolean vegetation = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "mountain";
    }

    @Override
    public String name() {
        return t("tool.mountain");
    }

    @Override
    public char iconChar() {
        return AddonIcons.MOUNTAIN;
    }

    @Override
    protected String historyKey() {
        return "history.mountain";
    }

    @Override
    protected int minPoints() {
        return 1;
    }

    /** Ridged noise from 0 to 1: sharp crests where normal noise crosses zero. */
    private static double ridged(double x, double z, long seed, int octaves) {
        double sum = 0;
        double amplitude = 1;
        double total = 0;
        for (int i = 0; i < octaves; i++) {
            double n = 1 - Math.abs(Fx.noise(x, 0, z, seed + i * 31L));
            sum += n * n * amplitude;
            total += amplitude;
            x *= 2.1;
            z *= 2.1;
            amplitude *= 0.5;
        }
        return sum / total;
    }

    @Override
    protected void build(Canvas canvas, List<Point> points) {
        long seed = this.variant[0] * 104729L;
        List<double[]> ridge = curve(points, 1.0);
        double w = Math.max(4, this.width[0]);
        double h = Math.max(4, this.height[0]);
        // Bounds
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (double[] p : ridge) {
            minX = Math.min(minX, p[0]);
            maxX = Math.max(maxX, p[0]);
            minZ = Math.min(minZ, p[2]);
            maxZ = Math.max(maxZ, p[2]);
        }
        int reach = (int) Math.ceil(w * 1.6);
        int x0 = (int) Math.floor(minX) - reach;
        int x1 = (int) Math.ceil(maxX) + reach;
        int z0 = (int) Math.floor(minZ) - reach;
        int z1 = (int) Math.ceil(maxZ) + reach;
        if ((long) (x1 - x0) * (z1 - z0) > 1_500_000L) {
            return;
        }
        // Total ridge length, to place peaks along it
        double[] along = new double[ridge.size()];
        for (int i = 1; i < ridge.size(); i++) {
            double[] a = ridge.get(i - 1);
            double[] b = ridge.get(i);
            along[i] = along[i - 1] + Math.hypot(b[0] - a[0], b[2] - a[2]);
        }

        Long2DoubleOpenHashMap heights = new Long2DoubleOpenHashMap();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                // Distance to the ridge line and how far along it the closest point is
                double best = Double.MAX_VALUE;
                double bestAlong = 0;
                for (int i = 0; i < ridge.size(); i++) {
                    double[] p = ridge.get(i);
                    double d = (x + 0.5 - p[0]) * (x + 0.5 - p[0]) + (z + 0.5 - p[2]) * (z + 0.5 - p[2]);
                    if (d < best) {
                        best = d;
                        bestAlong = along[i];
                    }
                }
                double dist = Math.sqrt(best);
                // Bend the distance with noise so the flanks get side ridges and valleys
                dist *= 1 + 0.45 * this.roughness[0] * Fx.fbm(x / (w * 0.6), 0, z / (w * 0.6), seed + 2, 3);
                double r = dist / w;
                if (r >= 1.5) {
                    continue;
                }
                double profile = Math.pow(Math.max(0, 1 - r / 1.5), 1.4 + this.sharpness[0] * 1.2);
                double peakWave = 0.55 + 0.45 * (0.5 + 0.5 * Fx.noise(bestAlong / (w * 0.7) * (0.5 + this.peaks[0]), 0, 0, seed + 3));
                double crest = ridged(x / (w * 0.45), z / (w * 0.45), seed + 4, 4);
                double detail = Fx.fbm(x / 6.0, 0, z / 6.0, seed + 5, 3);
                double value = h * profile * (this.peaks[0] * peakWave + (1 - this.peaks[0]) * 0.85)
                    * (0.7 + 0.3 * crest * (0.5 + this.sharpness[0]))
                    + detail * this.roughness[0] * 3 * profile;
                if (value > 0.5) {
                    heights.put(BlockPos.asLong(x, 0, z), value);
                }
            }
        }

        if (this.type[0] == STACKED) {
            this.stacked(canvas, heights, (int) Math.floor(ridge.getFirst()[1]), seed, h, x0, x1, z0, z1);
            return;
        }

        for (Long2DoubleOpenHashMap.Entry entry : heights.long2DoubleEntrySet()) {
            int x = BlockPos.getX(entry.getLongKey());
            int z = BlockPos.getZ(entry.getLongKey());
            double value = entry.getDoubleValue();
            int ground = this.ground(canvas, x, (int) Math.floor(ridge.getFirst()[1]), z);
            int top = ground + (int) Math.round(value);
            // Steepness from neighbouring heights
            double slope = 0;
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                double other = heights.getOrDefault(BlockPos.asLong(x + d[0], 0, z + d[1]), 0);
                slope = Math.max(slope, Math.abs(value - other));
            }
            double t = value / h;
            for (int y = ground + 1; y <= top; y++) {
                int fromTop = top - y;
                canvas.set(x, y, z, this.material(x, y, z, fromTop, slope, t, seed).defaultBlockState());
            }
            boolean snowy = t > this.snowLine[0] + 0.06 * Fx.noise(x / 5.0, 0, z / 5.0, seed + 6);
            if (snowy && slope < 2.5) {
                canvas.set(x, top + 1, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + (int) ((t - this.snowLine[0]) * 10) % 4));
            } else if (this.vegetation && slope < 1.2 && t < this.snowLine[0] - 0.15) {
                double roll = Fx.rand(x, top, z, seed + 7);
                if (roll < 0.25) {
                    canvas.setIfFree(x, top + 1, z, (roll < 0.05 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState());
                }
            }
        }
    }

    /**
     * The mountain as towers of stacked stones, like the Tor shape: the height field only gives the outline, and
     * every tower is a pile of rounded blocks with gaps between the towers and notches between the stones.
     */
    private void stacked(Canvas canvas, Long2DoubleOpenHashMap heights, int fromY, long seed, double h,
                         int x0, int x1, int z0, int z1) {
        double size = Math.max(2, this.stoneSize[0]);
        double gap = this.gaps[0];
        double spacing = size * (0.95 + gap * 0.35);
        int nx = (int) Math.ceil((x1 - x0) / spacing);
        int nz = (int) Math.ceil((z1 - z0) / spacing);
        for (int ix = 0; ix <= nx; ix++) {
            for (int iz = 0; iz <= nz; iz++) {
                // Every other row shifted by half, so the towers do not stand in straight lines
                double tx = x0 + (ix + (iz % 2) * 0.5) * spacing + (Fx.rand(ix, 1, iz, seed) - 0.5) * spacing * 0.5;
                double tz = z0 + iz * spacing + (Fx.rand(ix, 2, iz, seed) - 0.5) * spacing * 0.5;
                int cx = (int) Math.floor(tx);
                int cz = (int) Math.floor(tz);
                double top = heights.getOrDefault(BlockPos.asLong(cx, 0, cz), 0);
                if (top < 1.5) {
                    continue;
                }
                int ground = this.ground(canvas, cx, fromY, cz);
                double y = ground + 1 - size * 0.2;
                for (int k = 0; k < 64 && y < ground + top; k++) {
                    double thick = size * (0.55 + 0.45 * Fx.rand(ix * 31 + k, 3, iz, seed));
                    double remaining = ground + top - y;
                    if (remaining < thick * 0.35) {
                        break;
                    }
                    thick = Math.min(thick, remaining * 1.3);
                    double shrink = 1 - 0.25 * Math.min(1, (y - ground) / Math.max(1, top));
                    double radius = size * 0.5 * (0.85 + 0.3 * Fx.rand(ix, k, iz * 7 + 4, seed)) * (1 - gap * 0.25) * shrink;
                    double depth = radius * (0.75 + 0.35 * Fx.rand(ix, k, iz * 7 + 5, seed));
                    double ox = (Fx.rand(ix, k, iz * 7 + 6, seed) - 0.5) * size * 0.3;
                    double oz = (Fx.rand(ix, k, iz * 7 + 7, seed) - 0.5) * size * 0.3;
                    double angle = Fx.rand(ix, k, iz * 7 + 8, seed) * Math.PI;
                    double power = 3 + Fx.rand(ix, k, iz * 7 + 9, seed) * 2.5;
                    this.stone(canvas, tx + ox, y + thick / 2, tz + oz, radius, thick / 2, depth, angle, power, ground, h, seed);
                    y += thick * (0.95 - gap * 0.1);
                }
            }
        }
    }

    /** One rounded stone, coloured with the palette; mossy or snowy on top. */
    private void stone(Canvas canvas, double cx, double cy, double cz, double a, double b, double d, double angle,
                       double power, int ground, double h, long seed) {
        int reach = (int) Math.ceil(Math.max(a, d) * 1.2) + 1;
        int up = (int) Math.ceil(b * 1.2) + 1;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        int bx = (int) Math.floor(cx);
        int by = (int) Math.floor(cy);
        int bz = (int) Math.floor(cz);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = up; dy >= -up; dy--) {
                    int px = bx + dx;
                    int py = by + dy;
                    int pz = bz + dz;
                    if (!this.inStone(px, py, pz, cx, cy, cz, a, b, d, cos, sin, power, seed)) {
                        continue;
                    }
                    boolean top = !this.inStone(px, py + 1, pz, cx, cy, cz, a, b, d, cos, sin, power, seed);
                    double t = (py - ground) / h;
                    BlockState state = this.material(px, py, pz, top ? 0 : 2, 2.5, t, seed).defaultBlockState();
                    boolean snowy = t > this.snowLine[0] + 0.06 * Fx.noise(px / 5.0, 0, pz / 5.0, seed + 6);
                    if (top && this.vegetation && !snowy && t < this.snowLine[0] - 0.1 && Fx.rand(px, py, pz, seed + 12) < 0.3) {
                        state = Blocks.MOSS_BLOCK.defaultBlockState();
                    }
                    canvas.set(px, py, pz, state);
                    if (top && snowy) {
                        canvas.setIfFree(px, py + 1, pz, Blocks.SNOW.defaultBlockState());
                    } else if (top && this.vegetation && state.is(Blocks.MOSS_BLOCK) && Fx.rand(px, py + 1, pz, seed + 13) < 0.3) {
                        canvas.setIfFree(px, py + 1, pz, Blocks.MOSS_CARPET.defaultBlockState());
                    }
                }
            }
        }
    }

    private boolean inStone(int px, int py, int pz, double cx, double cy, double cz, double a, double b, double d,
                            double cos, double sin, double power, long seed) {
        double dx = px + 0.5 - cx;
        double dy = py + 0.5 - cy;
        double dz = pz + 0.5 - cz;
        double lx = dx * cos - dz * sin;
        double lz = dx * sin + dz * cos;
        double v = Math.pow(Math.abs(lx) / a, power) + Math.pow(Math.abs(dy) / b, power) + Math.pow(Math.abs(lz) / d, power);
        return v <= 1 + 0.3 * this.roughness[0] * Fx.noise(px / 3.0, py / 3.0, pz / 3.0, seed + 9);
    }

    private int ground(Canvas canvas, int x, int fromY, int z) {
        for (int y = fromY + 30; y > fromY - 60; y--) {
            if (canvas.solid(x, y, z) && !canvas.solid(x, y + 1, z)) {
                return y;
            }
        }
        return fromY;
    }

    private Block material(int x, int y, int z, int fromTop, double slope, double t, long seed) {
        double n = Fx.noise(x / 3.0, y / 3.0, z / 3.0, seed + 8);
        boolean steep = slope >= 2;
        boolean snow = t > this.snowLine[0] + 0.06 * Fx.noise(x / 5.0, 0, z / 5.0, seed + 6);
        if (fromTop == 0 && snow && slope < 3) {
            return slope >= 1.5 && n > 0.4 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK;
        }
        switch (this.palette[0]) {
            case 1 -> {
                // Dolomite: pale bands of calcite, diorite and stone
                int band = Math.floorMod((int) Math.floor(y / 3.0 + n), 4);
                if (fromTop == 0 && !steep && t < 0.5) {
                    return Blocks.GRASS_BLOCK;
                }
                return band == 0 ? Blocks.CALCITE : band == 1 ? Blocks.DIORITE : band == 2 ? Blocks.SMOOTH_STONE : Blocks.ANDESITE;
            }
            case 2 -> {
                int band = Math.floorMod((int) Math.floor(y / 2.0 + n * 1.5), 5);
                return band == 0 ? Blocks.RED_SANDSTONE : band == 1 ? Blocks.SANDSTONE : band == 2 ? Blocks.SMOOTH_SANDSTONE
                    : band == 3 ? Blocks.TERRACOTTA : Blocks.CUT_SANDSTONE;
            }
            case 3 -> {
                if (fromTop == 0 && !steep) {
                    return n > 0.3 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE;
                }
                return n > 0.2 ? Blocks.BASALT : n > -0.3 ? Blocks.BLACKSTONE : Blocks.TUFF;
            }
            case 4 -> {
                Block[] bands = {Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.RED_TERRACOTTA,
                    Blocks.WHITE_TERRACOTTA, Blocks.BROWN_TERRACOTTA, Blocks.LIGHT_GRAY_TERRACOTTA};
                return bands[Math.floorMod((int) Math.floor(y / 2.0 + n * 0.8), bands.length)];
            }
            case 5 -> {
                if (fromTop == 0 && !steep) {
                    return n > 0.2 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
                }
                return n > 0.35 ? Blocks.COBBLED_DEEPSLATE : n > -0.1 ? Blocks.DEEPSLATE : Blocks.TUFF;
            }
            case 6 -> {
                if (fromTop <= 1 && slope < 3) {
                    return fromTop == 0 ? Blocks.MOSS_BLOCK : Blocks.DIRT;
                }
                return n > 0.2 ? Blocks.MOSSY_COBBLESTONE : n > -0.2 ? Blocks.STONE : Blocks.ANDESITE;
            }
            default -> {
                // Alpine: grass low, scree and gravel on mid slopes, grey rock on cliffs
                if (fromTop == 0 && !steep && t < 0.45) {
                    return Blocks.GRASS_BLOCK;
                }
                if (fromTop <= 2 && !steep && t < 0.45) {
                    return Blocks.DIRT;
                }
                if (fromTop == 0 && slope < 1.6 && t < 0.7 && n > 0.2) {
                    return Blocks.GRAVEL;
                }
                return n > 0.4 ? Blocks.ANDESITE : n > -0.15 ? Blocks.STONE : n > -0.45 ? Blocks.TUFF : Blocks.COBBLESTONE;
            }
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("mountain.type", this.type, TYPE_KEYS, "mountain.type.");
        if (this.type[0] == STACKED) {
            changed |= ImGui.sliderInt(t("mountain.stone_size"), this.stoneSize, 2, 24);
            changed |= ImGui.sliderFloat(t("mountain.gaps"), this.gaps, 0.0f, 1.0f, "%.2f");
        }
        changed |= TreeTool.combo("mountain.palette", this.palette, PALETTE_KEYS, "mountain.palette.");
        changed |= ImGui.sliderInt(t("mountain.height"), this.height, 6, 160);
        changed |= ImGui.sliderInt(t("mountain.width"), this.width, 6, 120);
        changed |= ImGui.sliderFloat(t("mountain.peaks"), this.peaks, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("mountain.sharpness"), this.sharpness, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("mountain.roughness"), this.roughness, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("mountain.snow_line"), this.snowLine, 0.2f, 1.05f, "%.2f");
        if (ImGui.checkbox(t("mountain.vegetation"), this.vegetation)) {
            this.vegetation = !this.vegetation;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        ImGui.textWrapped(t("mountain.hint"));
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Type", this.type[0]);
        tag.putInt("StoneSize", this.stoneSize[0]);
        tag.putFloat("Gaps", this.gaps[0]);
        tag.putInt("Height", this.height[0]);
        tag.putInt("Width", this.width[0]);
        tag.putFloat("Peaks", this.peaks[0]);
        tag.putFloat("Sharpness", this.sharpness[0]);
        tag.putFloat("Roughness", this.roughness[0]);
        tag.putFloat("SnowLine", this.snowLine[0]);
        tag.putInt("Palette", this.palette[0]);
        tag.putBoolean("Vegetation", this.vegetation);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.type[0] = Math.clamp(tag.getIntOr("Type", 0), 0, TYPE_KEYS.length - 1);
        this.stoneSize[0] = Math.clamp(tag.getIntOr("StoneSize", 7), 2, 24);
        this.gaps[0] = tag.getFloatOr("Gaps", 0.4f);
        this.height[0] = Math.clamp(tag.getIntOr("Height", 40), 6, 160);
        this.width[0] = Math.clamp(tag.getIntOr("Width", 28), 6, 120);
        this.peaks[0] = tag.getFloatOr("Peaks", 0.6f);
        this.sharpness[0] = tag.getFloatOr("Sharpness", 0.6f);
        this.roughness[0] = tag.getFloatOr("Roughness", 0.5f);
        this.snowLine[0] = tag.getFloatOr("SnowLine", 0.7f);
        this.palette[0] = Math.clamp(tag.getIntOr("Palette", 0), 0, PALETTE_KEYS.length - 1);
        this.vegetation = tag.getBooleanOr("Vegetation", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
