package dev.philiox.axiomaddons;

import dev.philiox.axiomaddons.ExtraShapes.ShapeDefinition;
import dev.philiox.axiomaddons.FunShapes.Part;
import dev.philiox.axiomaddons.FunShapes.ShapePart;
import dev.philiox.axiomaddons.ShapePack.PackShape;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static dev.philiox.axiomaddons.FoodShapes.Curve;
import static dev.philiox.axiomaddons.FunShapes.colour;
import static dev.philiox.axiomaddons.FunShapes.colourCombo;
import static dev.philiox.axiomaddons.ShapePack.header;
import static dev.philiox.axiomaddons.ShapePack.slider;
import static dev.philiox.axiomaddons.ShapePack.sq;
import static dev.philiox.axiomaddons.SweetShapes.state;
import static dev.philiox.axiomaddons.SweetShapes.toggle;

/**
 * Shapes for a music world: Music Note, Treble Clef, Grand Piano, Guitar, Drum, Speaker, Vinyl Record, Microphone
 * and Headphones. They work in block units like {@link SweetShapes} and can colour themselves.
 */
final class MusicShapes {

    private MusicShapes() {
    }

    static List<PackShape> all() {
        return List.of(new MusicNote(), new TrebleClef(), new GrandPiano(), new Guitar(), new Drum(), new Speaker(),
            new VinylRecord(), new Microphone(), new Headphones());
    }

    // ---- Music Note ----

    static final class MusicNote implements PackShape {
        final int[] colour = {9};
        boolean beamed = false;
        boolean autoColours = true;

        public String key() {
            return "music_note";
        }

        public float[] defaultSize() {
            return new float[] {15, 25, 3};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.beamed = toggle("music.beamed", this.beamed, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("candy.colour", this.colour);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            boolean beamed = this.beamed;
            double rx = beamed ? hx * 0.24 : hx * 0.42;
            double ry = Math.max(1, hy * 0.17);
            double stem = Math.max(0.6, rx * 0.16);
            double[] heads = beamed ? new double[] {-hx + rx, hx - rx * 2.0} : new double[] {-hx + rx * 1.05};
            double headY = -hy + ry * 1.2;
            ShapePart part = (bx, by, bz) -> {
                if (Math.abs(bz) > hz) {
                    return null;
                }
                double cos = Math.cos(0.45);
                double sin = Math.sin(0.45);
                for (int i = 0; i < heads.length; i++) {
                    double dx = bx - heads[i];
                    double dy = by - headY - (beamed ? i * hy * 0.12 : 0);
                    double lx = dx * cos + dy * sin;
                    double ly = -dx * sin + dy * cos;
                    if (sq(lx / rx) + sq(ly / ry) <= 1) {
                        return Part.A;
                    }
                    double sx = heads[i] + rx * 0.82;
                    if (bx <= sx && bx >= sx - stem * 2 && by >= headY && by <= hy - (beamed ? 0 : 0)) {
                        return Part.A;
                    }
                }
                double sx = heads[0] + rx * 0.82;
                if (beamed) {
                    double sx2 = heads[1] + rx * 0.82;
                    // The beam joins both stems, slanting a little
                    double t = (bx - (sx - stem * 2)) / (sx2 - sx + stem * 2);
                    double top = hy - t * hy * 0.12;
                    return t >= 0 && t <= 1 && by <= top && by >= top - Math.max(1.5, hy * 0.14) ? Part.A : null;
                }
                // The flag curls down from the top of the stem
                double fx = (bx - sx) / Math.max(1, hx - sx);
                if (fx >= 0 && fx <= 1) {
                    double centre = hy - Math.max(1, hy * 0.08) - fx * hy * 0.42 - Math.pow(fx, 3) * hy * 0.12;
                    double thick = Math.max(1, hy * 0.11 * (1 - fx * 0.6));
                    if (Math.abs(by - centre) <= thick) {
                        return Part.A;
                    }
                }
                return null;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> colour(colour));
        }
    }

    // ---- Treble Clef ----

    static final class TrebleClef implements PackShape {
        final int[] colour = {9};
        boolean autoColours = true;

