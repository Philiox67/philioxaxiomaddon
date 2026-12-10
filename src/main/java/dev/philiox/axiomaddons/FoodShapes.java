package dev.philiox.axiomaddons;

import dev.philiox.axiomaddons.ExtraShapes.ShapeDefinition;
import dev.philiox.axiomaddons.FunShapes.Part;
import dev.philiox.axiomaddons.FunShapes.ShapePart;
import dev.philiox.axiomaddons.ShapePack.PackShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

import static dev.philiox.axiomaddons.FunShapes.colour;
import static dev.philiox.axiomaddons.FunShapes.colourCombo;
import static dev.philiox.axiomaddons.ShapePack.header;
import static dev.philiox.axiomaddons.ShapePack.slider;
import static dev.philiox.axiomaddons.ShapePack.sq;
import static dev.philiox.axiomaddons.SweetShapes.hash;
import static dev.philiox.axiomaddons.SweetShapes.state;
import static dev.philiox.axiomaddons.SweetShapes.toggle;

/**
 * Fruit, vegetables and food: Apple, Banana, Watermelon, Strawberry, Pineapple, Grapes, Carrot, Corn Cob, Tomato,
 * Burger, Pizza, Cheese, Fried Egg, Pancake Stack and Bread. They work in block units and can colour themselves.
 */
final class FoodShapes {

    private FoodShapes() {
    }

    static List<PackShape> all() {
        return List.of(new Apple(), new Banana(), new Watermelon(), new Strawberry(), new Pineapple(), new Grapes(),
            new Carrot(), new CornCob(), new Tomato(), new Burger(), new Pizza(), new Cheese(), new FriedEgg(),
            new Pancakes(), new Bread());
    }

    /** A tube along a line of points with a radius at every point. */
    static final class Curve {
        final double[][] points;
        final double[] radii;

        Curve(double[][] points, double[] radii) {
            this.points = points;
            this.radii = radii;
        }

        /** How far along the curve (0..1) the nearest inside point is, or -1 when outside. */
        double at(double x, double y, double z) {
            double best = Double.MAX_VALUE;
            double bestT = -1;
            int n = this.points.length - 1;
            for (int i = 0; i < n; i++) {
                double[] a = this.points[i];
                double[] b = this.points[i + 1];
                double dx = b[0] - a[0];
                double dy = b[1] - a[1];
                double dz = b[2] - a[2];
                double lengthSq = dx * dx + dy * dy + dz * dz;
                double t = lengthSq == 0 ? 0 : Math.clamp(((x - a[0]) * dx + (y - a[1]) * dy + (z - a[2]) * dz) / lengthSq, 0, 1);
                double r = this.radii[i] + (this.radii[i + 1] - this.radii[i]) * t;
                double d = Math.sqrt(sq(x - a[0] - dx * t) + sq(y - a[1] - dy * t) + sq(z - a[2] - dz * t)) - r;
                if (d <= 0 && d < best) {
                    best = d;
                    bestT = (i + t) / n;
                }
            }
            return bestT;
        }
    }

    static BlockState leaf() {
        return state(Blocks.GREEN_CONCRETE);
    }

    // ---- Apple ----

    static final class Apple implements PackShape {
        final int[] colour = {1};
        boolean leaf = true;
        boolean autoColours = true;

        public String key() {
            return "apple";
        }

