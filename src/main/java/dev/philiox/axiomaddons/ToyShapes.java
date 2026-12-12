package dev.philiox.axiomaddons;

import dev.philiox.axiomaddons.ExtraShapes.ShapeDefinition;
import dev.philiox.axiomaddons.ShapePack.PackShape;
import imgui.moulberry92.ImGui;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;

import static dev.philiox.axiomaddons.ShapePack.header;
import static dev.philiox.axiomaddons.ShapePack.slider;
import static dev.philiox.axiomaddons.ShapePack.sq;
import static dev.philiox.axiomaddons.ShapePack.t;
import static dev.philiox.axiomaddons.SweetShapes.toggle;

/**
 * Shapes for a toy and cartoon world: Ring Stacker, Toy Blocks, Bubble Stack, Bubble Pile, Lollipop Tree,
 * Spinning Top, Toy Rocket, Balloons, Toy House, Toy Car, Bead Arch and Castle Tower.
 *
 * Every piece of a toy (each ring, block, stone, balloon, ...) gets one of the chosen colours, neighbouring pieces
 * never the same one. The material (wool by default, concrete, terracotta, ...) and the colours in use are shared
 * options; another variant shuffles the colours, and the Shape Painter can mix them anew for every placement.
 * The shapes work in block units, the ground is the bottom of the box.
 */
final class ToyShapes {

    /** Outside the shape. */
    static final int OUT = Integer.MIN_VALUE;
    /** Fixed colours for windows, wheels and strings. */
    static final int WHITE = -1000;
    static final int BLACK = -1001;

    private ToyShapes() {
    }

    static List<PackShape> all() {
        return List.of(new RingStacker(), new ToyBlocks(), new BubbleStack(), new BubblePile(), new LollipopTree(),
            new SpinningTop(), new ToyRocket(), new Balloons(), new ToyHouse(), new ToyCar(), new BeadArch(),
            new CastleTower());
    }

    /** Which piece a point belongs to: a colour slot from 0 up, WHITE, BLACK or OUT. */
    @FunctionalInterface
    interface Piece {
        int at(double bx, double by, double bz);
    }

    static double rand(int a, int b, long seed) {
        long h = a * 73856093L ^ b * 19349663L ^ seed * 668265263L;
        h ^= h >>> 29;
        h *= 0x5bd1e9955bd1e995L;
        h ^= h >>> 32;
        return ((int) h >>> 1) / (double) Integer.MAX_VALUE;
    }

    /** Rounded box: power 2 is an ellipsoid, high powers get closer to a box. */
    static boolean blob(double dx, double dy, double dz, double a, double b, double c, double power) {
        return Math.pow(Math.abs(dx) / a, power) + Math.pow(Math.abs(dy) / b, power) + Math.pow(Math.abs(dz) / c, power) <= 1;
    }

    static double segment(double px, double py, double pz, double ax, double ay, double az, double bx, double by, double bz) {
        double vx = bx - ax;
        double vy = by - ay;
        double vz = bz - az;
        double len = vx * vx + vy * vy + vz * vz;
        double t = len == 0 ? 0 : Math.clamp(((px - ax) * vx + (py - ay) * vy + (pz - az) * vz) / len, 0, 1);
        return Math.sqrt(sq(px - ax - vx * t) + sq(py - ay - vy * t) + sq(pz - az - vz * t));
    }

    /** Base with the colour options. */
    abstract static class Toy implements PackShape {
        final int[] variant = {1};
        final int[] material = {0};
        final boolean[] colours = defaultColours();
        boolean autoColours = true;
        /** Set by the Shape Painter for one placement, 0 = use the variant. */
        long colourSeed = 0;

        abstract float[] size();

        /** Shape specific options. */
        boolean options() {
            return false;
        }

        abstract Piece build(double hx, double hy, double hz, long seed);

        public float[] defaultSize() {
            return this.size();
        }

