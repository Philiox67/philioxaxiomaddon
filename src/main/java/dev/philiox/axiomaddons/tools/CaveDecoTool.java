package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Cave decoration inside the selection: cobwebs, vines, stalactites, bones, sculk, crystals, mine supports. */
public class CaveDecoTool extends SelectionEditTool {

    private final CaveDecoGenerator deco = new CaveDecoGenerator();

    private final int[] style = {CaveDecoGenerator.SPOOKY};
    private final float[] cobwebs = {0.5f};
    private final float[] ceiling = {0.5f};
    private final float[] floor = {0.5f};
    private final float[] walls = {0.4f};
    private boolean onlyCovered = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "cave_deco";
    }

    @Override
    public String name() {
        return t("tool.cave_deco");
    }

    @Override
    public char iconChar() {
        return AddonIcons.COBWEB;
    }

    @Override
    protected String historyKey() {
        return "history.cave_deco";
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        CaveDecoGenerator g = this.deco;
        g.style = this.style[0];
        g.cobwebs = this.cobwebs[0];
        g.ceiling = this.ceiling[0];
        g.floor = this.floor[0];
        g.walls = this.walls[0];
        g.onlyCovered = this.onlyCovered;
        g.seed = this.variant[0];
        g.generate(canvas, selection::contains, min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("cave_deco.style", this.style, CaveDecoGenerator.STYLE_KEYS, "cave_deco.style.");
        changed |= ImGui.sliderFloat(t("cave_deco.cobwebs"), this.cobwebs, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("cave_deco.ceiling"), this.ceiling, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("cave_deco.floor"), this.floor, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("cave_deco.walls"), this.walls, 0.0f, 1.0f, "%.2f");
        if (ImGui.checkbox(t("cave_deco.only_covered"), this.onlyCovered)) {
            this.onlyCovered = !this.onlyCovered;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "cave_deco.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Style", this.style[0]);
        tag.putFloat("Cobwebs", this.cobwebs[0]);
        tag.putFloat("Ceiling", this.ceiling[0]);
        tag.putFloat("Floor", this.floor[0]);
        tag.putFloat("Walls", this.walls[0]);
        tag.putBoolean("OnlyCovered", this.onlyCovered);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.style[0] = Math.clamp(tag.getIntOr("Style", 0), 0, CaveDecoGenerator.STYLE_KEYS.length - 1);
        this.cobwebs[0] = tag.getFloatOr("Cobwebs", 0.5f);
        this.ceiling[0] = tag.getFloatOr("Ceiling", 0.5f);
        this.floor[0] = tag.getFloatOr("Floor", 0.5f);
        this.walls[0] = tag.getFloatOr("Walls", 0.4f);
        this.onlyCovered = tag.getBooleanOr("OnlyCovered", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
