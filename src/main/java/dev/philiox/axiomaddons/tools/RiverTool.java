package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A river along clicked points that follows the terrain: it digs a bed with sloped banks, the water never flows
 * uphill, and where the ground drops it turns into a waterfall with a water curtain, a plunge pool, foam and mist
 * of glass, and rocks around it. Rapids get foam and rocks, calm parts get lily pads, banks get reeds and grass.
 */
public class RiverTool extends PathEditTool {

    private static final String[] BED_KEYS = {"gravel", "sand", "clay", "mud", "mixed"};
    private static final String[] LIQUID_KEYS = {"water", "frozen", "lava"};
    private static final int WATER = 0;
    private static final int FROZEN = 1;
    private static final int LAVA = 2;

    private final int[] width = {4};
    private final int[] depth = {3};
    private final int[] bankWidth = {3};
    private final float[] meander = {0.4f};
    private final int[] bed = {4};
    private final int[] liquid = {WATER};
    private final float[] vegetation = {0.5f};
    private final float[] rocks = {0.3f};
    private boolean waterfallEffects = true;
    private final int[] variant = {1};

    /** For every column: distance to the river middle, water level and the sample index. */
    private record Column(double distance, int level, int sample, double width) {
    }

    @Override
    protected String id() {
        return "river";
    }

    @Override
    public String name() {
        return t("tool.river");
    }

    @Override
    public char iconChar() {
        return AddonIcons.RIVER;
    }

    @Override
    protected String historyKey() {
        return "history.river";
    }

    private int surface(Canvas canvas, int x, int fromY, int z) {
        for (int y = fromY + 24; y > fromY - 48; y--) {
            if (canvas.solid(x, y, z) && !canvas.solid(x, y + 1, z)) {
                return y;
            }
        }
        return fromY;
    }