        static boolean[] defaultColours() {
            // Bright toy colours: no browns, greys, black or white
            boolean[] on = new boolean[DyeColor.values().length];
            for (DyeColor dye : DyeColor.values()) {
                on[dye.ordinal()] = switch (dye) {
                    case BROWN, GRAY, LIGHT_GRAY, BLACK, WHITE -> false;
                    default -> true;
                };
            }
            return on;
        }

        public boolean displayOptions() {
            header(this.key());
            boolean changed = this.options();
            changed |= slider("toy.variant", this.variant, 1, 99);
            boolean[] flag = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, flag);
            changed |= flag[0];
            if (this.autoColours) {
                String[] keys = new String[RockShapes.COLOUR_MATERIAL_KEYS.length];
                for (int i = 0; i < keys.length; i++) {
                    keys[i] = "philioxaxiomaddons.rock.colour_material." + RockShapes.COLOUR_MATERIAL_KEYS[i];
                }
                changed |= ExtraShapes.combo("philioxaxiomaddons.rock.colour_material", this.material, keys);
                ImGui.text(t("rock.colours"));
                DyeColor[] dyes = DyeColor.values();
                for (int i = 0; i < dyes.length; i++) {
                    if (i % 4 != 0) {
                        ImGui.sameLine((i % 4) * 110 * com.moulberry.axiom.editor.EditorUI.getUiScale());
                    }
                    int rgb = dyes[i].getTextureDiffuseColor();
                    ImGui.colorButton("##toy_colour_" + i, ((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, 1f,
                        imgui.moulberry92.flag.ImGuiColorEditFlags.NoTooltip, 14, 14);
                    ImGui.sameLine();
                    if (ImGui.checkbox(I18n.get("color.minecraft." + dyes[i].getName()) + "##toy_colour_on_" + i, this.colours[i])) {
                        this.colours[i] = !this.colours[i];
                        changed = true;
                    }
                }
                if (ImGui.button(t("rock.colours_all") + "##toy")) {
                    java.util.Arrays.fill(this.colours, true);
                    changed = true;
                }
                ImGui.sameLine();
                if (ImGui.button(t("toy.colours_bright"))) {
                    System.arraycopy(defaultColours(), 0, this.colours, 0, this.colours.length);
                    changed = true;
                }
            }
            ImGui.textWrapped(t("toy.hint"));
            return changed;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2.0;
            double hy = sizeY / 2.0;
            double hz = sizeZ / 2.0;
            long seed = this.variant[0] * 7919L;
            Piece piece = this.build(hx, hy, hz, seed);
            ShapeDefinition definition = ShapeDefinition.simple((x, y, z) ->
                ShapePack.inBox(x, y, z) && piece.at(x * hx, y * hy, z * hz) != OUT);
            if (!this.autoColours) {
                return definition;
            }
            BlockState[] palette = RockShapes.colourBlocks(this.material[0], this.colours, this.colourSeed != 0 ? this.colourSeed : seed);
            BlockState white = fixed("white", this.material[0]);
            BlockState black = fixed("black", this.material[0]);
            return definition.withMaterial((x, y, z) -> {
                int slot = piece.at(x * hx, y * hy, z * hz);
                if (slot == OUT) {
                    return null;
                }
                if (slot == WHITE) {
                    return white;
                }
                if (slot == BLACK) {
                    return black;
                }
                return palette[Math.floorMod(slot, palette.length)];
            });
        }

        private static BlockState fixed(String colour, int material) {
            String suffix = switch (material) {
                case 1 -> "_concrete";
                case 2 -> "_terracotta";
                case 3 -> "_concrete_powder";
                case 4 -> "_stained_glass";
                default -> "_wool";
            };
            return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(colour + suffix)).defaultBlockState();
        }
    }

    // ---- Ring Stacker: rings on a pole, from big at the bottom to small, a ball on top ----

    static final class RingStacker extends Toy {
        final int[] rings = {5};

        public String key() {
            return "ring_stacker";
        }

        float[] size() {
            return new float[] {15, 23, 15};
        }

