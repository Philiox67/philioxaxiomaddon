package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.Long2DoubleMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Paints an oasis: the middle of the stroke becomes a pond, around it lies a shore with mud and sugar cane, then a
 * green ring of grass, ferns and bushes that fades into the sand, with palm trees in it. A short click makes a round
 * pond, a long stroke a winding one. The water level is the ground where the stroke started; the shore is evened
 * out to it so the water stays in. Plants and palms grow when the mouse is released.
 */
public class OasisTool extends PaintBrushTool {

    private static final String[] WOOD_KEYS = {"jungle", "acacia", "birch", "mixed"};
    private static final int[] WOOD_SETS = {3, 4, 2, -1};
    private static final double SHORE = 0.1;

    private final float[] pondSize = {0.45f};
    private final int[] depth = {4};
    private final float[] green = {0.35f};
    private final float[] palms = {0.4f};
    private final int[] palmHeight = {9};
    private final int[] wood = {0};
    private final float[] plants = {0.5f};
    private boolean lilyPads = true;
    private boolean fireflies = true;

    public OasisTool() {
        this.radius[0] = 12;
    }

    @Override
    protected String id() {
        return "oasis";
    }

    @Override
    public String name() {
        return t("tool.oasis");
    }

    @Override
    public char iconChar() {
        return AddonIcons.OASIS;
    }

    @Override
    protected String historyKey() {
        return "history.oasis";
    }

    @Override
    protected boolean shapesTerrain() {
        return true;
    }

    private double pond() {
        return Math.clamp(this.pondSize[0], 0.05f, 0.85f);
    }

    private double greenEdge() {
        return Math.min(1.0, this.pond() + SHORE + this.green[0]);
    }

