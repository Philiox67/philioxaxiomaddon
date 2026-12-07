package dev.philiox.axiomaddons.tools;

import dev.philiox.axiomaddons.ShapeSmoothing;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Random;

/**
 * Portals in many shapes and styles: a frame around a swirling glass membrane (or real nether portal blocks),
 * with steps, flanking pillars, floating fragments, a rune circle, energy streaming out of the portal and the
 * ground around it turning into the other world. A ruin slider breaks the frame apart.
 */
public final class PortalGenerator {

    public static final String[] SHAPE_KEYS = {"rectangle", "round", "arch", "gothic", "oval", "hexagon", "diamond", "star", "keyhole", "rift"};
    public static final int RECTANGLE = 0;
    public static final int ROUND = 1;
    public static final int ARCH = 2;
    public static final int GOTHIC = 3;
    public static final int OVAL = 4;
    public static final int HEXAGON = 5;
    public static final int DIAMOND = 6;
    public static final int STAR = 7;
    public static final int KEYHOLE = 8;
    public static final int RIFT = 9;

    public static final String[] STYLE_KEYS = {"nether", "end", "ancient", "arcane", "frost", "inferno", "nature", "void", "crystal", "tech"};
    public static final int NETHER = 0;
    public static final int END = 1;
    public static final int ANCIENT = 2;
    public static final int ARCANE = 3;
    public static final int FROST = 4;
    public static final int INFERNO = 5;
    public static final int NATURE = 6;
    public static final int VOID = 7;
    public static final int CRYSTAL = 8;
    public static final int TECH = 9;

    public static final String[] MEMBRANE_KEYS = {"swirl", "portal_blocks", "open"};
    public static final int SWIRL = 0;
    public static final int PORTAL_BLOCKS = 1;
    public static final int OPEN = 2;

    // Settings
    public int shape = ROUND;
    public int style = NETHER;
    public int membrane = SWIRL;
    public int width = 9;
    public int height = 13;
    public int thickness = 2;
    public int depth = 1;
    public int arms = 3;
    public int colour = 0;
    public int steps = 1;
    public boolean pillars = true;
    public int fragments = 12;
    public boolean runes = true;
    public int energy = 20;
    public int corruption = 10;
    public float ruin = 0f;
    public long seed = 1;

    private record Palette(Block frame, Block frame2, Block accent, Block glow, Block[] membrane, Block particle, Block base,
                           Block[] ground, Block[] decor) {
    }

