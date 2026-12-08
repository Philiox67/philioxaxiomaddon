package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.block_maps.BlockColourMap;
import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Paints light and shadow into the blocks of the selection, like a painter would: the sun comes from a chosen
 * direction, faces turned towards it get lighter blocks, faces turned away and everything in the shadow of other
 * blocks gets darker ones, and crevices get ambient occlusion. Optionally warm light and cool shadows.
 * Only full blocks are swapped, for blocks of a similar colour with more or less brightness.
 */
public class ShadowTool extends SelectionEditTool {

    private static final Direction[] FACES = Direction.values();

    private final int[] azimuth = {135};
    private final int[] elevation = {40};
    private final float[] shadow = {0.5f};
    private final float[] highlight = {0.35f};
    private final float[] occlusion = {0.3f};
    private final float[] temperature = {0.3f};
    private boolean castShadows = true;
    private final int[] rayLength = {48};
    private final int[] steps = {4};
    private boolean fullBlocksOnly = true;
    private int lastFilterVersion = -1;

    @Override
    protected String id() {
        return "shadow";
    }

    @Override
    public String name() {
        return t("tool.shadow");
    }

    @Override
    public char iconChar() {
        return AddonIcons.SHADOW;
    }

    @Override
    protected String historyKey() {
        return "history.shadow";
    }

