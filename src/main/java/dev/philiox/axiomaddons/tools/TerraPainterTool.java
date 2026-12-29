package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** World-space stone textures on exposed faces, including walls and ceilings. */
public final class TerraPainterTool extends PaintBrushTool {
    private static final String[] STYLES = {"patch", "bed", "vein"};
    private final int[] palette = {0}, style = {0}, scale = {9}, variant = {1};
    private final float[] edge = {.25f};
    private final BlockListUi custom = new BlockListUi(List.of(Blocks.STONE.defaultBlockState(),
        Blocks.ANDESITE.defaultBlockState(), Blocks.TUFF.defaultBlockState()), 2, 12, 6800);
    private boolean natural = true;
    private BlockPos last;
    private List<BlockState> materials;

    protected String id() { return "terra"; }
    public String name() { return t("tool.terra"); }
    public char iconChar() { return AddonIcons.TERRA; }
    protected String historyKey() { return "history.terra"; }

    @Override
    protected void startStroke() {
        last = null;
        materials = palette[0] == Geology.CUSTOM ? List.copyOf(custom.blocks())
            : Geology.palette(palette[0]).stream().map(r -> r.block().defaultBlockState()).toList();
    }

    private BlockState texture(int x, int y, int z, long seed) {
        double s = scale[0];
        double warp = Fx.fbm(x / s, y / s, z / s, seed, 3);
        double grain = Fx.noise(x * .54, y * .54, z * .54, seed + 7);
        double field = switch (style[0]) {
            case 1 -> Math.sin((y + .14 * x - .09 * z) * 3 / s + 1.6 * warp);
            case 2 -> 1 - 2 * Math.min(1, Math.sqrt(Math.abs(warp + .07 * grain) * 1.8));
            default -> 1.65 * warp;
        };
        int index = (int) ((.5 + .48 * field + .08 * grain) * materials.size());
        return materials.get(Math.clamp(index, 0, materials.size() - 1));
    }

    @Override
    protected boolean paintVolume(Canvas c, BlockPos centre, int r) {
        if (centre.equals(last) || materials.isEmpty()) return true;
        last = centre.immutable();
        long seed = variant[0] * 7919L;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 > r * r) continue;
                int x = centre.getX() + dx, z = centre.getZ() + dz;
                int span = (int) Math.sqrt(r * r - d2);
                for (int dy = -span; dy <= span; dy++) {
                    int y = centre.getY() + dy;
                    if (y < c.minY() || y > c.maxY() || changes.containsKey(BlockPos.asLong(x,y,z))) continue;
                    if (edge[0] > 0 && Math.sqrt(d2 + dy * dy) > r * (1 - edge[0] * Fx.rand(x,y,z,seed + 11))) continue;
                    BlockState old = c.get(x,y,z);
                    if (old.hasBlockEntity() || !c.solid(x,y,z) || (natural && !Geology.natural(old))) continue;
                    if (!(c.free(x,y+1,z) || c.free(x,y-1,z) || c.free(x+1,y,z)
                        || c.free(x-1,y,z) || c.free(x,y,z+1) || c.free(x,y,z-1))) continue;
                    BlockState next = texture(x,y,z,seed);
                    if (next != old && !next.canBeReplaced() && next.getFluidState().isEmpty()) c.set(x,y,z,next);
                }
            }
        }
        return true;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(name());
        ImGui.sliderInt(t("brush.radius"), radius, 1, 24);
        TreeTool.combo("terra.style", style, STYLES, "terra.style.");
        TreeTool.combo("strata.palette", palette, Geology.PALETTE_KEYS, "strata.palette.");
        if (palette[0] == Geology.CUSTOM) custom.display(t("strata.add_rock"));
        ImGui.sliderInt(t("terra.scale"), scale, 2, 48);
        ImGui.sliderFloat(t("brush.soft_edge"), edge, 0, 1, "%.2f");
        Dice.slider(t("weather.variant"), variant, 1, 99);
        if (ImGui.checkbox(t("splat.only_natural"), natural)) natural = !natural;
        brushHint("terra.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        writeRadius(tag);
        custom.write(tag, "Custom");
        tag.putInt("Palette", palette[0]);
        tag.putInt("Style", style[0]);
        tag.putInt("Scale", scale[0]);
        tag.putInt("Variant", variant[0]);
        tag.putFloat("Edge", edge[0]);
        tag.putBoolean("Natural", natural);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        radius[0] = Math.clamp(tag.getIntOr("Radius", 8), 1, 24);
        custom.read(tag, "Custom");
        palette[0] = Math.clamp(tag.getIntOr("Palette", 0), 0, Geology.CUSTOM);
        style[0] = Math.clamp(tag.getIntOr("Style", 0), 0, STYLES.length - 1);
        scale[0] = Math.clamp(tag.getIntOr("Scale", 9), 2, 48);
        variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        edge[0] = Math.clamp(tag.getFloatOr("Edge", .25f), 0, 1);
        natural = tag.getBooleanOr("Natural", true);
    }
}
