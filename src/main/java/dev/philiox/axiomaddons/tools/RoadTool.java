package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.List;

/**
 * Roads and paths along clicked points. The road follows the terrain but is smoothed, so it does not jump over
 * every bump; slopes get slabs, the ground under it is filled and the space above cleared. Styles from a
 * trodden dirt path to an asphalt road with markings, with curbs and street lamps.
 */
public class RoadTool extends PathEditTool {

    private static final String[] STYLE_KEYS = {"cobblestone", "dirt_path", "gravel", "roman", "asphalt", "sandstone",
        "boardwalk", "nether", "mossy", "brick", "deepslate", "snowy"};
    private static final int COBBLESTONE = 0;
    private static final int DIRT_PATH = 1;
    private static final int GRAVEL = 2;
    private static final int ROMAN = 3;
    private static final int ASPHALT = 4;
    private static final int SANDSTONE = 5;
    private static final int BOARDWALK = 6;
    private static final int NETHER = 7;
    private static final int MOSSY = 8;
    private static final int BRICK = 9;
    private static final int DEEPSLATE = 10;
    private static final int SNOWY = 11;

    private final int[] style = {COBBLESTONE};
    private final int[] width = {5};
    private final float[] smoothing = {0.6f};
    private boolean slopes = true;
    private boolean curbs = true;
    private final int[] lampSpacing = {12};
    private final int[] headroom = {4};
    private final int[] fillDepth = {6};
    private final float[] roughness = {0.3f};
    private final int[] variant = {1};

    /** Nearest path sample for a column: distance from the middle, which side, the sample and the length so far. */
    private record Column(double distance, double side, int sample) {
    }

    /** Blocks of a style: road surface mix, its slab, the curb and the lamp post. */
    private record Palette(Block[] surface, Block slab, Block curb, Block post, Block lamp, Block foundation) {
    }

    @Override
    protected String id() {
        return "road";
    }

    @Override
    public String name() {
        return t("tool.road");
    }

    @Override
    public char iconChar() {
        return AddonIcons.ROAD;
    }

    @Override
    protected String historyKey() {
        return "history.road";
    }

    private static Palette palette(int style) {
        return switch (style) {
            case DIRT_PATH -> new Palette(new Block[] {Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT},
                Blocks.OAK_SLAB, Blocks.COARSE_DIRT, Blocks.OAK_FENCE, Blocks.LANTERN, Blocks.DIRT);
            case GRAVEL -> new Palette(new Block[] {Blocks.GRAVEL, Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.ANDESITE},
                Blocks.COBBLESTONE_SLAB, Blocks.COBBLESTONE, Blocks.SPRUCE_FENCE, Blocks.LANTERN, Blocks.DIRT);
            case ROMAN -> new Palette(new Block[] {Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS},
                Blocks.STONE_BRICK_SLAB, Blocks.SMOOTH_STONE, Blocks.STONE_BRICK_WALL, Blocks.LANTERN, Blocks.STONE);
            case ASPHALT -> new Palette(new Block[] {Blocks.GRAY_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GRAY_CONCRETE_POWDER},
                Blocks.SMOOTH_STONE_SLAB, Blocks.SMOOTH_STONE, Blocks.POLISHED_BLACKSTONE_WALL, Blocks.SEA_LANTERN, Blocks.STONE);
            case SANDSTONE -> new Palette(new Block[] {Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE},
                Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.CHISELED_SANDSTONE, Blocks.SANDSTONE_WALL, Blocks.LANTERN, Blocks.SANDSTONE);
            case BOARDWALK -> new Palette(new Block[] {Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.OAK_PLANKS, Blocks.STRIPPED_SPRUCE_WOOD},
                Blocks.SPRUCE_SLAB, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_FENCE, Blocks.LANTERN, Blocks.SPRUCE_LOG);
            case NETHER -> new Palette(new Block[] {Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.NETHER_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS},
                Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.GILDED_BLACKSTONE, Blocks.NETHER_BRICK_FENCE, Blocks.SOUL_LANTERN, Blocks.BLACKSTONE);
            case MOSSY -> new Palette(new Block[] {Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSS_BLOCK, Blocks.MOSSY_STONE_BRICKS},
                Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE_WALL, Blocks.LANTERN, Blocks.DIRT);
            case BRICK -> new Palette(new Block[] {Blocks.BRICKS, Blocks.BRICKS, Blocks.MUD_BRICKS, Blocks.PACKED_MUD},
                Blocks.BRICK_SLAB, Blocks.STONE_BRICKS, Blocks.BRICK_WALL, Blocks.LANTERN, Blocks.STONE);
            case DEEPSLATE -> new Palette(new Block[] {Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_DEEPSLATE, Blocks.CRACKED_DEEPSLATE_TILES},
                Blocks.DEEPSLATE_TILE_SLAB, Blocks.CHISELED_DEEPSLATE, Blocks.DEEPSLATE_TILE_WALL, Blocks.SOUL_LANTERN, Blocks.COBBLED_DEEPSLATE);
            case SNOWY -> new Palette(new Block[] {Blocks.PACKED_ICE, Blocks.SNOW_BLOCK, Blocks.STONE_BRICKS, Blocks.SNOW_BLOCK},
                Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICKS, Blocks.SPRUCE_FENCE, Blocks.LANTERN, Blocks.STONE);
            default -> new Palette(new Block[] {Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE},
                Blocks.COBBLESTONE_SLAB, Blocks.STONE_BRICKS, Blocks.OAK_FENCE, Blocks.LANTERN, Blocks.DIRT);
        };
    }

