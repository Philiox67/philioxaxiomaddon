package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Scatters desert plants on the ground in the selection: tall saguaros with arms, barrel cacti and prickly pears with
 * flowers, Joshua trees, bleached dead trees, dry shrubs, tumbleweeds and old bones half buried in the sand. Every
 * kind can be switched on or off, big plants keep their distance from each other.
 */
public class DesertPlantTool extends SelectionEditTool {

    private static final String[] KIND_KEYS = {"saguaro", "barrel", "prickly_pear", "joshua", "dead_tree", "shrubs",
        "tumbleweed", "bones"};
    private static final int SAGUARO = 0;
    private static final int BARREL = 1;
    private static final int PRICKLY_PEAR = 2;
    private static final int JOSHUA = 3;
    private static final int DEAD_TREE = 4;
    private static final int SHRUBS = 5;
    private static final int TUMBLEWEED = 6;
    private static final int BONES = 7;
    /** How often each kind is picked compared to the others. */
    private static final double[] WEIGHTS = {1.0, 1.2, 1.0, 0.8, 0.5, 2.5, 0.8, 0.25};
    /** Space a plant keeps free around itself. */
    private static final int[] SPACING = {4, 2, 2, 4, 4, 1, 2, 4};

    private static final String[] MATERIAL_KEYS = {"cactus", "green_terracotta", "green_concrete", "moss"};
    private static final Block[] MATERIALS = {Blocks.CACTUS, Blocks.GREEN_TERRACOTTA, Blocks.GREEN_CONCRETE, Blocks.MOSS_BLOCK};

