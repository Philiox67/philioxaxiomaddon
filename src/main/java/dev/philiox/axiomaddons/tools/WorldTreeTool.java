package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A world tree: a giant flared trunk with huge roots that arch out of the ground, curving main branches with side
 * branches, a layered crown of leaf clouds with lights and hanging vines, and if wanted wooden platforms around the
 * trunk joined by a spiral stair of slabs.
 */
public class WorldTreeTool extends PointEditTool {

    private static final String[] TYPE_KEYS = {"ancient", "mystic", "cherry", "pale", "crimson", "jungle", "frozen"};

    /** Blocks of a tree type. */
    private record Wood(Block log, Block bark, Block leaves, Block leaves2, Block light, Block planks, Block slab, Block fence) {
    }

    private static final Wood[] WOODS = {
        new Wood(Blocks.OAK_LOG, Blocks.OAK_WOOD, Blocks.OAK_LEAVES, Blocks.AZALEA_LEAVES, Blocks.SHROOMLIGHT, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE),
        new Wood(Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_WOOD, Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.PEARLESCENT_FROGLIGHT, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_FENCE),
        new Wood(Blocks.CHERRY_LOG, Blocks.CHERRY_WOOD, Blocks.CHERRY_LEAVES, Blocks.CHERRY_LEAVES, Blocks.PEARLESCENT_FROGLIGHT, Blocks.CHERRY_PLANKS, Blocks.CHERRY_SLAB, Blocks.CHERRY_FENCE),
        new Wood(Blocks.PALE_OAK_LOG, Blocks.PALE_OAK_WOOD, Blocks.PALE_OAK_LEAVES, Blocks.PALE_OAK_LEAVES, Blocks.SEA_LANTERN, Blocks.PALE_OAK_PLANKS, Blocks.PALE_OAK_SLAB, Blocks.PALE_OAK_FENCE),
        new Wood(Blocks.CRIMSON_STEM, Blocks.CRIMSON_HYPHAE, Blocks.NETHER_WART_BLOCK, Blocks.WARPED_WART_BLOCK, Blocks.SHROOMLIGHT, Blocks.CRIMSON_PLANKS, Blocks.CRIMSON_SLAB, Blocks.CRIMSON_FENCE),
        new Wood(Blocks.JUNGLE_LOG, Blocks.JUNGLE_WOOD, Blocks.JUNGLE_LEAVES, Blocks.OAK_LEAVES, Blocks.OCHRE_FROGLIGHT, Blocks.JUNGLE_PLANKS, Blocks.JUNGLE_SLAB, Blocks.JUNGLE_FENCE),
        new Wood(Blocks.SPRUCE_LOG, Blocks.SPRUCE_WOOD, Blocks.SPRUCE_LEAVES, Blocks.SNOW_BLOCK, Blocks.SEA_LANTERN, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE),
    };

    private final int[] type = {0};
    private final int[] height = {70};
    private final int[] trunkRadius = {7};
    private final float[] branches = {0.6f};
    private final float[] crown = {0.6f};
    private final float[] roots = {0.6f};
    private final float[] lights = {0.3f};
    private final float[] vines = {0.4f};
    private boolean platforms = true;
    private final int[] platformCount = {3};
    private boolean stairs = true;
    private final int[] variant = {1};

    private Canvas canvas;
    private Wood wood;
    private long seed;

    @Override
    protected String id() {
        return "world_tree";
    }

    @Override
    public String name() {
        return t("tool.world_tree");
    }

    @Override
    public char iconChar() {
        return AddonIcons.WORLD_TREE;
    }

    @Override
    protected String historyKey() {
        return "history.world_tree";
    }

    /** Trunk radius at a height above the base, with the flared foot. */
    private double radiusAt(double y) {
        double r = this.trunkRadius[0];
        double h = this.height[0];
        double taper = r * (1 - 0.6 * Math.min(1, y / h));
        double flare = r * 0.7 * Math.exp(-y / Math.max(2, r * 0.9));
        return Math.max(1.5, taper + flare);
    }

