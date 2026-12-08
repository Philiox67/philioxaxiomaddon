package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

/** Island generator: right click on water (or ground, or anywhere for a floating island). */
public class IslandTool extends PointEditTool {

    private final IslandGenerator island = new IslandGenerator();

    private final int[] type = {IslandGenerator.TROPICAL};
    private final int[] radius = {20};
    private final int[] height = {12};
    private final int[] beach = {3};
    private final float[] vegetation = {0.5f};
    private final float[] rocks = {0.3f};
    private final int[] lift = {25};
    private boolean waterfall = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "island";
    }

    @Override
    public String name() {
        return t("tool.island");
    }

    @Override
    public char iconChar() {
        return AddonIcons.ISLAND;
    }

    @Override
    protected String historyKey() {
        return "history.island";
    }

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        IslandGenerator g = this.island;
        g.type = this.type[0];
        g.radius = this.radius[0];
        g.height = this.height[0];
        g.beach = this.beach[0];
        g.vegetation = this.vegetation[0];
        g.rocks = this.rocks[0];
        g.lift = this.lift[0];
        g.waterfall = this.waterfall;
        g.seed = this.variant[0];
        g.generate(canvas, anchor.getX(), anchor.getY(), anchor.getZ());
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("island.type", this.type, IslandGenerator.TYPE_KEYS, "island.type.");
        changed |= ImGui.sliderInt(t("island.radius"), this.radius, 5, 120);
        changed |= ImGui.sliderInt(t("island.height"), this.height, 2, 80);
        boolean floating = this.type[0] == IslandGenerator.FLOATING;
        if (floating) {
            changed |= ImGui.sliderInt(t("island.lift"), this.lift, 0, 150);
            if (ImGui.checkbox(t("island.waterfall"), this.waterfall)) {
                this.waterfall = !this.waterfall;
                changed = true;
            }
        } else {
            changed |= ImGui.sliderInt(t("island.beach"), this.beach, 0, 10);
        }
        changed |= ImGui.sliderFloat(t("island.vegetation"), this.vegetation, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("island.rocks"), this.rocks, 0.0f, 1.0f, "%.2f");
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        ImGui.textWrapped(t(floating ? "island.hint_floating" : "island.hint"));
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Type", this.type[0]);
        tag.putInt("Radius", this.radius[0]);
        tag.putInt("Height", this.height[0]);
        tag.putInt("Beach", this.beach[0]);
        tag.putFloat("Vegetation", this.vegetation[0]);
        tag.putFloat("Rocks", this.rocks[0]);
        tag.putInt("Lift", this.lift[0]);
        tag.putBoolean("Waterfall", this.waterfall);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.type[0] = Math.clamp(tag.getIntOr("Type", 0), 0, IslandGenerator.TYPE_KEYS.length - 1);
        this.radius[0] = Math.clamp(tag.getIntOr("Radius", 20), 5, 120);
        this.height[0] = Math.clamp(tag.getIntOr("Height", 12), 2, 80);
        this.beach[0] = Math.clamp(tag.getIntOr("Beach", 3), 0, 10);
        this.vegetation[0] = tag.getFloatOr("Vegetation", 0.5f);
        this.rocks[0] = tag.getFloatOr("Rocks", 0.3f);
        this.lift[0] = Math.clamp(tag.getIntOr("Lift", 25), 0, 150);
        this.waterfall = tag.getBooleanOr("Waterfall", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