        public float[] defaultSize() {
            return new float[] {17, 21, 17};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.leaf = toggle("food.leaf", this.leaf, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("candy.colour", this.colour);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double radius = Math.min(Math.min(hx, hz), hy * 0.82);
            double cy = -hy + radius;
            boolean leaf = this.leaf;
            ShapePart part = (bx, by, bz) -> {
                double rho = Math.sqrt(sq(bx / hx) + sq(bz / hz)) * radius;
                double dy = by - cy;
                // Dimples at the top and bottom
                double allowed = radius * (1 - 0.3 * Math.exp(-sq(rho / radius) * 10)) * (dy < 0 ? 0.95 : 1);
                if (Math.sqrt(rho * rho + dy * dy) <= allowed) {
                    return Part.A;
                }
                double stem = Math.max(0.5, radius * 0.07);
                double stemX = (by - cy - radius * 0.5) * 0.25;
                if (by > cy + radius * 0.4 && by <= hy && sq(bx - stemX) + sq(bz) <= sq(stem)) {
                    return Part.B;
                }
                if (leaf) {
                    double lx = bx - radius * 0.35;
                    double ly = by - (hy - radius * 0.25);
                    if (sq(lx / (radius * 0.35)) + sq(ly / (radius * 0.14)) + sq(bz / Math.max(0.6, radius * 0.08)) <= 1) {
                        return Part.C;
                    }
                }
                return null;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.BROWN_TERRACOTTA);
                case C -> leaf();
                default -> colour == 2 ? state(Blocks.LIME_CONCRETE) : colour(colour);
            });
        }
    }

    // ---- Banana ----

    static final class Banana implements PackShape {
        boolean autoColours = true;

        public String key() {
            return "banana";
        }

        public float[] defaultSize() {
            return new float[] {31, 13, 7};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double radius = Math.max(1, Math.min(hz, hy * 0.45));
            int n = 16;
            double[][] points = new double[n + 1][];
            double[] radii = new double[n + 1];
            for (int i = 0; i <= n; i++) {
                double t = i / (double) n * 2 - 1;
                points[i] = new double[] {t * (hx - radius * 0.6), -hy + radius + (hy * 2 - radius * 2) * t * t, 0};
                radii[i] = radius * (1 - Math.pow(Math.abs(t), 4) * 0.7);
            }
            Curve curve = new Curve(points, radii);
            ShapePart part = (bx, by, bz) -> {
                double t = curve.at(bx, by, bz);
                if (t < 0) {
                    return null;
                }
                return t < 0.05 || t > 0.95 ? Part.B : Part.A;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> p == Part.B ? state(Blocks.BROWN_TERRACOTTA) : state(Blocks.YELLOW_CONCRETE));
        }
    }

    // ---- Watermelon ----

    static final class Watermelon implements PackShape {
        boolean whole = false;
        boolean autoColours = true;

        public String key() {
            return "watermelon";
        }

        public float[] defaultSize() {
            return new float[] {29, 15, 5};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.whole = toggle("food.whole", this.whole, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            boolean whole = this.whole;
            ShapePart part = (bx, by, bz) -> {
                if (whole) {
                    double e = Math.sqrt(sq(bx / hx) + sq(by / hy) + sq(bz / hz));
                    if (e > 1) {
                        return null;
                    }
                    double angle = Math.atan2(bz, by);
                    return Math.sin(angle * 8 + Math.sin(bx * 0.5) * 0.6) > 0.2 ? Part.B : Part.A;
                }
                // A half circle slice, flat side up
                if (Math.abs(bz) > hz || by > hy) {
                    return null;
                }
                double r = Math.sqrt(sq(bx / hx) + sq((by - hy) / (2 * hy)));
                double rb = r * Math.min(hx, 2 * hy);
                double edge = Math.min(hx, 2 * hy);
                if (r > 1) {
                    return null;
                }
                if (rb > edge - 1) {
                    return Part.B;
                }
                if (rb > edge - 2) {
                    return Part.A;
                }
                if (rb > edge - 2.8) {
                    return Part.D;
                }
                // Black seeds in a ring
                if (Math.abs(rb - edge * 0.55) < 1 && hash(bx, by, bz) < 0.25) {
                    return Part.E;
                }
                return Part.C;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.GREEN_CONCRETE);
                case C -> state(Blocks.RED_CONCRETE);
                case D -> state(Blocks.WHITE_TERRACOTTA);
                case E -> state(Blocks.BLACK_CONCRETE);
                default -> state(Blocks.LIME_CONCRETE);
            });
        }
    }

    // ---- Strawberry ----

    static final class Strawberry implements PackShape {
        boolean autoColours = true;

        public String key() {
            return "strawberry";
        }

        public float[] defaultSize() {
            return new float[] {15, 19, 15};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double bodyTop = hy - Math.max(1.5, hy * 0.15);
            ShapePart part = (bx, by, bz) -> {
                double rho = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double t = (by + hy) / (bodyTop + hy);
                if (t >= 0 && t <= 1) {
                    double radius = Math.pow(Math.sin(Math.min(1, t * 1.15) * Math.PI * 0.62), 0.9) * (t > 0.85 ? Math.sqrt(Math.max(0, 1 - sq((t - 0.85) / 0.15))) : 1);
                    if (rho <= radius) {
                        return rho > radius - 1.2 / Math.min(hx, hz) && hash(bx, by, bz) < 0.13 ? Part.B : Part.A;
                    }
                }
                // Green star of leaves on top and a little stem
                double angle = Math.atan2(bz, bx);
                if (by > bodyTop - 1.5 && by <= bodyTop + 0.5 && rho < 0.75 && Math.cos(angle * 6) > 0.1 - rho * 0.6) {
                    return Part.C;
                }
                if (by > bodyTop && sq(bx) + sq(bz) <= 1) {
                    return Part.C;
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.YELLOW_CONCRETE);
                case C -> leaf();
                default -> state(Blocks.RED_CONCRETE);
            });
        }
    }

    // ---- Pineapple ----

    static final class Pineapple implements PackShape {
        boolean autoColours = true;

        public String key() {
            return "pineapple";
        }

        public float[] defaultSize() {
            return new float[] {15, 33, 15};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double bodyH = hy * 1.2;
            double cy = -hy + bodyH / 2;
            double crownBase = cy + bodyH / 2 - 1;
            ShapePart part = (bx, by, bz) -> {
                double e = sq(bx / hx) + sq((by - cy) / (bodyH / 2)) + sq(bz / hz);
                if (e <= 1) {
                    // Diamond pattern of crossing lines
                    double angle = Math.atan2(bz, bx) / (2 * Math.PI) * 10;
                    double u = angle + by / 3;
                    double v = angle - by / 3;
                    boolean line = Math.abs(u - Math.round(u)) < 0.12 || Math.abs(v - Math.round(v)) < 0.12;
                    return line ? Part.B : Part.A;
                }
                // Crown of spiky leaves
                if (by > crownBase) {
                    double h = (by - crownBase) / (hy - crownBase);
                    double angle = Math.atan2(bz, bx);
                    double rho = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                    double spikes = Math.max(0, Math.cos(angle * 7 + h * 2));
                    double width = 0.45 * (1 - h) * (0.4 + 0.6 * spikes) + 0.12 * (1 - h);
                    if (rho <= width) {
                        return Part.C;
                    }
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.ORANGE_TERRACOTTA);
                case C -> leaf();
                default -> state(Blocks.YELLOW_TERRACOTTA);
            });
        }
    }

    // ---- Grapes ----

    static final class Grapes implements PackShape {
        final int[] colour = {5};
        final int[] variant = {1};
        boolean autoColours = true;

        public String key() {
            return "grapes";
        }

        public float[] defaultSize() {
            return new float[] {17, 25, 17};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("crystal.variant", this.variant, 1, 99);
            if (this.autoColours) {
                changed[0] |= colourCombo("candy.colour", this.colour);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double grape = Math.max(1.2, Math.min(hx, hz) * 0.28);
            double top = hy - Math.max(2, hy * 0.18);
            long seed = this.variant[0] * 31L;
            int rows = Math.max(2, (int) ((top + hy) / (grape * 1.5)));
            java.util.List<double[]> balls = new java.util.ArrayList<>();
            for (int row = 0; row < rows; row++) {
                double y = top - grape - row * grape * 1.5;
                double width = (1 - row / (double) rows * 0.85) * (Math.min(hx, hz) - grape);
                int count = Math.max(1, (int) Math.round(width / grape * 2.2));
                for (int i = 0; i < count; i++) {
                    double a = (i + hash(row, i, seed) * 0.5) / count * Math.PI * 2 + row;
                    double d = width * (0.6 + hash(row, i + 50, seed) * 0.4);
                    balls.add(new double[] {Math.cos(a) * d, y, Math.sin(a) * d});
                }
                balls.add(new double[] {0, y, 0});
            }
            ShapePart part = (bx, by, bz) -> {
                for (double[] b : balls) {
                    if (sq(bx - b[0]) + sq(by - b[1]) + sq(bz - b[2]) <= sq(grape)) {
                        return Part.A;
                    }
                }
                if (by > top - grape && sq(bx) + sq(bz) <= sq(Math.max(0.6, grape * 0.3))) {
                    return Part.B;
                }
                if (by > top - 0.5 && by < top + 1 && sq((bx - grape * 1.5) / (grape * 1.6)) + sq(bz / (grape * 1.2)) <= 1) {
                    return Part.C;
                }
                return null;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.BROWN_TERRACOTTA);
                case C -> leaf();
                default -> colour == 2 ? state(Blocks.LIME_CONCRETE) : colour(colour);
            });
        }
    }

    // ---- Carrot ----

    static final class Carrot implements PackShape {
        boolean autoColours = true;

        public String key() {
            return "carrot";
        }

        public float[] defaultSize() {
            return new float[] {11, 31, 11};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double bodyTop = hy - hy * 0.35;
            ShapePart part = (bx, by, bz) -> {
                double rho = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double t = (by + hy) / (bodyTop + hy);
                if (t >= 0 && t <= 1) {
                    double radius = Math.pow(t, 0.7) * (t > 0.9 ? Math.sqrt(Math.max(0, 1 - sq((t - 0.9) / 0.1)) * 0.5 + 0.5) : 1);
                    if (rho <= radius) {
                        // Little rings around the root
                        return rho > radius - 1.2 / Math.min(hx, hz) && Math.floorMod((int) Math.floor(by * 0.7 + hash(0, by, 3) * 0.5), 3) == 0
                            ? Part.B : Part.A;
                    }
                }
                // Green leaves spraying up
                if (by > bodyTop) {
                    double h = (by - bodyTop) / (hy - bodyTop);
                    double angle = Math.atan2(bz, bx);
                    double spread = 0.15 + h * 0.6;
                    for (int i = 0; i < 5; i++) {
                        double a = i * Math.PI * 2 / 5;
                        double cx = Math.cos(a) * spread * h;
                        double cz = Math.sin(a) * spread * h;
                        if (sq(bx / hx - cx) + sq(bz / hz - cz) <= sq(0.14)) {
                            return Part.C;
                        }
                    }
                    if (rho < 0.15 && h < 0.4 && angle > -10) {
                        return Part.C;
                    }
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.ORANGE_TERRACOTTA);
                case C -> leaf();
                default -> state(Blocks.ORANGE_CONCRETE);
            });
        }
    }

    // ---- Corn Cob ----

    static final class CornCob implements PackShape {
        boolean husk = true;
        boolean autoColours = true;

        public String key() {
            return "corn_cob";
        }

        public float[] defaultSize() {
            return new float[] {13, 31, 13};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.husk = toggle("food.husk", this.husk, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double radius = Math.min(hx, hz) * 0.62;
            boolean husk = this.husk;
            ShapePart part = (bx, by, bz) -> {
                double rho = Math.sqrt(bx * bx + bz * bz);
                double t = by / hy;
                double r = radius * Math.sqrt(Math.max(0, 1 - Math.pow(Math.abs(t), 6))) * (t > 0 ? 1 - t * 0.2 : 1);
                if (rho <= r) {
                    double angle = Math.atan2(bz, bx) / (2 * Math.PI) * 12;
                    boolean groove = Math.abs(angle - Math.round(angle)) < 0.1 || Math.floorMod((int) Math.floor(by), 2) == 0 && rho > r - 0.8;
                    return groove && rho > r - 1 ? Part.B : Part.A;
                }
                if (husk && by < hy * 0.1) {
                    // Three husk leaves open around the lower half
                    double h = (hy * 0.1 - by) / (hy * 1.1);
                    double angle = Math.atan2(bz, bx);
                    for (int i = 0; i < 3; i++) {
                        double a = i * Math.PI * 2 / 3;
                        double da = Math.abs(Math.atan2(Math.sin(angle - a), Math.cos(angle - a)));
                        double out = radius + (Math.min(hx, hz) - radius) * (1 - h);
                        if (da < 0.7 * (1 - h * 0.5) && Math.abs(rho - out) < 0.9) {
                            return Part.C;
                        }
                    }
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.YELLOW_TERRACOTTA);
                case C -> state(Blocks.LIME_CONCRETE);
                default -> state(Blocks.YELLOW_CONCRETE);
            });
        }
    }

    // ---- Tomato ----

    static final class Tomato implements PackShape {
        boolean autoColours = true;

        public String key() {
            return "tomato";
        }

        public float[] defaultSize() {
            return new float[] {17, 15, 17};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double bodyTop = hy - 1.2;
            double ry = (bodyTop + hy) / 2;
            double cy = -hy + ry;
            ShapePart part = (bx, by, bz) -> {
                double angle = Math.atan2(bz, bx);
                double lobes = 1 - 0.06 * Math.abs(Math.sin(angle * 3));
                double e = sq(bx / (hx * lobes)) + sq((by - cy) / ry) + sq(bz / (hz * lobes));
                if (e <= 1) {
                    return Part.A;
                }
                double rho = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                if (by > bodyTop - 1.2 && rho < 0.45 && Math.cos(angle * 5) > 0.3 - rho) {
                    return Part.B;
                }
                if (by > bodyTop && sq(bx) + sq(bz) <= 0.8) {
                    return Part.B;
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> p == Part.B ? leaf() : state(Blocks.RED_CONCRETE));
        }
    }

    // ---- Burger ----

    static final class Burger implements PackShape {
        boolean cheese = true;
        boolean lettuce = true;
        boolean tomato = true;
        boolean autoColours = true;

        public String key() {
            return "burger";
        }

        public float[] defaultSize() {
            return new float[] {23, 17, 23};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.cheese = toggle("food.cheese", this.cheese, changed);
            this.lettuce = toggle("food.lettuce", this.lettuce, changed);
            this.tomato = toggle("food.tomato_slices", this.tomato, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            // Layers from the bottom: bun, patty, cheese, tomato, lettuce, bun
            boolean cheese = this.cheese;
            boolean lettuce = this.lettuce;
            boolean tomato = this.tomato;
            double total = 2 * hy;
            double bottomBun = total * 0.2;
            double patty = total * 0.18;
            double cheeseH = cheese ? 1 : 0;
            double tomatoH = tomato ? 1 : 0;
            double lettuceH = lettuce ? 1 : 0;
            double topStart = bottomBun + patty + cheeseH + tomatoH + lettuceH;
            ShapePart part = (bx, by, bz) -> {
                double y = by + hy;
                double rho = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double angle = Math.atan2(bz, bx);
                if (y < bottomBun) {
                    return rho <= 0.9 - 0.08 * Math.pow(1 - y / bottomBun, 3) ? Part.A : null;
                }
                y -= bottomBun;
                if (y < patty) {
                    return rho <= 0.95 + 0.03 * Math.sin(angle * 9) ? Part.B : null;
                }
                y -= patty;
                if (y < cheeseH) {
                    // A square slice with its corners hanging over
                    return Math.max(Math.abs(bx / hx), Math.abs(bz / hz)) <= 0.82 ? Part.C : null;
                }
                y -= cheeseH;
                if (y < tomatoH) {
                    return rho <= 0.85 && Math.cos(angle * 3) > -0.6 ? Part.D : null;
                }
                y -= tomatoH;
                if (y < lettuceH) {
                    return rho <= 0.92 + 0.08 * Math.sin(angle * 11) ? Part.E : null;
                }
                double dome = (by + hy - topStart) / (total - topStart);
                if (dome < 0 || dome > 1) {
                    return null;
                }
                double radius = 0.92 * Math.sqrt(Math.max(0, 1 - Math.pow(dome, 2.2)));
                if (rho > radius) {
                    return null;
                }
                return dome > 0.3 && rho > radius - 1.2 / Math.min(hx, hz) && hash(bx, by, bz) < 0.07 ? Part.SNOW : Part.A;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.BROWN_TERRACOTTA);
                case C -> state(Blocks.YELLOW_CONCRETE);
                case D -> state(Blocks.RED_CONCRETE);
                case E -> state(Blocks.LIME_CONCRETE);
                case SNOW -> state(Blocks.WHITE_CONCRETE);
                default -> state(Blocks.ORANGE_TERRACOTTA);
            });
        }
    }

    // ---- Pizza ----

    static final class Pizza implements PackShape {
        boolean whole = false;
        boolean pepperoni = true;
        boolean autoColours = true;

        public String key() {
            return "pizza";
        }

        public float[] defaultSize() {
            return new float[] {21, 3, 25};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.whole = toggle("food.whole", this.whole, changed);
            this.pepperoni = toggle("food.pepperoni", this.pepperoni, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            boolean whole = this.whole;
            boolean pepperoni = this.pepperoni;
            double radius = whole ? Math.min(hx, hz) : 2 * hz;
            ShapePart part = (bx, by, bz) -> {
                // The slice points to -z, its crust is the round edge at +z
                double cx = 0;
                double cz = whole ? 0 : -hz;
                double dx = bx - cx;
                double dz = bz - cz;
                double r = Math.sqrt(sq(dx / (whole ? hx / radius : 1)) + sq(dz / (whole ? hz / radius : 1)));
                if (r > radius) {
                    return null;
                }
                if (!whole && Math.abs(dx) > dz * (hx / (2 * hz)) + 0.5) {
                    return null;
                }
                double y = by + hy;
                if (r > radius - 1.6) {
                    return Part.A;
                }
                if (y > 1) {
                    if (y > 2) {
                        return null;
                    }
                    if (pepperoni) {
                        double gx = Math.floorMod((int) Math.floor(bx + 100), 6) - 2.5;
                        double gz = Math.floorMod((int) Math.floor(bz + 100 + Math.floor((bx + 100) / 6) * 3), 6) - 2.5;
                        if (gx * gx + gz * gz <= 2.5) {
                            return Part.C;
                        }
                    }
                    return Part.B;
                }
                return Part.A;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.YELLOW_TERRACOTTA);
                case C -> state(Blocks.RED_TERRACOTTA);
                default -> state(Blocks.ORANGE_TERRACOTTA);
            });
        }
    }

    // ---- Cheese ----

    static final class Cheese implements PackShape {
        final int[] variant = {1};
        boolean autoColours = true;

        public String key() {
            return "cheese";
        }

        public float[] defaultSize() {
            return new float[] {21, 11, 15};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("crystal.variant", this.variant, 1, 99);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            long seed = this.variant[0] * 13L;
            double holeSize = Math.max(1.2, Math.min(hy, hz) * 0.3);
            double[][] holes = new double[14][];
            for (int i = 0; i < holes.length; i++) {
                holes[i] = new double[] {(hash(i, 1, seed) * 2 - 1) * hx, (hash(i, 2, seed) * 2 - 1) * hy,
                    (hash(i, 3, seed) * 2 - 1) * hz, holeSize * (0.5 + hash(i, 4, seed) * 0.7)};
            }
            ShapePart part = (bx, by, bz) -> {
                // A wedge: full height at -x, a point at +x when seen from above
                if (Math.abs(by) > hy || Math.abs(bz) > hz * (hx - bx) / (2 * hx) + 0.3 || Math.abs(bx) > hx) {
                    return null;
                }
                for (double[] h : holes) {
                    if (sq(bx - h[0]) + sq(by - h[1]) + sq(bz - h[2]) <= sq(h[3])) {
                        return null;
                    }
                }
                return bx < -hx + 1.2 ? Part.B : Part.A;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> p == Part.B ? state(Blocks.ORANGE_CONCRETE) : state(Blocks.YELLOW_CONCRETE));
        }
    }

    // ---- Fried Egg ----

    static final class FriedEgg implements PackShape {
        final int[] variant = {1};
        boolean autoColours = true;

        public String key() {
            return "fried_egg";
        }

        public float[] defaultSize() {
            return new float[] {23, 5, 23};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("crystal.variant", this.variant, 1, 99);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            long seed = this.variant[0] * 17L;
            double yolk = Math.min(hx, hz) * 0.32;
            double yx = (hash(1, 2, seed) - 0.5) * hx * 0.3;
            double yz = (hash(3, 4, seed) - 0.5) * hz * 0.3;
            ShapePart part = (bx, by, bz) -> {
                double y = by + hy;
                double angle = Math.atan2(bz, bx);
                double wobble = 0.85 + 0.15 * ShapePack.noise(Math.cos(angle) * 1.5, Math.sin(angle) * 1.5, 0, seed);
                double rho = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double dy = Math.sqrt(sq(bx - yx) + sq(bz - yz));
                if (dy <= yolk && y <= Math.max(1, (2 * hy) * Math.sqrt(1 - sq(dy / yolk)))) {
                    return Part.B;
                }
                return rho <= wobble && y < 1 ? Part.A : null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> p == Part.B ? state(Blocks.ORANGE_CONCRETE) : state(Blocks.WHITE_CONCRETE));
        }
    }

    // ---- Pancake Stack ----

    static final class Pancakes implements PackShape {
        final int[] count = {6};
        boolean syrup = true;
        boolean butter = true;
        boolean autoColours = true;

        public String key() {
            return "pancakes";
        }

        public float[] defaultSize() {
            return new float[] {21, 15, 21};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("food.count", this.count, 1, 12);
            this.syrup = toggle("food.syrup", this.syrup, changed);
            this.butter = toggle("food.butter", this.butter, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            int count = this.count[0];
            boolean syrup = this.syrup;
            boolean butter = this.butter;
            double top = butter ? 2 * hy - 1.5 : 2 * hy;
            double layer = top / count;
            ShapePart part = (bx, by, bz) -> {
                double y = by + hy;
                double rho = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double angle = Math.atan2(bz, bx);
                if (y >= top) {
                    return butter && Math.abs(bx) < hx * 0.2 && Math.abs(bz) < hz * 0.2 ? Part.C : null;
                }
                int i = (int) Math.floor(y / layer);
                double ox = (hash(i, 1, 7) - 0.5) * 0.08;
                double oz = (hash(i, 2, 7) - 0.5) * 0.08;
                double r = Math.sqrt(sq(bx / hx - ox) + sq(bz / hz - oz));
                double local = (y - i * layer) / layer;
                double edge = 0.92 - 0.06 * sq(local * 2 - 1);
                // Syrup pours over the top and drips down the sides
                double drip = Math.max(0, Math.sin(angle * 6) * 0.7 + Math.sin(angle * 3 + 1) * 0.3);
                boolean wet = syrup && (i == count - 1 && local > 0.5 || y > top - drip * top * 0.6 && rho > edge - 0.12);
                if (r <= edge) {
                    return wet ? Part.B : Part.A;
                }
                if (wet && r <= edge + 0.05 && y > top - drip * top * 0.6) {
                    return Part.B;
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.HONEY_BLOCK);
                case C -> state(Blocks.YELLOW_CONCRETE);
                default -> state(Blocks.SMOOTH_SANDSTONE);
            });
        }
    }

    // ---- Bread ----

    static final class Bread implements PackShape {
        final int[] cuts = {4};
        boolean autoColours = true;

        public String key() {
            return "bread";
        }

        public float[] defaultSize() {
            return new float[] {29, 13, 15};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("food.cuts", this.cuts, 0, 8);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            int cuts = this.cuts[0];
            ShapePart part = (bx, by, bz) -> {
                double y = (by + hy) / (2 * hy);
                double e = Math.pow(Math.abs(bx / hx), 3) + Math.pow(Math.abs(bz / hz), 2.4);
                if (e > 1) {
                    return null;
                }
                double height = Math.sqrt(Math.max(0, 1 - e));
                if (y > height) {
                    return null;
                }
                // Slanted cuts in the crust
                if (cuts > 0 && y > height - 1.6 / (2 * hy) && y > 0.4) {
                    double u = (bx / hx + 1) / 2 * (cuts + 1) + bz / hz * 0.35;
                    if (Math.abs(u - Math.round(u)) < 0.09 && Math.round(u) >= 1 && Math.round(u) <= cuts) {
                        return Part.B;
                    }
                }
                return y > height - 1.2 / (2 * hy) ? Part.A : Part.C;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.SMOOTH_SANDSTONE);
                case C -> state(Blocks.SMOOTH_SANDSTONE);
                default -> state(Blocks.ORANGE_TERRACOTTA);
            });
        }
    }

    static BlockState block(Block block) {
        return block.defaultBlockState();
    }
}
