package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.block_maps.BlockColourMap;
import com.moulberry.axiom.clipboard.Selection;
import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.custom_blocks.ServerCustomBlocks;
import com.moulberry.axiom.custom_blocks.CustomBlockState;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.editor.widgets.SelectBlockWidget;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.tools.Tool;
import com.moulberry.axiom.utils.OkLabColourUtils;
import imgui.moulberry92.ImGui;
import imgui.moulberry92.flag.ImGuiColorEditFlags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fills Axiom's selection with a colour gradient through two or more blocks. Between two neighbouring blocks it
 * picks the blocks whose texture colour (Lab) matches best, so e.g. white concrete to black wool gives a smooth
 * grey ramp.
 */
public class GradientFillTool extends AddonTool {

    private static final int DIRECTION_UP = 0;
    private static final int DIRECTION_X = 1;
    private static final int DIRECTION_Z = 2;
    private static final int DIRECTION_RADIAL = 3;
    private static final int DIRECTION_CURVE = 4;
    private static final String[] DIRECTION_KEYS = {"up", "x", "z", "radial", "curve"};

    private static final int STYLE_LINEAR = 0;
    private static final int STYLE_SMOOTH = 1;
    private static final int STYLE_EASE_IN = 2;
    private static final int STYLE_EASE_OUT = 3;
    private static final int STYLE_STEPS = 4;
    private static final int STYLE_MIRROR = 5;
    private static final int STYLE_WAVE = 6;
    private static final int STYLE_REPEAT = 7;
    private static final int STYLE_NOISE = 8;
    private static final int STYLE_PIXEL = 9;
    private static final int STYLE_TERRACE = 10;
    private static final int STYLE_BOUNCE = 11;
    private static final int STYLE_ZIGZAG = 12;
    private static final int STYLE_SPIRAL = 13;
    private static final int STYLE_MARBLE = 14;
    private static final int STYLE_CELLS = 15;
    private static final int STYLE_RINGS = 16;
    private static final int STYLE_BRICKS = 17;
    private static final int STYLE_CHECKER = 18;
    private static final int STYLE_SCATTER = 19;
    // Surface patterns for walls and floors, from here on
    private static final int STYLE_PATTERN_START = 20;
    private static final int STYLE_HERRINGBONE = 20;
    private static final int STYLE_CHEVRON = 21;
    private static final int STYLE_DIAGONAL = 22;
    private static final int STYLE_HEXAGONS = 23;
    private static final int STYLE_ARGYLE = 24;
    private static final int STYLE_TILES = 25;
    private static final int STYLE_MOSAIC = 26;
    private static final int STYLE_CRACKS = 27;
    private static final int STYLE_WOOD = 28;
    private static final int STYLE_PLASMA = 29;
    private static final int STYLE_SUNBURST = 30;
    private static final int STYLE_SQUARES = 31;
    private static final int STYLE_DOTS = 32;
    private static final int STYLE_WEAVE = 33;
    private static final int STYLE_SCALES = 34;
    private static final int STYLE_TRIANGLES = 35;
    private static final int STYLE_DISSOLVE = 36;
    private static final int STYLE_STONEWALL = 37;
    private static final int STYLE_RIPPLE = 38;
    private static final int STYLE_STRIPES = 39;
    private static final int STYLE_RADIAL = 40;
    private static final int STYLE_DIAMOND_FADE = 41;
    private static final int STYLE_CONIC = 42;
    private static final int STYLE_LATTICE = 43;
    private static final int STYLE_PLAID = 44;
    private static final int STYLE_TERRAZZO = 45;
    private static final int STYLE_CAMOUFLAGE = 46;
    private static final int STYLE_ZEBRA = 47;
    private static final int STYLE_LEOPARD = 48;
    private static final int STYLE_MAZE = 49;
    private static final int STYLE_CIRCUIT = 50;
    private static final int STYLE_PARQUET = 51;
    private static final int STYLE_SCALLOPS = 52;
    private static final int STYLE_STARFIELD = 53;
    private static final int STYLE_DRIPS = 54;
    private static final int STYLE_SWIRL = 55;
    private static final int STYLE_MOIRE = 56;
    private static final int STYLE_PINWHEEL = 57;
    private static final int STYLE_CROSSHATCH = 58;
    private static final int STYLE_GEMS = 59;
    private static final String[] STYLE_KEYS = {"linear", "smooth", "ease_in", "ease_out", "steps", "mirror", "wave", "repeat", "noise", "pixel",
        "terrace", "bounce", "zigzag", "spiral", "marble", "cells", "rings", "bricks", "checker", "scatter",
        "herringbone", "chevron", "diagonal", "hexagons", "argyle", "tiles", "mosaic", "cracks", "wood", "plasma",
        "sunburst", "squares", "dots", "weave", "scales", "triangles", "dissolve", "stonewall", "ripple", "stripes",
        "radial", "diamond_fade", "conic", "lattice", "plaid", "terrazzo", "camouflage", "zebra", "leopard", "maze",
        "circuit", "parquet", "scallops", "starfield", "drips", "swirl", "moire", "pinwheel", "crosshatch", "gems"};

    /** Picker category of every style, in the order of STYLE_KEYS. */
    private static final String[] STYLE_CATEGORIES = categories();

    private static String[] categories() {
        java.util.Set<String> smooth = java.util.Set.of("linear", "smooth", "ease_in", "ease_out", "mirror", "bounce", "radial", "diamond_fade", "conic");
        java.util.Set<String> bands = java.util.Set.of("steps", "wave", "repeat", "terrace", "zigzag", "spiral", "rings", "stripes", "ripple",
            "moire", "swirl", "pinwheel", "sunburst", "squares");
        java.util.Set<String> organic = java.util.Set.of("noise", "marble", "cells", "scatter", "wood", "plasma", "dissolve", "cracks",
            "camouflage", "zebra", "leopard", "terrazzo", "drips", "mosaic");
        String[] result = new String[STYLE_KEYS.length];
        for (int i = 0; i < STYLE_KEYS.length; i++) {
            String key = STYLE_KEYS[i];
            result[i] = smooth.contains(key) ? "smooth" : bands.contains(key) ? "bands" : organic.contains(key) ? "organic" : "patterns";
        }
        return result;
    }

    // Middle and reach of the selection, for the spiral and ring styles
    private double styleCenterX;
    private double styleCenterZ;
    private double styleRadius = 1;
    private double styleCenterY;
    // Which axis looks out of the wall or floor: 0 x, 1 y, 2 z (the thinnest side of the selection)
    private int planeNormal = 1;
    /** Half the size of the surface and its top edge, for the radial styles and the drips. */
    private double planeRadius = 1;
    private double planeMaxB;
    private static final int[][] BAYER = {{0, 8, 2, 10}, {12, 4, 14, 6}, {3, 11, 1, 9}, {15, 7, 13, 5}};

    private static final int STEPS = 256;
    // Many candidates, because the filters can drop a lot of them
    private static final int CANDIDATES = 64;

