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
 * Shapes for a candy world: Gumdrop, Macaron, Chocolate Bar, Layer Cake, Gingerbread House, Cinnamon Roll,
 * Marshmallow, Jelly Bean, Cotton Candy Tree and Frosting Mountain. They work in block units like
 * {@link SweetShapes} and can colour themselves.
 */
final class CandyShapes {

    private CandyShapes() {
    }

    static List<PackShape> all() {
        return List.of(new Gumdrop(), new Macaron(), new ChocolateBar(), new LayerCake(), new GingerbreadHouse(),
            new CinnamonRoll(), new Marshmallow(), new JellyBean(), new CottonCandyTree(), new FrostingMountain());
    }

    static final String[] CAKE_KEYS = {"vanilla", "chocolate", "strawberry"};

    static boolean cakeCombo(String key, int[] value) {
        String[] keys = new String[CAKE_KEYS.length];
        for (int i = 0; i < keys.length; i++) {
            keys[i] = "philioxaxiomaddons.candy.flavour." + CAKE_KEYS[i];
        }
        return ExtraShapes.combo("philioxaxiomaddons." + key, value, keys);
    }

    static BlockState cake(int flavour) {
        return state(switch (flavour) {
            case 1 -> Blocks.BROWN_TERRACOTTA;
            case 2 -> Blocks.PINK_TERRACOTTA;
            default -> Blocks.SMOOTH_SANDSTONE;
        });
    }

    static BlockState wool(int index) {
        Block block = switch (index) {
            case 1 -> Blocks.RED_WOOL;
            case 2 -> Blocks.GREEN_WOOL;
            case 3 -> Blocks.BLUE_WOOL;
            case 4 -> Blocks.YELLOW_WOOL;
            case 5 -> Blocks.PURPLE_WOOL;
            case 6 -> Blocks.PINK_WOOL;
            case 7 -> Blocks.LIGHT_BLUE_WOOL;
            case 8 -> Blocks.ORANGE_WOOL;
            case 9 -> Blocks.BLACK_WOOL;
            default -> Blocks.WHITE_WOOL;
        };
        return block.defaultBlockState();
    }

    static BlockState glass(int index) {
        Block block = switch (index) {
            case 1 -> Blocks.RED_STAINED_GLASS;
            case 2 -> Blocks.LIME_STAINED_GLASS;
            case 3 -> Blocks.BLUE_STAINED_GLASS;
            case 4 -> Blocks.YELLOW_STAINED_GLASS;
            case 5 -> Blocks.PURPLE_STAINED_GLASS;
            case 6 -> Blocks.PINK_STAINED_GLASS;
            case 7 -> Blocks.LIGHT_BLUE_STAINED_GLASS;
            case 8 -> Blocks.ORANGE_STAINED_GLASS;
            case 9 -> Blocks.BLACK_STAINED_GLASS;
            default -> Blocks.WHITE_STAINED_GLASS;
        };
        return block.defaultBlockState();
    }

    /** One of the sprinkle colours. */
    static Part sprinkle(double bx, double by, double bz) {
        double kind = hash(bx, by + 17, bz);
        return kind < 0.33 ? Part.C : kind < 0.66 ? Part.D : Part.E;
    }

    static BlockState sprinkleBlock(Part part) {
        return state(switch (part) {
            case C -> Blocks.YELLOW_CONCRETE;
            case D -> Blocks.LIGHT_BLUE_CONCRETE;
            default -> Blocks.LIME_CONCRETE;
        });
    }

    /** True when one of the six neighbours of a block lies outside the part. */
    static boolean surface(ShapePart part, double bx, double by, double bz) {
        return part.at(bx + 1, by, bz) == null || part.at(bx - 1, by, bz) == null || part.at(bx, by + 1, bz) == null
            || part.at(bx, by - 1, bz) == null || part.at(bx, by, bz + 1) == null || part.at(bx, by, bz - 1) == null;
    }

    // ---- Gumdrop ----

    static final class Gumdrop implements PackShape {
        final int[] colour = {1};
        boolean sugar = true;
        boolean glassy = false;
        boolean autoColours = true;