        boolean options() {
            return slider("toy.rings", this.rings, 2, 10);
        }

        Piece build(double hx, double hy, double hz, long seed) {
            int count = this.rings[0];
            double height = 2 * hy;
            double baseH = Math.max(1, height * 0.07);
            double ball = Math.min(Math.min(hx, hz) * 0.32, height * 0.13);
            double top = height - ball * 1.7;
            double ringH = (top - baseH) / count;
            double pole = Math.max(0.16, 1.2 / hx);
            return (bx, by, bz) -> {
                double h = by + hy;
                double r = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                if (h < baseH) {
                    return r <= 1 - Math.max(0, h / baseH - 0.5) * 0.15 ? 0 : OUT;
                }
                if (sq(bx / ball) + sq((h - (height - ball)) / ball) + sq(bz / ball) <= 1) {
                    return count + 1;
                }
                int i = (int) Math.floor((h - baseH) / ringH);
                if (i >= 0 && i < count) {
                    double local = (h - baseH - i * ringH) / ringH * 2 - 1;
                    double outer = 0.95 - 0.5 * i / Math.max(1, count - 1);
                    double centre = (pole + outer) / 2;
                    double half = (outer - pole) / 2 + 0.04;
                    if (sq((r - centre) / half) + sq(local / 0.97) <= 1) {
                        return i + 1;
                    }
                }
                return r <= pole && h < height - ball ? 0 : OUT;
            };
        }
    }

    // ---- Toy Blocks: building blocks stacked into a pyramid ----

    static final class ToyBlocks extends Toy {
        final int[] rows = {3};
        final float[] messy = {0.3f};

        public String key() {
            return "toy_blocks";
        }

        float[] size() {
            return new float[] {21, 21, 7};
        }

        boolean options() {
            boolean c = slider("toy.rows", this.rows, 1, 8);
            c |= slider("toy.messy", this.messy, 0f, 1f);
            return c;
        }

        Piece build(double hx, double hy, double hz, long seed) {
            int n = this.rows[0];
            double cellW = 2 * hx / n;
            double cellH = 2 * hy / n;
            double messy = this.messy[0];
            return (bx, by, bz) -> {
                double h = by + hy;
                int k = (int) Math.floor(h / cellH);
                if (k < 0 || k >= n) {
                    return OUT;
                }
                int count = n - k;
                double start = -count * cellW / 2;
                int best = OUT;
                // A turned block can reach into the next cell, so look at both neighbours too
                int around = (int) Math.floor((bx - start) / cellW);
                for (int i = around - 1; i <= around + 1; i++) {
                    if (i < 0 || i >= count) {
                        continue;
                    }
                    double cx = start + (i + 0.5) * cellW + (rand(k, i, seed + 3) - 0.5) * cellW * 0.12 * messy;
                    double cy = (k + 0.5) * cellH;
                    double angle = (rand(k, i, seed) - 0.5) * 0.7 * messy;
                    double dx = bx - cx;
                    double lx = dx * Math.cos(angle) - bz * Math.sin(angle);
                    double lz = dx * Math.sin(angle) + bz * Math.cos(angle);
                    double half = Math.min(cellW, cellH) * 0.47;
                    if (blob(lx, h - cy, lz, half, cellH * 0.48, Math.min(hz, half), 8)) {
                        best = k * (n + 1) + i;
                    }
                }
                return best;
            };
        }
    }

    // ---- Bubble Stack: round cartoon pebbles balanced on top of each other ----

    static final class BubbleStack extends Toy {
        final int[] stones = {6};
        final float[] sway = {0.2f};
        final float[] flat = {0.35f};

        public String key() {
            return "bubble_stack";
        }

        float[] size() {
            return new float[] {13, 25, 13};
        }

        boolean options() {
            boolean c = slider("rock.stones", this.stones, 2, 14);
            c |= slider("rock.sway", this.sway, 0f, 0.6f);
            c |= slider("toy.flat", this.flat, 0f, 0.8f);
            return c;
        }

