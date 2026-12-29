package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** A stall is sampled in local coordinates so diagonal awnings have no holes. */
public final class MarketTool extends PointEditTool {
    private static final String[] ROOFS = {"gable","tent","lean","curve","pagoda"};
    private static final String[] TRADES = {"farm","flowers","smith","books","magic","fish","textile","bakery"};
    private static final Block[][] GOODS = {
        {Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK, Blocks.COMPOSTER},
        {Blocks.POTTED_POPPY, Blocks.POTTED_ALLIUM, Blocks.POTTED_FERN, Blocks.POTTED_AZURE_BLUET},
        {Blocks.ANVIL, Blocks.SMITHING_TABLE, Blocks.BLAST_FURNACE, Blocks.CHIPPED_ANVIL},
        {Blocks.BOOKSHELF, Blocks.LECTERN, Blocks.CHISELED_BOOKSHELF, Blocks.CANDLE},
        {Blocks.BREWING_STAND, Blocks.AMETHYST_CLUSTER, Blocks.ENCHANTING_TABLE, Blocks.PURPLE_CANDLE},
        {Blocks.BARREL, Blocks.PACKED_ICE, Blocks.BRAIN_CORAL_BLOCK, Blocks.SEA_PICKLE},
        {Blocks.LOOM, Blocks.CYAN_WOOL, Blocks.MAGENTA_WOOL, Blocks.YELLOW_WOOL},
        {Blocks.CAKE, Blocks.FLOWER_POT, Blocks.BROWN_CANDLE, Blocks.HAY_BLOCK}
    };
    private static final Block[] CLOTH = {Blocks.RED_WOOL, Blocks.BLUE_WOOL, Blocks.GREEN_WOOL,
        Blocks.YELLOW_WOOL, Blocks.CYAN_WOOL, Blocks.PURPLE_WOOL, Blocks.ORANGE_WOOL, Blocks.PINK_WOOL,
        Blocks.BLACK_WOOL, Blocks.WHITE_WOOL, Blocks.LIME_WOOL, Blocks.BROWN_WOOL};
    private static final Block[][] WOOD = {
        {Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_FENCE},
        {Blocks.OAK_PLANKS, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_FENCE},
        {Blocks.DARK_OAK_PLANKS, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_FENCE},
        {Blocks.CHERRY_PLANKS, Blocks.STRIPPED_CHERRY_LOG, Blocks.CHERRY_FENCE},
        {Blocks.MANGROVE_PLANKS, Blocks.STRIPPED_MANGROVE_LOG, Blocks.MANGROVE_FENCE}
    };
    private final int[] roof = {0}, trade = {0}, wood = {0}, colour = {0}, trim = {9};
    private final int[] angle = {12}, width = {4}, depth = {2}, height = {5}, variant = {1};
    private final int[][] values = {roof, trade, wood, colour, trim, angle, width, depth, height, variant};
    private static final String[] KEYS = {"Roof","Trade","Wood","Colour","Trim","Angle","Width","Depth","Height","Variant"};
    private static final int[] MIN = {0,0,0,0,0,-180,3,2,5,1};
    private static final int[] MAX = {4,7,4,11,11,180,9,5,9,99};

    protected String id() { return "market"; }
    public String name() { return t("tool.market"); }
    public char iconChar() { return AddonIcons.MARKET; }
    protected String historyKey() { return "history.market"; }

    private int rise(int x, int z) {
        int w = width[0] + 1, d = depth[0] + 1;
        return switch (roof[0]) {
            case 1 -> Math.min(w - Math.abs(x), d - Math.abs(z));
            case 2 -> (d - z) / 2;
            case 3 -> (int) Math.round(2.5 * (1 - (double) z * z / (d * d)));
            case 4 -> (d - Math.abs(z)) / 2 + (Math.abs(x) == w ? 1 : 0)
                + (Math.abs(z) == d ? 1 : 0);
            default -> (d - Math.abs(z) + 1) / 2;
        };
    }

