package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.block_maps.BlockColourMap;
import com.moulberry.axiom.clipboard.Selection;
import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.custom_blocks.ServerCustomBlocks;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.tools.Tool;
import imgui.moulberry92.ImGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/**
 * Fills Axiom's selection with a colour gradient from block A to block B. In between it picks the blocks whose
 * texture colour (Lab) matches best, so e.g. white concrete to black wool gives a smooth grey ramp.
 */
public class GradientFillTool extends AddonTool {

    private static final int DIRECTION_UP = 0;
    private static final int DIRECTION_X = 1;
    private static final int DIRECTION_Z = 2;
    private static final int DIRECTION_RADIAL = 3;
    private static final String[] DIRECTION_KEYS = {"up", "x", "z", "radial"};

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
    private static final String[] STYLE_KEYS = {"linear", "smooth", "ease_in", "ease_out", "steps", "mirror", "wave", "repeat", "noise", "pixel",
        "terrace", "bounce", "zigzag", "spiral", "marble", "cells", "rings", "bricks", "checker", "scatter",
        "herringbone", "chevron", "diagonal", "hexagons", "argyle", "tiles", "mosaic", "cracks", "wood", "plasma",
        "sunburst", "squares", "dots", "weave", "scales", "triangles", "dissolve", "stonewall", "ripple", "stripes"};

    // Middle and reach of the selection, for the spiral and ring styles
    private double styleCenterX;
    private double styleCenterZ;
    private double styleRadius = 1;
    private double styleCenterY;
    // Which axis looks out of the wall or floor: 0 x, 1 y, 2 z (the thinnest side of the selection)
    private int planeNormal = 1;
    private static final int[][] BAYER = {{0, 8, 2, 10}, {12, 4, 14, 6}, {3, 11, 1, 9}, {15, 7, 13, 5}};

    private static final int STEPS = 256;
    // Many candidates, because the filters can drop a lot of them
    private static final int CANDIDATES = 64;

    private BlockState blockA = Blocks.WHITE_CONCRETE.defaultBlockState();
    private BlockState blockB = Blocks.BLACK_CONCRETE.defaultBlockState();
    private final int[] direction = {DIRECTION_UP};
    private final int[] style = {STYLE_LINEAR};
    private final int[] repeats = {4};
    private boolean reverse = false;
    private final float[] dither = {0.25f};
    private final float[] patternMix = {0.3f};
    private boolean onlyExisting = true;
    private boolean fullBlocksOnly = true;

    private SelectionBuffer lastSelection = null;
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
        this.renderPreview(rc);
    }

    private void compute(SelectionBuffer selection) {
        this.tooLarge = false;
        if (selection == null || selection.isEmpty()) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        Vec3 labA = BlockColourMap.getLab(this.blockA.getBlock());
        Vec3 labB = BlockColourMap.getLab(this.blockB.getBlock());
        if (level == null || labA == null || labB == null) {
            return;
        }
        BlockPos min = selection.min();
        BlockPos max = selection.max();
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        this.lastVolume = volume;
        if (volume > ToolLimits.maxVolume()) {
            this.tooLarge = true;
            return;
        }

        // Blocks along the gradient, looked up once per step
        int flags = BlockColourMap.FLAG_SOLID | BlockColourMap.FLAG_OPAQUE | BlockColourMap.FLAG_FULL_CUBE
            | BlockColourMap.FLAG_NO_ORES | BlockColourMap.FLAG_NO_GLAZED_TERRACOTTA | BlockColourMap.FLAG_NO_TILE_ENTITIES;
        BlockState[] ramp = new BlockState[STEPS];
        for (int i = 0; i < STEPS; i++) {
            double t = i / (double) (STEPS - 1);
            if (i == 0) {
                ramp[i] = this.blockA;
            } else if (i == STEPS - 1) {
                ramp[i] = this.blockB;
            } else {
                // Several candidates, so blacklisted and custom blocks can be skipped
                BlockState nearest = BlockFilter.firstAllowed(BlockColourMap.getNearestLabN(
                    labA.x + (labB.x - labA.x) * t, labA.y + (labB.y - labA.y) * t, labA.z + (labB.z - labA.z) * t,
                    CANDIDATES, flags), this.fullBlocksOnly);
                ramp[i] = nearest != null ? nearest : (t < 0.5 ? this.blockA : this.blockB);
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
        double maxRadius = 0.5 * Math.sqrt(sq(max.getX() - min.getX()) + sq(max.getY() - min.getY()) + sq(max.getZ() - min.getZ()));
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
            default -> t;
        };
        if (p < 0) {
            return 0;
        }
        if (this.style[0] == STYLE_CRACKS || this.style[0] == STYLE_DISSOLVE) {
            return p;
        }
        double mix = this.patternMix[0];
        return p * (1 - mix) + t * mix;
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

        ImGui.text(t("gradient.block_a"));
        ImGui.sameLine();
        if (ImGuiHelper.blockStateButton(ServerCustomBlocks.getCustomOrVanillaStateFor(this.blockA), 1, 32)) {
            this.blockA = Tool.getActiveBlock();
            this.dirty = true;
        }
        ImGui.sameLine();
        ImGui.text(t("gradient.block_b"));
        ImGui.sameLine();
        if (ImGuiHelper.blockStateButton(ServerCustomBlocks.getCustomOrVanillaStateFor(this.blockB), 2, 32)) {
            this.blockB = Tool.getActiveBlock();
            this.dirty = true;
        }
        ImGui.textWrapped(t("gradient.pick_hint"));
        if (ImGui.button(t("gradient.swap"))) {
            BlockState swap = this.blockA;
            this.blockA = this.blockB;
            this.blockB = swap;
            this.dirty = true;
        }

        boolean changed = TreeTool.combo("gradient.direction", this.direction, DIRECTION_KEYS, "gradient.direction.");
        changed |= TreeTool.combo("gradient.style", this.style, STYLE_KEYS, "gradient.style.");
        if (this.styleUsesRepeats()) {
            changed |= ImGui.sliderInt(t(this.style[0] >= STYLE_PATTERN_START ? "gradient.pattern_size"
                : this.style[0] == STYLE_STEPS || this.style[0] == STYLE_PIXEL || this.style[0] == STYLE_TERRACE
                ? "gradient.levels" : "gradient.repeats"), this.repeats, 2, this.style[0] >= STYLE_PATTERN_START ? 32 : 16);
        }
        if (this.style[0] >= STYLE_PATTERN_START && this.style[0] != STYLE_CRACKS && this.style[0] != STYLE_DISSOLVE) {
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

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Direction", this.direction[0]);
        tag.putInt("Style", this.style[0]);
        tag.putInt("Repeats", this.repeats[0]);
        tag.putFloat("PatternMix", this.patternMix[0]);
        tag.putBoolean("Reverse", this.reverse);
        tag.putFloat("Dither", this.dither[0]);
        tag.putBoolean("OnlyExisting", this.onlyExisting);
        tag.putBoolean("FullBlocksOnly", this.fullBlocksOnly);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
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

}