        Piece build(double hx, double hy, double hz, long seed) {
            int count = this.stones[0];
            double[] cy = new double[count];
            double[] half = new double[count];
            double[] ox = new double[count];
            double[] oz = new double[count];
            double[] a = new double[count];
            double[] d = new double[count];
            double total = 0;
            double[] weight = new double[count];
            for (int i = 0; i < count; i++) {
                weight[i] = (1.3 - i * 0.5 / count) * (0.75 + rand(i, 1, seed) * 0.5);
                total += weight[i];
            }
            double y = -hy;
            double phase = rand(0, 9, seed) * Math.PI * 2;
            for (int i = 0; i < count; i++) {
                double thickness = weight[i] / total * 2 * hy;
                cy[i] = y + thickness / 2;
                half[i] = thickness / 2 * 1.12;
                y += thickness;
                double t = (i + 0.5) / count;
                double shrink = 1 - i * 0.4 / count;
                ox[i] = Math.sin(t * 5 + phase) * this.sway[0] * t * hx;
                oz[i] = Math.cos(t * 4 + phase) * this.sway[0] * t * hz;
                double wider = 1 + this.flat[0] * 0.5;
                a[i] = Math.min(hx - Math.abs(ox[i]), hx * (0.6 + rand(i, 2, seed) * 0.25) * shrink * wider);
                d[i] = Math.min(hz - Math.abs(oz[i]), hz * (0.55 + rand(i, 3, seed) * 0.25) * shrink * wider);
            }
            return (bx, by, bz) -> {
                for (int i = 0; i < count; i++) {
                    if (Math.abs(by - cy[i]) <= half[i] && blob(bx - ox[i], by - cy[i], bz - oz[i], a[i], half[i], d[i], 2.4)) {
                        return i;
                    }
                }
                return OUT;
            };
        }
    }

    // ---- Bubble Pile: a heap of round colourful pebbles ----

    static final class BubblePile extends Toy {
        final int[] stones = {14};
        final float[] stoneSize = {0.35f};

        public String key() {
            return "bubble_pile";
        }

        float[] size() {
            return new float[] {21, 11, 21};
        }

        boolean options() {
            boolean c = slider("rock.stones", this.stones, 3, 40);
            c |= slider("toy.stone_size", this.stoneSize, 0.15f, 0.6f);
            return c;
        }

        Piece build(double hx, double hy, double hz, long seed) {
            int count = this.stones[0];
            double[][] balls = new double[count][];
            Random random = new Random(seed);
            for (int i = 0; i < count; i++) {
                // Big stones first and at the bottom, smaller ones on top
                double t = i / (double) count;
                double r = Math.min(hx, Math.min(hz, hy)) * this.stoneSize[0] * (1.4 - t * 0.6) * (0.8 + random.nextDouble() * 0.4);
                double angle = random.nextDouble() * Math.PI * 2;
                double out = Math.sqrt(random.nextDouble()) * (1 - t * 0.6);
                double x = Math.cos(angle) * out * (hx - r);
                double z = Math.sin(angle) * out * (hz - r);
                double dome = 1 - out * out;
                double y = -hy + r * 0.85 + dome * (2 * hy - 2 * r) * (0.3 + t * 0.7);
                balls[i] = new double[] {x, Math.min(y, hy - r), z, r};
            }
            return (bx, by, bz) -> {
                for (int i = count - 1; i >= 0; i--) {
                    double[] b = balls[i];
                    if (blob(bx - b[0], by - b[1], bz - b[2], b[3] * 1.1, b[3] * 0.85, b[3], 2.3)) {
                        return i;
                    }
                }
                return OUT;
            };
        }
    }

    // ---- Lollipop Tree: a striped stick with a swirl disc, a beach ball or puffy balls on top ----

    static final class LollipopTree extends Toy {
        static final String[] CROWN_KEYS = {"swirl", "ball", "puffy"};
        final int[] crown = {0};
        final int[] stripes = {3};

