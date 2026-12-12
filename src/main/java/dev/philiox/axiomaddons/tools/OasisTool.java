package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * An oasis in the selection: a pond with a sandy and muddy bottom in the middle, sugar cane and reeds at the edge,
 * a green ring of grass, ferns and bushes that fades into the sand, and palm trees around the water. The water
 * level is the ground in the middle of the selection, the shore is evened out so the water stays in.
 */
public class OasisTool extends SelectionEditTool {

    private static final String[] WOOD_KEYS = {"jungle", "acacia", "birch", "mixed"};
    private static final int[] WOOD_SETS = {3, 4, 2, -1};

    private final float[] pondSize = {0.4f};
    private final int[] depth = {4};
    private final float[] green = {0.35f};
    private final int[] palms = {6};
    private final int[] palmHeight = {9};
    private final int[] wood = {0};
    private final float[] plants = {0.5f};
    private final float[] shape = {0.5f};
    private boolean lilyPads = true;
    private boolean fireflies = true;
    private final int[] variant = {1};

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
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        long seed = this.variant[0] * 6007L + 3;
        Random random = new Random(seed);
        double cx = (min.getX() + max.getX() + 1) / 2.0;
        double cz = (min.getZ() + max.getZ() + 1) / 2.0;
        double rx = Math.max(2, (max.getX() - min.getX() + 1) / 2.0);
        double rz = Math.max(2, (max.getZ() - min.getZ() + 1) / 2.0);
        int range = max.getY() - min.getY();
        int water = terrain(canvas, (int) Math.floor(cx), (int) Math.floor(cz), min, max, min.getY());
        water = Math.clamp(water, min.getY(), max.getY());

        double pond = Math.clamp(this.pondSize[0], 0.05f, 0.9f);
        double shore = pond + 0.08;
        double greenEdge = Math.min(1.0, shore + this.green[0]);

