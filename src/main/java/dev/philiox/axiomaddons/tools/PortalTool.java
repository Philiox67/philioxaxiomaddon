package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

/**
 * Portal generator: right click the ground, the portal stands there facing you. Fifteen shapes, twenty styles, ten surroundings (mountain, cave, tree, floating island and more), a swirling
 * membrane or real portal blocks, steps, pillars, floating fragments, a rune circle, energy and corrupted ground.
 */
public class PortalTool extends PointEditTool {

    private final PortalGenerator portal = new PortalGenerator();

    private final int[] shape = {PortalGenerator.ROUND};
    private final int[] style = {PortalGenerator.NETHER};
    private final int[] membrane = {PortalGenerator.SWIRL};
    private final int[] width = {9};
    private final int[] height = {13};
    private final int[] thickness = {2};
    private final int[] depth = {1};
    private final int[] arms = {3};
    private final int[] colour = {0};
    private final int[] steps = {1};
    private boolean pillars = true;
    private final int[] fragments = {12};
    private boolean runes = true;
    private final int[] energy = {20};
    private final int[] corruption = {10};
    private final float[] ruin = {0f};
    private final int[] variant = {1};
    private final int[] setting = {PortalGenerator.STANDALONE};
    private final float[] settingSize = {1f};

    @Override
    protected String id() {
        return "portal";
    }

    @Override
    public String name() {
        return t("tool.portal");
    }

    @Override
    public char iconChar() {
        return AddonIcons.PORTAL;
    }