    @Override
    protected void build(Canvas canvas, List<Point> points) {
        Random random = new Random(this.variant[0] * 977L);
        long seed = this.variant[0];
        List<double[]> path = curve(points, 0.5);
        int n = path.size();
        if (n < 2) {
            return;
        }
        // Meander sideways and find the ground under every sample
        double[] levels = new double[n];
        int[] water = new int[n];
        double[] widths = new double[n];
        for (int i = 0; i < n; i++) {
            double[] p = path.get(i);
            double[] next = path.get(Math.min(n - 1, i + 1));
            double[] prev = path.get(Math.max(0, i - 1));
            double dx = next[0] - prev[0];
            double dz = next[2] - prev[2];
            double l = Math.max(0.001, Math.sqrt(dx * dx + dz * dz));
            double side = Fx.noise(i * 0.02, 0, 0, seed) * this.meander[0] * this.width[0] * 3;
            p[0] += -dz / l * side;
            p[2] += dx / l * side;
            levels[i] = this.surface(canvas, (int) Math.floor(p[0]), (int) Math.floor(p[1]), (int) Math.floor(p[2]));
            widths[i] = Math.max(1, this.width[0] * (0.8 + 0.4 * (0.5 + 0.5 * Fx.noise(i * 0.03, 3, 0, seed))));
        }
        // Water level: one below the ground, but never higher than upstream
        int current = (int) levels[0] - 1;
        for (int i = 0; i < n; i++) {
            current = Math.min(current, (int) levels[i] - 1);
            water[i] = current;
        }

        // Nearest sample for every column around the river
        Long2ObjectOpenHashMap<Column> columns = new Long2ObjectOpenHashMap<>();
        int reachAll = (int) Math.ceil(this.width[0] * 1.3 + this.bankWidth[0] + 2);
        for (int i = 0; i < n; i++) {
            double[] p = path.get(i);
            double w = widths[i];
            int reach = (int) Math.ceil(w + this.bankWidth[0] + 1);
            for (int ox = -reach; ox <= reach; ox++) {
                for (int oz = -reach; oz <= reach; oz++) {
                    int x = (int) Math.floor(p[0]) + ox;
                    int z = (int) Math.floor(p[2]) + oz;
                    double d = Math.sqrt((x + 0.5 - p[0]) * (x + 0.5 - p[0]) + (z + 0.5 - p[2]) * (z + 0.5 - p[2]));
                    if (d > w + this.bankWidth[0] + 0.5 || d > reachAll) {
                        continue;
                    }
                    long key = BlockPos.asLong(x, 0, z);
                    Column old = columns.get(key);
                    if (old == null || d < old.distance()) {
                        columns.put(key, new Column(d, water[i], i, w));
                    }
                }
            }
        }

        BlockState fluid = (this.liquid[0] == LAVA ? Blocks.LAVA : Blocks.WATER).defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        List<int[]> waterTops = new ArrayList<>();
        List<int[]> banks = new ArrayList<>();
        for (Long2ObjectOpenHashMap.Entry<Column> entry : columns.long2ObjectEntrySet()) {
            int x = BlockPos.getX(entry.getLongKey());
            int z = BlockPos.getZ(entry.getLongKey());
            Column c = entry.getValue();
            int level = c.level();
            int top = this.surface(canvas, x, level + 1, z);
            boolean pool = this.isFallBottom(water, c.sample());
            double w = c.width() * (pool ? 1.5 : 1);
            if (c.distance() <= w) {
                double r = c.distance() / w;
                int d = Math.max(1, (int) Math.round(this.depth[0] * (1 - r * r) + (pool ? 3 : 0)));
                int bottom = level - d;
                for (int y = Math.max(top, level) + 2; y > bottom; y--) {
                    canvas.set(x, y, z, y <= level ? fluid : air);
                }
                canvas.set(x, bottom, z, this.bedBlock(x, bottom, z, seed).defaultBlockState());
                waterTops.add(new int[] {x, level, z, bottom, c.sample()});
            } else {
                // Banks slope up from the water
                double allowed = level + (c.distance() - w) * 1.2 + 0.5;
                boolean cut = false;
                for (int y = top; y > allowed; y--) {
                    if (canvas.solid(x, y, z)) {
                        canvas.set(x, y, z, air);
                        cut = true;
                    }
                }
                int ground = this.surface(canvas, x, level + 1, z);
                if (cut || c.distance() - w < 1.5) {
                    BlockState g = canvas.get(x, ground, z);
                    if (c.distance() - w < 1.5 && this.liquid[0] != LAVA) {
                        canvas.set(x, ground, z, (Fx.rand(x, ground, z, seed) < 0.5 ? Blocks.SAND : Blocks.GRAVEL).defaultBlockState());
                    } else if (this.liquid[0] == LAVA) {
                        canvas.set(x, ground, z, (Fx.rand(x, ground, z, seed) < 0.5 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState());
                    } else if (g.is(Blocks.DIRT) || g.is(Blocks.STONE)) {
                        canvas.set(x, ground, z, Blocks.GRASS_BLOCK.defaultBlockState());
                    }
                }
                banks.add(new int[] {x, ground, z, (int) Math.round((c.distance() - w) * 10)});
            }
        }

        // Waterfalls: water curtains where the level drops, then pool, foam, mist and rocks
        for (int[] top : waterTops) {
            int x = top[0];
            int level = top[1];
            int z = top[2];
            for (Direction d : Direction.Plane.HORIZONTAL) {
                Column neighbour = columns.get(BlockPos.asLong(x + d.getStepX(), 0, z + d.getStepZ()));
                if (neighbour == null || neighbour.distance() > neighbour.width() || neighbour.level() >= level - 1) {
                    continue;
                }
                int lower = neighbour.level();
                int fx = x + d.getStepX();
                int fz = z + d.getStepZ();
                // Curtain on the lower side, from the lower pool up to the upper water
                for (int y = lower + 1; y <= level; y++) {
                    canvas.set(fx, y, fz, fluid);
                }
                if (this.waterfallEffects && this.liquid[0] == WATER) {
                    this.fallEffects(canvas, fx, lower, fz, d, level - lower, random);
                }
            }
        }

        // Rapids, rocks, plants
        for (int[] top : waterTops) {
            int x = top[0];
            int level = top[1];
            int z = top[2];
            int bottom = top[3];
            int sample = top[4];
            boolean rapid = sample > 0 && sample < n - 1 && water[Math.max(0, sample - 4)] - water[Math.min(n - 1, sample + 4)] == 1;
            if (this.liquid[0] == FROZEN) {
                canvas.set(x, level, z, (Fx.rand(x, level, z, seed) < 0.15 ? Blocks.PACKED_ICE : Blocks.ICE).defaultBlockState());
                if (Fx.rand(x, level + 1, z, seed) < 0.3) {
                    canvas.setIfFree(x, level + 1, z, Blocks.SNOW.defaultBlockState());
                }
                continue;
            }
            if (this.liquid[0] == LAVA) {
                if (random.nextDouble() < 0.02) {
                    canvas.setIfFree(x, level + 2 + random.nextInt(3), z, Blocks.GRAY_STAINED_GLASS_PANE.defaultBlockState());
                }
                continue;
            }
            double roll = random.nextDouble();
            if (rapid && roll < 0.25) {
                canvas.setIfFree(x, level + 1, z, Blocks.WHITE_STAINED_GLASS_PANE.defaultBlockState());
            }
            if (roll < this.rocks[0] * (rapid ? 0.08 : 0.015)) {
                // A rock sticking out of the water
                int height = 1 + random.nextInt(2);
                for (int y = bottom + 1; y <= level + height; y++) {
                    canvas.set(x, y, z, (random.nextBoolean() ? Blocks.MOSSY_COBBLESTONE : Blocks.ANDESITE).defaultBlockState());
                }
                continue;
            }
            int deep = level - bottom;
            roll = random.nextDouble();
            if (deep >= 3 && roll < this.vegetation[0] * 0.08) {
                int kelp = 1 + random.nextInt(deep - 1);
                for (int k = 1; k <= kelp; k++) {
                    canvas.set(x, bottom + k, z, (k == kelp ? Blocks.KELP : Blocks.KELP_PLANT).defaultBlockState());
                }
            } else if (deep >= 2 && roll < this.vegetation[0] * 0.35) {
                canvas.set(x, bottom + 1, z, Blocks.SEAGRASS.defaultBlockState());
            } else if (!rapid && roll > 1 - this.vegetation[0] * 0.08 && canvas.air(x, level + 1, z)) {
                canvas.set(x, level + 1, z, Blocks.LILY_PAD.defaultBlockState());
            }
        }
        if (this.liquid[0] == WATER) {
            for (int[] bank : banks) {
                int x = bank[0];
                int y = bank[1] + 1;
                int z = bank[2];
                double roll = random.nextDouble();
                boolean nearWater = bank[3] < 15;
                if (!canvas.air(x, y, z)) {
                    continue;
                }
                if (nearWater && roll < this.vegetation[0] * 0.3 && this.touchesWater(canvas, x, y - 1, z)) {
                    int cane = 1 + random.nextInt(3);
                    for (int k = 0; k < cane && canvas.air(x, y + k, z); k++) {
                        canvas.set(x, y + k, z, Blocks.SUGAR_CANE.defaultBlockState());
                    }
                } else if (roll < this.vegetation[0] * 0.5) {
                    canvas.set(x, y, z, (random.nextDouble() < 0.7 ? Blocks.SHORT_GRASS : Blocks.FERN).defaultBlockState());
                } else if (roll < this.vegetation[0] * 0.5 + this.rocks[0] * 0.03) {
                    canvas.set(x, y, z, (random.nextBoolean() ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState());
                }
            }
        }
    }

    private boolean touchesWater(Canvas canvas, int x, int y, int z) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (canvas.get(x + d.getStepX(), y, z + d.getStepZ()).is(Blocks.WATER)) {
                return true;
            }
        }
        return false;
    }

