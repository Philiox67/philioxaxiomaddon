package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.RayCaster;
import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import com.moulberry.axiom.tools.Tool;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Paints a whole forest: hold right click and drag over the ground. Trees (normal and giant), boulders, bushes,
 * grass, ferns and flowers, fallen logs and forest floor patches, every part with its own amount. Releasing the
 * mouse applies the stroke as one undo step.
 */
public class ForestTool extends LiveEditTool {

    private static final String[] PRESET_KEYS = {"mixed", "oak", "spruce", "birch", "cherry", "jungle", "fairy",
        "mushroom", "dead", "swamp", "autumn"};

    /** A tree kind: normal (TreeGenerator type with a wood set) or giant (GiantTreeGenerator type). */
    private record Kind(boolean giant, int type, int wood) {
    }

    private static final int OAK_WOOD = 0;
    private static final int SPRUCE_WOOD = 1;
    private static final int BIRCH_WOOD = 2;
    private static final int JUNGLE_WOOD = 3;
    private static final int ACACIA_WOOD = 4;
    private static final int DARK_OAK_WOOD = 5;
    private static final int MANGROVE_WOOD = 6;
    private static final int CHERRY_WOOD = 7;
    private static final int PALE_OAK_WOOD = 8;
    private static final int AZALEA_WOOD = 9;

    private final int[] preset = {0};
    private final int[] radius = {8};
    private final float[] trees = {0.4f};
    private final float[] giants = {0.15f};
    private final int[] minHeight = {7};
    private final int[] maxHeight = {16};
    private final int[] spacing = {5};
    private final float[] rocks = {0.2f};
    private final int[] rockSize = {2};
    private final float[] bushes = {0.35f};
    private final float[] plants = {0.5f};
    private final float[] flowers = {0.25f};
    private final float[] logs = {0.1f};
    private final float[] floor = {0.4f};
    private boolean naturalGroundOnly = true;

    private final LongOpenHashSet visited = new LongOpenHashSet();
    private final List<int[]> treeSpots = new ArrayList<>();
    private final Random random = new Random();
    private boolean painting = false;

    @Override
    protected String id() {
        return "forest";
    }

    @Override
    public String name() {
        return t("tool.forest");
    }

    @Override
    public char iconChar() {
        return AddonIcons.FOREST;
    }

    @Override
    public void reset() {
        super.reset();
        this.visited.clear();
        this.treeSpots.clear();
        this.painting = false;
    }

    @Override
    public UserAction.ActionResult callAction(UserAction action, Object data) {
        if (action == UserAction.RIGHT_MOUSE) {
            this.reset();
            this.painting = true;
            this.random.setSeed(System.nanoTime());
            return UserAction.ActionResult.USED_STOP;
        }
        if (action == UserAction.ESCAPE && this.painting) {
            this.reset();
            return UserAction.ActionResult.USED_STOP;
        }
        return UserAction.ActionResult.NOT_HANDLED;
    }

    @Override
    public void render(AxiomWorldRenderContext rc) {
        RayCaster.RaycastResult hit = raycast();
        if (this.painting) {
            if (Tool.isMouseDown(GLFW.GLFW_MOUSE_BUTTON_RIGHT)) {
                if (hit != null) {
                    this.paint(hit.blockPos());
                }
            } else {
                this.applyChanges("history.forest");
                this.reset();
            }
        }
        if (hit != null) {
            Tool.renderRaycastOverlay(rc, hit.blockPos());
        }
        if (!this.preview.isEmpty()) {
            this.preview.render(rc, net.minecraft.world.phys.Vec3.ZERO, 0.85f, 0.25f);
        }
    }

    /** Canvas that writes into the changes and shows every new block in the ghost preview right away. */
    private Canvas paintCanvas() {
        Canvas base = this.canvas();
        if (base == null) {
            return null;
        }
        ChunkedBlockRegion ghost = this.preview;
        return new Canvas() {
            @Override
            public BlockState get(int x, int y, int z) {
                return base.get(x, y, z);
            }

            @Override
            public void set(int x, int y, int z, BlockState state) {
                base.set(x, y, z, state);
                ghost.addBlock(x, y, z, state.isAir() ? Blocks.STRUCTURE_VOID.defaultBlockState() : state);
            }

            @Override
            public int minY() {
                return base.minY();
            }

            @Override
            public int maxY() {
                return base.maxY();
            }
        };
    }