    private final boolean[] kinds = {true, true, true, true, false, true, true, false};
    private final float[] density = {0.3f};
    private final float[] size = {0.5f};
    private final int[] material = {0};
    private boolean flowers = true;
    private boolean onlySand = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "desert_plants";
    }

    @Override
    public String name() {
        return t("tool.desert_plants");
    }

    @Override
    public char iconChar() {
        return AddonIcons.CACTUS;
    }

    @Override
    protected String historyKey() {
        return "history.desert_plants";
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        double total = 0;
        for (int i = 0; i < KIND_KEYS.length; i++) {
            if (this.kinds[i]) {
                total += WEIGHTS[i];
            }
        }
        if (total <= 0) {
            return;
        }
        Random random = new Random(this.variant[0] * 4241L + 5);
        int sizeX = max.getX() - min.getX() + 1;
        int sizeZ = max.getZ() - min.getZ() + 1;
        int range = max.getY() - min.getY();
        int count = (int) Math.ceil(sizeX * sizeZ * this.density[0] * this.density[0] * 0.06);
        List<int[]> placed = new ArrayList<>();
        for (int n = 0; n < count; n++) {
            int x = min.getX() + random.nextInt(sizeX);
            int z = min.getZ() + random.nextInt(sizeZ);
            double pick = random.nextDouble() * total;
            int kind = 0;
            for (int i = 0; i < KIND_KEYS.length; i++) {
                if (!this.kinds[i]) {
                    continue;
                }
                pick -= WEIGHTS[i];
                if (pick <= 0) {
                    kind = i;
                    break;
                }
            }
            int space = SPACING[kind];
            boolean crowded = false;
            for (int[] p : placed) {
                int need = Math.max(space, p[2]);
                if (Math.abs(p[0] - x) < need && Math.abs(p[1] - z) < need) {
                    crowded = true;
                    break;
                }
            }
            if (crowded) {
                continue;
            }
            int y = Build.ground(canvas, x, max.getY(), z, 0, range);
            if (y == Integer.MIN_VALUE || !selection.contains(x, y + 1, z) || !canvas.free(x, y + 1, z)) {
                continue;
            }
            BlockState ground = canvas.get(x, y, z);
            if (this.onlySand && !desertGround(ground)) {
                continue;
            }
            placed.add(new int[] {x, z, space});
            Placer placer = new Placer(canvas, selection);
            switch (kind) {
                case SAGUARO -> this.saguaro(placer, x, y, z, random);
                case BARREL -> this.barrel(placer, x, y, z, random);
                case PRICKLY_PEAR -> this.pricklyPear(placer, x, y, z, random);
                case JOSHUA -> this.joshua(placer, x, y, z, random);
                case DEAD_TREE -> this.deadTree(placer, x, y, z, random);
                case TUMBLEWEED -> this.tumbleweed(placer, x, y, z, random);
                case BONES -> this.bones(placer, x, y, z, random);
                default -> this.shrubs(placer, x, y, z, random);
            }
            // Cactus only grows on sand, so the ground under real cacti becomes sand
            if ((kind == SAGUARO && this.material[0] == 0) || kind == BARREL || kind == PRICKLY_PEAR) {
                if (!ground.is(Blocks.SAND) && !ground.is(Blocks.RED_SAND) && selection.contains(x, y, z)) {
                    canvas.set(x, y, z, Blocks.SAND.defaultBlockState());
                }
            }
        }
    }

    private static boolean desertGround(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.SANDSTONE)
            || state.is(Blocks.RED_SANDSTONE) || state.is(Blocks.TERRACOTTA) || state.is(Blocks.SMOOTH_SANDSTONE)
            || state.is(Blocks.GRAVEL) || state.is(Blocks.SUSPICIOUS_SAND) || state.is(Blocks.WHITE_CONCRETE_POWDER)
            || state.getBlock().getDescriptionId().endsWith("terracotta");
    }

    /** Writes into the canvas, only into free blocks inside the selection. */
    private record Placer(Canvas canvas, SelectionBuffer selection) {
        boolean set(int x, int y, int z, BlockState state) {
            if (this.selection.contains(x, y, z) && this.canvas.free(x, y, z)) {
                this.canvas.set(x, y, z, state);
                return true;
            }
            return false;
        }

        /** Sets even over solid blocks, for things half buried in the ground. */
        void force(int x, int y, int z, BlockState state) {
            if (this.selection.contains(x, y, z)) {
                this.canvas.set(x, y, z, state);
            }
        }
    }

    // ---- Plants ----

    private void saguaro(Placer p, int x, int y, int z, Random random) {
        BlockState body = MATERIALS[this.material[0]].defaultBlockState();
        int height = 5 + (int) Math.round(this.size[0] * 9) + random.nextInt(3);
        for (int k = 1; k <= height; k++) {
            if (!p.set(x, y + k, z, body)) {
                height = k - 1;
                break;
            }
        }
        if (height < 3) {
            return;
        }
        if (this.flowers && random.nextDouble() < 0.6) {
            p.set(x, y + height + 1, z, Blocks.CACTUS_FLOWER.defaultBlockState());
        }
        int arms = height < 7 ? 1 : 1 + random.nextInt(3);
        List<Direction> sides = new ArrayList<>(List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST));
        java.util.Collections.shuffle(sides, random);
        for (int a = 0; a < arms && a < sides.size(); a++) {
            Direction side = sides.get(a);
            int start = y + 2 + (int) Math.round((height - 4) * (0.3 + random.nextDouble() * 0.35));
            int out = height > 10 && random.nextBoolean() ? 2 : 1;
            int ax = x;
            int az = z;
            for (int o = 1; o <= out; o++) {
                ax = x + side.getStepX() * o;
                az = z + side.getStepZ() * o;
                p.set(ax, start, az, body);
            }
            int up = 2 + random.nextInt(Math.max(1, y + height - start - 1));
            for (int k = 1; k <= up; k++) {
                if (!p.set(ax, start + k, az, body)) {
                    break;
                }
            }
            if (this.flowers && random.nextDouble() < 0.3) {
                p.set(ax, start + up + 1, az, Blocks.CACTUS_FLOWER.defaultBlockState());
            }
        }
    }

    private void barrel(Placer p, int x, int y, int z, Random random) {
        int height = this.size[0] > 0.6 && random.nextBoolean() ? 2 : 1;
        for (int k = 1; k <= height; k++) {
            p.set(x, y + k, z, Blocks.CACTUS.defaultBlockState());
        }
        if (this.flowers) {
            p.set(x, y + height + 1, z, Blocks.CACTUS_FLOWER.defaultBlockState());
        }
    }

    /** A cluster of short cacti; cacti may only touch at corners, so they sit diagonally. */
    private void pricklyPear(Placer p, int x, int y, int z, Random random) {
        int[][] spots = {{0, 0}, {1, 1}, {-1, 1}, {1, -1}, {-1, -1}, {2, 0}, {0, 2}, {-2, 0}, {0, -2}};
        int count = 2 + random.nextInt(2 + (int) Math.round(this.size[0] * 3));
        for (int i = 0; i < count && i < spots.length; i++) {
            int px = x + spots[i][0];
            int pz = z + spots[i][1];
            int py = Build.groundOr(p.canvas(), px, y + 1, pz, 1, 2);
            if (!p.canvas().get(px, py, pz).is(Blocks.SAND) && !p.canvas().get(px, py, pz).is(Blocks.RED_SAND)) {
                p.force(px, py, pz, Blocks.SAND.defaultBlockState());
            }
            int height = 1 + random.nextInt(2);
            for (int k = 1; k <= height; k++) {
                p.set(px, py + k, pz, Blocks.CACTUS.defaultBlockState());
            }
            if (this.flowers && random.nextDouble() < 0.5) {
                p.set(px, py + height + 1, pz, Blocks.CACTUS_FLOWER.defaultBlockState());
            }
        }
    }

    /** A rough trunk that forks into a few crooked branches, each ending in a spiky tuft. */
    private void joshua(Placer p, int x, int y, int z, Random random) {
        BlockState wood = Blocks.SPRUCE_WOOD.defaultBlockState();
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int trunk = 2 + (int) Math.round(this.size[0] * 3) + random.nextInt(2);
        for (int k = 1; k <= trunk; k++) {
            p.set(x, y + k, z, wood);
        }
        this.joshuaBranch(p, x + 0.5, y + trunk + 0.5, z + 0.5, random.nextDouble() * Math.PI * 2, 0, wood, leaves, random);
    }

    private void joshuaBranch(Placer p, double x, double y, double z, double angle, int depth, BlockState wood,
                              BlockState leaves, Random random) {
        int forks = depth == 0 ? 2 + random.nextInt(2) : (depth < 2 && random.nextDouble() < 0.5 + this.size[0] * 0.3 ? 2 : 0);
        if (forks == 0) {
            // Tuft of spiky leaves at the end
            int bx = (int) Math.floor(x);
            int by = (int) Math.floor(y);
            int bz = (int) Math.floor(z);
            p.set(bx, by + 1, bz, leaves);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                p.set(bx + side.getStepX(), by, bz + side.getStepZ(), leaves);
            }
            p.set(bx, by - 1, bz, leaves);
            return;
        }
        for (int f = 0; f < forks; f++) {
            double a = angle + (f - (forks - 1) / 2.0) * (1.4 + random.nextDouble() * 0.6);
            double length = 1.8 + random.nextDouble() * 1.5;
            double ex = x + Math.cos(a) * length;
            double ey = y + length * (0.8 + random.nextDouble() * 0.5);
            double ez = z + Math.sin(a) * length;
            Fx.line(x, y, z, ex, ey, ez, (bx, by, bz, t) -> p.set(bx, by, bz, wood));
            this.joshuaBranch(p, ex, ey, ez, a, depth + 1, wood, leaves, random);
        }
    }

    private void deadTree(Placer p, int x, int y, int z, Random random) {
        int woodSet = random.nextBoolean() ? 8 : 4;
        int height = 4 + (int) Math.round(this.size[0] * 4) + random.nextInt(3);
        TreeGenerator.Settings settings = new TreeGenerator.Settings(TreeGenerator.DEAD, height, 0.8f, 1, 0.6f,
            TreeGenerator.WOOD_SETS[woodSet]);
        ChunkedBlockRegion region = new ChunkedBlockRegion();
        TreeGenerator.generate(region, new BlockPos(x, y + 1, z), settings, random.nextLong());
        region.forEachEntry((bx, by, bz, state) -> {
            if (!(state.getBlock() instanceof LeavesBlock)) {
                p.set(bx, by, bz, state);
            }
        });
    }

    private void shrubs(Placer p, int x, int y, int z, Random random) {
        int count = 1 + random.nextInt(4);
        for (int i = 0; i < count; i++) {
            int px = x + (i == 0 ? 0 : random.nextInt(3) - 1);
            int pz = z + (i == 0 ? 0 : random.nextInt(3) - 1);
            int py = Build.groundOr(p.canvas(), px, y, pz, 1, 2);
            double r = random.nextDouble();
            Block plant = r < 0.35 ? Blocks.DEAD_BUSH : r < 0.65 ? Blocks.SHORT_DRY_GRASS : r < 0.85 ? Blocks.TALL_DRY_GRASS : Blocks.BUSH;
            p.set(px, py + 1, pz, plant.defaultBlockState());
        }
    }

    /** A loose ball of dry roots resting on the sand. */
    private void tumbleweed(Placer p, int x, int y, int z, Random random) {
        BlockState roots = Blocks.MANGROVE_ROOTS.defaultBlockState();
        double radius = 0.8 + this.size[0] * 0.9 + random.nextDouble() * 0.4;
        int r = (int) Math.ceil(radius);
        double cy = y + 1 + radius - 0.5;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -r; dy <= r; dy++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d <= radius && random.nextDouble() < 0.85) {
                        int by = (int) Math.floor(cy + dy);
                        if (by > y) {
                            p.set(x + dx, by, z + dz, roots);
                        }
                    }
                }
            }
        }
    }

    /** A spine with ribs and a skull, half sunk into the ground. */
    private void bones(Placer p, int x, int y, int z, Random random) {
        boolean alongX = random.nextBoolean();
        int length = 4 + (int) Math.round(this.size[0] * 6) + random.nextInt(3);
        Direction.Axis axis = alongX ? Direction.Axis.X : Direction.Axis.Z;
        BlockState spine = Build.axis(Blocks.BONE_BLOCK.defaultBlockState(), axis);
        BlockState rib = Build.axis(Blocks.BONE_BLOCK.defaultBlockState(), Direction.Axis.Y);
        BlockState across = Build.axis(Blocks.BONE_BLOCK.defaultBlockState(), alongX ? Direction.Axis.Z : Direction.Axis.X);
        int start = -length / 2;
        for (int i = 0; i < length; i++) {
            int bx = alongX ? x + start + i : x;
            int bz = alongX ? z : z + start + i;
            int by = Build.groundOr(p.canvas(), bx, y, bz, 1, 2);
            p.force(bx, by, bz, spine);
            // Ribs every second block in the middle part
            if (i % 2 == 1 && i > 1 && i < length - 2) {
                int ribHeight = 1 + (int) Math.round(this.size[0] * 2);
                for (int s = -1; s <= 1; s += 2) {
                    int ox = alongX ? 0 : s;
                    int oz = alongX ? s : 0;
                    p.force(bx + ox, by, bz + oz, across);
                    int ox2 = alongX ? 0 : s * 2;
                    int oz2 = alongX ? s * 2 : 0;
                    for (int k = 1; k <= ribHeight; k++) {
                        p.set(bx + ox2, by + k, bz + oz2, rib);
                    }
                }
            }
        }
        // Skull at the front end
        int sx = alongX ? x + start + length : x;
        int sz = alongX ? z : z + start + length;
        int sy = Build.groundOr(p.canvas(), sx, y, sz, 1, 2);
        p.set(sx, sy + 1, sz, Blocks.BONE_BLOCK.defaultBlockState());
        if (random.nextBoolean()) {
            p.set(sx, sy + 2, sz, Blocks.SKELETON_SKULL.defaultBlockState());
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = false;
        for (int i = 0; i < KIND_KEYS.length; i++) {
            if (ImGui.checkbox(t("desert_plants.kind." + KIND_KEYS[i]), this.kinds[i])) {
                this.kinds[i] = !this.kinds[i];
                changed = true;
            }
            if (i % 2 == 0 && i + 1 < KIND_KEYS.length) {
                ImGui.sameLine(ImGui.getWindowSizeX() * 0.5f);
            }
        }
        changed |= ImGui.sliderFloat(t("desert_plants.density"), this.density, 0.02f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("desert_plants.size"), this.size, 0f, 1f, "%.2f");
        if (this.kinds[SAGUARO]) {
            changed |= TreeTool.combo("desert_plants.material", this.material, MATERIAL_KEYS, "desert_plants.material.");
        }
        if (ImGui.checkbox(t("desert_plants.flowers"), this.flowers)) {
            this.flowers = !this.flowers;
            changed = true;
        }
        if (ImGui.checkbox(t("desert_plants.only_sand"), this.onlySand)) {
            this.onlySand = !this.onlySand;
            changed = true;
        }
        changed |= Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "desert_plants.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        for (int i = 0; i < KIND_KEYS.length; i++) {
            tag.putBoolean("Kind_" + KIND_KEYS[i], this.kinds[i]);
        }
        tag.putFloat("Density", this.density[0]);
        tag.putFloat("Size", this.size[0]);
        tag.putInt("Material", this.material[0]);
        tag.putBoolean("Flowers", this.flowers);
        tag.putBoolean("OnlySand", this.onlySand);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        boolean[] defaults = {true, true, true, true, false, true, true, false};
        for (int i = 0; i < KIND_KEYS.length; i++) {
            this.kinds[i] = tag.getBooleanOr("Kind_" + KIND_KEYS[i], defaults[i]);
        }
        this.density[0] = Math.clamp(tag.getFloatOr("Density", 0.3f), 0.02f, 1f);
        this.size[0] = tag.getFloatOr("Size", 0.5f);
        this.material[0] = Math.clamp(tag.getIntOr("Material", 0), 0, MATERIAL_KEYS.length - 1);
        this.flowers = tag.getBooleanOr("Flowers", true);
        this.onlySand = tag.getBooleanOr("OnlySand", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }
}