    private static boolean natural(int style) {
        return style == DIRT_PATH || style == GRAVEL || style == MOSSY;
    }

    @Override
    protected void build(Canvas canvas, List<Point> points) {
        List<double[]> path = curve(points, 0.5);
        int n = path.size();
        if (n < 2) {
            return;
        }
        long seed = this.variant[0] * 7919L;
        int style = this.style[0];
        Palette palette = palette(style);
        double half = this.width[0] / 2.0;
        boolean boardwalk = style == BOARDWALK;
        boolean natural = natural(style);

        // Ground under every sample, then smoothed along the path
        double[] ground = new double[n];
        for (int i = 0; i < n; i++) {
            double[] p = path.get(i);
            ground[i] = Build.groundOr(canvas, (int) Math.floor(p[0]), (int) Math.floor(p[1]), (int) Math.floor(p[2]), 10, 24);
        }
        double[] level = smooth(ground, (int) Math.round(this.smoothing[0] * 24));
        // The clicked points keep their height on a boardwalk, so it can cross water and gaps
        if (boardwalk) {
            for (int i = 0; i < n; i++) {
                level[i] = Math.max(level[i], path.get(i)[1] - 0.5);
            }
        }
        double[] along = Build.arcLengths(path);

        // Nearest sample for every column around the road
        double reach = half + (this.curbs ? 1 : 0) + 2.5;
        Long2ObjectOpenHashMap<Column> columns = new Long2ObjectOpenHashMap<>();
        for (int i = 0; i < n; i++) {
            double[] p = path.get(i);
            double[] next = path.get(Math.min(n - 1, i + 1));
            double[] prev = path.get(Math.max(0, i - 1));
            double dx = next[0] - prev[0];
            double dz = next[2] - prev[2];
            double l = Math.max(1e-6, Math.sqrt(dx * dx + dz * dz));
            int r = (int) Math.ceil(reach);
            for (int ox = -r; ox <= r; ox++) {
                for (int oz = -r; oz <= r; oz++) {
                    int x = (int) Math.floor(p[0]) + ox;
                    int z = (int) Math.floor(p[2]) + oz;
                    double cx = x + 0.5 - p[0];
                    double cz = z + 0.5 - p[2];
                    double d = Math.sqrt(cx * cx + cz * cz);
                    if (d > reach) {
                        continue;
                    }
                    long key = BlockPos.asLong(x, 0, z);
                    Column old = columns.get(key);
                    if (old == null || d < old.distance()) {
                        double side = (cx * -dz + cz * dx) / l;
                        columns.put(key, new Column(d, side, i));
                    }
                }
            }
        }

        BlockState air = Blocks.AIR.defaultBlockState();
        LongOpenHashSet railing = new LongOpenHashSet();
        for (Long2ObjectOpenHashMap.Entry<Column> entry : columns.long2ObjectEntrySet()) {
            int x = BlockPos.getX(entry.getLongKey());
            int z = BlockPos.getZ(entry.getLongKey());
            Column c = entry.getValue();
            double h = level[c.sample()];
            int base = (int) Math.floor(h);
            double frac = h - base;
            double edge = half;
            if (natural) {
                edge += Fx.noise(x * 0.18, 0, z * 0.18, seed) * this.roughness[0] * 2.2;
            }
            boolean road = c.distance() <= edge;
            boolean curb = !road && this.curbs && c.distance() <= edge + 1;
            if (!road && !curb) {
                continue;
            }
            // Road surface
            BlockState top;
            if (curb) {
                top = palette.curb().defaultBlockState();
                if (boardwalk) {
                    top = Build.axis(top, Math.abs(path.get(Math.min(n - 1, c.sample() + 1))[0] - path.get(c.sample())[0])
                        > Math.abs(path.get(Math.min(n - 1, c.sample() + 1))[2] - path.get(c.sample())[2])
                        ? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z);
                }
            } else {
                double pick = Fx.rand(x, base, z, seed);
                Block[] mix = palette.surface();
                double noise = 0.5 + 0.5 * Fx.noise(x * 0.25, 0, z * 0.25, seed + 3);
                Block block = pick < 0.55 ? mix[0] : pick < 0.75 ? mix[1] : noise > 0.55 ? mix[2] : mix[3];
                if (natural && c.distance() > edge - 1 && Fx.rand(x, 1, z, seed) < 0.4) {
                    block = Blocks.GRASS_BLOCK;
                }
                if (style == ASPHALT) {
                    block = Fx.rand(x, base, z, seed) < 0.85 ? Blocks.GRAY_CONCRETE : Blocks.BLACK_CONCRETE;
                    // Dashed middle line and solid edge lines
                    boolean middle = Math.abs(c.side()) < 0.5 && (along[c.sample()] % 6) < 3;
                    boolean edgeLine = this.width[0] >= 5 && Math.abs(Math.abs(c.side()) - (half - 0.5)) < 0.5;
                    if (middle || edgeLine) {
                        block = Blocks.WHITE_CONCRETE;
                    }
                }
                if (style == SNOWY && Fx.rand(x, 2, z, seed) < 0.3) {
                    block = Blocks.SNOW_BLOCK;
                }
                top = block.defaultBlockState();
            }
            if (boardwalk && !curb) {
                // Planks run across the walkway
                top = palette.surface()[Fx.rand(x, 0, z, seed) < 0.8 ? 0 : 1].defaultBlockState();
            }
            canvas.set(x, base, z, top);

            // Slab on the upper half of a slope
            boolean slab = this.slopes && frac >= 0.5 && road;
            if (slab) {
                canvas.set(x, base + 1, z, Build.slab(palette.slab(), SlabType.BOTTOM));
            }

            // Clear above, but keep the lamp spots for later
            int clearFrom = base + (slab ? 2 : 1);
            for (int y = clearFrom; y <= base + this.headroom[0]; y++) {
                if (!canvas.get(x, y, z).isAir()) {
                    canvas.set(x, y, z, air);
                }
            }

            // Foundation under the road
            if (boardwalk) {
                boolean post = curb && Math.floorMod((int) Math.round(along[c.sample()]), 4) == 0;
                if (post) {
                    for (int y = base - 1; y >= base - 24 && !canvas.solid(x, y, z); y--) {
                        canvas.set(x, y, z, Blocks.SPRUCE_LOG.defaultBlockState());
                    }
                }
                if (curb) {
                    canvas.set(x, base + 1, z, palette.post().defaultBlockState());
                    railing.add(BlockPos.asLong(x, base + 1, z));
                }
            } else {
                for (int y = base - 1, k = 0; k < this.fillDepth[0] && !canvas.solid(x, y, z); y--, k++) {
                    canvas.set(x, y, z, palette.foundation().defaultBlockState());
                }
            }
        }
        if (!railing.isEmpty()) {
            Build.connectAll(canvas, railing);
        }

        // Street lamps, alternating sides
        if (this.lampSpacing[0] > 0) {
            double total = along[n - 1];
            int count = 0;
            for (double s = this.lampSpacing[0] / 2.0; s < total; s += this.lampSpacing[0], count++) {
                int i = sampleAt(along, s);
                double[] p = path.get(i);
                double[] next = path.get(Math.min(n - 1, i + 1));
                double[] prev = path.get(Math.max(0, i - 1));
                double dx = next[0] - prev[0];
                double dz = next[2] - prev[2];
                double l = Math.max(1e-6, Math.sqrt(dx * dx + dz * dz));
                double side = (count % 2 == 0 ? 1 : -1) * (half + (this.curbs ? 1.5 : 1.0));
                int x = (int) Math.floor(p[0] + -dz / l * side);
                int z = (int) Math.floor(p[2] + dx / l * side);
                int base = (int) Math.floor(level[i]);
                if (!boardwalk) {
                    base = Build.groundOr(canvas, x, base, z, 4, 6);
                }
                this.lamp(canvas, palette, x, base + 1, z);
            }
        }
    }