    private Palette palette() {
        return switch (this.style) {
            case END -> new Palette(Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.PURPUR_PILLAR, Blocks.END_ROD,
                new Block[] {Blocks.BLACK_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS, Blocks.LIME_STAINED_GLASS},
                Blocks.WHITE_STAINED_GLASS_PANE, Blocks.END_STONE_BRICKS,
                new Block[] {Blocks.END_STONE, Blocks.END_STONE, Blocks.END_STONE_BRICKS, Blocks.OBSIDIAN},
                new Block[] {Blocks.CHORUS_FLOWER, Blocks.END_ROD});
            case ANCIENT -> new Palette(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS, Blocks.SEA_LANTERN,
                new Block[] {Blocks.CYAN_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS},
                Blocks.LIGHT_BLUE_STAINED_GLASS_PANE, Blocks.STONE_BRICKS,
                new Block[] {Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.GRASS_BLOCK},
                new Block[] {Blocks.MOSS_CARPET, Blocks.FERN});
            case ARCANE -> {
                Fx.Colour c = Fx.colour(this.colour, 0);
                Fx.Colour c2 = Fx.colour(this.colour, 3);
                yield new Palette(Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.CHISELED_DEEPSLATE, c.glow(),
                    new Block[] {c.glass(), c.light(), c2.glass(), Blocks.WHITE_STAINED_GLASS}, c.pane(), Blocks.POLISHED_DEEPSLATE,
                    new Block[] {Blocks.DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE, Blocks.CRACKED_DEEPSLATE_TILES, c.core()},
                    new Block[] {Blocks.AMETHYST_CLUSTER, Blocks.SOUL_LANTERN});
            }
            case FROST -> new Palette(Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK, Blocks.SEA_LANTERN,
                new Block[] {Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS, Blocks.GLASS},
                Blocks.WHITE_STAINED_GLASS_PANE, Blocks.PACKED_ICE,
                new Block[] {Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW, Blocks.ICE, Blocks.PACKED_ICE},
                new Block[] {Blocks.SNOW, Blocks.SNOW});
            case INFERNO -> new Palette(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.GILDED_BLACKSTONE, Blocks.MAGMA_BLOCK, Blocks.SHROOMLIGHT,
                new Block[] {Blocks.ORANGE_STAINED_GLASS, Blocks.RED_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS},
                Blocks.ORANGE_STAINED_GLASS_PANE, Blocks.POLISHED_BLACKSTONE_BRICKS,
                new Block[] {Blocks.MAGMA_BLOCK, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.NETHERRACK},
                new Block[] {Blocks.FIRE, Blocks.FIRE});
            case NATURE -> new Palette(Blocks.OAK_WOOD, Blocks.MOSSY_COBBLESTONE, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.SHROOMLIGHT,
                new Block[] {Blocks.LIME_STAINED_GLASS, Blocks.GREEN_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS},
                Blocks.LIME_STAINED_GLASS_PANE, Blocks.MOSSY_COBBLESTONE,
                new Block[] {Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.ROOTED_DIRT, Blocks.MOSS_BLOCK},
                new Block[] {Blocks.AZURE_BLUET, Blocks.ALLIUM, Blocks.SHORT_GRASS, Blocks.MOSS_CARPET});
            case VOID -> new Palette(Blocks.POLISHED_BLACKSTONE, Blocks.SCULK, Blocks.CRYING_OBSIDIAN, Blocks.SCULK_CATALYST,
                new Block[] {Blocks.BLACK_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS, Blocks.BLACK_STAINED_GLASS},
                Blocks.BLACK_STAINED_GLASS_PANE, Blocks.POLISHED_BLACKSTONE,
                new Block[] {Blocks.SCULK, Blocks.SCULK, Blocks.DEEPSLATE, Blocks.BLACKSTONE},
                new Block[] {Blocks.SCULK_SENSOR, Blocks.SCULK_SHRIEKER});
            case CRYSTAL -> new Palette(Blocks.AMETHYST_BLOCK, Blocks.CALCITE, Blocks.BUDDING_AMETHYST, Blocks.PEARLESCENT_FROGLIGHT,
                new Block[] {Blocks.PURPLE_STAINED_GLASS, Blocks.MAGENTA_STAINED_GLASS, Blocks.PINK_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS},
                Blocks.MAGENTA_STAINED_GLASS_PANE, Blocks.CALCITE,
                new Block[] {Blocks.CALCITE, Blocks.AMETHYST_BLOCK, Blocks.SMOOTH_BASALT, Blocks.CALCITE},
                new Block[] {Blocks.AMETHYST_CLUSTER, Blocks.LARGE_AMETHYST_BUD});
            case TECH -> new Palette(Blocks.CUT_COPPER, Blocks.EXPOSED_CUT_COPPER, Blocks.IRON_BLOCK, Blocks.REDSTONE_LAMP,
                new Block[] {Blocks.CYAN_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS},
                Blocks.CYAN_STAINED_GLASS_PANE, Blocks.SMOOTH_STONE,
                new Block[] {Blocks.SMOOTH_STONE, Blocks.POLISHED_ANDESITE, Blocks.WEATHERED_CUT_COPPER, Blocks.SMOOTH_STONE},
                new Block[] {Blocks.LIGHTNING_ROD, Blocks.IRON_CHAIN});
            default -> new Palette(Blocks.OBSIDIAN, Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.SHROOMLIGHT,
                new Block[] {Blocks.PURPLE_STAINED_GLASS, Blocks.MAGENTA_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.PINK_STAINED_GLASS},
                Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.BLACKSTONE,
                new Block[] {Blocks.NETHERRACK, Blocks.NETHERRACK, Blocks.MAGMA_BLOCK, Blocks.CRIMSON_NYLIUM},
                new Block[] {Blocks.FIRE, Blocks.CRIMSON_ROOTS});
        };
    }

