package dev.philiox.axiomaddons;

import dev.philiox.axiomaddons.ExtraShapes.ShapeDefinition;
import dev.philiox.axiomaddons.FunShapes.Part;
import dev.philiox.axiomaddons.FunShapes.ShapePart;
import dev.philiox.axiomaddons.ShapePack.PackShape;
import imgui.moulberry92.ImGui;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

import static dev.philiox.axiomaddons.FunShapes.checkbox;
import static dev.philiox.axiomaddons.FunShapes.colour;
import static dev.philiox.axiomaddons.FunShapes.colourCombo;
import static dev.philiox.axiomaddons.FunShapes.insideSegments;
import static dev.philiox.axiomaddons.FunShapes.segment;
import static dev.philiox.axiomaddons.ShapePack.header;
import static dev.philiox.axiomaddons.ShapePack.slider;
import static dev.philiox.axiomaddons.ShapePack.sq;
import static dev.philiox.axiomaddons.ShapePack.t;

/**
 * Lollipop, Ice Cream, Cupcake, Donut, Wrapped Candy, Party Balloon, Potion, Rocket, Cactus, Sword, Cherries
 * and Crown. Like {@link FunShapes} they work in block units and can colour themselves.
 */
final class SweetShapes {

    private SweetShapes() {
    }

    static List<PackShape> all() {
        return List.of(new Lollipop(), new IceCream(), new Cupcake(), new Donut(), new WrappedCandy(),
            new PartyBalloon(), new Potion(), new Rocket(), new Cactus(), new Sword(), new Cherries(), new Crown());
    }

    // ---- Helpers ----

    /** Deterministic 0..1 value per block, used for sprinkles. */
    static double hash(double x, double y, double z) {
        long h = (long) Math.floor(x) * 73856093L ^ (long) Math.floor(y) * 19349663L ^ (long) Math.floor(z) * 83492791L;
        h = (h ^ (h >>> 13)) * 0x5bd1e995L;
        h ^= h >>> 15;
        return (h & 0xFFFF) / 65535.0;
    }

    static boolean toggle(String key, boolean value, boolean[] changed) {
        if (checkbox(key, value)) {
            changed[0] = true;
            return !value;
        }
        return value;
    }

    static BlockState state(net.minecraft.world.level.block.Block block) {
        return block.defaultBlockState();
    }

    // ---- Lollipop ----

    static final class Lollipop implements PackShape {
        final int[] colourA = {1};
        final int[] colourB = {0};
        final int[] arms = {3};
        final float[] twist = {1.5f};
        final float[] stickLength = {0.45f};
        boolean round = false;
        boolean autoColours = true;

        public String key() {
            return "lollipop";
        }

        public float[] defaultSize() {
            return new float[] {21, 37, 7};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("fun.stripe_a", this.colourA);
                changed[0] |= colourCombo("fun.stripe_b", this.colourB);
            }
            changed[0] |= slider("sweet.swirl_arms", this.arms, 1, 8);
            changed[0] |= slider("fun.twist", this.twist, 0.0f, 4.0f);
            changed[0] |= slider("sweet.stick_length", this.stickLength, 0.2f, 0.7f);
            this.round = toggle("sweet.round", this.round, changed);
            ImGui.textWrapped(t("sweet.lollipop_hint"));
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double radius = Math.max(1, Math.min(hx - 0.3, hy * (1 - this.stickLength[0])));
            double centerY = hy - radius;
            double depth = this.round ? radius : Math.max(0.6, Math.min(hz, radius * 0.35));
            double stick = Math.max(0.6, radius * 0.1);
            int arms = this.arms[0];
            double twist = this.twist[0];
            boolean round = this.round;

