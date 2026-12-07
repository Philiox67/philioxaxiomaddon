package dev.philiox.axiomaddons.tools;

import imgui.moulberry92.ImDrawList;
import imgui.moulberry92.ImGui;
import imgui.moulberry92.flag.ImGuiCol;
import imgui.moulberry92.flag.ImGuiCond;
import imgui.moulberry92.type.ImBoolean;
import imgui.moulberry92.type.ImString;
import net.minecraft.client.resources.language.I18n;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Picker window for the gradient styles, like the shape picker: categories on the left, a search field and a grid
 * of tiles that preview every style in the colours of the two chosen blocks.
 */
public final class GradientStylePicker {

    /** The value of a style at a cell of the preview, 0..1. */
    @FunctionalInterface
    public interface Preview {
        double value(int style, int x, int z, int size);
    }

    private static final String POPUP = "philiox_gradient_picker";
    private static final String[] CATEGORIES = {"all", "smooth", "bands", "organic", "patterns"};
    private static final int RESOLUTION = 24;
    private static final int PREVIEWS_PER_FRAME = 6;
    private static final float TILE_WIDTH = 92;
    private static final float TILE_HEIGHT = 96;
    private static final float ICON_SIZE = 60;

    private static final Map<Integer, float[]> VALUES = new HashMap<>();
    private static final ImString SEARCH = new ImString(64);
    private static final ImBoolean OPEN = new ImBoolean(false);
    private static String category = "all";
    private static int previewsThisFrame = 0;
    private static int lastFrame = -1;

    private GradientStylePicker() {
    }

    /**
     * Draws the current style with a button that opens the picker.
     * @return whether the style changed
     */
    public static boolean draw(int[] value, String[] keys, String[] categories, Preview preview, int colourA, int colourB) {
        int frame = ImGui.getFrameCount();
        if (frame != lastFrame) {
            lastFrame = frame;
            previewsThisFrame = 0;
        }
        int current = Math.clamp(value[0], 0, keys.length - 1);
        boolean openNow = false;

        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        float tile = 52;
        if (ImGui.invisibleButton("##philiox_gradient_current", tile, tile)) {
            openNow = true;
        }
        boolean hovered = ImGui.isItemHovered();
        ImDrawList list = ImGui.getWindowDrawList();
        list.addRectFilled(startX, startY, startX + tile, startY + tile,
            ImGui.getColorU32(hovered ? ImGuiCol.FrameBgHovered : ImGuiCol.FrameBg), 6);
        drawPreview(list, current, preview, startX + 4, startY + 4, tile - 8, colourA, colourB, true);
        ImGui.sameLine();
        ImGui.beginGroup();
        ImGui.textDisabled(t("gradient.style"));
        ImGui.text(name(keys[current]));
        if (ImGui.button(t("gradient.picker.open"))) {
            openNow = true;
        }
        ImGui.endGroup();

        if (openNow) {
            OPEN.set(true);
            ImGui.openPopup(POPUP);
        }
        return drawPopup(value, keys, categories, preview, current, colourA, colourB);
    }