    private LiveEditTool.Canvas canvas;
    private boolean alongX;
    private int cx;
    private int cz;
    private int baseY;
    private Random random;

    /**
     * @param alongX true if the portal plane spans the x axis (the viewer looks along z)
     */
    public void generate(LiveEditTool.Canvas canvas, int ax, int ay, int az, boolean alongX) {
        this.canvas = canvas;
        this.alongX = alongX;
        this.cx = ax;
        this.cz = az;
        this.random = new Random(this.seed * 7919L + this.style * 131L + this.shape);
        Palette p = this.palette();

        int w = Math.max(3, this.width);
        int h = Math.max(3, this.height);
        int t = Math.max(1, this.thickness);
        this.baseY = ay + 1 + this.steps;
        int halfU = w / 2 + t + 1;
        int maxV = h + 2 * t + 1;

        if (this.corruption > 0) {
            this.corrupt(p, ay, Math.max(this.corruption, halfU));
        }
        if (this.steps > 0) {
            this.plinth(p, ay, halfU);
        }

        // Shape mask in the plane: v = 0 is the bottom of the opening
        boolean[][] inside = new boolean[2 * halfU + 1][maxV + 2 * t + 1];
        int offV = t;
        for (int u = -halfU; u <= halfU; u++) {
            for (int v = -t; v <= maxV; v++) {
                inside[u + halfU][v + offV] = this.inside(u, v, w, h);
            }
        }
        for (int u = -halfU; u <= halfU; u++) {
            for (int v = -t; v <= maxV; v++) {
                boolean in = inside[u + halfU][v + offV];
                int y = this.baseY + t + v;
                if (in) {
                    this.membrane(p, u, y, v, w, h);
                    continue;
                }
                // Frame: outside the opening but within the thickness of it
                double best = Double.MAX_VALUE;
                for (int du = -t; du <= t; du++) {
                    for (int dv = -t; dv <= t; dv++) {
                        int iu = u + du + halfU;
                        int iv = v + dv + offV;
                        if (iu >= 0 && iu < inside.length && iv >= 0 && iv < inside[0].length && inside[iu][iv]) {
                            best = Math.min(best, du * du + dv * dv);
                        }
                    }
                }
                if (best > (t + 0.45) * (t + 0.45)) {
                    continue;
                }
                double edge = Math.sqrt(best);
                for (int d = -this.depth; d <= this.depth; d++) {
                    BlockState frame = this.frameBlock(p, u, v, d, edge, t);
                    if (frame == null) {
                        continue;
                    }
                    if (this.ruin > 0 && this.broken(u, v, d, h)) {
                        if (this.random.nextDouble() < 0.3) {
                            this.rubble(frame, u, d);
                        }
                        continue;
                    }
                    this.set(u, y, d, frame);
                }
            }
        }

        if (this.shape == ROUND || this.shape == OVAL || this.shape == HEXAGON || this.shape == STAR) {
            this.pedestal(p, h, t);
        }
        if (this.pillars) {
            this.pillars(p, w, h, t);
        }
        if (this.runes) {
            this.runeCircle(p, ay, halfU + 3);
        }
        if (this.fragments > 0) {
            this.fragments(p, w, h, t);
        }
        if (this.energy > 0 && this.membrane != OPEN) {
            this.energy(p, w, h, t);
        }
    }

    // Plane mapping: u along the portal, d through it

    private int wx(int u, int d) {
        return this.alongX ? this.cx + u : this.cx + d;
    }

    private int wz(int u, int d) {
        return this.alongX ? this.cz + d : this.cz + u;
    }

    private void set(int u, int y, int d, BlockState state) {
        this.canvas.set(this.wx(u, d), y, this.wz(u, d), state);
    }

    private void setIfFree(int u, int y, int d, BlockState state) {
        this.canvas.setIfFree(this.wx(u, d), y, this.wz(u, d), state);
    }

    // Shapes