        public String key() {
            return "lollipop_tree";
        }

        float[] size() {
            return new float[] {15, 25, 15};
        }

        boolean options() {
            String[] keys = new String[CROWN_KEYS.length];
            for (int i = 0; i < keys.length; i++) {
                keys[i] = "philioxaxiomaddons.toy.crown." + CROWN_KEYS[i];
            }
            boolean c = ExtraShapes.combo("philioxaxiomaddons.toy.crown", this.crown, keys);
            c |= slider("toy.stripes", this.stripes, 2, 6);
            return c;
        }

        Piece build(double hx, double hy, double hz, long seed) {
            int crown = this.crown[0];
            int stripes = this.stripes[0];
            double height = 2 * hy;
            double radius = Math.min(Math.min(hx, crown == 0 ? hy * 0.9 : hz), hy * 0.9);
            double centre = height - radius;
            double stick = Math.max(0.7, Math.min(hx, hz) * 0.1);
            double thick = crown == 0 ? Math.min(hz, Math.max(1, radius * 0.3)) : hz;
            double[][] puffs = new double[5][];
            for (int i = 0; i < 5; i++) {
                double angle = i * Math.PI * 2 / 4 + rand(i, 5, seed) * 0.6;
                double out = i == 4 ? 0 : 0.5;
                double r = (i == 4 ? 0.6 : 0.5) * radius;
                puffs[i] = new double[] {Math.cos(angle) * out * hx, centre + (i == 4 ? radius * 0.35 : -radius * 0.1), Math.sin(angle) * out * hz, r};
            }
            return (bx, by, bz) -> {
                double h = by + hy;
                double dy = h - centre;
                if (crown == 0) {
                    double d = Math.sqrt(sq(bx) + sq(dy)) / radius;
                    if (d <= 1 && Math.abs(bz) <= thick * Math.sqrt(Math.max(0, 1 - d * d * 0.6))) {
                        double turn = d * 1.6 + Math.atan2(dy, bx) / (Math.PI * 2);
                        return 1 + Math.floorMod((int) Math.floor(turn * stripes), stripes);
                    }
                } else if (crown == 1) {
                    if (sq(bx / hx) + sq(dy / radius) + sq(bz / hz) <= 1) {
                        double turn = Math.atan2(bz, bx) / (Math.PI * 2) + 0.5;
                        return 1 + Math.floorMod((int) Math.floor(turn * stripes * 2), stripes);
                    }
                } else {
                    for (int i = 4; i >= 0; i--) {
                        double[] p = puffs[i];
                        if (sq(bx - p[0]) + sq(h - p[1]) + sq(bz - p[2]) <= p[3] * p[3]) {
                            return 1 + i;
                        }
                    }
                }
                if (h < centre && sq(bx) + sq(bz) <= stick * stick) {
                    // A candy stripe winding round the stick
                    double turn = h / Math.max(2, stick * 4) + Math.atan2(bz, bx) / (Math.PI * 2);
                    return Math.floorMod((int) Math.floor(turn * 2), 2) == 0 ? WHITE : 0;
                }
                return OUT;
            };
        }
    }

    // ---- Spinning Top: a striped top standing on its tip ----

    static final class SpinningTop extends Toy {
        final int[] bands = {4};

        public String key() {
            return "spinning_top";
        }

        float[] size() {
            return new float[] {15, 17, 15};
        }

        boolean options() {
            return slider("toy.bands", this.bands, 1, 8);
        }

        Piece build(double hx, double hy, double hz, long seed) {
            int bands = this.bands[0];
            double height = 2 * hy;
            return (bx, by, bz) -> {
                double h = (by + hy) / height;
                double r = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double radius;
                if (h > 0.84) {
                    radius = Math.max(0.12, 1.2 / hx);
                    return r <= radius ? bands + 1 : OUT;
                }
                if (h < 0.08) {
                    radius = 0.06 + h / 0.08 * 0.12;
                } else {
                    double t = (h - 0.08) / 0.76;
                    radius = t < 0.62 ? 0.18 + 0.82 * Math.pow(t / 0.62, 0.75)
                        : Math.sqrt(Math.max(0, 1 - sq((t - 0.62) / 0.38) * 0.88));
                }
                if (r > radius) {
                    return OUT;
                }
                return h < 0.08 ? 0 : Math.min(bands - 1, (int) Math.floor((h - 0.08) / 0.76 * bands));
            };
        }
    }

