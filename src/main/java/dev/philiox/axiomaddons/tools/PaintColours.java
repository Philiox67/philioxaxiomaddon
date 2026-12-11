package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.block_maps.BlockColourMap;
import com.moulberry.axiom.custom_blocks.CustomBlockState;
import com.moulberry.axiom.custom_blocks.ServerCustomBlocks;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.editor.widgets.SelectBlockWidget;
import com.moulberry.axiom.tools.Tool;
import imgui.moulberry92.ImGui;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.UnaryOperator;

/**
 * Colour variation for the Shape Painter: every painted shape gets its own colours, picked at random from a
 * block palette, stepped through the palette, blended along it as a gradient, shifted to another dye colour or
 * turned around the colour wheel. On top of that each shape can get a little lighter or darker.
 */
final class PaintColours {

    static final int MODE_RANDOM = 0;
    static final int MODE_CYCLE = 1;
    static final int MODE_GRADIENT = 2;
    static final int MODE_DYE = 3;
    static final int MODE_HUE = 4;
    static final String[] MODE_KEYS = {"random", "cycle", "gradient", "dye", "hue"};
    private static final String[] PRESET_KEYS = {"rainbow", "pastel", "earth", "ocean", "stone"};
    private static final int MAX_BLOCKS = 16;
    private static final int FULL_FLAGS = BlockColourMap.FLAG_SOLID | BlockColourMap.FLAG_OPAQUE | BlockColourMap.FLAG_FULL_CUBE
        | BlockColourMap.FLAG_NO_ORES | BlockColourMap.FLAG_NO_GLAZED_TERRACOTTA | BlockColourMap.FLAG_NO_TILE_ENTITIES;
    /** Longer names first, so light_blue is not read as blue. */
    private static final String[] DYES_BY_LENGTH = {"light_blue", "light_gray", "magenta", "orange", "yellow", "purple",
        "white", "black", "brown", "green", "lime", "cyan", "blue", "pink", "gray", "red"};
    /** The colourful dyes around the colour wheel; whites and greys keep their colour. */
    private static final String[] DYE_WHEEL = {"red", "orange", "yellow", "lime", "green", "cyan", "light_blue", "blue",
        "purple", "magenta", "pink", "brown"};

    boolean enabled = false;
    final int[] mode = {MODE_RANDOM};
    final List<BlockState> palette = new ArrayList<>();
    private final List<SelectBlockWidget> widgets = new ArrayList<>();
    boolean keepDetail = true;
    final float[] paletteMix = {0f};
    final int[] gradientLength = {12};
    final float[] hueRange = {0.5f};
    final float[] brightness = {0.15f};
    private final int[] preset = {0};

    /** Shapes painted so far, steps the cycle and gradient modes; keeps counting over strokes. */
    private int painted = 0;

    PaintColours() {
        this.applyPreset(0);
    }

    boolean usesPalette() {
        return this.mode[0] == MODE_RANDOM || this.mode[0] == MODE_CYCLE || this.mode[0] == MODE_GRADIENT;
    }