    @Override
    protected String historyKey() {
        return "history.portal";
    }

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        PortalGenerator g = this.portal;
        g.shape = this.shape[0];
        g.style = this.style[0];
        g.membrane = this.membrane[0];
        g.width = this.width[0];
        g.height = this.height[0];
        g.thickness = this.thickness[0];
        g.depth = this.depth[0];
        g.arms = this.arms[0];
        g.colour = this.colour[0];
        g.steps = this.steps[0];
        g.pillars = this.pillars;
        g.fragments = this.fragments[0];
        g.runes = this.runes;
        g.energy = this.energy[0];
        g.corruption = this.corruption[0];
        g.ruin = this.ruin[0];
        g.seed = this.variant[0];
        g.setting = this.setting[0];
        g.settingSize = this.settingSize[0];
        double dx = this.viewFrom.x - (anchor.getX() + 0.5);
        double dz = this.viewFrom.z - (anchor.getZ() + 0.5);
        // The portal faces the player: when they look along z, it spans x
        boolean alongX = Math.abs(dz) >= Math.abs(dx);
        g.viewSign = alongX ? (dz >= 0 ? 1 : -1) : (dx >= 0 ? 1 : -1);
        g.generate(canvas, anchor.getX(), anchor.getY(), anchor.getZ(), alongX);
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("portal.shape", this.shape, PortalGenerator.SHAPE_KEYS, "portal.shape.");
        changed |= TreeTool.combo("portal.style", this.style, PortalGenerator.STYLE_KEYS, "portal.style.");
        if (this.style[0] == PortalGenerator.ARCANE) {
            changed |= TreeTool.combo("effect.colour", this.colour, Fx.colourKeys(), "colour.");
        }
        changed |= TreeTool.combo("portal.membrane", this.membrane, PortalGenerator.MEMBRANE_KEYS, "portal.membrane.");
        changed |= ImGui.sliderInt(t("portal.width"), this.width, 3, 41);
        changed |= ImGui.sliderInt(t("portal.height"), this.height, 3, 61);
        changed |= ImGui.sliderInt(t("portal.thickness"), this.thickness, 1, 6);
        changed |= ImGui.sliderInt(t("portal.depth"), this.depth, 0, 4);
        if (this.membrane[0] == PortalGenerator.SWIRL) {
            changed |= ImGui.sliderInt(t("portal.arms"), this.arms, 1, 8);
        }
        ImGuiHelper.separatorWithText(t("portal.section.surroundings"));
        changed |= TreeTool.combo("portal.setting", this.setting, PortalGenerator.SETTING_KEYS, "portal.setting.");
        if (this.setting[0] != PortalGenerator.STANDALONE) {
            changed |= ImGui.sliderFloat(t("portal.setting_size"), this.settingSize, 0.5f, 2.5f, "%.2f");
        }
        changed |= ImGui.sliderInt(t("portal.steps"), this.steps, 0, 4);
        if (ImGui.checkbox(t("portal.pillars"), this.pillars)) {
            this.pillars = !this.pillars;
            changed = true;
        }
        ImGui.sameLine();
        if (ImGui.checkbox(t("portal.runes"), this.runes)) {
            this.runes = !this.runes;
            changed = true;
        }
        changed |= ImGui.sliderInt(t("portal.fragments"), this.fragments, 0, 60);
        changed |= ImGui.sliderInt(t("portal.energy"), this.energy, 0, 100);
        changed |= ImGui.sliderInt(t("portal.corruption"), this.corruption, 0, 40);
        changed |= ImGui.sliderFloat(t("portal.ruin"), this.ruin, 0.0f, 1.0f, "%.2f");
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Shape", this.shape[0]);
        tag.putInt("Style", this.style[0]);
        tag.putInt("Membrane", this.membrane[0]);
        tag.putInt("Width", this.width[0]);
        tag.putInt("Height", this.height[0]);
        tag.putInt("Thickness", this.thickness[0]);
        tag.putInt("Depth", this.depth[0]);
        tag.putInt("Arms", this.arms[0]);
        tag.putInt("Colour", this.colour[0]);
        tag.putInt("Steps", this.steps[0]);
        tag.putBoolean("Pillars", this.pillars);
        tag.putInt("Fragments", this.fragments[0]);
        tag.putBoolean("Runes", this.runes);
        tag.putInt("Energy", this.energy[0]);
        tag.putInt("Corruption", this.corruption[0]);
        tag.putFloat("Ruin", this.ruin[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putInt("Setting", this.setting[0]);
        tag.putFloat("SettingSize", this.settingSize[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.shape[0] = Math.clamp(tag.getIntOr("Shape", PortalGenerator.ROUND), 0, PortalGenerator.SHAPE_KEYS.length - 1);
        this.style[0] = Math.clamp(tag.getIntOr("Style", 0), 0, PortalGenerator.STYLE_KEYS.length - 1);
        this.membrane[0] = Math.clamp(tag.getIntOr("Membrane", 0), 0, PortalGenerator.MEMBRANE_KEYS.length - 1);
        this.width[0] = Math.clamp(tag.getIntOr("Width", 9), 3, 41);
        this.height[0] = Math.clamp(tag.getIntOr("Height", 13), 3, 61);
        this.thickness[0] = Math.clamp(tag.getIntOr("Thickness", 2), 1, 6);
        this.depth[0] = Math.clamp(tag.getIntOr("Depth", 1), 0, 4);
        this.arms[0] = Math.clamp(tag.getIntOr("Arms", 3), 1, 8);
        this.colour[0] = Math.clamp(tag.getIntOr("Colour", 0), 0, Fx.colourKeys().length - 1);
        this.steps[0] = Math.clamp(tag.getIntOr("Steps", 1), 0, 4);
        this.pillars = tag.getBooleanOr("Pillars", true);
        this.fragments[0] = Math.clamp(tag.getIntOr("Fragments", 12), 0, 60);
        this.runes = tag.getBooleanOr("Runes", true);
        this.energy[0] = Math.clamp(tag.getIntOr("Energy", 20), 0, 100);
        this.corruption[0] = Math.clamp(tag.getIntOr("Corruption", 10), 0, 40);
        this.ruin[0] = tag.getFloatOr("Ruin", 0f);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.setting[0] = Math.clamp(tag.getIntOr("Setting", 0), 0, PortalGenerator.SETTING_KEYS.length - 1);
        this.settingSize[0] = Math.clamp(tag.getFloatOr("SettingSize", 1f), 0.5f, 2.5f);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