    /** Middle of the trunk at a height: it leans and turns a little. */
    private double[] centreAt(double y) {
        double r = this.trunkRadius[0];
        return new double[] {Math.sin(y * 0.031 + this.seed % 7) * r * 0.35, Math.cos(y * 0.027 + this.seed % 5) * r * 0.35};
    }

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        this.canvas = canvas;
        this.wood = WOODS[this.type[0]];
        this.seed = this.variant[0] * 1009L;
        Random random = new Random(this.seed);
        int ax = anchor.getX();
        int ay = anchor.getY() + 1;
        int az = anchor.getZ();
        int h = this.height[0];

        // Trunk
        BlockState bark = this.wood.bark().defaultBlockState();
        for (int y = -2; y < h; y++) {
            double r = this.radiusAt(Math.max(0, y));
            double[] c = this.centreAt(y);
            int ri = (int) Math.ceil(r + 1.5);
            for (int dx = -ri; dx <= ri; dx++) {
                for (int dz = -ri; dz <= ri; dz++) {
                    double px = dx - c[0];
                    double pz = dz - c[1];
                    double d = Math.sqrt(px * px + pz * pz);
                    // Ridged bark
                    double angle = Math.atan2(pz, px);
                    double ridges = Math.sin(angle * Math.max(6, r * 1.5) + y * 0.05) * 0.5 + Fx.noise(dx * 0.3, y * 0.08, dz * 0.3, this.seed) * 0.7;
                    if (d <= r + ridges) {
                        canvas.set(ax + dx, ay + y, az + dz, bark);
                    }
                }
            }
        }

        // Roots: thick, arching out of the ground and diving back in
        int rootCount = (int) Math.round((4 + this.trunkRadius[0] * 0.8) * (0.4 + this.roots[0]));
        for (int i = 0; i < rootCount; i++) {
            double angle = (i + random.nextDouble() * 0.6) / rootCount * Math.PI * 2;
            double length = this.trunkRadius[0] * (2.5 + random.nextDouble() * 2.5) * (0.5 + this.roots[0]);
            double startR = this.radiusAt(this.trunkRadius[0] * 0.4) * 0.8;
            double thick = this.trunkRadius[0] * (0.28 + random.nextDouble() * 0.12);
            double arch = this.trunkRadius[0] * (0.2 + random.nextDouble() * 0.4);
            List<double[]> path = new ArrayList<>();
            for (int k = 0; k <= 8; k++) {
                double t = k / 8.0;
                double rr = startR + length * t;
                double bend = angle + Math.sin(t * Math.PI) * 0.25 * (random.nextDouble() - 0.5);
                double y = this.trunkRadius[0] * 0.5 * (1 - t) + Math.sin(t * Math.PI * 0.8) * arch - t * t * thick * 2;
                path.add(new double[] {ax + Math.cos(bend) * rr, ay + y, az + Math.sin(bend) * rr});
            }
            this.limbPath(path, thick, 1.0, bark, true);
        }

        // Main branches with side branches and leaf clouds
        List<double[]> clusters = new ArrayList<>();
        int branchCount = (int) Math.round((4 + h / 18.0) * (0.4 + this.branches[0]));
        for (int i = 0; i < branchCount; i++) {
            double t = 0.45 + 0.5 * (i / (double) Math.max(1, branchCount - 1));
            double by = h * t + (random.nextDouble() - 0.5) * 4;
            double angle = i * 2.39996 + random.nextDouble() * 0.5;
            double length = h * (0.25 + random.nextDouble() * 0.2) * (1.15 - t * 0.5) * (0.6 + this.branches[0] * 0.6);
            double[] c = this.centreAt(by);
            double r0 = this.radiusAt(by);
            double thick = Math.max(1.2, r0 * 0.45);
            double sx = ax + c[0] + Math.cos(angle) * r0 * 0.5;
            double sz = az + c[1] + Math.sin(angle) * r0 * 0.5;
            List<double[]> path = new ArrayList<>();
            for (int k = 0; k <= 6; k++) {
                double f = k / 6.0;
                double out = length * f;
                double up = length * (0.15 * f + 0.25 * f * f);
                double wobble = Math.sin(f * 3 + i) * 0.15;
                path.add(new double[] {sx + Math.cos(angle + wobble) * out, ay + by + up, sz + Math.sin(angle + wobble) * out});
            }
            this.limbPath(path, thick, 0.8, this.wood.log().defaultBlockState(), false);
            double[] tip = path.getLast();
            clusters.add(new double[] {tip[0], tip[1], tip[2], length * 0.35 + 3});
            // Side branches
            for (int k = 2; k <= 5; k += 1 + random.nextInt(2)) {
                double[] from = path.get(k);
                double side = angle + (random.nextBoolean() ? 1 : -1) * (0.6 + random.nextDouble() * 0.6);
                double sl = length * (0.25 + random.nextDouble() * 0.2);
                double[] to = {from[0] + Math.cos(side) * sl, from[1] + sl * 0.45, from[2] + Math.sin(side) * sl};
                this.limb(from, to, Math.max(0.8, thick * 0.45), 0.6, this.wood.log().defaultBlockState());
                clusters.add(new double[] {to[0], to[1], to[2], sl * 0.45 + 2.5});
            }
        }
        // Top of the crown
        double[] top = this.centreAt(h);
        clusters.add(new double[] {ax + top[0], ay + h + 2, az + top[1], h * 0.18 + 4});

