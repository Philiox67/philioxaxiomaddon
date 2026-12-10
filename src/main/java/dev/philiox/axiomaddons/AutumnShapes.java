package dev.philiox.axiomaddons;

import dev.philiox.axiomaddons.ExtraShapes.ShapeDefinition;
import dev.philiox.axiomaddons.FunShapes.Part;
import dev.philiox.axiomaddons.FunShapes.ShapePart;
import dev.philiox.axiomaddons.ShapePack.PackShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

import static dev.philiox.axiomaddons.ShapePack.header;
import static dev.philiox.axiomaddons.ShapePack.slider;
import static dev.philiox.axiomaddons.ShapePack.sq;
import static dev.philiox.axiomaddons.SweetShapes.hash;
import static dev.philiox.axiomaddons.SweetShapes.state;
import static dev.philiox.axiomaddons.SweetShapes.toggle;

/**
 * Autumn shapes: Maple Leaf, Acorn, Pine Cone, Leaf Pile, Hay Bales, Autumn Tree and Scarecrow. The leaf colours
 * come from one autumn palette: mixed, red, orange or yellow.
 */
final class AutumnShapes {

    private AutumnShapes() {
    }

    static List<PackShape> all() {
        return List.of(new MapleLeaf(), new Acorn(), new PineCone(), new LeafPile(), new HayBales(), new AutumnTree(),
            new Scarecrow());
    }

    static final String[] TINT_KEYS = {"mixed", "red", "orange", "yellow"};

    static boolean tintCombo(int[] value) {
        String[] keys = new String[TINT_KEYS.length];
        for (int i = 0; i < keys.length; i++) {
            keys[i] = "philioxaxiomaddons.autumn.tint." + TINT_KEYS[i];
        }
        return ExtraShapes.combo("philioxaxiomaddons.autumn.tint", value, keys);
    }

    /** An autumn leaf colour; value 0..1 picks inside the palette. */
    static BlockState leafColour(int tint, double value) {
        Block[] blocks = switch (tint) {
            case 1 -> new Block[] {Blocks.RED_CONCRETE, Blocks.RED_TERRACOTTA, Blocks.RED_WOOL};
            case 2 -> new Block[] {Blocks.ORANGE_CONCRETE, Blocks.ORANGE_TERRACOTTA, Blocks.ORANGE_WOOL};
            case 3 -> new Block[] {Blocks.YELLOW_CONCRETE, Blocks.YELLOW_TERRACOTTA, Blocks.YELLOW_WOOL};
            default -> new Block[] {Blocks.RED_WOOL, Blocks.ORANGE_WOOL, Blocks.ORANGE_TERRACOTTA, Blocks.YELLOW_WOOL,
                Blocks.RED_TERRACOTTA, Blocks.BROWN_TERRACOTTA};
        };
        return state(blocks[Math.min(blocks.length - 1, (int) (Math.clamp(value, 0, 0.999) * blocks.length))]);
    }

    /** Colours a block from its part and its position in blocks. */
    interface Paint {
        BlockState at(Part part, double bx, double by, double bz);
    }

    static ShapeDefinition paint(ShapePart part, double hx, double hy, double hz, boolean colours, Paint paint) {
        ShapeDefinition definition = ShapeDefinition.simple((x, y, z) ->
            ShapePack.inBox(x, y, z) && part.at(x * hx, y * hy, z * hz) != null);
        if (!colours) {
            return definition;
        }
        return definition.withMaterial((x, y, z) -> {
            Part p = part.at(x * hx, y * hy, z * hz);
            return p == null ? null : paint.at(p, x * hx, y * hy, z * hz);
        });
    }

    // ---- Maple Leaf ----

    static final class MapleLeaf implements PackShape {
        final int[] tint = {0};
        boolean autoColours = true;

        public String key() {
            return "maple_leaf";
        }

