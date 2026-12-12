package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Random;

/**
 * Ancient desert buildings in the selection: a stepped or a smooth pyramid, obelisks and a colonnade of columns.
 * They can be weathered, with blocks worn away and cracked, and half buried under drifting sand. The bottom of the
 * selection is the ground, the top the highest point.
 */
public class DesertRuinTool extends SelectionEditTool {

    private static final String[] BUILDING_KEYS = {"stepped_pyramid", "smooth_pyramid", "obelisk", "colonnade"};
    private static final int STEPPED = 0;
    private static final int SMOOTH = 1;
    private static final int OBELISK = 2;
    private static final int COLONNADE = 3;

    private static final String[] MATERIAL_KEYS = {"sandstone", "red_sandstone", "quartz", "mud"};

    /** Blocks of one building material. */
    private record Material(Block full, Block cut, Block chiseled, Block smooth, Block stairs, Block slab, Block pillar,
                            Block sand) {
    }

    private static final Material[] MATERIALS = {
        new Material(Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.SMOOTH_SANDSTONE,
            Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.CUT_SANDSTONE_SLAB, Blocks.CUT_SANDSTONE, Blocks.SAND),
        new Material(Blocks.RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.CHISELED_RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE,
            Blocks.SMOOTH_RED_SANDSTONE_STAIRS, Blocks.CUT_RED_SANDSTONE_SLAB, Blocks.CUT_RED_SANDSTONE, Blocks.RED_SAND),
        new Material(Blocks.QUARTZ_BLOCK, Blocks.QUARTZ_BRICKS, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.SMOOTH_QUARTZ,
            Blocks.SMOOTH_QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ_SLAB, Blocks.QUARTZ_PILLAR, Blocks.SAND),
        new Material(Blocks.MUD_BRICKS, Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.PACKED_MUD,
            Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICK_SLAB, Blocks.MUD_BRICKS, Blocks.SAND),
    };