    private boolean natural(BlockState ground) {
        if (!this.naturalGroundOnly) {
            return true;
        }
        return ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT) || ground.is(Blocks.PODZOL) || ground.is(Blocks.COARSE_DIRT)
            || ground.is(Blocks.MOSS_BLOCK) || ground.is(Blocks.ROOTED_DIRT) || ground.is(Blocks.MYCELIUM) || ground.is(Blocks.MUD)
            || ground.is(Blocks.SAND) || ground.is(Blocks.SNOW_BLOCK) || ground.is(Blocks.PALE_MOSS_BLOCK);
    }

    private void paint(BlockPos centre) {
        Canvas canvas = this.paintCanvas();
        if (canvas == null) {
            return;
        }
        int r = Math.max(1, this.radius[0]);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r) {
                    continue;
                }
                int x = centre.getX() + dx;
                int z = centre.getZ() + dz;
                if (!this.visited.add(BlockPos.asLong(x, 0, z))) {
                    continue;
                }
                int ground = Integer.MIN_VALUE;
                for (int y = centre.getY() + r; y >= centre.getY() - r * 2; y--) {
                    if (canvas.solid(x, y, z) && canvas.free(x, y + 1, z)) {
                        ground = y;
                        break;
                    }
                }
                if (ground == Integer.MIN_VALUE || !this.natural(canvas.get(x, ground, z))) {
                    continue;
                }
                // Thinner towards the edge of the brush, so strokes blend
                double edge = 1 - Math.sqrt(dx * dx + dz * dz) / (r + 1) * 0.5;
                this.column(canvas, x, ground, z, edge);
            }
        }
    }

    private void column(Canvas canvas, int x, int ground, int z, double edge) {
        double roll = this.random.nextDouble();
        int p = this.preset[0];
        if (this.floor[0] > 0) {
            double n = Fx.fbm(x / 7.0, 0, z / 7.0, 99, 2);
            if (n > 0.55 - this.floor[0] * 0.6) {
                canvas.set(x, ground, z, this.floorBlock(n).defaultBlockState());
            }
        }
        if (roll < this.trees[0] * 0.03 * edge && this.spaceForTree(x, z)) {
            this.tree(canvas, x, ground + 1, z);
            return;
        }
        roll = this.random.nextDouble();
        if (roll < this.rocks[0] * 0.008 * edge) {
            this.boulder(canvas, x, ground, z);
            return;
        }
        if (roll < this.rocks[0] * 0.008 + this.logs[0] * 0.004) {
            this.fallenLog(canvas, x, ground + 1, z);
            return;
        }
        roll = this.random.nextDouble();
        if (roll < this.bushes[0] * 0.04 * edge) {
            this.bush(canvas, x, ground + 1, z);
            return;
        }
        roll = this.random.nextDouble();
        if (roll < this.flowers[0] * 0.08) {
            canvas.setIfFree(x, ground + 1, z, this.flower(p));
        } else if (roll < this.flowers[0] * 0.08 + this.plants[0] * 0.5) {
            this.plant(canvas, x, ground + 1, z, p);
        }
    }

    private Block floorBlock(double n) {
        return switch (this.preset[0]) {
            case 2 -> n > 0.7 ? Blocks.COARSE_DIRT : Blocks.PODZOL;
            case 5, 9 -> n > 0.75 ? Blocks.MUD : Blocks.MOSS_BLOCK;
            case 6, 7 -> n > 0.7 ? Blocks.MYCELIUM : Blocks.MOSS_BLOCK;
            case 8 -> n > 0.7 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT;
            default -> n > 0.75 ? Blocks.COARSE_DIRT : n > 0.62 ? Blocks.MOSS_BLOCK : Blocks.PODZOL;
        };
    }

    private boolean spaceForTree(int x, int z) {
        int s = this.spacing[0];
        for (int[] spot : this.treeSpots) {
            if ((spot[0] - x) * (spot[0] - x) + (spot[1] - z) * (spot[1] - z) < s * s) {
                return false;
            }
        }
        return true;
    }

    private Kind[] kinds() {
        return switch (this.preset[0]) {
            case 1 -> new Kind[] {new Kind(false, TreeGenerator.OAK, OAK_WOOD), new Kind(false, TreeGenerator.OAK, DARK_OAK_WOOD), new Kind(true, GiantTreeGenerator.GIANT_OAK, 0)};
            case 2 -> new Kind[] {new Kind(false, TreeGenerator.SPRUCE, SPRUCE_WOOD), new Kind(false, TreeGenerator.SPRUCE, SPRUCE_WOOD), new Kind(true, GiantTreeGenerator.REDWOOD, 0)};
            case 3 -> new Kind[] {new Kind(false, TreeGenerator.BIRCH, BIRCH_WOOD), new Kind(false, TreeGenerator.BIRCH, BIRCH_WOOD), new Kind(true, GiantTreeGenerator.GIANT_OAK, 0)};
            case 4 -> new Kind[] {new Kind(false, TreeGenerator.OAK, CHERRY_WOOD), new Kind(true, GiantTreeGenerator.CHERRY, 0)};
            case 5 -> new Kind[] {new Kind(false, TreeGenerator.OAK, JUNGLE_WOOD), new Kind(false, TreeGenerator.PALM, JUNGLE_WOOD), new Kind(true, GiantTreeGenerator.JUNGLE, 0)};
            case 6 -> new Kind[] {new Kind(false, TreeGenerator.OAK, AZALEA_WOOD), new Kind(false, TreeGenerator.WILLOW, PALE_OAK_WOOD), new Kind(true, GiantTreeGenerator.FAIRY, 0), new Kind(true, GiantTreeGenerator.MUSHROOM, 0)};
            case 7 -> new Kind[] {new Kind(true, GiantTreeGenerator.MUSHROOM, 0), new Kind(false, TreeGenerator.DEAD, DARK_OAK_WOOD)};
            case 8 -> new Kind[] {new Kind(false, TreeGenerator.DEAD, OAK_WOOD), new Kind(false, TreeGenerator.DEAD, DARK_OAK_WOOD)};
            case 9 -> new Kind[] {new Kind(false, TreeGenerator.WILLOW, MANGROVE_WOOD), new Kind(false, TreeGenerator.WILLOW, OAK_WOOD), new Kind(false, TreeGenerator.DEAD, MANGROVE_WOOD)};
            case 10 -> new Kind[] {new Kind(false, TreeGenerator.OAK, ACACIA_WOOD), new Kind(false, TreeGenerator.OAK, DARK_OAK_WOOD), new Kind(false, TreeGenerator.BIRCH, BIRCH_WOOD), new Kind(true, GiantTreeGenerator.GIANT_OAK, 0)};
            default -> new Kind[] {new Kind(false, TreeGenerator.OAK, OAK_WOOD), new Kind(false, TreeGenerator.BIRCH, BIRCH_WOOD), new Kind(false, TreeGenerator.SPRUCE, SPRUCE_WOOD), new Kind(false, TreeGenerator.OAK, DARK_OAK_WOOD), new Kind(true, GiantTreeGenerator.GIANT_OAK, 0)};
        };
    }

    private void tree(Canvas canvas, int x, int y, int z) {
        Kind[] kinds = this.kinds();
        List<Kind> normal = new ArrayList<>();
        List<Kind> giant = new ArrayList<>();
        for (Kind kind : kinds) {
            (kind.giant() ? giant : normal).add(kind);
        }
        boolean big = !giant.isEmpty() && (normal.isEmpty() || this.random.nextDouble() < this.giants[0]);
        Kind kind = big ? giant.get(this.random.nextInt(giant.size())) : normal.get(this.random.nextInt(normal.size()));
        int lo = Math.min(this.minHeight[0], this.maxHeight[0]);
        int hi = Math.max(this.minHeight[0], this.maxHeight[0]);
        int height = lo + this.random.nextInt(hi - lo + 1);
        long seed = this.random.nextLong();
        this.treeSpots.add(new int[] {x, z});
        if (kind.giant()) {
            GiantTreeGenerator.generate(canvas, kind.type(), x, y, z, (int) (height * 1.6), seed);
            return;
        }
        ChunkedBlockRegion region = new ChunkedBlockRegion();
        TreeGenerator.Settings settings = new TreeGenerator.Settings(kind.type(), height, 0.8f + this.random.nextFloat() * 0.5f,
            height > 14 ? 2 : 1, 0.5f, TreeGenerator.WOOD_SETS[kind.wood()]);
        TreeGenerator.generate(region, new BlockPos(x, y, z), settings, seed);
        region.forEachEntry((bx, by, bz, state) -> {
            if (canvas.free(bx, by, bz) || canvas.get(bx, by, bz).is(Blocks.GRASS_BLOCK) && by < y) {
                canvas.set(bx, by, bz, state);
            }
        });
        if (this.preset[0] == 10) {
            this.autumnLeaves(canvas, x, y, z, height);
        }
    }

    /** Colours some leaves of a tree in autumn tones and drops a few on the ground. */
    private void autumnLeaves(Canvas canvas, int x, int y, int z, int height) {
        Block[] tones = {Blocks.ACACIA_LEAVES, Blocks.CHERRY_LEAVES, Blocks.AZALEA_LEAVES, Blocks.MANGROVE_LEAVES};
        int r = height / 2 + 2;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = 0; dy <= height + 4; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    BlockState state = canvas.get(x + dx, y + dy, z + dz);
                    if (state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock && Fx.rand(x + dx, y + dy, z + dz, 5) < 0.45) {
                        Block tone = tones[Math.floorMod(Fx.hash(x + dx, y + dy, z + dz, 6), tones.length)];
                        canvas.set(x + dx, y + dy, z + dz, tone.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
                    }
                }
            }
        }
    }

    private void boulder(Canvas canvas, int x, int ground, int z) {
        double r = this.rockSize[0] * (0.7 + this.random.nextDouble() * 0.6);
        int reach = (int) Math.ceil(r * 1.3);
        long seed = this.random.nextLong();
        boolean mossy = this.preset[0] != 8 && this.random.nextDouble() < 0.6;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy * 1.6 + dz * dz) / (r * (1 + 0.3 * Fx.noise(dx / 1.7, dy / 1.7, dz / 1.7, seed)));
                    if (d > 1) {
                        continue;
                    }
                    int bx = x + dx;
                    int by = ground + dy;
                    int bz = z + dz;
                    double n = Fx.noise(bx / 2.0, by / 2.0, bz / 2.0, seed + 1);
                    Block block = n > 0.3 ? Blocks.ANDESITE : n > -0.1 ? Blocks.STONE : n > -0.4 ? Blocks.COBBLESTONE : Blocks.TUFF;
                    if (mossy && dy >= r * 0.3 && Fx.rand(bx, by, bz, seed) < 0.6) {
                        block = n > 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSS_BLOCK;
                    }
                    if (canvas.free(bx, by, bz) || d < 0.8) {
                        canvas.set(bx, by, bz, block.defaultBlockState());
                    }
                }
            }
        }
    }

    private void fallenLog(Canvas canvas, int x, int y, int z) {
        boolean alongX = this.random.nextBoolean();
        int length = 3 + this.random.nextInt(5);
        Block log = switch (this.preset[0]) {
            case 2 -> Blocks.SPRUCE_LOG;
            case 3 -> Blocks.BIRCH_LOG;
            case 4 -> Blocks.CHERRY_LOG;
            case 5 -> Blocks.JUNGLE_LOG;
            case 9 -> Blocks.MANGROVE_LOG;
            default -> this.random.nextBoolean() ? Blocks.OAK_LOG : Blocks.DARK_OAK_LOG;
        };
        BlockState state = log.defaultBlockState().setValue(BlockStateProperties.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
        for (int k = 0; k < length; k++) {
            int lx = alongX ? x + k : x;
            int lz = alongX ? z : z + k;
            if (!canvas.free(lx, y, lz) || !canvas.solid(lx, y - 1, lz)) {
                break;
            }
            canvas.set(lx, y, lz, state);
            double roll = this.random.nextDouble();
            if (roll < 0.4) {
                canvas.setIfFree(lx, y + 1, lz, Blocks.MOSS_CARPET.defaultBlockState());
            } else if (roll < 0.55) {
                canvas.setIfFree(lx, y + 1, lz, (this.random.nextBoolean() ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState());
            }
        }
    }

    private void bush(Canvas canvas, int x, int y, int z) {
        Block leaves = switch (this.preset[0]) {
            case 2 -> Blocks.SPRUCE_LEAVES;
            case 4 -> Blocks.CHERRY_LEAVES;
            case 5 -> Blocks.JUNGLE_LEAVES;
            case 6 -> this.random.nextBoolean() ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES;
            case 8 -> null;
            case 9 -> Blocks.MANGROVE_LEAVES;
            case 10 -> this.random.nextBoolean() ? Blocks.ACACIA_LEAVES : Blocks.OAK_LEAVES;
            default -> this.random.nextDouble() < 0.3 ? Blocks.AZALEA_LEAVES : Blocks.OAK_LEAVES;
        };
        if (leaves == null) {
            canvas.setIfFree(x, y, z, Blocks.DEAD_BUSH.defaultBlockState());
            return;
        }
        if (this.random.nextDouble() < 0.15) {
            canvas.setIfFree(x, y, z, (this.random.nextBoolean() ? Blocks.SWEET_BERRY_BUSH : Blocks.AZALEA).defaultBlockState());
            return;
        }
        BlockState state = leaves.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        double r = 1 + this.random.nextDouble() * 1.2;
        int reach = (int) Math.ceil(r);
        canvas.setIfFree(x, y, z, Blocks.OAK_LOG.defaultBlockState());
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = 0; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (dx * dx + dy * dy * 1.8 + dz * dz <= r * r + 0.4 && this.random.nextDouble() < 0.85) {
                        canvas.setIfFree(x + dx, y + dy, z + dz, state);
                    }
                }
            }
        }
    }

    private BlockState flower(int preset) {
        Block[] options = switch (preset) {
            case 4 -> new Block[] {Blocks.PINK_TULIP, Blocks.ALLIUM, Blocks.LILAC, Blocks.PEONY};
            case 6 -> new Block[] {Blocks.ALLIUM, Blocks.BLUE_ORCHID, Blocks.LILY_OF_THE_VALLEY, Blocks.TORCHFLOWER};
            case 7 -> new Block[] {Blocks.RED_MUSHROOM, Blocks.BROWN_MUSHROOM};
            case 8 -> new Block[] {Blocks.DEAD_BUSH, Blocks.WITHER_ROSE};
            case 9 -> new Block[] {Blocks.BLUE_ORCHID, Blocks.BROWN_MUSHROOM};
            case 10 -> new Block[] {Blocks.ORANGE_TULIP, Blocks.RED_TULIP, Blocks.DANDELION, Blocks.BROWN_MUSHROOM};
            default -> new Block[] {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET, Blocks.LILY_OF_THE_VALLEY};
        };
        return options[this.random.nextInt(options.length)].defaultBlockState();
    }

    private void plant(Canvas canvas, int x, int y, int z, int preset) {
        if (preset == 8) {
            if (this.random.nextDouble() < 0.2) {
                canvas.setIfFree(x, y, z, Blocks.DEAD_BUSH.defaultBlockState());
            }
            return;
        }
        double roll = this.random.nextDouble();
        if (roll < 0.15 && canvas.free(x, y + 1, z)) {
            Block tall = preset == 2 || preset == 5 ? Blocks.LARGE_FERN : Blocks.TALL_GRASS;
            if (canvas.free(x, y, z)) {
                canvas.set(x, y, z, tall.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
                canvas.set(x, y + 1, z, tall.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
            }
            return;
        }
        Block small = preset == 2 || preset == 5 || roll > 0.8 ? Blocks.FERN : Blocks.SHORT_GRASS;
        if (preset == 4 && roll > 0.6) {
            canvas.setIfFree(x, y, z, Blocks.PINK_PETALS.defaultBlockState().setValue(BlockStateProperties.FLOWER_AMOUNT, 1 + this.random.nextInt(4)));
            return;
        }
        canvas.setIfFree(x, y, z, small.defaultBlockState());
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        TreeTool.combo("forest.preset", this.preset, PRESET_KEYS, "forest.preset.");
        ImGui.sliderInt(t("forest.radius"), this.radius, 2, 32);
        ImGuiHelper.separatorWithText(t("forest.section.trees"));
        ImGui.sliderFloat(t("forest.trees"), this.trees, 0.0f, 1.0f, "%.2f");
        ImGui.sliderFloat(t("forest.giants"), this.giants, 0.0f, 1.0f, "%.2f");
        ImGui.sliderInt(t("forest.min_height"), this.minHeight, 4, 40);
        ImGui.sliderInt(t("forest.max_height"), this.maxHeight, 4, 40);
        ImGui.sliderInt(t("forest.spacing"), this.spacing, 2, 20);
        ImGuiHelper.separatorWithText(t("forest.section.ground"));
        ImGui.sliderFloat(t("forest.rocks"), this.rocks, 0.0f, 1.0f, "%.2f");
        ImGui.sliderInt(t("forest.rock_size"), this.rockSize, 1, 6);
        ImGui.sliderFloat(t("forest.bushes"), this.bushes, 0.0f, 1.0f, "%.2f");
        ImGui.sliderFloat(t("forest.plants"), this.plants, 0.0f, 1.0f, "%.2f");
        ImGui.sliderFloat(t("forest.flowers"), this.flowers, 0.0f, 1.0f, "%.2f");
        ImGui.sliderFloat(t("forest.logs"), this.logs, 0.0f, 1.0f, "%.2f");
        ImGui.sliderFloat(t("forest.floor"), this.floor, 0.0f, 1.0f, "%.2f");
        if (ImGui.checkbox(t("forest.natural_only"), this.naturalGroundOnly)) {
            this.naturalGroundOnly = !this.naturalGroundOnly;
        }
        ImGui.textWrapped(t("forest.hint"));
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Preset", this.preset[0]);
        tag.putInt("Radius", this.radius[0]);
        tag.putFloat("Trees", this.trees[0]);
        tag.putFloat("Giants", this.giants[0]);
        tag.putInt("MinHeight", this.minHeight[0]);
        tag.putInt("MaxHeight", this.maxHeight[0]);
        tag.putInt("Spacing", this.spacing[0]);
        tag.putFloat("Rocks", this.rocks[0]);
        tag.putInt("RockSize", this.rockSize[0]);
        tag.putFloat("Bushes", this.bushes[0]);
        tag.putFloat("Plants", this.plants[0]);
        tag.putFloat("Flowers", this.flowers[0]);
        tag.putFloat("Logs", this.logs[0]);
        tag.putFloat("Floor", this.floor[0]);
        tag.putBoolean("NaturalOnly", this.naturalGroundOnly);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.preset[0] = Math.clamp(tag.getIntOr("Preset", 0), 0, PRESET_KEYS.length - 1);
        this.radius[0] = Math.clamp(tag.getIntOr("Radius", 8), 2, 32);
        this.trees[0] = tag.getFloatOr("Trees", 0.4f);
        this.giants[0] = tag.getFloatOr("Giants", 0.15f);
        this.minHeight[0] = Math.clamp(tag.getIntOr("MinHeight", 7), 4, 40);
        this.maxHeight[0] = Math.clamp(tag.getIntOr("MaxHeight", 16), 4, 40);
        this.spacing[0] = Math.clamp(tag.getIntOr("Spacing", 5), 2, 20);
        this.rocks[0] = tag.getFloatOr("Rocks", 0.2f);
        this.rockSize[0] = Math.clamp(tag.getIntOr("RockSize", 2), 1, 6);
        this.bushes[0] = tag.getFloatOr("Bushes", 0.35f);
        this.plants[0] = tag.getFloatOr("Plants", 0.5f);
        this.flowers[0] = tag.getFloatOr("Flowers", 0.25f);
        this.logs[0] = tag.getFloatOr("Logs", 0.1f);
        this.floor[0] = tag.getFloatOr("Floor", 0.4f);
        this.naturalGroundOnly = tag.getBooleanOr("NaturalOnly", true);
    }

}
