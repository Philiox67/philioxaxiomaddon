package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Badlands in the selection: flat topped mesas with terraced cliffs, lone buttes and hoodoos, a winding canyon with
 * a river at the bottom, or just the coloured rock layers painted over existing terrain. Every rock face shows the
 * horizontal bands, gently bent by noise like real sediment layers.
 */
public class CanyonTool extends SelectionEditTool {

    private static final String[] MODE_KEYS = {"mesa", "buttes", "canyon", "strata"};
    private static final int MESA = 0;
    private static final int BUTTES = 1;
    private static final int CANYON = 2;
    private static final int STRATA = 3;

    private static final String[] PALETTE_KEYS = {"badlands", "desert", "red_rock", "grey", "alien", "snowy"};

    private static final Block[][] PALETTES = {
        {Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.BROWN_TERRACOTTA,
            Blocks.RED_TERRACOTTA, Blocks.WHITE_TERRACOTTA, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.RED_TERRACOTTA},
        {Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.YELLOW_TERRACOTTA, Blocks.CUT_SANDSTONE, Blocks.WHITE_TERRACOTTA,
            Blocks.SANDSTONE, Blocks.TERRACOTTA, Blocks.SMOOTH_SANDSTONE},
        {Blocks.RED_SANDSTONE, Blocks.RED_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.CUT_RED_SANDSTONE, Blocks.TERRACOTTA,
            Blocks.SMOOTH_RED_SANDSTONE, Blocks.BROWN_TERRACOTTA, Blocks.RED_SANDSTONE},
        {Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.STONE, Blocks.CALCITE, Blocks.DEEPSLATE, Blocks.ANDESITE, Blocks.DIORITE},
        {Blocks.PURPLE_TERRACOTTA, Blocks.MAGENTA_TERRACOTTA, Blocks.BLUE_TERRACOTTA, Blocks.CYAN_TERRACOTTA, Blocks.LIGHT_BLUE_TERRACOTTA,
            Blocks.PINK_TERRACOTTA, Blocks.PURPLE_TERRACOTTA, Blocks.WHITE_TERRACOTTA},
        {Blocks.STONE, Blocks.PACKED_ICE, Blocks.CALCITE, Blocks.ANDESITE, Blocks.SNOW_BLOCK, Blocks.DIORITE, Blocks.STONE, Blocks.TUFF},
    };
    private static final Block[] TOPS = {Blocks.RED_SAND, Blocks.SAND, Blocks.RED_SAND, Blocks.COARSE_DIRT, Blocks.PURPLE_CONCRETE_POWDER, Blocks.SNOW_BLOCK};