    private final int[] building = {STEPPED};
    private final int[] material = {0};
    private final int[] stepHeight = {2};
    private final int[] stepWidth = {2};
    private final int[] columnSpacing = {4};
    private boolean entrance = true;
    private final float[] decay = {0.3f};
    private final float[] burial = {0.25f};
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "desert_ruins";
    }

    @Override
    public String name() {
        return t("tool.desert_ruins");
    }

    @Override
    public char iconChar() {
        return AddonIcons.PYRAMID;
    }

    @Override
    protected String historyKey() {
        return "history.desert_ruins";
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        long seed = this.variant[0] * 2203L + 7;
        Random random = new Random(seed);
        Material m = MATERIALS[this.material[0]];
        Long2ObjectOpenHashMap<BlockState> blocks = new Long2ObjectOpenHashMap<>();
        switch (this.building[0]) {
            case SMOOTH -> this.smoothPyramid(blocks, m, min, max);
            case OBELISK -> this.obelisks(blocks, m, min, max, random);
            case COLONNADE -> this.colonnade(blocks, m, min, max, random);
            default -> this.steppedPyramid(blocks, m, min, max);
        }
        if (this.decay[0] > 0) {
            this.weather(blocks, m, min, max, seed);
        }
        for (Long2ObjectMap.Entry<BlockState> entry : blocks.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            if (selection.contains(x, y, z)) {
                canvas.set(x, y, z, entry.getValue());
            }
        }
        if (this.burial[0] > 0) {
            this.bury(canvas, selection, blocks, m, min, max, seed);
        }
    }

    private static void put(Long2ObjectOpenHashMap<BlockState> blocks, int x, int y, int z, BlockState state) {
        blocks.put(BlockPos.asLong(x, y, z), state);
    }

    // ---- Buildings ----

    private void steppedPyramid(Long2ObjectOpenHashMap<BlockState> blocks, Material m, BlockPos min, BlockPos max) {
        int sh = Math.max(1, this.stepHeight[0]);
        int sw = Math.max(1, this.stepWidth[0]);
        int cx = (min.getX() + max.getX()) / 2;
        int[] platform = null;
        int topY = min.getY();
        for (int y = min.getY(); y <= max.getY(); y++) {
            int inset = (y - min.getY()) / sh * sw;
            int x0 = min.getX() + inset;
            int x1 = max.getX() - inset;
            int z0 = min.getZ() + inset;
            int z1 = max.getZ() - inset;
            if (x0 > x1 || z0 > z1) {
                break;
            }
            platform = new int[] {x0, x1, z0, z1};
            topY = y;
            boolean stepTop = (y - min.getY()) % sh == sh - 1;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edgeX = x == x0 || x == x1;
                    boolean edgeZ = z == z0 || z == z1;
                    BlockState state;
                    if ((edgeX || edgeZ) && stepTop) {
                        state = m.cut().defaultBlockState();
                    } else if (edgeX && edgeZ) {
                        state = m.chiseled().defaultBlockState();
                    } else {
                        state = m.full().defaultBlockState();
                    }
                    put(blocks, x, y, z, state);
                }
            }
        }
        // A small open temple on the top platform
        if (platform != null && platform[1] - platform[0] >= 2 && platform[3] - platform[2] >= 2) {
            int y = topY + 1;
            for (int x = platform[0]; x <= platform[1]; x++) {
                for (int z = platform[2]; z <= platform[3]; z++) {
                    boolean corner = (x == platform[0] || x == platform[1]) && (z == platform[2] || z == platform[3]);
                    if (corner) {
                        put(blocks, x, y, z, m.pillar().defaultBlockState());
                        put(blocks, x, y + 1, z, m.pillar().defaultBlockState());
                    }
                    put(blocks, x, y + 2, z, Build.slab(m.slab(), SlabType.BOTTOM));
                }
            }
        }
        if (!this.entrance) {
            return;
        }
        // A straight stairway up the south side, rising one block per block, cut into the steps where needed
        BlockState stair = Build.stairs(m.stairs(), Direction.NORTH, Half.BOTTOM);
        for (int i = 0; min.getY() + i <= topY; i++) {
            int y = min.getY() + i;
            int z = max.getZ() - i;
            if (z < min.getZ()) {
                break;
            }
            for (int x = cx - 1; x <= cx + 1; x++) {
                put(blocks, x, y, z, stair);
                // Solid under the stairs down to the ground or the pyramid
                for (int below = y - 1; below >= min.getY(); below--) {
                    long key = BlockPos.asLong(x, below, z);
                    BlockState state = blocks.get(key);
                    if (state != null && state != stair) {
                        break;
                    }
                    blocks.put(key, m.full().defaultBlockState());
                }
                // Head room where the stairs run inside the steps
                for (int up = 1; up <= 2; up++) {
                    blocks.remove(BlockPos.asLong(x, y + up, z));
                }
            }
        }
    }

    private void smoothPyramid(Long2ObjectOpenHashMap<BlockState> blocks, Material m, BlockPos min, BlockPos max) {
        int cx = (min.getX() + max.getX()) / 2;
        for (int y = min.getY(); y <= max.getY(); y++) {
            int inset = y - min.getY();
            int x0 = min.getX() + inset;
            int x1 = max.getX() - inset;
            int z0 = min.getZ() + inset;
            int z1 = max.getZ() - inset;
            if (x0 > x1 || z0 > z1) {
                break;
            }
            boolean last = x1 - x0 < 2 || z1 - z0 < 2;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    BlockState state = m.smooth().defaultBlockState();
                    boolean onX = x == x0 || x == x1;
                    boolean onZ = z == z0 || z == z1;
                    if (last && y > min.getY()) {
                        state = m.chiseled().defaultBlockState();
                    } else if (onX && onZ) {
                        state = m.cut().defaultBlockState();
                    } else if (onX || onZ) {
                        Direction facing = x == x0 ? Direction.EAST : x == x1 ? Direction.WEST : z == z0 ? Direction.SOUTH : Direction.NORTH;
                        state = Build.stairs(m.stairs(), facing, Half.BOTTOM);
                    }
                    put(blocks, x, y, z, state);
                }
            }
        }
        if (!this.entrance) {
            return;
        }
        // A corridor into the south side with a carved frame around the opening
        int depth = Math.max(4, (max.getZ() - min.getZ()) / 3);
        for (int y = min.getY() + 1; y <= min.getY() + 3; y++) {
            for (int x = cx - 1; x <= cx + 1; x++) {
                for (int dz = 0; dz < depth; dz++) {
                    blocks.remove(BlockPos.asLong(x, y, max.getZ() - dz));
                }
            }
        }
        for (int dz = 0; dz < depth; dz++) {
            int z = max.getZ() - dz;
            for (int x = cx - 1; x <= cx + 1; x++) {
                if (blocks.containsKey(BlockPos.asLong(x, min.getY() + 4, z))) {
                    put(blocks, x, min.getY() + 4, z, m.chiseled().defaultBlockState());
                }
            }
        }
    }

    /** One obelisk in the middle, or a row of them in a long selection. */
    private void obelisks(Long2ObjectOpenHashMap<BlockState> blocks, Material m, BlockPos min, BlockPos max, Random random) {
        int sizeX = max.getX() - min.getX() + 1;
        int sizeZ = max.getZ() - min.getZ() + 1;
        boolean alongX = sizeX >= sizeZ;
        int length = alongX ? sizeX : sizeZ;
        int width = alongX ? sizeZ : sizeX;
        int count = Math.max(1, length / Math.max(width, 6));
        double gap = length / (double) count;
        for (int i = 0; i < count; i++) {
            int along = (int) Math.floor(gap * (i + 0.5));
            int cx = alongX ? min.getX() + along : (min.getX() + max.getX()) / 2;
            int cz = alongX ? (min.getZ() + max.getZ()) / 2 : min.getZ() + along;
            int base = Math.max(1, Math.min(width, (int) gap) / 4);
            this.obelisk(blocks, m, cx, cz, base, min.getY(), max.getY(), random);
        }
    }

    private void obelisk(Long2ObjectOpenHashMap<BlockState> blocks, Material m, int cx, int cz, int half, int bottom, int top,
                         Random random) {
        // Stepped pedestal
        int pedestal = Math.max(1, half / 2 + 1);
        for (int level = 0; level < 2; level++) {
            int r = half + pedestal - level;
            for (int x = cx - r; x <= cx + r; x++) {
                for (int z = cz - r; z <= cz + r; z++) {
                    put(blocks, x, bottom + level, z, (level == 1 ? m.cut() : m.full()).defaultBlockState());
                }
            }
        }
        int shaftBottom = bottom + 2;
        int tipHeight = half + 1;
        int shaftTop = top - tipHeight;
        for (int y = shaftBottom; y <= shaftTop; y++) {
            double rel = (y - shaftBottom) / (double) Math.max(1, shaftTop - shaftBottom);
            int r = Math.max(0, (int) Math.round(half * (1 - rel * 0.3)));
            for (int x = cx - r; x <= cx + r; x++) {
                for (int z = cz - r; z <= cz + r; z++) {
                    boolean face = x == cx - r || x == cx + r || z == cz - r || z == cz + r;
                    // Carved signs on the faces
                    boolean carved = face && random.nextDouble() < 0.12;
                    put(blocks, x, y, z, (carved ? m.chiseled() : m.smooth()).defaultBlockState());
                }
            }
        }
        // Pyramid shaped tip
        int r = Math.max(0, (int) Math.round(half * 0.7));
        for (int y = shaftTop + 1; y <= top && r >= 0; y++, r--) {
            for (int x = cx - r; x <= cx + r; x++) {
                for (int z = cz - r; z <= cz + r; z++) {
                    BlockState state = r == 0 ? Build.slab(m.slab(), SlabType.BOTTOM) : m.cut().defaultBlockState();
                    put(blocks, x, y, z, state);
                }
            }
        }
    }

    /** Columns around the edge of the selection with beams on top, some broken and fallen. */
    private void colonnade(Long2ObjectOpenHashMap<BlockState> blocks, Material m, BlockPos min, BlockPos max, Random random) {
        int spacing = Math.max(2, this.columnSpacing[0]);
        int bottom = min.getY();
        int top = max.getY();
        int x0 = min.getX();
        int x1 = max.getX();
        int z0 = min.getZ();
        int z1 = max.getZ();
        // Floor
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean border = x == x0 || x == x1 || z == z0 || z == z1;
                put(blocks, x, bottom, z, (border ? m.cut() : (Math.floorMod(x + z, 2) == 0 ? m.smooth() : m.full())).defaultBlockState());
            }
        }
        BlockState pillar = Build.axis(m.pillar().defaultBlockState(), Direction.Axis.Y);
        java.util.List<int[]> columns = new java.util.ArrayList<>();
        for (int x = x0 + 1; x <= x1 - 1; x += spacing) {
            columns.add(new int[] {x, z0 + 1});
            columns.add(new int[] {x, z1 - 1});
        }
        for (int z = z0 + 1 + spacing; z <= z1 - 1 - spacing / 2; z += spacing) {
            columns.add(new int[] {x0 + 1, z});
            columns.add(new int[] {x1 - 1, z});
        }
        int capital = top - 1;
        for (int[] c : columns) {
            put(blocks, c[0], bottom + 1, c[1], m.chiseled().defaultBlockState());
            for (int y = bottom + 2; y < capital; y++) {
                put(blocks, c[0], y, c[1], pillar);
            }
            put(blocks, c[0], capital, c[1], m.chiseled().defaultBlockState());
        }
        // Beams along the edges
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            put(blocks, x, top, z0 + 1, m.cut().defaultBlockState());
            put(blocks, x, top, z1 - 1, m.cut().defaultBlockState());
        }
        for (int z = z0 + 1; z <= z1 - 1; z++) {
            put(blocks, x0 + 1, top, z, m.cut().defaultBlockState());
            put(blocks, x1 - 1, top, z, m.cut().defaultBlockState());
        }
        // Some columns are broken off, their drums lie on the floor
        double broken = 0.2 + this.decay[0] * 0.6;
        for (int[] c : columns) {
            if (random.nextDouble() >= broken) {
                continue;
            }
            int cut = bottom + 2 + random.nextInt(Math.max(1, capital - bottom - 2));
            for (int y = cut; y <= top; y++) {
                blocks.remove(BlockPos.asLong(c[0], y, c[1]));
            }
            // Beam above the gap falls too
            for (int d = -spacing / 2; d <= spacing / 2; d++) {
                blocks.remove(BlockPos.asLong(c[0] + d, top, c[1]));
                blocks.remove(BlockPos.asLong(c[0], top, c[1] + d));
            }
            Direction fall = Direction.Plane.HORIZONTAL.getRandomDirection(net.minecraft.util.RandomSource.create(random.nextLong()));
            int drums = Math.min(capital - cut, 2 + random.nextInt(3));
            for (int k = 1; k <= drums; k++) {
                int fx = c[0] + fall.getStepX() * (k + 1);
                int fz = c[1] + fall.getStepZ() * (k + 1);
                if (fx > x0 && fx < x1 && fz > z0 && fz < z1) {
                    put(blocks, fx, bottom + 1, fz, Build.axis(m.pillar().defaultBlockState(), fall.getAxis()));
                }
            }
        }
    }

    // ---- Weathering and sand ----

    /** Exposed blocks wear away and crack, more towards the top. */
    private void weather(Long2ObjectOpenHashMap<BlockState> blocks, Material m, BlockPos min, BlockPos max, long seed) {
        int height = Math.max(1, max.getY() - min.getY());
        long[] keys = blocks.keySet().toLongArray();
        for (long key : keys) {
            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            int exposed = 0;
            for (Direction d : Direction.values()) {
                if (!blocks.containsKey(BlockPos.asLong(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ()))) {
                    exposed++;
                }
            }
            if (exposed == 0) {
                continue;
            }
            double rel = (y - min.getY()) / (double) height;
            double r = Fx.rand(x, y, z, seed + 1);
            double n = Fx.fbm(x * 0.15, y * 0.15, z * 0.15, seed + 2, 2) * 0.5 + 0.5;
            double remove = this.decay[0] * (0.08 + rel * 0.35 + exposed * 0.05) * (0.4 + n);
            if (y > min.getY() && r < remove) {
                blocks.remove(key);
            } else if (r < remove + this.decay[0] * 0.25) {
                blocks.put(key, (Fx.rand(x, y, z, seed + 3) < 0.5 ? m.full() : m.smooth()).defaultBlockState());
            }
        }
    }

    /** Drifting sand around and against the building, a bit higher on the windward side. */
    private void bury(Canvas canvas, SelectionBuffer selection, Long2ObjectOpenHashMap<BlockState> blocks, Material m,
                      BlockPos min, BlockPos max, long seed) {
        BlockState sand = m.sand().defaultBlockState();
        int height = max.getY() - min.getY() + 1;
        double level = this.burial[0] * height * 0.6;
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                double n = Fx.fbm(x * 0.05, 0, z * 0.05, seed + 4, 3) * 0.5 + 0.5;
                double drift = (x - min.getX()) / (double) Math.max(1, max.getX() - min.getX());
                int sandTop = min.getY() + (int) Math.round(level * (0.35 + n * 0.8) * (0.7 + drift * 0.5));
                for (int y = min.getY(); y <= Math.min(sandTop, max.getY()); y++) {
                    if (selection.contains(x, y, z) && canvas.free(x, y, z)) {
                        canvas.set(x, y, z, sand);
                    }
                }
            }
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("desert_ruins.building", this.building, BUILDING_KEYS, "desert_ruins.building.");
        changed |= TreeTool.combo("desert_ruins.material", this.material, MATERIAL_KEYS, "desert_ruins.material.");
        if (this.building[0] == STEPPED) {
            changed |= ImGui.sliderInt(t("desert_ruins.step_height"), this.stepHeight, 1, 6);
            changed |= ImGui.sliderInt(t("desert_ruins.step_width"), this.stepWidth, 1, 4);
        }
        if (this.building[0] == COLONNADE) {
            changed |= ImGui.sliderInt(t("desert_ruins.column_spacing"), this.columnSpacing, 2, 8);
        }
        if (this.building[0] == STEPPED || this.building[0] == SMOOTH) {
            if (ImGui.checkbox(t("desert_ruins.entrance"), this.entrance)) {
                this.entrance = !this.entrance;
                changed = true;
            }
        }
        changed |= ImGui.sliderFloat(t("desert_ruins.decay"), this.decay, 0f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("desert_ruins.burial"), this.burial, 0f, 1f, "%.2f");
        changed |= Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "desert_ruins.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Building", this.building[0]);
        tag.putInt("Material", this.material[0]);
        tag.putInt("StepHeight", this.stepHeight[0]);
        tag.putInt("StepWidth", this.stepWidth[0]);
        tag.putInt("ColumnSpacing", this.columnSpacing[0]);
        tag.putBoolean("Entrance", this.entrance);
        tag.putFloat("Decay", this.decay[0]);
        tag.putFloat("Burial", this.burial[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.building[0] = Math.clamp(tag.getIntOr("Building", STEPPED), 0, BUILDING_KEYS.length - 1);
        this.material[0] = Math.clamp(tag.getIntOr("Material", 0), 0, MATERIAL_KEYS.length - 1);
        this.stepHeight[0] = Math.clamp(tag.getIntOr("StepHeight", 2), 1, 6);
        this.stepWidth[0] = Math.clamp(tag.getIntOr("StepWidth", 2), 1, 4);
        this.columnSpacing[0] = Math.clamp(tag.getIntOr("ColumnSpacing", 4), 2, 8);
        this.entrance = tag.getBooleanOr("Entrance", true);
        this.decay[0] = tag.getFloatOr("Decay", 0.3f);
        this.burial[0] = tag.getFloatOr("Burial", 0.25f);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }
}