        public String key() {
            return "gumdrop";
        }

        public float[] defaultSize() {
            return new float[] {13, 11, 13};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("candy.colour", this.colour);
                this.sugar = toggle("candy.sugar", this.sugar, changed);
                this.glassy = toggle("candy.glassy", this.glassy, changed);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            ShapePart body = (bx, by, bz) -> {
                double r = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double h = (by + hy) / (2 * hy);
                return r <= 1 && h >= 0 && h <= Math.pow(Math.max(0, 1 - Math.pow(r, 2.4)), 0.55) ? Part.A : null;
            };
            boolean sugar = this.sugar;
            ShapePart part = (bx, by, bz) -> {
                Part p = body.at(bx, by, bz);
                if (p != null && sugar && hash(bx, by, bz) < 0.28 && surface(body, bx, by, bz)) {
                    return Part.B;
                }
                return p;
            };
            int colour = this.colour[0];
            boolean glassy = this.glassy;
            return part.definition(hx, hy, hz, this.autoColours, p -> p == Part.B ? state(Blocks.WHITE_CONCRETE_POWDER)
                : glassy ? glass(colour) : colour(colour));
        }
    }

    // ---- Macaron ----

    static final class Macaron implements PackShape {
        final int[] shell = {6};
        final int[] filling = {0};
        boolean autoColours = true;

        public String key() {
            return "macaron";
        }