            ShapePart part = (bx, by, bz) -> {
                double dy = by - centerY;
                double r = Math.sqrt(bx * bx + dy * dy);
                boolean inCandy = round
                    ? r * r + bz * bz <= radius * radius
                    : Math.pow(r / radius, 4) + sq(bz / depth) <= 1;
                if (inCandy) {
                    double angle = Math.atan2(dy, bx) / (2 * Math.PI);
                    double value = (angle * arms + r / radius * twist) % 1.0;
                    if (value < 0) {
                        value += 1;
                    }
                    return value < 0.5 ? Part.A : Part.B;
                }
                if (bx * bx + bz * bz <= stick * stick && by <= centerY) {
                    return Part.STICK;
                }
                return null;
            };
            int a = this.colourA[0];
            int b = this.colourB[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> colour(a);
                case B -> colour(b);
                default -> state(Blocks.WHITE_CONCRETE);
            });
        }
    }

    // ---- Ice Cream ----

    static final class IceCream implements PackShape {
        final int[] scoops = {3};
        final int[] scoopA = {6};
        final int[] scoopB = {0};
        final int[] scoopC = {8};
        boolean cherry = true;
        boolean autoColours = true;

        public String key() {
            return "ice_cream";
        }

        public float[] defaultSize() {
            return new float[] {15, 37, 15};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("sweet.scoops", this.scoops, 1, 3);
            if (this.autoColours) {
                changed[0] |= colourCombo("sweet.scoop_1", this.scoopA);
                if (this.scoops[0] >= 2) {
                    changed[0] |= colourCombo("sweet.scoop_2", this.scoopB);
                }
                if (this.scoops[0] >= 3) {
                    changed[0] |= colourCombo("sweet.scoop_3", this.scoopC);
                }
            }
            this.cherry = toggle("sweet.cherry", this.cherry, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            int count = this.scoops[0];
            boolean cherry = this.cherry;

            // Layout in units of the cone radius, then scaled to fit the height
            double coneHeight = 1.7;
            double[] scoopRadius = new double[count];
            double[] scoopY = new double[count];
            double top = coneHeight;
            for (int i = 0; i < count; i++) {
                scoopRadius[i] = 1.1 * Math.pow(0.88, i);
                scoopY[i] = i == 0 ? coneHeight + scoopRadius[0] * 0.3 : scoopY[i - 1] + (scoopRadius[i - 1] + scoopRadius[i]) * 0.62;
                top = scoopY[i] + scoopRadius[i];
            }
            double cherryRadius = 0.28;
            if (cherry) {
                top += cherryRadius * 1.6;
            }
            double unit = Math.min(Math.min(hx, hz) / 1.12, 2 * hy / top);
            double coneTop = -hy + coneHeight * unit;
            double cone = unit;
            double cherryY = -hy + (top - cherryRadius) * unit;

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                if (cherry && sq(bx) + sq(by - cherryY) + sq(bz) <= sq(cherryRadius * unit)) {
                    return Part.RIBBON;
                }
                for (int i = count - 1; i >= 0; i--) {
                    double y = -hy + scoopY[i] * unit;
                    double r = scoopRadius[i] * unit;
                    // Little drips around the lower edge of each scoop
                    double drip = by < y ? 0.12 * r * Math.max(0, Math.sin(Math.atan2(bz, bx) * 7)) : 0;
                    if (radial * radial + sq((by - y) / (1 + drip / r)) <= r * r) {
                        return i == 0 ? Part.C : i == 1 ? Part.D : Part.E;
                    }
                }
                if (by >= -hy && by <= coneTop && radial <= cone * (by + hy) / (coneTop + hy)) {
                    double angle = Math.atan2(bz, bx) * cone;
                    boolean line = Math.floorMod((int) Math.floor((angle + by) / 2.5), 2) == 0
                        && Math.floorMod((int) Math.floor((angle - by) / 2.5), 2) == 0;
                    return line ? Part.B : Part.A;
                }
                return null;
            };
            int c = this.scoopA[0];
            int d = this.scoopB[0];
            int e = this.scoopC[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.ORANGE_TERRACOTTA);
                case B -> state(Blocks.BROWN_TERRACOTTA);
                case C -> colour(c);
                case D -> colour(d);
                case E -> colour(e);
                default -> state(Blocks.RED_CONCRETE);
            });
        }
    }

    // ---- Cupcake ----

    static final class Cupcake implements PackShape {
        final int[] wrapperColour = {3};
        final int[] frostingColour = {6};
        final float[] sprinkles = {0.12f};
        boolean cherry = true;
        boolean autoColours = true;

        public String key() {
            return "cupcake";
        }

        public float[] defaultSize() {
            return new float[] {19, 23, 19};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("sweet.wrapper_colour", this.wrapperColour);
                changed[0] |= colourCombo("sweet.frosting_colour", this.frostingColour);
                changed[0] |= slider("sweet.sprinkles", this.sprinkles, 0.0f, 0.4f);
            }
            this.cherry = toggle("sweet.cherry", this.cherry, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double topRadius = Math.max(1.5, Math.min(hx, hz) / 1.1);
            double bottomRadius = topRadius * 0.75;
            double cherryRadius = this.cherry ? Math.max(1, topRadius * 0.22) : 0;
            double wrapperTop = -hy + 2 * hy * 0.42;
            double frostingHeight = hy - wrapperTop - cherryRadius * 1.5;
            double cherryY = hy - cherryRadius;
            boolean cherry = this.cherry;
            double sprinkleChance = this.sprinkles[0];

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                double angle = Math.atan2(bz, bx);
                if (cherry && sq(bx) + sq(by - cherryY) + sq(bz) <= cherryRadius * cherryRadius) {
                    return Part.RIBBON;
                }
                if (by >= -hy && by < wrapperTop) {
                    double radius = bottomRadius + (topRadius - bottomRadius) * (by + hy) / (wrapperTop + hy);
                    double ridges = Math.cos(angle * Math.max(8, Math.round(topRadius * 2))) > 0 ? 0 : 0.6;
                    return radial <= radius - ridges ? Part.BOX : null;
                }
                if (by >= wrapperTop && frostingHeight > 0) {
                    double h = (by - wrapperTop) / frostingHeight;
                    if (h > 1) {
                        return null;
                    }
                    // Swirl of rings that get smaller towards the top
                    double rings = 0.82 + 0.18 * Math.abs(Math.sin(Math.PI * h * 3 + angle / 2));
                    double radius = topRadius * 1.08 * Math.pow(1 - h, 0.7) * rings;
                    if (radial <= radius) {
                        if (radial > radius - 1.2 && hash(bx, by, bz) < sprinkleChance) {
                            double kind = hash(bx + 31, by, bz);
                            return kind < 0.33 ? Part.C : kind < 0.66 ? Part.D : Part.E;
                        }
                        return Part.A;
                    }
                }
                return null;
            };
            int wrapper = this.wrapperColour[0];
            int frosting = this.frostingColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case BOX -> colour(wrapper);
                case A -> colour(frosting);
                case C -> state(Blocks.YELLOW_CONCRETE);
                case D -> state(Blocks.LIGHT_BLUE_CONCRETE);
                case E -> state(Blocks.LIME_CONCRETE);
                default -> state(Blocks.RED_CONCRETE);
            });
        }
    }

    // ---- Donut ----

    static final class Donut implements PackShape {
        final float[] thickness = {0.35f};
        final int[] icingColour = {6};
        boolean icing = true;
        boolean sprinkles = true;
        boolean autoColours = true;

        public String key() {
            return "donut";
        }

        public float[] defaultSize() {
            return new float[] {25, 9, 25};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("sweet.thickness", this.thickness, 0.2f, 0.48f);
            this.icing = toggle("sweet.icing", this.icing, changed);
            if (this.autoColours && this.icing) {
                changed[0] |= colourCombo("sweet.icing_colour", this.icingColour);
                this.sprinkles = toggle("sweet.sprinkles_toggle", this.sprinkles, changed);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double outer = Math.min(hx, hz);
            double tube = Math.max(1, Math.min(hy, outer * this.thickness[0]));
            double ring = outer - tube;
            boolean icing = this.icing;
            boolean sprinkles = this.sprinkles;

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                double fromTube = Math.sqrt(sq(radial - ring) + by * by);
                if (fromTube > tube) {
                    return null;
                }
                if (icing) {
                    double angle = Math.atan2(bz, bx);
                    double drip = 0.45 * tube * Math.max(0, (Math.sin(angle * 7) + Math.sin(angle * 3 + 1)) / 2);
                    if (by > -drip) {
                        if (sprinkles && fromTube > tube - 1.2 && by > 0 && hash(bx, by, bz) < 0.1) {
                            double kind = hash(bx, by + 17, bz);
                            return kind < 0.33 ? Part.C : kind < 0.66 ? Part.D : Part.E;
                        }
                        return Part.B;
                    }
                }
                return Part.A;
            };
            int icingColour = this.icingColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> colour(icingColour);
                case C -> state(Blocks.YELLOW_CONCRETE);
                case D -> state(Blocks.LIGHT_BLUE_CONCRETE);
                case E -> state(Blocks.WHITE_CONCRETE);
                default -> state(Blocks.ORANGE_TERRACOTTA);
            });
        }
    }

    // ---- Wrapped Candy ----

    static final class WrappedCandy implements PackShape {
        final int[] colourA = {1};
        final int[] colourB = {0};
        boolean stripes = true;
        boolean autoColours = true;

        public String key() {
            return "wrapped_candy";
        }

        public float[] defaultSize() {
            return new float[] {31, 11, 11};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("fun.stripe_a", this.colourA);
                changed[0] |= colourCombo("fun.stripe_b", this.colourB);
                this.stripes = toggle("sweet.stripes", this.stripes, changed);
            }
            ImGui.textWrapped(t("sweet.candy_hint"));
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double body = hx * 0.42;
            double radius = Math.min(hy, hz);
            double neck = body * 0.95;
            boolean stripes = this.stripes;

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(by * by + bz * bz);
                double angle = Math.atan2(bz, by);
                if (sq(bx / body) + sq(radial / radius) <= 1) {
                    if (!stripes) {
                        return Part.A;
                    }
                    double value = (bx + angle / (2 * Math.PI) * 6) / 3.0;
                    return Math.floorMod((int) Math.floor(value), 2) == 0 ? Part.A : Part.B;
                }
                double ax = Math.abs(bx);
                if (ax >= neck && ax <= hx) {
                    double t = (ax - neck) / (hx - neck);
                    double flare = radius * (0.22 + 0.78 * Math.pow(t, 1.3));
                    double ruffle = 0.85 + 0.15 * Math.sin(angle * 6 + t * 4);
                    return radial <= Math.max(0.6, flare * ruffle) ? Part.B : null;
                }
                return null;
            };
            int a = this.colourA[0];
            int b = this.colourB[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> colour(p == Part.A ? a : b));
        }
    }

    // ---- Party Balloon ----

    static final class PartyBalloon implements PackShape {
        final int[] balloonColour = {1};
        final float[] stringLength = {0.4f};
        boolean string = true;
        boolean autoColours = true;

        public String key() {
            return "party_balloon";
        }

        public float[] defaultSize() {
            return new float[] {15, 37, 15};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("sweet.balloon_colour", this.balloonColour);
            }
            this.string = toggle("sweet.string", this.string, changed);
            if (this.string) {
                changed[0] |= slider("sweet.string_length", this.stringLength, 0.1f, 0.7f);
            }
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double stringPart = this.string ? this.stringLength[0] : 0.06;
            double balloonHeight = 2 * hy * (1 - stringPart);
            double ry = balloonHeight / 2 * 0.92;
            double rx = Math.min(Math.min(hx, hz) / 1.15, ry * 0.85);
            double centerY = hy - ry;
            double knotTop = centerY - ry * 0.96;
            double knotBottom = knotTop - Math.max(1, ry * 0.12);
            boolean string = this.string;

            List<double[]> segments = new ArrayList<>();
            double previousX = 0;
            double previousY = knotBottom;
            for (int i = 1; i <= 12; i++) {
                double t = i / 12.0;
                double y = knotBottom + (-hy - knotBottom) * t;
                double x = Math.sin(t * Math.PI * 2) * rx * 0.35;
                segments.add(segment(previousX, previousY, 0, x, y, 0, 0.5, 0.5));
                previousX = x;
                previousY = y;
            }

            ShapePart part = (bx, by, bz) -> {
                double v = (by - centerY) / ry;
                double width = rx * (1 + 0.12 * v);
                if (v >= -1 && v <= 1 && (bx * bx + bz * bz) / (width * width) + v * v <= 1) {
                    return Part.A;
                }
                if (by <= knotTop && by >= knotBottom) {
                    double t = (knotTop - by) / (knotTop - knotBottom);
                    if (Math.sqrt(bx * bx + bz * bz) <= Math.max(0.6, rx * 0.16 * (0.4 + t))) {
                        return Part.A;
                    }
                }
                if (string && insideSegments(bx, by, bz, segments)) {
                    return Part.STICK;
                }
                return null;
            };
            int balloon = this.balloonColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> p == Part.A ? colour(balloon) : state(Blocks.WHITE_WOOL));
        }
    }

    // ---- Potion ----

    static final class Potion implements PackShape {
        final int[] liquidColour = {5};
        final float[] level = {0.6f};
        boolean cork = true;
        boolean autoColours = true;

        public String key() {
            return "potion";
        }

        public float[] defaultSize() {
            return new float[] {17, 27, 17};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("sweet.liquid_colour", this.liquidColour);
            }
            changed[0] |= slider("sweet.liquid_level", this.level, 0.0f, 1.0f);
            this.cork = toggle("sweet.cork", this.cork, changed);
            ImGui.textWrapped(t("sweet.potion_hint"));
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double body = Math.max(2, Math.min(Math.min(hx, hz) - 0.3, hy * 0.7));
            double bodyY = -hy + body;
            double neck = Math.max(1.5, body * 0.35);
            double corkHeight = this.cork ? Math.max(1, body * 0.3) : 0;
            double neckTop = hy - corkHeight;
            double liquidTop = bodyY - body + 2 * body * this.level[0];
            boolean cork = this.cork;

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                double fromCenter = Math.sqrt(radial * radial + sq(by - bodyY));
                boolean inNeck = by >= bodyY && by <= neckTop && radial <= neck;
                if (cork && by > neckTop && radial <= neck - 0.4) {
                    return Part.STICK;
                }
                boolean inBody = fromCenter <= body;
                if (!inBody && !inNeck) {
                    return null;
                }
                boolean shell = inBody && fromCenter > body - 1 && !(inNeck && radial < neck - 1)
                    || inNeck && !inBody && radial > neck - 1;
                if (shell) {
                    return Part.A;
                }
                return by <= liquidTop ? Part.B : null;
            };
            int liquid = this.liquidColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.GLASS);
                case B -> colour(liquid);
                default -> state(Blocks.STRIPPED_SPRUCE_WOOD);
            });
        }
    }

    // ---- Rocket ----

    static final class Rocket implements PackShape {
        final int[] fins = {4};
        final int[] accentColour = {1};
        boolean flame = true;
        boolean window = true;
        boolean autoColours = true;

        public String key() {
            return "rocket";
        }

        public float[] defaultSize() {
            return new float[] {19, 45, 19};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                changed[0] |= colourCombo("sweet.accent_colour", this.accentColour);
            }
            changed[0] |= slider("sweet.fins", this.fins, 2, 6);
            this.window = toggle("sweet.window", this.window, changed);
            this.flame = toggle("sweet.flame", this.flame, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double outer = Math.min(hx, hz) - 0.3;
            double body = Math.max(1.5, outer * 0.45);
            double flameHeight = this.flame ? 2 * hy * 0.16 : 0;
            double bottom = -hy + flameHeight;
            double noseHeight = Math.min(body * 2.4, (hy - bottom) * 0.4);
            double noseStart = hy - noseHeight;
            double finHeight = (noseStart - bottom) * 0.38;
            double finThickness = Math.max(0.5, body * 0.12);
            double windowY = bottom + (noseStart - bottom) * 0.68;
            double windowRadius = Math.max(1, body * 0.38);
            int fins = this.fins[0];
            boolean flame = this.flame;
            boolean window = this.window;

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                if (by >= noseStart && by <= hy) {
                    double t = (by - noseStart) / noseHeight;
                    return radial <= body * Math.pow(Math.cos(t * Math.PI / 2), 0.7) ? Part.B : null;
                }
                if (by >= bottom && by < noseStart && radial <= body) {
                    if (window && bz > 0 && sq(bx) + sq(by - windowY) <= windowRadius * windowRadius && radial > body - 1.5) {
                        return sq(bx) + sq(by - windowY) > sq(windowRadius - 1) ? Part.D : Part.C;
                    }
                    return Math.abs(by - (noseStart - body * 0.35)) < Math.max(0.6, body * 0.15) ? Part.B : Part.A;
                }
                if (radial > body - 0.5 && radial <= outer) {
                    double angle = Math.atan2(bz, bx);
                    double step = 2 * Math.PI / fins;
                    double nearest = Math.round(angle / step) * step;
                    double perpendicular = radial * Math.abs(Math.sin(angle - nearest));
                    double out = (radial - body) / Math.max(0.1, outer - body);
                    double finTop = bottom + finHeight * (1 - out * 0.55);
                    double finBottom = bottom - finHeight * 0.25 * out;
                    if (perpendicular <= finThickness && Math.cos(angle - nearest) > 0 && by <= finTop && by >= finBottom) {
                        return Part.B;
                    }
                }
                if (flame && by < bottom && by >= -hy) {
                    double t = (bottom - by) / flameHeight;
                    double radius = body * 0.75 * (1 - t);
                    if (radial <= radius) {
                        return radial <= radius * 0.5 ? Part.E : Part.RIBBON;
                    }
                }
                return null;
            };
            int accent = this.accentColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> colour(accent);
                case C -> state(Blocks.LIGHT_BLUE_STAINED_GLASS);
                case D -> state(Blocks.LIGHT_GRAY_CONCRETE);
                case E -> state(Blocks.YELLOW_CONCRETE);
                case RIBBON -> state(Blocks.ORANGE_CONCRETE);
                default -> state(Blocks.WHITE_CONCRETE);
            });
        }
    }

    // ---- Cactus ----

    static final class Cactus implements PackShape {
        final int[] arms = {2};
        final float[] thickness = {0.22f};
        boolean flower = true;
        boolean autoColours = true;

        public String key() {
            return "cactus";
        }

        public float[] defaultSize() {
            return new float[] {23, 33, 23};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("sweet.arms", this.arms, 0, 4);
            changed[0] |= slider("sweet.thickness", this.thickness, 0.12f, 0.35f);
            this.flower = toggle("sweet.flower", this.flower, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double outer = Math.min(hx, hz);
            double trunk = Math.max(1, outer * this.thickness[0] * 1.4);
            double arm = Math.max(0.8, trunk * 0.7);
            double flowerRadius = this.flower ? Math.max(1, trunk * 0.5) : 0;
            double trunkTop = hy - trunk - flowerRadius * 0.8;
            boolean flower = this.flower;

            List<double[]> segments = new ArrayList<>();
            segments.add(segment(0, -hy - trunk, 0, 0, trunkTop, 0, trunk, trunk));
            int count = this.arms[0];
            for (int i = 0; i < count; i++) {
                double angle = i * 2 * Math.PI / Math.max(1, count) + 0.6;
                double startY = -hy + 2 * hy * (i % 2 == 0 ? 0.3 : 0.45);
                double reach = Math.max(trunk + arm, outer - arm - 0.3);
                double ax = Math.cos(angle) * reach;
                double az = Math.sin(angle) * reach;
                double up = Math.min(2 * hy * 0.3, trunkTop - startY - arm);
                segments.add(segment(0, startY, 0, ax, startY, az, arm, arm));
                segments.add(segment(ax, startY, az, ax, startY + Math.max(0, up), az, arm, arm));
            }

            ShapePart part = (bx, by, bz) -> {
                if (flower && sq(bx) + sq(by - (trunkTop + trunk)) + sq(bz) <= flowerRadius * flowerRadius) {
                    return sq(bx) + sq(by - (trunkTop + trunk)) + sq(bz) <= sq(flowerRadius * 0.45) ? Part.E : Part.D;
                }
                if (!insideSegments(bx, by, bz, segments)) {
                    return null;
                }
                double angle = Math.atan2(bz, bx) / (2 * Math.PI) * 10;
                return angle - Math.floor(angle) < 0.25 ? Part.B : Part.A;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.GREEN_TERRACOTTA);
                case D -> state(Blocks.PINK_CONCRETE);
                case E -> state(Blocks.YELLOW_CONCRETE);
                default -> state(Blocks.GREEN_CONCRETE);
            });
        }
    }

    // ---- Sword ----

    static final class Sword implements PackShape {
        static final String[] MATERIAL_KEYS = {"iron", "diamond", "gold", "netherite", "amethyst"};
        final int[] material = {1};
        final float[] bladeWidth = {0.32f};
        boolean autoColours = true;

        public String key() {
            return "sword";
        }

        public float[] defaultSize() {
            return new float[] {15, 49, 5};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                String[] keys = new String[MATERIAL_KEYS.length];
                for (int i = 0; i < keys.length; i++) {
                    keys[i] = "philioxaxiomaddons.sweet.blade." + MATERIAL_KEYS[i];
                }
                changed[0] |= ExtraShapes.combo("philioxaxiomaddons.sweet.blade", this.material, keys);
            }
            changed[0] |= slider("sweet.blade_width", this.bladeWidth, 0.15f, 0.5f);
            ImGui.textWrapped(t("sweet.sword_hint"));
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double height = 2 * hy;
            double pommelY = -hy + height * 0.03;
            double gripTop = -hy + height * 0.2;
            double guardTop = gripTop + Math.max(1, height * 0.045);
            double blade = Math.max(1, hx * this.bladeWidth[0] * 2);
            double grip = Math.max(0.6, blade * 0.35);
            double depth = Math.max(0.5, Math.min(hz, blade * 0.35));
            double pommel = Math.max(1, blade * 0.55);

            ShapePart part = (bx, by, bz) -> {
                if (sq(bx) + sq(by - pommelY) + sq(bz) <= pommel * pommel) {
                    return Part.B;
                }
                if (by > pommelY && by < gripTop && bx * bx + bz * bz <= grip * grip) {
                    return Part.C;
                }
                if (by >= gripTop && by < guardTop && Math.abs(bz) <= Math.max(0.6, depth * 1.2)) {
                    // Guard bends up a little at the ends
                    double bend = sq(bx / hx) * (guardTop - gripTop);
                    return by >= gripTop + bend * 0.5 || Math.abs(bx) < hx * 0.5 ? Part.B : null;
                }
                if (by >= guardTop && by <= hy) {
                    double t = (by - guardTop) / (hy - guardTop);
                    double width = t > 0.85 ? blade * (1 - t) / 0.15 : blade;
                    if (Math.abs(bx) <= Math.max(0.5, width) && Math.abs(bz) <= depth * (1 - Math.abs(bx) / (blade + 0.5)) + 0.5) {
                        return Math.abs(bx) < Math.max(0.5, blade * 0.18) && t < 0.8 ? Part.D : Part.A;
                    }
                }
                return null;
            };
            int material = this.material[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> switch (material) {
                    case 1 -> state(Blocks.DIAMOND_BLOCK);
                    case 2 -> state(Blocks.GOLD_BLOCK);
                    case 3 -> state(Blocks.NETHERITE_BLOCK);
                    case 4 -> state(Blocks.AMETHYST_BLOCK);
                    default -> state(Blocks.IRON_BLOCK);
                };
                case D -> switch (material) {
                    case 1 -> state(Blocks.LIGHT_BLUE_CONCRETE);
                    case 2 -> state(Blocks.YELLOW_CONCRETE);
                    case 3 -> state(Blocks.BLACKSTONE);
                    case 4 -> state(Blocks.PURPLE_CONCRETE);
                    default -> state(Blocks.LIGHT_GRAY_CONCRETE);
                };
                case B -> state(Blocks.GOLD_BLOCK);
                default -> state(Blocks.DARK_OAK_WOOD);
            });
        }
    }

    // ---- Cherries ----

    static final class Cherries implements PackShape {
        boolean leaf = true;
        boolean autoColours = true;

        public String key() {
            return "cherries";
        }

        public float[] defaultSize() {
            return new float[] {23, 27, 11};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            this.leaf = toggle("sweet.leaf", this.leaf, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double cherry = Math.max(1, Math.min(Math.min(hx * 0.48, hz), hy * 0.4));
            double cherryX = hx - cherry;
            double cherryY = -hy + cherry;
            double stem = Math.max(0.5, cherry * 0.12);
            double topY = hy - stem;
            boolean leaf = this.leaf;

            List<double[]> segments = new ArrayList<>();
            for (int side = -1; side <= 1; side += 2) {
                double previousX = side * cherryX * 0.9;
                double previousY = cherryY + cherry * 0.85;
                for (int i = 1; i <= 10; i++) {
                    double t = i / 10.0;
                    // Quadratic curve that bends outwards and meets at the top
                    double control = side * cherryX * 0.8;
                    double x = (1 - t) * (1 - t) * side * cherryX * 0.9 + 2 * (1 - t) * t * control;
                    double y = (1 - t) * (1 - t) * (cherryY + cherry * 0.85) + 2 * (1 - t) * t * (topY * 0.6) + t * t * topY;
                    segments.add(segment(previousX, previousY, 0, x, y, 0, stem, stem));
                    previousX = x;
                    previousY = y;
                }
            }

            double leafX = hx * 0.35;
            double leafY = topY - cherry * 0.5;
            double cos = Math.cos(-0.5);
            double sin = Math.sin(-0.5);

            ShapePart part = (bx, by, bz) -> {
                for (int side = -1; side <= 1; side += 2) {
                    if (sq(bx - side * cherryX) + sq(by - cherryY) + sq(bz) <= cherry * cherry) {
                        return Part.A;
                    }
                }
                if (insideSegments(bx, by, bz, segments)) {
                    return Part.B;
                }
                if (leaf) {
                    double lx = bx - leafX;
                    double ly = by - leafY;
                    double u = lx * cos - ly * sin;
                    double v = lx * sin + ly * cos;
                    if (sq(u / (cherry * 0.9)) + sq(v / (cherry * 0.32)) + sq(bz / Math.max(0.6, cherry * 0.15)) <= 1) {
                        return Part.C;
                    }
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.RED_CONCRETE);
                case B -> state(Blocks.GREEN_TERRACOTTA);
                default -> state(Blocks.LIME_CONCRETE);
            });
        }
    }

    // ---- Crown ----

    static final class Crown implements PackShape {
        final int[] points = {5};
        final float[] spikeHeight = {0.55f};
        boolean gems = true;
        boolean balls = true;
        boolean autoColours = true;

        public String key() {
            return "crown";
        }

        public float[] defaultSize() {
            return new float[] {23, 17, 23};
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= slider("sweet.points", this.points, 3, 12);
            changed[0] |= slider("sweet.spike_height", this.spikeHeight, 0.2f, 0.8f);
            this.balls = toggle("sweet.balls", this.balls, changed);
            this.gems = toggle("sweet.gems", this.gems, changed);
            return changed[0];
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double outer = Math.min(hx, hz) - 0.3;
            double wall = Math.max(1, outer * 0.14);
            double ballRadius = this.balls ? Math.max(0.8, outer * 0.12) : 0;
            double spikes = (2 * hy - ballRadius * 2) * this.spikeHeight[0];
            double bandTop = hy - ballRadius * 2 - spikes;
            double bandMid = (-hy + bandTop) / 2;
            double gemRadius = Math.max(0.8, Math.min(outer * 0.12, (bandTop + hy) * 0.3));
            int count = this.points[0];
            boolean gems = this.gems;
            boolean balls = this.balls;
            double ringRadius = outer - wall / 2;

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                double angle = Math.atan2(bz, bx);
                double step = 2 * Math.PI / count;
                int index = (int) Math.round(angle / step);
                double nearest = index * step;
                if (balls) {
                    double cx = Math.cos(nearest) * ringRadius;
                    double cz = Math.sin(nearest) * ringRadius;
                    if (sq(bx - cx) + sq(by - (bandTop + spikes + ballRadius * 0.7)) + sq(bz - cz) <= ballRadius * ballRadius) {
                        return Part.B;
                    }
                }
                if (gems && radial > outer - 1.5) {
                    double cx = Math.cos(nearest) * outer;
                    double cz = Math.sin(nearest) * outer;
                    if (sq(bx - cx) + sq(by - bandMid) + sq(bz - cz) <= gemRadius * gemRadius) {
                        int kind = Math.floorMod(index, 3);
                        return kind == 0 ? Part.C : kind == 1 ? Part.D : Part.E;
                    }
                }
                if (radial > outer || radial < outer - wall || by < -hy) {
                    return null;
                }
                if (by <= bandTop) {
                    return Part.A;
                }
                double phase = Math.abs(angle - nearest) / (step / 2);
                return by - bandTop <= spikes * (1 - phase) ? Part.A : null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> state(Blocks.WHITE_CONCRETE);
                case C -> state(Blocks.RED_CONCRETE);
                case D -> state(Blocks.BLUE_CONCRETE);
                case E -> state(Blocks.EMERALD_BLOCK);
                default -> state(Blocks.GOLD_BLOCK);
            });
        }
    }

}
