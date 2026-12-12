package dev.philiox.axiomaddons;

import dev.philiox.axiomaddons.ExtraShapes.ShapeDefinition;
import dev.philiox.axiomaddons.ExtraShapes.ShapeTest;
import imgui.moulberry92.ImDrawList;
import imgui.moulberry92.ImGui;
import imgui.moulberry92.flag.ImGuiCol;
import imgui.moulberry92.flag.ImGuiCond;
import imgui.moulberry92.type.ImBoolean;
import imgui.moulberry92.type.ImString;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Replaces the long shape dropdown of Axiom's Shape Tool with a button that opens a window: categories on the
 * left, a search field and a grid of tiles with a small 3D preview of every shape.
 *
 * The previews are rendered once from the shape tests themselves (a tiny ray march from a tilted view), so every
 * shape gets an icon without drawing one by hand. Shapes that colour themselves show their colours.
 */
public final class ShapePicker {

    private static final String POPUP = "philiox_shape_picker";
    private static final String[] CATEGORIES = {"all", "axiom", "basic", "rocks", "objects", "fun", "holidays", "themed",
        "sweets", "food", "music", "autumn", "toys", "ocean", "medieval", "space", "nature", "brush"};
    private static final Map<String, String> CATEGORY_OVERRIDES = Map.ofEntries(
        Map.entry("santa_hat", "holidays"), Map.entry("witch_hat", "holidays"), Map.entry("pumpkin", "holidays"),
        Map.entry("snowman", "holidays"), Map.entry("gift", "holidays"), Map.entry("candy_cane", "holidays"),
        Map.entry("ghost", "holidays"), Map.entry("shark", "ocean"), Map.entry("seashell", "ocean"),
        Map.entry("octopus", "ocean"), Map.entry("rock", "rocks"), Map.entry("basalt_columns", "rocks"), Map.entry("coral", "ocean"), Map.entry("anchor", "ocean"));

    private static final int RESOLUTION = 24;
    private static final int DEPTH_STEPS = 40;
    private static final int ICONS_PER_FRAME = 4;
    private static final float TILE_WIDTH = 92;
    private static final float TILE_HEIGHT = 96;
    private static final float ICON_SIZE = 60;
    private static final int DEFAULT_TINT = 0xD8CDBF;

    private static final Map<Integer, int[]> ICONS = new HashMap<>();

    /** Where the entries of a picker come from: the Shape Tool list or the brush shape list of the brush tools. */
    private interface Source {
        String id();

        String category(int index);

        String key(int index);

        /** Key of the cached icon, so the brush list shares the icons of the Shape Tool shapes. */
        int iconKey(int index);

        int[] icon(int index);
    }

    private static final Source SHAPE_TOOL = new Source() {
        public String id() {
            return "shape";
        }

        public String category(int index) {
            return categoryOf(index);
        }

        public String key(int index) {
            return keyOf(index);
        }

        public int iconKey(int index) {
            return index;
        }

        public int[] icon(int index) {
            return renderIcon(index);
        }
    };

    /** Axiom's 8 brush shapes, then the addon shapes from STAR on, then the brush only styles. */
    private static final int AXIOM_BRUSH_SHAPES = 8;