    /** True if a sample is just below a drop of 2 or more, where a plunge pool belongs. */
    private boolean isFallBottom(int[] water, int sample) {
        for (int k = 1; k <= 6; k++) {
            if (sample - k >= 0 && water[sample - k] - water[sample] >= 2) {
                return true;
            }
        }
        return false;
    }

    private Block bedBlock(int x, int y, int z, long seed) {
        if (this.liquid[0] == LAVA) {
            return Blocks.MAGMA_BLOCK;
        }
        double n = Fx.noise(x / 4.0, y / 4.0, z / 4.0, seed + 11);
        return switch (this.bed[0]) {
            case 0 -> Blocks.GRAVEL;
            case 1 -> Blocks.SAND;
            case 2 -> Blocks.CLAY;
            case 3 -> Blocks.MUD;
            default -> n > 0.3 ? Blocks.GRAVEL : n > -0.1 ? Blocks.SAND : n > -0.4 ? Blocks.CLAY : Blocks.MOSSY_COBBLESTONE;
        };
    }

    /** Foam at the foot of a waterfall, mist rising and a spray curtain of glass, boulders around the pool. */
    private void fallEffects(Canvas canvas, int x, int pool, int z, Direction d, int height, Random random) {
        int r = 2 + height / 3;
        for (int ox = -r; ox <= r; ox++) {
            for (int oz = -r; oz <= r; oz++) {
                double dist = Math.sqrt(ox * ox + oz * oz) / r;
                if (dist > 1) {
                    continue;
                }
                int px = x + ox + d.getStepX() * r / 2;
                int pz = z + oz + d.getStepZ() * r / 2;
                // Foam right on the water
                if (random.nextDouble() < 0.55 * (1 - dist)) {
                    canvas.setIfFree(px, pool + 1, pz, Blocks.WHITE_STAINED_GLASS_PANE.defaultBlockState());
                }
                // Mist rising, thinner higher up
                for (int k = 2; k < 2 + height * 0.8; k++) {
                    if (random.nextDouble() < 0.18 * (1 - dist) * (1 - k / (height + 2.0))) {
                        canvas.setIfFree(px, pool + k, pz, (random.nextDouble() < 0.25 ? Blocks.WHITE_STAINED_GLASS : Blocks.WHITE_STAINED_GLASS_PANE).defaultBlockState());
                    }
                }
            }
        }
        // Spray in front of the curtain
        for (int y = pool + 1; y <= pool + height; y++) {
            if (random.nextDouble() < 0.35) {
                canvas.setIfFree(x + d.getStepX(), y, z + d.getStepZ(), (random.nextBoolean() ? Blocks.LIGHT_BLUE_STAINED_GLASS_PANE : Blocks.WHITE_STAINED_GLASS_PANE).defaultBlockState());
            }
        }
        // Boulders around the pool edge
        int boulders = 2 + height / 4;
        for (int i = 0; i < boulders; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            int bx = x + (int) Math.round(Math.cos(a) * (r + 1));
            int bz = z + (int) Math.round(Math.sin(a) * (r + 1));
            for (int y = pool + 3; y > pool - 3; y--) {
                if (canvas.solid(bx, y - 1, bz) && canvas.free(bx, y, bz)) {
                    canvas.set(bx, y, bz, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                    canvas.setIfFree(bx, y + 1, bz, (random.nextBoolean() ? Blocks.MOSS_CARPET : Blocks.MOSSY_COBBLESTONE_SLAB).defaultBlockState());
                    break;
                }
            }
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("river.liquid", this.liquid, LIQUID_KEYS, "river.liquid.");
        changed |= ImGui.sliderInt(t("river.width"), this.width, 1, 24);
        changed |= ImGui.sliderInt(t("river.depth"), this.depth, 1, 10);
        changed |= ImGui.sliderInt(t("river.bank_width"), this.bankWidth, 0, 12);
        changed |= ImGui.sliderFloat(t("river.meander"), this.meander, 0.0f, 1.0f, "%.2f");
        changed |= TreeTool.combo("river.bed", this.bed, BED_KEYS, "river.bed.");
        changed |= ImGui.sliderFloat(t("river.vegetation"), this.vegetation, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("river.rocks"), this.rocks, 0.0f, 1.0f, "%.2f");
        if (ImGui.checkbox(t("river.waterfall_effects"), this.waterfallEffects)) {
            this.waterfallEffects = !this.waterfallEffects;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        ImGui.textWrapped(t("river.hint"));
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Width", this.width[0]);
        tag.putInt("Depth", this.depth[0]);
        tag.putInt("BankWidth", this.bankWidth[0]);
        tag.putFloat("Meander", this.meander[0]);
        tag.putInt("Bed", this.bed[0]);
        tag.putInt("Liquid", this.liquid[0]);
        tag.putFloat("Vegetation", this.vegetation[0]);
        tag.putFloat("Rocks", this.rocks[0]);
        tag.putBoolean("WaterfallEffects", this.waterfallEffects);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.width[0] = Math.clamp(tag.getIntOr("Width", 4), 1, 24);
        this.depth[0] = Math.clamp(tag.getIntOr("Depth", 3), 1, 10);
        this.bankWidth[0] = Math.clamp(tag.getIntOr("BankWidth", 3), 0, 12);
        this.meander[0] = tag.getFloatOr("Meander", 0.4f);
        this.bed[0] = Math.clamp(tag.getIntOr("Bed", 4), 0, BED_KEYS.length - 1);
        this.liquid[0] = Math.clamp(tag.getIntOr("Liquid", 0), 0, LIQUID_KEYS.length - 1);
        this.vegetation[0] = tag.getFloatOr("Vegetation", 0.5f);
        this.rocks[0] = tag.getFloatOr("Rocks", 0.3f);
        this.waterfallEffects = tag.getBooleanOr("WaterfallEffects", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