    @Override
    protected void build(Canvas c, BlockPos anchor, Direction face) {
        double a = Math.toRadians(angle[0]), cos = Math.cos(a), sin = Math.sin(a);
        int w = width[0], d = depth[0], h = height[0], seed = variant[0];
        int bound = (int) Math.ceil(Math.hypot(w + 2, d + 2));
        Block[] timber = WOOD[wood[0]], goods = GOODS[trade[0]];
        int base = anchor.getY() + 1;
        // Reserve the nearest cell for each post before sampling the deck and roof.
        var posts = new java.util.HashMap<BlockPos, BlockPos>();
        for (int x : new int[]{-w,w}) for (int z : new int[]{-d,d}) {
            int i = (int) Math.round(x*cos - z*sin);
            int j = (int) Math.round(x*sin + z*cos);
            posts.put(new BlockPos(i,0,j), new BlockPos(x,0,z));
        }
        for (int i = -bound; i <= bound; i++) {
            for (int j = -bound; j <= bound; j++) {
                int x = (int) Math.round(i * cos + j * sin);
                int z = (int) Math.round(j * cos - i * sin);
                BlockPos post = posts.get(new BlockPos(i,0,j));
                if (post != null) {
                    x = post.getX();
                    z = post.getZ();
                }
                int u = Math.abs(x), v = Math.abs(z);
                if (u > w + 1 || v > d + 1) continue;
                int X = anchor.getX() + i, Z = anchor.getZ() + j;
                int top = base + h + rise(x,z);
                int stripe = Math.floorDiv(x + seed, 1 + seed % 2);
                Block fabric = CLOTH[(stripe & 1) == 0 ? colour[0] : trim[0]];
                put(c,X,top,Z,fabric);
                if (v == d + 1 && (x + seed) % 2 == 0) put(c,X,top-1,Z,fabric);
                if (u > w || v > d) continue;
                // Raised timber deck, with foundations down to the ground.
                for (int y = base; y >= base - 4 && c.free(X,y,Z); y--) put(c,X,y,Z,timber[0]);
                if (post != null) {
                    for (int y = base + 1; y < top; y++)
                        put(c,X,y,Z,y == base + 1 || y == top - 1 ? timber[1] : timber[2]);
                    continue;
                }
                if (z == d || (z == -d && x < w - 1) || (x == -w && seed % 2 == 0)) {
                    put(c,X,base+1,Z,(x + seed) % 3 == 0 ? Blocks.BARREL : timber[0]);
                    int roll = Math.floorMod(Fx.hash(x,0,z,seed * 733L), 6);
                    if (roll < 4) put(c,X,base+2,Z,goods[roll]);
                    else if (roll == 4) put(c,X,base+2,Z,Blocks.FLOWER_POT);
                }
                if (u == w - 1 && z == d && c.free(X,top-1,Z)) {
                    c.set(X,top-1,Z,Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING,true));
                }
            }
        }
    }

    private static void put(Canvas c, int x, int y, int z, Block block) {
        if (c.free(x,y,z)) c.set(x,y,z,block.defaultBlockState());
    }

    private static String[] names(Block[] blocks) {
        return java.util.Arrays.stream(blocks).map(b -> b.getName().getString()).toArray(String[]::new);
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(name());
        boolean changed = TreeTool.combo("market.trade",trade,TRADES,"market.");
        changed |= TreeTool.combo("market.roof",roof,ROOFS,"market.");
        changed |= ImGuiHelper.combo(t("market.wood"),wood,names(java.util.Arrays.stream(WOOD).map(b -> b[0]).toArray(Block[]::new)));
        changed |= ImGuiHelper.combo(t("market.colour"),colour,names(CLOTH));
        changed |= ImGuiHelper.combo(t("market.trim"),trim,names(CLOTH));
        for (int i = 5; i <= 8; i++) changed |= ImGui.sliderInt(t("market." + KEYS[i]),values[i],MIN[i],MAX[i]);
        changed |= Dice.slider(t("weather.variant"),variant,1,99);
        footer(changed);
    }

    public void writeSettings(CompoundTag tag) {
        for (int i = 0; i < KEYS.length; i++) tag.putInt(KEYS[i],values[i][0]);
    }

    public void loadSettings(CompoundTag tag) {
        for (int i = 0; i < KEYS.length; i++)
            values[i][0] = Math.clamp(tag.getIntOr(KEYS[i],values[i][0]),MIN[i],MAX[i]);
    }
}