    private boolean inside(int u, int v, int w, int h) {
        double hw = w / 2.0;
        double x = u;
        double y = v + 0.5;
        if (y < 0 || y > h) {
            return false;
        }
        double nu = x / hw;
        double nv = (y - h / 2.0) / (h / 2.0);
        return switch (this.shape) {
            case RECTANGLE -> Math.abs(x) <= hw - 0.5;
            case ROUND -> {
                // Circle standing on the bottom of the box
                double r = Math.min(hw, h / 2.0);
                double dy = y - r;
                yield x * x + dy * dy <= r * r;
            }
            case ARCH -> {
                double spring = h - hw;
                yield Math.abs(x) <= hw - 0.5 && (y <= spring || x * x + (y - spring) * (y - spring) <= hw * hw);
            }
            case GOTHIC -> {
                double spring = h - w * 0.866;
                if (Math.abs(x) > hw - 0.5) {
                    yield false;
                }
                yield y <= spring || ((x + hw) * (x + hw) + (y - spring) * (y - spring) <= w * w
                    && (x - hw) * (x - hw) + (y - spring) * (y - spring) <= w * w);
            }
            case OVAL -> nu * nu + nv * nv <= 1.0;
            case HEXAGON -> Math.abs(nu) <= 1.0 && Math.abs(nv) * 0.75 + Math.abs(nu) * 0.5 <= 0.85 && Math.abs(nv) <= 1.0;
            case DIAMOND -> Math.abs(nu) + Math.abs(nv) <= 1.05;
            case STAR -> {
                double a = Math.atan2(nv, nu) - Math.PI / 2;
                double r = Math.sqrt(nu * nu + nv * nv);
                double k = Math.abs(((a * 5 / (Math.PI * 2)) % 1 + 1) % 1 - 0.5) * 2; // 1 at points, 0 between
                yield r <= 0.45 + 0.55 * k;
            }
            case KEYHOLE -> {
                double r = hw * 0.95;
                double cy = h - r;
                boolean top = x * x + (y - cy) * (y - cy) <= r * r;
                double halfBottom = hw * (0.35 + 0.35 * (1 - y / cy));
                yield top || (y < cy && Math.abs(x) <= halfBottom);
            }
            case RIFT -> {
                double n = Fx.fbm(0.0, y * 0.25, 0.0, this.seed + 3, 3);
                double centre = n * hw * 0.6;
                double open = hw * 0.55 * Math.sqrt(Math.max(0, 1 - nv * nv)) * (0.75 + 0.5 * Fx.noise(0, y * 0.5, 1, this.seed + 9));
                yield Math.abs(x - centre) <= open;
            }
            default -> false;
        };
    }

    // Parts

