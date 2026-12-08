package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Crystal clusters, giant crystal spires, crystal fields and geodes: right click a block, tune, Enter applies.
 */
public class CrystalTool extends PointEditTool {

    private static final String[] GEM_KEYS = {"amethyst", "sapphire", "aquamarine", "emerald", "topaz", "citrine",
        "ruby", "rose_quartz", "quartz", "ice", "obsidian", "rainbow"};

    private final int[] mode = {CrystalGenerator.CLUSTER};
    private final int[] size = {14};
    private final int[] count = {9};
    private final float[] spread = {0.55f};
    private final float[] thickness = {0.22f};
    private final int[] gem = {0};
    private boolean base = true;
    private boolean buds = true;
    private boolean glowCore = false;
    private boolean cutOpen = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "crystal";
    }

    @Override
    public String name() {
        return t("tool.crystal");
    }

    @Override
    public char iconChar() {
        return AddonIcons.CRYSTAL;
    }

    @Override
    protected String historyKey() {
        return "history.crystal";
    }

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        CrystalGenerator generator = new CrystalGenerator();
        generator.mode = this.mode[0];
        generator.size = this.size[0];
        generator.count = this.count[0];
        generator.spread = this.spread[0];
        generator.thickness = this.thickness[0];
        generator.colour = this.gem[0];
        generator.base = this.base;
        generator.buds = this.buds;
        generator.glowCore = this.glowCore;
        generator.cutOpen = this.cutOpen;
        generator.seed = this.variant[0];
        BlockPos start = this.mode[0] == CrystalGenerator.GEODE ? anchor : anchor.relative(face);
        double vx = this.viewFrom.x - (anchor.getX() + 0.5);
        double vy = this.viewFrom.y - (anchor.getY() + 0.5);
        double vz = this.viewFrom.z - (anchor.getZ() + 0.5);
        generator.generate(start.getX(), start.getY(), start.getZ(), face.getStepX(), face.getStepY(), face.getStepZ(), vx, vy, vz, canvas);
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("crystal.mode", this.mode, CrystalGenerator.MODE_KEYS, "crystal.mode.");
        changed |= TreeTool.combo("crystal.gem", this.gem, GEM_KEYS, "crystal.gem.");
        changed |= ImGui.sliderInt(t(this.mode[0] == CrystalGenerator.GEODE ? "crystal.geode_radius" : "crystal.size"), this.size, 3, 40);
        changed |= ImGui.sliderInt(t("crystal.count"), this.count, 1, 30);
        changed |= ImGui.sliderFloat(t("crystal.spread"), this.spread, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("crystal.thickness"), this.thickness, 0.08f, 0.5f, "%.2f");
        if (this.mode[0] != CrystalGenerator.GEODE && ImGui.checkbox(t("crystal.base"), this.base)) {
            this.base = !this.base;
            changed = true;
        }
        if (ImGui.checkbox(t("crystal.buds"), this.buds)) {
            this.buds = !this.buds;
            changed = true;
        }
        if (ImGui.checkbox(t("crystal.glow"), this.glowCore)) {
            this.glowCore = !this.glowCore;
            changed = true;
        }
        if (this.mode[0] == CrystalGenerator.GEODE && ImGui.checkbox(t("crystal.cut_open"), this.cutOpen)) {
            this.cutOpen = !this.cutOpen;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        if (ImGui.button(t("tree.reroll"))) {
            this.variant[0] = ThreadLocalRandom.current().nextInt(1, 100);
            changed = true;
        }
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Mode", this.mode[0]);
        tag.putInt("Size", this.size[0]);
        tag.putInt("Count", this.count[0]);
        tag.putFloat("Spread", this.spread[0]);
        tag.putFloat("Thickness", this.thickness[0]);
        tag.putInt("Gem", this.gem[0]);
        tag.putBoolean("Base", this.base);
        tag.putBoolean("Buds", this.buds);
        tag.putBoolean("GlowCore", this.glowCore);
        tag.putBoolean("CutOpen", this.cutOpen);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.mode[0] = Math.clamp(tag.getIntOr("Mode", 0), 0, CrystalGenerator.MODE_KEYS.length - 1);
        this.size[0] = Math.clamp(tag.getIntOr("Size", 14), 3, 40);
        this.count[0] = Math.clamp(tag.getIntOr("Count", 9), 1, 30);
        this.spread[0] = tag.getFloatOr("Spread", 0.55f);
        this.thickness[0] = tag.getFloatOr("Thickness", 0.22f);
        this.gem[0] = Math.clamp(tag.getIntOr("Gem", 0), 0, GEM_KEYS.length - 1);
        this.base = tag.getBooleanOr("Base", true);
        this.buds = tag.getBooleanOr("Buds", true);
        this.glowCore = tag.getBooleanOr("GlowCore", false);
        this.cutOpen = tag.getBooleanOr("CutOpen", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
