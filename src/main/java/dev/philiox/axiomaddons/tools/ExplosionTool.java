package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Frozen explosions: right click a block, tune the blast, Enter applies it.
 */
public class ExplosionTool extends PointEditTool {

    private static final String[] COLOUR_KEYS = Fx.colourKeys();

    private final int[] type = {ExplosionGenerator.BOMB};
    private final int[] radius = {8};
    private final float[] debris = {0.5f};
    private final float[] debrisRange = {1.5f};
    private boolean fireball = true;
    private boolean aftermath = false;
    private boolean scorch = true;
    private boolean cracks = true;
    private final int[] colour = {0};
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "explosion";
    }

    @Override
    public String name() {
        return t("tool.explosion");
    }

    @Override
    public char iconChar() {
        return AddonIcons.EXPLOSION;
    }

    @Override
    protected String historyKey() {
        return "history.explosion";
    }

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        ExplosionGenerator generator = new ExplosionGenerator();
        generator.type = this.type[0];
        generator.radius = this.radius[0];
        generator.debris = this.debris[0];
        generator.debrisRange = this.debrisRange[0];
        generator.fireball = this.fireball;
        generator.aftermath = this.aftermath;
        generator.scorch = this.scorch;
        generator.cracks = this.cracks;
        generator.colour = this.colour[0];
        generator.seed = this.variant[0];
        // The meteor comes in from behind the player
        double dx = anchor.getX() + 0.5 - this.viewFrom.x;
        double dz = anchor.getZ() + 0.5 - this.viewFrom.z;
        generator.meteorYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        BlockPos centre = anchor.relative(face, face == Direction.UP ? 0 : 1);
        generator.generate(centre.getX(), centre.getY(), centre.getZ(), canvas);
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("explosion.type", this.type, ExplosionGenerator.TYPE_KEYS, "explosion.type.");
        changed |= ImGui.sliderInt(t("explosion.radius"), this.radius, 2, 32);
        changed |= ImGui.sliderFloat(t("explosion.debris"), this.debris, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("explosion.debris_range"), this.debrisRange, 0.3f, 4.0f, "%.1f");
        if (ImGui.checkbox(t("explosion.aftermath"), this.aftermath)) {
            this.aftermath = !this.aftermath;
            changed = true;
        }
        if (ImGui.checkbox(t("explosion.fireball"), this.fireball)) {
            this.fireball = !this.fireball;
            changed = true;
        }
        if (ImGui.checkbox(t("explosion.scorch"), this.scorch)) {
            this.scorch = !this.scorch;
            changed = true;
        }
        if (ImGui.checkbox(t("explosion.cracks"), this.cracks)) {
            this.cracks = !this.cracks;
            changed = true;
        }
        if (this.type[0] == ExplosionGenerator.MAGIC) {
            changed |= TreeTool.combo("effect.colour", this.colour, COLOUR_KEYS, "colour.");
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
        tag.putInt("Type", this.type[0]);
        tag.putInt("Radius", this.radius[0]);
        tag.putFloat("Debris", this.debris[0]);
        tag.putFloat("DebrisRange", this.debrisRange[0]);
        tag.putBoolean("Fireball", this.fireball);
        tag.putBoolean("Aftermath", this.aftermath);
        tag.putBoolean("Scorch", this.scorch);
        tag.putBoolean("Cracks", this.cracks);
        tag.putInt("Colour", this.colour[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.type[0] = Math.clamp(tag.getIntOr("Type", 0), 0, ExplosionGenerator.TYPE_KEYS.length - 1);
        this.radius[0] = Math.clamp(tag.getIntOr("Radius", 8), 2, 32);
        this.debris[0] = tag.getFloatOr("Debris", 0.5f);
        this.debrisRange[0] = tag.getFloatOr("DebrisRange", 1.5f);
        this.fireball = tag.getBooleanOr("Fireball", true);
        this.aftermath = tag.getBooleanOr("Aftermath", false);
        this.scorch = tag.getBooleanOr("Scorch", true);
        this.cracks = tag.getBooleanOr("Cracks", true);
        this.colour[0] = Math.clamp(tag.getIntOr("Colour", 0), 0, COLOUR_KEYS.length - 1);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
