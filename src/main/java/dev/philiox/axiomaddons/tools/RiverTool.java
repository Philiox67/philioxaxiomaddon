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
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A river along clicked points that follows the terrain: it digs a bed with sloped banks, the water never flows
 * uphill, and where the ground drops it turns into a waterfall with a water curtain, a plunge pool, foam and mist
 * of glass, and rocks around it. Rapids get foam and rocks, calm parts get lily pads, banks get reeds and grass.
 */
public class RiverTool extends PathEditTool {

    private static final String[] BED_KEYS = {"gravel", "sand", "clay", "mud", "mixed", "style"};
    private static final int BED_FROM_STYLE = 5;
    static final String[] STYLE_KEYS = {"classic", "mountain", "swamp", "jungle", "desert", "canyon", "glacier", "meadow",
        "autumn", "mangrove", "mushroom", "braided", "dry", "volcanic", "tropical", "candy", "harvest", "music"};
    private static final int CLASSIC = 0;
    private static final int MOUNTAIN = 1;
    private static final int SWAMP = 2;
    private static final int JUNGLE = 3;
    private static final int DESERT = 4;
    private static final int CANYON = 5;
    private static final int GLACIER = 6;
    private static final int MEADOW = 7;
    private static final int AUTUMN = 8;
    private static final int MANGROVE = 9;
    private static final int MUSHROOM = 10;
    private static final int BRAIDED = 11;
    private static final int DRY = 12;
    private static final int VOLCANIC = 13;
    private static final int TROPICAL = 14;
    private static final int CANDY = 15;
    private static final int HARVEST = 16;
    private static final int MUSIC = 17;
    private static final String[] LIQUID_KEYS = {"water", "frozen", "lava", "chocolate", "caramel", "strawberry", "milk", "jelly", "orange_juice", "tomato_soup"};
    private static final int WATER = 0;
    private static final int FROZEN = 1;
    private static final int LAVA = 2;
    private static final int CHOCOLATE = 3;

    private final int[] width = {4};
    private final int[] depth = {3};
    private final int[] bankWidth = {3};
    private final float[] meander = {0.4f};
    private final int[] style = {CLASSIC};
    private final int[] bed = {BED_FROM_STYLE};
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

        BlockState fluid = this.dry() ? Blocks.AIR.defaultBlockState() : (this.liquid[0] == LAVA ? Blocks.LAVA : Blocks.WATER).defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        List<int[]> waterTops = new ArrayList<>();
        List<Double> waterRadius = new ArrayList<>();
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
                int d = Math.max(1, (int) Math.round((this.depth[0] + this.extraDepth()) * (1 - r * r) + (pool ? 3 : 0)));
                int bottom = level - d;
                // Gravel bars between the channels of a braided river
                if (this.is(BRAIDED) && r > 0.2 && r < 0.85 && Fx.noise(x / 7.0, 0, z / 7.0, seed + 21) > 0.2) {
                    for (int y = Math.max(top, level) + 2; y > bottom; y--) {
                        canvas.set(x, y, z, y <= level ? (y == level && Fx.rand(x, y, z, seed) < 0.3 ? Blocks.SAND : Blocks.GRAVEL).defaultBlockState() : air);
                    }
                    if (Fx.rand(x, level + 1, z, seed + 5) < this.vegetation[0] * 0.3) {
                        canvas.set(x, level + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
                    }
                    continue;
                }
                for (int y = Math.max(top, level) + 2; y > bottom; y--) {
                    canvas.set(x, y, z, y <= level ? this.fluidAt(fluid, x, y, z, seed) : air);
                }
                canvas.set(x, bottom, z, this.bedBlock(x, bottom, z, seed).defaultBlockState());
                waterTops.add(new int[] {x, level, z, bottom, c.sample()});
                waterRadius.add(r);
            } else {
                // Banks slope up from the water
                double allowed = level + (c.distance() - w) * this.bankSlope() + 0.5;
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
                        canvas.set(x, ground, z, this.shoreBlock(Fx.rand(x, ground, z, seed)).defaultBlockState());
                    } else if (this.liquid[0] == LAVA) {
                        canvas.set(x, ground, z, (Fx.rand(x, ground, z, seed) < 0.5 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState());
                    } else if (this.is(CLASSIC) ? g.is(Blocks.DIRT) || g.is(Blocks.STONE) : natural(g)) {
                        canvas.set(x, ground, z, this.bankGround(Fx.rand(x, ground, z, seed + 3)).defaultBlockState());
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
                if (this.dry() || neighbour == null || neighbour.distance() > neighbour.width() || neighbour.level() >= level - 1) {
                    continue;
                }
                int lower = neighbour.level();
                int fx = x + d.getStepX();
                int fz = z + d.getStepZ();
                // Curtain on the lower side, from the lower pool up to the upper water
                for (int y = lower + 1; y <= level; y++) {
                    canvas.set(fx, y, fz, this.fluidAt(fluid, fx, y, fz, seed));
                }
                if (this.waterfallEffects && this.liquid[0] == WATER) {
                    this.fallEffects(canvas, fx, lower, fz, d, level - lower, random);
                }
            }
        }