        public float[] defaultSize() {
            return new float[] {25, 27, 1};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= tintCombo(this.tint);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double centreY = -hy + 2 * hy * 0.4;
            double radius = Math.min(hx, hy * 1.2);
            ShapePart part = (bx, by, bz) -> {
                if (Math.abs(bz) > hz) {
                    return null;
                }
                double dx = bx;
                double dy = by - centreY;
                double angle = Math.atan2(dx, dy);
                double r = Math.sqrt(dx * dx + dy * dy);
                // Five pointed lobes with jagged edges, the middle one longest, nothing straight down
                double a = Math.abs(angle);
                double lobes = Math.pow(Math.abs(Math.cos(angle * 2.5)), 0.6);
                double length = (0.5 + 0.5 * lobes) * (a < 0.6 ? 1 : a < 1.9 ? 0.85 : 0.55);
                length += 0.07 * Math.abs(Math.sin(angle * 18));
                if (a > 2.6) {
                    length = 0.2;
                }
                if (r <= length * radius && by <= hy) {
                    // Veins from the middle to the lobe tips
                    double vein = Math.abs(Math.sin(angle * 2.5));
                    return vein < 0.08 && r > 1 ? Part.B : Part.A;
                }
                // Stem
                if (by < centreY && by > -hy && Math.abs(bx + (centreY - by) * 0.15) < 0.6) {
                    return Part.B;
                }
                return null;
            };
            int tint = this.tint[0];
            return paint(part, hx, hy, hz, this.autoColours, (p, x, y, z) -> p == Part.B ? state(Blocks.BROWN_TERRACOTTA)
                : tint == 0 ? state(y > centreY + radius * 0.3 ? Blocks.YELLOW_CONCRETE : y > centreY - radius * 0.1 ? Blocks.ORANGE_CONCRETE : Blocks.RED_CONCRETE)
                : leafColour(tint, 0));
        }
    }

    // ---- Acorn ----

    static final class Acorn implements PackShape {
        boolean autoColours = true;

        public String key() {
            return "acorn";
        }