    private static boolean drawPopup(int[] value, String[] keys, String[] categories, Preview preview, int current,
                                     int colourA, int colourB) {
        ImGui.setNextWindowSize(820, 560, ImGuiCond.Appearing);
        if (!ImGui.beginPopupModal(t("gradient.picker.title") + "###" + POPUP, OPEN, 0)) {
            return false;
        }
        boolean changed = false;
        ImGui.setNextItemWidth(-1);
        if (ImGui.isWindowAppearing()) {
            ImGui.setKeyboardFocusHere();
        }
        ImGui.inputTextWithHint("##philiox_gradient_search", t("picker.search"), SEARCH);
        String query = SEARCH.get().trim().toLowerCase(Locale.ROOT);

        ImGui.beginChild("##philiox_gradient_categories", 170, 0, true);
        for (String key : CATEGORIES) {
            int count = 0;
            for (String c : categories) {
                if (key.equals("all") || key.equals(c)) {
                    count++;
                }
            }
            if (ImGui.selectable(t("gradient.category." + key) + " (" + count + ")###gcat_" + key, key.equals(category) && query.isEmpty())) {
                category = key;
                SEARCH.set("");
                query = "";
            }
        }
        ImGui.endChild();
        ImGui.sameLine();

        ImGui.beginChild("##philiox_gradient_grid", 0, 0, true);
        List<Integer> shown = new ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            boolean matches = query.isEmpty()
                ? category.equals("all") || category.equals(categories[i])
                : name(keys[i]).toLowerCase(Locale.ROOT).contains(query) || keys[i].contains(query);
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
            if (ImGui.invisibleButton("##gstyle_" + index, TILE_WIDTH, TILE_HEIGHT)) {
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
            drawPreview(list, index, preview, x + (TILE_WIDTH - ICON_SIZE) / 2, y + 6, ICON_SIZE, colourA, colourB, false);
            String label = fit(name(keys[index]), TILE_WIDTH - 8);
            list.addText(x + (TILE_WIDTH - ImGui.calcTextSizeX(label)) / 2, y + TILE_HEIGHT - ImGui.getTextLineHeight() - 6,
                ImGui.getColorU32(ImGuiCol.Text), label);
            if (hovered) {
                ImGui.setTooltip(name(keys[index]) + "\n" + t("gradient.category." + categories[index]));
            }
        }
        ImGui.endChild();
        ImGui.endPopup();
        return changed;
    }

    /** Draws the cached preview of a style; previews are computed a few per frame so the window opens at once. */
    private static void drawPreview(ImDrawList list, int style, Preview preview, float x, float y, float size,
                                    int colourA, int colourB, boolean force) {
        float[] values = VALUES.get(style);
        if (values == null) {
            if (!force && previewsThisFrame >= PREVIEWS_PER_FRAME) {
                list.addRectFilled(x, y, x + size, y + size, ImGui.getColorU32(ImGuiCol.FrameBgActive), 4);
                return;
            }
            previewsThisFrame++;
            values = new float[RESOLUTION * RESOLUTION];
            for (int i = 0; i < RESOLUTION; i++) {
                for (int j = 0; j < RESOLUTION; j++) {
                    values[i * RESOLUTION + j] = (float) preview.value(style, i, j, RESOLUTION);
                }
            }
            VALUES.put(style, values);
        }
        float cell = size / RESOLUTION;
        int ar = colourA >> 16 & 0xFF;
        int ag = colourA >> 8 & 0xFF;
        int ab = colourA & 0xFF;
        int br = colourB >> 16 & 0xFF;
        int bg = colourB >> 8 & 0xFF;
        int bb = colourB & 0xFF;
        // Two blocks of the same colour would show nothing, then a dark to light ramp is used
        if (Math.abs(ar - br) + Math.abs(ag - bg) + Math.abs(ab - bb) < 60) {
            ar = 30;
            ag = 34;
            ab = 60;
            br = 250;
            bg = 214;
            bb = 140;
        }
        for (int i = 0; i < RESOLUTION; i++) {
            for (int j = 0; j < RESOLUTION; j++) {
                float v = values[i * RESOLUTION + j];
                int r = (int) (ar + (br - ar) * v);
                int g = (int) (ag + (bg - ag) * v);
                int b = (int) (ab + (bb - ab) * v);
                int colour = 0xFF000000 | b << 16 | g << 8 | r;
                float cx = x + i * cell;
                float cy = y + j * cell;
                list.addRectFilled(cx, cy, cx + cell + 0.5f, cy + cell + 0.5f, colour);
            }
        }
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

    private static String name(String key) {
        return t("gradient.style." + key);
    }

    private static String t(String key) {
        return I18n.get("philioxaxiomaddons." + key);
    }
}