    // ---- Toy Rocket: a round rocket with a pointy nose, four fins and a window ----

    static final class ToyRocket extends Toy {
        public String key() {
            return "toy_rocket";
        }

        float[] size() {
            return new float[] {15, 29, 15};
        }

        Piece build(double hx, double hy, double hz, long seed) {
            double height = 2 * hy;
            double fin = Math.max(0.55, Math.min(hx, hz) * 0.07);
            return (bx, by, bz) -> {
                double h = (by + hy) / height;
                double r = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                // Fins along the x and z axes
                if (h >= 0.02 && h <= 0.38) {
                    double reach = 0.5 + 0.5 * Math.min(1, (0.38 - h) / 0.22);
                    if ((Math.abs(bz) <= fin && Math.abs(bx / hx) <= reach) || (Math.abs(bx) <= fin && Math.abs(bz / hz) <= reach)) {
                        if (r > 0.45) {
                            return 1;
                        }
                    }
                }
                if (h < 0.09) {
                    return r <= 0.3 + h / 0.09 * 0.12 ? 3 : OUT;
                }
                if (h < 0.62) {
                    if (r > 0.5) {
                        return OUT;
                    }
                    // Window on the front, with a rim
                    double wy = (h - 0.46) * height;
                    double w = Math.sqrt(sq(bx) + sq(wy));
                    double window = Math.max(1.5, Math.min(hx, hy * 2) * 0.2);
                    if (bz > 0 && r > 0.3 && w <= window + 0.8) {
                        return w <= window ? WHITE : 2;
                    }
                    return h < 0.15 ? 2 : 0;
                }
                double t = (h - 0.62) / 0.38;
                return r <= 0.5 * Math.pow(Math.max(0, 1 - Math.pow(t, 1.6)), 0.6) ? 1 : OUT;
            };
        }
    }

    // ---- Balloons: a bunch of balloons on strings that meet at the bottom ----

    static final class Balloons extends Toy {
        final int[] count = {5};

        public String key() {
            return "balloons";
        }

        float[] size() {
            return new float[] {17, 27, 17};
        }

        boolean options() {
            return slider("toy.balloons", this.count, 1, 9);
        }

        Piece build(double hx, double hy, double hz, long seed) {
            int count = this.count[0];
            double r = Math.min(Math.min(hx, hz) * (count == 1 ? 0.9 : 0.42), hy * 0.32);
            double[][] balloons = new double[count][];
            for (int i = 0; i < count; i++) {
                double angle = i * 2.39996 + rand(i, 1, seed);
                double out = count == 1 ? 0 : Math.sqrt((i + 0.5) / count) * 0.95;
                double x = Math.cos(angle) * out * (hx - r);
                double z = Math.sin(angle) * out * (hz - r);
                double y = hy - r * 1.2 - rand(i, 2, seed) * hy * 0.35 - out * hy * 0.15;
                balloons[i] = new double[] {x, y, z};
            }
            double knotY = -hy + 0.5;
            return (bx, by, bz) -> {
                for (int i = 0; i < count; i++) {
                    double[] b = balloons[i];
                    double dy = by - b[1];
                    // Egg shaped: narrower at the bottom
                    double squeeze = dy < 0 ? 1 + dy / (r * 1.25) * 0.25 : 1;
                    if (sq((bx - b[0]) / (r * squeeze)) + sq(dy / (r * 1.25)) + sq((bz - b[2]) / (r * squeeze)) <= 1) {
                        return i;
                    }
                    double knot = b[1] - r * 1.25;
                    if (sq(bx - b[0]) + sq(by - knot) + sq(bz - b[2]) <= 0.8) {
                        return i;
                    }
                }
                for (double[] b : balloons) {
                    if (segment(bx, by, bz, b[0], b[1] - r * 1.25, b[2], 0, knotY, 0) <= 0.5) {
                        return WHITE;
                    }
                }
                return OUT;
            };
        }
    }