    /** Ground of the column, looking past trees and plants. */
    private int terrain(Canvas canvas, int x, int z) {
        int r = Math.max(4, this.radius[0]);
        for (int y = this.strokeY + r; y >= this.strokeY - r - this.depth[0] - 4; y--) {
            BlockState state = canvas.get(x, y, z);
            if (canvas.solid(x, y, z) && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    @Override
    protected boolean shapeColumn(Canvas canvas, int x, int z, double dist, double rel) {
        int ground = this.terrain(canvas, x, z);
        if (ground == Integer.MIN_VALUE) {
            return false;
        }
        int water = this.strokeY;
        double pond = this.pond();
        double greenEdge = this.greenEdge();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState sand = Blocks.SAND.defaultBlockState();
        // Wavy outline so the pond is not a perfect tube
        double wobble = Fx.fbm(x * 0.08, 0, z * 0.08, 77, 2) * 0.06;
        rel = Math.clamp(rel + wobble, 0, 1);

        if (rel < pond) {
            double t = rel / pond;
            int bottom = water - Math.max(1, (int) Math.round(this.depth[0] * (1 - t * t)));
            for (int y = Math.min(bottom - 2, ground); y <= Math.max(ground, water) + 6; y++) {
                if (y < bottom) {
                    if (!canvas.solid(x, y, z)) {
                        canvas.set(x, y, z, sand);
                    }
                } else if (y == bottom) {
                    canvas.set(x, y, z, pondBottom(x, z, t));
                } else if (y <= water) {
                    canvas.set(x, y, z, Blocks.WATER.defaultBlockState());
                } else if (!canvas.get(x, y, z).isAir()) {
                    canvas.set(x, y, z, air);
                }
            }
            return true;
        }

        // Shore at the water level, the green ring follows the ground more freely
        int target = ground;
        if (rel < pond + SHORE) {
            target = water;
        } else if (rel < greenEdge) {
            double blend = (rel - pond - SHORE) / Math.max(0.01, greenEdge - pond - SHORE);
            target = Math.max(water, (int) Math.round(water + (ground - water) * Math.clamp(blend * 1.4, 0, 1)));
        }
        if (target != ground) {
            for (int y = Math.min(ground, target) + 1; y <= Math.max(ground, target) + 1; y++) {
                if (y <= target) {
                    canvas.set(x, y, z, dirt);
                } else if (!canvas.get(x, y, z).isAir()) {
                    canvas.set(x, y, z, air);
                }
            }
            ground = target;
        }

        BlockState top;
        if (rel < pond + SHORE) {
            top = Fx.rand(x, 0, z, 4) < 0.45 ? Blocks.MUD.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        } else if (rel < greenEdge) {
            double edge = (rel - pond - SHORE) / Math.max(0.01, greenEdge - pond - SHORE);
            double n = Fx.fbm(x * 0.12, 0, z * 0.12, 6, 2) * 0.25;
            if (edge + n < 0.65) {
                top = Blocks.GRASS_BLOCK.defaultBlockState();
            } else if (edge + n < 0.85) {
                top = (Fx.rand(x, 1, z, 5) < 0.5 ? Blocks.COARSE_DIRT : Blocks.PODZOL).defaultBlockState();
            } else {
                top = sand;
            }
        } else {
            double n = Fx.fbm(x * 0.15, 0, z * 0.15, 7, 2);
            if (n <= 0.45 || rel > 0.95) {
                return true;
            }
            top = Blocks.COARSE_DIRT.defaultBlockState();
        }
        canvas.set(x, ground, z, top);
        if (!top.is(Blocks.SAND) && canvas.get(x, ground - 1, z).is(Blocks.SAND)) {
            canvas.set(x, ground - 1, z, dirt);
        }
        return true;
    }

    private static BlockState pondBottom(int x, int z, double t) {
        double r = Fx.rand(x, 2, z, 8);
        if (t < 0.5 && r < 0.4) {
            return Blocks.CLAY.defaultBlockState();
        }
        if (r < 0.65) {
            return Blocks.SAND.defaultBlockState();
        }
        return (r < 0.85 ? Blocks.MUD : Blocks.GRAVEL).defaultBlockState();
    }

    // ---- Plants and palms once the stroke is done ----

    @Override
    protected void finishStroke(Canvas canvas, Long2DoubleOpenHashMap reach, int radius) {
        double pond = this.pond();
        double greenEdge = this.greenEdge();
        List<int[]> palmSpots = new ArrayList<>();
        int water = this.strokeY;
        for (Long2DoubleMap.Entry entry : reach.long2DoubleEntrySet()) {
            int x = BlockPos.getX(entry.getLongKey());
            int z = BlockPos.getZ(entry.getLongKey());
            double rel = Math.clamp(entry.getDoubleValue() / radius + Fx.fbm(x * 0.08, 0, z * 0.08, 77, 2) * 0.06, 0, 1);
            if (rel < pond) {
                this.waterPlants(canvas, x, z, water);
                continue;
            }
            int y = this.terrain(canvas, x, z);
            if (y == Integer.MIN_VALUE || !canvas.free(x, y + 1, z)) {
                continue;
            }
            if (rel >= pond + SHORE * 0.5 && rel < greenEdge && this.random.nextDouble() < this.palms[0] * 0.02
                && farFrom(palmSpots, x, z, 4)) {
                palmSpots.add(new int[] {x, y, z});
                continue;
            }
            this.groundPlant(canvas, x, y, z, rel, pond, greenEdge);
        }
        for (int[] spot : palmSpots) {
            this.palm(canvas, spot[0], spot[1], spot[2]);
        }
    }

    private static boolean farFrom(List<int[]> spots, int x, int z, int distance) {
        for (int[] s : spots) {
            if (Build.sq(s[0] - x) + Build.sq(s[2] - z) < distance * distance) {
                return false;
            }
        }
        return true;
    }

    private void waterPlants(Canvas canvas, int x, int z, int water) {
        double amount = this.plants[0];
        if (this.lilyPads && canvas.get(x, water, z).is(Blocks.WATER) && canvas.free(x, water + 1, z)
            && this.random.nextDouble() < amount * 0.08) {
            canvas.set(x, water + 1, z, Blocks.LILY_PAD.defaultBlockState());
        }
        if (this.random.nextDouble() < amount * 0.35) {
            for (int y = water - 1; y > water - this.depth[0] - 2; y--) {
                if (!canvas.get(x, y, z).is(Blocks.WATER)) {
                    if (canvas.get(x, y + 1, z).is(Blocks.WATER) && canvas.get(x, y + 2, z).is(Blocks.WATER)) {
                        canvas.set(x, y + 1, z, Blocks.SEAGRASS.defaultBlockState());
                    }
                    break;
                }
            }
        }
    }

    private void groundPlant(Canvas canvas, int x, int y, int z, double rel, double pond, double greenEdge) {
        double amount = this.plants[0];
        double r = this.random.nextDouble();
        BlockState ground = canvas.get(x, y, z);
        if (rel < pond + SHORE) {
            if (nextToWater(canvas, x, y, z) && r < amount * 0.6
                && (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.MUD) || ground.is(Blocks.SAND) || ground.is(Blocks.DIRT))) {
                int tall = 2 + this.random.nextInt(2);
                for (int k = 1; k <= tall && canvas.free(x, y + k, z); k++) {
                    canvas.set(x, y + k, z, Blocks.SUGAR_CANE.defaultBlockState());
                }
            } else if (r < amount * 0.5 && ground.is(Blocks.GRASS_BLOCK)) {
                canvas.set(x, y + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
            }
            return;
        }
        if (rel < greenEdge && (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PODZOL))) {
            double chance = amount * 0.55;
            if (r < chance) {
                double pick = r / chance;
                Block plant;
                if (pick < 0.45) {
                    plant = Blocks.SHORT_GRASS;
                } else if (pick < 0.65) {
                    plant = Blocks.FERN;
                } else if (pick < 0.8) {
                    plant = Blocks.BUSH;
                } else if (pick < 0.88 && this.fireflies) {
                    plant = Blocks.FIREFLY_BUSH;
                } else if (pick < 0.94) {
                    plant = this.random.nextBoolean() ? Blocks.DANDELION : Blocks.AZURE_BLUET;
                } else {
                    plant = Blocks.SHORT_DRY_GRASS;
                }
                canvas.set(x, y + 1, z, plant.defaultBlockState());
            }
            return;
        }
        if (r < amount * 0.04) {
            canvas.set(x, y + 1, z, (r < amount * 0.02 ? Blocks.DEAD_BUSH : Blocks.SHORT_DRY_GRASS).defaultBlockState());
        }
    }

    private static boolean nextToWater(Canvas canvas, int x, int y, int z) {
        return canvas.get(x + 1, y, z).is(Blocks.WATER) || canvas.get(x - 1, y, z).is(Blocks.WATER)
            || canvas.get(x, y, z + 1).is(Blocks.WATER) || canvas.get(x, y, z - 1).is(Blocks.WATER);
    }

    private void palm(Canvas canvas, int x, int y, int z) {
        int height = Math.max(4, this.palmHeight[0] + this.random.nextInt(5) - 2);
        int woodIndex = WOOD_SETS[this.wood[0]];
        if (woodIndex < 0) {
            woodIndex = WOOD_SETS[this.random.nextInt(3)];
        }
        TreeGenerator.Settings settings = new TreeGenerator.Settings(TreeGenerator.PALM, height,
            0.85f + this.random.nextFloat() * 0.35f, 1, 0.5f + this.random.nextFloat() * 0.4f, TreeGenerator.WOOD_SETS[woodIndex]);
        ChunkedBlockRegion region = new ChunkedBlockRegion();
        TreeGenerator.generate(region, new BlockPos(x, y + 1, z), settings, this.random.nextLong());
        region.forEachEntry((bx, by, bz, state) -> {
            if (canvas.free(bx, by, bz)) {
                canvas.set(bx, by, bz, state);
            }
        });
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        this.radiusSlider();
        ImGui.sliderFloat(t("oasis.pond"), this.pondSize, 0.05f, 0.85f, "%.2f");
        ImGui.sliderInt(t("oasis.depth"), this.depth, 1, 12);
        ImGui.sliderFloat(t("oasis.green"), this.green, 0.05f, 0.9f, "%.2f");
        ImGuiHelper.separatorWithText(t("oasis.palms"));
        ImGui.sliderFloat(t("oasis.palm_amount"), this.palms, 0f, 1f, "%.2f");
        ImGui.sliderInt(t("oasis.palm_height"), this.palmHeight, 4, 20);
        TreeTool.combo("oasis.wood", this.wood, WOOD_KEYS, "oasis.wood.");
        ImGuiHelper.separatorWithText(t("oasis.plants"));
        ImGui.sliderFloat(t("oasis.plant_amount"), this.plants, 0f, 1f, "%.2f");
        if (ImGui.checkbox(t("oasis.lily_pads"), this.lilyPads)) {
            this.lilyPads = !this.lilyPads;
        }
        if (ImGui.checkbox(t("oasis.fireflies"), this.fireflies)) {
            this.fireflies = !this.fireflies;
        }
        this.brushHint("oasis.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        this.writeRadius(tag);
        tag.putFloat("Pond", this.pondSize[0]);
        tag.putInt("Depth", this.depth[0]);
        tag.putFloat("Green", this.green[0]);
        tag.putFloat("PalmAmount", this.palms[0]);
        tag.putInt("PalmHeight", this.palmHeight[0]);
        tag.putInt("Wood", this.wood[0]);
        tag.putFloat("Plants", this.plants[0]);
        tag.putBoolean("LilyPads", this.lilyPads);
        tag.putBoolean("Fireflies", this.fireflies);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.readRadius(tag, 12);
        this.pondSize[0] = Math.clamp(tag.getFloatOr("Pond", 0.45f), 0.05f, 0.85f);
        this.depth[0] = Math.clamp(tag.getIntOr("Depth", 4), 1, 12);
        this.green[0] = Math.clamp(tag.getFloatOr("Green", 0.35f), 0.05f, 0.9f);
        this.palms[0] = tag.getFloatOr("PalmAmount", 0.4f);
        this.palmHeight[0] = Math.clamp(tag.getIntOr("PalmHeight", 9), 4, 20);
        this.wood[0] = Math.clamp(tag.getIntOr("Wood", 0), 0, WOOD_KEYS.length - 1);
        this.plants[0] = tag.getFloatOr("Plants", 0.5f);
        this.lilyPads = tag.getBooleanOr("LilyPads", true);
        this.fireflies = tag.getBooleanOr("Fireflies", true);
    }
}