    private static final Source BRUSH = new Source() {
        public String id() {
            return "brush";
        }

        private int shapeIndex(int index) {
            int extra = index - AXIOM_BRUSH_SHAPES;
            return extra >= 0 && extra < ExtraShapes.extraShapeCount() ? ExtraShapes.STAR + extra : -1;
        }

        private int tipIndex(int index) {
            int tip = index - AXIOM_BRUSH_SHAPES - ExtraShapes.extraShapeCount();
            return tip >= 0 && tip < BrushTips.count() ? tip : -1;
        }

        public String category(int index) {
            if (index < AXIOM_BRUSH_SHAPES) {
                return "axiom";
            }
            int shape = this.shapeIndex(index);
            return shape >= 0 ? categoryOf(shape) : "brush";
        }

        public String key(int index) {
            int shape = this.shapeIndex(index);
            return shape >= 0 ? keyOf(shape) : "";
        }

        public int iconKey(int index) {
            int shape = this.shapeIndex(index);
            if (shape >= 0) {
                return shape;
            }
            return index < AXIOM_BRUSH_SHAPES ? -1000 - index : -2000 - this.tipIndex(index);
        }

        public int[] icon(int index) {
            int shape = this.shapeIndex(index);
            if (shape >= 0) {
                return renderIcon(shape);
            }
            if (index < AXIOM_BRUSH_SHAPES) {
                return switch (index) {
                    case 3 -> renderTest(new float[] {1, 1.2f, 1}, axiomTest(3), null);
                    case 4 -> renderTest(new float[] {1, 0.65f, 1}, axiomTest(0), null);
                    case 5 -> renderTest(new float[] {1, 0.6f, 1}, axiomTest(1), null);
                    case 6 -> renderTest(new float[] {0.7f, 1.3f, 0.7f}, axiomTest(6), null);
                    case 7 -> renderTest(new float[] {1, 1, 1}, axiomTest(8), null);
                    default -> renderTest(new float[] {1, 1, 1}, axiomTest(index), null);
                };
            }
            int tip = this.tipIndex(index);
            if (tip < 0) {
                return new int[RESOLUTION * RESOLUTION];
            }
            ExtraShapes.Voxels voxels = BrushTips.voxelize(tip, 15, 15);
            ShapeTest test = (x, y, z) -> voxels.contains(Math.round(x * 7), Math.round(y * 7), Math.round(z * 7));
            return renderTest(new float[] {1, 1, 1}, test, null);
        }
    };
    /** Only the addon shapes, counted from {@link ExtraShapes#STAR}: for the Shape Painter. */
    private static final Source PAINTER = new Source() {
        public String id() {
            return "painter";
        }

        public String category(int index) {
            return categoryOf(ExtraShapes.STAR + index);
        }

        public String key(int index) {
            return keyOf(ExtraShapes.STAR + index);
        }

        public int iconKey(int index) {
            return ExtraShapes.STAR + index;
        }

        public int[] icon(int index) {
            return renderIcon(ExtraShapes.STAR + index);
        }
    };

    private static final ImString SEARCH = new ImString(64);
    private static final ImBoolean OPEN = new ImBoolean(false);
    private static String category = "all";
    private static int iconsThisFrame = 0;
    private static int lastFrame = -1;

    private ShapePicker() {
    }

    /**
     * Draws the current shape with a button that opens the picker window.
     * @return whether the shape changed
     */
    public static boolean draw(int[] value, String[] names) {
        return draw(value, names, SHAPE_TOOL);
    }

    /** The same picker for the brush shape of Axiom's brush tools (rock, paint, sculpt, ...). */
    public static boolean drawBrush(int[] value, String[] names) {
        return draw(value, names, BRUSH);
    }

    /** The picker over the addon shapes only, for the Shape Painter; value counts from {@link ExtraShapes#STAR}. */
    public static boolean drawPainter(int[] value, String[] names) {
        return draw(value, names, PAINTER);
    }

    private static boolean draw(int[] value, String[] names, Source source) {
        int frame = ImGui.getFrameCount();
        if (frame != lastFrame) {
            lastFrame = frame;
            iconsThisFrame = 0;
        }
        int current = Math.clamp(value[0], 0, names.length - 1);
        boolean openNow = false;

        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        float tile = 52;
        if (ImGui.invisibleButton("##philiox_shape_current", tile, tile)) {
            openNow = true;
        }
        boolean hovered = ImGui.isItemHovered();
        ImDrawList list = ImGui.getWindowDrawList();
        list.addRectFilled(startX, startY, startX + tile, startY + tile,
            ImGui.getColorU32(hovered ? ImGuiCol.FrameBgHovered : ImGuiCol.FrameBg), 6);
        drawIcon(list, source, current, startX + 4, startY + 4, tile - 8);
        ImGui.sameLine();
        ImGui.beginGroup();
        ImGui.textDisabled(t("picker.shape"));
        ImGui.text(names[current]);
        if (ImGui.button(t("picker.open"))) {
            openNow = true;
        }
        ImGui.endGroup();

        if (openNow) {
            OPEN.set(true);
            ICONS.remove(source.iconKey(current));
            ImGui.openPopup(POPUP + source.id());
        }
        return drawPopup(value, names, current, source);
    }

