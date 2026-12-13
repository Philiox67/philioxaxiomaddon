package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.RayCaster;
import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.custom_blocks.ServerCustomBlocks;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import com.moulberry.axiom.tools.Tool;
import dev.philiox.axiomaddons.ExtraShapes;
import dev.philiox.axiomaddons.ShapePicker;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Paints addon shapes onto the world: pick a shape and its settings, then hold right click. How fast and how far
 * apart the shapes are placed is set with two sliders, and every placed shape can get its own size, rotation
 * and settings. Colours can change per shape too, see {@link PaintColours}. Releasing the mouse applies the whole
 * stroke as one undo step.
 */
public class ShapePainterTool extends LiveEditTool {

    private static final String[] ROTATION_KEYS = {"none", "quarter", "free"};
    private static final String[] ANCHOR_KEYS = {"bottom", "centre", "sunk"};
    /** Setting fields that pick from a list; random settings leave them alone. */
    private static final Set<String> FIXED = Set.of("palette", "style", "material", "type", "chocolate", "flavour", "mode",
        "shape", "orientation", "form", "kind", "tiers", "rows", "puffs", "towers");

    private final int[] shape = {0};
    private final int[] sizeX = {15};
    private final int[] sizeY = {15};
    private final int[] sizeZ = {15};
    private final float[] rate = {4f};
    private final int[] spacing = {8};
    private final int[] rotation = {1};
    private final int[] anchor = {0};
    private boolean ownColours = true;
    /** Rock shapes: every stone of every placed shape in new colours. */
    private boolean colourfulStones = true;
    private boolean onlyAir = true;
    private boolean vary = false;
    private final float[] sizeVariation = {0.3f};
    private boolean varySettings = true;
    private final float[] settingVariation = {0.4f};
    private BlockState block = Blocks.STONE.defaultBlockState();
    private final PaintColours colours = new PaintColours();

    private final Random random = new Random();
    private boolean painting = false;
    private long lastPlaced = 0;
    private BlockPos lastPos = null;
    private int lastShownShape = -1;

    @Override
    protected String id() {
        return "shape_painter";
    }

    @Override
    public String name() {
        return t("tool.shape_painter");
    }

    @Override
    public char iconChar() {
        return AddonIcons.SHAPE_PAINTER;
    }

    @Override
    public void reset() {
        super.reset();
        this.painting = false;
        this.lastPos = null;
        this.lastPlaced = 0;
    }

    @Override
    public UserAction.ActionResult callAction(UserAction action, Object data) {
        if (action == UserAction.RIGHT_MOUSE) {
            this.reset();
            this.painting = true;
            this.random.setSeed(System.nanoTime());
            return UserAction.ActionResult.USED_STOP;
        }
        if (action == UserAction.ESCAPE && this.painting) {
            this.reset();
            return UserAction.ActionResult.USED_STOP;
        }
        return UserAction.ActionResult.NOT_HANDLED;
    }

    @Override
    public void render(AxiomWorldRenderContext rc) {
        RayCaster.RaycastResult hit = raycast();
        if (this.painting) {
            if (Tool.isMouseDown(GLFW.GLFW_MOUSE_BUTTON_RIGHT)) {
                if (hit != null) {
                    this.tryPlace(hit.blockPos(), hit.direction());
                }
            } else {
                this.applyChanges("history.shape_painter");
                this.reset();
            }
        }
        if (hit != null) {
            Tool.renderRaycastOverlay(rc, hit.blockPos());
        }
        if (!this.preview.isEmpty()) {
            this.preview.render(rc, net.minecraft.world.phys.Vec3.ZERO, 0.85f, 0.25f);
        }
    }

    /** Places a shape if enough time has passed and the cursor moved far enough since the last one. */
    private void tryPlace(BlockPos pos, Direction face) {
        long now = System.currentTimeMillis();
        if (now - this.lastPlaced < 1000.0 / Math.max(0.2, this.rate[0])) {
            return;
        }
        if (this.lastPos != null && this.lastPos.distSqr(pos) < (double) this.spacing[0] * this.spacing[0]) {
            return;
        }
        Canvas canvas = this.paintCanvas();
        if (canvas == null) {
            return;
        }
        this.lastPlaced = now;
        this.lastPos = pos;
        this.place(canvas, pos.relative(face), face);
    }

