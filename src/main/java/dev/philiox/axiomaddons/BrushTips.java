package dev.philiox.axiomaddons;

import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.tools.Fx;
import imgui.moulberry92.ImGui;
import net.minecraft.client.resources.language.I18n;

import java.util.BitSet;
import java.util.Random;

/**
 * Brush styles that only exist in Axiom's brush tools (painter, noise painter, sculpt, ...), not in the Shape Tool:
 * spray, splatter, soft edge, dots, stripes, checker, hollow shell, cracks, noisy blob, strands, rays and scattered
 * cubes. Each one is a voxel mask inside the brush size, so the brush tool paints only where the mask is set.
 */
public final class BrushTips {

    public static final String[] KEYS = {"spray", "splatter", "soft_edge", "dots", "stripes", "checker", "shell",
        "cracks", "noise_blob", "strands", "rays", "cubes"};
    private static final int SPRAY = 0;
    private static final int SPLATTER = 1;
    private static final int SOFT_EDGE = 2;
    private static final int DOTS = 3;
    private static final int STRIPES = 4;
    private static final int CHECKER = 5;
    private static final int SHELL = 6;
    private static final int CRACKS = 7;
    private static final int NOISE_BLOB = 8;
    private static final int STRANDS = 9;
    private static final int RAYS = 10;
    private static final int CUBES = 11;

    private static final String[] AXIS_KEYS = {"x", "y", "z", "diagonal"};
    private static final int[][] BAYER = {{0, 8, 2, 10}, {12, 4, 14, 6}, {3, 11, 1, 9}, {15, 7, 13, 5}};

    private static final float[] density = {0.3f};
    private static final float[] falloff = {0.6f};
    private static final float[] hardness = {0.5f};
    private static final int[] spacing = {3};
    private static final int[] thickness = {1};
    private static final int[] axis = {1};
    private static final float[] roughness = {0.5f};
    private static final int[] count = {8};
    private static final int[] variant = {1};

    private BrushTips() {
    }

    public static int count() {
        return KEYS.length;
    }

    public static String[] names() {
        String[] names = new String[KEYS.length];
        for (int i = 0; i < KEYS.length; i++) {
            names[i] = I18n.get("philioxaxiomaddons.brush_tip." + KEYS[i]);
        }
        return names;
    }

    private static String t(String key) {
        return I18n.get("philioxaxiomaddons.brush_tip." + key);
    }

    /** Options of the style under the shape dropdown; true if something changed. */
    public static boolean displayOptions(int tip) {
        boolean changed = false;
        switch (tip) {
            case SPRAY -> {
                changed |= ImGui.sliderFloat(t("density"), density, 0.02f, 1.0f, "%.2f");
                changed |= ImGui.sliderFloat(t("falloff"), falloff, 0.0f, 1.0f, "%.2f");
            }
            case SPLATTER -> {
                changed |= ImGui.sliderInt(t("drops"), count, 1, 40);
                changed |= ImGui.sliderFloat(t("density"), density, 0.02f, 1.0f, "%.2f");
            }
            case SOFT_EDGE -> changed |= ImGui.sliderFloat(t("hardness"), hardness, 0.0f, 1.0f, "%.2f");
            case DOTS, CHECKER -> {
                changed |= ImGui.sliderInt(t("spacing"), spacing, 2, 12);
                if (tip == DOTS) {
                    changed |= ImGui.sliderFloat(t("jitter"), roughness, 0.0f, 1.0f, "%.2f");
                }
            }
            case STRIPES -> {
                changed |= ImGui.sliderInt(t("spacing"), spacing, 2, 12);
                changed |= ImGui.sliderInt(t("thickness"), thickness, 1, 6);
                changed |= combo(t("direction"), axis);
            }
            case SHELL -> changed |= ImGui.sliderInt(t("thickness"), thickness, 1, 6);
            case CRACKS -> {
                changed |= ImGui.sliderInt(t("spacing"), spacing, 2, 12);
                changed |= ImGui.sliderInt(t("thickness"), thickness, 1, 3);
            }
            case NOISE_BLOB -> {
                changed |= ImGui.sliderFloat(t("roughness"), roughness, 0.0f, 1.0f, "%.2f");
                changed |= ImGui.sliderInt(t("scale"), spacing, 2, 12);
            }
            case STRANDS -> {
                changed |= ImGui.sliderFloat(t("density"), density, 0.02f, 1.0f, "%.2f");
                changed |= ImGui.sliderFloat(t("length"), falloff, 0.1f, 1.0f, "%.2f");
            }
            case RAYS -> {
                changed |= ImGui.sliderInt(t("rays"), count, 3, 40);
                changed |= ImGui.sliderInt(t("thickness"), thickness, 1, 3);
            }
            case CUBES -> {
                changed |= ImGui.sliderInt(t("cubes"), count, 1, 40);
                changed |= ImGui.sliderInt(t("cube_size"), thickness, 1, 6);
            }
            default -> {
            }
        }
        if (tip != SOFT_EDGE && tip != STRIPES && tip != CHECKER && tip != SHELL) {
            changed |= dev.philiox.axiomaddons.Dice.slider(t("variant"), variant, 1, 99);
        }
        return changed;
    }

