package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Coral reef and underwater decoration in the selection: only the water in it is changed. */
public class CoralReefTool extends SelectionEditTool {

    private final CoralReefGenerator reef = new CoralReefGenerator();

    private final int[] style = {CoralReefGenerator.TROPICAL};
    private final float[] amount = {0.5f};
    private final int[] reefHeight = {6};
    private final float[] plants = {0.6f};
    private final float[] kelp = {0.3f};
    private final int[] kelpHeight = {12};
    private final float[] pickles = {0.3f};
    private final float[] floor = {0.4f};
    private final int[] bubbles = {0};
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "coral_reef";
    }

    @Override
    public String name() {
        return t("tool.coral_reef");
    }

    @Override
    public char iconChar() {
        return AddonIcons.CORAL;
    }

    @Override
    protected String historyKey() {
        return "history.coral_reef";
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        CoralReefGenerator g = this.reef;
        g.style = this.style[0];
        g.reef = this.amount[0];
        g.reefHeight = this.reefHeight[0];
        g.plants = this.plants[0];
        g.kelp = this.kelp[0];
        g.kelpHeight = this.kelpHeight[0];
        g.pickles = this.pickles[0];
        g.floor = this.floor[0];
        g.bubbles = this.bubbles[0];
        g.seed = this.variant[0];
        g.generate(canvas, selection::contains, min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("coral_reef.style", this.style, CoralReefGenerator.STYLE_KEYS, "coral_reef.style.");
        changed |= ImGui.sliderFloat(t("coral_reef.amount"), this.amount, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderInt(t("coral_reef.height"), this.reefHeight, 1, 30);
        changed |= ImGui.sliderFloat(t("coral_reef.plants"), this.plants, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("coral_reef.kelp"), this.kelp, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderInt(t("coral_reef.kelp_height"), this.kelpHeight, 2, 40);
        changed |= ImGui.sliderFloat(t("coral_reef.pickles"), this.pickles, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("coral_reef.floor"), this.floor, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderInt(t("coral_reef.bubbles"), this.bubbles, 0, 50);
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "coral_reef.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Style", this.style[0]);
        tag.putFloat("Amount", this.amount[0]);
        tag.putInt("ReefHeight", this.reefHeight[0]);
        tag.putFloat("Plants", this.plants[0]);
        tag.putFloat("Kelp", this.kelp[0]);
        tag.putInt("KelpHeight", this.kelpHeight[0]);
        tag.putFloat("Pickles", this.pickles[0]);
        tag.putFloat("Floor", this.floor[0]);
        tag.putInt("Bubbles", this.bubbles[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.style[0] = Math.clamp(tag.getIntOr("Style", 0), 0, CoralReefGenerator.STYLE_KEYS.length - 1);
        this.amount[0] = tag.getFloatOr("Amount", 0.5f);
        this.reefHeight[0] = Math.clamp(tag.getIntOr("ReefHeight", 6), 1, 30);
        this.plants[0] = tag.getFloatOr("Plants", 0.6f);
        this.kelp[0] = tag.getFloatOr("Kelp", 0.3f);
        this.kelpHeight[0] = Math.clamp(tag.getIntOr("KelpHeight", 12), 2, 40);
        this.pickles[0] = tag.getFloatOr("Pickles", 0.3f);
        this.floor[0] = tag.getFloatOr("Floor", 0.4f);
        this.bubbles[0] = Math.clamp(tag.getIntOr("Bubbles", 0), 0, 50);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