        static final double[][] PATH = {
            {0.06, -0.3}, {-0.12, -0.26}, {-0.08, -0.1}, {0.14, -0.12}, {0.26, -0.3}, {0.16, -0.5}, {-0.12, -0.56},
            {-0.38, -0.4}, {-0.42, -0.14}, {-0.22, 0.1}, {0.08, 0.3}, {0.24, 0.55}, {0.2, 0.84}, {0.04, 0.96},
            {-0.1, 0.76}, {-0.06, 0.4}, {0.0, 0.0}, {0.05, -0.5}, {0.08, -0.84}, {0.0, -0.96}, {-0.15, -0.92},
            {-0.19, -0.8}};

        public String key() {
            return "treble_clef";
        }

        public float[] defaultSize() {
            return new float[] {17, 41, 3};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("candy.colour", this.colour);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double scaleX = hx / 0.45;
            double[][] points = new double[PATH.length][];
            double[] radii = new double[PATH.length];
            double base = Math.max(0.6, hy * 0.035);
            for (int i = 0; i < PATH.length; i++) {
                points[i] = new double[] {PATH[i][0] * scaleX, PATH[i][1] * hy, 0};
                // Thicker on the outer part of the spiral and on the long stroke down
                radii[i] = base * (i >= 4 && i <= 9 ? 1.8 : i >= 15 && i <= 18 ? 1.5 : 1);
            }
            Curve curve = new Curve(points, radii);
            double dotX = -0.13 * scaleX;
            double dotY = -0.84 * hy;
            double dotR = Math.max(1, base * 2.2);
            ShapePart part = (bx, by, bz) -> {
                if (Math.abs(bz) > hz) {
                    return null;
                }
                if (curve.at(bx, by, 0) >= 0 || sq(bx - dotX) + sq(by - dotY) <= sq(dotR)) {
                    return Part.A;
                }
                return null;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> colour(colour));
        }
    }

    // ---- Grand Piano ----

    static final class GrandPiano implements PackShape {
        final int[] colour = {9};
        boolean lidOpen = true;
        boolean autoColours = true;

        public String key() {
            return "grand_piano";
        }

        public float[] defaultSize() {
            return new float[] {23, 21, 29};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.lidOpen = toggle("music.lid_open", this.lidOpen, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("music.body_colour", this.colour);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double keyDepth = Math.max(2, 2 * hz * 0.16);
            double legTop = -hy + 2 * hy * 0.42;
            double caseTop = legTop + Math.max(2, 2 * hy * 0.2);
            double keyTop = legTop + (caseTop - legTop) * 0.55;
            boolean lid = this.lidOpen;
            ShapePart part = (bx, by, bz) -> {
                double front = -hz + keyDepth;
                double t = (bz - front) / (hz - front);
                // Outline of the case seen from above: straight on the left, the curved tail on the right
                double right = t < 0.3 ? hx : -hx * 0.35 + hx * 1.35 * Math.cos((t - 0.3) / 0.7 * Math.PI / 2);
                boolean inCase = t >= 0 && t <= 1 && bx >= -hx && bx <= right;
                if (inCase && by >= legTop && by <= caseTop) {
                    return Part.A;
                }
                // Lid propped open on the right side
                if (lid && inCase && by > caseTop) {
                    double lidY = caseTop + (bx + hx) * 0.55;
                    if (by <= lidY + 0.9 && by >= lidY - 0.6) {
                        return Part.A;
                    }
                }
                // Prop stick
                if (lid && Math.abs(bx - hx * 0.5) < 0.6 && Math.abs(t - 0.35) * (hz - front) < 0.6 && by > caseTop
                    && by < caseTop + (hx * 1.5) * 0.55) {
                    return Part.D;
                }
                // Keyboard sticking out in front
                if (bz < front && bz >= -hz && Math.abs(bx) <= hx - 1 && by >= legTop && by <= keyTop + 1) {
                    if (by <= keyTop) {
                        return Part.A;
                    }
                    int key = (int) Math.floor(bx + hx);
                    int note = Math.floorMod(key, 7);
                    boolean black = (note == 0 || note == 1 || note == 3 || note == 4 || note == 5) && bz > -hz + keyDepth * 0.45
                        && bx + hx - key > 0.5;
                    return black ? Part.C : Part.B;
                }
                // Three legs
                double[][] legs = {{-hx + 1.5, -hz + keyDepth + 1.5}, {hx - 1.5, -hz + keyDepth + 1.5}, {-hx + 1.5, hz - 2}};
                for (double[] leg : legs) {
                    if (by < legTop && sq(bx - leg[0]) + sq(bz - leg[1]) <= sq(Math.max(0.8, hx * 0.07))) {
                        return Part.A;
                    }
                }
                // Pedals
                if (by < -hy + 1.5 && Math.abs(bx) < 2 && Math.abs(bz - (-hz + keyDepth + 1)) < 1) {
                    return Part.E;
                }
                return null;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.WHITE_CONCRETE);
                case C -> state(colour == 9 ? Blocks.BLACK_WOOL : Blocks.BLACK_CONCRETE);
                case D, E -> state(Blocks.GOLD_BLOCK);
                default -> colour(colour);
            });
        }
    }

