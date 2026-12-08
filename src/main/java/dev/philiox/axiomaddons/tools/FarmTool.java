package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Fields and gardens on the ground of the selection: crop fields with water channels, vegetable gardens in beds,
 * flower beds, vineyards, orchards, pumpkin and melon patches, sugar cane along canals, lavender fields and berry
 * rows. Rows follow the longer side of the selection unless chosen, with an optional fence, path and scarecrow.
 */
public class FarmTool extends SelectionEditTool {

    private static final String[] TYPE_KEYS = {"field", "vegetables", "flowers", "vineyard", "orchard", "pumpkins",
        "sugar_cane", "lavender", "berries"};
    private static final int FIELD = 0;
    private static final int VEGETABLES = 1;
    private static final int FLOWERS = 2;
    private static final int VINEYARD = 3;
    private static final int ORCHARD = 4;
    private static final int PUMPKINS = 5;
    private static final int SUGAR_CANE = 6;
    private static final int LAVENDER = 7;
    private static final int BERRIES = 8;

    private static final String[] CROP_KEYS = {"mixed", "wheat", "carrots", "potatoes", "beetroots"};
    private static final String[] DIRECTION_KEYS = {"auto", "x", "z"};

    private static final Block[] CROPS = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};
    private static final Block[][] FLOWER_SETS = {
        {Blocks.POPPY, Blocks.RED_TULIP, Blocks.ROSE_BUSH},
        {Blocks.DANDELION, Blocks.SUNFLOWER, Blocks.ORANGE_TULIP},
        {Blocks.CORNFLOWER, Blocks.BLUE_ORCHID, Blocks.CORNFLOWER},
        {Blocks.OXEYE_DAISY, Blocks.WHITE_TULIP, Blocks.LILY_OF_THE_VALLEY, Blocks.AZURE_BLUET},
        {Blocks.ALLIUM, Blocks.LILAC, Blocks.PINK_TULIP, Blocks.PEONY},
    };

    private final int[] type = {FIELD};
    private final int[] crop = {0};
    private final int[] direction = {0};
    private final float[] growth = {1.0f};
    private boolean fence = true;
    private boolean pathBorder = true;
    private boolean scarecrow = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "farm";
    }

    @Override
    public String name() {
        return t("tool.farm");
    }

    @Override
    public char iconChar() {
        return AddonIcons.FARM;
    }

    @Override
    protected String historyKey() {
        return "history.farm";
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        long seed = this.variant[0] * 31337L;
        int sizeX = max.getX() - min.getX() + 1;
        int sizeZ = max.getZ() - min.getZ() + 1;
        boolean rowsAlongX = this.direction[0] == 1 || this.direction[0] == 0 && sizeX >= sizeZ;
        int type = this.type[0];
        int border = (this.fence ? 1 : 0) + (this.pathBorder ? 1 : 0);

        // Ground of every column, inside the selection
        int[] ground = new int[sizeX * sizeZ];
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                int g = Integer.MIN_VALUE;
                for (int y = max.getY(); y >= min.getY(); y--) {
                    if (selection.contains(x, y, z) && canvas.solid(x, y, z) && !canvas.solid(x, y + 1, z)) {
                        g = y;
                        break;
                    }
                }
                ground[(x - min.getX()) * sizeZ + (z - min.getZ())] = g;
            }
        }

        LongOpenHashSet fences = new LongOpenHashSet();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                int g = ground[(x - min.getX()) * sizeZ + (z - min.getZ())];
                if (g == Integer.MIN_VALUE) {
                    continue;
                }
                int edge = Math.min(Math.min(x - min.getX(), max.getX() - x), Math.min(z - min.getZ(), max.getZ() - z));
                // Clear grass and flowers where something new goes
                if (canvas.free(x, g + 1, z) && !canvas.get(x, g + 1, z).isAir()) {
                    canvas.set(x, g + 1, z, Blocks.AIR.defaultBlockState());
                    if (canvas.get(x, g + 2, z).canBeReplaced() && !canvas.get(x, g + 2, z).isAir()) {
                        canvas.set(x, g + 2, z, Blocks.AIR.defaultBlockState());
                    }
                }
                if (this.fence && edge == 0) {
                    canvas.set(x, g, z, Blocks.GRASS_BLOCK.defaultBlockState());
                    boolean gate = (rowsAlongX ? x == min.getX() + sizeX / 2 && z == min.getZ() : z == min.getZ() + sizeZ / 2 && x == min.getX());
                    if (gate) {
                        Direction facing = rowsAlongX ? Direction.SOUTH : Direction.EAST;
                        canvas.set(x, g + 1, z, Build.facing(Blocks.SPRUCE_FENCE_GATE.defaultBlockState(), facing));
                    } else {
                        canvas.set(x, g + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                        fences.add(BlockPos.asLong(x, g + 1, z));
                    }
                    continue;
                }
                if (this.pathBorder && edge < border) {
                    canvas.set(x, g, z, Fx.rand(x, g, z, seed) < 0.8 ? Blocks.DIRT_PATH.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
                    continue;
                }
                int row = rowsAlongX ? z - min.getZ() - border : x - min.getX() - border;
                int col = rowsAlongX ? x - min.getX() - border : z - min.getZ() - border;
                this.plant(canvas, type, x, g, z, row, col, rowsAlongX, seed);
            }
        }
        if (!fences.isEmpty()) {
            Build.connectAll(canvas, fences);
        }
        // Scarecrow in the middle
        if (this.scarecrow && (type == FIELD || type == VEGETABLES || type == PUMPKINS)) {
            int x = min.getX() + sizeX / 2;
            int z = min.getZ() + sizeZ / 2;
            int g = ground[(x - min.getX()) * sizeZ + (z - min.getZ())];
            if (g != Integer.MIN_VALUE) {
                canvas.set(x, g, z, Blocks.GRASS_BLOCK.defaultBlockState());
                canvas.set(x, g + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                canvas.set(x, g + 2, z, Blocks.HAY_BLOCK.defaultBlockState());
                canvas.set(x, g + 3, z, Build.facing(Blocks.CARVED_PUMPKIN.defaultBlockState(), rowsAlongX ? Direction.SOUTH : Direction.EAST));
                Direction side = rowsAlongX ? Direction.EAST : Direction.SOUTH;
                for (int s = -1; s <= 1; s += 2) {
                    int ax = x + side.getStepX() * s;
                    int az = z + side.getStepZ() * s;
                    canvas.set(ax, g + 2, az, Build.facing(Blocks.SPRUCE_TRAPDOOR.defaultBlockState(), s < 0 ? side.getOpposite() : side));
                }
            }
        }
    }

    private void plant(Canvas canvas, int type, int x, int g, int z, int row, int col, boolean rowsAlongX, long seed) {
        BlockState farmland = Build.withInt(Blocks.FARMLAND.defaultBlockState(), BlockStateProperties.MOISTURE, 7);
        switch (type) {
            case VEGETABLES -> {
                // Beds three wide with a path between, every bed its own crop
                int p = Math.floorMod(row, 4);
                if (p == 3 || Math.floorMod(col, 12) == 11) {
                    canvas.set(x, g, z, Blocks.DIRT_PATH.defaultBlockState());
                    return;
                }
                int bed = Math.floorDiv(row, 4) * 31 + Math.floorDiv(col, 12);
                if (p == 1 && Math.floorMod(col, 12) == 5) {
                    canvas.set(x, g, z, Blocks.WATER.defaultBlockState());
                    return;
                }
                canvas.set(x, g, z, farmland);
                canvas.set(x, g + 1, z, this.crop(CROPS[(int) (Fx.rand(bed, 0, 0, seed) * CROPS.length)], x, z, seed));
            }
            case FLOWERS -> {
                int p = Math.floorMod(row, 4);
                if (p == 3) {
                    canvas.set(x, g, z, Blocks.GRAVEL.defaultBlockState());
                    return;
                }
                canvas.set(x, g, z, Blocks.GRASS_BLOCK.defaultBlockState());
                Block[] set = FLOWER_SETS[Math.floorMod(Math.floorDiv(row, 4) + (int) (seed % 5), FLOWER_SETS.length)];
                Block flower = set[(int) (Fx.rand(x, g, z, seed) * set.length)];
                if (Fx.rand(x, g + 1, z, seed) < 0.85) {
                    this.flower(canvas, flower, x, g + 1, z);
                }
            }
            case VINEYARD -> {
                int p = Math.floorMod(row, 3);
                canvas.set(x, g, z, p == 1 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
                if (p == 1) {
                    boolean post = Math.floorMod(col, 5) == 0;
                    canvas.set(x, g + 1, z, post ? Blocks.OAK_LOG.defaultBlockState()
                        : Build.withInt(Blocks.SWEET_BERRY_BUSH.defaultBlockState(), BlockStateProperties.AGE_3, 3));
                    canvas.set(x, g + 2, z, post ? Blocks.OAK_FENCE.defaultBlockState() : this.leaves(Blocks.AZALEA_LEAVES));
                    if (Fx.rand(x, g + 3, z, seed) < 0.5) {
                        canvas.set(x, g + 3, z, this.leaves(Fx.rand(x, 0, z, seed) < 0.3 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES));
                    }
                } else if (Fx.rand(x, g + 1, z, seed) < 0.15) {
                    canvas.set(x, g + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
                }
            }
            case ORCHARD -> {
                canvas.set(x, g, z, Blocks.GRASS_BLOCK.defaultBlockState());
                boolean trunk = Math.floorMod(row, 6) == 2 && Math.floorMod(col + (Math.floorDiv(row, 6) % 2) * 3, 6) == 2;
                if (trunk) {
                    this.fruitTree(canvas, x, g + 1, z, seed);
                } else if (Fx.rand(x, g + 1, z, seed) < 0.2) {
                    canvas.setIfFree(x, g + 1, z, (Fx.rand(x, 5, z, seed) < 0.7 ? Blocks.SHORT_GRASS : Blocks.DANDELION).defaultBlockState());
                }
            }
            case PUMPKINS -> {
                int p = Math.floorMod(row, 3);
                Direction toFruit = rowsAlongX ? Direction.SOUTH : Direction.EAST;
                if (p == 0) {
                    canvas.set(x, g, z, farmland);
                    boolean fruit = Fx.rand(x, 0, z, seed) < 0.45;
                    Block stem = this.crop[0] % 2 == 0 ? Blocks.ATTACHED_PUMPKIN_STEM : Blocks.ATTACHED_MELON_STEM;
                    if (fruit) {
                        canvas.set(x, g + 1, z, Build.facing(stem.defaultBlockState(), toFruit));
                    } else {
                        Block young = this.crop[0] % 2 == 0 ? Blocks.PUMPKIN_STEM : Blocks.MELON_STEM;
                        canvas.set(x, g + 1, z, Build.withInt(young.defaultBlockState(), BlockStateProperties.AGE_7, (int) (this.growth[0] * 7)));
                    }
                } else if (p == 1) {
                    canvas.set(x, g, z, Blocks.GRASS_BLOCK.defaultBlockState());
                    int sx = rowsAlongX ? 0 : 1;
                    int sz = rowsAlongX ? 1 : 0;
                    if (Fx.rand(x - sx, 0, z - sz, seed) < 0.45) {
                        canvas.set(x, g + 1, z, (this.crop[0] % 2 == 0 ? Blocks.PUMPKIN : Blocks.MELON).defaultBlockState());
                    }
                } else {
                    canvas.set(x, g, z, Blocks.DIRT_PATH.defaultBlockState());
                }
            }
            case SUGAR_CANE -> {
                int p = Math.floorMod(row, 4);
                if (p == 0) {
                    canvas.set(x, g, z, Blocks.WATER.defaultBlockState());
                } else if (p == 2) {
                    canvas.set(x, g, z, Blocks.DIRT_PATH.defaultBlockState());
                } else {
                    canvas.set(x, g, z, Blocks.SAND.defaultBlockState());
                    // Only the rows next to the water can grow
                    if (p == 1 || p == 3) {
                        int h = 1 + (int) (Fx.rand(x, g, z, seed) * (1 + this.growth[0] * 2.5));
                        for (int k = 1; k <= h; k++) {
                            canvas.set(x, g + k, z, Blocks.SUGAR_CANE.defaultBlockState());
                        }
                    }
                }
            }
            case LAVENDER -> {
                int p = Math.floorMod(row, 3);
                if (p == 2) {
                    canvas.set(x, g, z, Blocks.COARSE_DIRT.defaultBlockState());
                    return;
                }
                canvas.set(x, g, z, Blocks.GRASS_BLOCK.defaultBlockState());
                double r = Fx.rand(x, g, z, seed);
                if (r < 0.5) {
                    this.flower(canvas, Blocks.LILAC, x, g + 1, z);
                } else if (r < 0.9) {
                    this.flower(canvas, Blocks.ALLIUM, x, g + 1, z);
                } else {
                    this.flower(canvas, Blocks.PEONY, x, g + 1, z);
                }
            }
            case BERRIES -> {
                int p = Math.floorMod(row, 2);
                canvas.set(x, g, z, p == 0 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
                if (p == 0) {
                    canvas.set(x, g + 1, z, Build.withInt(Blocks.SWEET_BERRY_BUSH.defaultBlockState(), BlockStateProperties.AGE_3,
                        Math.clamp((int) Math.round(this.growth[0] * 3), 0, 3)));
                }
            }
            default -> {
                // Crop field: water channel every ninth row keeps four rows on each side wet
                int p = Math.floorMod(row, 9);
                if (p == 4) {
                    canvas.set(x, g, z, Blocks.WATER.defaultBlockState());
                    return;
                }
                canvas.set(x, g, z, farmland);
                Block cropBlock = this.crop[0] == 0
                    ? CROPS[(int) (Fx.rand(Math.floorDiv(row, 9), 0, Math.floorDiv(col, 16), seed) * CROPS.length)]
                    : CROPS[this.crop[0] - 1];
                canvas.set(x, g + 1, z, this.crop(cropBlock, x, z, seed));
            }
        }
    }

    private BlockState crop(Block block, int x, int z, long seed) {
        BlockState state = block.defaultBlockState();
        double g = Math.clamp(this.growth[0] + (Fx.rand(x, 7, z, seed) - 0.5) * 0.3, 0, 1);
        if (state.hasProperty(BlockStateProperties.AGE_7)) {
            return state.setValue(BlockStateProperties.AGE_7, (int) Math.round(g * 7));
        }
        if (state.hasProperty(BlockStateProperties.AGE_3)) {
            return state.setValue(BlockStateProperties.AGE_3, (int) Math.round(g * 3));
        }
        return state;
    }

    private BlockState leaves(Block block) {
        return Build.flag(block.defaultBlockState(), BlockStateProperties.PERSISTENT, true);
    }

    /** One or two block flower, the tall ones get their upper half. */
    private void flower(Canvas canvas, Block flower, int x, int y, int z) {
        BlockState state = flower.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            canvas.set(x, y, z, state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
            canvas.set(x, y + 1, z, state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        } else {
            canvas.set(x, y, z, state);
        }
    }

    /** Small fruit tree: short trunk, round crown with blossoms or apples (shown as shroomlight-free red leaves). */
    private void fruitTree(Canvas canvas, int x, int y, int z, long seed) {
        int trunk = 2 + (int) (Fx.rand(x, y, z, seed) * 2);
        for (int k = 0; k < trunk; k++) {
            canvas.set(x, y + k, z, Blocks.OAK_LOG.defaultBlockState());
        }
        int cy = y + trunk;
        boolean blossom = Fx.rand(x, 1, z, seed) < 0.35;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    double d = dx * dx + dy * dy * 1.6 + dz * dz;
                    if (d > 5.2 + Fx.rand(x + dx, cy + dy, z + dz, seed) * 1.5) {
                        continue;
                    }
                    if (dx == 0 && dz == 0 && dy <= 0) {
                        canvas.set(x, cy + dy, z, Blocks.OAK_LOG.defaultBlockState());
                        continue;
                    }
                    Block leaf = blossom ? Blocks.CHERRY_LEAVES : Blocks.OAK_LEAVES;
                    if (!blossom && Fx.rand(x + dx, cy + dy, z + dz, seed + 2) < 0.12) {
                        leaf = Blocks.FLOWERING_AZALEA_LEAVES;
                    }
                    canvas.setIfFree(x + dx, cy + dy, z + dz, this.leaves(leaf));
                }
            }
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("farm.type", this.type, TYPE_KEYS, "farm.type.");
        if (this.type[0] == FIELD) {
            changed |= TreeTool.combo("farm.crop", this.crop, CROP_KEYS, "farm.crop.");
        } else if (this.type[0] == PUMPKINS) {
            String[] fruit = {"pumpkin", "melon"};
            int[] value = {this.crop[0] % 2};
            if (TreeTool.combo("farm.fruit", value, fruit, "farm.fruit.")) {
                this.crop[0] = value[0];
                changed = true;
            }
        }
        changed |= TreeTool.combo("farm.direction", this.direction, DIRECTION_KEYS, "farm.direction.");
        changed |= ImGui.sliderFloat(t("farm.growth"), this.growth, 0.0f, 1.0f, "%.2f");
        if (ImGui.checkbox(t("farm.fence"), this.fence)) {
            this.fence = !this.fence;
            changed = true;
        }
        if (ImGui.checkbox(t("farm.path"), this.pathBorder)) {
            this.pathBorder = !this.pathBorder;
            changed = true;
        }
        if (ImGui.checkbox(t("farm.scarecrow"), this.scarecrow)) {
            this.scarecrow = !this.scarecrow;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "farm.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Type", this.type[0]);
        tag.putInt("Crop", this.crop[0]);
        tag.putInt("Direction", this.direction[0]);
        tag.putFloat("Growth", this.growth[0]);
        tag.putBoolean("Fence", this.fence);
        tag.putBoolean("Path", this.pathBorder);
        tag.putBoolean("Scarecrow", this.scarecrow);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.type[0] = Math.clamp(tag.getIntOr("Type", FIELD), 0, TYPE_KEYS.length - 1);
        this.crop[0] = Math.clamp(tag.getIntOr("Crop", 0), 0, CROP_KEYS.length - 1);
        this.direction[0] = Math.clamp(tag.getIntOr("Direction", 0), 0, DIRECTION_KEYS.length - 1);
        this.growth[0] = tag.getFloatOr("Growth", 1.0f);
        this.fence = tag.getBooleanOr("Fence", true);
        this.pathBorder = tag.getBooleanOr("Path", true);
        this.scarecrow = tag.getBooleanOr("Scarecrow", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