    private Canvas paintCanvas() {
        Canvas base = this.canvas();
        if (base == null) {
            return null;
        }
        ChunkedBlockRegion ghost = this.preview;
        return new Canvas() {
            @Override
            public BlockState get(int x, int y, int z) {
                return base.get(x, y, z);
            }

            @Override
            public void set(int x, int y, int z, BlockState state) {
                base.set(x, y, z, state);
                ghost.addBlock(x, y, z, state.isAir() ? Blocks.STRUCTURE_VOID.defaultBlockState() : state);
            }

            @Override
            public int minY() {
                return base.minY();
            }

            @Override
            public int maxY() {
                return base.maxY();
            }
        };
    }

    private void place(Canvas canvas, BlockPos at, Direction face) {
        int shape = ExtraShapes.STAR + this.shape[0];
        double scale = this.vary ? 1 + (this.random.nextDouble() * 2 - 1) * this.sizeVariation[0] : 1;
        int sx = Math.max(1, (int) Math.round(this.sizeX[0] * scale * (this.vary ? 1 + (this.random.nextDouble() - 0.5) * this.sizeVariation[0] * 0.4 : 1)));
        int sy = Math.max(1, (int) Math.round(this.sizeY[0] * scale));
        int sz = Math.max(1, (int) Math.round(this.sizeZ[0] * scale * (this.vary ? 1 + (this.random.nextDouble() - 0.5) * this.sizeVariation[0] * 0.4 : 1)));

        Object settings = ExtraShapes.packShape(shape);
        List<Runnable> restore = new ArrayList<>();
        if (this.vary && this.varySettings && settings != null) {
            restore.addAll(this.randomize(settings));
        }
        // Only colourful shapes get new colours, a chosen stone palette like granite stays as it is
        boolean stones = false;
        if (this.colourfulStones && ExtraShapes.isRock(shape)) {
            Runnable back = ExtraShapes.colourfulStones(shape, this.random.nextLong());
            if (back != null) {
                restore.add(back);
                stones = true;
            }
        }
        // The shape reads some settings while it is filled, so they are only put back once it is placed
        try {
            this.fill(canvas, at, face, shape, sx, sy, sz, stones);
        } finally {
            for (int i = restore.size() - 1; i >= 0; i--) {
                restore.get(i).run();
            }
        }
    }