    // ---- Guitar ----

    static final class Guitar implements PackShape {
        final int[] colour = {8};
        boolean autoColours = true;

        public String key() {
            return "guitar";
        }

        public float[] defaultSize() {
            return new float[] {17, 41, 5};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("music.body_colour", this.colour);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double lower = Math.min(hx, hy * 0.24);
            double lowerY = -hy + lower;
            double upper = lower * 0.76;
            double upperY = lowerY + lower * 1.25;
            double neck = Math.max(0.8, hx * 0.13);
            double headLength = Math.max(3, hy * 0.16);
            double bodyTop = upperY + upper * 0.85;
            ShapePart part = (bx, by, bz) -> {
                boolean body = sq(bx / lower) + sq((by - lowerY) / lower) <= 1 || sq(bx / upper) + sq((by - upperY) / upper) <= 1
                    || Math.abs(bx) < upper * 0.9 && by > lowerY && by < upperY;
                if (body && Math.abs(bz) <= hz) {
                    // Sound hole and bridge on the front
                    if (bz > hz - 1) {
                        if (sq(bx) + sq(by - (upperY - upper * 0.2)) <= sq(upper * 0.38)) {
                            return Part.C;
                        }
                        if (Math.abs(by - (lowerY - lower * 0.15)) < 0.8 && Math.abs(bx) < lower * 0.45) {
                            return Part.C;
                        }
                    }
                    return Part.A;
                }
                if (Math.abs(bx) <= neck && by >= bodyTop - 1 && by <= hy - headLength && bz >= 0 && bz <= hz) {
                    double fret = (by - bodyTop) % Math.max(2, hy * 0.08);
                    return bz > hz - 1 && fret < 0.5 ? Part.E : Part.B;
                }
                if (Math.abs(bx) <= neck * 1.6 && by > hy - headLength && bz >= 0 && bz <= hz) {
                    return Part.D;
                }
                // Tuning pegs
                if (Math.abs(bx) <= neck * 1.6 + 1.2 && by > hy - headLength && bz >= 0 && bz <= Math.min(hz, 1)
                    && Math.floorMod((int) Math.floor(by), 2) == 0 && Math.abs(bx) > neck * 1.6) {
                    return Part.E;
                }
                return null;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.BROWN_CONCRETE);
                case C -> state(Blocks.BLACK_CONCRETE);
                case D -> state(Blocks.BROWN_TERRACOTTA);
                case E -> state(Blocks.LIGHT_GRAY_CONCRETE);
                default -> colour == 8 ? state(Blocks.ORANGE_TERRACOTTA) : colour(colour);
            });
        }
    }

    // ---- Drum ----

    static final class Drum implements PackShape {
        final int[] colour = {1};
        boolean sticks = true;
        boolean autoColours = true;

        public String key() {
            return "drum";
        }

        public float[] defaultSize() {
            return new float[] {19, 15, 19};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.sticks = toggle("music.sticks", this.sticks, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("music.body_colour", this.colour);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            boolean sticks = this.sticks;
            double top = sticks ? hy - Math.max(1.5, hy * 0.2) : hy;
            double stick = Math.max(0.5, Math.min(hx, hz) * 0.05);
            ShapePart part = (bx, by, bz) -> {
                double r = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double rb = r * Math.min(hx, hz);
                if (by <= top && r <= 1) {
                    double fromTop = top - by;
                    double fromBottom = by + hy;
                    if (fromTop < 1 && rb < Math.min(hx, hz) - 1) {
                        return Part.B;
                    }
                    if (fromTop < 1.6 || fromBottom < 1.6) {
                        return Part.C;
                    }
                    // Zig zag cords between the hoops
                    if (rb > Math.min(hx, hz) - 1) {
                        double angle = Math.atan2(bz, bx) / (2 * Math.PI) * 10;
                        double tri = Math.abs(angle - Math.floor(angle) - 0.5) * 2;
                        double y = -hy + 1.6 + tri * (top - 1.6 - (-hy + 1.6));
                        if (Math.abs(by - y) < 0.7) {
                            return Part.D;
                        }
                    }
                    return Part.A;
                }
                if (sticks && by > top) {
                    // Two crossed sticks lying on the head
                    for (int s = -1; s <= 1; s += 2) {
                        double a = s * 0.5;
                        double lx = bx * Math.cos(a) + bz * Math.sin(a);
                        double lz = -bx * Math.sin(a) + bz * Math.cos(a);
                        double y = top + stick + 0.3 + (lx + hx) / (2 * hx) * (hy - top - stick * 2);
                        if (Math.abs(lx) < hx * 0.9 && sq(lz) + sq(by - y) <= sq(stick + 0.3)) {
                            return Part.E;
                        }
                    }
                }
                return null;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.WHITE_CONCRETE);
                case C -> state(Blocks.GOLD_BLOCK);
                case D -> state(Blocks.WHITE_WOOL);
                case E -> state(Blocks.SMOOTH_SANDSTONE);
                default -> colour(colour);
            });
        }
    }

    // ---- Speaker ----

    static final class Speaker implements PackShape {
        final int[] colour = {9};
        boolean autoColours = true;

        public String key() {
            return "speaker";
        }

        public float[] defaultSize() {
            return new float[] {15, 23, 11};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("music.body_colour", this.colour);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double woofer = Math.min(hx - 1, hy * 0.42);
            double wooferY = -hy + 1 + woofer;
            double tweeter = Math.max(1, woofer * 0.38);
            double tweeterY = Math.min(hy - 1 - tweeter, wooferY + woofer + tweeter + 1);
            double depth = Math.max(1, Math.min(hz, woofer * 0.4));
            ShapePart part = (bx, by, bz) -> {
                if (Math.abs(bx) > hx || Math.abs(by) > hy || Math.abs(bz) > hz) {
                    return null;
                }
                double fromFront = bz + hz;
                for (int i = 0; i < 2; i++) {
                    double radius = i == 0 ? woofer : tweeter;
                    double cy = i == 0 ? wooferY : tweeterY;
                    double r = Math.sqrt(sq(bx) + sq(by - cy)) / radius;
                    if (r <= 1) {
                        double recess = depth * (1 - r) * (i == 0 ? 1 : 0.5);
                        if (fromFront < recess) {
                            return null;
                        }
                        if (fromFront < recess + 1) {
                            return r > 0.85 ? Part.B : r < 0.25 ? Part.D : Part.C;
                        }
                    }
                }
                return Part.A;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.GRAY_CONCRETE);
                case C -> state(Blocks.BLACK_WOOL);
                case D -> state(Blocks.LIGHT_GRAY_CONCRETE);
                default -> colour(colour);
            });
        }
    }

    // ---- Vinyl Record ----

    static final class VinylRecord implements PackShape {
        final int[] label = {1};
        boolean standing = false;
        boolean autoColours = true;

        public String key() {
            return "vinyl_record";
        }

        public float[] defaultSize() {
            return new float[] {31, 1, 31};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.standing = toggle("music.standing", this.standing, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("music.label_colour", this.label);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            boolean standing = this.standing;
            ShapePart part = (bx, by, bz) -> {
                double u = bx / hx;
                double v = standing ? by / hy : bz / hz;
                double r = Math.sqrt(u * u + v * v);
                double radius = standing ? Math.min(hx, hy) : Math.min(hx, hz);
                double rb = r * radius;
                if (r > 1 || rb < 0.8) {
                    return null;
                }
                if (r < 0.33) {
                    return Part.B;
                }
                return Math.floorMod((int) Math.floor(rb), 2) == 0 ? Part.A : Part.C;
            };
            int label = this.label[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> colour(label);
                case C -> state(Blocks.BLACK_TERRACOTTA);
                default -> state(Blocks.BLACK_CONCRETE);
            });
        }
    }

    // ---- Microphone ----

    static final class Microphone implements PackShape {
        boolean stand = true;
        boolean autoColours = true;

        public String key() {
            return "microphone";
        }

        public float[] defaultSize() {
            return new float[] {11, 35, 11};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.stand = toggle("music.stand", this.stand, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double head = Math.min(hx, hz) * 0.75;
            boolean stand = this.stand;
            double headY = hy - head;
            double handleTop = headY - head * 0.6;
            double handleBottom = stand ? headY - head * 3 : -hy;
            ShapePart part = (bx, by, bz) -> {
                double rho = Math.sqrt(bx * bx + bz * bz);
                if (sq(rho) + sq(by - headY) <= sq(head)) {
                    // Mesh grille
                    boolean grid = Math.floorMod((int) Math.floor(bx + by), 2) == 0 ^ Math.floorMod((int) Math.floor(bz - by), 2) == 0;
                    return grid ? Part.B : Part.C;
                }
                if (Math.abs(by - handleTop) < 0.7 && rho <= head * 0.7) {
                    return Part.D;
                }
                if (by < handleTop && by >= handleBottom && rho <= head * 0.55 * (0.7 + 0.3 * (by - handleBottom) / (handleTop - handleBottom))) {
                    return Part.A;
                }
                if (stand) {
                    if (by < handleBottom && rho <= Math.max(0.6, head * 0.18)) {
                        return Part.E;
                    }
                    if (by < -hy + 1.2 && rho <= Math.min(hx, hz)) {
                        return Part.A;
                    }
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.LIGHT_GRAY_CONCRETE);
                case C -> state(Blocks.GRAY_CONCRETE);
                case D -> state(Blocks.GOLD_BLOCK);
                case E -> state(Blocks.GRAY_CONCRETE);
                default -> state(Blocks.BLACK_CONCRETE);
            });
        }
    }

    // ---- Headphones ----

    static final class Headphones implements PackShape {
        final int[] colour = {1};
        boolean autoColours = true;

        public String key() {
            return "headphones";
        }

        public float[] defaultSize() {
            return new float[] {25, 25, 9};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("music.body_colour", this.colour);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double cupWidth = Math.max(2, hx * 0.25);
            double cupRadius = Math.min(hz, hy * 0.35);
            double cupY = -hy + cupRadius;
            double bandRadius = hx - cupWidth / 2;
            double bandThick = Math.max(0.8, hx * 0.08);
            double bandCentreY = cupY;
            double bandHeight = hy - bandCentreY - bandThick;
            ShapePart part = (bx, by, bz) -> {
                // Ear cups on both sides, cushions facing in
                double side = Math.abs(bx);
                if (side >= hx - cupWidth && side <= hx && sq(by - cupY) + sq(bz) <= sq(cupRadius)) {
                    return side < hx - cupWidth + Math.max(1, cupWidth * 0.35) ? Part.B : Part.A;
                }
                // Headband: half an ellipse over the top
                if (by >= bandCentreY && Math.abs(bz) <= Math.max(1, hz * 0.45)) {
                    double e = Math.sqrt(sq(bx / bandRadius) + sq((by - bandCentreY) / bandHeight));
                    if (Math.abs(e - 1) * Math.min(bandRadius, bandHeight) <= bandThick) {
                        return by > hy - bandThick * 2.5 && Math.abs(bz) <= hz * 0.45 ? Part.C : Part.A;
                    }
                }
                return null;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.BLACK_WOOL);
                case C -> state(Blocks.GRAY_WOOL);
                default -> colour(colour);
            });
        }
    }
}