    // ---- Toy House: a little house with a pointed roof, door, windows and chimney ----

    static final class ToyHouse extends Toy {
        boolean chimney = true;

        public String key() {
            return "toy_house";
        }

        float[] size() {
            return new float[] {17, 19, 15};
        }

        boolean options() {
            boolean[] changed = {false};
            this.chimney = toggle("toy.chimney", this.chimney, changed);
            return changed[0];
        }

        Piece build(double hx, double hy, double hz, long seed) {
            double height = 2 * hy;
            double wallTop = height * 0.55;
            double wx = hx * 0.8;
            double wz = hz * 0.8;
            boolean chimney = this.chimney;
            return (bx, by, bz) -> {
                double h = by + hy;
                if (chimney && bx > hx * 0.35 && bx < hx * 0.6 && bz > -hz * 0.4 && bz < -hz * 0.1 && h > wallTop && h < height * 0.97) {
                    return 3;
                }
                if (h >= wallTop - 0.5) {
                    double up = (h - wallTop + 0.5) / (height - wallTop + 0.5);
                    return Math.abs(bx) <= hx * 0.95 && Math.abs(bz) <= hz * (1 - up) ? 1 : OUT;
                }
                if (Math.abs(bx) > wx || Math.abs(bz) > wz) {
                    return OUT;
                }
                boolean front = bz > wz - 1;
                boolean side = Math.abs(bx) > wx - 1;
                if (front && Math.abs(bx) <= Math.max(1, hx * 0.15) && h < wallTop * 0.62) {
                    return 2;
                }
                double windowLow = wallTop * 0.4;
                double windowHigh = wallTop * 0.78;
                if (h >= windowLow && h <= windowHigh) {
                    double half = Math.max(1, hx * 0.14);
                    if (front && Math.abs(Math.abs(bx) - wx * 0.6) <= half) {
                        return WHITE;
                    }
                    if (side && Math.abs(bz) <= Math.max(1, hz * 0.2)) {
                        return WHITE;
                    }
                }
                return 0;
            };
        }
    }

    // ---- Toy Car: a round little car with a cabin and four fat wheels ----

    static final class ToyCar extends Toy {
        public String key() {
            return "toy_car";
        }

        float[] size() {
            return new float[] {21, 13, 13};
        }

        Piece build(double hx, double hy, double hz, long seed) {
            double height = 2 * hy;
            double wheel = Math.min(height * 0.3, hx * 0.24);
            double wheelW = Math.max(1, hz * 0.3);
            double bodyLow = wheel * 0.55;
            double bodyTop = height * 0.55;
            double cabinTop = height;
            return (bx, by, bz) -> {
                double h = by + hy;
                for (int sx = -1; sx <= 1; sx += 2) {
                    double wxc = sx * hx * 0.56;
                    double d = Math.sqrt(sq(bx - wxc) + sq(h - wheel));
                    if (d <= wheel && Math.abs(bz) >= hz - wheelW) {
                        return d <= wheel * 0.45 && Math.abs(bz) >= hz - 0.9 ? WHITE : BLACK;
                    }
                }
                if (h >= bodyLow && h <= bodyTop && blob(bx, h - (bodyLow + bodyTop) / 2, bz, hx, (bodyTop - bodyLow) / 2 * 1.05, hz - wheelW * 0.6, 4)) {
                    return 0;
                }
                if (h > bodyTop - 0.5 && h <= cabinTop) {
                    double up = (h - bodyTop) / (cabinTop - bodyTop);
                    double cx = -hx * 0.1;
                    double halfX = hx * (0.5 - up * 0.15);
                    double halfZ = (hz - wheelW * 0.6) * (0.85 - up * 0.1);
                    if (Math.abs(bx - cx) <= halfX && Math.abs(bz) <= halfZ) {
                        boolean edge = Math.abs(bx - cx) > halfX - 1.1 || Math.abs(bz) > halfZ - 1.1;
                        return edge && up > 0.2 && up < 0.8 ? WHITE : 1;
                    }
                }
                return OUT;
            };
        }
    }

