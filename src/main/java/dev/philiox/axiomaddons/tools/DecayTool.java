package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.ShapeSmoothing;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Time travel for builds: one slider from freshly built to 500 years abandoned. Glass breaks, wood rots, roofs
 * and tops collapse into rubble, stone cracks and grows moss, copper turns green, vines, grass and finally trees
 * grow through the ruin. The climate decides what grows: temperate, jungle, desert or frozen.
 */
public class DecayTool extends SelectionEditTool {

    private static final String[] CLIMATE_KEYS = {"temperate", "jungle", "desert", "frozen"};
    private static final int TEMPERATE = 0;
    private static final int JUNGLE = 1;
    private static final int DESERT = 2;
    private static final int FROZEN = 3;

    private final int[] years = {150};
    private final int[] climate = {TEMPERATE};
    private boolean collapse = true;
    private boolean vegetation = true;
    private boolean trees = true;
    private boolean cobwebs = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "decay";
    }

    @Override
    public String name() {
        return t("tool.decay");
    }

    @Override
    public char iconChar() {
        return AddonIcons.DECAY;
    }

    @Override
    protected String historyKey() {
        return "history.decay";
    }

    private static String path(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
    }

    private static boolean fragile(BlockState state) {
        String path = path(state);
        return path.contains("glass") || path.endsWith("_door") || path.contains("torch") || path.contains("lantern")
            || path.contains("candle") || path.endsWith("_bed") || path.contains("banner") || path.contains("flower_pot")
            || path.endsWith("_trapdoor") || path.contains("painting") || path.endsWith("_carpet");
    }

    private static boolean wooden(BlockState state) {
        String path = path(state);
        return path.contains("planks") || path.endsWith("_fence") || path.endsWith("_fence_gate")
            || (path.contains("oak") || path.contains("spruce") || path.contains("birch") || path.contains("jungle")
            || path.contains("acacia") || path.contains("cherry") || path.contains("mangrove") || path.contains("bamboo"))
            && (path.endsWith("_stairs") || path.endsWith("_slab"));
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        double a = this.years[0] / 500.0;
        if (a <= 0) {
            return;
        }
        long seed = this.variant[0] * 6364136223846793005L + 1442695040888963407L;
        Random random = new Random(seed);
        int height = max.getY() - min.getY() + 1;

        // 1. What breaks away
        LongOpenHashSet removed = new LongOpenHashSet();
        LongArrayList remaining = new LongArrayList();
        LongArrayList fallen = new LongArrayList();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                double cutNoise = 0.5 + 0.5 * Fx.noise(x / 8.0, 0, z / 8.0, seed);
                double cut = max.getY() + 1 - Math.pow(a, 1.8) * height * (0.2 + 0.8 * cutNoise);
                for (int y = min.getY(); y <= max.getY(); y++) {
                    if (!selection.contains(x, y, z)) {
                        continue;
                    }
                    BlockState state = canvas.get(x, y, z);
                    if (state.isAir() || !state.getFluidState().isEmpty()) {
                        continue;
                    }
                    double h = (y - min.getY()) / (double) height;
                    double chance;
                    if (fragile(state)) {
                        chance = Math.min(1, a * 2.2);
                    } else if (wooden(state)) {
                        chance = Math.pow(a, 1.3) * 0.5;
                    } else if (path(state).endsWith("_log") || path(state).endsWith("_wood")) {
                        chance = Math.pow(a, 1.5) * 0.15;
                    } else {
                        chance = a * 0.03 * (0.3 + h);
                    }
                    if (this.collapse) {
                        if (y > cut + (random.nextDouble() - 0.5) * 2) {
                            chance = 1;
                        }
                        if (canvas.free(x, y - 1, z) && y > min.getY()) {
                            // Roofs and overhangs give way first
                            chance = Math.max(chance, Math.pow(a, 1.5) * 0.55);
                        }
                        double holes = 0.5 + 0.5 * Fx.noise(x / 5.0, y / 5.0, z / 5.0, seed + 1);
                        if (holes > 1 - a * 0.5 * (0.3 + 0.7 * h)) {
                            chance = 1;
                        }
                    }
                    long key = BlockPos.asLong(x, y, z);
                    if (random.nextDouble() < chance) {
                        removed.add(key);
                        if (!fragile(state) && !state.canBeReplaced()) {
                            fallen.add(key);
                        }
                    } else {
                        remaining.add(key);
                    }
                }
            }
        }
        // Blocks left hanging without any neighbour come down too
        LongArrayList kept = new LongArrayList();
        for (int i = 0; i < remaining.size(); i++) {
            long key = remaining.getLong(i);
            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            boolean supported = y == min.getY();
            for (Direction d : Direction.values()) {
                long n = BlockPos.asLong(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
                if (!removed.contains(n) && canvas.solid(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ())) {
                    supported = true;
                    break;
                }
            }
            if (supported) {
                kept.add(key);
            } else {
                removed.add(key);
                fallen.add(key);
            }
        }
        BlockState[] fallenStates = new BlockState[fallen.size()];
        for (int i = 0; i < fallen.size(); i++) {
            fallenStates[i] = canvas.get(BlockPos.getX(fallen.getLong(i)), BlockPos.getY(fallen.getLong(i)), BlockPos.getZ(fallen.getLong(i)));
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (long key : removed) {
            canvas.set(BlockPos.getX(key), BlockPos.getY(key), BlockPos.getZ(key), air);
        }

        // 2. Weathering: cracks, moss, copper going green over and over
        int ageSteps = 1 + (int) (a * 3);
        for (int i = 0; i < kept.size(); i++) {
            long key = kept.getLong(i);
            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            BlockState state = canvas.get(x, y, z);
            if (random.nextDouble() >= Math.min(0.9, a * 1.4)) {
                continue;
            }
            BlockState result = state;
            for (int step = 0; step < ageSteps; step++) {
                BlockState aged = WeatheringTool.agedVariant(result, random);
                if (aged == null) {
                    break;
                }
                result = aged;
            }
            if (result != state) {
                canvas.set(x, y, z, result);
            }
        }

        // 3. Rubble where it fell
        for (int i = 0; i < fallen.size(); i++) {
            if (random.nextDouble() >= 0.45 * a + 0.1) {
                continue;
            }
            long key = fallen.getLong(i);
            int x = BlockPos.getX(key) + random.nextInt(5) - 2;
            int z = BlockPos.getZ(key) + random.nextInt(5) - 2;
            int y = this.ground(canvas, x, BlockPos.getY(key), z, min.getY() - 4);
            if (y != Integer.MIN_VALUE) {
                canvas.set(x, y, z, this.rubble(fallenStates[i], random));
            }
        }

        // 4. Nature takes it back
        if (this.vegetation) {
            this.overgrow(canvas, selection, min, max, a, random);
        }
        if (this.cobwebs && this.climate[0] != DESERT) {
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        if (!canvas.air(x, y, z) || !canvas.solid(x, y + 1, z)) {
                            continue;
                        }
                        int walls = 0;
                        for (Direction d : Direction.Plane.HORIZONTAL) {
                            if (canvas.solid(x + d.getStepX(), y, z + d.getStepZ())) {
                                walls++;
                            }
                        }
                        if (walls >= 2 && random.nextDouble() < a * 0.22) {
                            canvas.set(x, y, z, Blocks.COBWEB.defaultBlockState());
                        }
                    }
                }
            }
        }
    }

    private void overgrow(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max, double a, Random random) {
        int c = this.climate[0];
        double vines = c == JUNGLE ? 0.3 : c == TEMPERATE ? 0.12 : c == FROZEN ? 0.03 : 0;
        int vineLength = 1 + (int) (a * (c == JUNGLE ? 12 : 7));
        BlockState leaves = (c == JUNGLE ? Blocks.JUNGLE_LEAVES : c == FROZEN ? Blocks.SPRUCE_LEAVES : Blocks.OAK_LEAVES)
            .defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        LongArrayList treeSpots = new LongArrayList();
        for (int x = min.getX() - 1; x <= max.getX() + 1; x++) {
            for (int z = min.getZ() - 1; z <= max.getZ() + 1; z++) {
                for (int y = min.getY() - 1; y <= max.getY(); y++) {
                    if (!canvas.solid(x, y, z) || !canvas.free(x, y + 1, z)) {
                        continue;
                    }
                    BlockState state = canvas.get(x, y, z);
                    boolean soil = state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.MOSS_BLOCK)
                        || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL);
                    double roll = random.nextDouble();
                    switch (c) {
                        case DESERT -> {
                            if (roll < a * 0.25) {
                                canvas.set(x, y + 1, z, (random.nextDouble() < 0.7 ? Blocks.SAND : Blocks.SANDSTONE_SLAB).defaultBlockState());
                            } else if (roll < a * 0.3) {
                                canvas.set(x, y + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
                            }
                        }
                        case FROZEN -> {
                            int layers = 1 + (int) (random.nextDouble() * a * 5);
                            canvas.set(x, y + 1, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.clamp(layers, 1, 8)));
                        }
                        default -> {
                            if (soil && roll < a * 0.6) {
                                Block plant = c == JUNGLE ? (random.nextBoolean() ? Blocks.FERN : Blocks.SHORT_GRASS)
                                    : random.nextDouble() < 0.8 ? Blocks.SHORT_GRASS : Blocks.FERN;
                                canvas.set(x, y + 1, z, plant.defaultBlockState());
                            } else if (roll < a * 0.45) {
                                canvas.set(x, y + 1, z, Blocks.MOSS_CARPET.defaultBlockState());
                                if (random.nextDouble() < a * 0.4 && state.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
                                    canvas.set(x, y, z, Blocks.MOSS_BLOCK.defaultBlockState());
                                }
                            } else if (roll < a * (c == JUNGLE ? 0.55 : 0.48)) {
                                canvas.set(x, y + 1, z, leaves);
                            }
                        }
                    }
                    if (this.trees && a > 0.35 && random.nextDouble() < (a - 0.35) * 0.012 && selection.contains(x, y, z)) {
                        treeSpots.add(BlockPos.asLong(x, y + 1, z));
                    }
                }
                // Vines down the walls
                if (vines > 0) {
                    for (int y = min.getY(); y <= max.getY(); y++) {
                        if (!canvas.solid(x, y, z)) {
                            continue;
                        }
                        for (Direction side : Direction.Plane.HORIZONTAL) {
                            if (random.nextDouble() >= vines * a) {
                                continue;
                            }
                            int vx = x + side.getStepX();
                            int vz = z + side.getStepZ();
                            BooleanProperty attach = vineProperty(side.getOpposite());
                            int length = 1 + random.nextInt(vineLength);
                            for (int k = 0; k < length; k++) {
                                if (!canvas.air(vx, y - k, vz)) {
                                    break;
                                }
                                canvas.set(vx, y - k, vz, Blocks.VINE.defaultBlockState().setValue(attach, true));
                            }
                        }
                    }
                }
            }
        }
        for (long spot : treeSpots) {
            this.tree(canvas, BlockPos.getX(spot), BlockPos.getY(spot), BlockPos.getZ(spot), a, random, leaves);
        }
    }

    /** A wild tree that grew through the ruin. */
    private void tree(Canvas canvas, int x, int y, int z, double a, Random random, BlockState leaves) {
        int c = this.climate[0];
        Block log = c == JUNGLE ? Blocks.JUNGLE_LOG : c == FROZEN ? Blocks.SPRUCE_LOG : c == DESERT ? Blocks.ACACIA_LOG : Blocks.OAK_LOG;
        BlockState treeLeaves = c == DESERT ? Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true) : leaves;
        int trunk = 3 + (int) (random.nextDouble() * 6 * a) + (c == JUNGLE ? 3 : 0);
        int top = y;
        for (int k = 0; k < trunk; k++) {
            if (!canvas.free(x, y + k, z)) {
                break;
            }
            canvas.set(x, y + k, z, log.defaultBlockState());
            top = y + k;
        }
        int r = c == FROZEN ? 2 : 2 + (int) (a * 1.5);
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy * (c == FROZEN ? 0.4 : 1.6) + dz * dz);
                    if (d > r + 0.3 || random.nextDouble() < 0.15) {
                        continue;
                    }
                    canvas.setIfFree(x + dx, top + dy + 1, z + dz, treeLeaves);
                }
            }
        }
    }

    private static BooleanProperty vineProperty(Direction direction) {
        return switch (direction) {
            case NORTH -> BlockStateProperties.NORTH;
            case SOUTH -> BlockStateProperties.SOUTH;
            case EAST -> BlockStateProperties.EAST;
            default -> BlockStateProperties.WEST;
        };
    }

    private int ground(Canvas canvas, int x, int startY, int z, int minY) {
        for (int y = startY; y > minY; y--) {
            if (canvas.free(x, y, z) && canvas.solid(x, y - 1, z)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private BlockState rubble(BlockState fallen, Random random) {
        ShapeSmoothing.Variants variants = ShapeSmoothing.variantsFor(fallen);
        double roll = random.nextDouble();
        if (variants != null && variants.slab() != null && roll < 0.45) {
            return variants.slab().defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM);
        }
        if (variants != null && variants.stairs() != null && roll < 0.65) {
            return variants.stairs().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(random.nextInt(4)));
        }
        BlockState aged = WeatheringTool.agedVariant(fallen.getBlock().defaultBlockState(), random);
        return aged != null && roll < 0.85 ? aged : fallen.getBlock().defaultBlockState();
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = ImGui.sliderInt(t("decay.years"), this.years, 0, 500, t("decay.years_format"));
        ImGui.textWrapped(t(this.years[0] < 30 ? "decay.stage.new" : this.years[0] < 120 ? "decay.stage.abandoned"
            : this.years[0] < 300 ? "decay.stage.ruin" : "decay.stage.ancient"));
        changed |= TreeTool.combo("decay.climate", this.climate, CLIMATE_KEYS, "decay.climate.");
        if (ImGui.checkbox(t("decay.collapse"), this.collapse)) {
            this.collapse = !this.collapse;
            changed = true;
        }
        if (ImGui.checkbox(t("decay.vegetation"), this.vegetation)) {
            this.vegetation = !this.vegetation;
            changed = true;
        }
        if (this.vegetation && ImGui.checkbox(t("decay.trees"), this.trees)) {
            this.trees = !this.trees;
            changed = true;
        }
        if (ImGui.checkbox(t("decay.cobwebs"), this.cobwebs)) {
            this.cobwebs = !this.cobwebs;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        if (ImGui.button(t("tree.reroll"))) {
            this.variant[0] = ThreadLocalRandom.current().nextInt(1, 100);
            changed = true;
        }
        this.footer(changed, "decay.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Years", this.years[0]);
        tag.putInt("Climate", this.climate[0]);
        tag.putBoolean("Collapse", this.collapse);
        tag.putBoolean("Vegetation", this.vegetation);
        tag.putBoolean("Trees", this.trees);
        tag.putBoolean("Cobwebs", this.cobwebs);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.years[0] = Math.clamp(tag.getIntOr("Years", 150), 0, 500);
        this.climate[0] = Math.clamp(tag.getIntOr("Climate", 0), 0, CLIMATE_KEYS.length - 1);
        this.collapse = tag.getBooleanOr("Collapse", true);
        this.vegetation = tag.getBooleanOr("Vegetation", true);
        this.trees = tag.getBooleanOr("Trees", true);
        this.cobwebs = tag.getBooleanOr("Cobwebs", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }

}
