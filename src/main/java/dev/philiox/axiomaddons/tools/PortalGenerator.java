package dev.philiox.axiomaddons.tools;

import dev.philiox.axiomaddons.ShapeSmoothing;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Random;

/**
 * Portals in many shapes and styles: a frame around a swirling glass membrane (or real nether portal blocks),
 * with steps, flanking pillars, floating fragments, a rune circle, energy streaming out of the portal and the
 * ground around it turning into the other world. A ruin slider breaks the frame apart.
 */
public final class PortalGenerator {

    public static final String[] SHAPE_KEYS = {"rectangle", "round", "arch", "gothic", "oval", "hexagon", "diamond", "star", "keyhole", "rift",
        "triangle", "crescent", "cross", "octagon", "teardrop"};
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
    public static final int TRIANGLE = 10;
    public static final int CRESCENT = 11;
    public static final int CROSS = 12;
    public static final int OCTAGON = 13;
    public static final int TEARDROP = 14;

    public static final String[] STYLE_KEYS = {"nether", "end", "ancient", "arcane", "frost", "inferno", "nature", "void", "crystal", "tech",
        "desert", "ocean", "cherry", "mushroom", "soul", "royal", "rusted", "pale", "celestial", "bone"};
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
    public static final int DESERT = 10;
    public static final int OCEAN = 11;
    public static final int CHERRY = 12;
    public static final int MUSHROOM = 13;
    public static final int SOUL = 14;
    public static final int ROYAL = 15;
    public static final int RUSTED = 16;
    public static final int PALE = 17;
    public static final int CELESTIAL = 18;
    public static final int BONE = 19;

    public static final String[] SETTING_KEYS = {"standalone", "mountain", "cave", "overgrown", "tree", "floating", "sunken", "crystals",
        "waterfall", "frozen"};
    public static final int STANDALONE = 0;
    public static final int MOUNTAIN = 1;
    public static final int CAVE = 2;
    public static final int OVERGROWN = 3;
    public static final int TREE = 4;
    public static final int FLOATING = 5;
    public static final int SUNKEN = 6;
    public static final int CRYSTALS = 7;
    public static final int WATERFALL = 8;
    public static final int FROZEN = 9;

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
    public int setting = STANDALONE;
    public float settingSize = 1f;
    /** +1 if the viewer stands on the positive d side of the portal, -1 otherwise. */
    public int viewSign = 1;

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
            case DESERT -> new Palette(Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.GOLD_BLOCK, Blocks.OCHRE_FROGLIGHT,
                new Block[] {Blocks.ORANGE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS},
                Blocks.YELLOW_STAINED_GLASS_PANE, Blocks.SMOOTH_SANDSTONE,
                new Block[] {Blocks.SAND, Blocks.SAND, Blocks.RED_SAND, Blocks.SANDSTONE},
                new Block[] {Blocks.DEAD_BUSH, Blocks.SHORT_DRY_GRASS});
            case OCEAN -> new Palette(Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE, Blocks.SEA_LANTERN,
                new Block[] {Blocks.CYAN_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS},
                Blocks.LIGHT_BLUE_STAINED_GLASS_PANE, Blocks.DARK_PRISMARINE,
                new Block[] {Blocks.SAND, Blocks.GRAVEL, Blocks.PRISMARINE, Blocks.SAND},
                new Block[] {Blocks.DEAD_BRAIN_CORAL_BLOCK, Blocks.DEAD_TUBE_CORAL_BLOCK});
            case CHERRY -> new Palette(Blocks.CHERRY_WOOD, Blocks.CHERRY_PLANKS, Blocks.CHERRY_LEAVES, Blocks.PEARLESCENT_FROGLIGHT,
                new Block[] {Blocks.PINK_STAINED_GLASS, Blocks.MAGENTA_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.PINK_STAINED_GLASS},
                Blocks.PINK_STAINED_GLASS_PANE, Blocks.CHERRY_PLANKS,
                new Block[] {Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.PODZOL},
                new Block[] {Blocks.PINK_PETALS, Blocks.PINK_TULIP, Blocks.SHORT_GRASS});
            case MUSHROOM -> new Palette(Blocks.MUSHROOM_STEM, Blocks.RED_MUSHROOM_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.SHROOMLIGHT,
                new Block[] {Blocks.RED_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.MAGENTA_STAINED_GLASS},
                Blocks.RED_STAINED_GLASS_PANE, Blocks.MUSHROOM_STEM,
                new Block[] {Blocks.MYCELIUM, Blocks.MYCELIUM, Blocks.PODZOL, Blocks.DIRT},
                new Block[] {Blocks.RED_MUSHROOM, Blocks.BROWN_MUSHROOM});
            case SOUL -> new Palette(Blocks.POLISHED_BASALT, Blocks.SMOOTH_BASALT, Blocks.WARPED_WART_BLOCK, Blocks.SEA_LANTERN,
                new Block[] {Blocks.CYAN_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.BLACK_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS},
                Blocks.CYAN_STAINED_GLASS_PANE, Blocks.SMOOTH_BASALT,
                new Block[] {Blocks.SOUL_SAND, Blocks.SOUL_SOIL, Blocks.BASALT, Blocks.SOUL_SOIL},
                new Block[] {Blocks.SOUL_TORCH, Blocks.SOUL_LANTERN});
            case ROYAL -> new Palette(Blocks.QUARTZ_BRICKS, Blocks.QUARTZ_PILLAR, Blocks.GOLD_BLOCK, Blocks.GLOWSTONE,
                new Block[] {Blocks.YELLOW_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS},
                Blocks.YELLOW_STAINED_GLASS_PANE, Blocks.SMOOTH_QUARTZ,
                new Block[] {Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_BRICKS, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.SMOOTH_QUARTZ},
                new Block[] {Blocks.LANTERN, Blocks.YELLOW_CARPET});
            case RUSTED -> new Palette(Blocks.OXIDIZED_CUT_COPPER, Blocks.WEATHERED_CUT_COPPER, Blocks.OXIDIZED_CHISELED_COPPER, Blocks.COPPER_BULB,
                new Block[] {Blocks.CYAN_STAINED_GLASS, Blocks.LIME_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.GREEN_STAINED_GLASS},
                Blocks.LIME_STAINED_GLASS_PANE, Blocks.OXIDIZED_CUT_COPPER,
                new Block[] {Blocks.MOSSY_COBBLESTONE, Blocks.OXIDIZED_COPPER, Blocks.GRAVEL, Blocks.MOSS_BLOCK},
                new Block[] {Blocks.LIGHTNING_ROD, Blocks.MOSS_CARPET});
            case PALE -> new Palette(Blocks.PALE_OAK_WOOD, Blocks.RESIN_BRICKS, Blocks.CHISELED_RESIN_BRICKS, Blocks.OCHRE_FROGLIGHT,
                new Block[] {Blocks.LIGHT_GRAY_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS},
                Blocks.LIGHT_GRAY_STAINED_GLASS_PANE, Blocks.PALE_OAK_PLANKS,
                new Block[] {Blocks.PALE_MOSS_BLOCK, Blocks.PALE_MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.PODZOL},
                new Block[] {Blocks.PALE_MOSS_CARPET, Blocks.OPEN_EYEBLOSSOM, Blocks.CLOSED_EYEBLOSSOM});
            case CELESTIAL -> new Palette(Blocks.CALCITE, Blocks.POLISHED_DIORITE, Blocks.LAPIS_BLOCK, Blocks.BEACON,
                new Block[] {Blocks.BLUE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS},
                Blocks.WHITE_STAINED_GLASS_PANE, Blocks.POLISHED_DIORITE,
                new Block[] {Blocks.CALCITE, Blocks.POLISHED_DIORITE, Blocks.CALCITE, Blocks.LAPIS_BLOCK},
                new Block[] {Blocks.END_ROD, Blocks.WHITE_CANDLE});
            case BONE -> new Palette(Blocks.BONE_BLOCK, Blocks.DRIPSTONE_BLOCK, Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.JACK_O_LANTERN,
                new Block[] {Blocks.LIME_STAINED_GLASS, Blocks.GREEN_STAINED_GLASS, Blocks.BLACK_STAINED_GLASS, Blocks.LIME_STAINED_GLASS},
                Blocks.GREEN_STAINED_GLASS_PANE, Blocks.TUFF_BRICKS,
                new Block[] {Blocks.COARSE_DIRT, Blocks.SOUL_SOIL, Blocks.GRAVEL, Blocks.BONE_BLOCK},
                new Block[] {Blocks.SKELETON_SKULL, Blocks.DEAD_BUSH});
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
    private boolean[][] mask = new boolean[1][1];
    private int maskHalfU;
    private int maskT;
    private int embedClear = -1;

