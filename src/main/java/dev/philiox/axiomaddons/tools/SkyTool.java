package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/**
 * Sky creator: the selection is the sky. Clouds in several styles fill it, together with birds, floating islands,
 * a rainbow, hot air balloons, sun or moon, and rain and lightning under storm clouds.
 */
public class SkyTool extends SelectionEditTool {

    private final SkyGenerator sky = new SkyGenerator();

    private final int[] style = {SkyGenerator.MIXED};
    private final int[] material = {SkyGenerator.WOOL};
    private final int[] clouds = {8};
    private final int[] size = {12};
    private final float[] puffiness = {0.6f};
    private final int[] colour = {0};
    private final int[] birds = {4};
    private final int[] islands = {2};
    private final int[] balloons = {1};
    private final int[] celestial = {1};
    private boolean rainbow = false;
    private boolean rain = true;
    private boolean lightning = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "sky";
    }

    @Override
    public String name() {
        return t("tool.sky");
    }

    @Override
    public char iconChar() {
        return AddonIcons.SKY;
    }

    @Override
    protected String historyKey() {
        return "history.sky";
    }

    /** Cost grows with the clouds, not with the volume, so the sky may be huge (1000 x 384 x 1000 and more). */
    @Override
    protected long maxVolume() {
        return 1_000_000_000L;
    }

    @Override
    protected String tooLargeKey() {
        return "sky.too_large";
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        this.sky.style = this.style[0];
        this.sky.material = this.material[0];
        this.sky.clouds = this.clouds[0];
        this.sky.size = this.size[0];
        this.sky.puffiness = this.puffiness[0];
        this.sky.colour = this.colour[0];
        this.sky.birds = this.birds[0];
        this.sky.islands = this.islands[0];
        this.sky.balloons = this.balloons[0];
        this.sky.celestial = this.celestial[0];
        this.sky.rainbow = this.rainbow;
        this.sky.rain = this.rain;
        this.sky.lightning = this.lightning;
        this.sky.seed = this.variant[0];
        this.sky.generate(canvas, selection::contains, min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("sky.style", this.style, SkyGenerator.STYLE_KEYS, "sky.style.");
        changed |= TreeTool.combo("sky.material", this.material, SkyGenerator.MATERIAL_KEYS, "sky.material.");
        changed |= ImGui.sliderInt(t("sky.clouds"), this.clouds, 0, 200);
        changed |= ImGui.sliderInt(t("sky.size"), this.size, 4, 60);
        changed |= ImGui.sliderFloat(t("sky.puffiness"), this.puffiness, 0.0f, 1.0f, "%.2f");
        if (this.style[0] == SkyGenerator.FANTASY) {
            changed |= TreeTool.combo("effect.colour", this.colour, Fx.colourKeys(), "colour.");
        }
        ImGuiHelper.separatorWithText(t("sky.section.extras"));
        changed |= ImGui.sliderInt(t("sky.birds"), this.birds, 0, 100);
        changed |= ImGui.sliderInt(t("sky.islands"), this.islands, 0, 40);
        changed |= ImGui.sliderInt(t("sky.balloons"), this.balloons, 0, 30);
        changed |= TreeTool.combo("sky.celestial", this.celestial, SkyGenerator.CELESTIAL_KEYS, "sky.celestial.");
        if (ImGui.checkbox(t("sky.rainbow"), this.rainbow)) {
            this.rainbow = !this.rainbow;
            changed = true;
        }
        if (ImGui.checkbox(t("sky.rain"), this.rain)) {
            this.rain = !this.rain;
            changed = true;
        }
        ImGui.sameLine();
        if (ImGui.checkbox(t("sky.lightning"), this.lightning)) {
            this.lightning = !this.lightning;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "sky.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Style", this.style[0]);
        tag.putInt("Material", this.material[0]);
        tag.putInt("Clouds", this.clouds[0]);
        tag.putInt("Size", this.size[0]);
        tag.putFloat("Puffiness", this.puffiness[0]);
        tag.putInt("Colour", this.colour[0]);
        tag.putInt("Birds", this.birds[0]);
        tag.putInt("Islands", this.islands[0]);
        tag.putInt("Balloons", this.balloons[0]);
        tag.putInt("Celestial", this.celestial[0]);
        tag.putBoolean("Rainbow", this.rainbow);
        tag.putBoolean("Rain", this.rain);
        tag.putBoolean("Lightning", this.lightning);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.style[0] = Math.clamp(tag.getIntOr("Style", SkyGenerator.MIXED), 0, SkyGenerator.STYLE_KEYS.length - 1);
        this.material[0] = Math.clamp(tag.getIntOr("Material", 0), 0, SkyGenerator.MATERIAL_KEYS.length - 1);
        this.clouds[0] = Math.clamp(tag.getIntOr("Clouds", 8), 0, 200);
        this.size[0] = Math.clamp(tag.getIntOr("Size", 12), 4, 60);
        this.puffiness[0] = tag.getFloatOr("Puffiness", 0.6f);
        this.colour[0] = Math.clamp(tag.getIntOr("Colour", 0), 0, Fx.colourKeys().length - 1);
        this.birds[0] = Math.clamp(tag.getIntOr("Birds", 4), 0, 100);
        this.islands[0] = Math.clamp(tag.getIntOr("Islands", 2), 0, 40);
        this.balloons[0] = Math.clamp(tag.getIntOr("Balloons", 1), 0, 30);
        this.celestial[0] = Math.clamp(tag.getIntOr("Celestial", 1), 0, SkyGenerator.CELESTIAL_KEYS.length - 1);
        this.rainbow = tag.getBooleanOr("Rainbow", false);
        this.rain = tag.getBooleanOr("Rain", true);
        this.lightning = tag.getBooleanOr("Lightning", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