    private void lamp(Canvas canvas, Palette palette, int x, int y, int z) {
        BlockState post = palette.post().defaultBlockState();
        LongOpenHashSet single = new LongOpenHashSet();
        for (int lift = 0; lift < 3 && canvas.solid(x, y, z); lift++) {
            y++;
        }
        for (int k = 0; k < 3; k++) {
            canvas.set(x, y + k, z, Build.connect(post, single, x, y + k, z));
        }
        canvas.set(x, y + 3, z, Build.flag(palette.lamp().defaultBlockState(), BlockStateProperties.HANGING, false));
    }

    /** Moving average over 2 * radius + 1 samples. */
    static double[] smooth(double[] values, int radius) {
        int n = values.length;
        if (radius <= 0) {
            return values.clone();
        }
        double[] prefix = new double[n + 1];
        for (int i = 0; i < n; i++) {
            prefix[i + 1] = prefix[i] + values[i];
        }
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - radius);
            int b = Math.min(n - 1, i + radius);
            out[i] = (prefix[b + 1] - prefix[a]) / (b - a + 1);
        }
        return out;
    }

    /** Index of the first sample at or past the given length. */
    static int sampleAt(double[] along, double length) {
        int lo = 0;
        int hi = along.length - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (along[mid] < length) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("road.style", this.style, STYLE_KEYS, "road.style.");
        changed |= ImGui.sliderInt(t("road.width"), this.width, 1, 21);
        changed |= ImGui.sliderFloat(t("road.smoothing"), this.smoothing, 0.0f, 1.0f, "%.2f");
        if (ImGui.checkbox(t("road.slopes"), this.slopes)) {
            this.slopes = !this.slopes;
            changed = true;
        }
        if (ImGui.checkbox(t("road.curbs"), this.curbs)) {
            this.curbs = !this.curbs;
            changed = true;
        }
        changed |= ImGui.sliderInt(t("road.lamps"), this.lampSpacing, 0, 40);
        changed |= ImGui.sliderInt(t("road.headroom"), this.headroom, 0, 8);
        if (this.style[0] != BOARDWALK) {
            changed |= ImGui.sliderInt(t("road.fill"), this.fillDepth, 0, 24);
        }
        if (natural(this.style[0])) {
            changed |= ImGui.sliderFloat(t("road.roughness"), this.roughness, 0.0f, 1.0f, "%.2f");
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        ImGui.textWrapped(t(this.style[0] == BOARDWALK ? "road.hint_boardwalk" : "road.hint"));
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Style", this.style[0]);
        tag.putInt("Width", this.width[0]);
        tag.putFloat("Smoothing", this.smoothing[0]);
        tag.putBoolean("Slopes", this.slopes);
        tag.putBoolean("Curbs", this.curbs);
        tag.putInt("Lamps", this.lampSpacing[0]);
        tag.putInt("Headroom", this.headroom[0]);
        tag.putInt("Fill", this.fillDepth[0]);
        tag.putFloat("Roughness", this.roughness[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.style[0] = Math.clamp(tag.getIntOr("Style", COBBLESTONE), 0, STYLE_KEYS.length - 1);
        this.width[0] = Math.clamp(tag.getIntOr("Width", 5), 1, 21);
        this.smoothing[0] = tag.getFloatOr("Smoothing", 0.6f);
        this.slopes = tag.getBooleanOr("Slopes", true);
        this.curbs = tag.getBooleanOr("Curbs", true);
        this.lampSpacing[0] = Math.clamp(tag.getIntOr("Lamps", 12), 0, 40);
        this.headroom[0] = Math.clamp(tag.getIntOr("Headroom", 4), 0, 8);
        this.fillDepth[0] = Math.clamp(tag.getIntOr("Fill", 6), 0, 24);
        this.roughness[0] = tag.getFloatOr("Roughness", 0.3f);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
