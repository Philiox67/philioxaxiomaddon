package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Turns the rock in the selection into geological layers: a rock palette laid down in bands of varying
 * thickness, tilted, folded, warped and broken by faults. Builds stay untouched unless all solid blocks are
 * chosen, and the layers can be kept to the surface so the inside of a mountain is not rewritten.
 */
public class StrataTool extends SelectionEditTool {

    private static final String[] REPLACE_KEYS = {"natural", "all"};

    private final int[] palette = {0};
    private final BlockListUi custom = new BlockListUi(List.of(Blocks.STONE.defaultBlockState(),
        Blocks.ANDESITE.defaultBlockState(), Blocks.TUFF.defaultBlockState()), 2, 12, 5100);
    private final float[] thickness = {3f};
    private final float[] variation = {0.6f};
    private final float[] tilt = {8f};
    private final float[] direction = {30f};
    private final float[] foldAmplitude = {0f};
    private final float[] foldWavelength = {60f};
    private final float[] warp = {0.3f};
    private final float[] rough = {0.35f};
    private final int[] faults = {0};
    private final float[] faultOffset = {4f};
    private final int[] replace = {0};
    private final int[] depth = {0};
    private final int[] variant = {1};
    private boolean keepSoil = true;

    @Override
    protected String id() {
        return "strata";
    }

    @Override
    public String name() {
        return t("tool.strata");
    }

    @Override
    public char iconChar() {
        return AddonIcons.STRATA;
    }