    // ---- Bead Arch: big beads threaded on a half circle ----

    static final class BeadArch extends Toy {
        final int[] beads = {9};

        public String key() {
            return "bead_arch";
        }

        float[] size() {
            return new float[] {25, 15, 5};
        }

        boolean options() {
            return slider("toy.beads", this.beads, 3, 21);
        }

        Piece build(double hx, double hy, double hz, long seed) {
            int count = this.beads[0];
            double arc = Math.PI * (hx + hy) / 2;
            double bead = Math.max(1, Math.min(hz, arc / count * 0.55));
            double ax = hx - bead;
            double ay = 2 * hy - 2 * bead;
            double[][] centres = new double[count][];
            for (int i = 0; i < count; i++) {
                double angle = Math.PI * (1 - i / (double) (count - 1));
                centres[i] = new double[] {Math.cos(angle) * ax, -hy + bead + Math.sin(angle) * ay};
            }
            return (bx, by, bz) -> {
                for (int i = 0; i < count; i++) {
                    if (sq((bx - centres[i][0]) / bead) + sq((by - centres[i][1]) / bead) + sq(bz / Math.min(hz, bead)) <= 1) {
                        return i;
                    }
                }
                return OUT;
            };
        }
    }

    // ---- Castle Tower: a round toy tower with battlements, a pointed roof and a flag ----

    static final class CastleTower extends Toy {
        boolean roof = true;

        public String key() {
            return "castle_tower";
        }

        float[] size() {
            return new float[] {13, 29, 13};
        }

        boolean options() {
            boolean[] changed = {false};
            this.roof = toggle("toy.roof", this.roof, changed);
            return changed[0];
        }

        Piece build(double hx, double hy, double hz, long seed) {
            double height = 2 * hy;
            boolean roof = this.roof;
            double wallTop = height * (roof ? 0.6 : 0.88);
            return (bx, by, bz) -> {
                double h = by + hy;
                double r = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                if (roof && h >= wallTop + 1) {
                    if (h > height * 0.9 && Math.abs(bx) <= 0.5 && Math.abs(bz) <= 0.5) {
                        return WHITE;
                    }
                    double t = (h - wallTop - 1) / (height * 0.92 - wallTop - 1);
                    if (h > height * 0.92 && bx > 0.5 && bx < hx * 0.5 && Math.abs(bz) <= 0.5) {
                        return 2;
                    }
                    return t <= 1 && r <= 0.95 * (1 - t) ? 1 : OUT;
                }
                if (h < wallTop) {
                    if (r > 0.72) {
                        return OUT;
                    }
                    boolean front = bz > 0 && r > 0.55;
                    if (front && Math.abs(bx) <= Math.max(1, hx * 0.12) && h < height * 0.12) {
                        return BLACK;
                    }
                    if (front && Math.abs(bx) <= 0.6 && Math.floorMod((int) Math.floor(h / Math.max(3, height * 0.12)), 2) == 1 && h > height * 0.2) {
                        return BLACK;
                    }
                    return 0;
                }
                // Overhanging band with battlements on top
                if (h < wallTop + 1) {
                    return r <= 0.9 ? 3 : OUT;
                }
                if (!roof && h < wallTop + 1 + Math.max(1.5, height * 0.06)) {
                    double angle = Math.atan2(bz, bx);
                    return r <= 0.9 && r >= 0.62 && Math.floorMod((int) Math.floor(angle * 8 / Math.PI), 2) == 0 ? 3 : OUT;
                }
                return OUT;
            };
        }
    }
}