    /**
     * @param alongX true if the portal plane spans the x axis (the viewer looks along z)
     */
    public void generate(LiveEditTool.Canvas canvas, int ax, int ay, int az, boolean alongX) {
        this.canvas = canvas;
        this.alongX = alongX;
        this.cx = ax;
        this.cz = az;
        this.random = new Random(this.seed * 7919L + this.style * 131L + this.shape + this.setting * 17L);
        Palette p = this.palette();

        int w = Math.max(3, this.width);
        int h = Math.max(3, this.height);
        int t = Math.max(1, this.thickness);
        int halfU = w / 2 + t + 1;
        int maxV = h + 2 * t + 1;
        boolean mountainLike = this.setting == MOUNTAIN || this.setting == CAVE || this.setting == WATERFALL;
        this.embedClear = mountainLike ? this.depth : -1;

        if (this.setting == FLOATING) {
            ay += (int) ((12 + halfU * 1.2) * this.settingSize);
            this.floatingIsland(ay, halfU);
        }
        this.baseY = ay + 1 + this.steps;
        if (this.setting == SUNKEN) {
            this.baseY = ay + 1 - Math.max(1, (int) (maxV * 0.3 * this.settingSize));
        }

        // Shape mask in the plane: v = 0 is the bottom of the opening
        boolean[][] inside = new boolean[2 * halfU + 1][maxV + 2 * t + 1];
        int offV = t;
        for (int u = -halfU; u <= halfU; u++) {
            for (int v = -t; v <= maxV; v++) {
                inside[u + halfU][v + offV] = this.inside(u, v, w, h);
            }
        }
        this.mask = inside;
        this.maskHalfU = halfU;
        this.maskT = t;

        if (mountainLike) {
            this.mountain(ay, halfU, maxV, t, this.setting == CAVE);
        } else if (this.setting == TREE) {
            this.tree(ay, halfU, maxV, t);
        }
        if (this.corruption > 0) {
            this.corrupt(p, ay, Math.max(this.corruption, halfU));
        }
        if (this.steps > 0 && this.setting != SUNKEN) {
            this.plinth(p, ay, halfU);
        }
        if (this.setting == CAVE) {
            this.caveTunnel(p, halfU, maxV, t);
        }

        for (int u = -halfU; u <= halfU; u++) {
            for (int v = -t; v <= maxV; v++) {
                boolean in = inside[u + halfU][v + offV];
                int y = this.baseY + t + v;
                if (in) {
                    if (this.setting == SUNKEN && y <= ay) {
                        continue;
                    }
                    if (this.embedClear >= 0) {
                        // Grown in: clear the rock or wood out of the opening, behind it a short hollow when open
                        int front = this.embedClear;
                        int back = mountainLike && this.membrane == OPEN ? this.depth + 4 : this.embedClear;
                        for (int d = -Math.max(front, back); d <= Math.max(front, back); d++) {
                            int limit = d * this.viewSign >= 0 || !mountainLike ? front : back;
                            if (Math.abs(d) <= limit) {
                                this.set(u, y, d, Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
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

        boolean standsOnPoint = this.shape == ROUND || this.shape == OVAL || this.shape == HEXAGON || this.shape == STAR
            || this.shape == CRESCENT || this.shape == TEARDROP;
        if (standsOnPoint && this.setting != SUNKEN) {
            this.pedestal(p, h, t);
        }
        if (this.pillars && !mountainLike && this.setting != TREE) {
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
        switch (this.setting) {
            case OVERGROWN -> this.overgrow(ay, halfU, maxV, t);
            case CRYSTALS -> this.crystals(p, ay, halfU, maxV, t);
            case WATERFALL -> this.waterfalls(ay, halfU);
            case FROZEN -> this.freeze(ay, halfU, maxV, t);
            case SUNKEN -> this.sunkenMound(p, ay, halfU);
            default -> {
            }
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
            case TRIANGLE -> Math.abs(x) <= (hw - 0.5) * (1 - y / h) + 0.5;
            case CRESCENT -> {
                double r = Math.min(hw, h / 2.0);
                double dy = y - r;
                double ox = x - r * 0.45;
                double oy = y - r * 1.08;
                yield x * x + dy * dy <= r * r && ox * ox + oy * oy > r * 0.78 * r * 0.78;
            }
            case CROSS -> Math.abs(x) <= Math.max(1, hw * 0.32)
                || Math.abs(y - h * 0.66) <= Math.max(1, h * 0.13) && Math.abs(x) <= hw - 0.5;
            case OCTAGON -> Math.abs(nu) <= 1 && Math.abs(nv) <= 1 && Math.abs(nu) + Math.abs(nv) <= 1.45;
            case TEARDROP -> {
                double r = Math.min(hw, h * 0.36);
                if (y <= r) {
                    yield x * x + (y - r) * (y - r) <= r * r;
                }
                double k = (y - r) / Math.max(1, h - r);
                yield Math.abs(x) <= r * Math.sqrt(Math.max(0, 1 - k)) * (1 - k * 0.3);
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
        if (this.style == CHERRY) {
            // Cherry wood frame with blossoms
            if (!inner && face && r < 0.3) {
                return Blocks.CHERRY_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
            }
            return r < 0.12 ? Blocks.CHERRY_PLANKS.defaultBlockState() : Blocks.CHERRY_WOOD.defaultBlockState();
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
            if (block == Blocks.END_ROD || block == Blocks.FLOWERING_AZALEA_LEAVES || block == Blocks.CHERRY_LEAVES || block == Blocks.BEACON) {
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
    // ---- Surroundings: the portal grown into a mountain, a tree, a floating island, ice or crystals ----

    private BlockState prep(Block block) {
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            state = state.setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        }
        if (state.hasProperty(BlockStateProperties.PERSISTENT)) {
            state = state.setValue(BlockStateProperties.PERSISTENT, true);
        }
        if (state.hasProperty(BlockStateProperties.LIT)) {
            state = state.setValue(BlockStateProperties.LIT, true);
        }
        return state;
    }

    /** True if the plane cell (u, y) is part of the opening. */
    private boolean inOpening(int u, int y) {
        int iu = u + this.maskHalfU;
        int iv = y - this.baseY;
        return iu >= 0 && iu < this.mask.length && iv >= 0 && iv < this.mask[0].length && this.mask[iu][iv];
    }

    /** True if (u, y) lies within grow blocks of the opening. */
    private boolean nearOpening(int u, int y, int grow) {
        for (int du = -grow; du <= grow; du++) {
            for (int dv = -grow; dv <= grow; dv++) {
                if (du * du + dv * dv <= grow * grow + 0.5 && this.inOpening(u + du, y + dv)) {
                    return true;
                }
            }
        }
        return false;
    }

    private Direction dDirection(int sign) {
        if (this.alongX) {
            return sign > 0 ? Direction.SOUTH : Direction.NORTH;
        }
        return sign > 0 ? Direction.EAST : Direction.WEST;
    }

    private boolean snowy() {
        return this.style == FROST || this.rockFor()[3] == Blocks.GRASS_BLOCK;
    }

    /** Rock for mountains and islands: three rock blocks, the top block and the layer under it. */
    private Block[] rockFor() {
        return switch (this.style) {
            case NETHER -> new Block[] {Blocks.NETHERRACK, Blocks.BLACKSTONE, Blocks.BASALT, Blocks.CRIMSON_NYLIUM, Blocks.NETHERRACK};
            case INFERNO -> new Block[] {Blocks.BLACKSTONE, Blocks.BASALT, Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE, Blocks.BLACKSTONE};
            case END -> new Block[] {Blocks.END_STONE, Blocks.END_STONE, Blocks.OBSIDIAN, Blocks.END_STONE, Blocks.END_STONE};
            case VOID -> new Block[] {Blocks.DEEPSLATE, Blocks.BLACKSTONE, Blocks.TUFF, Blocks.SCULK, Blocks.DEEPSLATE};
            case FROST -> new Block[] {Blocks.STONE, Blocks.PACKED_ICE, Blocks.ANDESITE, Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK};
            case DESERT -> new Block[] {Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.ORANGE_TERRACOTTA, Blocks.SAND, Blocks.SANDSTONE};
            case SOUL -> new Block[] {Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.SOUL_SOIL, Blocks.SOUL_SAND};
            case CRYSTAL, CELESTIAL -> new Block[] {Blocks.CALCITE, Blocks.STONE, Blocks.SMOOTH_BASALT, Blocks.CALCITE, Blocks.CALCITE};
            case MUSHROOM -> new Block[] {Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.MYCELIUM, Blocks.DIRT};
            case PALE -> new Block[] {Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.PALE_MOSS_BLOCK, Blocks.DIRT};
            case BONE -> new Block[] {Blocks.TUFF, Blocks.STONE, Blocks.DRIPSTONE_BLOCK, Blocks.COARSE_DIRT, Blocks.DIRT};
            case OCEAN -> new Block[] {Blocks.STONE, Blocks.DIORITE, Blocks.PRISMARINE, Blocks.SAND, Blocks.SAND};
            default -> new Block[] {Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.GRASS_BLOCK, Blocks.DIRT};
        };
    }

    /** Trunk and crown of the giant tree. */
    private Block[] treeFor() {
        return switch (this.style) {
            case NETHER, INFERNO -> new Block[] {Blocks.CRIMSON_HYPHAE, Blocks.NETHER_WART_BLOCK};
            case VOID, SOUL, END -> new Block[] {Blocks.WARPED_HYPHAE, Blocks.WARPED_WART_BLOCK};
            case CHERRY, CRYSTAL, ARCANE -> new Block[] {Blocks.CHERRY_WOOD, Blocks.CHERRY_LEAVES};
            case PALE, BONE -> new Block[] {Blocks.PALE_OAK_WOOD, Blocks.PALE_OAK_LEAVES};
            case MUSHROOM -> new Block[] {Blocks.MUSHROOM_STEM, Blocks.RED_MUSHROOM_BLOCK};
            case FROST -> new Block[] {Blocks.SPRUCE_WOOD, Blocks.SPRUCE_LEAVES};
            case CELESTIAL -> new Block[] {Blocks.BIRCH_WOOD, Blocks.BIRCH_LEAVES};
            case DESERT -> new Block[] {Blocks.ACACIA_WOOD, Blocks.ACACIA_LEAVES};
            case OCEAN -> new Block[] {Blocks.MANGROVE_WOOD, Blocks.MANGROVE_LEAVES};
            case NATURE -> new Block[] {Blocks.OAK_WOOD, Blocks.FLOWERING_AZALEA_LEAVES};
            default -> new Block[] {Blocks.DARK_OAK_WOOD, Blocks.DARK_OAK_LEAVES};
        };
    }

    private Block rockAt(Block[] rock, int x, int y, int z) {
        double r = Fx.noise(x * 0.2, y * 0.2, z * 0.2, this.seed + 73);
        return r < -0.25 ? rock[1] : r > 0.3 ? rock[2] : rock[0];
    }

    private int tunnelLength(int halfU) {
        return 3 + (int) (halfU * 0.8 * this.settingSize);
    }

    /** A mountain behind the portal: the frame sits in its face, shoulders hug the sides. */
    private void mountain(int ay, int halfU, int maxV, int t, boolean cave) {
        Block[] rock = this.rockFor();
        double s = this.settingSize;
        int frameTop = this.baseY + maxV + t - ay;
        double peak = (frameTop + 6) * s + 4;
        double radius = Math.max(halfU * 2.4, frameTop * 1.2) * s + 4;
        int tunnel = cave ? this.tunnelLength(halfU) : 0;
        int frontEdge = this.depth + tunnel;
        double centreBack = radius * 0.3 - tunnel * 0.5;
        int reach = (int) (radius * 1.3) + 4;
        boolean snow = this.snowy();
        for (int u = -reach; u <= reach; u++) {
            for (int back = -reach; back <= reach; back++) {
                int d = -this.viewSign * back;
                int x = this.wx(u, d);
                int z = this.wz(u, d);
                double n = Fx.fbm(x * 0.05, 0, z * 0.05, this.seed + 71, 4);
                double db = back - centreBack;
                double dist = Math.sqrt(u * u * 0.7 + db * db) / radius;
                double height = peak * Math.pow(Math.max(0, 1 - dist + n * 0.3), 1.3) + Fx.fbm(x * 0.15, 0, z * 0.15, this.seed + 72, 2) * 2;
                if (back < -frontEdge) {
                    // In front of the face only shoulders beside the opening, falling off towards the viewer
                    double side = Math.abs(u) - halfU - 1.5;
                    height = Math.min(height, side * 1.8 - (-frontEdge - back) * 1.2 + n * 4);
                }
                if (height < 1) {
                    continue;
                }
                int ground = this.surface(x, ay, z);
                int topY = ay + (int) height;
                for (int y = ground + 1; y <= topY; y++) {
                    Block block;
                    if (y == topY) {
                        block = snow && height > peak * 0.7 ? Blocks.SNOW_BLOCK : rock[3];
                    } else if (y > topY - 3) {
                        block = rock[4];
                    } else {
                        block = this.rockAt(rock, x, y, z);
                    }
                    this.canvas.set(x, y, z, block.defaultBlockState());
                }
            }
        }
    }

    /** Carves the way from the cave mouth to the portal, with a floor and lights in the walls. */
    private void caveTunnel(Palette p, int halfU, int maxV, int t) {
        int tunnel = this.tunnelLength(halfU);
        int top = this.baseY + maxV + 2 * t + 2;
        for (int back = this.depth + 1; back <= this.depth + tunnel + 2; back++) {
            int d = this.viewSign * back;
            for (int u = -halfU - 3; u <= halfU + 3; u++) {
                boolean open = false;
                for (int y = this.baseY; y <= top; y++) {
                    if (this.nearOpening(u, y, t + 1)) {
                        this.set(u, y, d, Blocks.AIR.defaultBlockState());
                        open = true;
                    }
                }
                if (open) {
                    this.set(u, this.baseY - 1, d, p.base().defaultBlockState());
                } else if (back % 3 == 0 && Math.abs(u) == halfU + 1) {
                    this.set(u, this.baseY + t + 2, d, this.prep(p.glow()));
                }
            }
        }
    }

    /** Two waterfalls run down the mountain beside the portal into pools. */
    private void waterfalls(int ay, int halfU) {
        BlockState water = Blocks.WATER.defaultBlockState();
        for (int side : new int[] {-1, 1}) {
            int u = side * (halfU + 3 + (int) (2 * this.settingSize));
            for (int back = -this.depth - 1; back < 80; back++) {
                int d = -this.viewSign * back;
                int x = this.wx(u, d);
                int z = this.wz(u, d);
                int top = -1;
                for (int y = ay + 160; y > ay; y--) {
                    if (this.canvas.solid(x, y, z)) {
                        top = y;
                        break;
                    }
                }
                if (top < this.baseY + 4) {
                    continue;
                }
                this.canvas.set(x, top, z, water);
                int fd = -this.viewSign * (back - 1);
                int fx = this.wx(u, fd);
                int fz = this.wz(u, fd);
                int bottom = ay;
                for (int y = top; y > ay - 2; y--) {
                    if (!this.canvas.air(fx, y, fz)) {
                        bottom = y;
                        break;
                    }
                    this.canvas.set(fx, y, fz, water);
                }
                // Pool at the foot
                for (int du = -3; du <= 3; du++) {
                    for (int dk = -3; dk <= 3; dk++) {
                        if (du * du + dk * dk > 8 || Math.abs(u + du) <= halfU + this.steps + 1) {
                            continue;
                        }
                        int pd = -this.viewSign * (back - 2 + dk);
                        int px = this.wx(u + du, pd);
                        int pz = this.wz(u + du, pd);
                        int y = this.surface(px, bottom, pz);
                        if (y > bottom + 1) {
                            continue;
                        }
                        this.canvas.set(px, y, pz, water);
                        if (du * du + dk * dk <= 3) {
                            this.canvas.set(px, y - 1, pz, water);
                        }
                    }
                }
                break;
            }
        }
    }

    /** A giant tree grows around the portal: thick trunk, roots, branches and a crown. */
    private void tree(int ay, int halfU, int maxV, int t) {
        Block[] wood = this.treeFor();
        double s = this.settingSize;
        double ru = halfU + 2 + 1.5 * s;
        double rd = this.depth + 2 + 1.5 * s;
        this.embedClear = (int) Math.ceil(rd) + 3;
        int topY = this.baseY + maxV + t + (int) ((4 + maxV * 0.5) * s);
        BlockState log = this.prep(wood[0]);
        int reach = (int) (ru + 6);
        for (int y = ay - 1; y <= topY; y++) {
            double flare = y < this.baseY + 3 ? (this.baseY + 3 - y) * 0.7 : 0;
            double taper = y > this.baseY + maxV ? (y - this.baseY - maxV) * 0.15 : 0;
            for (int u = -reach; u <= reach; u++) {
                for (int d = -reach; d <= reach; d++) {
                    double n = Fx.noise(u * 0.3, y * 0.15, d * 0.3, this.seed + 81) * 1.2;
                    double a = ru + flare - taper + n;
                    double b = rd + flare - taper * 0.5 + n;
                    if (a > 0 && b > 0 && u * u / (a * a) + d * d / (b * b) <= 1) {
                        this.set(u, y, d, log);
                    }
                }
            }
        }
        // Roots spreading over the ground
        int roots = 6 + this.random.nextInt(4);
        for (int i = 0; i < roots; i++) {
            double angle = Math.PI * 2 * i / roots + this.random.nextDouble() * 0.4;
            double length = 4 + this.random.nextDouble() * (4 + 3 * s);
            for (double k = 0; k <= length; k += 0.5) {
                double f = k / length;
                double fu = Math.cos(angle) * (ru + k);
                double fd = Math.sin(angle) * (rd + k);
                double fy = ay + 1 + 2 * (1 - f) - (f > 0.6 ? 1 : 0);
                double r = 1.6 * (1 - f) + 0.5;
                int ri = (int) Math.ceil(r);
                for (int du = -ri; du <= ri; du++) {
                    for (int dy = -ri; dy <= ri; dy++) {
                        for (int dd = -ri; dd <= ri; dd++) {
                            if (du * du + dy * dy + dd * dd <= r * r) {
                                this.set((int) Math.round(fu) + du, (int) Math.round(fy) + dy, (int) Math.round(fd) + dd, log);
                            }
                        }
                    }
                }
            }
        }
        // Branches and crown
        double cr = (ru * 1.3 + 3) * Math.max(0.7, s);
        int cy = topY + (int) (3 * s);
        for (int i = 0; i < 4; i++) {
            double angle = Math.PI / 2 * i + this.random.nextDouble() * 0.8;
            for (double k = 0; k <= cr * 0.8; k += 0.5) {
                this.set((int) Math.round(Math.cos(angle) * k), topY - 2 + (int) (k * 0.6), (int) Math.round(Math.sin(angle) * k * 0.7), log);
            }
        }
        BlockState leaves = this.prep(wood[1]);
        for (int blob = 0; blob < 6; blob++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double off = this.random.nextDouble() * cr * 0.55;
            int bu = (int) Math.round(Math.cos(a) * off);
            int bd = (int) Math.round(Math.sin(a) * off * 0.8);
            int by = cy + (int) (this.random.nextDouble() * cr * 0.3);
            double br = cr * (0.5 + this.random.nextDouble() * 0.3);
            int bi = (int) Math.ceil(br) + 1;
            for (int du = -bi; du <= bi; du++) {
                for (int dy = -bi; dy <= bi; dy++) {
                    for (int dd = -bi; dd <= bi; dd++) {
                        double n = Fx.noise((bu + du) * 0.3, (by + dy) * 0.3, (bd + dd) * 0.3, this.seed + 83) * 0.3;
                        if (du * du + dy * dy * 1.96 + dd * dd <= br * br * (1 + n)) {
                            this.setIfFree(bu + du, by + dy, bd + dd, leaves);
                        }
                    }
                }
            }
        }
    }

    /** A floating rock island under the portal with small rocks drifting around it. */
    private void floatingIsland(int top, int halfU) {
        Block[] rock = this.rockFor();
        double s = this.settingSize;
        double ru = (halfU + this.steps + 4) * Math.max(0.7, s);
        double rd = Math.max(this.depth + this.steps + 5, ru * 0.75);
        int reach = (int) Math.max(ru, rd) + 4;
        for (int u = -reach; u <= reach; u++) {
            for (int d = -reach; d <= reach; d++) {
                double n = Fx.fbm(u * 0.12, 0, d * 0.12, this.seed + 91, 3);
                double dist = Math.sqrt((u / ru) * (u / ru) + (d / rd) * (d / rd)) - n * 0.25;
                if (dist >= 1) {
                    continue;
                }
                int x = this.wx(u, d);
                int z = this.wz(u, d);
                int below = (int) (Math.pow(1 - dist, 0.7) * ru * 1.3 + Fx.noise(u * 0.3, 0, d * 0.3, this.seed + 92) * 3) + 1;
                for (int k = 0; k <= below; k++) {
                    int y = top - k;
                    Block block = k == 0 ? rock[3] : k <= 2 ? rock[4] : this.rockAt(rock, x, y, z);
                    this.canvas.set(x, y, z, block.defaultBlockState());
                }
                if (dist > 0.55 && this.random.nextDouble() < 0.15) {
                    this.canvas.setIfFree(x, top - below - 1, z, Blocks.HANGING_ROOTS.defaultBlockState());
                }
            }
        }
        int satellites = 3 + this.random.nextInt(4);
        for (int i = 0; i < satellites; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double dist = reach + 3 + this.random.nextDouble() * 8 * s;
            int su = (int) Math.round(Math.cos(a) * dist);
            int sd = (int) Math.round(Math.sin(a) * dist);
            int sy = top - 4 + this.random.nextInt(10);
            double r = 1 + this.random.nextDouble() * 2.5 * s;
            int ri = (int) Math.ceil(r);
            for (int du = -ri; du <= ri; du++) {
                for (int dy = -ri; dy <= ri; dy++) {
                    for (int dd = -ri; dd <= ri; dd++) {
                        if (du * du + dy * dy * 1.6 + dd * dd <= r * r) {
                            Block block = dy == ri - 1 || dy >= 0 && du * du + (dy + 1) * (dy + 1) * 1.6 + dd * dd > r * r ? rock[3] : rock[0];
                            this.setIfFree(su + du, sy + dy, sd + dd, block.defaultBlockState());
                        }
                    }
                }
            }
        }
    }

    /** Earth piled against the half buried frame. */
    private void sunkenMound(Palette p, int ay, int halfU) {
        Block[] rock = this.rockFor();
        Block[] pile = {rock[4], Blocks.COARSE_DIRT, Blocks.GRAVEL, rock[0]};
        int reachU = halfU + 4;
        int reachD = this.depth + 6;
        for (int u = -reachU; u <= reachU; u++) {
            for (int d = -reachD; d <= reachD; d++) {
                if (Math.abs(d) <= this.depth) {
                    continue;
                }
                double du = Math.max(0, Math.abs(u) - halfU + 1);
                double dd = Math.abs(d) - this.depth;
                double dist = Math.sqrt(du * du * 0.6 + dd * dd);
                double height = 3.2 * this.settingSize - dist * 0.8 + Fx.noise(u * 0.35, 0, d * 0.35, this.seed + 95) * 1.5;
                if (height < 1) {
                    continue;
                }
                int x = this.wx(u, d);
                int z = this.wz(u, d);
                int g = this.surface(x, ay, z);
                for (int k = 1; k <= height; k++) {
                    this.canvas.setIfFree(x, g + k, z, pile[this.random.nextInt(pile.length)].defaultBlockState());
                }
                if (this.random.nextDouble() < 0.08) {
                    this.canvas.setIfFree(x, g + (int) height + 1, z, p.frame2().defaultBlockState());
                }
            }
        }
    }

    /** Moss, leaves and vines all over the frame and plants on the ground. */
    private void overgrow(int ay, int halfU, int maxV, int t) {
        double s = this.settingSize;
        Block leafBlock = this.style == CHERRY ? Blocks.CHERRY_LEAVES : this.style == PALE ? Blocks.PALE_OAK_LEAVES : Blocks.AZALEA_LEAVES;
        BlockState leaves = this.prep(leafBlock);
        BlockState flowering = this.prep(this.style == CHERRY || this.style == PALE ? leafBlock : Blocks.FLOWERING_AZALEA_LEAVES);
        BlockState moss = (this.style == PALE ? Blocks.PALE_MOSS_BLOCK : Blocks.MOSS_BLOCK).defaultBlockState();
        BlockState carpet = (this.style == PALE ? Blocks.PALE_MOSS_CARPET : Blocks.MOSS_CARPET).defaultBlockState();
        int yTop = this.baseY + maxV + t + 1;
        for (int u = -halfU - 1; u <= halfU + 1; u++) {
            for (int y = this.baseY - 1; y <= yTop; y++) {
                for (int d = -this.depth; d <= this.depth; d++) {
                    int x = this.wx(u, d);
                    int z = this.wz(u, d);
                    if (!this.canvas.solid(x, y, z) || this.inOpening(u, y)) {
                        continue;
                    }
                    if (Fx.rand(x, y, z, this.seed + 61) < 0.18 * s) {
                        this.canvas.set(x, y, z, moss);
                    }
                    if (this.canvas.air(x, y + 1, z) && !this.inOpening(u, y + 1)) {
                        double r = Fx.rand(x, y + 1, z, this.seed + 62);
                        if (r < 0.3 * s) {
                            this.canvas.set(x, y + 1, z, r < 0.12 ? flowering : leaves);
                        } else if (r < 0.7) {
                            this.canvas.set(x, y + 1, z, carpet);
                        }
                    }
                }
            }
        }
        // Vines down both faces
        for (int side : new int[] {-1, 1}) {
            int d = side * this.depth;
            int vd = side * (this.depth + 1);
            BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(this.dDirection(-side)), true);
            for (int u = -halfU - 1; u <= halfU + 1; u++) {
                for (int y = this.baseY; y <= yTop; y++) {
                    int x = this.wx(u, d);
                    int z = this.wz(u, d);
                    if (!this.canvas.solid(x, y, z) || this.random.nextDouble() > 0.22 * s) {
                        continue;
                    }
                    int length = 2 + this.random.nextInt(4 + (int) (4 * s));
                    for (int k = 0; k < length; k++) {
                        int vx = this.wx(u, vd);
                        int vz = this.wz(u, vd);
                        if (!this.canvas.air(vx, y - k, vz) || !this.canvas.solid(this.wx(u, d), y - k, this.wz(u, d)) && k == 0) {
                            break;
                        }
                        this.canvas.set(vx, y - k, vz, vine);
                    }
                }
            }
        }
        // Lush ground around
        int radius = (int) ((halfU + 5) * s) + 2;
        Block[] plants = this.style == PALE
            ? new Block[] {Blocks.PALE_MOSS_CARPET, Blocks.OPEN_EYEBLOSSOM, Blocks.SHORT_GRASS}
            : new Block[] {Blocks.SHORT_GRASS, Blocks.FERN, Blocks.SHORT_GRASS, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.MOSS_CARPET};
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                int x = this.cx + dx;
                int z = this.cz + dz;
                int y = this.surface(x, ay, z);
                BlockState top = this.canvas.get(x, y, z);
                if (!this.canvas.air(x, y + 1, z)) {
                    continue;
                }
                boolean soil = top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.DIRT) || top.is(Blocks.PODZOL) || top.is(Blocks.MOSS_BLOCK)
                    || top.is(Blocks.PALE_MOSS_BLOCK) || top.is(Blocks.COARSE_DIRT) || top.is(Blocks.ROOTED_DIRT);
                if (!soil) {
                    continue;
                }
                double r = Fx.rand(x, y, z, this.seed + 63);
                if (r < 0.3) {
                    this.canvas.set(x, y, z, moss);
                }
                if (r < 0.55) {
                    this.canvas.set(x, y + 1, z, plants[this.random.nextInt(plants.length)].defaultBlockState());
                }
            }
        }
    }

    /** Crystal spikes break out of the ground and the frame. */
    private void crystals(Palette p, int ay, int halfU, int maxV, int t) {
        double s = this.settingSize;
        int count = (int) ((8 + halfU) * s);
        Block outer = this.style == CRYSTAL ? Blocks.AMETHYST_BLOCK : p.membrane()[0];
        Block inner = p.membrane()[1];
        Block tip = p.glow() == Blocks.END_ROD || p.glow() == Blocks.BEACON ? Blocks.SEA_LANTERN : p.glow();
        double centreY = this.baseY + t + maxV / 2.0;
        for (int i = 0; i < count; i++) {
            double bu;
            double by;
            double bd;
            double du;
            double dy;
            double dd;
            if (i % 3 == 0) {
                double a = Math.PI * (0.1 + 0.8 * this.random.nextDouble());
                bu = Math.cos(a) * (halfU - 1);
                by = centreY + Math.sin(a) * (maxV / 2.0 + t);
                bd = 0;
                du = Math.cos(a);
                dy = Math.sin(a);
                dd = (this.random.nextDouble() - 0.5) * 0.6;
            } else {
                double a = this.random.nextDouble() * Math.PI * 2;
                double r = halfU + 1 + this.random.nextDouble() * 4 * s;
                bu = Math.cos(a) * r;
                bd = Math.sin(a) * r * 0.6;
                if (Math.abs(bd) <= this.depth + 1 && Math.abs(bu) <= halfU) {
                    continue;
                }
                int gx = this.wx((int) Math.round(bu), (int) Math.round(bd));
                int gz = this.wz((int) Math.round(bu), (int) Math.round(bd));
                by = this.surface(gx, ay, gz);
                du = Math.cos(a) * 0.5 + (this.random.nextDouble() - 0.5) * 0.3;
                dy = 1;
                dd = Math.sin(a) * 0.5 + (this.random.nextDouble() - 0.5) * 0.3;
            }
            double len = Math.sqrt(du * du + dy * dy + dd * dd);
            du /= len;
            dy /= len;
            dd /= len;
            double length = (3 + this.random.nextDouble() * maxV * 0.5) * s;
            double r0 = 0.8 + this.random.nextDouble() * 1.6 * s;
            for (double k = 0; k <= length; k += 0.5) {
                double r = r0 * (1 - k / length) + 0.3;
                int ri = (int) Math.ceil(r);
                double pu = bu + du * k;
                double py = by + dy * k;
                double pd = bd + dd * k;
                for (int ou = -ri; ou <= ri; ou++) {
                    for (int oy = -ri; oy <= ri; oy++) {
                        for (int od = -ri; od <= ri; od++) {
                            double q = ou * ou + oy * oy + od * od;
                            if (q > r * r) {
                                continue;
                            }
                            int u = (int) Math.round(pu) + ou;
                            int y = (int) Math.round(py) + oy;
                            int d = (int) Math.round(pd) + od;
                            if (Math.abs(d) <= this.depth + 1 && this.inOpening(u, y)) {
                                continue;
                            }
                            Block block = k > length - 1.2 ? tip : q <= r * r * 0.2 ? inner : outer;
                            this.setIfFree(u, y, d, this.prep(block));
                        }
                    }
                }
            }
        }
    }

    /** The portal frozen into a block of ice, with snow around it. */
    private void freeze(int ay, int halfU, int maxV, int t) {
        double s = this.settingSize;
        double ru = halfU + 2 + 2 * s;
        double ry = (maxV + 2 * t) / 2.0 + 2 + 2 * s;
        double rd = this.depth + 2 + 1.5 * s;
        double cy = this.baseY + (maxV + 2 * t) / 2.0;
        int iu = (int) ru + 2;
        int iy = (int) ry + 2;
        int id = (int) rd + 2;
        for (int u = -iu; u <= iu; u++) {
            for (int y = (int) cy - iy; y <= (int) cy + iy; y++) {
                if (y <= ay) {
                    continue;
                }
                for (int d = -id; d <= id; d++) {
                    double n = Fx.fbm(u * 0.2, y * 0.2, d * 0.2, this.seed + 101, 2) * 0.25;
                    double e = (u / ru) * (u / ru) + ((y - cy) / ry) * ((y - cy) / ry) + (d / rd) * (d / rd);
                    if (e > 1 + n) {
                        continue;
                    }
                    double r = Fx.rand(u, y, d, this.seed + 102);
                    Block block = e > 0.8 + n && r < 0.3 && !this.inOpening(u, y) ? Blocks.PACKED_ICE
                        : r < 0.2 ? Blocks.WHITE_STAINED_GLASS : Blocks.LIGHT_BLUE_STAINED_GLASS;
                    this.setIfFree(u, y, d, block.defaultBlockState());
                }
            }
        }
        // Snow on the ground and ice spikes around
        int radius = (int) (ru * 1.6) + 2;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                int x = this.cx + dx;
                int z = this.cz + dz;
                int y = this.surface(x, ay, z);
                if (!this.canvas.solid(x, y, z)) {
                    continue;
                }
                if (Fx.rand(x, y, z, this.seed + 103) < 0.4) {
                    this.canvas.set(x, y, z, Blocks.SNOW_BLOCK.defaultBlockState());
                }
                this.canvas.setIfFree(x, y + 1, z, Blocks.SNOW.defaultBlockState());
            }
        }
        int spikes = (int) (5 + 4 * s);
        for (int i = 0; i < spikes; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double dist = ru + 2 + this.random.nextDouble() * ru * 0.5;
            int x = this.cx + (int) Math.round(Math.cos(a) * dist);
            int z = this.cz + (int) Math.round(Math.sin(a) * dist);
            int y = this.surface(x, ay, z);
            int tall = 2 + this.random.nextInt(3 + (int) (3 * s));
            for (int k = 1; k <= tall; k++) {
                this.canvas.set(x, y + k, z, Blocks.PACKED_ICE.defaultBlockState());
            }
            this.canvas.set(x, y + tall + 1, z, Blocks.BLUE_ICE.defaultBlockState());
        }
    }

}