    /**
     * The recolouring for one shape. {@code states} are the blocks the shape is about to place, used to find its
     * main material. Returns null when colours are not varied.
     */
    @Nullable UnaryOperator<BlockState> forShape(List<BlockState> states, Random random) {
        if (!this.enabled || states.isEmpty()) {
            return null;
        }
        int index = this.painted++;
        double light = 1 + (random.nextDouble() * 2 - 1) * this.brightness[0];
        Map<BlockState, BlockState> cache = new HashMap<>();

        if (this.usesPalette()) {
            if (this.palette.isEmpty()) {
                return null;
            }
            BlockState target = this.target(index, random);
            BlockState body = mostCommon(states);
            Vec3 bodyLab = BlockColourMap.getLab(body.getBlock());
            Vec3 targetLab = BlockColourMap.getLab(target.getBlock());
            // A lighter or darker version of the target, for the whole shape
            BlockState lit = light != 1 && targetLab != null && BlockFilter.isFullBlock(target)
                ? nearest(targetLab.x * light, targetLab.y, targetLab.z, target) : target;
            double mix = this.paletteMix[0];
            return state -> {
                if (state.isAir()) {
                    return state;
                }
                boolean isBody = !this.keepDetail || state == body;
                if (isBody) {
                    if (mix > 0 && this.palette.size() > 1 && random.nextDouble() < mix) {
                        return this.palette.get(random.nextInt(this.palette.size()));
                    }
                    return lit;
                }
                // Detail blocks move along with the body: the same shift through colour space
                return cache.computeIfAbsent(state, s -> {
                    Vec3 lab = BlockColourMap.getLab(s.getBlock());
                    if (lab == null || bodyLab == null || targetLab == null || !BlockFilter.isFullBlock(s)) {
                        return s;
                    }
                    return nearest((lab.x + targetLab.x - bodyLab.x) * light, lab.y + targetLab.y - bodyLab.y,
                        lab.z + targetLab.z - bodyLab.z, s);
                });
            };
        }

        if (this.mode[0] == MODE_DYE) {
            int shift = 1 + random.nextInt(DYE_WHEEL.length - 1);
            return state -> state.isAir() ? state : cache.computeIfAbsent(state, s -> brighten(dyeShift(s, shift), light));
        }

        // Turn every colour of the shape by the same angle around the colour wheel
        double angle = (random.nextDouble() * 2 - 1) * this.hueRange[0] * Math.PI;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return state -> state.isAir() ? state : cache.computeIfAbsent(state, s -> {
            Vec3 lab = BlockColourMap.getLab(s.getBlock());
            if (lab == null || !BlockFilter.isFullBlock(s)) {
                return s;
            }
            return nearest(lab.x * light, lab.y * cos - lab.z * sin, lab.y * sin + lab.z * cos, s);
        });
    }

    /** The palette block for the n-th shape. */
    private BlockState target(int index, Random random) {
        int n = this.palette.size();
        if (n == 1) {
            return this.palette.get(0);
        }
        return switch (this.mode[0]) {
            case MODE_CYCLE -> this.palette.get(index % n);
            case MODE_GRADIENT -> {
                // Up and back down the palette, gradientLength shapes from the first block to the last
                int length = Math.max(1, this.gradientLength[0]);
                double t = (double) (index % (2 * length)) / length;
                double pos = (t <= 1 ? t : 2 - t) * (n - 1);
                int seg = Math.min(n - 2, (int) Math.floor(pos));
                double frac = pos - seg;
                BlockState a = this.palette.get(seg);
                BlockState b = this.palette.get(seg + 1);
                Vec3 la = BlockColourMap.getLab(a.getBlock());
                Vec3 lb = BlockColourMap.getLab(b.getBlock());
                if (la == null || lb == null || frac < 0.08 || frac > 0.92) {
                    yield frac < 0.5 ? a : b;
                }
                yield nearest(la.x + (lb.x - la.x) * frac, la.y + (lb.y - la.y) * frac, la.z + (lb.z - la.z) * frac,
                    frac < 0.5 ? a : b);
            }
            default -> this.palette.get(random.nextInt(n));
        };
    }

    private static BlockState mostCommon(List<BlockState> states) {
        Map<BlockState, Integer> counts = new HashMap<>();
        BlockState best = states.get(0);
        int bestCount = 0;
        for (BlockState state : states) {
            int count = counts.merge(state, 1, Integer::sum);
            if (count > bestCount) {
                bestCount = count;
                best = state;
            }
        }
        return best;
    }

    private static BlockState nearest(double l, double a, double b, BlockState fallback) {
        BlockState best = BlockFilter.firstAllowed(BlockColourMap.getNearestLabN(l, a, b, 16, FULL_FLAGS), true);
        return best != null ? best : fallback;
    }

    private static BlockState brighten(BlockState state, double light) {
        if (light == 1 || !BlockFilter.isFullBlock(state)) {
            return state;
        }
        Vec3 lab = BlockColourMap.getLab(state.getBlock());
        return lab == null ? state : nearest(lab.x * light, lab.y, lab.z, state);
    }