        // Rapids, rocks, plants
        for (int t = 0; t < waterTops.size(); t++) {
            int[] top = waterTops.get(t);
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
            if (this.candyLiquid()) {
                // Sprinkles and marshmallows on the candy liquid
                double roll = random.nextDouble();
                boolean sweet = this.liquid[0] <= 6;
                if (!sweet) {
                    continue;
                }
                if (roll < this.vegetation[0] * 0.08) {
                    canvas.set(x, level, z, pick(random.nextDouble(), Blocks.RED_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE,
                        Blocks.LIME_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.MAGENTA_CONCRETE).defaultBlockState());
                } else if (roll > 1 - this.vegetation[0] * 0.03) {
                    canvas.setIfFree(x, level + 1, z, (random.nextBoolean() ? Blocks.WHITE_WOOL : Blocks.PINK_WOOL).defaultBlockState());
                }
                continue;
            }
            if (!this.is(CLASSIC)) {
                this.styledWater(canvas, x, level, z, bottom, waterRadius.get(t), rapid, random);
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
        if ((this.liquid[0] == WATER || this.candyLiquid()) && !this.is(CLASSIC)) {
            for (int[] bank : banks) {
                if (canvas.air(bank[0], bank[1] + 1, bank[2])) {
                    this.styledBank(canvas, bank[0], bank[1] + 1, bank[2], bank[3] < 15, random);
                }
            }
        } else if (this.liquid[0] == WATER) {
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
        if (this.bed[0] == BED_FROM_STYLE) {
            return this.styleBed(n, Fx.rand(x, y, z, seed + 12));
        }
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
        boolean changed = TreeTool.combo("river.style", this.style, STYLE_KEYS, "river.style.");
        changed |= TreeTool.combo("river.liquid", this.liquid, LIQUID_KEYS, "river.liquid.");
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
        tag.putInt("Style", this.style[0]);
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
        this.style[0] = Math.clamp(tag.getIntOr("Style", 0), 0, STYLE_KEYS.length - 1);
        this.bed[0] = Math.clamp(tag.getIntOr("Bed", BED_FROM_STYLE), 0, BED_KEYS.length - 1);
        this.liquid[0] = Math.clamp(tag.getIntOr("Liquid", 0), 0, LIQUID_KEYS.length - 1);
        this.vegetation[0] = tag.getFloatOr("Vegetation", 0.5f);
        this.rocks[0] = tag.getFloatOr("Rocks", 0.3f);
        this.waterfallEffects = tag.getBooleanOr("WaterfallEffects", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

    // ---- River types ----

    private boolean is(int style) {
        return this.style[0] == style;
    }

    private boolean dry() {
        return this.is(DRY);
    }

    /** How fast the banks climb: 1.2 is a gentle slope, 5 and more almost a wall. */
    private double bankSlope() {
        return switch (this.style[0]) {
            case MOUNTAIN -> 2.2;
            case CANYON -> 6;
            case SWAMP, MANGROVE, BRAIDED, TROPICAL -> 0.7;
            case GLACIER, VOLCANIC -> 1.8;
            default -> 1.2;
        };
    }

    private int extraDepth() {
        return switch (this.style[0]) {
            case CANYON -> 3;
            case MOUNTAIN, GLACIER -> 1;
            case SWAMP, BRAIDED, MANGROVE -> -1;
            default -> 0;
        };
    }

    private static Block pick(double roll, Block... blocks) {
        return blocks[Math.min(blocks.length - 1, (int) (roll * blocks.length))];
    }

    /** The bed for the "from the river type" setting. */
    private Block styleBed(double n, double roll) {
        return switch (this.style[0]) {
            case MOUNTAIN -> n > 0.2 ? Blocks.COBBLESTONE : n > -0.2 ? Blocks.GRAVEL : pick(roll, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE, Blocks.STONE);
            case SWAMP -> n > 0.1 ? Blocks.MUD : n > -0.3 ? Blocks.CLAY : Blocks.MOSS_BLOCK;
            case JUNGLE -> n > 0 ? Blocks.MUD : n > -0.3 ? Blocks.CLAY : Blocks.ROOTED_DIRT;
            case DESERT, TROPICAL -> n > -0.3 ? Blocks.SAND : Blocks.SANDSTONE;
            case CANYON -> n > 0.1 ? Blocks.RED_SAND : n > -0.3 ? Blocks.GRAVEL : Blocks.TERRACOTTA;
            case GLACIER -> n > 0 ? Blocks.GRAVEL : n > -0.3 ? Blocks.PACKED_ICE : Blocks.STONE;
            case MEADOW -> n > 0 ? Blocks.GRAVEL : n > -0.3 ? Blocks.SAND : Blocks.CLAY;
            case AUTUMN -> n > 0.1 ? Blocks.GRAVEL : n > -0.3 ? Blocks.COARSE_DIRT : Blocks.MOSSY_COBBLESTONE;
            case MANGROVE -> n > -0.2 ? Blocks.MUD : Blocks.MUDDY_MANGROVE_ROOTS;
            case MUSHROOM -> n > 0 ? Blocks.MYCELIUM : n > -0.3 ? Blocks.DIRT : Blocks.GRAVEL;
            case BRAIDED -> n > -0.2 ? Blocks.GRAVEL : Blocks.SAND;
            case DRY -> n > 0.2 ? Blocks.PACKED_MUD : n > -0.2 ? Blocks.COARSE_DIRT : pick(roll, Blocks.GRAVEL, Blocks.MUD, Blocks.DIRT);
            case VOLCANIC -> n > 0.2 ? Blocks.MAGMA_BLOCK : n > -0.2 ? Blocks.BASALT : Blocks.BLACKSTONE;
            case HARVEST -> n > 0.1 ? Blocks.DIRT : n > -0.3 ? Blocks.CLAY : Blocks.GRAVEL;
            case MUSIC -> n > 0.2 ? Blocks.CALCITE : n > -0.2 ? Blocks.AMETHYST_BLOCK : Blocks.SMOOTH_BASALT;
            case CANDY -> n > 0.25 ? Blocks.PINK_CONCRETE_POWDER : n > -0.15 ? Blocks.WHITE_CONCRETE_POWDER : n > -0.4 ? Blocks.LIGHT_BLUE_CONCRETE_POWDER
                : pick(roll, Blocks.RED_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.LIME_CONCRETE, Blocks.MAGENTA_CONCRETE);
            default -> n > 0.3 ? Blocks.GRAVEL : n > -0.1 ? Blocks.SAND : n > -0.4 ? Blocks.CLAY : Blocks.MOSSY_COBBLESTONE;
        };
    }

    /** The ground right at the water's edge. */
    private Block shoreBlock(double roll) {
        return switch (this.style[0]) {
            case MOUNTAIN -> pick(roll, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.ANDESITE);
            case SWAMP -> pick(roll, Blocks.MUD, Blocks.GRASS_BLOCK, Blocks.CLAY);
            case JUNGLE -> pick(roll, Blocks.MUD, Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK);
            case DESERT -> pick(roll, Blocks.SAND, Blocks.SAND, Blocks.SANDSTONE);
            case CANYON -> pick(roll, Blocks.RED_SAND, Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA);
            case GLACIER -> pick(roll, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.GRAVEL);
            case MEADOW -> pick(roll, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GRAVEL);
            case AUTUMN -> pick(roll, Blocks.COARSE_DIRT, Blocks.GRAVEL, Blocks.PODZOL);
            case MANGROVE -> pick(roll, Blocks.MUD, Blocks.MUDDY_MANGROVE_ROOTS);
            case MUSHROOM -> pick(roll, Blocks.MYCELIUM, Blocks.MYCELIUM, Blocks.GRAVEL);
            case BRAIDED -> pick(roll, Blocks.GRAVEL, Blocks.GRAVEL, Blocks.SAND);
            case DRY -> pick(roll, Blocks.COARSE_DIRT, Blocks.PACKED_MUD, Blocks.GRAVEL);
            case VOLCANIC -> pick(roll, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.TUFF);
            case TROPICAL -> Blocks.SAND;
            case CANDY -> pick(roll, Blocks.WHITE_CONCRETE_POWDER, Blocks.WHITE_CONCRETE_POWDER, Blocks.PINK_CONCRETE_POWDER);
            case HARVEST -> pick(roll, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.DIRT_PATH);
            case MUSIC -> roll < 0.7 ? Blocks.WHITE_CONCRETE : Blocks.BLACK_CONCRETE;
            default -> roll < 0.5 ? Blocks.SAND : Blocks.GRAVEL;
        };
    }

    /** The top of a cut bank, or null to keep what is there. */
    private Block bankGround(double roll) {
        return switch (this.style[0]) {
            case MOUNTAIN -> roll < 0.6 ? Blocks.GRASS_BLOCK : pick((roll - 0.6) / 0.4, Blocks.STONE, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE);
            case SWAMP -> roll < 0.7 ? Blocks.GRASS_BLOCK : Blocks.MUD;
            case JUNGLE -> roll < 0.8 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK;
            case DESERT -> roll < 0.8 ? Blocks.SAND : Blocks.SANDSTONE;
            case CANYON -> pick(roll, Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.RED_SAND);
            case GLACIER -> roll < 0.75 ? Blocks.SNOW_BLOCK : Blocks.PACKED_ICE;
            case AUTUMN -> roll < 0.7 ? Blocks.GRASS_BLOCK : Blocks.PODZOL;
            case MANGROVE -> roll < 0.6 ? Blocks.MUD : Blocks.GRASS_BLOCK;
            case MUSHROOM -> Blocks.MYCELIUM;
            case DRY -> pick(roll, Blocks.COARSE_DIRT, Blocks.DIRT, Blocks.PACKED_MUD);
            case VOLCANIC -> pick(roll, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.TUFF, Blocks.SMOOTH_BASALT);
            case TROPICAL -> roll < 0.6 ? Blocks.SAND : Blocks.GRASS_BLOCK;
            case HARVEST -> roll < 0.8 ? Blocks.GRASS_BLOCK : Blocks.COARSE_DIRT;
            case MUSIC -> roll < 0.85 ? Blocks.GRASS_BLOCK : Blocks.CALCITE;
            case CANDY -> roll < 0.5 ? Blocks.PINK_CONCRETE_POWDER : roll < 0.8 ? Blocks.WHITE_CONCRETE_POWDER : Blocks.LIGHT_BLUE_CONCRETE_POWDER;
            default -> Blocks.GRASS_BLOCK;
        };
    }

    private static boolean natural(BlockState g) {
        return g.is(Blocks.DIRT) || g.is(Blocks.STONE) || g.is(Blocks.GRASS_BLOCK) || g.is(Blocks.COARSE_DIRT)
            || g.is(Blocks.SAND) || g.is(Blocks.GRAVEL) || g.is(Blocks.PODZOL) || g.is(Blocks.SNOW_BLOCK)
            || g.is(Blocks.PINK_CONCRETE_POWDER) || g.is(Blocks.WHITE_CONCRETE_POWDER) || g.is(Blocks.LIGHT_BLUE_CONCRETE_POWDER);
    }

    /** A two block plant like tall grass or a large fern. */
    private static void tall(Canvas canvas, int x, int y, int z, Block block) {
        if (!canvas.air(x, y, z) || !canvas.air(x, y + 1, z)) {
            return;
        }
        canvas.set(x, y, z, block.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
        canvas.set(x, y + 1, z, block.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
    }

    private static void column(Canvas canvas, int x, int y, int z, Block block, int height) {
        for (int k = 0; k < height && canvas.air(x, y + k, z); k++) {
            canvas.set(x, y + k, z, block.defaultBlockState());
        }
    }

    /** Plants and stones on the banks of the river types other than the classic one. */
    private void styledBank(Canvas canvas, int x, int y, int z, boolean nearWater, Random random) {
        double v = this.vegetation[0];
        double roll = random.nextDouble();
        double r2 = random.nextDouble();
        boolean water = nearWater && this.touchesWater(canvas, x, y - 1, z);
        if (roll < this.rocks[0] * 0.03 * (this.is(MOUNTAIN) ? 3 : 1)) {
            Block rock = switch (this.style[0]) {
                case DESERT -> Blocks.SANDSTONE;
                case CANYON -> Blocks.TERRACOTTA;
                case GLACIER -> Blocks.PACKED_ICE;
                case VOLCANIC -> Blocks.BASALT;
                case CANDY -> pick(r2, Blocks.PINK_WOOL, Blocks.WHITE_WOOL, Blocks.LIGHT_BLUE_WOOL);
                default -> r2 < 0.5 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE;
            };
            column(canvas, x, y, z, rock, 1 + random.nextInt(this.is(MOUNTAIN) ? 2 : 1));
            return;
        }
        if (roll > v) {
            if (this.is(GLACIER)) {
                canvas.setIfFree(x, y, z, Blocks.SNOW.defaultBlockState());
            }
            return;
        }
        roll /= Math.max(0.001, v);
        switch (this.style[0]) {
            case MOUNTAIN -> {
                if (roll < 0.35) {
                    canvas.set(x, y, z, (r2 < 0.5 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState());
                } else if (roll < 0.45) {
                    tall(canvas, x, y, z, Blocks.LARGE_FERN);
                } else if (roll < 0.55) {
                    canvas.set(x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
                }
            }
            case SWAMP -> {
                if (water && roll < 0.25) {
                    canvas.set(x, y, z, Blocks.BIG_DRIPLEAF.defaultBlockState());
                } else if (roll < 0.45) {
                    canvas.set(x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
                } else if (roll < 0.55) {
                    canvas.set(x, y, z, Blocks.BLUE_ORCHID.defaultBlockState());
                } else if (roll < 0.65) {
                    canvas.set(x, y, z, (r2 < 0.5 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState());
                } else if (water && roll < 0.8) {
                    column(canvas, x, y, z, Blocks.SUGAR_CANE, 1 + random.nextInt(3));
                }
            }
            case JUNGLE -> {
                if (roll < 0.2) {
                    column(canvas, x, y, z, Blocks.BAMBOO, 3 + random.nextInt(6));
                } else if (roll < 0.4) {
                    tall(canvas, x, y, z, Blocks.LARGE_FERN);
                } else if (roll < 0.6) {
                    canvas.set(x, y, z, (r2 < 0.5 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState());
                } else if (roll < 0.72) {
                    canvas.set(x, y, z, Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
                } else if (water && roll < 0.85) {
                    column(canvas, x, y, z, Blocks.SUGAR_CANE, 2 + random.nextInt(2));
                }
            }
            case DESERT -> {
                if (water && roll < 0.4) {
                    column(canvas, x, y, z, Blocks.SUGAR_CANE, 1 + random.nextInt(3));
                } else if (roll < 0.55) {
                    canvas.set(x, y, z, Blocks.DEAD_BUSH.defaultBlockState());
                } else if (roll < 0.62 && !nearWater) {
                    column(canvas, x, y, z, Blocks.CACTUS, 1 + random.nextInt(3));
                } else if (roll < 0.75) {
                    canvas.set(x, y, z, Blocks.SHORT_DRY_GRASS.defaultBlockState());
                }
            }
            case CANYON -> {
                if (roll < 0.25) {
                    canvas.set(x, y, z, Blocks.DEAD_BUSH.defaultBlockState());
                } else if (roll < 0.35) {
                    canvas.set(x, y, z, Blocks.SHORT_DRY_GRASS.defaultBlockState());
                }
            }
            case GLACIER -> {
                if (roll < 0.15) {
                    canvas.set(x, y, z, Blocks.SWEET_BERRY_BUSH.defaultBlockState());
                } else {
                    canvas.setIfFree(x, y, z, Blocks.SNOW.defaultBlockState());
                }
            }
            case MEADOW -> {
                if (roll < 0.45) {
                    canvas.set(x, y, z, pick(r2, Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY,
                        Blocks.ALLIUM, Blocks.AZURE_BLUET, Blocks.LILY_OF_THE_VALLEY).defaultBlockState());
                } else if (roll < 0.6) {
                    canvas.set(x, y, z, Blocks.PINK_PETALS.defaultBlockState());
                } else if (roll < 0.72) {
                    tall(canvas, x, y, z, r2 < 0.5 ? Blocks.TALL_GRASS : r2 < 0.75 ? Blocks.LILAC : Blocks.PEONY);
                } else if (water && roll < 0.82) {
                    column(canvas, x, y, z, Blocks.SUGAR_CANE, 1 + random.nextInt(3));
                } else {
                    canvas.set(x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
                }
            }
            case AUTUMN -> {
                if (roll < 0.45) {
                    canvas.set(x, y, z, Blocks.LEAF_LITTER.defaultBlockState());
                } else if (roll < 0.6) {
                    canvas.set(x, y, z, (r2 < 0.5 ? Blocks.BUSH : Blocks.FERN).defaultBlockState());
                } else if (roll < 0.7) {
                    canvas.set(x, y, z, (r2 < 0.5 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState());
                } else if (roll < 0.78) {
                    canvas.set(x, y, z, Blocks.FIREFLY_BUSH.defaultBlockState());
                } else if (roll < 0.85) {
                    canvas.set(x, y, z, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
                }
            }
            case MANGROVE -> {
                if (roll < 0.25) {
                    column(canvas, x, y, z, Blocks.MANGROVE_ROOTS, 1 + random.nextInt(2));
                } else if (roll < 0.45) {
                    canvas.set(x, y, z, Blocks.MANGROVE_PROPAGULE.defaultBlockState());
                } else if (roll < 0.65) {
                    canvas.set(x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
                } else if (roll < 0.75) {
                    canvas.set(x, y, z, Blocks.MANGROVE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
                }
            }
            case MUSHROOM -> {
                if (roll < 0.5) {
                    canvas.set(x, y, z, (r2 < 0.5 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState());
                } else if (roll < 0.58) {
                    // A tiny mushroom: a stem with a cap block
                    column(canvas, x, y, z, Blocks.MUSHROOM_STEM, 1 + random.nextInt(2));
                    int top = y;
                    while (canvas.get(x, top, z).is(Blocks.MUSHROOM_STEM)) {
                        top++;
                    }
                    canvas.setIfFree(x, top, z, (r2 < 0.5 ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK).defaultBlockState());
                }
            }
            case BRAIDED -> {
                if (roll < 0.5) {
                    canvas.set(x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
                } else if (water && roll < 0.7) {
                    column(canvas, x, y, z, Blocks.SUGAR_CANE, 1 + random.nextInt(2));
                } else if (roll < 0.8) {
                    canvas.set(x, y, z, Blocks.BUSH.defaultBlockState());
                }
            }
            case DRY -> {
                if (roll < 0.35) {
                    canvas.set(x, y, z, Blocks.DEAD_BUSH.defaultBlockState());
                } else if (roll < 0.6) {
                    canvas.set(x, y, z, (r2 < 0.5 ? Blocks.SHORT_DRY_GRASS : Blocks.TALL_DRY_GRASS).defaultBlockState());
                }
            }
            case VOLCANIC -> {
                if (roll < 0.1) {
                    canvas.set(x, y, z, Blocks.MAGMA_BLOCK.defaultBlockState());
                } else if (roll < 0.18) {
                    canvas.set(x, y, z, Blocks.DEAD_BUSH.defaultBlockState());
                }
            }
            case CANDY -> this.candyBank(canvas, x, y, z, roll, r2, random);
            case HARVEST -> this.harvestBank(canvas, x, y, z, roll, r2, water, random);
            case MUSIC -> this.musicBank(canvas, x, y, z, roll, r2, random);
            case TROPICAL -> {
                if (water && roll < 0.35) {
                    column(canvas, x, y, z, Blocks.SUGAR_CANE, 2 + random.nextInt(2));
                } else if (roll < 0.5) {
                    column(canvas, x, y, z, Blocks.BAMBOO, 3 + random.nextInt(5));
                } else if (roll < 0.7) {
                    canvas.set(x, y, z, (r2 < 0.5 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState());
                } else if (roll < 0.78) {
                    canvas.set(x, y, z, Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
                }
            }
            default -> {
            }
        }
    }

    /** What grows in and floats on the water of the river types other than the classic one. */
    private void styledWater(Canvas canvas, int x, int level, int z, int bottom, double r, boolean rapid, Random random) {
        double v = this.vegetation[0];
        int deep = level - bottom;
        double roll = random.nextDouble();
        double r2 = random.nextDouble();
        switch (this.style[0]) {
            case MOUNTAIN -> {
                if (roll < this.rocks[0] * 0.08) {
                    column(canvas, x, bottom + 1, z, r2 < 0.5 ? Blocks.MOSSY_COBBLESTONE : Blocks.ANDESITE, deep + 1 + random.nextInt(2));
                } else if (roll < 0.35) {
                    canvas.setIfFree(x, level + 1, z, Blocks.WHITE_STAINED_GLASS_PANE.defaultBlockState());
                }
            }
            case SWAMP -> {
                if (roll < v * 0.35 && canvas.air(x, level + 1, z)) {
                    canvas.set(x, level + 1, z, Blocks.LILY_PAD.defaultBlockState());
                } else if (deep >= 2 && roll < v * 0.6) {
                    canvas.set(x, bottom + 1, z, Blocks.SEAGRASS.defaultBlockState());
                }
            }
            case JUNGLE, TROPICAL -> {
                if (this.is(TROPICAL) && deep >= 2 && roll < v * 0.12) {
                    Block coral = pick(r2, Blocks.TUBE_CORAL, Blocks.BRAIN_CORAL, Blocks.BUBBLE_CORAL, Blocks.FIRE_CORAL,
                        Blocks.HORN_CORAL, Blocks.TUBE_CORAL_FAN, Blocks.BRAIN_CORAL_FAN, Blocks.FIRE_CORAL_FAN);
                    canvas.set(x, bottom + 1, z, coral.defaultBlockState());
                } else if (this.is(TROPICAL) && deep >= 2 && roll < v * 0.2) {
                    canvas.set(x, bottom + 1, z, Blocks.SEA_PICKLE.defaultBlockState()
                        .setValue(BlockStateProperties.PICKLES, 1 + random.nextInt(4)));
                } else if (deep >= 2 && roll < v * 0.45) {
                    canvas.set(x, bottom + 1, z, Blocks.SEAGRASS.defaultBlockState());
                } else if (this.is(JUNGLE) && roll > 1 - v * 0.15 && canvas.air(x, level + 1, z)) {
                    canvas.set(x, level + 1, z, Blocks.LILY_PAD.defaultBlockState());
                }
            }
            case GLACIER -> {
                // Ice floes drifting on the water
                if (Fx.noise(x / 3.0, 0, z / 3.0, this.variant[0] + 31) > 0.25) {
                    canvas.set(x, level, z, (r2 < 0.3 ? Blocks.PACKED_ICE : r2 < 0.4 ? Blocks.BLUE_ICE : Blocks.ICE).defaultBlockState());
                    if (roll < 0.3) {
                        canvas.setIfFree(x, level + 1, z, Blocks.SNOW.defaultBlockState());
                    }
                }
            }
            case MEADOW, AUTUMN -> {
                if (deep >= 2 && roll < v * 0.3) {
                    canvas.set(x, bottom + 1, z, Blocks.SEAGRASS.defaultBlockState());
                } else if (!rapid && roll > 1 - v * 0.1 && canvas.air(x, level + 1, z)) {
                    canvas.set(x, level + 1, z, (this.is(AUTUMN) && r2 < 0.6 ? Blocks.LEAF_LITTER : Blocks.LILY_PAD).defaultBlockState());
                }
            }
            case MANGROVE -> {
                if (r > 0.55 && roll < v * 0.25) {
                    // Roots standing in the water near the edge
                    for (int y = bottom + 1; y <= level + 1 + random.nextInt(2); y++) {
                        canvas.set(x, y, z, Blocks.MANGROVE_ROOTS.defaultBlockState()
                            .setValue(BlockStateProperties.WATERLOGGED, y <= level));
                    }
                } else if (roll > 1 - v * 0.2 && canvas.air(x, level + 1, z)) {
                    canvas.set(x, level + 1, z, Blocks.LILY_PAD.defaultBlockState());
                }
            }
            case MUSHROOM -> {
                if (roll < v * 0.1 && canvas.air(x, level + 1, z)) {
                    canvas.set(x, level + 1, z, Blocks.LILY_PAD.defaultBlockState());
                } else if (deep >= 2 && roll < v * 0.3) {
                    canvas.set(x, bottom + 1, z, Blocks.SEAGRASS.defaultBlockState());
                }
            }
            case DESERT, CANYON, BRAIDED -> {
                if (rapid && roll < 0.2) {
                    canvas.setIfFree(x, level + 1, z, Blocks.WHITE_STAINED_GLASS_PANE.defaultBlockState());
                } else if (deep >= 2 && roll < v * 0.15) {
                    canvas.set(x, bottom + 1, z, Blocks.SEAGRASS.defaultBlockState());
                }
            }
            case HARVEST, MUSIC -> {
                if (this.is(MUSIC) && deep >= 2 && roll < v * 0.12) {
                    canvas.set(x, bottom + 1, z, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
                } else if (deep >= 2 && roll < v * 0.3) {
                    canvas.set(x, bottom + 1, z, Blocks.SEAGRASS.defaultBlockState());
                } else if (!rapid && roll > 1 - v * 0.1 && canvas.air(x, level + 1, z)) {
                    canvas.set(x, level + 1, z, Blocks.LILY_PAD.defaultBlockState());
                }
            }
            case CANDY -> {
                Block gummy = pick(r2, Blocks.RED_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS, Blocks.LIME_STAINED_GLASS,
                    Blocks.YELLOW_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.PINK_STAINED_GLASS);
                if (deep >= 2 && roll < v * 0.2) {
                    // Gummy candy on the bed
                    canvas.set(x, bottom + 1, z, gummy.defaultBlockState());
                } else if (roll > 1 - v * 0.06 && canvas.air(x, level + 1, z)) {
                    // Floating marshmallows
                    canvas.set(x, level, z, (r2 < 0.6 ? Blocks.WHITE_WOOL : Blocks.PINK_WOOL).defaultBlockState());
                } else if (rapid && roll < 0.25) {
                    canvas.setIfFree(x, level + 1, z, pick(r2, Blocks.PINK_STAINED_GLASS_PANE, Blocks.WHITE_STAINED_GLASS_PANE,
                        Blocks.LIGHT_BLUE_STAINED_GLASS_PANE).defaultBlockState());
                }
            }
            case DRY -> {
                // Pebbles and dead bushes in the empty bed
                if (roll < this.rocks[0] * 0.1) {
                    canvas.setIfFree(x, bottom + 1, z, (r2 < 0.5 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE).defaultBlockState());
                } else if (roll < this.rocks[0] * 0.1 + v * 0.06) {
                    canvas.setIfFree(x, bottom + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
                }
            }
            case VOLCANIC -> {
                if (roll < this.rocks[0] * 0.05) {
                    column(canvas, x, bottom + 1, z, Blocks.BASALT, deep + 1 + random.nextInt(2));
                } else if (roll < 0.04) {
                    canvas.setIfFree(x, level + 2 + random.nextInt(3), z, Blocks.WHITE_STAINED_GLASS_PANE.defaultBlockState());
                }
            }
            default -> {
            }
        }
    }


    private boolean candyLiquid() {
        return this.liquid[0] >= CHOCOLATE;
    }

    /** The liquid at a block: water and lava as they are, the candy liquids as solid blocks with swirls. */
    private BlockState fluidAt(BlockState fluid, int x, int y, int z, long seed) {
        if (!this.candyLiquid() || fluid.isAir()) {
            return fluid;
        }
        double n = Fx.noise(x / 5.0, y / 3.0, z / 5.0, seed + 41);
        Block block = switch (this.liquid[0]) {
            case CHOCOLATE -> n > 0.35 ? Blocks.BROWN_TERRACOTTA : n < -0.55 ? Blocks.BROWN_CONCRETE_POWDER : Blocks.BROWN_CONCRETE;
            case 4 -> n > 0.3 ? Blocks.ORANGE_TERRACOTTA : n < -0.5 ? Blocks.ORANGE_CONCRETE : Blocks.HONEY_BLOCK;
            case 5 -> n > 0.35 ? Blocks.WHITE_CONCRETE : n < -0.5 ? Blocks.RED_CONCRETE : Blocks.PINK_CONCRETE;
            case 6 -> n > 0.4 ? Blocks.SNOW_BLOCK : Blocks.WHITE_CONCRETE;
            case 8 -> n > 0.3 ? Blocks.YELLOW_CONCRETE : n < -0.45 ? Blocks.ORANGE_TERRACOTTA : Blocks.ORANGE_CONCRETE;
            case 9 -> n > 0.3 ? Blocks.ORANGE_TERRACOTTA : n < -0.45 ? Blocks.RED_CONCRETE : Blocks.RED_TERRACOTTA;
            default -> n > 0.25 ? Blocks.RED_STAINED_GLASS : n > -0.1 ? Blocks.ORANGE_STAINED_GLASS : n > -0.4 ? Blocks.LIME_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS;
        };
        return block.defaultBlockState();
    }

    /** Candy canes, lollipops, gumdrops, cotton candy bushes and cakes on the banks of the candy river. */
    private void candyBank(Canvas canvas, int x, int y, int z, double roll, double r2, Random random) {
        if (roll < 0.12) {
            int height = 3 + random.nextInt(3);
            for (int k = 0; k < height && canvas.air(x, y + k, z); k++) {
                canvas.set(x, y + k, z, ((k & 1) == 0 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE).defaultBlockState());
            }
            // The hook at the top
            Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(net.minecraft.util.RandomSource.create(random.nextLong()));
            int hx = x + d.getStepX();
            int hz = z + d.getStepZ();
            canvas.setIfFree(hx, y + height, hz, ((height & 1) == 0 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE).defaultBlockState());
            canvas.setIfFree(hx, y + height - 1, hz, ((height & 1) == 0 ? Blocks.WHITE_CONCRETE : Blocks.RED_CONCRETE).defaultBlockState());
        } else if (roll < 0.22) {
            int stick = 2 + random.nextInt(2);
            column(canvas, x, y, z, Blocks.END_ROD, stick);
            canvas.setIfFree(x, y + stick, z, pick(r2, Blocks.MAGENTA_GLAZED_TERRACOTTA, Blocks.PINK_GLAZED_TERRACOTTA,
                Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA, Blocks.YELLOW_GLAZED_TERRACOTTA).defaultBlockState());
        } else if (roll < 0.35) {
            canvas.set(x, y, z, pick(r2, Blocks.RED_STAINED_GLASS, Blocks.LIME_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS,
                Blocks.PURPLE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS).defaultBlockState());
        } else if (roll < 0.45) {
            Block wool = r2 < 0.5 ? Blocks.PINK_WOOL : r2 < 0.8 ? Blocks.LIGHT_BLUE_WOOL : Blocks.MAGENTA_WOOL;
            canvas.set(x, y, z, wool.defaultBlockState());
            if (random.nextBoolean()) {
                canvas.setIfFree(x, y + 1, z, wool.defaultBlockState());
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (random.nextDouble() < 0.4) {
                    canvas.setIfFree(x + d.getStepX(), y, z + d.getStepZ(), wool.defaultBlockState());
                }
            }
        } else if (roll < 0.52) {
            canvas.set(x, y, z, Blocks.CAKE.defaultBlockState());
        } else if (roll < 0.7) {
            canvas.set(x, y, z, Blocks.PINK_PETALS.defaultBlockState()
                .setValue(BlockStateProperties.FLOWER_AMOUNT, 1 + random.nextInt(4)));
        } else if (roll < 0.78) {
            canvas.set(x, y, z, pick(r2, Blocks.PINK_CANDLE, Blocks.WHITE_CANDLE, Blocks.LIGHT_BLUE_CANDLE).defaultBlockState());
        }
    }

    /** Pumpkins, melons, hay, crops on farmland and sunflowers on the banks of the harvest river. */
    private void harvestBank(Canvas canvas, int x, int y, int z, double roll, double r2, boolean water, Random random) {
        if (roll < 0.1) {
            canvas.set(x, y, z, (r2 < 0.6 ? Blocks.PUMPKIN : Blocks.MELON).defaultBlockState());
        } else if (roll < 0.18) {
            column(canvas, x, y, z, Blocks.HAY_BLOCK, 1 + random.nextInt(2));
        } else if (roll < 0.5) {
            // A crop on farmland, wet when the river is next to it
            Block crop = pick(r2, Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS);
            canvas.set(x, y - 1, z, Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7));
            BlockState state = crop.defaultBlockState();
            if (state.hasProperty(BlockStateProperties.AGE_7)) {
                state = state.setValue(BlockStateProperties.AGE_7, 4 + random.nextInt(4));
            } else if (state.hasProperty(BlockStateProperties.AGE_3)) {
                state = state.setValue(BlockStateProperties.AGE_3, 2 + random.nextInt(2));
            }
            canvas.set(x, y, z, state);
        } else if (roll < 0.58) {
            tall(canvas, x, y, z, Blocks.SUNFLOWER);
        } else if (roll < 0.62) {
            canvas.set(x, y, z, (r2 < 0.5 ? Blocks.COMPOSTER : Blocks.BARREL).defaultBlockState());
        } else if (water && roll < 0.72) {
            column(canvas, x, y, z, Blocks.SUGAR_CANE, 1 + random.nextInt(3));
        } else if (roll < 0.85) {
            canvas.set(x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
        }
    }

    /** Note blocks, jukeboxes, bells and amethyst on the banks of the music river. */
    private void musicBank(Canvas canvas, int x, int y, int z, double roll, double r2, Random random) {
        if (roll < 0.12) {
            column(canvas, x, y, z, Blocks.NOTE_BLOCK, 1 + random.nextInt(3));
        } else if (roll < 0.17) {
            canvas.set(x, y, z, Blocks.JUKEBOX.defaultBlockState());
        } else if (roll < 0.3) {
            canvas.set(x, y, z, pick(r2, Blocks.AMETHYST_CLUSTER, Blocks.LARGE_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD).defaultBlockState());
        } else if (roll < 0.34) {
            canvas.set(x, y, z, Blocks.AMETHYST_BLOCK.defaultBlockState());
            canvas.setIfFree(x, y + 1, z, Blocks.AMETHYST_CLUSTER.defaultBlockState());
        } else if (roll < 0.37) {
            canvas.set(x, y, z, Blocks.BELL.defaultBlockState());
        } else if (roll < 0.6) {
            canvas.set(x, y, z, pick(r2, Blocks.ALLIUM, Blocks.CORNFLOWER, Blocks.LILY_OF_THE_VALLEY, Blocks.SHORT_GRASS).defaultBlockState());
        }
    }
}