    @Override
    protected String historyKey() {
        return "history.strata";
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        long seed = this.variant[0] * 9173L;
        List<Geology.Rock> rocks = this.palette[0] == Geology.CUSTOM ? Geology.custom(this.custom.blocks())
            : Geology.palette(this.palette[0]);
        double cx = (min.getX() + max.getX()) / 2.0;
        double cz = (min.getZ() + max.getZ()) / 2.0;
        double spread = Math.max(max.getX() - min.getX(), max.getZ() - min.getZ());
        Geology.Field field = new Geology.Field(this.tilt[0], this.direction[0], this.foldAmplitude[0],
            this.foldWavelength[0], this.warp[0], this.rough[0],
            Geology.faults(this.faults[0], this.faultOffset[0], cx, cz, spread * 0.8, seed), seed);
        // Range of the layer value over the selection, generously padded for tilt, folds and faults
        double pad = spread * Math.sin(Math.toRadians(this.tilt[0])) + this.foldAmplitude[0] + this.warp[0] * 8
            + this.faults[0] * this.faultOffset[0] * 1.5 + 8;
        Geology.Layers layers = new Geology.Layers(rocks, min.getY() - pad, max.getY() + pad,
            this.thickness[0], this.variation[0], seed);
        boolean all = this.replace[0] == 1;
        int depthLimit = this.depth[0];
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                // Depth below the nearest air above, for the surface only mode
                int sinceAir = depthLimit > 0 ? (canvas.free(x, max.getY() + 1, z) ? 0 : depthLimit) : 0;
                for (int y = max.getY(); y >= min.getY(); y--) {
                    BlockState state = canvas.get(x, y, z);
                    if (state.isAir() || state.canBeReplaced()) {
                        sinceAir = 0;
                        continue;
                    }
                    sinceAir++;
                    if (!selection.contains(x, y, z)) {
                        continue;
                    }
                    if (depthLimit > 0 && sinceAir > depthLimit && !this.sideExposed(canvas, x, y, z)) {
                        continue;
                    }
                    if (!all && !Geology.natural(state)) {
                        continue;
                    }
                    if (this.keepSoil && soil(state)) {
                        continue;
                    }
                    if (!canvas.solid(x, y, z)) {
                        continue;
                    }
                    BlockState rock = layers.at(field.value(x, y, z));
                    if (rock != state) {
                        canvas.set(x, y, z, rock);
                    }
                }
            }
        }
    }

    private static boolean soil(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
            || state.is(Blocks.MYCELIUM) || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.MUD)
            || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK)
            || state.is(Blocks.CLAY);
    }

    /** Cliff faces count as surface too, so the layers show on walls and not only from above. */
    private boolean sideExposed(Canvas canvas, int x, int y, int z) {
        int d = this.depth[0];
        for (int k = 1; k <= d; k++) {
            if (canvas.free(x + k, y, z) || canvas.free(x - k, y, z) || canvas.free(x, y, z + k) || canvas.free(x, y, z - k)
                || canvas.free(x, y - k, z)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("strata.palette", this.palette, Geology.PALETTE_KEYS, "strata.palette.");
        if (this.palette[0] == Geology.CUSTOM) {
            changed |= this.custom.display(t("strata.add_rock"));
        }
        ImGuiHelper.separatorWithText(t("strata.layers"));
        changed |= ImGui.sliderFloat(t("strata.thickness"), this.thickness, 1f, 16f, "%.1f");
        changed |= ImGui.sliderFloat(t("strata.variation"), this.variation, 0f, 1f, "%.2f");
        changed |= ImGui.sliderFloat(t("strata.rough"), this.rough, 0f, 1f, "%.2f");
        ImGuiHelper.separatorWithText(t("strata.shape"));
        changed |= ImGui.sliderFloat(t("strata.tilt"), this.tilt, 0f, 70f, "%.0f°");
        changed |= ImGui.sliderFloat(t("strata.direction"), this.direction, 0f, 360f, "%.0f°");
        changed |= ImGui.sliderFloat(t("strata.fold"), this.foldAmplitude, 0f, 30f, "%.1f");
        if (this.foldAmplitude[0] > 0) {
            changed |= ImGui.sliderFloat(t("strata.fold_wavelength"), this.foldWavelength, 10f, 250f, "%.0f");
        }
        changed |= ImGui.sliderFloat(t("strata.warp"), this.warp, 0f, 1f, "%.2f");
        changed |= ImGui.sliderInt(t("strata.faults"), this.faults, 0, 8);
        if (this.faults[0] > 0) {
            changed |= ImGui.sliderFloat(t("strata.fault_offset"), this.faultOffset, 1f, 24f, "%.1f");
        }
        ImGuiHelper.separatorWithText(t("strata.where"));
        changed |= TreeTool.combo("strata.replace", this.replace, REPLACE_KEYS, "strata.replace.");
        changed |= ImGui.sliderInt(t("strata.depth"), this.depth, 0, 16);
        if (ImGui.checkbox(t("strata.keep_soil"), this.keepSoil)) {
            this.keepSoil = !this.keepSoil;
            changed = true;
        }
        changed |= Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "strata.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Palette", this.palette[0]);
        this.custom.write(tag, "Custom");
        tag.putFloat("Thickness", this.thickness[0]);
        tag.putFloat("Variation", this.variation[0]);
        tag.putFloat("Tilt", this.tilt[0]);
        tag.putFloat("Direction", this.direction[0]);
        tag.putFloat("Fold", this.foldAmplitude[0]);
        tag.putFloat("FoldWavelength", this.foldWavelength[0]);
        tag.putFloat("Warp", this.warp[0]);
        tag.putFloat("Rough", this.rough[0]);
        tag.putInt("Faults", this.faults[0]);
        tag.putFloat("FaultOffset", this.faultOffset[0]);
        tag.putInt("Replace", this.replace[0]);
        tag.putInt("Depth", this.depth[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("KeepSoil", this.keepSoil);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.palette[0] = Math.clamp(tag.getIntOr("Palette", 0), 0, Geology.PALETTE_KEYS.length - 1);
        this.custom.read(tag, "Custom");
        this.thickness[0] = Math.clamp(tag.getFloatOr("Thickness", 3f), 1f, 16f);
        this.variation[0] = tag.getFloatOr("Variation", 0.6f);
        this.tilt[0] = tag.getFloatOr("Tilt", 8f);
        this.direction[0] = tag.getFloatOr("Direction", 30f);
        this.foldAmplitude[0] = tag.getFloatOr("Fold", 0f);
        this.foldWavelength[0] = tag.getFloatOr("FoldWavelength", 60f);
        this.warp[0] = tag.getFloatOr("Warp", 0.3f);
        this.rough[0] = tag.getFloatOr("Rough", 0.35f);
        this.faults[0] = Math.clamp(tag.getIntOr("Faults", 0), 0, 8);
        this.faultOffset[0] = tag.getFloatOr("FaultOffset", 4f);
        this.replace[0] = Math.clamp(tag.getIntOr("Replace", 0), 0, REPLACE_KEYS.length - 1);
        this.depth[0] = Math.clamp(tag.getIntOr("Depth", 0), 0, 16);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.keepSoil = tag.getBooleanOr("KeepSoil", true);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }
}