    private static boolean drawPopup(int[] value, String[] names, int current, Source source) {
        ImGui.setNextWindowSize(820, 560, ImGuiCond.Appearing);
        if (!ImGui.beginPopupModal(t("picker.title") + "###" + POPUP + source.id(), OPEN, 0)) {
            return false;
        }
        boolean changed = false;

        ImGui.setNextItemWidth(-1);
        if (ImGui.isWindowAppearing()) {
            ImGui.setKeyboardFocusHere();
        }
        ImGui.inputTextWithHint("##philiox_shape_search", t("picker.search"), SEARCH);
        String query = SEARCH.get().trim().toLowerCase(Locale.ROOT);

        // Categories with their counts
        ImGui.beginChild("##philiox_shape_categories", 170, 0, true);
        for (String key : CATEGORIES) {
            int count = 0;
            for (int i = 0; i < names.length; i++) {
                if (key.equals("all") || key.equals(source.category(i))) {
                    count++;
                }
            }
            if (count == 0) {
                continue;
            }
            if (ImGui.selectable(t("picker.category." + key) + " (" + count + ")###cat_" + key, key.equals(category) && query.isEmpty())) {
                category = key;
                SEARCH.set("");
                query = "";
            }
        }
        ImGui.endChild();
        ImGui.sameLine();

        ImGui.beginChild("##philiox_shape_grid", 0, 0, true);
        List<Integer> shown = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            boolean matches = query.isEmpty()
                ? category.equals("all") || category.equals(source.category(i))
                : names[i].toLowerCase(Locale.ROOT).contains(query) || source.key(i).contains(query);
            if (matches) {
                shown.add(i);
            }
        }
        if (shown.isEmpty()) {
            ImGui.textDisabled(t("picker.empty"));
        }
        float spacing = 6;
        int columns = Math.max(1, (int) ((ImGui.getContentRegionAvailX() + spacing) / (TILE_WIDTH + spacing)));
        ImDrawList list = ImGui.getWindowDrawList();
        for (int n = 0; n < shown.size(); n++) {
            int index = shown.get(n);
            if (n % columns != 0) {
                ImGui.sameLine(0, spacing);
            }
            float x = ImGui.getCursorScreenPosX();
            float y = ImGui.getCursorScreenPosY();
            if (ImGui.invisibleButton("##shape_" + index, TILE_WIDTH, TILE_HEIGHT)) {
                value[0] = index;
                changed = index != current;
                ImGui.closeCurrentPopup();
            }
            if (!ImGui.isItemVisible()) {
                continue;
            }
            boolean hovered = ImGui.isItemHovered();
            int background = index == current ? ImGuiCol.HeaderActive : hovered ? ImGuiCol.HeaderHovered : ImGuiCol.FrameBg;
            list.addRectFilled(x, y, x + TILE_WIDTH, y + TILE_HEIGHT, ImGui.getColorU32(background), 8);
            if (index == current) {
                list.addRect(x, y, x + TILE_WIDTH, y + TILE_HEIGHT, ImGui.getColorU32(ImGuiCol.CheckMark), 8, 0, 2);
            }
            drawIcon(list, source, index, x + (TILE_WIDTH - ICON_SIZE) / 2, y + 6, ICON_SIZE);
            String name = fit(names[index], TILE_WIDTH - 8);
            list.addText(x + (TILE_WIDTH - ImGui.calcTextSizeX(name)) / 2, y + TILE_HEIGHT - ImGui.getTextLineHeight() - 6,
                ImGui.getColorU32(ImGuiCol.Text), name);
            if (hovered) {
                ImGui.setTooltip(names[index] + "\n" + t("picker.category." + source.category(index)));
            }
        }
        ImGui.endChild();
        ImGui.endPopup();
        return changed;
    }

    private static String fit(String text, float width) {
        if (ImGui.calcTextSizeX(text) <= width) {
            return text;
        }
        String shortened = text;
        while (shortened.length() > 1 && ImGui.calcTextSizeX(shortened + "...") > width) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened + "...";
    }

    // ---- Categories ----

    private static String keyOf(int index) {
        int packIndex = index - ExtraShapes.PACK_START;
        if (packIndex >= 0 && packIndex < ShapePack.SHAPES.size()) {
            return ShapePack.SHAPES.get(packIndex).key();
        }
        return "";
    }

    private static String categoryOf(int index) {
        if (index < ExtraShapes.axiomShapeCount()) {
            return "axiom";
        }
        if (index < ExtraShapes.PACK_START) {
            return "basic";
        }
        int packIndex = index - ExtraShapes.PACK_START;
        if (packIndex >= ShapePack.CATEGORIES.size()) {
            return "objects";
        }
        return CATEGORY_OVERRIDES.getOrDefault(keyOf(index), ShapePack.CATEGORIES.get(packIndex));
    }

    // ---- Icons ----

    private static void drawIcon(ImDrawList list, Source source, int index, float x, float y, float size) {
        int key = source.iconKey(index);
        int[] pixels = ICONS.get(key);
        if (pixels == null) {
            if (iconsThisFrame >= ICONS_PER_FRAME) {
                return;
            }
            iconsThisFrame++;
            pixels = source.icon(index);
            ICONS.put(key, pixels);
        }
        float pixel = size / RESOLUTION;
        float alpha = ImGui.getStyle().getAlpha();
        for (int row = 0; row < RESOLUTION; row++) {
            int column = 0;
            while (column < RESOLUTION) {
                int colour = pixels[row * RESOLUTION + column];
                int end = column + 1;
                while (end < RESOLUTION && pixels[row * RESOLUTION + end] == colour) {
                    end++;
                }
                if (colour != 0) {
                    int a = (int) (((colour >>> 24) & 0xFF) * alpha);
                    list.addRectFilled(x + column * pixel, y + row * pixel, x + end * pixel, y + (row + 1) * pixel,
                        (colour & 0xFFFFFF) | (a << 24));
                }
                column = end;
            }
        }
    }

    /** Ray marches the shape from a tilted view; returns ImGui colours (ABGR), 0 for empty pixels. */
    private static int[] renderIcon(int index) {
        float[] size;
        ShapeTest test;
        ExtraShapes.ShapeMaterial material = null;
        if (index < ExtraShapes.axiomShapeCount()) {
            size = axiomSize(index);
            test = axiomTest(index);
        } else {
            float[] preferred = ExtraShapes.defaultSize(index);
            size = preferred != null ? preferred : new float[] {21, 21, 21};
            ShapeDefinition definition = ExtraShapes.previewDefinition(index, size);
            if (definition == null) {
                return new int[RESOLUTION * RESOLUTION];
            }
            test = definition.test();
            material = definition.material();
        }
        return renderTest(size, test, material);
    }

    private static int[] renderTest(float[] size, ShapeTest test, @Nullable ExtraShapes.ShapeMaterial material) {
        int[] pixels = new int[RESOLUTION * RESOLUTION];
        float max = Math.max(size[0], Math.max(size[1], size[2]));
        double hx = size[0] / max;
        double hy = size[1] / max;
        double hz = size[2] / max;

        double yaw = Math.toRadians(-32);
        double pitch = Math.toRadians(22);
        double cosYaw = Math.cos(yaw);
        double sinYaw = Math.sin(yaw);
        double cosPitch = Math.cos(pitch);
        double sinPitch = Math.sin(pitch);

        // Fit the projected bounding box into the icon
        double extent = 0;
        double depthExtent = 0;
        for (int i = -1; i <= 1; i += 2) {
            for (int j = -1; j <= 1; j += 2) {
                for (int k = -1; k <= 1; k += 2) {
                    double wx = i * hx;
                    double wy = j * hy;
                    double wz = k * hz;
                    double vx = wx * cosYaw - wz * sinYaw;
                    double tz = wx * sinYaw + wz * cosYaw;
                    double vy = wy * cosPitch - tz * sinPitch;
                    double vz = wy * sinPitch + tz * cosPitch;
                    extent = Math.max(extent, Math.max(Math.abs(vx), Math.abs(vy)));
                    depthExtent = Math.max(depthExtent, Math.abs(vz));
                }
            }
        }
        extent *= 1.04;

        int[] depth = new int[RESOLUTION * RESOLUTION];
        int[] base = new int[RESOLUTION * RESOLUTION];
        for (int row = 0; row < RESOLUTION; row++) {
            for (int column = 0; column < RESOLUTION; column++) {
                double vx = ((column + 0.5) / RESOLUTION * 2 - 1) * extent;
                double vy = (1 - (row + 0.5) / RESOLUTION * 2) * extent;
                depth[row * RESOLUTION + column] = -1;
                for (int step = 0; step < DEPTH_STEPS; step++) {
                    double vz = depthExtent - (step + 0.5) / DEPTH_STEPS * 2 * depthExtent;
                    // View space back to world space: undo pitch, then yaw
                    double wy = vy * cosPitch + vz * sinPitch;
                    double tz = -vy * sinPitch + vz * cosPitch;
                    double wx = vx * cosYaw + tz * sinYaw;
                    double wz = -vx * sinYaw + tz * cosYaw;
                    float nx = (float) (wx / hx);
                    float ny = (float) (wy / hy);
                    float nz = (float) (wz / hz);
                    if (Math.abs(nx) > 1 || Math.abs(ny) > 1 || Math.abs(nz) > 1) {
                        continue;
                    }
                    boolean inside;
                    try {
                        inside = test.contains(nx, ny, nz);
                    } catch (RuntimeException e) {
                        inside = false;
                    }
                    if (inside) {
                        depth[row * RESOLUTION + column] = step;
                        base[row * RESOLUTION + column] = colourAt(material, nx, ny, nz);
                        break;
                    }
                }
            }
        }

        for (int row = 0; row < RESOLUTION; row++) {
            for (int column = 0; column < RESOLUTION; column++) {
                int d = depth[row * RESOLUTION + column];
                if (d < 0) {
                    continue;
                }
                // Nearer is brighter, light from the top left
                double brightness = 1.0 - 0.45 * d / DEPTH_STEPS;
                int neighbour = row > 0 && column > 0 ? depth[(row - 1) * RESOLUTION + column - 1] : -1;
                double slope = neighbour < 0 ? 4 : neighbour - d;
                brightness += Math.clamp(slope * 0.05, -0.22, 0.22);
                pixels[row * RESOLUTION + column] = shade(base[row * RESOLUTION + column], brightness);
            }
        }
        return pixels;
    }

    private static int colourAt(@Nullable ExtraShapes.ShapeMaterial material, float x, float y, float z) {
        if (material == null) {
            return DEFAULT_TINT;
        }
        try {
            BlockState state = material.at(x, y, z);
            if (state == null) {
                return DEFAULT_TINT;
            }
            int colour = state.getBlock().defaultMapColor().col;
            // Glass and other blocks without a map colour
            return colour == 0 ? 0xCFE6F0 : colour;
        } catch (RuntimeException e) {
            return DEFAULT_TINT;
        }
    }

    /** RGB times brightness, packed as opaque ImGui colour (ABGR). */
    private static int shade(int rgb, double brightness) {
        int r = (int) Math.clamp(((rgb >> 16) & 0xFF) * brightness, 0, 255);
        int g = (int) Math.clamp(((rgb >> 8) & 0xFF) * brightness, 0, 255);
        int b = (int) Math.clamp((rgb & 0xFF) * brightness, 0, 255);
        return 0xFF000000 | (b << 16) | (g << 8) | r;
    }

    private static float[] axiomSize(int index) {
        return switch (index) {
            case 10 -> new float[] {1, 0.36f, 1};
            case 3, 5, 7 -> new float[] {1, 1.2f, 1};
            case 6 -> new float[] {0.7f, 1.3f, 0.7f};
            default -> new float[] {1, 1, 1};
        };
    }

    /** Close enough versions of Axiom's own 13 solid shapes, only for their icons. */
    private static ShapeTest axiomTest(int index) {
        double phi = (1 + Math.sqrt(5)) / 2;
        return switch (index) {
            case 0 -> (x, y, z) -> x * x + y * y + z * z <= 1;
            case 1 -> (x, y, z) -> true;
            case 2 -> (x, y, z) -> Math.abs(x) + Math.abs(y) + Math.abs(z) <= 1;
            case 3 -> (x, y, z) -> x * x + z * z <= 1;
            case 4 -> (x, y, z) -> x * x * x * x + y * y * y * y + z * z * z * z <= 1;
            case 5 -> (x, y, z) -> x * x * x * x + z * z * z * z <= 1;
            case 6 -> (x, y, z) -> {
                double cy = Math.clamp(y, -0.46f, 0.46f);
                return x * x + z * z + ShapePack.sq((y - cy) / 0.54) <= 1;
            };
            case 7 -> (x, y, z) -> {
                double r = x * x + z * z;
                return r <= 1 && r >= 0.36;
            };
            case 8 -> (x, y, z) -> Math.sqrt(x * x + z * z) <= (1 - y) / 2;
            case 9 -> (x, y, z) -> Math.max(Math.abs(x), Math.abs(z)) <= (1 - y) / 2;
            case 10 -> (x, y, z) -> ShapePack.sq(Math.sqrt(x * x + z * z) - 0.64) + ShapePack.sq(y * 0.36) <= 0.36 * 0.36;
            case 11 -> polyhedron(permutations(0, 1, phi), 0.795);
            default -> polyhedron(concat(new double[][] {{1, 1, 1}}, permutations(0, 1 / phi, phi)), 0.7558);
        };
    }

    private static double[][] permutations(double a, double b, double c) {
        List<double[]> normals = new ArrayList<>();
        for (int sb = -1; sb <= 1; sb += 2) {
            for (int sc = -1; sc <= 1; sc += 2) {
                normals.add(new double[] {a, b * sb, c * sc});
                normals.add(new double[] {b * sb, c * sc, a});
                normals.add(new double[] {c * sc, a, b * sb});
            }
        }
        return normals.toArray(new double[0][]);
    }

    private static double[][] concat(double[][] a, double[][] b) {
        List<double[]> all = new ArrayList<>(List.of(b));
        for (double[] n : a) {
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    all.add(new double[] {n[0] * sx, n[1] * sy, n[2]});
                }
            }
        }
        return all.toArray(new double[0][]);
    }

    /** Convex solid: inside all face planes (mirrored, so every normal stands for two faces). */
    private static ShapeTest polyhedron(double[][] normals, double inradius) {
        double[][] unit = new double[normals.length][];
        for (int i = 0; i < normals.length; i++) {
            double[] n = normals[i];
            double length = Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
            unit[i] = new double[] {n[0] / length, n[1] / length, n[2] / length};
        }
        return (x, y, z) -> {
            for (double[] n : unit) {
                if (Math.abs(n[0] * x + n[1] * y + n[2] * z) > inradius) {
                    return false;
                }
            }
            return true;
        };
    }

    private static String t(String key) {
        return I18n.get("philioxaxiomaddons." + key);
    }

}