    private BlockState frameBlock(Palette p, int u, int v, int d, double edge, int t) {
        Block block;
        double r = Fx.rand(u, v, d, this.seed);
        boolean inner = edge <= 1.01;
        boolean face = Math.abs(d) == this.depth;
        if (this.style == NATURE) {
            // Gnarled wood frame overgrown with leaves
            if (!inner && face && r < 0.35) {
                return Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
            }
            BlockState log = Blocks.OAK_WOOD.defaultBlockState();
            return r < 0.15 ? Blocks.MOSS_BLOCK.defaultBlockState() : log;
        }
        if (inner && (u + v) % 4 == 0) {
            block = p.accent();
        } else if (inner && face && (u * 7 + v * 3) % 11 == 0) {
            block = p.glow();
        } else {
            block = r < 0.3 ? p.frame2() : p.frame();
        }
        // Rift: no real frame, only a jagged rim of crying obsidian and the style accent
        if (this.shape == RIFT) {
            if (edge > 1.2 || r < 0.3) {
                return null;
            }
            block = r < 0.6 ? p.accent() : p.frame();
        }
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            state = state.setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        }
        if (state.hasProperty(BlockStateProperties.LIT)) {
            state = state.setValue(BlockStateProperties.LIT, true);
        }
        if (state.hasProperty(BlockStateProperties.PERSISTENT)) {
            state = state.setValue(BlockStateProperties.PERSISTENT, true);
        }
        return state;
    }

    private boolean broken(int u, int v, int d, int h) {
        double n = Fx.fbm(u * 0.3, v * 0.3, d * 0.3, this.seed + 21, 2);
        double topBias = (double) v / Math.max(1, h);
        return n * 0.5 + 0.5 + topBias * 0.25 < this.ruin * 0.9;
    }

    private void rubble(BlockState state, int u, int d) {
        int ru = u + this.random.nextInt(7) - 3;
        int rd = d + (this.random.nextBoolean() ? 1 : -1) * (1 + this.random.nextInt(4));
        int x = this.wx(ru, rd);
        int z = this.wz(ru, rd);
        int y = this.surface(x, this.baseY + 2, z);
        this.canvas.setIfFree(x, y + 1, z, state);
    }

    private void membrane(Palette p, int u, int y, int v, int w, int h) {
        if (this.membrane == OPEN) {
            return;
        }
        if (this.membrane == PORTAL_BLOCKS) {
            BlockState portal = Blocks.NETHER_PORTAL.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_AXIS, this.alongX ? Direction.Axis.X : Direction.Axis.Z);
            this.set(u, y, 0, portal);
            return;
        }
        double nu = u / (w / 2.0);
        double nv = (v + 0.5 - h / 2.0) / (h / 2.0);
        double r = Math.sqrt(nu * nu + nv * nv);
        double a = Math.atan2(nv, nu);
        if (r < 0.12) {
            BlockState glow = p.glow().defaultBlockState();
            if (glow.hasProperty(BlockStateProperties.LIT)) {
                glow = glow.setValue(BlockStateProperties.LIT, true);
            }
            this.set(u, y, 0, glow);
            return;
        }
        double band = Math.sin(this.arms * a + r * 9.0 + this.seed);
        double n = Fx.noise(u * 0.4, v * 0.4, 0, this.seed + 5) * 0.4;
        int index = band + n > 0.45 ? 2 : band + n > -0.1 ? 1 : r > 0.75 ? 3 : 0;
        Block[] colours = p.membrane();
        this.set(u, y, 0, colours[Math.min(index, colours.length - 1)].defaultBlockState());
    }

    private int surface(int x, int start, int z) {
        for (int y = start + 8; y > start - 16; y--) {
            if (this.canvas.solid(x, y, z)) {
                return y;
            }
        }
        return start - 1;
    }

    private void plinth(Palette p, int ay, int halfU) {
        ShapeSmoothing.Variants variants = ShapeSmoothing.variantsFor(p.base().defaultBlockState());
        for (int level = 0; level < this.steps; level++) {
            int y = ay + 1 + level;
            int shrink = level;
            int su = halfU + this.steps - shrink;
            int sd = this.depth + 1 + this.steps - shrink;
            for (int u = -su; u <= su; u++) {
                for (int d = -sd; d <= sd; d++) {
                    boolean edgeD = Math.abs(d) == sd;
                    if (edgeD && variants != null && variants.stairs() != null) {
                        Direction facing = this.alongX ? (d > 0 ? Direction.NORTH : Direction.SOUTH) : (d > 0 ? Direction.WEST : Direction.EAST);
                        this.set(u, y, d, variants.stairs().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
                    } else {
                        this.set(u, y, d, p.base().defaultBlockState());
                    }
                }
            }
            // Fill down to the ground under the plinth
            if (level == 0) {
                for (int u = -su; u <= su; u++) {
                    for (int d = -sd; d <= sd; d++) {
                        for (int k = 1; k <= 6; k++) {
                            int x = this.wx(u, d);
                            int z = this.wz(u, d);
                            if (this.canvas.solid(x, y - k, z)) {
                                break;
                            }
                            this.canvas.set(x, y - k, z, p.base().defaultBlockState());
                        }
                    }
                }
            }
        }
    }

    private void corrupt(Palette p, int ay, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz) / radius;
                double n = Fx.fbm((this.cx + dx) * 0.12, 0, (this.cz + dz) * 0.12, this.seed + 33, 3);
                if (dist + n * 0.45 > 1) {
                    continue;
                }
                int x = this.cx + dx;
                int z = this.cz + dz;
                int y = this.surface(x, ay, z);
                if (!this.canvas.solid(x, y, z)) {
                    continue;
                }
                Block[] ground = p.ground();
                double r = Fx.rand(x, y, z, this.seed + 1);
                this.canvas.set(x, y, z, ground[(int) (r * ground.length)].defaultBlockState());
                if (r < 0.3 && this.canvas.solid(x, y - 1, z)) {
                    this.canvas.set(x, y - 1, z, ground[0].defaultBlockState());
                }
                // Plants on the old ground go, the new world's decoration grows
                if (!this.canvas.get(x, y + 1, z).isAir() && this.canvas.free(x, y + 1, z)) {
                    this.canvas.set(x, y + 1, z, Blocks.AIR.defaultBlockState());
                }
                if (Fx.rand(x, y, z, this.seed + 2) < 0.12 * (1 - dist)) {
                    Block[] decor = p.decor();
                    Block block = decor[this.random.nextInt(decor.length)];
                    BlockState state = block.defaultBlockState();
                    if (block == Blocks.FIRE && !this.canvas.get(x, y, z).is(Blocks.NETHERRACK) && !this.canvas.get(x, y, z).is(Blocks.MAGMA_BLOCK)) {
                        this.canvas.set(x, y, z, Blocks.NETHERRACK.defaultBlockState());
                    }
                    this.canvas.setIfFree(x, y + 1, z, state);
                }
            }
        }
        // Frost: ice spikes, inferno: lava pools, void: sculk veins on walls stay simple
        if (this.style == FROST || this.style == INFERNO || this.style == CRYSTAL) {
            int count = radius / 3;
            for (int i = 0; i < count; i++) {
                double a = this.random.nextDouble() * Math.PI * 2;
                double d = radius * (0.5 + this.random.nextDouble() * 0.45);
                int x = this.cx + (int) Math.round(Math.cos(a) * d);
                int z = this.cz + (int) Math.round(Math.sin(a) * d);
                int y = this.surface(x, ay, z);
                if (this.style == INFERNO) {
                    this.canvas.set(x, y, z, Blocks.LAVA.defaultBlockState());
                    continue;
                }
                Block spike = this.style == FROST ? Blocks.PACKED_ICE : Blocks.AMETHYST_BLOCK;
                int tall = 2 + this.random.nextInt(5);
                for (int k = 1; k <= tall; k++) {
                    this.canvas.setIfFree(x, y + k, z, spike.defaultBlockState());
                }
                this.canvas.setIfFree(x, y + tall + 1, z, (this.style == FROST ? Blocks.BLUE_ICE : Blocks.AMETHYST_CLUSTER).defaultBlockState());
            }
        }
    }

    /** Fills the gap between the steps and the frame of shapes that do not stand flat. */
    private void pedestal(Palette p, int h, int t) {
        for (int u = -t; u <= t; u++) {
            for (int d = -this.depth; d <= this.depth; d++) {
                int x = this.wx(u, d);
                int z = this.wz(u, d);
                int top = -1;
                for (int y = this.baseY; y < this.baseY + t + h / 2; y++) {
                    if (!this.canvas.air(x, y, z)) {
                        top = y;
                        break;
                    }
                }
                if (top < 0) {
                    continue;
                }
                for (int y = this.baseY; y < top; y++) {
                    BlockState state = (Math.abs(u) == t ? p.frame2() : p.frame()).defaultBlockState();
                    if (state.hasProperty(BlockStateProperties.AXIS)) {
                        state = state.setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
                    }
                    if (state.hasProperty(BlockStateProperties.PERSISTENT)) {
                        state = state.setValue(BlockStateProperties.PERSISTENT, true);
                    }
                    this.canvas.set(x, y, z, state);
                }
            }
        }
    }

    private void pillars(Palette p, int w, int h, int t) {
        int pu = w / 2 + t + 3;
        int tall = Math.max(3, (int) (h * 0.65));
        for (int side : new int[] {-1, 1}) {
            int u = side * pu;
            int x = this.wx(u, 0);
            int z = this.wz(u, 0);
            int ground = this.surface(x, this.baseY, z);
            for (int y = ground + 1; y <= this.baseY + tall; y++) {
                BlockState state = (y - ground) % 4 == 0 ? p.accent().defaultBlockState() : p.frame().defaultBlockState();
                if (state.hasProperty(BlockStateProperties.AXIS)) {
                    state = state.setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
                }
                if (state.hasProperty(BlockStateProperties.PERSISTENT)) {
                    state = state.setValue(BlockStateProperties.PERSISTENT, true);
                }
                this.canvas.set(x, y, z, state);
            }
            BlockState glow = p.glow().defaultBlockState();
            if (glow.hasProperty(BlockStateProperties.LIT)) {
                glow = glow.setValue(BlockStateProperties.LIT, true);
            }
            this.canvas.set(x, this.baseY + tall + 1, z, glow);
            // A floating orb above each pillar
            Block orb = p.membrane()[1];
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) <= 1) {
                            this.canvas.setIfFree(x + dx, this.baseY + tall + 4 + dy, z + dz, orb.defaultBlockState());
                        }
                    }
                }
            }
        }
    }

    private void runeCircle(Palette p, int ay, int radius) {
        int steps = (int) (radius * Math.PI * 2 * 1.5);
        for (int i = 0; i < steps; i++) {
            double a = Math.PI * 2 * i / steps;
            int x = this.cx + (int) Math.round(Math.cos(a) * radius);
            int z = this.cz + (int) Math.round(Math.sin(a) * radius);
            int y = this.surface(x, ay, z);
            if (!this.canvas.solid(x, y, z)) {
                continue;
            }
            Block block = i % 6 == 0 ? p.glow() : p.accent();
            BlockState state = block.defaultBlockState();
            if (block == Blocks.END_ROD || block == Blocks.FLOWERING_AZALEA_LEAVES) {
                state = p.frame2().defaultBlockState();
            }
            if (state.hasProperty(BlockStateProperties.LIT)) {
                state = state.setValue(BlockStateProperties.LIT, true);
            }
            if (state.hasProperty(BlockStateProperties.AXIS)) {
                state = state.setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
            }
            this.canvas.set(x, y, z, state);
        }
    }

    private void fragments(Palette p, int w, int h, int t) {
        double rx = w / 2.0 + t + 3;
        double ry = h / 2.0 + t + 3;
        int centreY = this.baseY + t + h / 2;
        for (int i = 0; i < this.fragments; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double spread = 1 + this.random.nextDouble() * 0.5;
            int u = (int) Math.round(Math.cos(a) * rx * spread);
            int y = centreY + (int) Math.round(Math.sin(a) * ry * spread);
            int d = this.random.nextInt(5) - 2;
            if (y <= this.baseY) {
                continue;
            }
            int size = this.random.nextInt(3);
            for (int k = 0; k <= size; k++) {
                int du = k == 0 ? 0 : this.random.nextInt(3) - 1;
                int dy = k == 0 ? 0 : this.random.nextInt(3) - 1;
                Block block = this.random.nextInt(4) == 0 ? p.accent() : p.frame();
                if (block == Blocks.END_ROD) {
                    block = p.frame();
                }
                BlockState state = block.defaultBlockState();
                if (state.hasProperty(BlockStateProperties.PERSISTENT)) {
                    state = state.setValue(BlockStateProperties.PERSISTENT, true);
                }
                this.setIfFree(u + du, y + dy, d, state);
            }
        }
    }

    private void energy(Palette p, int w, int h, int t) {
        int centreY = this.baseY + t + h / 2;
        for (int i = 0; i < this.energy; i++) {
            int side = this.random.nextBoolean() ? 1 : -1;
            double a0 = this.random.nextDouble() * Math.PI * 2;
            double r0 = this.random.nextDouble() * 0.8;
            int length = 3 + this.random.nextInt(Math.max(2, w / 2 + 3));
            double spin = (this.random.nextDouble() * 0.5 + 0.25) * (this.random.nextBoolean() ? 1 : -1);
            for (int k = 1; k <= length; k++) {
                if (this.random.nextDouble() < 0.35) {
                    continue;
                }
                double grow = 1 + k * 0.12;
                double a = a0 + k * spin;
                int u = (int) Math.round(Math.cos(a) * r0 * w / 2 * grow);
                int y = centreY + (int) Math.round(Math.sin(a) * r0 * h / 2 * grow);
                int d = side * (this.depth + k);
                Block block = k < length / 2 ? p.membrane()[this.random.nextInt(p.membrane().length)] : p.particle();
                this.setIfFree(u, y, d, block.defaultBlockState());
            }
        }
    }
}