    /** red_wool becomes, with a shift of two, yellow_wool. Blocks without a dye colour stay as they are. */
    static BlockState dyeShift(BlockState state, int shift) {
        Identifier key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path = key.getPath();
        for (String dye : DYES_BY_LENGTH) {
            int at = path.indexOf(dye);
            if (at < 0 || (at > 0 && path.charAt(at - 1) != '_')) {
                continue;
            }
            int wheel = List.of(DYE_WHEEL).indexOf(dye);
            if (wheel < 0) {
                return state;
            }
            String other = DYE_WHEEL[(wheel + shift) % DYE_WHEEL.length];
            Identifier id = Identifier.fromNamespaceAndPath(key.getNamespace(),
                path.substring(0, at) + other + path.substring(at + dye.length()));
            if (!BuiltInRegistries.BLOCK.containsKey(id)) {
                return state;
            }
            Block block = BuiltInRegistries.BLOCK.getValue(id);
            return block.withPropertiesOf(state);
        }
        return state;
    }

    private void applyPreset(int preset) {
        String[] ids = switch (preset) {
            case 1 -> new String[] {"pink_concrete_powder", "light_blue_concrete_powder", "lime_concrete_powder",
                "yellow_concrete_powder", "magenta_concrete_powder", "white_concrete_powder"};
            case 2 -> new String[] {"terracotta", "brown_terracotta", "orange_terracotta", "yellow_terracotta",
                "red_terracotta", "light_gray_terracotta", "white_terracotta"};
            case 3 -> new String[] {"dark_prismarine", "prismarine", "prismarine_bricks", "light_blue_concrete",
                "cyan_concrete", "blue_concrete"};
            case 4 -> new String[] {"stone", "andesite", "cobblestone", "tuff", "diorite", "deepslate", "calcite"};
            default -> new String[] {"red_concrete", "orange_concrete", "yellow_concrete", "lime_concrete",
                "light_blue_concrete", "blue_concrete", "purple_concrete", "magenta_concrete"};
        };
        this.palette.clear();
        this.widgets.clear();
        for (String id : ids) {
            Identifier key = Identifier.withDefaultNamespace(id);
            if (BuiltInRegistries.BLOCK.containsKey(key)) {
                this.palette.add(BuiltInRegistries.BLOCK.getValue(key).defaultBlockState());
            }
        }
    }

    void displayOptions() {
        ImGuiHelper.separatorWithText(AddonTool.t("painter.colours"));
        if (ImGui.checkbox(AddonTool.t("painter.colours.enabled"), this.enabled)) {
            this.enabled = !this.enabled;
        }
        if (!this.enabled) {
            return;
        }
        TreeTool.combo("painter.colours.mode", this.mode, MODE_KEYS, "painter.colours.mode.");
        switch (this.mode[0]) {
            case MODE_GRADIENT -> ImGui.sliderInt(AddonTool.t("painter.colours.gradient_length"), this.gradientLength, 2, 64);
            case MODE_HUE -> ImGui.sliderFloat(AddonTool.t("painter.colours.hue_range"), this.hueRange, 0.05f, 1f, "%.2f");
            default -> {
            }
        }
        ImGui.sliderFloat(AddonTool.t("painter.colours.brightness"), this.brightness, 0f, 0.5f, "%.2f");
        if (this.usesPalette()) {
            if (ImGui.checkbox(AddonTool.t("painter.colours.keep_detail"), this.keepDetail)) {
                this.keepDetail = !this.keepDetail;
            }
            if (this.mode[0] != MODE_GRADIENT) {
                ImGui.sliderFloat(AddonTool.t("painter.colours.mix"), this.paletteMix, 0f, 1f, "%.2f");
            }
            this.paletteOptions();
        }
        ImGui.textWrapped(AddonTool.t("painter.colours.hint." + MODE_KEYS[this.mode[0]]));
    }