    private final int[] mode = {MESA};
    private final int[] palette = {0};
    private final int[] bandHeight = {2};
    private final float[] bandWarp = {0.5f};
    private final int[] terraces = {4};
    private final float[] coverage = {0.5f};
    private final float[] featureSize = {0.5f};
    private final int[] canyonWidth = {14};
    private boolean river = true;
    private boolean plants = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "canyon";
    }

    @Override
    public String name() {
        return t("tool.canyon");
    }

    @Override
    public char iconChar() {
        return AddonIcons.CANYON;
    }

    @Override
    protected String historyKey() {
        return "history.canyon";
    }

    /** The rock of the layer at this height, bent by noise. */
    private BlockState band(int x, int y, int z, long seed) {
        Block[] colours = PALETTES[this.palette[0]];
        double warp = Fx.fbm(x * 0.015, 0, z * 0.015, seed, 3) * this.bandWarp[0] * 14
            + Fx.noise(x * 0.06, y * 0.02, z * 0.06, seed + 9) * this.bandWarp[0] * 2;
        int layer = Math.floorDiv((int) Math.floor(y + warp), Math.max(1, this.bandHeight[0]));
        int index = Math.floorMod(layer * 7 + (int) (Fx.rand(layer, 0, 0, seed) * 3), colours.length);
        return colours[index].defaultBlockState();
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        long seed = this.variant[0] * 104729L;
        int sizeX = max.getX() - min.getX() + 1;
        int sizeZ = max.getZ() - min.getZ() + 1;
        int bottom = min.getY();
        int top = max.getY();
        int height = top - bottom + 1;
        double scale = 0.012 + (1 - this.featureSize[0]) * 0.05;
        boolean alongX = sizeX >= sizeZ;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState cover = TOPS[this.palette[0]].defaultBlockState();

        // Spots for the buttes
        int buttes = Math.max(1, (int) (sizeX * sizeZ / 900.0 * (0.3 + this.coverage[0] * 2)));
        double[][] spots = new double[buttes][3];
        java.util.Random random = new java.util.Random(seed);
        for (int i = 0; i < buttes; i++) {
            spots[i][0] = min.getX() + random.nextDouble() * sizeX;
            spots[i][1] = min.getZ() + random.nextDouble() * sizeZ;
            spots[i][2] = 2 + random.nextDouble() * (3 + this.featureSize[0] * 9);
        }

        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                if (this.mode[0] == STRATA) {
                    for (int y = bottom; y <= top; y++) {
                        if (selection.contains(x, y, z) && canvas.solid(x, y, z) && exposedOrNear(canvas, x, y, z)) {
                            canvas.set(x, y, z, this.band(x, y, z, seed));
                        }
                    }
                    continue;
                }
                // Height of the rock in this column, 0..1 of the selection
                double h;
                int floorLevel = bottom;
                int carveTop = Integer.MAX_VALUE;
                switch (this.mode[0]) {
                    case BUTTES -> {
                        double best = 0;
                        for (double[] s : spots) {
                            double d = Math.sqrt(Build.sq(x - s[0]) + Build.sq(z - s[1]));
                            double r = s[2] * (1 + 0.25 * Fx.noise(x * 0.2, 0, z * 0.2, seed + (long) s[2]));
                            if (d < r) {
                                best = Math.max(best, 1.0);
                            } else if (d < r * 2.2) {
                                // Talus slope around the foot
                                best = Math.max(best, 0.18 * (1 - (d - r) / (r * 1.2)));
                            }
                        }
                        // Thin hoodoos between them
                        if (Fx.rand(x, 0, z, seed + 1) < 0.004 * this.coverage[0]) {
                            best = Math.max(best, 0.35 + Fx.rand(x, 1, z, seed) * 0.4);
                        }
                        h = best;
                    }
                    case CANYON -> {
                        // The rock fills everything, the gorge is cut out of it
                        h = 0.92 + 0.08 * Fx.fbm(x * 0.03, 0, z * 0.03, seed, 2);
                        double along = alongX ? x : z;
                        double across = alongX ? z - (min.getZ() + sizeZ / 2.0) : x - (min.getX() + sizeX / 2.0);
                        double centre = Fx.fbm(along * 0.012, 0, 0, seed + 4, 3) * (alongX ? sizeZ : sizeX) * 0.3;
                        double d = Math.abs(across - centre);
                        double w = this.canyonWidth[0] / 2.0 * (0.8 + 0.4 * (0.5 + 0.5 * Fx.noise(along * 0.04, 1, 0, seed)));
                        // Stepped walls: wider at the top
                        if (d < w * 2.5) {
                            double depth = Math.clamp(1 - (d - w * 0.4) / (w * 2.1), 0, 1);
                            int steps = Math.max(1, this.terraces[0]);
                            double stepped = Math.ceil(depth * steps) / steps;
                            stepped = depth * 0.35 + stepped * 0.65;
                            carveTop = bottom + (int) Math.round(height * h * (1 - stepped * 0.88));
                            floorLevel = bottom + (int) Math.round(height * 0.12);
                        }
                    }
                    default -> {
                        double n = Fx.fbm(x * scale, 0, z * scale, seed, 4) * 0.5 + 0.5;
                        double threshold = 1 - this.coverage[0];
                        double edge = Math.clamp((n - threshold) / 0.08, 0, 1);
                        h = edge >= 1 ? 1 : edge * 0.9;
                        // Terraces on the cliff
                        int steps = Math.max(1, this.terraces[0]);
                        h = Math.round(h * steps) / (double) steps * 0.8 + h * 0.2;
                        h = Math.max(h, 0.06 + 0.04 * Fx.noise(x * 0.1, 0, z * 0.1, seed + 2));
                    }
                }
                int columnTop = bottom + (int) Math.round((height - 1) * Math.clamp(h, 0, 1));
                for (int y = bottom; y <= columnTop; y++) {
                    if (!selection.contains(x, y, z)) {
                        continue;
                    }
                    if (y > carveTop) {
                        if (!canvas.get(x, y, z).isAir()) {
                            canvas.set(x, y, z, air);
                        }
                        continue;
                    }
                    canvas.set(x, y, z, this.band(x, y, z, seed));
                }
                int surface = Math.min(columnTop, carveTop);
                if (!selection.contains(x, surface, z)) {
                    continue;
                }
                // River on the canyon floor
                if (this.mode[0] == CANYON && carveTop != Integer.MAX_VALUE && surface <= floorLevel + 1 && this.river) {
                    canvas.set(x, surface, z, Blocks.GRAVEL.defaultBlockState());
                    if (selection.contains(x, surface + 1, z)) {
                        canvas.set(x, surface + 1, z, water);
                    }
                    continue;
                }
                // Sand on flat tops, plants here and there
                boolean flat = surface >= top - 1 || this.mode[0] != CANYON;
                if (flat && Fx.rand(x, surface, z, seed + 5) < 0.85) {
                    canvas.set(x, surface, z, cover);
                }
                if (this.plants && selection.contains(x, surface + 1, z) && canvas.free(x, surface + 1, z)) {
                    double r = Fx.rand(x, surface + 1, z, seed + 6);
                    if (r < 0.012) {
                        int cactus = 1 + (int) (Fx.rand(x, 3, z, seed) * 3);
                        if (this.palette[0] != 3 && this.palette[0] != 5) {
                            for (int k = 1; k <= cactus && selection.contains(x, surface + k, z); k++) {
                                canvas.set(x, surface + k, z, Blocks.CACTUS.defaultBlockState());
                            }
                            // Cactus needs sand under it
                            canvas.set(x, surface, z, cover.is(Blocks.SNOW_BLOCK) ? Blocks.SAND.defaultBlockState() : cover);
                        }
                    } else if (r < 0.05) {
                        canvas.set(x, surface + 1, z, (this.palette[0] == 5 ? Blocks.SHORT_GRASS : Blocks.DEAD_BUSH).defaultBlockState());
                    } else if (r < 0.07 && this.palette[0] != 5) {
                        canvas.set(x, surface + 1, z, Blocks.SHORT_DRY_GRASS.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Only layers that can be seen (or are just behind the surface) are recoloured. */
    private static boolean exposedOrNear(Canvas canvas, int x, int y, int z) {
        for (int d = 1; d <= 2; d++) {
            if (!canvas.solid(x + d, y, z) || !canvas.solid(x - d, y, z) || !canvas.solid(x, y + d, z)
                || !canvas.solid(x, y, z + d) || !canvas.solid(x, y, z - d)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("canyon.mode", this.mode, MODE_KEYS, "canyon.mode.");
        changed |= TreeTool.combo("canyon.palette", this.palette, PALETTE_KEYS, "canyon.palette.");
        changed |= ImGui.sliderInt(t("canyon.band_height"), this.bandHeight, 1, 8);
        changed |= ImGui.sliderFloat(t("canyon.band_warp"), this.bandWarp, 0.0f, 1.0f, "%.2f");
        if (this.mode[0] != STRATA) {
            if (this.mode[0] != BUTTES) {
                changed |= ImGui.sliderInt(t("canyon.terraces"), this.terraces, 1, 10);
            }
            if (this.mode[0] == CANYON) {
                changed |= ImGui.sliderInt(t("canyon.width"), this.canyonWidth, 4, 60);
                if (ImGui.checkbox(t("canyon.river"), this.river)) {
                    this.river = !this.river;
                    changed = true;
                }
            } else {
                changed |= ImGui.sliderFloat(t("canyon.coverage"), this.coverage, 0.05f, 1.0f, "%.2f");
                changed |= ImGui.sliderFloat(t("canyon.size"), this.featureSize, 0.0f, 1.0f, "%.2f");
            }
            if (ImGui.checkbox(t("canyon.plants"), this.plants)) {
                this.plants = !this.plants;
                changed = true;
            }
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, this.mode[0] == STRATA ? "canyon.hint_strata" : "canyon.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Mode", this.mode[0]);
        tag.putInt("Palette", this.palette[0]);
        tag.putInt("BandHeight", this.bandHeight[0]);
        tag.putFloat("BandWarp", this.bandWarp[0]);
        tag.putInt("Terraces", this.terraces[0]);
        tag.putFloat("Coverage", this.coverage[0]);
        tag.putFloat("Size", this.featureSize[0]);
        tag.putInt("CanyonWidth", this.canyonWidth[0]);
        tag.putBoolean("River", this.river);
        tag.putBoolean("Plants", this.plants);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.mode[0] = Math.clamp(tag.getIntOr("Mode", MESA), 0, MODE_KEYS.length - 1);
        this.palette[0] = Math.clamp(tag.getIntOr("Palette", 0), 0, PALETTE_KEYS.length - 1);
        this.bandHeight[0] = Math.clamp(tag.getIntOr("BandHeight", 2), 1, 8);
        this.bandWarp[0] = tag.getFloatOr("BandWarp", 0.5f);
        this.terraces[0] = Math.clamp(tag.getIntOr("Terraces", 4), 1, 10);
        this.coverage[0] = tag.getFloatOr("Coverage", 0.5f);
        this.featureSize[0] = tag.getFloatOr("Size", 0.5f);
        this.canyonWidth[0] = Math.clamp(tag.getIntOr("CanyonWidth", 14), 4, 60);
        this.river = tag.getBooleanOr("River", true);
        this.plants = tag.getBooleanOr("Plants", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