        BlockState waterState = Blocks.WATER.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState sand = Blocks.SAND.defaultBlockState();

        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                double d = this.distance(x, z, cx, cz, rx, rz, seed);
                if (d > 1.0) {
                    continue;
                }
                int ground = terrain(canvas, x, z, min, max, min.getY());
                if (d < pond) {
                    // The pond: deepest in the middle, a gentle slope to the edge
                    double rel = d / pond;
                    int bottomY = water - Math.max(1, (int) Math.round(this.depth[0] * (1 - rel * rel)));
                    for (int y = Math.max(min.getY(), bottomY - 2); y <= max.getY(); y++) {
                        if (!selection.contains(x, y, z)) {
                            continue;
                        }
                        if (y < bottomY) {
                            if (!canvas.solid(x, y, z)) {
                                canvas.set(x, y, z, sand);
                            }
                        } else if (y == bottomY) {
                            canvas.set(x, y, z, this.pondBottom(x, z, rel, seed));
                        } else if (y <= water) {
                            canvas.set(x, y, z, waterState);
                        } else if (!canvas.get(x, y, z).isAir()) {
                            canvas.set(x, y, z, air);
                        }
                    }
                    this.waterPlants(canvas, selection, x, z, bottomY, water, seed);
                    continue;
                }
                // Even out the shore so the water cannot run out, the green ring follows the ground more freely
                int target = ground;
                if (d < shore) {
                    target = water;
                } else if (d < greenEdge) {
                    double blend = (d - shore) / Math.max(0.01, greenEdge - shore);
                    target = (int) Math.round(water + (ground - water) * Math.clamp(blend * 1.4, 0, 1));
                    target = Math.max(target, water);
                }
                if (target != ground) {
                    for (int y = Math.min(ground, target) + 1; y <= Math.max(ground, target) + 1 && y <= max.getY(); y++) {
                        if (!selection.contains(x, y, z)) {
                            continue;
                        }
                        if (y <= target) {
                            canvas.set(x, y, z, dirt);
                        } else if (!canvas.free(x, y, z) || !canvas.get(x, y, z).isAir()) {
                            canvas.set(x, y, z, air);
                        }
                    }
                    ground = target;
                }
                if (!selection.contains(x, ground, z)) {
                    continue;
                }
                BlockState top;
                if (d < shore) {
                    top = Fx.rand(x, 0, z, seed + 4) < 0.45 ? Blocks.MUD.defaultBlockState() : grass;
                } else if (d < greenEdge) {
                    double edge = (d - shore) / Math.max(0.01, greenEdge - shore);
                    double n = Fx.fbm(x * 0.12, 0, z * 0.12, seed + 6, 2) * 0.25;
                    if (edge + n < 0.65) {
                        top = grass;
                    } else if (edge + n < 0.85) {
                        top = Fx.rand(x, 1, z, seed) < 0.5 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.PODZOL.defaultBlockState();
                    } else {
                        top = sand;
                    }
                } else {
                    double n = Fx.fbm(x * 0.15, 0, z * 0.15, seed + 7, 2);
                    top = n > 0.45 ? Blocks.COARSE_DIRT.defaultBlockState() : sand;
                }
                canvas.set(x, ground, z, top);
                if (top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.PODZOL) || top.is(Blocks.MUD)) {
                    // Dirt under grass, not sand
                    if (selection.contains(x, ground - 1, z) && canvas.get(x, ground - 1, z).is(Blocks.SAND)) {
                        canvas.set(x, ground - 1, z, dirt);
                    }
                }
                this.groundPlants(canvas, selection, x, ground, z, d, shore, greenEdge, top, seed);
            }
        }

        this.placePalms(canvas, selection, min, max, cx, cz, rx, rz, pond, greenEdge, random, seed);
    }

    /** Highest ground block in the column, looking past trees and plants. */
    private static int terrain(Canvas canvas, int x, int z, BlockPos min, BlockPos max, int fallback) {
        for (int y = max.getY(); y >= min.getY(); y--) {
            BlockState state = canvas.get(x, y, z);
            if (canvas.solid(x, y, z) && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)) {
                return y;
            }
        }
        return fallback;
    }

    /** Distance from the centre, 1 at the selection edge, with a wavy outline. */
    private double distance(double x, double z, double cx, double cz, double rx, double rz, long seed) {
        double dx = (x + 0.5 - cx) / rx;
        double dz = (z + 0.5 - cz) / rz;
        double d = Math.sqrt(dx * dx + dz * dz);
        double angle = Math.atan2(dz, dx);
        double wobble = Fx.fbm(Math.cos(angle) * 1.3, Math.sin(angle) * 1.3, 0, seed, 3) * this.shape[0] * 0.35;
        return d * (1 + wobble);
    }

    private BlockState pondBottom(int x, int z, double rel, long seed) {
        double r = Fx.rand(x, 2, z, seed + 8);
        if (rel < 0.5 && r < 0.4) {
            return Blocks.CLAY.defaultBlockState();
        }
        if (r < 0.65) {
            return Blocks.SAND.defaultBlockState();
        }
        return r < 0.85 ? Blocks.MUD.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
    }

    private void waterPlants(Canvas canvas, SelectionBuffer selection, int x, int z, int bottomY, int water, long seed) {
        double amount = this.plants[0];
        if (water - bottomY >= 2 && selection.contains(x, bottomY + 1, z) && Fx.rand(x, 3, z, seed + 9) < amount * 0.35) {
            canvas.set(x, bottomY + 1, z, Blocks.SEAGRASS.defaultBlockState());
        }
        if (this.lilyPads && selection.contains(x, water + 1, z) && canvas.free(x, water + 1, z)
            && Fx.rand(x, 4, z, seed + 10) < amount * 0.08) {
            canvas.set(x, water + 1, z, Blocks.LILY_PAD.defaultBlockState());
        }
    }

    private void groundPlants(Canvas canvas, SelectionBuffer selection, int x, int y, int z, double d, double shore,
                              double greenEdge, BlockState top, long seed) {
        int above = y + 1;
        if (!selection.contains(x, above, z) || !canvas.free(x, above, z)) {
            return;
        }
        double amount = this.plants[0];
        double r = Fx.rand(x, 5, z, seed + 12);
        if (d < shore) {
            // Sugar cane needs water right next to the block it grows on
            if (nextToWater(canvas, x, y, z) && r < amount * 0.6) {
                int tall = 2 + (int) (Fx.rand(x, 6, z, seed) * 2);
                for (int k = 1; k <= tall && selection.contains(x, y + k, z) && canvas.free(x, y + k, z); k++) {
                    canvas.set(x, y + k, z, Blocks.SUGAR_CANE.defaultBlockState());
                }
            } else if (r < amount * 0.5) {
                canvas.set(x, above, z, Blocks.SHORT_GRASS.defaultBlockState());
            }
            return;
        }
        if (d < greenEdge && (top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.PODZOL))) {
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
                    plant = Fx.rand(x, 7, z, seed) < 0.5 ? Blocks.DANDELION : Blocks.AZURE_BLUET;
                } else {
                    plant = Blocks.SHORT_DRY_GRASS;
                }
                canvas.set(x, above, z, plant.defaultBlockState());
            }
            return;
        }
        if (r < amount * 0.04) {
            canvas.set(x, above, z, (r < amount * 0.02 ? Blocks.DEAD_BUSH : Blocks.SHORT_DRY_GRASS).defaultBlockState());
        }
    }

    private static boolean nextToWater(Canvas canvas, int x, int y, int z) {
        return canvas.get(x + 1, y, z).is(Blocks.WATER) || canvas.get(x - 1, y, z).is(Blocks.WATER)
            || canvas.get(x, y, z + 1).is(Blocks.WATER) || canvas.get(x, y, z - 1).is(Blocks.WATER);
    }

    private void placePalms(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max, double cx, double cz,
                            double rx, double rz, double pond, double greenEdge, Random random, long seed) {
        List<int[]> placed = new ArrayList<>();
        int range = max.getY() - min.getY();
        for (int i = 0, tries = 0; i < this.palms[0] && tries < this.palms[0] * 20; tries++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = pond + 0.04 + random.nextDouble() * Math.max(0.05, greenEdge - pond - 0.04);
            int x = (int) Math.floor(cx + Math.cos(angle) * radius * rx);
            int z = (int) Math.floor(cz + Math.sin(angle) * radius * rz);
            boolean crowded = false;
            for (int[] p : placed) {
                if (Build.sq(p[0] - x) + Build.sq(p[1] - z) < 9) {
                    crowded = true;
                    break;
                }
            }
            if (crowded) {
                continue;
            }
            int y = Build.ground(canvas, x, max.getY(), z, 0, range);
            if (y == Integer.MIN_VALUE || canvas.get(x, y, z).is(Blocks.WATER) || !selection.contains(x, y + 1, z)) {
                continue;
            }
            placed.add(new int[] {x, z});
            i++;
            int height = Math.max(4, this.palmHeight[0] + random.nextInt(5) - 2);
            int woodIndex = WOOD_SETS[this.wood[0]];
            if (woodIndex < 0) {
                woodIndex = WOOD_SETS[random.nextInt(3)];
            }
            TreeGenerator.Settings settings = new TreeGenerator.Settings(TreeGenerator.PALM, height,
                0.85f + random.nextFloat() * 0.35f, 1, 0.5f + random.nextFloat() * 0.4f, TreeGenerator.WOOD_SETS[woodIndex]);
            ChunkedBlockRegion region = new ChunkedBlockRegion();
            TreeGenerator.generate(region, new BlockPos(x, y + 1, z), settings, seed + i * 31L);
            region.forEachEntry((bx, by, bz, state) -> {
                if (canvas.free(bx, by, bz)) {
                    canvas.set(bx, by, bz, state);
                }
            });
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = ImGui.sliderFloat(t("oasis.pond"), this.pondSize, 0.05f, 0.9f, "%.2f");
        changed |= ImGui.sliderInt(t("oasis.depth"), this.depth, 1, 12);
        changed |= ImGui.sliderFloat(t("oasis.shape"), this.shape, 0f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("oasis.green"), this.green, 0.05f, 0.9f, "%.2f");
        ImGuiHelper.separatorWithText(t("oasis.palms"));
        changed |= ImGui.sliderInt(t("oasis.palm_count"), this.palms, 0, 40);
        changed |= ImGui.sliderInt(t("oasis.palm_height"), this.palmHeight, 4, 20);
        changed |= TreeTool.combo("oasis.wood", this.wood, WOOD_KEYS, "oasis.wood.");
        ImGuiHelper.separatorWithText(t("oasis.plants"));
        changed |= ImGui.sliderFloat(t("oasis.plant_amount"), this.plants, 0f, 1f, "%.2f");
        if (ImGui.checkbox(t("oasis.lily_pads"), this.lilyPads)) {
            this.lilyPads = !this.lilyPads;
            changed = true;
        }
        if (ImGui.checkbox(t("oasis.fireflies"), this.fireflies)) {
            this.fireflies = !this.fireflies;
            changed = true;
        }
        changed |= Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "oasis.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putFloat("Pond", this.pondSize[0]);
        tag.putInt("Depth", this.depth[0]);
        tag.putFloat("Green", this.green[0]);
        tag.putFloat("Shape", this.shape[0]);
        tag.putInt("Palms", this.palms[0]);
        tag.putInt("PalmHeight", this.palmHeight[0]);
        tag.putInt("Wood", this.wood[0]);
        tag.putFloat("Plants", this.plants[0]);
        tag.putBoolean("LilyPads", this.lilyPads);
        tag.putBoolean("Fireflies", this.fireflies);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.pondSize[0] = Math.clamp(tag.getFloatOr("Pond", 0.4f), 0.05f, 0.9f);
        this.depth[0] = Math.clamp(tag.getIntOr("Depth", 4), 1, 12);
        this.green[0] = Math.clamp(tag.getFloatOr("Green", 0.35f), 0.05f, 0.9f);
        this.shape[0] = tag.getFloatOr("Shape", 0.5f);
        this.palms[0] = Math.clamp(tag.getIntOr("Palms", 6), 0, 40);
        this.palmHeight[0] = Math.clamp(tag.getIntOr("PalmHeight", 9), 4, 20);
        this.wood[0] = Math.clamp(tag.getIntOr("Wood", 0), 0, WOOD_KEYS.length - 1);
        this.plants[0] = tag.getFloatOr("Plants", 0.5f);
        this.lilyPads = tag.getBooleanOr("LilyPads", true);
        this.fireflies = tag.getBooleanOr("Fireflies", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }
}