    private static final int MAX_BLOCKS = 8;

    /** The blocks of the gradient in order, at least two. */
    private final List<BlockState> blocks = new ArrayList<>(List.of(Blocks.WHITE_CONCRETE.defaultBlockState(),
        Blocks.BLACK_CONCRETE.defaultBlockState()));
    private final List<SelectBlockWidget> blockWidgets = new ArrayList<>();
    private static final String[] SOURCE_KEYS = {"blocks", "hex", "pattern"};
    private static final int SOURCE_HEX = 1;
    /** Fixed blocks in a floor pattern, no colour transition. */
    private static final int SOURCE_PATTERN = 2;
    private final FloorPatternFill floorPattern = new FloorPatternFill();
    private final int[] source = {0};
    /** The colours of the hex mode as RGB from 0 to 1, at least two. */
    private final List<float[]> colours = new ArrayList<>(List.of(new float[] {1f, 0.35f, 0.1f}, new float[] {0.25f, 0.1f, 0.6f}));
    private final int[] direction = {DIRECTION_UP};
    private final int[] style = {STYLE_LINEAR};
    private final int[] repeats = {4};
    private boolean reverse = false;
    private final float[] dither = {0.25f};
    private final float[] patternMix = {0.3f};
    private boolean onlyExisting = true;
    private boolean fullBlocksOnly = true;

    private SelectionBuffer lastSelection = null;
    /** Points of the curve the gradient follows, in the curve direction. */
    private final java.util.List<PathEditTool.Point> curvePoints = new java.util.ArrayList<>();
    private CurveIndex curveIndex = null;
    private int lastFilterVersion = -1;
    private boolean dirty = true;
    private boolean tooLarge = false;
    private long lastVolume = 0;

    @Override
    protected String id() {
        return "gradient_fill";
    }

    @Override
    public String name() {
        return t("tool.gradient_fill");
    }

    @Override
    public char iconChar() {
        return AddonIcons.GRADIENT;
    }

    @Override
    public void reset() {
        super.reset();
        this.lastSelection = null;
        this.dirty = true;
    }

    @Override
    public UserAction.ActionResult callAction(UserAction action, Object data) {
        if (this.direction[0] == DIRECTION_CURVE) {
            if (action == UserAction.RIGHT_MOUSE) {
                com.moulberry.axiom.RayCaster.RaycastResult hit = raycast();
                if (hit != null) {
                    this.curvePoints.add(new PathEditTool.Point(hit.blockPos(), hit.direction()));
                    this.dirty = true;
                }
                return UserAction.ActionResult.USED_STOP;
            }
            if (action == UserAction.DELETE && !this.curvePoints.isEmpty()) {
                this.curvePoints.removeLast();
                this.dirty = true;
                return UserAction.ActionResult.USED_STOP;
            }
            if (action == UserAction.ESCAPE && !this.curvePoints.isEmpty()) {
                this.curvePoints.clear();
                this.dirty = true;
                return UserAction.ActionResult.USED_STOP;
            }
        }
        if (action == UserAction.ENTER && !this.preview.isEmpty()) {
            this.apply();
            return UserAction.ActionResult.USED_STOP;
        }
        return UserAction.ActionResult.NOT_HANDLED;
    }

    @Override
    public String listenForEnter() {
        return this.preview.isEmpty() ? null : t("gradient.apply");
    }

    private void apply() {
        this.commitPreview("history.gradient");
        this.dirty = true;
    }

    @Override
    public void render(AxiomWorldRenderContext rc) {
        SelectionBuffer selection = Selection.getSelectionBuffer();
        if (selection != this.lastSelection || BlockFilter.version() != this.lastFilterVersion) {
            this.lastSelection = selection;
            this.lastFilterVersion = BlockFilter.version();
            this.dirty = true;
        }
        if (this.dirty) {
            this.dirty = false;
            this.preview.clear();
            this.compute(selection);
        }
        if (this.direction[0] == DIRECTION_CURVE) {
            for (PathEditTool.Point point : this.curvePoints) {
                Tool.renderRaycastOverlay(rc, point.pos());
            }
            com.moulberry.axiom.RayCaster.RaycastResult hit = raycast();
            if (hit != null) {
                Tool.renderRaycastOverlay(rc, hit.blockPos());
            }
        }
        this.renderPreview(rc);
    }