    private static boolean combo(String label, int[] value) {
        String[] names = new String[AXIS_KEYS.length];
        for (int i = 0; i < names.length; i++) {
            names[i] = t("direction." + AXIS_KEYS[i]);
        }
        return ImGuiHelper.combo(label, value, names);
    }

    /** The voxel mask of the style for a brush of the given diameters. */
    public static ExtraShapes.Voxels voxelize(int tip, int sizeXZ, int sizeY) {
        int ex = Math.max(0, (sizeXZ - 1) / 2);
        int ey = Math.max(0, (sizeY - 1) / 2);
        BitSet bits = new BitSet();
        long seed = variant[0] * 7349L + tip;
        Random random = new Random(seed);
        double rx = ex + 0.5;
        double ry = ey + 0.5;

        // Points for the styles built from pieces
        double[][] points = switch (tip) {
            case SPLATTER, CUBES -> randomPoints(random, count[0], 0.85);
            case RAYS -> randomPoints(random, count[0], 1.0);
            default -> new double[0][];
        };

        for (int x = -ex; x <= ex; x++) {
            for (int y = -ey; y <= ey; y++) {
                for (int z = -ex; z <= ex; z++) {
                    // Normalised position inside the brush, 1 at the edge
                    double nx = x / rx;
                    double ny = y / ry;
                    double nz = z / rx;
                    double d = Math.sqrt(nx * nx + ny * ny + nz * nz);
                    boolean inside = d <= 1;
                    boolean set = switch (tip) {
                        case SPRAY -> inside && Fx.rand(x, y, z, seed) < density[0] * (1 - falloff[0] * d * d);
                        case SPLATTER -> splatter(points, nx, ny, nz, d, x, y, z, seed);
                        case SOFT_EDGE -> {
                            double edge = 0.35 + hardness[0] * 0.6;
                            double v = d <= edge ? 1 : 1 - (d - edge) / (1 - edge);
                            double threshold = (BAYER[Math.floorMod(x + y, 4)][Math.floorMod(z - y, 4)] + 0.5) / 16.0;
                            yield inside && v > threshold;
                        }
                        case DOTS -> inside && dot(x, y, z, spacing[0], roughness[0], seed);
                        case STRIPES -> {
                            int coordinate = switch (axis[0]) {
                                case 0 -> x;
                                case 2 -> z;
                                case 3 -> x + y + z;
                                default -> y;
                            };
                            yield inside && Math.floorMod(coordinate, spacing[0] + thickness[0]) < thickness[0];
                        }
                        case CHECKER -> inside && Math.floorMod(Math.floorDiv(x, spacing[0]) + Math.floorDiv(y, spacing[0])
                            + Math.floorDiv(z, spacing[0]), 2) == 0;
                        case SHELL -> {
                            // Hollow: only the outer layer, measured in blocks
                            double inner = 1 - thickness[0] / Math.max(1.0, Math.min(rx, ry));
                            yield inside && d > inner;
                        }
                        case CRACKS -> inside && crack(x, y, z, spacing[0], thickness[0], seed);
                        case NOISE_BLOB -> d <= 0.6 + 0.4 * (1 - roughness[0])
                            + roughness[0] * 0.55 * Fx.fbm(x / (double) spacing[0], y / (double) spacing[0], z / (double) spacing[0], seed, 3);
                        case STRANDS -> strand(x, y, z, ex, ey, nx, nz, seed);
                        case RAYS -> inside && ray(points, x, y, z, rx, ry);
                        case CUBES -> cube(points, x, y, z, rx, ry);
                        default -> inside;
                    };
                    if (set) {
                        bits.set(index(x + ex, y + ey, z + ex, ey, ex));
                    }
                }
            }
        }
        return new ExtraShapes.Voxels(ex, ey, ex, bits);
    }

    /** Same order as {@link ExtraShapes.Voxels}. */
    private static int index(int x, int y, int z, int extentY, int extentZ) {
        return (x * (2 * extentY + 1) + y) * (2 * extentZ + 1) + z;
    }

    /** Random points inside the unit sphere (as x, y, z, size). */
    private static double[][] randomPoints(Random random, int n, double reach) {
        double[][] points = new double[n][];
        for (int i = 0; i < n; i++) {
            double px;
            double py;
            double pz;
            do {
                px = random.nextDouble() * 2 - 1;
                py = random.nextDouble() * 2 - 1;
                pz = random.nextDouble() * 2 - 1;
            } while (px * px + py * py + pz * pz > 1);
            points[i] = new double[] {px * reach, py * reach, pz * reach, 0.06 + random.nextDouble() * 0.16};
        }
        return points;
    }