    private void paletteOptions() {
        ImGui.text(AddonTool.t("painter.colours.palette"));
        while (this.widgets.size() < this.palette.size()) {
            this.widgets.add(new SelectBlockWidget(false));
        }
        int remove = -1;
        int moveUp = -1;
        for (int i = 0; i < this.palette.size(); i++) {
            ImGui.pushID(5100 + i);
            ImGui.beginDisabled(i == 0);
            if (ImGui.arrowButton("up", 2)) {
                moveUp = i;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            ImGui.beginDisabled(i == this.palette.size() - 1);
            if (ImGui.arrowButton("down", 3)) {
                moveUp = i + 1;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            ImGui.beginDisabled(this.palette.size() <= 1);
            if (ImGui.button("x")) {
                remove = i;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            BlockState old = this.palette.get(i);
            CustomBlockState picked = ImGuiHelper.blockStateWidget(this.widgets.get(i),
                ServerCustomBlocks.getCustomOrVanillaStateFor(old), (i + 1) + ". ", 5200 + i);
            if (picked != null && picked.getVanillaState() != old) {
                this.palette.set(i, picked.getVanillaState());
            }
            ImGui.popID();
        }
        if (moveUp > 0) {
            this.palette.add(moveUp - 1, this.palette.remove(moveUp));
        }
        if (remove >= 0) {
            this.palette.remove(remove);
            this.widgets.remove(remove);
        }
        ImGui.beginDisabled(this.palette.size() >= MAX_BLOCKS);
        if (ImGui.button(AddonTool.t("painter.colours.add_block"))) {
            this.palette.add(Tool.getActiveBlock());
        }
        ImGui.endDisabled();
        ImGui.sameLine();
        if (ImGui.button(AddonTool.t("painter.colours.restart"))) {
            this.painted = 0;
        }
        TreeTool.combo("painter.colours.preset", this.preset, PRESET_KEYS, "painter.colours.preset.");
        ImGui.sameLine();
        if (ImGui.button(AddonTool.t("painter.colours.use_preset"))) {
            this.applyPreset(this.preset[0]);
        }
    }

    void write(CompoundTag tag) {
        tag.putBoolean("VaryColours", this.enabled);
        tag.putInt("ColourMode", this.mode[0]);
        StringBuilder ids = new StringBuilder();
        for (BlockState state : this.palette) {
            if (!ids.isEmpty()) {
                ids.append(',');
            }
            ids.append(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        }
        tag.putString("ColourPalette", ids.toString());
        tag.putBoolean("KeepDetail", this.keepDetail);
        tag.putFloat("PaletteMix", this.paletteMix[0]);
        tag.putInt("GradientLength", this.gradientLength[0]);
        tag.putFloat("HueRange", this.hueRange[0]);
        tag.putFloat("Brightness", this.brightness[0]);
        tag.putInt("ColourPreset", this.preset[0]);
    }

    void load(CompoundTag tag) {
        this.enabled = tag.getBooleanOr("VaryColours", false);
        this.mode[0] = Math.clamp(tag.getIntOr("ColourMode", MODE_RANDOM), 0, MODE_KEYS.length - 1);
        List<BlockState> loaded = new ArrayList<>();
        for (String id : tag.getStringOr("ColourPalette", "").split(",")) {
            Identifier key = Identifier.tryParse(id.trim());
            if (key != null && !id.isBlank() && BuiltInRegistries.BLOCK.containsKey(key) && loaded.size() < MAX_BLOCKS) {
                loaded.add(BuiltInRegistries.BLOCK.getValue(key).defaultBlockState());
            }
        }
        if (!loaded.isEmpty()) {
            this.palette.clear();
            this.palette.addAll(loaded);
            this.widgets.clear();
        }
        this.keepDetail = tag.getBooleanOr("KeepDetail", true);
        this.paletteMix[0] = Math.clamp(tag.getFloatOr("PaletteMix", 0f), 0f, 1f);
        this.gradientLength[0] = Math.clamp(tag.getIntOr("GradientLength", 12), 2, 64);
        this.hueRange[0] = Math.clamp(tag.getFloatOr("HueRange", 0.5f), 0.05f, 1f);
        this.brightness[0] = Math.clamp(tag.getFloatOr("Brightness", 0.15f), 0f, 0.5f);
        this.preset[0] = Math.clamp(tag.getIntOr("ColourPreset", 0), 0, PRESET_KEYS.length - 1);
    }
}