    private void compute(SelectionBuffer selection) {
        this.tooLarge = false;
        if (selection == null || selection.isEmpty()) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        int stops = this.blocks.size();
        Vec3[] labs = new Vec3[stops];
        for (int i = 0; i < stops; i++) {
            labs[i] = BlockColourMap.getLab(this.blocks.get(i).getBlock());
        }
        if (level == null || stops < 2) {
            return;
        }
        boolean hex = this.source[0] == SOURCE_HEX;
        if (hex) {
            stops = this.colours.size();
            labs = new Vec3[stops];
            double[] out = new double[3];
            for (int i = 0; i < stops; i++) {
                float[] c = this.colours.get(i);
                // Axiom computes the block colours the same way, from 0 to 255 values
                OkLabColourUtils.rgb2lab(c[0] * 255f, c[1] * 255f, c[2] * 255f, out);
                labs[i] = new Vec3(out[0], out[1], out[2]);
            }
        }
        BlockPos min = selection.min();
        BlockPos max = selection.max();
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        this.lastVolume = volume;
        if (volume > ToolLimits.maxVolume()) {
            this.tooLarge = true;
            return;
        }
        if (this.source[0] == SOURCE_PATTERN) {
            this.floorPattern.fill(this.preview, selection, level, min, max, this.onlyExisting);
            return;
        }

        // Blocks along the gradient, looked up once per step
        int flags = BlockColourMap.FLAG_SOLID | BlockColourMap.FLAG_OPAQUE | BlockColourMap.FLAG_FULL_CUBE
            | BlockColourMap.FLAG_NO_ORES | BlockColourMap.FLAG_NO_GLAZED_TERRACOTTA | BlockColourMap.FLAG_NO_TILE_ENTITIES;
        BlockState[] ramp = new BlockState[STEPS];
        // The chosen blocks sit at evenly spaced steps, the steps between them blend their two neighbours
        int[] stopStep = new int[stops];
        for (int k = 0; k < stops; k++) {
            stopStep[k] = (int) Math.round(k * (STEPS - 1) / (double) (stops - 1));
            if (!hex) {
                ramp[stopStep[k]] = this.blocks.get(k);
            }
        }
        BlockState fallback = Blocks.STONE.defaultBlockState();
        for (int k = 0; k < stops - 1; k++) {
            BlockState from = hex ? fallback : this.blocks.get(k);
            BlockState to = hex ? fallback : this.blocks.get(k + 1);
            Vec3 labA = labs[k];
            Vec3 labB = labs[k + 1];
            // In the hex mode the colours themselves are matched too, so the steps of the stops are included
            for (int i = stopStep[k] + (hex ? 0 : 1); i < stopStep[k + 1] + (hex && k == stops - 2 ? 1 : 0); i++) {
                double t = (i - stopStep[k]) / (double) (stopStep[k + 1] - stopStep[k]);
                BlockState nearest = null;
                if (labA != null && labB != null) {
                    // Several candidates, so blacklisted and custom blocks can be skipped
                    nearest = BlockFilter.firstAllowed(BlockColourMap.getNearestLabN(
                        labA.x + (labB.x - labA.x) * t, labA.y + (labB.y - labA.y) * t, labA.z + (labB.z - labA.z) * t,
                        CANDIDATES, flags), this.fullBlocksOnly);
                }
                ramp[i] = nearest != null ? nearest : hex && i > 0 && ramp[i - 1] != null ? ramp[i - 1] : (t < 0.5 ? from : to);
            }
        }

        BlockPos center = selection.center();
        this.styleCenterX = (min.getX() + max.getX()) / 2.0;
        this.styleCenterZ = (min.getZ() + max.getZ()) / 2.0;
        this.styleRadius = Math.max(1, 0.5 * Math.max(max.getX() - min.getX(), max.getZ() - min.getZ()));
        this.styleCenterY = (min.getY() + max.getY()) / 2.0;
        int extentX = max.getX() - min.getX();
        int extentY = max.getY() - min.getY();
        int extentZ = max.getZ() - min.getZ();
        this.planeNormal = extentY <= extentX && extentY <= extentZ ? 1 : extentX <= extentZ ? 0 : 2;
        this.planeRadius = Math.max(1, 0.5 * (this.planeNormal == 1 ? Math.max(extentX, extentZ)
            : this.planeNormal == 0 ? Math.max(extentZ, extentY) : Math.max(extentX, extentY)));
        this.planeMaxB = this.planeNormal == 1 ? max.getZ() : max.getY();
        double maxRadius = 0.5 * Math.sqrt(sq(max.getX() - min.getX()) + sq(max.getY() - min.getY()) + sq(max.getZ() - min.getZ()));
        this.curveIndex = null;
        if (this.direction[0] == DIRECTION_CURVE) {
            if (this.curvePoints.size() < 2) {
                return;
            }
            this.curveIndex = new CurveIndex(PathEditTool.curve(this.curvePoints, 0.5));
        }
        Random random = new Random(1234);
        float ditherAmount = this.dither[0];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    if (!selection.contains(x, y, z)) {
                        continue;
                    }
                    if (this.onlyExisting && level.getBlockState(pos.set(x, y, z)).isAir()) {
                        continue;
                    }
                    double t = switch (this.direction[0]) {
                        case DIRECTION_X -> fraction(x, min.getX(), max.getX());
                        case DIRECTION_Z -> fraction(z, min.getZ(), max.getZ());
                        case DIRECTION_CURVE -> this.curveIndex.position(x + 0.5, y + 0.5, z + 0.5);
                        case DIRECTION_RADIAL -> maxRadius <= 0 ? 0 : Math.sqrt(sq(x - center.getX()) + sq(y - center.getY()) + sq(z - center.getZ())) / maxRadius;
                        default -> fraction(y, min.getY(), max.getY());
                    };
                    if (this.reverse) {
                        t = 1 - t;
                    }
                    t = this.applyStyle(Math.clamp(t, 0, 1), x, y, z);
                    // Pixel style dithers itself with a fixed pattern
                    if (this.style[0] != STYLE_PIXEL) {
                        t += (random.nextDouble() - 0.5) * ditherAmount;
                    }
                    int index = (int) Math.round(Math.clamp(t, 0, 1) * (STEPS - 1));
                    this.preview.addBlock(x, y, z, ramp[index]);
                }
            }
        }
    }

    /** Reshapes the 0..1 position along the gradient according to the chosen style. */
    private double applyStyle(double t, int x, int y, int z) {
        int n = Math.max(2, this.repeats[0]);
        return switch (this.style[0]) {
            case STYLE_SMOOTH -> t * t * (3 - 2 * t);
            case STYLE_EASE_IN -> t * t;
            case STYLE_EASE_OUT -> 1 - (1 - t) * (1 - t);
            case STYLE_STEPS -> Math.min(Math.floor(t * n), n - 1) / (n - 1);
            case STYLE_MIRROR -> 1 - Math.abs(2 * t - 1);
            case STYLE_WAVE -> 0.5 - 0.5 * Math.cos(2 * Math.PI * (n / 2.0) * t);
            case STYLE_REPEAT -> t >= 1 ? 1 : (t * n) % 1.0;
            case STYLE_NOISE -> t + (valueNoise(x / 6.0, y / 6.0, z / 6.0) * 0.7
                + valueNoise(x / 2.5 + 100, y / 2.5, z / 2.5) * 0.3 - 0.5) * 0.6;
            case STYLE_PIXEL -> {
                double scaled = t * (n - 1);
                double base = Math.floor(scaled);
                double threshold = (BAYER[Math.floorMod(x + y, 4)][Math.floorMod(z - y, 4)] + 0.5) / 16.0;
                yield Math.min(base + (scaled - base > threshold ? 1 : 0), n - 1) / (n - 1);
            }
            case STYLE_TERRACE -> {
                // Flat terraces with a short soft step between them
                double scaled = t * n;
                double level = Math.min(Math.floor(scaled), n - 1);
                double edge = Math.clamp((scaled - level - 0.75) / 0.25, 0, 1);
                yield Math.min(1, (level + edge * edge * (3 - 2 * edge)) / n);
            }
            case STYLE_BOUNCE -> bounce(t);
            case STYLE_ZIGZAG -> {
                double p = (t * n) % 2.0;
                yield p <= 1 ? p : 2 - p;
            }
            case STYLE_SPIRAL -> {
                double angle = Math.atan2(z - this.styleCenterZ, x - this.styleCenterX) / (2 * Math.PI) + 0.5;
                yield (angle + t * n / 2.0) % 1.0;
            }
            case STYLE_MARBLE -> {
                double turbulence = valueNoise(x / 5.0, y / 5.0, z / 5.0) + valueNoise(x / 2.0 + 50, y / 2.0, z / 2.0) * 0.5;
                yield 0.5 + 0.5 * Math.sin((t * n + turbulence * 3) * Math.PI);
            }
            case STYLE_CELLS -> t + (cellRandom(Math.floorDiv(x, 4), Math.floorDiv(y, 4), Math.floorDiv(z, 4)) - 0.5) * 0.45;
            case STYLE_RINGS -> {
                double r = Math.sqrt(sq(x - this.styleCenterX) + sq(z - this.styleCenterZ)) / this.styleRadius;
                double rings = 0.5 + 0.5 * Math.sin((r * n + valueNoise(x / 4.0, y / 8.0, z / 4.0) * 0.6) * Math.PI * 2);
                yield t * 0.5 + rings * 0.5;
            }
            case STYLE_BRICKS -> {
                int row = Math.floorDiv(y, 2);
                int brick = Math.floorDiv(x + z + (row % 2 == 0 ? 0 : 2), 4);
                yield t + (cellRandom(brick, row, 7) - 0.5) * 0.35;
            }
            case STYLE_CHECKER -> t + ((Math.floorDiv(x, 2) + Math.floorDiv(y, 2) + Math.floorDiv(z, 2)) % 2 == 0 ? 0.12 : -0.12);
            case STYLE_SCATTER -> cellRandom(x, y, z + 13) < 0.3 ? cellRandom(x + 5, y, z) : t;
            default -> this.style[0] >= STYLE_PATTERN_START ? this.surfacePattern(t, x, y, z) : t;
        };
    }

    /**
     * Patterns drawn on the surface of the selection: a and b are the two coordinates along the wall or floor.
     * The pattern value is mixed with the gradient, so the two blocks still fade across the surface.
     */
    private double surfacePattern(double t, int x, int y, int z) {
        int a = this.planeNormal == 0 ? z : x;
        int b = this.planeNormal == 1 ? z : y;
        int c = this.planeNormal == 0 ? x : this.planeNormal == 1 ? y : z;
        double ca = this.planeNormal == 0 ? this.styleCenterZ : this.styleCenterX;
        double cb = this.planeNormal == 1 ? this.styleCenterZ : this.styleCenterY;
        int s = Math.max(2, this.repeats[0]);
        double p = switch (this.style[0]) {
            case STYLE_HERRINGBONE -> {
                // Planks of 2s x s, every second column turned
                int k = Math.max(1, s / 2);
                int column = Math.floorDiv(a, k);
                boolean upright = Math.floorMod(column, 2) == 0;
                int row = upright ? Math.floorDiv(b + column * k, 2 * k) : Math.floorDiv(b + column * k + k, k);
                double tone = cellRandom(column, row, upright ? 3 : 4);
                yield 0.2 + tone * 0.6 + (upright ? 0.15 : -0.15);
            }
            case STYLE_CHEVRON -> Math.floorMod(b + Math.abs(Math.floorMod(a, 2 * s) - s), 2 * s) < s ? 1 : 0;
            case STYLE_DIAGONAL -> Math.floorMod(a + b, 2 * s) < s ? 1 : 0;
            case STYLE_HEXAGONS -> {
                double size = s * 0.6;
                double q = (a * Math.sqrt(3) / 3 - b / 3.0) / size;
                double r = b * 2 / 3.0 / size;
                double[] hex = hexRound(q, r);
                double dq = q - hex[0];
                double dr = r - hex[1];
                double dist = Math.max(Math.abs(dq), Math.max(Math.abs(dr), Math.abs(dq + dr)));
                yield dist > 0.42 ? 0 : 0.3 + 0.7 * cellRandom((int) hex[0], (int) hex[1], 11);
            }
            case STYLE_ARGYLE -> {
                int d = Math.abs(Math.floorMod(a, 2 * s) - s) + Math.abs(Math.floorMod(b, 2 * s) - s);
                boolean line = Math.floorMod(a + b, s) == 0 || Math.floorMod(a - b, s) == 0;
                yield line ? 0.5 : d < s ? 1 : 0;
            }
            case STYLE_TILES -> Math.floorMod(a, s) == 0 || Math.floorMod(b, s) == 0 ? 0
                : 0.35 + 0.65 * cellRandom(Math.floorDiv(a, s), Math.floorDiv(b, s), 21);
            case STYLE_MOSAIC -> {
                double[] v = this.voronoi(a, b, s);
                yield v[1] - v[0] < 0.7 ? 0 : 0.25 + 0.75 * cellRandom((int) v[3], (int) v[4], 31);
            }
            case STYLE_CRACKS -> {
                double[] v = this.voronoi(a, b, s);
                yield v[1] - v[0] < 0.9 ? -1 : t;
            }
            case STYLE_WOOD -> {
                double grain = a / (double) s + valueNoise(a / 9.0, b / 40.0, c / 9.0) * 2.5 + valueNoise(a / 3.0, b / 12.0, c) * 0.4;
                double f = grain - Math.floor(grain);
                yield f < 0.18 ? 0 : 0.45 + f * 0.5;
            }
            case STYLE_PLASMA -> (Math.sin(a / (double) s) + Math.sin(b / (s * 1.3)) + Math.sin((a + b) / (s * 1.7))
                + Math.sin(Math.hypot(a - ca, b - cb) / s)) / 8 + 0.5;
            case STYLE_SUNBURST -> {
                double angle = Math.atan2(b - cb, a - ca) / (2 * Math.PI) + 0.5;
                yield Math.floorMod((int) Math.floor(angle * s * 2), 2);
            }
            case STYLE_SQUARES -> {
                int m = (int) Math.max(Math.abs(a - ca), Math.abs(b - cb));
                yield Math.floorMod(Math.floorDiv(m, Math.max(1, s / 2)), 2);
            }
            case STYLE_DOTS -> {
                int row = Math.floorDiv(b, s);
                int shift = Math.floorMod(row, 2) == 0 ? 0 : s / 2;
                double fa = Math.floorMod(a + shift, s) - (s - 1) / 2.0;
                double fb = Math.floorMod(b, s) - (s - 1) / 2.0;
                yield fa * fa + fb * fb <= s * s * 0.1 ? 1 : 0;
            }
            case STYLE_WEAVE -> {
                int cellA = Math.floorDiv(a, s);
                int cellB = Math.floorDiv(b, s);
                boolean upright = Math.floorMod(cellA + cellB, 2) == 0;
                int strand = upright ? Math.floorMod(a, s) : Math.floorMod(b, s);
                yield (upright ? 0.75 : 0.25) + (strand == 0 ? -0.25 : 0);
            }
            case STYLE_SCALES -> {
                // Fish scales: every row overlaps the one above, a point shows the top most scale covering it
                double radius = s / 2.0;
                int h = Math.max(1, s / 2);
                int top = Math.floorDiv(b, h) + 2;
                double value = 0.15;
                for (int row = top; row >= top - 4; row--) {
                    double shift = Math.floorMod(row, 2) == 0 ? 0 : radius;
                    double centreA = Math.floor((a - shift) / s) * s + shift + radius;
                    double db = row * (double) h - b;
                    if (db < 0) {
                        continue;
                    }
                    double d = Math.hypot(a + 0.5 - centreA, db) / radius;
                    if (d <= 1) {
                        value = d > 0.82 ? 0 : 1 - d * 0.6;
                        break;
                    }
                }
                yield value;
            }
            case STYLE_TRIANGLES -> {
                int cellA = Math.floorDiv(a, s);
                int cellB = Math.floorDiv(b, s);
                boolean upper = Math.floorMod(a, s) + Math.floorMod(b, s) >= s;
                yield (Math.floorMod(cellA + cellB, 2) == 0) ^ upper ? 1 : 0.2 + 0.3 * cellRandom(cellA, cellB, upper ? 1 : 2);
            }
            case STYLE_DISSOLVE -> {
                // Hard edged blend: noise against the gradient position
                double n = valueNoise(a / (double) s, b / (double) s, c / (double) s) * 0.7 + valueNoise(a / (s * 0.35), b / (s * 0.35), c) * 0.3;
                yield n < t ? 1 : 0;
            }
            case STYLE_STONEWALL -> {
                int rowHeight = Math.max(2, s / 2 + 1);
                int row = Math.floorDiv(b, rowHeight);
                int offset = (int) (cellRandom(row, 0, 41) * s * 2);
                int length = Math.max(2, s + (int) (cellRandom(row, 1, 42) * s));
                boolean mortar = Math.floorMod(b, rowHeight) == 0 || Math.floorMod(a + offset, length) == 0;
                yield mortar ? 0 : 0.3 + 0.7 * cellRandom(Math.floorDiv(a + offset, length), row, 43);
            }
            case STYLE_RIPPLE -> 0.5 + 0.5 * Math.sin(Math.hypot(a - ca, b - cb) / s * Math.PI * 2);
            case STYLE_STRIPES -> Math.floorMod(Math.floorDiv(a, s), 2);
            case STYLE_RADIAL -> Math.min(1, Math.hypot(a - ca, b - cb) / this.planeRadius);
            case STYLE_DIAMOND_FADE -> Math.min(1, (Math.abs(a - ca) + Math.abs(b - cb)) / (this.planeRadius * 1.4));
            case STYLE_CONIC -> Math.atan2(b - cb, a - ca) / (2 * Math.PI) + 0.5;
            case STYLE_LATTICE -> Math.floorMod(a + b, s) == 0 || Math.floorMod(a - b, s) == 0 ? 1 : 0;
            case STYLE_PLAID -> {
                if (Math.floorMod(a, 2 * s) == s || Math.floorMod(b, 2 * s) == s) {
                    yield 1;
                }
                double va = Math.floorMod(a, 2 * s) < s * 0.6 ? 1 : 0;
                double vb = Math.floorMod(b, 2 * s) < s * 0.6 ? 1 : 0;
                yield (va + vb) * 0.4;
            }
            case STYLE_TERRAZZO -> {
                double[] v = this.voronoi(a, b, Math.max(2, s / 2));
                double size = cellRandom((int) v[3], (int) v[4], 61);
                yield v[0] < Math.max(0.8, s * 0.22) * (0.6 + size * 0.6) ? cellRandom((int) v[3], (int) v[4], 62) : 0.1;
            }
            case STYLE_CAMOUFLAGE -> {
                double n = valueNoise(a / (s * 1.5), b / (s * 1.5), c * 0.1) * 0.75 + valueNoise(a / (s * 0.5), b / (s * 0.5), c * 0.1 + 50) * 0.25;
                yield Math.min(3, Math.floor(n * 4)) / 3.0;
            }
            case STYLE_ZEBRA -> Math.sin((a + valueNoise(a / (s * 2.0), b / (s * 2.0), c * 0.1) * s * 3) / s * Math.PI) > 0 ? 1 : 0;
            case STYLE_LEOPARD -> {
                double[] v = this.voronoi(a, b, s);
                if (cellRandom((int) v[3], (int) v[4], 63) < 0.2) {
                    yield 1;
                }
                double d = v[0] / s;
                yield d < 0.2 ? 0.55 : d < 0.36 ? 0 : 1;
            }
            case STYLE_MAZE -> {
                int la = Math.floorMod(a, s);
                int lb = Math.floorMod(b, s);
                boolean westWall = cellRandom(Math.floorDiv(a, s), Math.floorDiv(b, s), 64) < 0.5;
                yield la == 0 && lb == 0 || la == 0 && westWall || lb == 0 && !westWall ? 1 : 0;
            }
            case STYLE_CIRCUIT -> {
                int cellA = Math.floorDiv(a, s);
                int cellB = Math.floorDiv(b, s);
                int la = Math.floorMod(a, s);
                int lb = Math.floorMod(b, s);
                boolean across = cellRandom(cellA, cellB, 65) < 0.55;
                boolean down = cellRandom(cellA, cellB, 66) < 0.55;
                boolean pad = across && down && Math.abs(la - s / 2) <= 1 && Math.abs(lb - s / 2) <= 1;
                yield pad ? 1 : across && lb == s / 2 || down && la == s / 2 ? 0.7 : 0;
            }
            case STYLE_PARQUET -> {
                int cellA = Math.floorDiv(a, s);
                int cellB = Math.floorDiv(b, s);
                boolean turned = Math.floorMod(cellA + cellB, 2) == 0;
                int plank = Math.max(2, s / 3);
                int across = turned ? Math.floorMod(a, s) : Math.floorMod(b, s);
                yield across % plank == 0 ? 0.15 : 0.45 + 0.45 * cellRandom(cellA, cellB, across / plank);
            }
            case STYLE_SCALLOPS -> {
                double fa = Math.floorMod(a + (Math.floorMod(Math.floorDiv(b, s), 2) == 0 ? 0 : s / 2), s);
                double fb = Math.floorMod(b, s);
                yield Math.abs(Math.hypot(fa - s / 2.0, fb) - s / 2.0) < 0.8 ? 1 : 0;
            }
            case STYLE_STARFIELD -> {
                double r = cellRandom(a, b, c + 67);
                yield r < 0.035 ? 1 : r < 0.06 ? 0.6 : 0;
            }
            case STYLE_DRIPS -> {
                double length = s * 2.5 * (0.2 + cellRandom(a, 0, 71)) + valueNoise(a * 0.3, 0, c) * s;
                yield this.planeMaxB - b < length ? 1 : t * 0.6;
            }
            case STYLE_SWIRL -> {
                double angle = Math.atan2(b - cb, a - ca);
                yield 0.5 + 0.5 * Math.sin(angle * 3 + Math.hypot(a - ca, b - cb) / s * 2);
            }
            case STYLE_MOIRE -> {
                double r1 = Math.hypot(a - ca - s * 2, b - cb);
                double r2 = Math.hypot(a - ca + s * 2, b - cb);
                yield (Math.sin(r1 / s * Math.PI * 2) + Math.sin(r2 / s * Math.PI * 2) + 2) / 4;
            }
            case STYLE_PINWHEEL -> {
                double angle = Math.atan2(b - cb, a - ca) / (2 * Math.PI) + 0.5;
                yield Math.floorMod((int) Math.floor(angle * 8 + Math.hypot(a - ca, b - cb) / s), 2);
            }
            case STYLE_CROSSHATCH -> Math.floorMod(a + b, s) == 0 && t > 0.2 || Math.floorMod(a - b, s) == 0 && t > 0.45
                || Math.floorMod(a, s) == 0 && t > 0.7 || t > 0.92 ? 1 : 0;
            case STYLE_GEMS -> {
                int u = a + b;
                int v = a - b;
                int lu = Math.floorMod(u, 2 * s);
                int lv = Math.floorMod(v, 2 * s);
                if (lu == 0 || lv == 0) {
                    yield 0;
                }
                double[] shade = {0.95, 0.65, 0.45, 0.8};
                yield shade[(lu < s ? 1 : 0) + (lv < s ? 2 : 0)] - 0.2 * cellRandom(Math.floorDiv(u, 2 * s), Math.floorDiv(v, 2 * s), 68);
            }
            default -> t;
        };
        if (p < 0) {
            return 0;
        }
        if (isPure(this.style[0])) {
            return p;
        }
        double mix = this.patternMix[0];
        return p * (1 - mix) + t * mix;
    }

    /** Styles that already contain the gradient (or are one), so the gradient is not mixed in again. */
    private static boolean isPure(int style) {
        return style == STYLE_CRACKS || style == STYLE_DISSOLVE || style == STYLE_RADIAL || style == STYLE_DIAMOND_FADE
            || style == STYLE_CONIC || style == STYLE_DRIPS || style == STYLE_CROSSHATCH;
    }

    /** Value of a style for the picker preview: a 0..1 gradient along a, the surface is a floor of size x size. */
    private double previewValue(int style, int px, int pz, int size) {
        int oldStyle = this.style[0];
        int oldRepeats = this.repeats[0];
        float oldMix = this.patternMix[0];
        double oldCx = this.styleCenterX;
        double oldCz = this.styleCenterZ;
        double oldRadius = this.styleRadius;
        int oldNormal = this.planeNormal;
        double oldPlaneRadius = this.planeRadius;
        double oldMaxB = this.planeMaxB;
        this.style[0] = style;
        this.repeats[0] = 4;
        this.patternMix[0] = 0.3f;
        this.styleCenterX = size / 2.0;
        this.styleCenterZ = size / 2.0;
        this.styleRadius = size / 2.0;
        this.planeNormal = 1;
        this.planeRadius = size / 2.0;
        this.planeMaxB = size - 1;
        double value;
        try {
            value = this.applyStyle(px / (double) (size - 1), px, 0, pz);
        } finally {
            this.style[0] = oldStyle;
            this.repeats[0] = oldRepeats;
            this.patternMix[0] = oldMix;
            this.styleCenterX = oldCx;
            this.styleCenterZ = oldCz;
            this.styleRadius = oldRadius;
            this.planeNormal = oldNormal;
            this.planeRadius = oldPlaneRadius;
            this.planeMaxB = oldMaxB;
        }
        return Math.clamp(value, 0, 1);
    }

    private static double[] hexRound(double q, double r) {
        double sx = q;
        double sz = r;
        double sy = -sx - sz;
        double rx = Math.round(sx);
        double ry = Math.round(sy);
        double rz = Math.round(sz);
        double dx = Math.abs(rx - sx);
        double dy = Math.abs(ry - sy);
        double dz = Math.abs(rz - sz);
        if (dx > dy && dx > dz) {
            rx = -ry - rz;
        } else if (dy <= dz) {
            rz = -rx - ry;
        }
        return new double[] {rx, rz};
    }

    /** Distances to the nearest and second nearest jittered point, and the nearest cell (0, cellA, cellB at 2..4). */
    private double[] voronoi(int a, int b, int s) {
        int ca = Math.floorDiv(a, s);
        int cb = Math.floorDiv(b, s);
        double first = Double.MAX_VALUE;
        double second = Double.MAX_VALUE;
        int bestA = 0;
        int bestB = 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int na = ca + i;
                int nb = cb + j;
                double pa = (na + cellRandom(na, nb, 51)) * s;
                double pb = (nb + cellRandom(na, nb, 52)) * s;
                double d = Math.hypot(a - pa, b - pb);
                if (d < first) {
                    second = first;
                    first = d;
                    bestA = na;
                    bestB = nb;
                } else if (d < second) {
                    second = d;
                }
            }
        }
        return new double[] {first, second, 1, bestA, bestB};
    }

    private static double bounce(double t) {
        double n = 7.5625;
        double d = 2.75;
        if (t < 1 / d) {
            return n * t * t;
        } else if (t < 2 / d) {
            t -= 1.5 / d;
            return n * t * t + 0.75;
        } else if (t < 2.5 / d) {
            t -= 2.25 / d;
            return n * t * t + 0.9375;
        }
        t -= 2.625 / d;
        return n * t * t + 0.984375;
    }

    private static double cellRandom(int x, int y, int z) {
        long h = x * 73856093L ^ y * 19349663L ^ z * 83492791L;
        h ^= h >>> 29;
        h *= 0x5bd1e9955bd1e995L;
        h ^= h >>> 32;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }

    /** Smooth 3D value noise in 0..1, deterministic so the preview does not flicker. */
    private static double valueNoise(double x, double y, double z) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        double fx = smooth(x - x0), fy = smooth(y - y0), fz = smooth(z - z0);
        double result = 0;
        for (int dx = 0; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = 0; dz <= 1; dz++) {
                    double weight = (dx == 0 ? 1 - fx : fx) * (dy == 0 ? 1 - fy : fy) * (dz == 0 ? 1 - fz : fz);
                    result += weight * hash(x0 + dx, y0 + dy, z0 + dz);
                }
            }
        }
        return result;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double hash(int x, int y, int z) {
        long h = x * 73856093L ^ y * 19349663L ^ z * 83492791L;
        h = (h ^ (h >>> 13)) * 0x5bd1e995L;
        h ^= h >>> 15;
        return (h & 0xFFFF) / 65535.0;
    }

    private boolean styleUsesRepeats() {
        int s = this.style[0];
        return s == STYLE_STEPS || s == STYLE_WAVE || s == STYLE_REPEAT || s == STYLE_PIXEL || s == STYLE_TERRACE
            || s == STYLE_ZIGZAG || s == STYLE_SPIRAL || s == STYLE_MARBLE || s == STYLE_RINGS || s >= STYLE_PATTERN_START;
    }

    private static double fraction(int value, int min, int max) {
        return max == min ? 0 : (value - min) / (double) (max - min);
    }

    private static double sq(double value) {
        return value * value;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());

        if (TreeTool.combo("gradient.source", this.source, SOURCE_KEYS, "gradient.source.")) {
            this.dirty = true;
        }
        if (this.source[0] == SOURCE_PATTERN) {
            boolean changed = this.floorPattern.display();
            if (ImGui.checkbox(t("gradient.only_existing"), this.onlyExisting)) {
                this.onlyExisting = !this.onlyExisting;
                changed = true;
            }
            if (changed) {
                this.dirty = true;
            }
            this.footer();
            return;
        }
        if (this.source[0] == SOURCE_HEX) {
            this.displayColours();
        } else {
            this.displayBlocks();
        }

        boolean changed = TreeTool.combo("gradient.direction", this.direction, DIRECTION_KEYS, "gradient.direction.");
        if (this.direction[0] == DIRECTION_CURVE) {
            ImGui.textWrapped(t("gradient.curve_hint"));
            ImGui.text(t("path.points", this.curvePoints.size()));
            if (!this.curvePoints.isEmpty()) {
                if (ImGui.button(t("path.undo_point"))) {
                    this.curvePoints.removeLast();
                    changed = true;
                }
                ImGui.sameLine();
                if (ImGui.button(t("gradient.curve_clear"))) {
                    this.curvePoints.clear();
                    changed = true;
                }
            }
        }
        changed |= GradientStylePicker.draw(this.style, STYLE_KEYS, STYLE_CATEGORIES, this::previewValue,
            this.firstColour(), this.lastColour());
        if (this.styleUsesRepeats()) {
            changed |= ImGui.sliderInt(t(this.style[0] >= STYLE_PATTERN_START ? "gradient.pattern_size"
                : this.style[0] == STYLE_STEPS || this.style[0] == STYLE_PIXEL || this.style[0] == STYLE_TERRACE
                ? "gradient.levels" : "gradient.repeats"), this.repeats, 2, this.style[0] >= STYLE_PATTERN_START ? 32 : 16);
        }
        if (this.style[0] >= STYLE_PATTERN_START && !isPure(this.style[0])) {
            changed |= ImGui.sliderFloat(t("gradient.pattern_mix"), this.patternMix, 0.0f, 1.0f, "%.2f");
        }
        if (this.style[0] >= STYLE_PATTERN_START) {
            ImGui.textWrapped(t("gradient.pattern_hint"));
        }
        if (ImGui.checkbox(t("gradient.reverse"), this.reverse)) {
            this.reverse = !this.reverse;
            changed = true;
        }
        changed |= ImGui.sliderFloat(t("gradient.dither"), this.dither, 0.0f, 1.0f, "%.2f");
        if (ImGui.checkbox(t("gradient.only_existing"), this.onlyExisting)) {
            this.onlyExisting = !this.onlyExisting;
            changed = true;
        }
        if (ImGui.checkbox(t("gradient.full_blocks"), this.fullBlocksOnly)) {
            this.fullBlocksOnly = !this.fullBlocksOnly;
            changed = true;
        }
        changed |= BlockFilter.displayOptions();
        if (changed) {
            this.dirty = true;
        }
        this.footer();
    }

    /** Size warning, or the apply and refresh buttons. */
    private void footer() {
        if (this.tooLarge) {
            if (ToolLimits.tooLargeUi(this.lastVolume)) {
                this.dirty = true;
            }
        } else if (this.lastSelection == null || this.lastSelection.isEmpty()) {
            ImGui.textWrapped(t("gradient.no_selection"));
        } else {
            if (ImGui.button(t("gradient.apply"))) {
                this.apply();
            }
            ImGui.sameLine();
            if (ImGui.button(t("gradient.refresh"))) {
                this.dirty = true;
            }
        }
    }

    private int firstColour() {
        return this.source[0] == SOURCE_HEX ? rgb(this.colours.getFirst()) : this.blocks.getFirst().getBlock().defaultMapColor().col;
    }

    private int lastColour() {
        return this.source[0] == SOURCE_HEX ? rgb(this.colours.getLast()) : this.blocks.getLast().getBlock().defaultMapColor().col;
    }

    private static int rgb(float[] c) {
        return Math.round(c[0] * 255) << 16 | Math.round(c[1] * 255) << 8 | Math.round(c[2] * 255);
    }

    /** The colour list of the hex mode: type a hex code or click the swatch for a colour picker. */
    private void displayColours() {
        ImGui.text(t("gradient.colours"));
        int remove = -1;
        int moveUp = -1;
        for (int i = 0; i < this.colours.size(); i++) {
            ImGui.pushID(4300 + i);
            ImGui.beginDisabled(i == 0);
            if (ImGui.arrowButton("up", 2)) {
                moveUp = i;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            ImGui.beginDisabled(i == this.colours.size() - 1);
            if (ImGui.arrowButton("down", 3)) {
                moveUp = i + 1;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            ImGui.beginDisabled(this.colours.size() <= 2);
            if (ImGui.button("x")) {
                remove = i;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            if (ImGui.colorEdit3((i + 1) + ".##colour", this.colours.get(i), ImGuiColorEditFlags.DisplayHex)) {
                this.dirty = true;
            }
            ImGui.popID();
        }
        if (moveUp > 0) {
            this.colours.add(moveUp - 1, this.colours.remove(moveUp));
            this.dirty = true;
        }
        if (remove >= 0) {
            this.colours.remove(remove);
            this.dirty = true;
        }
        ImGui.beginDisabled(this.colours.size() >= MAX_BLOCKS);
        if (ImGui.button(t("gradient.add_colour"))) {
            this.colours.add(this.colours.getLast().clone());
            this.dirty = true;
        }
        ImGui.endDisabled();
        ImGui.sameLine();
        if (ImGui.button(t("gradient.reverse_blocks"))) {
            java.util.Collections.reverse(this.colours);
            this.dirty = true;
        }
        ImGui.textWrapped(t("gradient.colours_hint"));
    }

    /** The block list: a click on a block opens Axiom's block selection window, arrows move it, x removes it. */
    private void displayBlocks() {
        ImGui.text(t("gradient.blocks"));
        while (this.blockWidgets.size() < this.blocks.size()) {
            this.blockWidgets.add(new SelectBlockWidget(false));
        }
        int remove = -1;
        int moveUp = -1;
        for (int i = 0; i < this.blocks.size(); i++) {
            ImGui.pushID(4100 + i);
            // Buttons first: Axiom draws the block's name to the right of the block button
            ImGui.beginDisabled(i == 0);
            if (ImGui.arrowButton("up", 2)) {
                moveUp = i;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            ImGui.beginDisabled(i == this.blocks.size() - 1);
            if (ImGui.arrowButton("down", 3)) {
                moveUp = i + 1;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            ImGui.beginDisabled(this.blocks.size() <= 2);
            if (ImGui.button("x")) {
                remove = i;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            BlockState old = this.blocks.get(i);
            CustomBlockState picked = ImGuiHelper.blockStateWidget(this.blockWidgets.get(i),
                ServerCustomBlocks.getCustomOrVanillaStateFor(old), (i + 1) + ". ", 4200 + i);
            if (picked != null && picked.getVanillaState() != old) {
                this.blocks.set(i, picked.getVanillaState());
                this.dirty = true;
            }
            ImGui.popID();
        }
        if (moveUp > 0) {
            this.blocks.add(moveUp - 1, this.blocks.remove(moveUp));
            this.dirty = true;
        }
        if (remove >= 0) {
            this.blocks.remove(remove);
            this.blockWidgets.remove(remove);
            this.dirty = true;
        }
        ImGui.beginDisabled(this.blocks.size() >= MAX_BLOCKS);
        if (ImGui.button(t("gradient.add_block"))) {
            this.blocks.add(Tool.getActiveBlock());
            this.dirty = true;
        }
        ImGui.endDisabled();
        ImGui.sameLine();
        if (ImGui.button(t("gradient.reverse_blocks"))) {
            java.util.Collections.reverse(this.blocks);
            this.dirty = true;
        }
        ImGui.textWrapped(t("gradient.blocks_hint"));
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        StringBuilder ids = new StringBuilder();
        for (BlockState state : this.blocks) {
            if (!ids.isEmpty()) {
                ids.append(',');
            }
            ids.append(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        }
        tag.putString("Blocks", ids.toString());
        tag.putInt("Source", this.source[0]);
        StringBuilder hexes = new StringBuilder();
        for (float[] c : this.colours) {
            if (!hexes.isEmpty()) {
                hexes.append(',');
            }
            int rgb = Math.round(c[0] * 255) << 16 | Math.round(c[1] * 255) << 8 | Math.round(c[2] * 255);
            hexes.append(String.format("%06X", rgb));
        }
        tag.putString("Colours", hexes.toString());
        tag.putInt("Direction", this.direction[0]);
        tag.putInt("Style", this.style[0]);
        tag.putInt("Repeats", this.repeats[0]);
        tag.putFloat("PatternMix", this.patternMix[0]);
        tag.putBoolean("Reverse", this.reverse);
        tag.putFloat("Dither", this.dither[0]);
        tag.putBoolean("OnlyExisting", this.onlyExisting);
        tag.putBoolean("FullBlocksOnly", this.fullBlocksOnly);
        this.floorPattern.write(tag);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        List<BlockState> loaded = new ArrayList<>();
        for (String id : tag.getStringOr("Blocks", "").split(",")) {
            Identifier key = Identifier.tryParse(id.trim());
            if (key != null && BuiltInRegistries.BLOCK.containsKey(key) && loaded.size() < MAX_BLOCKS) {
                loaded.add(BuiltInRegistries.BLOCK.getValue(key).defaultBlockState());
            }
        }
        if (loaded.size() >= 2) {
            this.blocks.clear();
            this.blocks.addAll(loaded);
            this.blockWidgets.clear();
        }
        this.source[0] = Math.clamp(tag.getIntOr("Source", 0), 0, SOURCE_KEYS.length - 1);
        this.floorPattern.read(tag);
        List<float[]> loadedColours = new ArrayList<>();
        for (String hexCode : tag.getStringOr("Colours", "").split(",")) {
            try {
                int rgb = Integer.parseInt(hexCode.trim(), 16);
                if (loadedColours.size() < MAX_BLOCKS) {
                    loadedColours.add(new float[] {(rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f});
                }
            } catch (NumberFormatException e) {
                // Skipped
            }
        }
        if (loadedColours.size() >= 2) {
            this.colours.clear();
            this.colours.addAll(loadedColours);
        }
        this.direction[0] = Math.clamp(tag.getIntOr("Direction", DIRECTION_UP), 0, DIRECTION_KEYS.length - 1);
        this.style[0] = Math.clamp(tag.getIntOr("Style", STYLE_LINEAR), 0, STYLE_KEYS.length - 1);
        this.repeats[0] = Math.clamp(tag.getIntOr("Repeats", 4), 2, 32);
        this.patternMix[0] = tag.getFloatOr("PatternMix", 0.3f);
        this.reverse = tag.getBooleanOr("Reverse", false);
        this.dither[0] = tag.getFloatOr("Dither", 0.25f);
        this.onlyExisting = tag.getBooleanOr("OnlyExisting", true);
        this.fullBlocksOnly = tag.getBooleanOr("FullBlocksOnly", true);
        this.dirty = true;
    }

    /**
     * Finds how far along the curve the nearest curve point is, 0 at the first clicked point and 1 at the last.
     * The samples are sorted into cells of 8 blocks; cells that cannot be closer than the best hit so far are
     * skipped, and the search starts from the last block's hit, which is almost always close already.
     */
    private static final class CurveIndex {
        private static final int CELL = 8;
        private final java.util.List<double[]> samples;
        private final double[] along;
        private final double total;
        private final int[][] cellBoxes;
        private final it.unimi.dsi.fastutil.ints.IntArrayList[] cellSamples;
        private int lastBest = 0;

        CurveIndex(java.util.List<double[]> samples) {
            this.samples = samples;
            this.along = Build.arcLengths(samples);
            this.total = Math.max(1e-6, this.along[this.along.length - 1]);
            it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap<it.unimi.dsi.fastutil.ints.IntArrayList> cells =
                new it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap<>();
            for (int i = 0; i < samples.size(); i++) {
                double[] p = samples.get(i);
                long key = BlockPos.asLong(Math.floorDiv((int) Math.floor(p[0]), CELL), Math.floorDiv((int) Math.floor(p[1]), CELL),
                    Math.floorDiv((int) Math.floor(p[2]), CELL));
                it.unimi.dsi.fastutil.ints.IntArrayList list = cells.get(key);
                if (list == null) {
                    list = new it.unimi.dsi.fastutil.ints.IntArrayList();
                    cells.put(key, list);
                }
                list.add(i);
            }
            this.cellBoxes = new int[cells.size()][];
            this.cellSamples = new it.unimi.dsi.fastutil.ints.IntArrayList[cells.size()];
            int n = 0;
            for (it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry<it.unimi.dsi.fastutil.ints.IntArrayList> e : cells.long2ObjectEntrySet()) {
                long key = e.getLongKey();
                this.cellBoxes[n] = new int[] {BlockPos.getX(key) * CELL, BlockPos.getY(key) * CELL, BlockPos.getZ(key) * CELL};
                this.cellSamples[n] = e.getValue();
                n++;
            }
        }

        private static double gap(double v, int min) {
            return v < min ? min - v : v > min + CELL ? v - min - CELL : 0;
        }

        double position(double x, double y, double z) {
            double[] start = this.samples.get(this.lastBest);
            double best = sq(start[0] - x) + sq(start[1] - y) + sq(start[2] - z);
            int bestIndex = this.lastBest;
            for (int c = 0; c < this.cellBoxes.length; c++) {
                int[] box = this.cellBoxes[c];
                double lower = sq(gap(x, box[0])) + sq(gap(y, box[1])) + sq(gap(z, box[2]));
                if (lower >= best) {
                    continue;
                }
                it.unimi.dsi.fastutil.ints.IntArrayList list = this.cellSamples[c];
                for (int k = 0; k < list.size(); k++) {
                    int i = list.getInt(k);
                    double[] p = this.samples.get(i);
                    double d = sq(p[0] - x) + sq(p[1] - y) + sq(p[2] - z);
                    if (d < best) {
                        best = d;
                        bestIndex = i;
                    }
                }
            }
            this.lastBest = bestIndex;
            return this.along[bestIndex] / this.total;
        }
    }

}