    /** A blob in the middle and droplets around it, some of them with a thin trail. */
    private static boolean splatter(double[][] drops, double nx, double ny, double nz, double d, int x, int y, int z, long seed) {
        double core = 0.35 + 0.08 * Fx.noise(x * 0.4, y * 0.4, z * 0.4, seed);
        if (d <= core) {
            return true;
        }
        for (double[] p : drops) {
            double dd = Math.sqrt(Build2.sq(nx - p[0]) + Build2.sq(ny - p[1]) + Build2.sq(nz - p[2]));
            if (dd <= p[3] * (0.6 + density[0])) {
                return true;
            }
        }
        // Fine mist between the drops
        return d <= 1 && Fx.rand(x, y, z, seed + 5) < density[0] * 0.08;
    }

    private static boolean dot(int x, int y, int z, int s, float jitter, long seed) {
        int cx = Math.floorDiv(x, s);
        int cy = Math.floorDiv(y, s);
        int cz = Math.floorDiv(z, s);
        int ox = (int) Math.round((Fx.rand(cx, cy, cz, seed) - 0.5) * jitter * (s - 1));
        int oy = (int) Math.round((Fx.rand(cx, cy, cz, seed + 1) - 0.5) * jitter * (s - 1));
        int oz = (int) Math.round((Fx.rand(cx, cy, cz, seed + 2) - 0.5) * jitter * (s - 1));
        int centre = s / 2;
        return Math.floorMod(x, s) == Math.clamp(centre + ox, 0, s - 1)
            && Math.floorMod(y, s) == Math.clamp(centre + oy, 0, s - 1)
            && Math.floorMod(z, s) == Math.clamp(centre + oz, 0, s - 1);
    }

    /** Edges between Voronoi cells: where the nearest and second nearest cell point are about as far. */
    private static boolean crack(int x, int y, int z, int s, int width, long seed) {
        int cx = Math.floorDiv(x, s);
        int cy = Math.floorDiv(y, s);
        int cz = Math.floorDiv(z, s);
        double first = Double.MAX_VALUE;
        double second = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int gx = cx + dx;
                    int gy = cy + dy;
                    int gz = cz + dz;
                    double px = (gx + Fx.rand(gx, gy, gz, seed)) * s;
                    double py = (gy + Fx.rand(gx, gy, gz, seed + 1)) * s;
                    double pz = (gz + Fx.rand(gx, gy, gz, seed + 2)) * s;
                    double d = Math.sqrt(Build2.sq(x + 0.5 - px) + Build2.sq(y + 0.5 - py) + Build2.sq(z + 0.5 - pz));
                    if (d < first) {
                        second = first;
                        first = d;
                    } else if (d < second) {
                        second = d;
                    }
                }
            }
        }
        return second - first < width * 0.9;
    }

    /** Upright strands of random length rising from the bottom of the brush. */
    private static boolean strand(int x, int y, int z, int ex, int ey, double nx, double nz, long seed) {
        if (nx * nx + nz * nz > 1 || Fx.rand(x, 0, z, seed) >= density[0]) {
            return false;
        }
        double length = (0.3 + 0.7 * Fx.rand(x, 1, z, seed)) * falloff[0] * (2 * ey + 1);
        return y + ey < Math.max(1, length);
    }

    /** Thin lines from the middle out to the ray end points. */
    private static boolean ray(double[][] ends, int x, int y, int z, double rx, double ry) {
        for (double[] e : ends) {
            double ex = e[0] * rx;
            double ey = e[1] * ry;
            double ez = e[2] * rx;
            double len = Math.sqrt(ex * ex + ey * ey + ez * ez);
            if (len < 1e-6) {
                continue;
            }
            double t = (x * ex + y * ey + z * ez) / (len * len);
            if (t < 0 || t > 1) {
                continue;
            }
            double dist = Math.sqrt(Build2.sq(x - ex * t) + Build2.sq(y - ey * t) + Build2.sq(z - ez * t));
            if (dist <= thickness[0] * 0.5 + 0.35) {
                return true;
            }
        }
        return false;
    }

    private static boolean cube(double[][] centres, int x, int y, int z, double rx, double ry) {
        int half = thickness[0];
        for (double[] c : centres) {
            int cx = (int) Math.round(c[0] * rx);
            int cy = (int) Math.round(c[1] * ry);
            int cz = (int) Math.round(c[2] * rx);
            if (Math.abs(x - cx) < half && Math.abs(y - cy) < half && Math.abs(z - cz) < half) {
                return true;
            }
        }
        return false;
    }

    /** Tiny maths helper, kept here so this class needs nothing from the tools package but Fx. */
    private static final class Build2 {
        static double sq(double v) {
            return v * v;
        }
    }

}