        double crownScale = 0.6 + this.crown[0] * 0.8;
        for (double[] cl : clusters) {
            this.leafCloud(cl[0], cl[1], cl[2], cl[3] * crownScale);
        }

        if (this.platforms) {
            this.platforms(ax, ay, az);
        }
    }

    /** Branch or root along a path, tapering from r0 to r1 times r0. */
    private void limbPath(List<double[]> path, double r0, double endFactor, BlockState state, boolean root) {
        int n = path.size();
        for (int i = 0; i + 1 < n; i++) {
            double fa = i / (double) (n - 1);
            double fb = (i + 1) / (double) (n - 1);
            double ra = r0 * (1 - fa * (1 - endFactor * 0.35));
            double rb = r0 * (1 - fb * (1 - endFactor * 0.35));
            if (root) {
                ra = r0 * (1 - fa * 0.85);
                rb = r0 * (1 - fb * 0.85);
            }
            this.limbRadii(path.get(i), path.get(i + 1), ra, rb, state);
        }
    }

    private void limb(double[] a, double[] b, double r0, double endFactor, BlockState state) {
        this.limbRadii(a, b, r0, r0 * endFactor, state);
    }

    private void limbRadii(double[] a, double[] b, double ra, double rb, BlockState state) {
        double dx = b[0] - a[0];
        double dy = b[1] - a[1];
        double dz = b[2] - a[2];
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = Math.max(1, (int) Math.ceil(length * 1.5));
        Direction.Axis axis = Math.abs(dy) >= Math.max(Math.abs(dx), Math.abs(dz)) ? Direction.Axis.Y
            : Math.abs(dx) >= Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z;
        BlockState oriented = Build.axis(state, axis);
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double r = ra + (rb - ra) * t;
            double cx = a[0] + dx * t;
            double cy = a[1] + dy * t;
            double cz = a[2] + dz * t;
            int ri = (int) Math.ceil(r);
            for (int ox = -ri; ox <= ri; ox++) {
                for (int oy = -ri; oy <= ri; oy++) {
                    for (int oz = -ri; oz <= ri; oz++) {
                        if (ox * ox + oy * oy + oz * oz > r * r + 0.3) {
                            continue;
                        }
                        int x = (int) Math.floor(cx) + ox;
                        int y = (int) Math.floor(cy) + oy;
                        int z = (int) Math.floor(cz) + oz;
                        BlockState here = this.canvas.get(x, y, z);
                        // Thick limbs are bark all round, thin ones show their log ends
                        BlockState place = r > 2 ? this.wood.bark().defaultBlockState() : oriented;
                        if (here.isAir() || here.canBeReplaced() || here.is(this.wood.leaves()) || here.is(this.wood.leaves2())
                            || this.canvas.solid(x, y, z) && !here.is(this.wood.bark()) && !here.is(this.wood.log())) {
                            this.canvas.set(x, y, z, place);
                        }
                    }
                }
            }
        }
    }

    /** A lumpy cloud of leaves with lights inside and vines hanging from its underside. */
    private void leafCloud(double cx, double cy, double cz, double radius) {
        int r = (int) Math.ceil(radius * 1.2);
        BlockState leaves = Build.flag(this.wood.leaves().defaultBlockState(), BlockStateProperties.PERSISTENT, true);
        BlockState leaves2 = Build.flag(this.wood.leaves2().defaultBlockState(), BlockStateProperties.PERSISTENT, true);
        BlockState light = this.wood.light().defaultBlockState();
        LongOpenHashSet bottoms = new LongOpenHashSet();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -r; dy <= r; dy++) {
                    // Flatter underside, round top
                    double fy = dy < 0 ? dy * 1.7 : dy * 1.05;
                    double d = Math.sqrt(dx * dx + fy * fy + dz * dz);
                    double edge = radius * (0.8 + 0.35 * Fx.fbm((cx + dx) * 0.12, (cy + dy) * 0.12, (cz + dz) * 0.12, this.seed, 2));
                    if (d > edge) {
                        continue;
                    }
                    int x = (int) Math.floor(cx) + dx;
                    int y = (int) Math.floor(cy) + dy;
                    int z = (int) Math.floor(cz) + dz;
                    if (!this.canvas.free(x, y, z)) {
                        continue;
                    }
                    double pick = Fx.rand(x, y, z, this.seed);
                    if (d < edge - 2 && pick < this.lights[0] * 0.02) {
                        this.canvas.set(x, y, z, light);
                    } else {
                        this.canvas.set(x, y, z, pick < 0.25 ? leaves2 : leaves);
                    }
                    bottoms.add(BlockPos.asLong(x, 0, z));
                }
            }
        }
        if (this.vines[0] <= 0) {
            return;
        }
        // Vines from the lowest leaf of the columns
        for (long key : bottoms.toLongArray()) {
            int x = BlockPos.getX(key);
            int z = BlockPos.getZ(key);
            if (Fx.rand(x, 3, z, this.seed) > this.vines[0] * 0.18) {
                continue;
            }
            int y = (int) Math.floor(cy) - r;
            while (y < cy + r && !this.canvas.get(x, y + 1, z).is(this.wood.leaves()) && !this.canvas.get(x, y + 1, z).is(this.wood.leaves2())) {
                y++;
            }
            int length = 2 + (int) (Fx.rand(x, 4, z, this.seed) * radius * 1.2);
            for (int k = 0; k < length; k++) {
                if (!this.canvas.air(x, y - k, z)) {
                    break;
                }
                boolean tip = k == length - 1 || !this.canvas.air(x, y - k - 1, z);
                BlockState vine;
                if (this.type[0] == 3) {
                    vine = Build.flag(Blocks.PALE_HANGING_MOSS.defaultBlockState(), BlockStateProperties.TIP, tip);
                } else if (this.type[0] == 4) {
                    vine = (tip ? Blocks.WEEPING_VINES : Blocks.WEEPING_VINES_PLANT).defaultBlockState();
                } else {
                    vine = (tip ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                        .setValue(CaveVines.BERRIES, Fx.rand(x, y - k, z, this.seed) < this.lights[0] * 0.5);
                }
                this.canvas.set(x, y - k, z, vine);
                if (tip) {
                    break;
                }
            }
        }
    }

    /** Ring platforms around the trunk with a rail and lanterns, joined by a spiral of slabs. */
    private void platforms(int ax, int ay, int az) {
        int count = this.platformCount[0];
        int h = this.height[0];
        BlockState planks = this.wood.planks().defaultBlockState();
        LongOpenHashSet rails = new LongOpenHashSet();
        double previousY = 0;
        double angle = 0;
        for (int p = 1; p <= count; p++) {
            int y = (int) Math.round(h * (0.15 + 0.55 * p / (double) count));
            double[] c = this.centreAt(y);
            double r = this.radiusAt(y);
            int outer = (int) Math.ceil(r + 4);
            for (int dx = -outer; dx <= outer; dx++) {
                for (int dz = -outer; dz <= outer; dz++) {
                    double d = Math.sqrt(Build.sq(dx - c[0]) + Build.sq(dz - c[1]));
                    if (d > r + 4 || d < r - 0.5) {
                        continue;
                    }
                    int x = ax + dx;
                    int z = az + dz;
                    if (this.canvas.free(x, ay + y, z)) {
                        this.canvas.set(x, ay + y, z, planks);
                    }
                    if (d > r + 3 && this.canvas.free(x, ay + y + 1, z)) {
                        double a = Math.atan2(dz - c[1], dx - c[0]);
                        boolean lamp = Math.floorMod((int) Math.round(a / (Math.PI * 2) * 12), 3) == 0
                            && Fx.rand(x, y, z, this.seed) < 0.15;
                        this.canvas.set(x, ay + y + 1, z, this.wood.fence().defaultBlockState());
                        rails.add(BlockPos.asLong(x, ay + y + 1, z));
                        if (lamp && this.canvas.free(x, ay + y + 2, z)) {
                            this.canvas.set(x, ay + y + 2, z, Build.flag(Blocks.LANTERN.defaultBlockState(), BlockStateProperties.HANGING, false));
                        }
                    }
                }
            }
            // Spiral stair from the last level up to this one
            if (this.stairs) {
                double h0 = previousY;
                double rise = y - h0;
                double yy = h0;
                while (yy < y - 0.01) {
                    double cr = this.radiusAt(yy) + 1.5;
                    double[] cc = this.centreAt(yy);
                    int x = ax + (int) Math.floor(cc[0] + Math.cos(angle) * cr);
                    int z = az + (int) Math.floor(cc[1] + Math.sin(angle) * cr);
                    int by = (int) Math.floor(yy);
                    boolean upper = yy - by >= 0.5;
                    if (this.canvas.free(x, ay + by, z)) {
                        this.canvas.set(x, ay + by, z, Build.slab(this.wood.slab(), upper ? SlabType.TOP : SlabType.BOTTOM));
                    }
                    // Head room
                    for (int k = 1; k <= 3; k++) {
                        BlockState above = this.canvas.get(x, ay + by + k, z);
                        if (above.is(this.wood.leaves()) || above.is(this.wood.leaves2())) {
                            this.canvas.set(x, ay + by + k, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                    angle += 1.0 / cr;
                    yy += 0.5;
                    if (rise <= 0) {
                        break;
                    }
                }
            }
            previousY = y;
        }
        if (!rails.isEmpty()) {
            Build.connectAll(this.canvas, rails);
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("world_tree.type", this.type, TYPE_KEYS, "world_tree.type.");
        changed |= ImGui.sliderInt(t("world_tree.height"), this.height, 25, 220);
        changed |= ImGui.sliderInt(t("world_tree.trunk"), this.trunkRadius, 2, 24);
        changed |= ImGui.sliderFloat(t("world_tree.branches"), this.branches, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("world_tree.crown"), this.crown, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("world_tree.roots"), this.roots, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("world_tree.lights"), this.lights, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("world_tree.vines"), this.vines, 0.0f, 1.0f, "%.2f");
        if (ImGui.checkbox(t("world_tree.platforms"), this.platforms)) {
            this.platforms = !this.platforms;
            changed = true;
        }
        if (this.platforms) {
            changed |= ImGui.sliderInt(t("world_tree.platform_count"), this.platformCount, 1, 8);
            if (ImGui.checkbox(t("world_tree.stairs"), this.stairs)) {
                this.stairs = !this.stairs;
                changed = true;
            }
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        ImGui.textWrapped(t("world_tree.hint"));
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Type", this.type[0]);
        tag.putInt("Height", this.height[0]);
        tag.putInt("Trunk", this.trunkRadius[0]);
        tag.putFloat("Branches", this.branches[0]);
        tag.putFloat("Crown", this.crown[0]);
        tag.putFloat("Roots", this.roots[0]);
        tag.putFloat("Lights", this.lights[0]);
        tag.putFloat("Vines", this.vines[0]);
        tag.putBoolean("Platforms", this.platforms);
        tag.putInt("PlatformCount", this.platformCount[0]);
        tag.putBoolean("Stairs", this.stairs);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.type[0] = Math.clamp(tag.getIntOr("Type", 0), 0, TYPE_KEYS.length - 1);
        this.height[0] = Math.clamp(tag.getIntOr("Height", 70), 25, 220);
        this.trunkRadius[0] = Math.clamp(tag.getIntOr("Trunk", 7), 2, 24);
        this.branches[0] = tag.getFloatOr("Branches", 0.6f);
        this.crown[0] = tag.getFloatOr("Crown", 0.6f);
        this.roots[0] = tag.getFloatOr("Roots", 0.6f);
        this.lights[0] = tag.getFloatOr("Lights", 0.3f);
        this.vines[0] = tag.getFloatOr("Vines", 0.4f);
        this.platforms = tag.getBooleanOr("Platforms", true);
        this.platformCount[0] = Math.clamp(tag.getIntOr("PlatformCount", 3), 1, 8);
        this.stairs = tag.getBooleanOr("Stairs", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