        public float[] defaultSize() {
            return new float[] {13, 19, 13};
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
            double capY = -hy + 2 * hy * 0.6;
            double stemTop = hy;
            ShapePart part = (bx, by, bz) -> {
                double rho = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double y = (by + hy) / (2 * hy);
                // Nut: round at the top, pointed at the bottom
                double t = (by + hy) / (capY + hy);
                if (t >= 0 && t <= 1.05) {
                    double radius = 0.82 * Math.pow(Math.sin(Math.min(1, t) * Math.PI / 2), 0.8);
                    if (rho <= radius) {
                        return Part.A;
                    }
                }
                // Scaly cup over the top
                double capH = (by - capY) / (hy * 0.45);
                if (capH >= 0 && capH <= 1 && rho <= Math.sqrt(Math.max(0, 1 - capH * capH))) {
                    boolean scale = Math.floorMod((int) Math.floor(bx + by * 0.5) + (int) Math.floor(bz - by * 0.5), 2) == 0;
                    return scale ? Part.B : Part.C;
                }
                if (by > capY && by <= stemTop && sq(bx) + sq(bz) <= 0.8 && y > 0.85) {
                    return Part.C;
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.BROWN_TERRACOTTA);
                case C -> state(Blocks.BROWN_CONCRETE);
                default -> state(Blocks.ORANGE_TERRACOTTA);
            });
        }
    }

    // ---- Pine Cone ----

    static final class PineCone implements PackShape {
        boolean autoColours = true;

        public String key() {
            return "pine_cone";
        }

        public float[] defaultSize() {
            return new float[] {13, 21, 13};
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
            ShapePart part = (bx, by, bz) -> {
                double rho = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double t = (by + hy) / (2 * hy);
                double base = Math.sin(Math.pow(t, 0.8) * Math.PI) * (1 - t * 0.35);
                // Scales on a spiral: the edge bulges out on every scale
                double angle = Math.atan2(bz, bx) / (2 * Math.PI);
                double u = angle * 8 + t * 6;
                double v = angle * 5 - t * 9;
                double bump = (Math.abs(u - Math.floor(u) - 0.5) + Math.abs(v - Math.floor(v) - 0.5));
                double radius = base * (0.8 + 0.25 * (1 - bump));
                if (rho > radius) {
                    return null;
                }
                return bump > 0.75 && rho > radius - 1.4 / Math.min(hx, hz) ? Part.B : Part.A;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> p == Part.B ? state(Blocks.SPRUCE_PLANKS) : state(Blocks.BROWN_TERRACOTTA));
        }
    }

    // ---- Leaf Pile ----

    static final class LeafPile implements PackShape {
        final int[] tint = {0};
        final int[] variant = {1};
        boolean autoColours = true;

        public String key() {
            return "leaf_pile";
        }

        public float[] defaultSize() {
            return new float[] {21, 9, 21};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("crystal.variant", this.variant, 1, 99);
            if (this.autoColours) {
                changed[0] |= tintCombo(this.tint);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            long seed = this.variant[0] * 7919L;
            ShapePart part = (bx, by, bz) -> {
                double nx = bx / hx;
                double nz = bz / hz;
                double r = Math.sqrt(nx * nx + nz * nz);
                double height = Math.pow(Math.max(0, 1 - r), 0.7) * (0.8 + 0.2 * ShapePack.noise(nx * 3, 0, nz * 3, seed))
                    + 0.08 * ShapePack.noise(bx * 0.6, 0, bz * 0.6, seed + 1);
                return (by + hy) / (2 * hy) <= height ? Part.A : null;
            };
            int tint = this.tint[0];
            return paint(part, hx, hy, hz, this.autoColours, (p, x, y, z) -> leafColour(tint, hash(x, y, z)));
        }
    }

    // ---- Hay Bales ----

    static final class HayBales implements PackShape {
        final int[] rows = {3};
        boolean autoColours = true;

        public String key() {
            return "hay_bales";
        }

        public float[] defaultSize() {
            return new float[] {17, 9, 7};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("autumn.rows", this.rows, 1, 6);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            int rows = this.rows[0];
            double rowHeight = 2 * hy / rows;
            ShapePart part = (bx, by, bz) -> {
                if (Math.abs(bz) > hz) {
                    return null;
                }
                double y = by + hy;
                int row = Math.min(rows - 1, (int) Math.floor(y / rowHeight));
                // Every row is one bale narrower: a pyramid
                int bales = rows - row;
                double baleWidth = 2 * hx / rows;
                double width = bales * baleWidth;
                double x = bx + width / 2;
                if (x < 0 || x > width) {
                    return null;
                }
                double inBale = x - Math.floor(x / baleWidth) * baleWidth;
                // Twine around every bale
                if (Math.abs(inBale - baleWidth / 3) < 0.5 || Math.abs(inBale - baleWidth * 2 / 3) < 0.5) {
                    return Part.B;
                }
                return Part.A;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> p == Part.B ? state(Blocks.BROWN_TERRACOTTA) : state(Blocks.HAY_BLOCK));
        }
    }

    // ---- Autumn Tree ----

    static final class AutumnTree implements PackShape {
        final int[] tint = {0};
        final int[] variant = {1};
        final float[] crown = {0.62f};
        boolean autoColours = true;

        public String key() {
            return "autumn_tree";
        }

        public float[] defaultSize() {
            return new float[] {25, 31, 25};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("candy.crown", this.crown, 0.35f, 0.8f);
            changed[0] |= slider("crystal.variant", this.variant, 1, 99);
            if (this.autoColours) {
                changed[0] |= tintCombo(this.tint);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            long seed = this.variant[0] * 7919L;
            double crownHeight = 2 * hy * this.crown[0];
            double crownCentre = hy - crownHeight / 2;
            double trunk = Math.max(0.8, Math.min(hx, hz) * 0.1);
            int count = 8;
            double[][] blobs = new double[count + 1][];
            blobs[0] = new double[] {0, crownCentre, 0, 0.75};
            for (int i = 1; i <= count; i++) {
                double a = hash(i, 3, seed) * Math.PI * 2;
                double out = 0.3 + hash(i, 4, seed) * 0.35;
                blobs[i] = new double[] {Math.cos(a) * out, crownCentre + (hash(i, 5, seed) - 0.4) * crownHeight * 0.45,
                    Math.sin(a) * out, 0.38 + hash(i, 6, seed) * 0.2};
            }
            double[][] branches = new double[4][];
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + hash(i, 9, seed);
                branches[i] = new double[] {Math.cos(a), Math.sin(a)};
            }
            ShapePart part = (bx, by, bz) -> {
                for (double[] b : blobs) {
                    double dx = (bx / hx - b[0]) / b[3];
                    double dy = (by - b[1]) / (crownHeight / 2 * b[3] * 1.2);
                    double dz = (bz / hz - b[2]) / b[3];
                    double bump = 0.12 * ShapePack.noise(bx * 0.35, by * 0.35, bz * 0.35, seed);
                    if (dx * dx + dy * dy + dz * dz <= 1 + bump) {
                        return Part.C;
                    }
                }
                double rho = Math.sqrt(bx * bx + bz * bz);
                if (by <= crownCentre && rho <= trunk * (1 + Math.max(0, -by - hy + 2) * 0.4)) {
                    return Part.A;
                }
                // Branches into the crown
                for (double[] br : branches) {
                    double along = bx * br[0] + bz * br[1];
                    double off = Math.abs(-bx * br[1] + bz * br[0]);
                    double startY = crownCentre - crownHeight * 0.4;
                    if (along > 0 && along < Math.min(hx, hz) * 0.5 && off < 0.7
                        && Math.abs(by - (startY + along * 0.9)) < 0.8) {
                        return Part.A;
                    }
                }
                return null;
            };
            int tint = this.tint[0];
            return paint(part, hx, hy, hz, this.autoColours, (p, x, y, z) -> {
                if (p == Part.A) {
                    return state(Blocks.SPRUCE_LOG);
                }
                double n = ShapePack.noise(x * 0.2, y * 0.2, z * 0.2, seed + 3) * 0.5 + 0.5;
                return leafColour(tint, Math.clamp(n * 0.8 + hash(x, y, z) * 0.3, 0, 1));
            });
        }
    }

    // ---- Scarecrow ----

    static final class Scarecrow implements PackShape {
        boolean autoColours = true;

        public String key() {
            return "scarecrow";
        }

        public float[] defaultSize() {
            return new float[] {17, 27, 5};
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
            double head = Math.min(hz, hy * 0.16) + 0.5;
            double hatBrim = hy - Math.max(2, hy * 0.14);
            double headY = hatBrim - head * 0.8;
            double shoulders = headY - head - 0.5;
            double shirtBottom = shoulders - hy * 0.55;
            double post = 0.8;
            ShapePart part = (bx, by, bz) -> {
                double ax = Math.abs(bx);
                // Hat: brim and crown
                if (by >= hatBrim && by < hatBrim + 1 && ax <= head * 1.7 && Math.abs(bz) <= head * 1.4) {
                    return Part.D;
                }
                if (by >= hatBrim + 1 && by <= hy && ax <= head * 0.9 * (1 - (by - hatBrim) / (hy - hatBrim) * 0.3) && Math.abs(bz) <= head * 0.9) {
                    return Part.D;
                }
                // Pumpkin head with a face
                if (sq(bx / (head * 1.15)) + sq((by - headY) / head) + sq(bz / head) <= 1) {
                    boolean face = bz < -head + 1.2 && (Math.abs(by - headY - head * 0.25) < 0.7 && Math.abs(ax - head * 0.45) < 0.7
                        || Math.abs(by - headY + head * 0.4) < 0.6 && ax < head * 0.6);
                    return face ? Part.E : Part.A;
                }
                // Arms on the cross bar with straw hands
                if (Math.abs(by - (shoulders - 1)) <= 1.2 && Math.abs(bz) <= 1.2) {
                    if (ax > hx - 2) {
                        return Part.SNOW;
                    }
                    return Part.B;
                }
                // Shirt
                if (by <= shoulders && by >= shirtBottom && ax <= hx * 0.3 * (1 + (shoulders - by) / (shoulders - shirtBottom) * 0.3)
                    && Math.abs(bz) <= Math.max(1, hz * 0.7)) {
                    return Math.floorMod((int) Math.floor(bx) + (int) Math.floor(by), 4) < 2 ? Part.B : Part.C;
                }
                // Post into the ground
                if (by < shirtBottom + 1 && ax <= post && Math.abs(bz) <= post) {
                    return Part.STICK;
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.RED_WOOL);
                case C -> state(Blocks.BROWN_WOOL);
                case D -> state(Blocks.BROWN_TERRACOTTA);
                case E -> state(Blocks.BLACK_CONCRETE);
                case SNOW -> state(Blocks.HAY_BLOCK);
                case STICK -> state(Blocks.SPRUCE_LOG);
                default -> state(Blocks.ORANGE_CONCRETE);
            });
        }
    }
}
