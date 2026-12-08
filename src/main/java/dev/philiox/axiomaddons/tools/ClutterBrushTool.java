package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.RayCaster;
import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import com.moulberry.axiom.tools.Tool;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Scatters small details over the ground: hold right click and paint. Themes for forest floors, villages,
 * graveyards, beaches, rubble, harbours, deserts, snow, the nether, swamps and meadows, each a weighted mix of
 * little things (barrels, skulls, leaf litter, stones, candles, ...) and ground patches. Random rotation, so
 * nothing repeats. Releasing the mouse applies the stroke as one undo step.
 */
public class ClutterBrushTool extends LiveEditTool {

    private static final String[] THEME_KEYS = {"forest", "village", "graveyard", "beach", "rubble", "harbour",
        "desert", "snow", "nether", "swamp", "meadow"};

    /** Puts one detail on the ground at (x, y, z), y being the first free block. */
    private interface Placer {
        void place(Canvas canvas, int x, int y, int z, Random random);
    }

    /** A weighted entry; ground entries replace the ground block instead of sitting on it. */
    private record Entry(double weight, boolean ground, Placer placer) {
    }

    private final int[] theme = {0};
    private final int[] radius = {6};
    private final float[] density = {0.25f};
    private final float[] patches = {0.3f};
    private boolean onlyNatural = false;

    private final LongOpenHashSet visited = new LongOpenHashSet();
    private final Random random = new Random();
    private boolean painting = false;

    @Override
    protected String id() {
        return "clutter";
    }

    @Override
    public String name() {
        return t("tool.clutter");
    }

    @Override
    public char iconChar() {
        return AddonIcons.CLUTTER;
    }

    @Override
    public void reset() {
        super.reset();
        this.visited.clear();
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
                this.applyChanges("history.clutter");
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

    /** Canvas that also shows every new block in the ghost preview right away. */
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

    private void paint(BlockPos centre) {
        Canvas canvas = this.paintCanvas();
        if (canvas == null) {
            return;
        }
        List<Entry> entries = entries(this.theme[0]);
        double totalTop = 0;
        double totalGround = 0;
        for (Entry e : entries) {
            if (e.ground()) {
                totalGround += e.weight();
            } else {
                totalTop += e.weight();
            }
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
                int ground = Build.ground(canvas, x, centre.getY(), z, r, r * 2);
                if (ground == Integer.MIN_VALUE || !canvas.free(x, ground + 1, z)) {
                    continue;
                }
                BlockState below = canvas.get(x, ground, z);
                if (this.onlyNatural && !natural(below)) {
                    continue;
                }
                if (totalGround > 0 && this.random.nextDouble() < this.patches[0] * 0.5) {
                    pick(entries, true, totalGround, this.random).placer().place(canvas, x, ground, z, this.random);
                }
                if (totalTop > 0 && this.random.nextDouble() < this.density[0] * 0.5) {
                    if (canvas.get(x, ground + 1, z).isAir() || canvas.free(x, ground + 1, z)) {
                        pick(entries, false, totalTop, this.random).placer().place(canvas, x, ground + 1, z, this.random);
                    }
                }
            }
        }
    }