    private void fill(Canvas canvas, BlockPos at, Direction face, int shape, int sx, int sy, int sz, boolean stones) {
        ExtraShapes.Painted painted = ExtraShapes.painted(shape, sx, sy, sz);
        if (painted == null) {
            return;
        }

        double angle = switch (this.rotation[0]) {
            case 1 -> this.random.nextInt(4) * Math.PI / 2;
            case 2 -> this.random.nextDouble() * Math.PI * 2;
            default -> 0;
        };
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double hx = sx / 2.0;
        double hz = sz / 2.0;
        int reach = (int) Math.ceil(Math.sqrt(hx * hx + hz * hz)) + 1;
        // Bottom on the clicked face, centred on it, or sunk a quarter into the ground
        int bottom = switch (this.anchor[0]) {
            case 1 -> at.getY() - sy / 2;
            case 2 -> at.getY() - sy / 4;
            default -> face == Direction.DOWN ? at.getY() - sy + 1 : at.getY();
        };
        // Collected first, so the colour variation can look at the whole shape before anything is set
        List<BlockPos> positions = new ArrayList<>();
        List<BlockState> states = new ArrayList<>();
        double cx = at.getX() + (sx % 2 == 1 ? 0.5 : 0);
        double cz = at.getZ() + (sz % 2 == 1 ? 0.5 : 0);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = (int) Math.floor(cx) + dx;
                int z = (int) Math.floor(cz) + dz;
                double px = x + 0.5 - cx;
                double pz = z + 0.5 - cz;
                // Turn the block back into the shape's own frame
                double lx = px * cos + pz * sin;
                double lz = -px * sin + pz * cos;
                float nx = (float) (lx / hx);
                float nz = (float) (lz / hz);
                if (Math.abs(nx) > 1 || Math.abs(nz) > 1) {
                    continue;
                }
                for (int dy = 0; dy < sy; dy++) {
                    float ny = (float) ((dy + 0.5) / sy * 2 - 1);
                    if (!painted.contains(nx, ny, nz)) {
                        continue;
                    }
                    int y = bottom + dy;
                    if (this.onlyAir && !canvas.get(x, y, z).isAir()) {
                        continue;
                    }
                    BlockState state = this.ownColours || stones ? painted.material(nx, ny, nz) : null;
                    positions.add(new BlockPos(x, y, z));
                    states.add(state != null ? state : this.block);
                }
            }
        }
        // Colourful stones already have their own colours per stone
        UnaryOperator<BlockState> recolour = stones ? null : this.colours.forShape(states, this.random);
        for (int i = 0; i < positions.size(); i++) {
            BlockPos pos = positions.get(i);
            BlockState state = states.get(i);
            canvas.set(pos.getX(), pos.getY(), pos.getZ(), recolour != null ? recolour.apply(state) : state);
        }
    }

    /**
     * Changes the number and toggle settings of a shape a little, for one placement. Returns what puts them back.
     */
    private List<Runnable> randomize(Object settings) {
        List<Runnable> restore = new ArrayList<>();
        double amount = this.settingVariation[0];
        for (Field field : settings.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            String name = field.getName();
            try {
                field.setAccessible(true);
                Object value = field.get(settings);
                if (value instanceof int[] ints && ints.length == 1) {
                    int old = ints[0];
                    restore.add(() -> ints[0] = old);
                    String lower = name.toLowerCase();
                    if (name.equals("variant")) {
                        ints[0] = 1 + this.random.nextInt(99);
                    } else if (lower.contains("colour") || lower.contains("frosting") || lower.contains("filling")
                        || lower.contains("shell") || lower.contains("label") || lower.contains("icing")) {
                        if (this.random.nextDouble() < amount) {
                            ints[0] = this.random.nextInt(10);
                        }
                    } else if (lower.equals("tint")) {
                        if (this.random.nextDouble() < amount) {
                            ints[0] = this.random.nextInt(4);
                        }
                    } else if (!FIXED.contains(name) && old > 0) {
                        int changed = (int) Math.round(old * (1 + (this.random.nextDouble() * 2 - 1) * amount * 0.6));
                        ints[0] = Math.max(1, changed);
                    }
                } else if (value instanceof float[] floats && floats.length == 1) {
                    float old = floats[0];
                    restore.add(() -> floats[0] = old);
                    float changed = (float) (old * (1 + (this.random.nextDouble() * 2 - 1) * amount * 0.5));
                    floats[0] = old >= 0 && old <= 1 ? Math.clamp(changed, 0f, 1f) : Math.max(0f, changed);
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                // A field we cannot touch stays as it is
            }
        }
        return restore;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        String[] names = ExtraShapes.extraShapeNames();
        this.shape[0] = Math.clamp(this.shape[0], 0, names.length - 1);
        ShapePicker.drawPainter(this.shape, names);
        int shape = ExtraShapes.STAR + this.shape[0];
        if (shape != this.lastShownShape) {
            this.lastShownShape = shape;
            float[] size = ExtraShapes.defaultSize(shape);
            if (size != null) {
                this.sizeX[0] = Math.max(1, Math.round(size[0]));
                this.sizeY[0] = Math.max(1, Math.round(size[1]));
                this.sizeZ[0] = Math.max(1, Math.round(size[2]));
            }
        }
        ExtraShapes.displayOptions(shape);
        float[] requested = ExtraShapes.takeRequestedSize();
        if (requested != null) {
            this.sizeX[0] = Math.max(1, Math.round(requested[0]));
            this.sizeY[0] = Math.max(1, Math.round(requested[1]));
            this.sizeZ[0] = Math.max(1, Math.round(requested[2]));
        }

        ImGuiHelper.separatorWithText(t("painter.size"));
        ImGui.sliderInt(t("painter.size_x"), this.sizeX, 1, 128);
        ImGui.sliderInt(t("painter.size_y"), this.sizeY, 1, 128);
        ImGui.sliderInt(t("painter.size_z"), this.sizeZ, 1, 128);
        if (ImGui.button(t("painter.default_size"))) {
            this.lastShownShape = -1;
        }

        ImGuiHelper.separatorWithText(t("painter.placing"));
        ImGui.sliderFloat(t("painter.rate"), this.rate, 0.5f, 20f, "%.1f");
        ImGui.sliderInt(t("painter.spacing"), this.spacing, 0, 64);
        TreeTool.combo("painter.rotation", this.rotation, ROTATION_KEYS, "painter.rotation.");
        TreeTool.combo("painter.anchor", this.anchor, ANCHOR_KEYS, "painter.anchor.");
        if (ImGui.checkbox(t("painter.own_colours"), this.ownColours)) {
            this.ownColours = !this.ownColours;
        }
        if (ExtraShapes.isRock(shape)) {
            if (ImGui.checkbox(t("painter.colourful_stones"), this.colourfulStones)) {
                this.colourfulStones = !this.colourfulStones;
            }
            if (this.colourfulStones) {
                ImGui.textWrapped(t("painter.colourful_stones.hint"));
            }
        }
        ImGui.text(t("painter.block"));
        ImGui.sameLine();
        if (ImGuiHelper.blockStateButton(ServerCustomBlocks.getCustomOrVanillaStateFor(this.block), 1, 32)) {
            this.block = Tool.getActiveBlock();
        }
        if (ImGui.checkbox(t("painter.only_air"), this.onlyAir)) {
            this.onlyAir = !this.onlyAir;
        }

        ImGuiHelper.separatorWithText(t("painter.variation"));
        if (ImGui.checkbox(t("painter.vary"), this.vary)) {
            this.vary = !this.vary;
        }
        if (this.vary) {
            ImGui.sliderFloat(t("painter.size_variation"), this.sizeVariation, 0f, 0.9f, "%.2f");
            if (ImGui.checkbox(t("painter.vary_settings"), this.varySettings)) {
                this.varySettings = !this.varySettings;
            }
            if (this.varySettings) {
                ImGui.sliderFloat(t("painter.setting_variation"), this.settingVariation, 0f, 1f, "%.2f");
            }
        }
        this.colours.displayOptions();
        ImGui.textWrapped(t("painter.hint"));
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Shape", this.shape[0]);
        tag.putInt("SizeX", this.sizeX[0]);
        tag.putInt("SizeY", this.sizeY[0]);
        tag.putInt("SizeZ", this.sizeZ[0]);
        tag.putFloat("Rate", this.rate[0]);
        tag.putInt("Spacing", this.spacing[0]);
        tag.putInt("Rotation", this.rotation[0]);
        tag.putInt("Anchor", this.anchor[0]);
        tag.putBoolean("OwnColours", this.ownColours);
        tag.putBoolean("OnlyAir", this.onlyAir);
        tag.putBoolean("ColourfulStones", this.colourfulStones);
        tag.putBoolean("Vary", this.vary);
        tag.putFloat("SizeVariation", this.sizeVariation[0]);
        tag.putBoolean("VarySettings", this.varySettings);
        tag.putFloat("SettingVariation", this.settingVariation[0]);
        this.colours.write(tag);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.shape[0] = Math.max(0, tag.getIntOr("Shape", 0));
        this.sizeX[0] = Math.clamp(tag.getIntOr("SizeX", 15), 1, 128);
        this.sizeY[0] = Math.clamp(tag.getIntOr("SizeY", 15), 1, 128);
        this.sizeZ[0] = Math.clamp(tag.getIntOr("SizeZ", 15), 1, 128);
        this.rate[0] = Math.clamp(tag.getFloatOr("Rate", 4f), 0.5f, 20f);
        this.spacing[0] = Math.clamp(tag.getIntOr("Spacing", 8), 0, 64);
        this.rotation[0] = Math.clamp(tag.getIntOr("Rotation", 1), 0, ROTATION_KEYS.length - 1);
        this.anchor[0] = Math.clamp(tag.getIntOr("Anchor", 0), 0, ANCHOR_KEYS.length - 1);
        this.ownColours = tag.getBooleanOr("OwnColours", true);
        this.onlyAir = tag.getBooleanOr("OnlyAir", true);
        this.colourfulStones = tag.getBooleanOr("ColourfulStones", true);
        this.vary = tag.getBooleanOr("Vary", false);
        this.sizeVariation[0] = tag.getFloatOr("SizeVariation", 0.3f);
        this.varySettings = tag.getBooleanOr("VarySettings", true);
        this.settingVariation[0] = tag.getFloatOr("SettingVariation", 0.4f);
        this.colours.load(tag);
        // Loaded sizes win over the shape's default size
        this.lastShownShape = ExtraShapes.STAR + this.shape[0];
    }
}