        public float[] defaultSize() {
            return new float[] {17, 11, 17};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("candy.shell_colour", this.shell);
                changed[0] |= colourCombo("candy.filling_colour", this.filling);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double fill = Math.max(0.6, hy * 0.22);
            ShapePart part = (bx, by, bz) -> {
                double r = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double a = Math.abs(by);
                if (a <= fill) {
                    return r <= 0.9 ? Part.B : null;
                }
                double h = (a - fill) / (hy - fill);
                // The ruffled foot of each shell, then a smooth dome
                double edge = h < 0.3 ? 1 + 0.04 * Math.sin(Math.atan2(bz, bx) * 18) : 1;
                return r <= edge * Math.pow(Math.max(0, 1 - Math.pow(h, 2.2)), 0.45) ? (h < 0.3 ? Part.C : Part.A) : null;
            };
            int shell = this.shell[0];
            int filling = this.filling[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> wool(filling);
                case C -> wool(shell);
                default -> colour(shell);
            });
        }
    }

    // ---- Chocolate Bar ----

    static final class ChocolateBar implements PackShape {
        final int[] piecesX = {4};
        final int[] piecesZ = {2};
        final int[] chocolate = {0};
        final int[] wrapperColour = {1};
        boolean bite = true;
        boolean wrapper = true;
        boolean autoColours = true;

        public String key() {
            return "chocolate_bar";
        }

        public float[] defaultSize() {
            return new float[] {25, 5, 13};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("candy.pieces_x", this.piecesX, 1, 10);
            changed[0] |= slider("candy.pieces_z", this.piecesZ, 1, 6);
            this.bite = toggle("candy.bite", this.bite, changed);
            this.wrapper = toggle("candy.wrapper", this.wrapper, changed);
            if (this.autoColours) {
                String[] keys = {"philioxaxiomaddons.candy.chocolate.milk", "philioxaxiomaddons.candy.chocolate.dark",
                    "philioxaxiomaddons.candy.chocolate.white"};
                changed[0] |= ExtraShapes.combo("philioxaxiomaddons.candy.chocolate", this.chocolate, keys);
                if (this.wrapper) {
                    changed[0] |= colourCombo("sweet.wrapper_colour", this.wrapperColour);
                }
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            int px = this.piecesX[0];
            int pz = this.piecesZ[0];
            boolean bite = this.bite;
            boolean wrapper = this.wrapper;
            double biteRadius = Math.min(hx, hz) * 0.55;
            ShapePart part = (bx, by, bz) -> {
                if (Math.abs(bx) > hx || Math.abs(bz) > hz || Math.abs(by) > hy) {
                    return null;
                }
                if (bite) {
                    double angle = Math.atan2(bz - hz, bx - hx);
                    double edge = biteRadius * (1 + 0.12 * Math.sin(angle * 9));
                    if (Math.sqrt(sq(bx - hx) + sq(bz - hz)) < edge) {
                        return null;
                    }
                }
                boolean wrapped = wrapper && bx < -hx * 0.25;
                if (wrapped) {
                    return Math.abs(bx + hx * 0.25) < 1 ? Part.C : Part.B;
                }
                // Grooves between the pieces on the top
                if (by > hy - 1) {
                    double ux = (bx + hx) / (2 * hx) * px;
                    double uz = (bz + hz) / (2 * hz) * pz;
                    double gx = Math.abs(ux - Math.round(ux)) * 2 * hx / px;
                    double gz = Math.abs(uz - Math.round(uz)) * 2 * hz / pz;
                    if (gx < 0.5 || gz < 0.5) {
                        return null;
                    }
                }
                return Part.A;
            };
            int chocolate = this.chocolate[0];
            int wrapperColour = this.wrapperColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> colour(wrapperColour);
                case C -> state(Blocks.GOLD_BLOCK);
                default -> state(chocolate == 1 ? Blocks.BROWN_TERRACOTTA : chocolate == 2 ? Blocks.WHITE_TERRACOTTA : Blocks.BROWN_CONCRETE);
            });
        }
    }

    // ---- Layer Cake ----

    static final class LayerCake implements PackShape {
        final int[] tiers = {3};
        final int[] flavour = {0};
        final int[] frosting = {6};
        boolean cherry = true;
        boolean autoColours = true;

        public String key() {
            return "layer_cake";
        }

        public float[] defaultSize() {
            return new float[] {25, 27, 25};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("candy.tiers", this.tiers, 1, 6);
            this.cherry = toggle("sweet.cherry", this.cherry, changed);
            if (this.autoColours) {
                changed[0] |= cakeCombo("candy.flavour", this.flavour);
                changed[0] |= colourCombo("sweet.frosting_colour", this.frosting);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            int tiers = this.tiers[0];
            boolean cherry = this.cherry;
            double cherryRadius = cherry ? Math.max(1, Math.min(hx, hz) * 0.12) : 0;
            double tierHeight = (2 * hy - cherryRadius * 1.8) / tiers;
            ShapePart part = (bx, by, bz) -> {
                double y = by + hy;
                int tier = (int) Math.floor(y / tierHeight);
                double nr = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                if (tier >= tiers) {
                    double cy = tiers * tierHeight + cherryRadius * 0.7;
                    if (cherry && sq(bx) + sq(bz) + sq(y - cy) <= sq(cherryRadius)) {
                        return Part.HAT;
                    }
                    return null;
                }
                double radius = 1 - tier * 0.7 / Math.max(1, tiers);
                if (nr > radius) {
                    return null;
                }
                double local = y - tier * tierHeight;
                double angle = Math.atan2(bz, bx);
                double drip = 1 + tierHeight * 0.35 * Math.max(0, Math.sin(angle * 11) * 0.6 + Math.sin(angle * 5 + tier) * 0.4);
                boolean edge = nr > radius - 1.5 / Math.min(hx, hz);
                if (local > tierHeight - 1 || edge && local > tierHeight - drip) {
                    return hash(bx, by, bz) < 0.06 && local > tierHeight - 1 ? CandyShapes.sprinkle(bx, by, bz) : Part.B;
                }
                // A layer of jam in the middle of every tier
                if (Math.abs(local - tierHeight / 2) < 0.5) {
                    return Part.A;
                }
                return Part.STICK;
            };
            int flavour = this.flavour[0];
            int frosting = this.frosting[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.RED_CONCRETE);
                case B -> colour(frosting);
                case HAT -> state(Blocks.RED_CONCRETE);
                case C, D, E -> sprinkleBlock(p);
                default -> cake(flavour);
            });
        }
    }

    // ---- Gingerbread House ----

    static final class GingerbreadHouse implements PackShape {
        final int[] roofColour = {6};
        boolean hollow = true;
        boolean candies = true;
        boolean autoColours = true;

        public String key() {
            return "gingerbread_house";
        }

        public float[] defaultSize() {
            return new float[] {21, 23, 17};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.hollow = toggle("candy.hollow", this.hollow, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("candy.roof_colour", this.roofColour);
                this.candies = toggle("candy.candies", this.candies, changed);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double w = Math.max(1, hx - 1);
            double d = Math.max(1, hz - 1.5);
            double wallTop = -hy + 2 * hy * 0.5;
            double rise = hy - wallTop;
            boolean hollow = this.hollow;
            boolean candies = this.candies;
            ShapePart part = (bx, by, bz) -> {
                double ax = Math.abs(bx);
                double az = Math.abs(bz);
                double roofY = wallTop + rise * (1 - az / hz);
                // Roof: a thick slab over the whole house
                if (ax <= hx && az <= hz && by <= roofY && by >= roofY - 1.8 && by >= wallTop - 1) {
                    boolean rim = az > hz - 1 || ax > hx - 1 || by > hy - 1.2;
                    if (rim) {
                        return Part.B;
                    }
                    return candies && hash(bx, by, bz) < 0.12 ? CandyShapes.sprinkle(bx, by, bz) : Part.BOX;
                }
                if (ax > w || az > d || by > roofY) {
                    return null;
                }
                // Door in the front, windows on all sides
                if (bz < -d + 1.01 && ax < 1.6 && by < -hy + Math.min(5, 2 * hy * 0.3)) {
                    return null;
                }
                double winY = -hy + (wallTop + hy) * 0.55;
                boolean window = Math.abs(by - winY) < 1.1 && (az > d - 1.01 && Math.abs(ax - w * 0.55) < 1.1
                    || ax > w - 1.01 && Math.abs(az) < 1.1);
                if (window) {
                    return Part.RIBBON;
                }
                if (hollow && ax < w - 1 && az < d - 1 && by > -hy + 1) {
                    return null;
                }
                // White icing on the corners
                boolean corner = ax > w - 1 && az > d - 1;
                return corner ? Part.B : Part.A;
            };
            int roof = this.roofColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.ORANGE_TERRACOTTA);
                case B -> state(Blocks.WHITE_CONCRETE);
                case RIBBON -> state(Blocks.YELLOW_STAINED_GLASS);
                case BOX -> colour(roof);
                default -> sprinkleBlock(p);
            });
        }
    }

    // ---- Cinnamon Roll ----

    static final class CinnamonRoll implements PackShape {
        final float[] turns = {3f};
        boolean icing = true;
        boolean autoColours = true;

        public String key() {
            return "cinnamon_roll";
        }

        public float[] defaultSize() {
            return new float[] {21, 7, 21};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("candy.turns", this.turns, 1f, 7f);
            this.icing = toggle("sweet.icing", this.icing, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double turns = this.turns[0];
            boolean icing = this.icing;
            ShapePart part = (bx, by, bz) -> {
                double r = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                double v = Math.abs(by / hy);
                if (Math.pow(r, 4) + Math.pow(v, 4) > 1) {
                    return null;
                }
                if (icing && by > hy - 1.2 && Math.sin(Math.atan2(bz, bx) * 5 + r * 9) > -0.2) {
                    return Part.C;
                }
                double angle = Math.atan2(bz, bx) / (2 * Math.PI);
                double s = r * turns - angle;
                s -= Math.floor(s);
                return s < 0.3 ? Part.B : Part.A;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.BROWN_TERRACOTTA);
                case C -> state(Blocks.WHITE_CONCRETE);
                default -> state(Blocks.SMOOTH_SANDSTONE);
            });
        }
    }

    // ---- Marshmallow ----

    static final class Marshmallow implements PackShape {
        final int[] colour = {0};
        boolean toasted = false;
        boolean autoColours = true;

        public String key() {
            return "marshmallow";
        }

        public float[] defaultSize() {
            return new float[] {11, 11, 11};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("candy.colour", this.colour);
                this.toasted = toggle("candy.toasted", this.toasted, changed);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            boolean toasted = this.toasted;
            ShapePart body = (bx, by, bz) -> {
                double r = Math.sqrt(sq(bx / hx) + sq(bz / hz));
                return Math.pow(r, 5) + Math.pow(Math.abs(by / hy), 5) <= 1 ? Part.A : null;
            };
            ShapePart part = (bx, by, bz) -> {
                Part p = body.at(bx, by, bz);
                if (p != null && toasted && by > -hy * 0.2 && surface(body, bx, by, bz)) {
                    return hash(bx, by, bz) < 0.5 ? Part.B : Part.C;
                }
                return p;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.ORANGE_TERRACOTTA);
                case C -> state(Blocks.BROWN_TERRACOTTA);
                default -> wool(colour);
            });
        }
    }

    // ---- Jelly Bean ----

    static final class JellyBean implements PackShape {
        final int[] colour = {5};
        final float[] bend = {0.5f};
        boolean speckles = true;
        boolean autoColours = true;

        public String key() {
            return "jelly_bean";
        }

        public float[] defaultSize() {
            return new float[] {17, 9, 9};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("candy.bend", this.bend, 0f, 1f);
            if (this.autoColours) {
                changed[0] |= colourCombo("candy.colour", this.colour);
                this.speckles = toggle("candy.speckles", this.speckles, changed);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double radius = Math.max(1, Math.min(hy * (1 - this.bend[0] * 0.35), hz));
            double length = Math.max(0, hx - radius);
            double bend = this.bend[0] * (hy - radius);
            boolean speckles = this.speckles;
            ShapePart part = (bx, by, bz) -> {
                double cx = Math.max(-length, Math.min(length, bx));
                double t = length == 0 ? 0 : cx / length;
                double cy = bend * (1 - t * t) - bend / 2;
                double d = Math.sqrt(sq(bx - cx) + sq(by - cy) + sq(bz / hz * radius));
                if (d > radius) {
                    return null;
                }
                return speckles && d > radius - 1.2 && hash(bx, by, bz) < 0.1 ? Part.B : Part.A;
            };
            int colour = this.colour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> p == Part.B ? state(Blocks.WHITE_CONCRETE) : colour(colour));
        }
    }

    // ---- Cotton Candy Tree ----

    static final class CottonCandyTree implements PackShape {
        final int[] colourA = {6};
        final int[] colourB = {7};
        final float[] crown = {0.55f};
        final int[] puffs = {7};
        final int[] variant = {1};
        boolean autoColours = true;

        public String key() {
            return "cotton_candy_tree";
        }

        public float[] defaultSize() {
            return new float[] {21, 31, 21};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("candy.crown", this.crown, 0.3f, 0.8f);
            changed[0] |= slider("candy.puffs", this.puffs, 1, 14);
            changed[0] |= slider("crystal.variant", this.variant, 1, 99);
            if (this.autoColours) {
                changed[0] |= colourCombo("fun.stripe_a", this.colourA);
                changed[0] |= colourCombo("fun.stripe_b", this.colourB);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double crownHeight = 2 * hy * this.crown[0];
            double crownCentre = hy - crownHeight / 2;
            double trunk = Math.max(0.7, Math.min(hx, hz) * 0.1);
            int count = this.puffs[0];
            long seed = this.variant[0] * 7919L;
            double[][] puffs = new double[count + 1][4];
            puffs[0] = new double[] {0, crownCentre, 0, 1};
            for (int i = 1; i <= count; i++) {
                double angle = hash(i, 3, seed) * Math.PI * 2;
                double out = 0.35 + hash(i, 4, seed) * 0.35;
                puffs[i] = new double[] {Math.cos(angle) * out, crownCentre + (hash(i, 5, seed) - 0.5) * crownHeight * 0.5,
                    Math.sin(angle) * out, 0.4 + hash(i, 6, seed) * 0.25};
            }
            ShapePart part = (bx, by, bz) -> {
                double ex = hx;
                double ez = hz;
                double ey = crownHeight / 2;
                for (double[] p : puffs) {
                    double s = p[3] * (p == puffs[0] ? 0.75 : 1);
                    double dx = (bx / ex - p[0]) / s;
                    double dy = (by - p[1]) / (ey * s * 1.3);
                    double dz = (bz / ez - p[2]) / s;
                    double bump = 0.08 * ShapePack.noise(bx * 0.4, by * 0.4, bz * 0.4, seed);
                    if (dx * dx + dy * dy + dz * dz <= 1 + bump) {
                        return ShapePack.noise(bx * 0.18, by * 0.18, bz * 0.18, seed + 5) > 0 ? Part.C : Part.D;
                    }
                }
                if (sq(bx) + sq(bz) <= sq(trunk) && by <= crownCentre) {
                    double stripe = (by + Math.atan2(bz, bx) / (2 * Math.PI) * 4) / 4;
                    return stripe - Math.floor(stripe) < 0.5 ? Part.A : Part.B;
                }
                return null;
            };
            int a = this.colourA[0];
            int b = this.colourB[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.RED_CONCRETE);
                case B -> state(Blocks.WHITE_CONCRETE);
                case C -> wool(a);
                default -> wool(b);
            });
        }
    }

    // ---- Frosting Mountain ----

    static final class FrostingMountain implements PackShape {
        final float[] frostingLine = {0.55f};
        final int[] frosting = {0};
        final int[] variant = {1};
        boolean layers = true;
        boolean sprinkles = true;
        boolean autoColours = true;

        public String key() {
            return "frosting_mountain";
        }

        public float[] defaultSize() {
            return new float[] {49, 31, 49};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("candy.frosting_line", this.frostingLine, 0f, 1f);
            changed[0] |= slider("crystal.variant", this.variant, 1, 99);
            if (this.autoColours) {
                changed[0] |= colourCombo("sweet.frosting_colour", this.frosting);
                this.layers = toggle("candy.layers", this.layers, changed);
                this.sprinkles = toggle("sweet.sprinkles_toggle", this.sprinkles, changed);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            long seed = this.variant[0] * 7919L;
            double line = this.frostingLine[0];
            boolean layers = this.layers;
            boolean sprinkles = this.sprinkles;
            ShapePart part = (bx, by, bz) -> {
                double nx = bx / hx;
                double nz = bz / hz;
                double r = Math.sqrt(nx * nx + nz * nz);
                double height = Math.pow(Math.max(0, 1 - r), 1.3)
                    + 0.12 * ShapePack.noise(nx * 2.2, 0, nz * 2.2, seed) * (1 - r);
                double h = (by + hy) / (2 * hy);
                if (h > height || r > 1) {
                    return null;
                }
                double angle = Math.atan2(nz, nx);
                double drip = 0.12 * Math.max(0, Math.sin(angle * 13) * 0.7 + Math.sin(angle * 7 + 2) * 0.3);
                double frostingFrom = (1 - line) * 0.9 - drip;
                boolean top = h > height - 1.5 / (2 * hy);
                if (h > frostingFrom && (top || h > frostingFrom + 0.02 && height - h < 2.5 / (2 * hy))) {
                    return sprinkles && top && hash(bx, by, bz) < 0.08 ? CandyShapes.sprinkle(bx, by, bz) : Part.B;
                }
                if (!layers) {
                    return Part.A;
                }
                int band = (int) Math.floor((by + hy + 2 * ShapePack.noise(nx * 3, 0, nz * 3, seed + 9)) / 3);
                return switch (Math.floorMod(band, 3)) {
                    case 0 -> Part.A;
                    case 1 -> Part.STICK;
                    default -> Part.SNOW;
                };
            };
            int frosting = this.frosting[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> colour(frosting);
                case C, D, E -> sprinkleBlock(p);
                case STICK -> state(Blocks.PINK_TERRACOTTA);
                case SNOW -> state(Blocks.SMOOTH_SANDSTONE);
                default -> state(Blocks.BROWN_TERRACOTTA);
            });
        }
    }
}