    private static boolean natural(BlockState ground) {
        return ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT) || ground.is(Blocks.PODZOL) || ground.is(Blocks.COARSE_DIRT)
            || ground.is(Blocks.MOSS_BLOCK) || ground.is(Blocks.SAND) || ground.is(Blocks.RED_SAND) || ground.is(Blocks.GRAVEL)
            || ground.is(Blocks.SNOW_BLOCK) || ground.is(Blocks.MUD) || ground.is(Blocks.NETHERRACK) || ground.is(Blocks.STONE)
            || ground.is(Blocks.SOUL_SOIL) || ground.is(Blocks.ROOTED_DIRT) || ground.is(Blocks.DIRT_PATH);
    }

    private static Entry pick(List<Entry> entries, boolean ground, double total, Random random) {
        double roll = random.nextDouble() * total;
        Entry last = null;
        for (Entry e : entries) {
            if (e.ground() != ground) {
                continue;
            }
            last = e;
            roll -= e.weight();
            if (roll <= 0) {
                return e;
            }
        }
        return last;
    }

    // ---- Placers ----

    /** A block as it is, never waterlogged (sea pickles and coral are wet by default). */
    private static Placer block(Block block) {
        return (c, x, y, z, r) -> c.set(x, y, z, Build.flag(block.defaultBlockState(), BlockStateProperties.WATERLOGGED, false));
    }

    private static Placer ground(Block block) {
        return (c, x, y, z, r) -> c.set(x, y, z, block.defaultBlockState());
    }

    /** Random horizontal facing, for barrels, chests and the like. */
    private static Placer facing(Block block) {
        return (c, x, y, z, r) -> c.set(x, y, z, Build.facing(block.defaultBlockState(), Direction.from2DDataValue(r.nextInt(4))));
    }

    /** Barrel standing upright or lying on its side. */
    private static Placer barrel() {
        return (c, x, y, z, r) -> {
            Direction d = r.nextInt(3) == 0 ? Direction.from2DDataValue(r.nextInt(4)) : Direction.UP;
            c.set(x, y, z, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, d));
            if (r.nextInt(4) == 0 && c.free(x, y + 1, z) && d == Direction.UP) {
                c.set(x, y + 1, z, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            }
        };
    }

    /** A log lying on the ground, one to three blocks long. */
    private static Placer fallenLog(Block log) {
        return (c, x, y, z, r) -> {
            boolean alongX = r.nextBoolean();
            int length = 1 + r.nextInt(3);
            for (int k = 0; k < length; k++) {
                int px = x + (alongX ? k : 0);
                int pz = z + (alongX ? 0 : k);
                if (!c.free(px, y, pz) || !c.solid(px, y - 1, pz)) {
                    break;
                }
                c.set(px, y, pz, Build.axis(log.defaultBlockState(), alongX ? Direction.Axis.X : Direction.Axis.Z));
            }
        };
    }

    private static Placer skull(Block skull) {
        return (c, x, y, z, r) -> c.set(x, y, z, Build.withInt(skull.defaultBlockState(), BlockStateProperties.ROTATION_16, r.nextInt(16)));
    }

    /** Button lying on the floor: a pebble. */
    private static Placer pebble(Block button) {
        return (c, x, y, z, r) -> {
            BlockState state = button.defaultBlockState();
            if (state.hasProperty(BlockStateProperties.ATTACH_FACE)) {
                state = state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
            }
            c.set(x, y, z, Build.facing(state, Direction.from2DDataValue(r.nextInt(4))));
        };
    }

    private static Placer candles(Block candle) {
        return (c, x, y, z, r) -> {
            BlockState state = Build.withInt(candle.defaultBlockState(), BlockStateProperties.CANDLES, 1 + r.nextInt(4));
            c.set(x, y, z, Build.flag(state, BlockStateProperties.LIT, r.nextInt(3) != 0));
        };
    }

    private static Placer lantern(Block lantern) {
        return (c, x, y, z, r) -> c.set(x, y, z, Build.flag(lantern.defaultBlockState(), BlockStateProperties.HANGING, false));
    }

    /** Snow layer of a random height. */
    private static Placer snow() {
        return (c, x, y, z, r) -> c.set(x, y, z, Build.withInt(Blocks.SNOW.defaultBlockState(), BlockStateProperties.LAYERS, 1 + r.nextInt(3)));
    }

    /** Tall two block plant. */
    private static Placer tall(Block plant) {
        return (c, x, y, z, r) -> {
            if (!c.free(x, y + 1, z)) {
                return;
            }
            BlockState state = plant.defaultBlockState();
            c.set(x, y, z, state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
            c.set(x, y + 1, z, state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        };
    }

    /** Crate: a block of stripped wood, sometimes with a trapdoor lid. */
    private static Placer crate() {
        return (c, x, y, z, r) -> {
            c.set(x, y, z, Build.axis(Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState(), Direction.Axis.Y));
            if (r.nextBoolean() && c.free(x, y + 1, z)) {
                c.set(x, y + 1, z, Build.facing(Blocks.SPRUCE_TRAPDOOR.defaultBlockState(), Direction.from2DDataValue(r.nextInt(4))));
            }
        };
    }

    /** A small stack of stone, as rubble. */
    private static Placer rubble() {
        return (c, x, y, z, r) -> {
            Block[] pieces = {Blocks.COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.STONE_BRICK_STAIRS, Blocks.COBBLESTONE};
            Block piece = pieces[r.nextInt(pieces.length)];
            c.set(x, y, z, Build.facing(piece.defaultBlockState(), Direction.from2DDataValue(r.nextInt(4))));
        };
    }

    private static List<Entry> entries(int theme) {
        List<Entry> e = new ArrayList<>();
        switch (theme) {
            case 1 -> {
                e.add(new Entry(3, false, barrel()));
                e.add(new Entry(2, false, block(Blocks.HAY_BLOCK)));
                e.add(new Entry(1, false, block(Blocks.COMPOSTER)));
                e.add(new Entry(1, false, block(Blocks.CAULDRON)));
                e.add(new Entry(2, false, crate()));
                e.add(new Entry(1, false, lantern(Blocks.LANTERN)));
                e.add(new Entry(1, false, block(Blocks.FLOWER_POT)));
                e.add(new Entry(1, false, facing(Blocks.CHEST)));
                e.add(new Entry(1, false, fallenLog(Blocks.OAK_LOG)));
                e.add(new Entry(2, true, ground(Blocks.DIRT_PATH)));
                e.add(new Entry(1, true, ground(Blocks.COARSE_DIRT)));
                e.add(new Entry(1, true, ground(Blocks.GRAVEL)));
            }
            case 2 -> {
                e.add(new Entry(3, false, block(Blocks.COBWEB)));
                e.add(new Entry(2, false, skull(Blocks.SKELETON_SKULL)));
                e.add(new Entry(2, false, candles(Blocks.CANDLE)));
                e.add(new Entry(1, false, candles(Blocks.WHITE_CANDLE)));
                e.add(new Entry(3, false, block(Blocks.DEAD_BUSH)));
                e.add(new Entry(1, false, block(Blocks.BONE_BLOCK)));
                e.add(new Entry(1, false, lantern(Blocks.SOUL_LANTERN)));
                e.add(new Entry(1, false, pebble(Blocks.STONE_BUTTON)));
                e.add(new Entry(3, true, ground(Blocks.COARSE_DIRT)));
                e.add(new Entry(2, true, ground(Blocks.PODZOL)));
                e.add(new Entry(1, true, ground(Blocks.SOUL_SOIL)));
            }
            case 3 -> {
                e.add(new Entry(2, false, block(Blocks.SEA_PICKLE)));
                e.add(new Entry(1, false, block(Blocks.DEAD_BRAIN_CORAL)));
                e.add(new Entry(1, false, block(Blocks.DEAD_TUBE_CORAL_FAN)));
                e.add(new Entry(1, false, block(Blocks.DEAD_HORN_CORAL)));
                e.add(new Entry(2, false, fallenLog(Blocks.STRIPPED_OAK_LOG)));
                e.add(new Entry(1, false, block(Blocks.SHORT_DRY_GRASS)));
                e.add(new Entry(1, false, pebble(Blocks.STONE_BUTTON)));
                e.add(new Entry(3, true, ground(Blocks.SAND)));
                e.add(new Entry(1, true, ground(Blocks.GRAVEL)));
                e.add(new Entry(1, true, ground(Blocks.SUSPICIOUS_SAND)));
            }
            case 4 -> {
                e.add(new Entry(4, false, rubble()));
                e.add(new Entry(2, false, block(Blocks.COBWEB)));
                e.add(new Entry(2, false, pebble(Blocks.STONE_BUTTON)));
                e.add(new Entry(1, false, block(Blocks.MOSS_CARPET)));
                e.add(new Entry(1, false, block(Blocks.DEAD_BUSH)));
                e.add(new Entry(3, true, ground(Blocks.GRAVEL)));
                e.add(new Entry(2, true, ground(Blocks.COBBLESTONE)));
                e.add(new Entry(2, true, ground(Blocks.MOSSY_COBBLESTONE)));
                e.add(new Entry(1, true, ground(Blocks.CRACKED_STONE_BRICKS)));
            }
            case 5 -> {
                e.add(new Entry(3, false, barrel()));
                e.add(new Entry(2, false, crate()));
                e.add(new Entry(2, false, block(Blocks.IRON_CHAIN)));
                e.add(new Entry(1, false, lantern(Blocks.LANTERN)));
                e.add(new Entry(1, false, facing(Blocks.CHEST)));
                e.add(new Entry(1, false, block(Blocks.HAY_BLOCK)));
                e.add(new Entry(1, false, fallenLog(Blocks.SPRUCE_LOG)));
                e.add(new Entry(2, true, ground(Blocks.SPRUCE_PLANKS)));
                e.add(new Entry(1, true, ground(Blocks.GRAVEL)));
            }
            case 6 -> {
                e.add(new Entry(4, false, block(Blocks.DEAD_BUSH)));
                e.add(new Entry(3, false, block(Blocks.SHORT_DRY_GRASS)));
                e.add(new Entry(1, false, block(Blocks.CACTUS)));
                e.add(new Entry(1, false, block(Blocks.BONE_BLOCK)));
                e.add(new Entry(1, false, skull(Blocks.SKELETON_SKULL)));
                e.add(new Entry(1, false, pebble(Blocks.STONE_BUTTON)));
                e.add(new Entry(3, true, ground(Blocks.SAND)));
                e.add(new Entry(2, true, ground(Blocks.RED_SAND)));
                e.add(new Entry(1, true, ground(Blocks.SANDSTONE)));
                e.add(new Entry(1, true, ground(Blocks.COARSE_DIRT)));
            }
            case 7 -> {
                e.add(new Entry(5, false, snow()));
                e.add(new Entry(1, false, block(Blocks.FERN)));
                e.add(new Entry(1, false, block(Blocks.SPRUCE_SAPLING)));
                e.add(new Entry(1, false, pebble(Blocks.STONE_BUTTON)));
                e.add(new Entry(1, false, fallenLog(Blocks.SPRUCE_LOG)));
                e.add(new Entry(3, true, ground(Blocks.SNOW_BLOCK)));
                e.add(new Entry(1, true, ground(Blocks.POWDER_SNOW)));
                e.add(new Entry(1, true, ground(Blocks.PACKED_ICE)));
            }
            case 8 -> {
                e.add(new Entry(3, false, block(Blocks.NETHER_SPROUTS)));
                e.add(new Entry(2, false, block(Blocks.CRIMSON_ROOTS)));
                e.add(new Entry(2, false, block(Blocks.WARPED_ROOTS)));
                e.add(new Entry(1, false, block(Blocks.CRIMSON_FUNGUS)));
                e.add(new Entry(1, false, block(Blocks.BONE_BLOCK)));
                e.add(new Entry(1, false, skull(Blocks.WITHER_SKELETON_SKULL)));
                e.add(new Entry(3, true, ground(Blocks.NETHERRACK)));
                e.add(new Entry(2, true, ground(Blocks.SOUL_SOIL)));
                e.add(new Entry(1, true, ground(Blocks.MAGMA_BLOCK)));
                e.add(new Entry(2, true, ground(Blocks.CRIMSON_NYLIUM)));
            }
            case 9 -> {
                e.add(new Entry(3, false, block(Blocks.MOSS_CARPET)));
                e.add(new Entry(2, false, block(Blocks.BROWN_MUSHROOM)));
                e.add(new Entry(1, false, block(Blocks.RED_MUSHROOM)));
                e.add(new Entry(1, false, block(Blocks.SMALL_DRIPLEAF)));
                e.add(new Entry(2, false, block(Blocks.SHORT_GRASS)));
                e.add(new Entry(1, false, block(Blocks.BLUE_ORCHID)));
                e.add(new Entry(1, false, fallenLog(Blocks.MANGROVE_LOG)));
                e.add(new Entry(3, true, ground(Blocks.MUD)));
                e.add(new Entry(1, true, ground(Blocks.MOSS_BLOCK)));
                e.add(new Entry(1, true, ground(Blocks.MUDDY_MANGROVE_ROOTS)));
            }
            case 10 -> {
                Block[] flowers = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET,
                    Blocks.ALLIUM, Blocks.RED_TULIP, Blocks.ORANGE_TULIP, Blocks.PINK_TULIP, Blocks.WHITE_TULIP, Blocks.LILY_OF_THE_VALLEY};
                for (Block flower : flowers) {
                    e.add(new Entry(1, false, block(flower)));
                }
                e.add(new Entry(6, false, block(Blocks.SHORT_GRASS)));
                e.add(new Entry(2, false, tall(Blocks.TALL_GRASS)));
                e.add(new Entry(1, false, tall(Blocks.LILAC)));
                e.add(new Entry(1, false, tall(Blocks.PEONY)));
                e.add(new Entry(1, false, facing(Blocks.PINK_PETALS)));
                e.add(new Entry(2, true, ground(Blocks.GRASS_BLOCK)));
            }
            default -> {
                e.add(new Entry(4, false, facing(Blocks.LEAF_LITTER)));
                e.add(new Entry(3, false, block(Blocks.SHORT_GRASS)));
                e.add(new Entry(2, false, block(Blocks.FERN)));
                e.add(new Entry(1, false, block(Blocks.BROWN_MUSHROOM)));
                e.add(new Entry(1, false, block(Blocks.RED_MUSHROOM)));
                e.add(new Entry(1, false, block(Blocks.MOSS_CARPET)));
                e.add(new Entry(1, false, pebble(Blocks.STONE_BUTTON)));
                e.add(new Entry(1, false, fallenLog(Blocks.OAK_LOG)));
                e.add(new Entry(1, false, block(Blocks.BUSH)));
                e.add(new Entry(3, true, ground(Blocks.PODZOL)));
                e.add(new Entry(2, true, ground(Blocks.COARSE_DIRT)));
                e.add(new Entry(2, true, ground(Blocks.MOSS_BLOCK)));
                e.add(new Entry(1, true, ground(Blocks.ROOTED_DIRT)));
            }
        }
        return e;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        TreeTool.combo("clutter.theme", this.theme, THEME_KEYS, "clutter.theme.");
        ImGui.sliderInt(t("clutter.radius"), this.radius, 1, 24);
        ImGui.sliderFloat(t("clutter.density"), this.density, 0.01f, 1.0f, "%.2f");
        ImGui.sliderFloat(t("clutter.patches"), this.patches, 0.0f, 1.0f, "%.2f");
        if (ImGui.checkbox(t("clutter.natural"), this.onlyNatural)) {
            this.onlyNatural = !this.onlyNatural;
        }
        ImGui.textWrapped(t("clutter.hint"));
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Theme", this.theme[0]);
        tag.putInt("Radius", this.radius[0]);
        tag.putFloat("Density", this.density[0]);
        tag.putFloat("Patches", this.patches[0]);
        tag.putBoolean("OnlyNatural", this.onlyNatural);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.theme[0] = Math.clamp(tag.getIntOr("Theme", 0), 0, THEME_KEYS.length - 1);
        this.radius[0] = Math.clamp(tag.getIntOr("Radius", 6), 1, 24);
        this.density[0] = tag.getFloatOr("Density", 0.25f);
        this.patches[0] = tag.getFloatOr("Patches", 0.3f);
        this.onlyNatural = tag.getBooleanOr("OnlyNatural", false);
    }

}
