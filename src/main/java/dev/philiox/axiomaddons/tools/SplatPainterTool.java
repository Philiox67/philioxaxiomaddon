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
 * Paints the terrain surface in the selection by its shape, like a splat map: every column gets a material from
 * its slope, height, the side it faces and whether it lies in a hollow or on a ridge. Cliffs turn to rock, steep
 * slopes to scree, hollows get lush or wet, the peaks get snow that reaches further down on the shady north side.
 */
public class SplatPainterTool extends SelectionEditTool {

    private static final String[] PRESET_KEYS = {"alpine", "temperate", "autumn", "desert", "badlands", "tundra",
        "jungle", "volcanic", "mediterranean"};

    /** The materials of one preset; arrays are mixed by noise patches. */
    private record Preset(Block[] flat, Block[] lush, Block[] steep, Block[] cliff, Block[] snow, Block[] ridge,
                          Block under, Block[] plants, Block[] hollowPlants) {
    }

    private final int[] preset = {0};
    private final float[] steepAngle = {30f};
    private final float[] cliffAngle = {50f};
    private final float[] snowLine = {0.75f};
    private final float[] northEffect = {0.5f};
    private final float[] hollows = {0.5f};
    private final float[] ridges = {0.4f};
    private final float[] patchSize = {8f};
    private final float[] blend = {0.5f};
    private final int[] depth = {3};
    private final float[] plants = {0.35f};
    private boolean onlyNatural = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "splat";
    }

    @Override
    public String name() {
        return t("tool.splat");
    }

    @Override
    public char iconChar() {
        return AddonIcons.SPLAT;
    }

    @Override
    protected String historyKey() {
        return "history.splat";
    }

    private static Block[] b(Block... blocks) {
        return blocks;
    }

    private static Preset preset(int index) {
        return switch (index) {
            case 1 -> new Preset(b(Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.PODZOL),
                b(Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.PODZOL), b(Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.GRAVEL),
                b(Blocks.STONE, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE, Blocks.TUFF), b(Blocks.SNOW_BLOCK),
                b(Blocks.COARSE_DIRT, Blocks.STONE), Blocks.DIRT,
                b(Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.FERN, Blocks.BUSH, Blocks.DANDELION),
                b(Blocks.FERN, Blocks.LARGE_FERN, Blocks.MOSS_CARPET, Blocks.BROWN_MUSHROOM));
            case 2 -> new Preset(b(Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT),
                b(Blocks.PODZOL, Blocks.MOSS_BLOCK, Blocks.ROOTED_DIRT), b(Blocks.COARSE_DIRT, Blocks.GRAVEL, Blocks.PODZOL),
                b(Blocks.STONE, Blocks.GRANITE, Blocks.ANDESITE), b(Blocks.SNOW_BLOCK),
                b(Blocks.COARSE_DIRT, Blocks.GRANITE), Blocks.DIRT,
                b(Blocks.LEAF_LITTER, Blocks.LEAF_LITTER, Blocks.SHORT_GRASS, Blocks.FERN, Blocks.SWEET_BERRY_BUSH),
                b(Blocks.LEAF_LITTER, Blocks.RED_MUSHROOM, Blocks.BROWN_MUSHROOM, Blocks.FERN));
            case 3 -> new Preset(b(Blocks.SAND, Blocks.SAND, Blocks.SANDSTONE),
                b(Blocks.SMOOTH_SANDSTONE, Blocks.SAND), b(Blocks.SANDSTONE, Blocks.RED_SAND, Blocks.GRAVEL),
                b(Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE), b(Blocks.SMOOTH_SANDSTONE),
                b(Blocks.RED_SAND, Blocks.SANDSTONE), Blocks.SANDSTONE,
                b(Blocks.DEAD_BUSH, Blocks.SHORT_DRY_GRASS, Blocks.SHORT_DRY_GRASS), b(Blocks.DEAD_BUSH, Blocks.CACTUS));
            case 4 -> new Preset(b(Blocks.RED_SAND, Blocks.RED_SAND, Blocks.COARSE_DIRT),
                b(Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT), b(Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.RED_SAND),
                b(Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.BROWN_TERRACOTTA, Blocks.WHITE_TERRACOTTA),
                b(Blocks.WHITE_TERRACOTTA), b(Blocks.RED_SANDSTONE, Blocks.TERRACOTTA), Blocks.TERRACOTTA,
                b(Blocks.DEAD_BUSH, Blocks.SHORT_DRY_GRASS), b(Blocks.SHORT_GRASS, Blocks.DEAD_BUSH));
            case 5 -> new Preset(b(Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT),
                b(Blocks.PODZOL, Blocks.MOSS_BLOCK, Blocks.SNOW_BLOCK), b(Blocks.GRAVEL, Blocks.STONE, Blocks.PACKED_ICE),
                b(Blocks.STONE, Blocks.ANDESITE, Blocks.CALCITE, Blocks.PACKED_ICE), b(Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW),
                b(Blocks.STONE, Blocks.GRAVEL), Blocks.DIRT,
                b(Blocks.SNOW, Blocks.SNOW, Blocks.SHORT_GRASS), b(Blocks.SNOW, Blocks.SWEET_BERRY_BUSH));
            case 6 -> new Preset(b(Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, Blocks.PODZOL),
                b(Blocks.MUD, Blocks.MOSS_BLOCK, Blocks.MUDDY_MANGROVE_ROOTS), b(Blocks.ROOTED_DIRT, Blocks.MOSS_BLOCK, Blocks.COARSE_DIRT),
                b(Blocks.MOSSY_COBBLESTONE, Blocks.STONE, Blocks.MOSS_BLOCK, Blocks.TUFF), b(Blocks.MOSS_BLOCK),
                b(Blocks.GRASS_BLOCK, Blocks.MOSSY_COBBLESTONE), Blocks.DIRT,
                b(Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.BUSH, Blocks.LARGE_FERN),
                b(Blocks.FERN, Blocks.MOSS_CARPET, Blocks.LARGE_FERN));
            case 7 -> new Preset(b(Blocks.BLACKSTONE, Blocks.BASALT, Blocks.TUFF, Blocks.COARSE_DIRT),
                b(Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE), b(Blocks.TUFF, Blocks.GRAVEL, Blocks.SMOOTH_BASALT),
                b(Blocks.BASALT, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.DEEPSLATE), b(Blocks.TUFF, Blocks.CALCITE),
                b(Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE), Blocks.BLACKSTONE,
                b(Blocks.DEAD_BUSH), b(Blocks.DEAD_BUSH));
            case 8 -> new Preset(b(Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.GRASS_BLOCK, Blocks.PACKED_MUD),
                b(Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK), b(Blocks.COARSE_DIRT, Blocks.PACKED_MUD, Blocks.GRAVEL),
                b(Blocks.CALCITE, Blocks.DIORITE, Blocks.STONE, Blocks.SMOOTH_STONE), b(Blocks.CALCITE),
                b(Blocks.CALCITE, Blocks.COARSE_DIRT), Blocks.DIRT,
                b(Blocks.SHORT_DRY_GRASS, Blocks.SHORT_GRASS, Blocks.BUSH, Blocks.WILDFLOWERS), b(Blocks.SHORT_GRASS, Blocks.BUSH));
            default -> new Preset(b(Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT),
                b(Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.PODZOL), b(Blocks.GRAVEL, Blocks.ANDESITE, Blocks.COARSE_DIRT, Blocks.STONE),
                b(Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.DIORITE), b(Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW),
                b(Blocks.STONE, Blocks.GRAVEL), Blocks.DIRT,
                b(Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.FERN, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY),
                b(Blocks.FERN, Blocks.MOSS_CARPET, Blocks.SHORT_GRASS));
        };
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        int sx = max.getX() - min.getX() + 1;
        int sz = max.getZ() - min.getZ() + 1;
        long seed = this.variant[0] * 4241L;
        // Surface height per column, plus a ring around the selection for clean slopes at its edge
        int pad = 4;
        int wx = sx + pad * 2;
        int wz = sz + pad * 2;
        int[] top = new int[wx * wz];
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int x = 0; x < wx; x++) {
            for (int z = 0; z < wz; z++) {
                int gx = min.getX() - pad + x;
                int gz = min.getZ() - pad + z;
                int y = Build.ground(canvas, gx, max.getY(), gz, 2, max.getY() - min.getY() + 2);
                top[x * wz + z] = y;
                boolean inside = x >= pad && z >= pad && x < pad + sx && z < pad + sz && y != Integer.MIN_VALUE;
                if (inside) {
                    lowest = Math.min(lowest, y);
                    highest = Math.max(highest, y);
                }
            }
        }
        if (lowest == Integer.MAX_VALUE) {
            return;
        }
        // Columns without ground take their neighbour's height, so slopes do not jump at holes
        for (int i = 0; i < top.length; i++) {
            if (top[i] == Integer.MIN_VALUE) {
                top[i] = lowest;
            }
        }
        double range = Math.max(1, highest - lowest);
        Preset p = preset(this.preset[0]);
        double steep = Math.tan(Math.toRadians(this.steepAngle[0]));
        double cliff = Math.tan(Math.toRadians(Math.max(this.cliffAngle[0], this.steepAngle[0] + 1)));
        double size = Math.max(2, this.patchSize[0]);

        for (int x = pad; x < pad + sx; x++) {
            for (int z = pad; z < pad + sz; z++) {
                int gx = min.getX() - pad + x;
                int gz = min.getZ() - pad + z;
                int y = top[x * wz + z];
                if (!selection.contains(gx, y, gz) && !selection.contains(gx, y + 1, gz)) {
                    continue;
                }
                BlockState current = canvas.get(gx, y, gz);
                if (!canvas.solid(gx, y, gz) || (this.onlyNatural && !Geology.natural(current))) {
                    continue;
                }
                // Slope from neighbours two blocks away, smoother than direct neighbours
                double dx = (h(top, x + 2, z, wx, wz) - h(top, x - 2, z, wx, wz)) / 4.0;
                double dz = (h(top, x, z + 2, wx, wz) - h(top, x, z - 2, wx, wz)) / 4.0;
                double grad = Math.sqrt(dx * dx + dz * dz);
                // The steepest single step catches one block walls the average misses
                int step = 0;
                for (int[] o : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    step = Math.max(step, y - h(top, x + o[0], z + o[1], wx, wz));
                }
                grad = Math.max(grad, step >= 3 ? 1.6 : 0);
                // Hollows and ridges: compare with the average height around
                double around = 0;
                int count = 0;
                for (int ox = -3; ox <= 3; ox++) {
                    for (int oz = -3; oz <= 3; oz++) {
                        if (ox * ox + oz * oz <= 9 && (ox != 0 || oz != 0)) {
                            around += h(top, x + ox, z + oz, wx, wz);
                            count++;
                        }
                    }
                }
                double curvature = around / count - y;
                // Facing north means the ground rises to the south: dz > 0 in Minecraft (north is -z)
                double north = grad > 0.05 ? Math.clamp(dz / grad, -1, 1) : 0;
                double height = (y - lowest) / range;
                double edge = this.blend[0] * 0.6 * Fx.fbm(gx / 6.0, 0, gz / 6.0, seed + 1, 2);

                Block[] zone;
                int layers = this.depth[0];
                boolean plantsAllowed = false;
                Block[] plantSet = p.plants();
                double snowAt = this.snowLine[0] - north * this.northEffect[0] * 0.18 + edge * 0.15;
                if (grad + edge * 0.4 > cliff) {
                    zone = p.cliff();
                    layers = Math.max(layers, 2);
                } else if (this.snowLine[0] < 1 && height > snowAt) {
                    zone = p.snow();
                } else if (grad + edge * 0.3 > steep) {
                    zone = p.steep();
                } else if (curvature > (1.2 - this.hollows[0]) * 1.5 + edge && this.hollows[0] > 0) {
                    zone = p.lush();
                    plantsAllowed = true;
                    plantSet = p.hollowPlants();
                } else if (curvature < -(1.2 - this.ridges[0]) * 1.5 - edge && this.ridges[0] > 0) {
                    zone = p.ridge();
                } else {
                    zone = p.flat();
                    plantsAllowed = true;
                }
                Block surface = pick(zone, gx, gz, size, seed + 2);
                canvas.set(gx, y, gz, surface.defaultBlockState());
                // Soil under soft surfaces, rock zones are rock all the way
                boolean soft = surface == Blocks.GRASS_BLOCK || surface == Blocks.PODZOL || surface == Blocks.MOSS_BLOCK
                    || surface == Blocks.SAND || surface == Blocks.RED_SAND || surface == Blocks.MUD || surface == Blocks.SNOW_BLOCK
                    || surface == Blocks.COARSE_DIRT || surface == Blocks.ROOTED_DIRT || surface == Blocks.PACKED_MUD
                    || surface == Blocks.POWDER_SNOW;
                for (int k = 1; k < layers; k++) {
                    BlockState below = canvas.get(gx, y - k, gz);
                    if (!canvas.solid(gx, y - k, gz) || (this.onlyNatural && !Geology.natural(below))) {
                        break;
                    }
                    Block fill = soft ? p.under() : pick(zone, gx, gz + k * 13, size, seed + 3 + k);
                    if (surface == Blocks.SNOW_BLOCK || surface == Blocks.POWDER_SNOW) {
                        fill = k == 1 ? Blocks.SNOW_BLOCK : p.under();
                    }
                    canvas.set(gx, y - k, gz, fill.defaultBlockState());
                }
                // Old plants on top go when the ground changes
                BlockState above = canvas.get(gx, y + 1, gz);
                boolean grows = surface == Blocks.GRASS_BLOCK || surface == Blocks.PODZOL || surface == Blocks.MOSS_BLOCK
                    || surface == Blocks.SAND || surface == Blocks.RED_SAND || surface == Blocks.COARSE_DIRT || surface == Blocks.MUD
                    || surface == Blocks.SNOW_BLOCK || surface == Blocks.ROOTED_DIRT;
                if (!above.isAir() && above.canBeReplaced() && !grows) {
                    canvas.set(gx, y + 1, gz, Blocks.AIR.defaultBlockState());
                }
                if (plantsAllowed && grows && canvas.air(gx, y + 1, gz)) {
                    double roll = Fx.rand(gx, y, gz, seed + 9);
                    double density = this.plants[0] * (0.4 + 0.6 * (Fx.noise(gx / 9.0, 0, gz / 9.0, seed + 10) * 0.5 + 0.5));
                    if (roll < density * 0.6) {
                        Block plant = plantSet[(int) (Fx.rand(gx, y + 1, gz, seed + 11) * plantSet.length)];
                        this.plant(canvas, gx, y + 1, gz, plant, surface);
                    }
                }
            }
        }
    }

    private void plant(Canvas canvas, int x, int y, int z, Block plant, Block ground) {
        BlockState state = plant.defaultBlockState();
        if (plant == Blocks.CACTUS && ground != Blocks.SAND && ground != Blocks.RED_SAND) {
            return;
        }
        if (plant == Blocks.TALL_GRASS || plant == Blocks.LARGE_FERN) {
            if (!canvas.air(x, y + 1, z)) {
                return;
            }
            canvas.set(x, y, z, state);
            canvas.set(x, y + 1, z, state.setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
            return;
        }
        canvas.set(x, y, z, state);
    }

    private static int h(int[] top, int x, int z, int wx, int wz) {
        return top[Math.clamp(x, 0, wx - 1) * wz + Math.clamp(z, 0, wz - 1)];
    }

    /** One block of the zone, chosen in noise patches so materials form natural blotches. */
    private static Block pick(Block[] zone, int x, int z, double size, long seed) {
        if (zone.length == 1) {
            return zone[0];
        }
        double v = Fx.fbm(x / size, 0, z / size, seed, 3) * 0.5 + 0.5;
        v += (Fx.rand(x, 0, z, seed + 1) - 0.5) * 0.25;
        // First entry is the main one, the rest are patches
        if (v < 0.5) {
            return zone[0];
        }
        int i = 1 + (int) ((v - 0.5) / 0.5 * (zone.length - 1));
        return zone[Math.clamp(i, 1, zone.length - 1)];
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("splat.preset", this.preset, PRESET_KEYS, "splat.preset.");
        ImGuiHelper.separatorWithText(t("splat.rules"));
        changed |= ImGui.sliderFloat(t("splat.steep"), this.steepAngle, 10f, 70f, "%.0f°");
        changed |= ImGui.sliderFloat(t("splat.cliff"), this.cliffAngle, 20f, 85f, "%.0f°");
        changed |= ImGui.sliderFloat(t("splat.snow_line"), this.snowLine, 0f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("splat.north"), this.northEffect, 0f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("splat.hollows"), this.hollows, 0f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("splat.ridges"), this.ridges, 0f, 1f, "%.2f");
        ImGuiHelper.separatorWithText(t("splat.look"));
        changed |= ImGui.sliderFloat(t("splat.patch_size"), this.patchSize, 2f, 40f, "%.0f");
        changed |= ImGui.sliderFloat(t("splat.blend"), this.blend, 0f, 1f, "%.2f");
        changed |= ImGui.sliderInt(t("splat.depth"), this.depth, 1, 8);
        changed |= ImGui.sliderFloat(t("splat.plants"), this.plants, 0f, 1f, "%.2f");
        if (ImGui.checkbox(t("splat.only_natural"), this.onlyNatural)) {
            this.onlyNatural = !this.onlyNatural;
            changed = true;
        }
        changed |= Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "splat.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Preset", this.preset[0]);
        tag.putFloat("Steep", this.steepAngle[0]);
        tag.putFloat("Cliff", this.cliffAngle[0]);
        tag.putFloat("SnowLine", this.snowLine[0]);
        tag.putFloat("North", this.northEffect[0]);
        tag.putFloat("Hollows", this.hollows[0]);
        tag.putFloat("Ridges", this.ridges[0]);
        tag.putFloat("PatchSize", this.patchSize[0]);
        tag.putFloat("Blend", this.blend[0]);
        tag.putInt("Depth", this.depth[0]);
        tag.putFloat("Plants", this.plants[0]);
        tag.putBoolean("OnlyNatural", this.onlyNatural);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.preset[0] = Math.clamp(tag.getIntOr("Preset", 0), 0, PRESET_KEYS.length - 1);
        this.steepAngle[0] = tag.getFloatOr("Steep", 30f);
        this.cliffAngle[0] = tag.getFloatOr("Cliff", 50f);
        this.snowLine[0] = tag.getFloatOr("SnowLine", 0.75f);
        this.northEffect[0] = tag.getFloatOr("North", 0.5f);
        this.hollows[0] = tag.getFloatOr("Hollows", 0.5f);
        this.ridges[0] = tag.getFloatOr("Ridges", 0.4f);
        this.patchSize[0] = tag.getFloatOr("PatchSize", 8f);
        this.blend[0] = tag.getFloatOr("Blend", 0.5f);
        this.depth[0] = Math.clamp(tag.getIntOr("Depth", 3), 1, 8);
        this.plants[0] = tag.getFloatOr("Plants", 0.35f);
        this.onlyNatural = tag.getBooleanOr("OnlyNatural", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }
}