    @Override
    public void render(com.moulberry.axiom.render.AxiomWorldRenderContext rc) {
        if (BlockFilter.version() != this.lastFilterVersion) {
            this.lastFilterVersion = BlockFilter.version();
            this.dirty = true;
        }
        super.render(rc);
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        double az = Math.toRadians(this.azimuth[0]);
        double el = Math.toRadians(this.elevation[0]);
        // Towards the sun; azimuth 0 is north, 90 east
        double lx = Math.cos(el) * Math.sin(az);
        double ly = Math.sin(el);
        double lz = -Math.cos(el) * Math.cos(az);
        int flags = BlockColourMap.FLAG_SOLID | BlockColourMap.FLAG_OPAQUE | BlockColourMap.FLAG_FULL_CUBE
            | BlockColourMap.FLAG_NO_ORES | BlockColourMap.FLAG_NO_GLAZED_TERRACOTTA | BlockColourMap.FLAG_NO_TILE_ENTITIES;
        Map<Long, BlockState> cache = new HashMap<>();
        Map<Block, Integer> ids = new HashMap<>();
        int levels = Math.max(2, this.steps[0]);

        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    if (!selection.contains(x, y, z)) {
                        continue;
                    }
                    BlockState state = canvas.get(x, y, z);
                    if (state.isAir() || !BlockColourMap.isFullSolidOpaque(state)) {
                        continue;
                    }
                    // Faces open to the air and how much they look at the sun
                    double lit = -1;
                    boolean exposed = false;
                    for (Direction d : FACES) {
                        if (canvas.solid(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ())) {
                            continue;
                        }
                        exposed = true;
                        lit = Math.max(lit, d.getStepX() * lx + d.getStepY() * ly + d.getStepZ() * lz);
                    }
                    if (!exposed) {
                        continue;
                    }
                    boolean inShadow = lit <= 0;
                    if (!inShadow && this.castShadows) {
                        inShadow = this.blocked(canvas, x, y, z, lx, ly, lz);
                    }
                    double ao = 0;
                    if (this.occlusion[0] > 0) {
                        int solid = 0;
                        for (int dx = -1; dx <= 1; dx++) {
                            for (int dy = -1; dy <= 1; dy++) {
                                for (int dz = -1; dz <= 1; dz++) {
                                    if ((dx != 0 || dy != 0 || dz != 0) && canvas.solid(x + dx, y + dy, z + dz)) {
                                        solid++;
                                    }
                                }
                            }
                        }
                        // A flat open surface has 17 solid neighbours, more means a corner or crevice
                        ao = Math.clamp((solid - 17) / 8.0, 0, 1);
                    }
                    double light;
                    if (inShadow) {
                        light = -this.shadow[0] * (0.6 + 0.4 * Math.max(0, -lit));
                    } else {
                        light = this.highlight[0] * lit;
                    }
                    light -= ao * this.occlusion[0] * 0.6;
                    // Snap to a few brightness levels, so the result looks painted and not noisy
                    int level = (int) Math.round(Math.clamp(light, -1, 1) * levels);
                    if (level == 0) {
                        continue;
                    }
                    Block block = state.getBlock();
                    Integer id = ids.computeIfAbsent(block, b -> ids.size());
                    long key = (long) id << 8 | (level + 64);
                    BlockState result = cache.get(key);
                    if (result == null && !cache.containsKey(key)) {
                        result = this.shade(block, level / (double) levels, flags);
                        cache.put(key, result);
                    }
                    if (result != null && result.getBlock() != block) {
                        canvas.set(x, y, z, result);
                    }
                }
            }
        }
    }

    /** Whether something solid lies between the block and the sun. */
    private boolean blocked(Canvas canvas, int x, int y, int z, double lx, double ly, double lz) {
        double px = x + 0.5;
        double py = y + 0.5;
        double pz = z + 0.5;
        int max = this.rayLength[0] * 2;
        for (int i = 2; i <= max; i++) {
            double t = i * 0.5;
            int bx = (int) Math.floor(px + lx * t);
            int by = (int) Math.floor(py + ly * t);
            int bz = (int) Math.floor(pz + lz * t);
            if (by > canvas.maxY()) {
                return false;
            }
            if ((bx != x || by != y || bz != z) && canvas.solid(bx, by, bz)) {
                return true;
            }
        }
        return false;
    }

    /** A block like this one, lighter (positive) or darker (negative). */
    private BlockState shade(Block block, double amount, int flags) {
        Vec3 lab = BlockColourMap.getLab(block);
        if (lab == null) {
            return null;
        }
        double l = Math.clamp(lab.x + amount * 45, 0, 100);
        // Warm, yellowish light and cool, bluish shadows
        double b = lab.z + amount * this.temperature[0] * 25;
        double a = lab.y + amount * this.temperature[0] * 4;
        return BlockFilter.firstAllowed(BlockColourMap.getNearestLabN(l, a, b, 48, flags), this.fullBlocksOnly);
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = ImGui.sliderInt(t("shadow.azimuth"), this.azimuth, 0, 359);
        changed |= ImGui.sliderInt(t("shadow.elevation"), this.elevation, 5, 89);
        changed |= ImGui.sliderFloat(t("shadow.shadow"), this.shadow, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("shadow.highlight"), this.highlight, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("shadow.occlusion"), this.occlusion, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("shadow.temperature"), this.temperature, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderInt(t("shadow.steps"), this.steps, 2, 8);
        if (ImGui.checkbox(t("shadow.cast"), this.castShadows)) {
            this.castShadows = !this.castShadows;
            changed = true;
        }
        if (this.castShadows) {
            changed |= ImGui.sliderInt(t("shadow.ray"), this.rayLength, 4, 160);
        }
        if (ImGui.checkbox(t("gradient.full_blocks"), this.fullBlocksOnly)) {
            this.fullBlocksOnly = !this.fullBlocksOnly;
            changed = true;
        }
        changed |= BlockFilter.displayOptions();
        this.footer(changed, "shadow.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Azimuth", this.azimuth[0]);
        tag.putInt("Elevation", this.elevation[0]);
        tag.putFloat("Shadow", this.shadow[0]);
        tag.putFloat("Highlight", this.highlight[0]);
        tag.putFloat("Occlusion", this.occlusion[0]);
        tag.putFloat("Temperature", this.temperature[0]);
        tag.putInt("Steps", this.steps[0]);
        tag.putBoolean("Cast", this.castShadows);
        tag.putInt("Ray", this.rayLength[0]);
        tag.putBoolean("FullBlocksOnly", this.fullBlocksOnly);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.azimuth[0] = Math.clamp(tag.getIntOr("Azimuth", 135), 0, 359);
        this.elevation[0] = Math.clamp(tag.getIntOr("Elevation", 40), 5, 89);
        this.shadow[0] = tag.getFloatOr("Shadow", 0.5f);
        this.highlight[0] = tag.getFloatOr("Highlight", 0.35f);
        this.occlusion[0] = tag.getFloatOr("Occlusion", 0.3f);
        this.temperature[0] = tag.getFloatOr("Temperature", 0.3f);
        this.steps[0] = Math.clamp(tag.getIntOr("Steps", 4), 2, 8);
        this.castShadows = tag.getBooleanOr("Cast", true);
        this.rayLength[0] = Math.clamp(tag.getIntOr("Ray", 48), 4, 160);
        this.fullBlocksOnly = tag.getBooleanOr("FullBlocksOnly", true);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
