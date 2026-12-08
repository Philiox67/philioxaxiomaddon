package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

/** Asteroid field around a point above the clicked block. */
public class AsteroidTool extends PointEditTool {

    private final AsteroidGenerator field = new AsteroidGenerator();

    private final int[] type = {AsteroidGenerator.MIXED};
    private final int[] count = {25};
    private final int[] minSize = {2};
    private final int[] maxSize = {9};
    private final int[] spread = {50};
    private final float[] flatness = {0.4f};
    private final int[] craters = {4};
    private boolean planetoid = false;
    private final int[] planetoidSize = {18};
    private final int[] dust = {60};
    private final int[] trails = {3};
    private final int[] lift = {40};
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "asteroids";
    }

    @Override
    public String name() {
        return t("tool.asteroids");
    }

    @Override
    public char iconChar() {
        return AddonIcons.ASTEROID;
    }

    @Override
    protected String historyKey() {
        return "history.asteroids";
    }

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        AsteroidGenerator g = this.field;
        g.type = this.type[0];
        g.count = this.count[0];
        g.minSize = this.minSize[0];
        g.maxSize = this.maxSize[0];
        g.spread = this.spread[0];
        g.flatness = this.flatness[0];
        g.craters = this.craters[0];
        g.planetoid = this.planetoid;
        g.planetoidSize = this.planetoidSize[0];
        g.dust = this.dust[0];
        g.trails = this.trails[0];
        g.seed = this.variant[0];
        g.generate(canvas, anchor.getX(), anchor.getY() + this.lift[0], anchor.getZ());
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("asteroids.type", this.type, AsteroidGenerator.TYPE_KEYS, "asteroids.type.");
        changed |= ImGui.sliderInt(t("asteroids.count"), this.count, 1, 300);
        changed |= ImGui.sliderInt(t("asteroids.min_size"), this.minSize, 1, 30);
        changed |= ImGui.sliderInt(t("asteroids.max_size"), this.maxSize, 1, 40);
        changed |= ImGui.sliderInt(t("asteroids.spread"), this.spread, 8, 250);
        changed |= ImGui.sliderFloat(t("asteroids.flatness"), this.flatness, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderInt(t("asteroids.craters"), this.craters, 0, 12);
        changed |= ImGui.sliderInt(t("asteroids.lift"), this.lift, 0, 200);
        if (ImGui.checkbox(t("asteroids.planetoid"), this.planetoid)) {
            this.planetoid = !this.planetoid;
            changed = true;
        }
        if (this.planetoid) {
            changed |= ImGui.sliderInt(t("asteroids.planetoid_size"), this.planetoidSize, 6, 80);
        }
        changed |= ImGui.sliderInt(t("asteroids.dust"), this.dust, 0, 1000);
        changed |= ImGui.sliderInt(t("asteroids.trails"), this.trails, 0, 20);
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Type", this.type[0]);
        tag.putInt("Count", this.count[0]);
        tag.putInt("MinSize", this.minSize[0]);
        tag.putInt("MaxSize", this.maxSize[0]);
        tag.putInt("Spread", this.spread[0]);
        tag.putFloat("Flatness", this.flatness[0]);
        tag.putInt("Craters", this.craters[0]);
        tag.putBoolean("Planetoid", this.planetoid);
        tag.putInt("PlanetoidSize", this.planetoidSize[0]);
        tag.putInt("Dust", this.dust[0]);
        tag.putInt("Trails", this.trails[0]);
        tag.putInt("Lift", this.lift[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.type[0] = Math.clamp(tag.getIntOr("Type", AsteroidGenerator.MIXED), 0, AsteroidGenerator.TYPE_KEYS.length - 1);
        this.count[0] = Math.clamp(tag.getIntOr("Count", 25), 1, 300);
        this.minSize[0] = Math.clamp(tag.getIntOr("MinSize", 2), 1, 30);
        this.maxSize[0] = Math.clamp(tag.getIntOr("MaxSize", 9), 1, 40);
        this.spread[0] = Math.clamp(tag.getIntOr("Spread", 50), 8, 250);
        this.flatness[0] = tag.getFloatOr("Flatness", 0.4f);
        this.craters[0] = Math.clamp(tag.getIntOr("Craters", 4), 0, 12);
        this.planetoid = tag.getBooleanOr("Planetoid", false);
        this.planetoidSize[0] = Math.clamp(tag.getIntOr("PlanetoidSize", 18), 6, 80);
        this.dust[0] = Math.clamp(tag.getIntOr("Dust", 60), 0, 1000);
        this.trails[0] = Math.clamp(tag.getIntOr("Trails", 3), 0, 20);
        this.lift[0] = Math.clamp(tag.getIntOr("Lift", 40), 0, 200);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
