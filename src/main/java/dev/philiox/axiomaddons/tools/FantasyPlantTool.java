package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

/** Giant mushrooms and fantasy plants on the clicked spot, one or a whole field. */
public class FantasyPlantTool extends PointEditTool {

    private static final String[] COLOUR_KEYS;

    static {
        String[] colours = Fx.colourKeys();
        COLOUR_KEYS = new String[colours.length + 1];
        COLOUR_KEYS[0] = "natural";
        System.arraycopy(colours, 0, COLOUR_KEYS, 1, colours.length);
    }

    private final FantasyPlantGenerator plants = new FantasyPlantGenerator();

    private final int[] type = {FantasyPlantGenerator.BELL};
    private final int[] colour = {0};
    private final int[] height = {14};
    private final float[] glow = {0.5f};
    private final int[] count = {1};
    private final int[] spread = {12};
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "fantasy_plants";
    }

    @Override
    public String name() {
        return t("tool.fantasy_plants");
    }

    @Override
    public char iconChar() {
        return AddonIcons.MUSHROOM;
    }

    @Override
    protected String historyKey() {
        return "history.fantasy_plants";
    }

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        FantasyPlantGenerator g = this.plants;
        g.type = this.type[0];
        g.colour = this.colour[0] - 1;
        g.height = this.height[0];
        g.glow = this.glow[0];
        g.count = this.count[0];
        g.spread = this.spread[0];
        g.seed = this.variant[0];
        g.generate(canvas, anchor.getX(), anchor.getY(), anchor.getZ());
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("plants.type", this.type, FantasyPlantGenerator.TYPE_KEYS, "plants.type.");
        changed |= TreeTool.combo("effect.colour", this.colour, COLOUR_KEYS, "colour.");
        changed |= ImGui.sliderInt(t("plants.height"), this.height, 4, 60);
        changed |= ImGui.sliderFloat(t("plants.glow"), this.glow, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderInt(t("plants.count"), this.count, 1, 40);
        if (this.count[0] > 1) {
            changed |= ImGui.sliderInt(t("plants.spread"), this.spread, 4, 80);
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Type", this.type[0]);
        tag.putInt("Colour", this.colour[0]);
        tag.putInt("Height", this.height[0]);
        tag.putFloat("Glow", this.glow[0]);
        tag.putInt("Count", this.count[0]);
        tag.putInt("Spread", this.spread[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.type[0] = Math.clamp(tag.getIntOr("Type", 0), 0, FantasyPlantGenerator.TYPE_KEYS.length - 1);
        this.colour[0] = Math.clamp(tag.getIntOr("Colour", 0), 0, COLOUR_KEYS.length - 1);
        this.height[0] = Math.clamp(tag.getIntOr("Height", 14), 4, 60);
        this.glow[0] = tag.getFloatOr("Glow", 0.5f);
        this.count[0] = Math.clamp(tag.getIntOr("Count", 1), 1, 40);
        this.spread[0] = Math.clamp(tag.getIntOr("Spread", 12), 4, 80);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
