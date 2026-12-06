package dev.philiox.axiomaddons;

import dev.philiox.axiomaddons.ExtraShapes.ShapeDefinition;
import dev.philiox.axiomaddons.FunShapes.Part;
import dev.philiox.axiomaddons.FunShapes.ShapePart;
import dev.philiox.axiomaddons.ShapePack.PackShape;
import imgui.moulberry92.ImGui;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

import static dev.philiox.axiomaddons.FunShapes.colour;
import static dev.philiox.axiomaddons.FunShapes.colourCombo;
import static dev.philiox.axiomaddons.FunShapes.insideSegments;
import static dev.philiox.axiomaddons.FunShapes.segment;
import static dev.philiox.axiomaddons.ShapePack.header;
import static dev.philiox.axiomaddons.ShapePack.slider;
import static dev.philiox.axiomaddons.ShapePack.sq;
import static dev.philiox.axiomaddons.ShapePack.t;
import static dev.philiox.axiomaddons.SweetShapes.hash;
import static dev.philiox.axiomaddons.SweetShapes.state;
import static dev.philiox.axiomaddons.SweetShapes.toggle;

/**
 * Shapes from other themes: ocean (Fish, Starfish, Jellyfish, Lighthouse), medieval (Castle Tower, Shield, Tent,
 * Cauldron, Tombstone), space (UFO, Satellite, Meteor) and nature (Pine Tree, Palm Tree, Flower).
 * Block units like {@link FunShapes}, all of them can colour themselves.
 */
final class WorldShapes {

    private WorldShapes() {
    }

    static List<PackShape> all() {
        return List.of(new Fish(), new Starfish(), new Jellyfish(), new Lighthouse(),
            new CastleTower(), new Shield(), new Tent(), new Cauldron(), new Tombstone(),
            new Ufo(), new Satellite(), new Meteor(),
            new PineTree(), new PalmTree(), new Flower());
    }

    /** Category used by the shape picker for each key of this class. */
    static String category(String key) {
        return switch (key) {
            case "fish", "starfish", "jellyfish", "lighthouse" -> "ocean";
            case "ufo", "satellite", "meteor" -> "space";
            case "pine_tree", "palm_tree", "flower" -> "nature";
            default -> "medieval";
        };
    }

    // ---- Helpers ----

    static BlockState glass(int index) {
        Block block = switch (index) {
            case 1 -> Blocks.RED_STAINED_GLASS;
            case 2 -> Blocks.GREEN_STAINED_GLASS;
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

    static BlockState leaves(Block block) {
        return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    /** Base class with the auto colour checkbox, which every shape here has. */
    abstract static class Coloured implements PackShape {
        boolean autoColours = true;

        abstract float[] size();

        /** Options below the auto colour checkbox. */
        abstract boolean options(boolean[] changed);

        public float[] defaultSize() {
            return this.size();
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            changed[0] |= this.options(changed);
            return changed[0];
        }
    }

    // ---- Fish ----

    static final class Fish extends Coloured {
        final int[] bodyColour = {8};
        boolean stripes = true;

        public String key() {
            return "fish";
        }

        float[] size() {
            return new float[] {33, 19, 9};
        }

        boolean options(boolean[] changed) {
            boolean c = false;
            if (this.autoColours) {
                c = colourCombo("world.body_colour", this.bodyColour);
                this.stripes = toggle("sweet.stripes", this.stripes, changed);
            }
            ImGui.textWrapped(t("world.fish_hint"));
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double a = hx * 0.6;
            double b = hy * 0.62;
            double c = hz * 0.95;
            double cx = hx * 0.08;
            double tailStart = cx - a * 0.8;
            double tailLength = tailStart + hx;
            double eye = Math.max(0.6, b * 0.14);
            boolean stripes = this.stripes;

            ShapePart part = (bx, by, bz) -> {
                double body = sq((bx - cx) / a) + sq(by / b) + sq(bz / c);
                if (body <= 1) {
                    if (sq(bx - (cx + a * 0.6)) + sq(by - b * 0.2) + sq(Math.abs(bz) - c * 0.6) <= eye * eye) {
                        return Part.C;
                    }
                    if (stripes && (Math.abs(bx - (cx + a * 0.4)) < a * 0.09 || Math.abs(bx - (cx - a * 0.2)) < a * 0.11)) {
                        return Part.B;
                    }
                    return Part.A;
                }
                // Tail fan, widening towards the end
                if (bx < tailStart && bx >= -hx && Math.abs(bz) <= Math.max(0.5, c * 0.2)) {
                    double t = (tailStart - bx) / tailLength;
                    if (Math.abs(by) <= hy * (0.15 + 0.85 * t) && !(t > 0.75 && Math.abs(by) < hy * (t - 0.75) * 1.6)) {
                        return Part.D;
                    }
                }
                // Dorsal and belly fin
                double along = Math.abs(bx - cx);
                if (along < a * 0.45 && Math.abs(bz) <= 0.6) {
                    if (by > 0 && by <= b + (a * 0.45 - along) * 0.7) {
                        return Part.D;
                    }
                    if (by < 0 && along < a * 0.2 && by >= -b - (a * 0.2 - along) * 0.6) {
                        return Part.D;
                    }
                }
                return null;
            };
            int bodyColour = this.bodyColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A, D -> colour(bodyColour);
                case B -> state(Blocks.WHITE_CONCRETE);
                default -> state(Blocks.BLACK_CONCRETE);
            });
        }
    }

    // ---- Starfish ----

    static final class Starfish extends Coloured {
        final int[] arms = {5};
        final int[] bodyColour = {8};
        boolean dots = true;

        public String key() {
            return "starfish";
        }

        float[] size() {
            return new float[] {25, 5, 25};
        }

        boolean options(boolean[] changed) {
            boolean c = slider("world.arms", this.arms, 3, 9);
            if (this.autoColours) {
                c |= colourCombo("world.body_colour", this.bodyColour);
                this.dots = toggle("world.dots", this.dots, changed);
            }
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            int arms = this.arms[0];
            double period = 2 * Math.PI / arms;
            boolean dots = this.dots;

            ShapePart part = (bx, by, bz) -> {
                double u = bx / hx;
                double v = bz / hz;
                double r = Math.sqrt(u * u + v * v);
                double angle = Math.atan2(v, u) % period;
                if (angle < 0) {
                    angle += period;
                }
                double phi = Math.min(angle, period - angle);
                // Arm width shrinks towards the tip, rounded tips
                double width = 0.36 * (1 - r) + 0.06;
                if (r > 1 || r * Math.sin(phi) > width) {
                    return null;
                }
                // Highest in the middle, lower towards the tips and the arm edges
                double edge = r * Math.sin(phi) / width;
                double height = 2 * hy * (1 - r * 0.8) * (1 - edge * edge * 0.5);
                if (by < -hy || by > -hy + Math.max(1, height)) {
                    return null;
                }
                if (dots && hash(bx * 0.7, by, bz * 0.7) < 0.12) {
                    return Part.B;
                }
                return Part.A;
            };
            int bodyColour = this.bodyColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> p == Part.A ? colour(bodyColour) : state(Blocks.WHITE_CONCRETE));
        }
    }

    // ---- Jellyfish ----

    static final class Jellyfish extends Coloured {
        final int[] colour = {6};
        final int[] tentacles = {8};
        boolean glass = true;

        public String key() {
            return "jellyfish";
        }

        float[] size() {
            return new float[] {19, 31, 19};
        }

        boolean options(boolean[] changed) {
            boolean c = slider("world.tentacles", this.tentacles, 3, 16);
            if (this.autoColours) {
                c |= colourCombo("world.body_colour", this.colour);
                this.glass = toggle("world.see_through", this.glass, changed);
            }
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double radius = Math.min(hx, hz) - 0.3;
            double domeHeight = Math.min(radius * 0.9, 2 * hy * 0.4);
            double domeBase = hy - domeHeight;
            int count = this.tentacles[0];

            List<double[]> segments = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                double angle = i * 2 * Math.PI / count;
                double ring = radius * (i % 2 == 0 ? 0.65 : 0.4);
                double length = (domeBase + hy) * (i % 2 == 0 ? 1.0 : 0.75);
                double previousX = Math.cos(angle) * ring;
                double previousZ = Math.sin(angle) * ring;
                double previousY = domeBase + 0.5;
                for (int s = 1; s <= 10; s++) {
                    double t = s / 10.0;
                    double y = domeBase - length * t;
                    double wobble = Math.sin(t * Math.PI * 3 + i) * radius * 0.12;
                    double x = Math.cos(angle) * (ring + wobble);
                    double z = Math.sin(angle) * (ring + wobble);
                    segments.add(segment(previousX, previousY, previousZ, x, y, z, 0.6, 0.5));
                    previousX = x;
                    previousY = y;
                    previousZ = z;
                }
            }

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                if (by >= domeBase) {
                    double angle = Math.atan2(bz, bx);
                    double scallop = 1 - 0.08 * Math.abs(Math.sin(angle * 6));
                    if (sq(radial / (radius * scallop)) + sq((by - domeBase) / domeHeight) <= 1) {
                        // Darker inner core
                        return sq(radial / (radius * 0.45)) + sq((by - domeBase) / (domeHeight * 0.6)) <= 1 ? Part.B : Part.A;
                    }
                    return null;
                }
                return insideSegments(bx, by, bz, segments) ? Part.C : null;
            };
            int colour = this.colour[0];
            boolean glass = this.glass;
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> glass ? glass(colour) : colour(colour);
                case B -> colour(colour);
                default -> glass ? glass(colour) : state(Blocks.WHITE_CONCRETE);
            });
        }
    }

    // ---- Lighthouse ----

    static final class Lighthouse extends Coloured {
        final int[] stripeColour = {1};
        final float[] stripeHeight = {4f};

        public String key() {
            return "lighthouse";
        }

        float[] size() {
            return new float[] {15, 49, 15};
        }

        boolean options(boolean[] changed) {
            boolean c = false;
            if (this.autoColours) {
                c = colourCombo("world.stripe_colour", this.stripeColour);
            }
            return c | slider("world.stripe_height", this.stripeHeight, 1f, 10f);
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double outer = Math.min(hx, hz) - 0.3;
            double baseRadius = outer * 0.75;
            double topRadius = baseRadius * 0.62;
            double towerTop = -hy + 2 * hy * 0.7;
            double gallery = towerTop + 1;
            double lanternTop = gallery + Math.max(3, 2 * hy * 0.12);
            double lanternRadius = Math.max(1.5, topRadius * 0.8);
            double stripe = Math.max(1, this.stripeHeight[0]);

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                if (by >= -hy && by < towerTop) {
                    double radius = baseRadius + (topRadius - baseRadius) * (by + hy) / (towerTop + hy);
                    if (radial > radius) {
                        return null;
                    }
                    return Math.floorMod((int) Math.floor((by + hy) / stripe), 2) == 0 ? Part.A : Part.B;
                }
                if (by >= towerTop && by < gallery) {
                    return radial <= topRadius + 1.5 ? Part.E : null;
                }
                if (by >= gallery && by < lanternTop) {
                    if (radial <= lanternRadius * 0.45) {
                        return Part.D;
                    }
                    if (radial <= lanternRadius && radial > lanternRadius - 1) {
                        return Part.C;
                    }
                    // Railing on the gallery
                    return by < gallery + 1 && radial <= topRadius + 1.5 && radial > topRadius + 0.5 ? Part.E : null;
                }
                if (by >= lanternTop && by <= hy) {
                    double t = (by - lanternTop) / Math.max(1, hy - lanternTop);
                    return radial <= (lanternRadius + 0.5) * (1 - t) + 0.4 ? Part.B : null;
                }
                return null;
            };
            int stripeColour = this.stripeColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.WHITE_CONCRETE);
                case B -> colour(stripeColour);
                case C -> state(Blocks.GLASS);
                case D -> state(Blocks.SEA_LANTERN);
                default -> state(Blocks.DARK_OAK_PLANKS);
            });
        }
    }

    // ---- Castle Tower ----

    static final class CastleTower extends Coloured {
        final int[] roofColour = {3};
        boolean roof = true;
        boolean windows = true;

        public String key() {
            return "castle_tower";
        }

        float[] size() {
            return new float[] {15, 41, 15};
        }

        boolean options(boolean[] changed) {
            boolean c = false;
            this.roof = toggle("world.roof", this.roof, changed);
            this.windows = toggle("world.windows", this.windows, changed);
            if (this.autoColours && this.roof) {
                c = colourCombo("world.roof_colour", this.roofColour);
            }
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double outer = Math.min(hx, hz) - 0.3;
            double radius = outer - 1;
            double roofHeight = this.roof ? Math.min(outer * 2.2, 2 * hy * 0.35) : 0;
            double wallTop = hy - roofHeight;
            double merlonHeight = Math.max(1, outer * 0.3);
            double corbel = wallTop - merlonHeight - 1;
            boolean roof = this.roof;
            boolean windows = this.windows;
            int merlons = Math.max(4, (int) Math.round(2 * Math.PI * outer / 2.5));

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                double angle = Math.atan2(bz, bx);
                if (roof && by >= wallTop - merlonHeight && by <= hy) {
                    double t = (by - (wallTop - merlonHeight)) / (hy - (wallTop - merlonHeight));
                    if (radial <= outer * 0.95 * (1 - t) + 0.4) {
                        return Part.B;
                    }
                }
                if (by < -hy || by > wallTop) {
                    return null;
                }
                if (by >= corbel) {
                    if (radial > outer) {
                        return null;
                    }
                    if (by > wallTop - merlonHeight) {
                        boolean gap = Math.floorMod((int) Math.floor((angle + Math.PI) / (2 * Math.PI) * merlons), 2) == 1;
                        // Merlons on the outer ring, the floor of the walkway stays one block below them
                        return radial > outer - 1.2 && !gap ? Part.A : null;
                    }
                    return Part.A;
                }
                if (radial > radius) {
                    return null;
                }
                if (windows && radial > radius - 1.5) {
                    double level = (by + hy) / Math.max(4, radius * 2);
                    double inLevel = level - Math.floor(level);
                    double side = (angle + Math.PI) / (Math.PI / 2);
                    double inSide = side - Math.floor(side);
                    if (level >= 1 && inLevel > 0.3 && inLevel < 0.7 && Math.abs(inSide - 0.5) * radius * Math.PI / 2 < 0.6) {
                        return null;
                    }
                }
                return (Math.floorMod((int) Math.floor(by), 4) == 0) ? Part.C : Part.A;
            };
            int roofColour = this.roofColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case B -> colour(roofColour);
                case C -> state(Blocks.CRACKED_STONE_BRICKS);
                default -> state(Blocks.STONE_BRICKS);
            });
        }
    }

    // ---- Shield ----

    static final class Shield extends Coloured {
        static final String[] EMBLEM_KEYS = {"none", "cross", "stripe", "chevron"};
        final int[] fieldColour = {3};
        final int[] emblemColour = {4};
        final int[] emblem = {1};

        public String key() {
            return "shield";
        }

        float[] size() {
            return new float[] {19, 25, 3};
        }

        boolean options(boolean[] changed) {
            String[] keys = new String[EMBLEM_KEYS.length];
            for (int i = 0; i < keys.length; i++) {
                keys[i] = "philioxaxiomaddons.world.emblem." + EMBLEM_KEYS[i];
            }
            boolean c = ExtraShapes.combo("philioxaxiomaddons.world.emblem", this.emblem, keys);
            if (this.autoColours) {
                c |= colourCombo("world.field_colour", this.fieldColour);
                c |= colourCombo("world.emblem_colour", this.emblemColour);
            }
            ImGui.textWrapped(t("world.shield_hint"));
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            int emblem = this.emblem[0];

            ShapePart part = (bx, by, bz) -> {
                double u = bx / hx;
                double v = by / hy;
                double width = v >= -0.1 ? 1 : Math.pow(Math.max(0, Math.cos((-0.1 - v) / 0.9 * Math.PI / 2)), 0.8);
                if (Math.abs(u) > width || v > 1 || v < -1) {
                    return null;
                }
                double depth = Math.max(0.5, hz * (1 - 0.4 * u * u));
                if (Math.abs(bz) > depth) {
                    return null;
                }
                // Rim of about one block
                if ((width - Math.abs(u)) * hx < 1.1 || (1 - v) * hy < 1.1) {
                    return Part.C;
                }
                boolean onEmblem = switch (emblem) {
                    case 1 -> Math.abs(bx) < hx * 0.12 || Math.abs(by - hy * 0.15) < hy * 0.1;
                    case 2 -> Math.abs(bx + by * hx / hy * 0.8) < hx * 0.18;
                    case 3 -> Math.abs(by - (hy * 0.1 - Math.abs(bx) * hy / hx * 0.7)) < hy * 0.1;
                    default -> false;
                };
                return onEmblem ? Part.B : Part.A;
            };
            int field = this.fieldColour[0];
            int emblemColour = this.emblemColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> colour(field);
                case B -> colour(emblemColour);
                default -> state(Blocks.IRON_BLOCK);
            });
        }
    }

    // ---- Tent ----

    static final class Tent extends Coloured {
        final int[] colourA = {1};
        final int[] colourB = {0};
        boolean poles = true;

        public String key() {
            return "tent";
        }

        float[] size() {
            return new float[] {21, 11, 15};
        }

        boolean options(boolean[] changed) {
            boolean c = false;
            if (this.autoColours) {
                c |= colourCombo("fun.stripe_a", this.colourA);
                c |= colourCombo("fun.stripe_b", this.colourB);
            }
            this.poles = toggle("world.poles", this.poles, changed);
            ImGui.textWrapped(t("world.tent_hint"));
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double poleHeight = this.poles ? Math.max(1, hy * 0.25) : 0;
            double ridge = hy - poleHeight;
            double height = ridge + hy;
            boolean poles = this.poles;

            ShapePart part = (bx, by, bz) -> {
                if (poles && Math.abs(bz) < 0.6 && Math.abs(Math.abs(bx) - (hx - 0.5)) < 0.6 && by >= -hy) {
                    return Part.STICK;
                }
                if (by < -hy || by > ridge || Math.abs(bx) > hx - 1) {
                    return null;
                }
                double half = hz * (ridge - by) / height;
                double fromSide = half - Math.abs(bz);
                if (fromSide < 0) {
                    return null;
                }
                // Only the canvas, the inside stays empty; the front gets an entrance
                if (fromSide > 1.2) {
                    return null;
                }
                if (bx > hx - 2 && Math.abs(bz) < half * 0.5) {
                    return null;
                }
                return Math.floorMod((int) Math.floor(bx / 2), 2) == 0 ? Part.A : Part.B;
            };
            int a = this.colourA[0];
            int b = this.colourB[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> colour(a);
                case B -> colour(b);
                default -> state(Blocks.SPRUCE_FENCE);
            });
        }
    }

    // ---- Cauldron ----

    static final class Cauldron extends Coloured {
        final int[] liquidColour = {2};
        final float[] level = {0.75f};
        boolean bubbles = true;

        public String key() {
            return "cauldron";
        }

        float[] size() {
            return new float[] {19, 19, 19};
        }

        boolean options(boolean[] changed) {
            boolean c = false;
            if (this.autoColours) {
                c = colourCombo("sweet.liquid_colour", this.liquidColour);
            }
            c |= slider("sweet.liquid_level", this.level, 0f, 1f);
            this.bubbles = toggle("world.bubbles", this.bubbles, changed);
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double radius = Math.min(Math.min(hx, hz) - 1, hy * 0.85);
            double legHeight = Math.max(1, radius * 0.25);
            double center = -hy + legHeight + radius;
            double rimY = Math.min(center + radius * 0.5, hy - 1.5);
            double rimRing = Math.sqrt(Math.max(0, radius * radius - sq(rimY - center)));
            double liquidTop = center - radius + (rimY - (center - radius)) * this.level[0];
            boolean bubbles = this.bubbles;

            List<double[]> legs = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                double angle = i * 2 * Math.PI / 3 + 0.5;
                double x = Math.cos(angle) * radius * 0.55;
                double z = Math.sin(angle) * radius * 0.55;
                legs.add(segment(x, center - radius * 0.7, z, x * 1.2, -hy, z * 1.2, Math.max(0.6, radius * 0.12), Math.max(0.5, radius * 0.09)));
            }

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                double fromCenter = Math.sqrt(radial * radial + sq(by - center));
                if (sq(radial - rimRing) + sq(by - rimY) <= 1.0) {
                    return Part.A;
                }
                if (by <= rimY && fromCenter <= radius) {
                    if (fromCenter > radius - 1.2) {
                        return Part.A;
                    }
                    return by <= liquidTop ? Part.B : null;
                }
                if (bubbles && by > liquidTop && by < liquidTop + 2.5) {
                    for (int i = 0; i < 4; i++) {
                        double angle = i * 1.9;
                        double r = rimRing * (0.2 + 0.15 * i);
                        double size = 0.8 + 0.3 * (i % 2);
                        if (sq(bx - Math.cos(angle) * r) + sq(by - liquidTop - size * 0.8) + sq(bz - Math.sin(angle) * r) <= size * size) {
                            return Part.C;
                        }
                    }
                }
                return insideSegments(bx, by, bz, legs) ? Part.A : null;
            };
            int liquid = this.liquidColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.POLISHED_BLACKSTONE);
                case B -> colour(liquid);
                default -> glass(liquid);
            });
        }
    }

    // ---- Tombstone ----

    static final class Tombstone extends Coloured {
        boolean cross = true;
        boolean mound = true;

        public String key() {
            return "tombstone";
        }

        float[] size() {
            return new float[] {11, 15, 5};
        }

        boolean options(boolean[] changed) {
            this.cross = toggle("world.engraving", this.cross, changed);
            this.mound = toggle("world.mound", this.mound, changed);
            return false;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double baseHeight = Math.max(1, hy * 0.15);
            double stoneWidth = Math.max(1.5, hx - 1);
            double stoneDepth = Math.max(0.5, hz * 0.55);
            double archCenter = hy - stoneWidth;
            boolean cross = this.cross;
            boolean mound = this.mound;

            ShapePart part = (bx, by, bz) -> {
                if (by < -hy) {
                    return null;
                }
                if (by < -hy + baseHeight) {
                    return mound ? Part.C : Part.B;
                }
                if (Math.abs(bz) > stoneDepth || Math.abs(bx) > stoneWidth) {
                    return null;
                }
                if (by > archCenter && sq(bx) + sq(by - archCenter) > stoneWidth * stoneWidth) {
                    return null;
                }
                if (cross && bz > stoneDepth - 1) {
                    double crossY = archCenter - stoneWidth * 0.2;
                    boolean vertical = Math.abs(bx) < 0.6 && by > crossY - stoneWidth * 0.9 && by < crossY + stoneWidth * 0.6;
                    boolean horizontal = Math.abs(by - crossY) < 0.6 && Math.abs(bx) < stoneWidth * 0.45;
                    if (vertical || horizontal) {
                        return null;
                    }
                }
                return Part.A;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.POLISHED_ANDESITE);
                case B -> state(Blocks.COBBLESTONE);
                default -> state(Blocks.MOSS_BLOCK);
            });
        }
    }

    // ---- UFO ----

    static final class Ufo extends Coloured {
        final int[] domeColour = {7};
        boolean beam = true;
        boolean lights = true;

        public String key() {
            return "ufo";
        }

        float[] size() {
            return new float[] {31, 21, 31};
        }

        boolean options(boolean[] changed) {
            boolean c = false;
            if (this.autoColours) {
                c = colourCombo("world.dome_colour", this.domeColour);
            }
            this.lights = toggle("world.lights", this.lights, changed);
            this.beam = toggle("world.beam", this.beam, changed);
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double radius = Math.min(hx, hz) - 0.3;
            double beamHeight = this.beam ? 2 * hy * 0.45 : 0;
            double bodyBottom = -hy + beamHeight;
            double saucer = Math.min(radius * 0.2, (hy - bodyBottom) * 0.25);
            double center = bodyBottom + saucer;
            double dome = Math.min(radius * 0.42, hy - center);
            boolean beam = this.beam;
            boolean lights = this.lights;
            int lightCount = Math.max(6, (int) (radius * 1.2));

            ShapePart part = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                if (by >= center && sq(radial / dome) + sq((by - center) / dome) <= 1) {
                    return Part.C;
                }
                double lens = sq(radial / radius) + sq((by - center) / saucer);
                if (lens <= 1) {
                    if (lights && radial > radius - 1.6 && Math.abs(by - center) < 1) {
                        double angle = (Math.atan2(bz, bx) + Math.PI) / (2 * Math.PI) * lightCount;
                        if (angle - Math.floor(angle) < 0.4) {
                            return Part.D;
                        }
                    }
                    return radial < radius * 0.55 && by < center ? Part.B : Part.A;
                }
                if (beam && by < bodyBottom + 0.5 && by >= -hy) {
                    double t = (bodyBottom - by) / beamHeight;
                    if (radial <= radius * (0.2 + 0.4 * t)) {
                        return Part.E;
                    }
                }
                return null;
            };
            int domeColour = this.domeColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.LIGHT_GRAY_CONCRETE);
                case B -> state(Blocks.GRAY_CONCRETE);
                case C -> glass(domeColour);
                case D -> state(Blocks.GLOWSTONE);
                default -> state(Blocks.LIME_STAINED_GLASS);
            });
        }
    }

    // ---- Satellite ----

    static final class Satellite extends Coloured {
        boolean dish = true;

        public String key() {
            return "satellite";
        }

        float[] size() {
            return new float[] {41, 17, 9};
        }

        boolean options(boolean[] changed) {
            this.dish = toggle("world.dish", this.dish, changed);
            ImGui.textWrapped(t("world.satellite_hint"));
            return false;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double body = Math.max(1.5, Math.min(hz, hx * 0.15));
            double dishSize = this.dish ? Math.max(2, body * 1.2) : 0;
            double bodyTop = this.dish ? Math.min(body, hy - dishSize * 0.9) : Math.min(body, hy);
            double panelHeight = Math.max(1, Math.min(hy * 0.7, body * 1.6));
            boolean dish = this.dish;

            ShapePart part = (bx, by, bz) -> {
                double ax = Math.abs(bx);
                if (ax <= body && by >= -body && by <= bodyTop && Math.abs(bz) <= body) {
                    return Part.A;
                }
                if (ax > body && ax < body + 2 && Math.abs(by) < 0.6 && Math.abs(bz) < 0.6) {
                    return Part.B;
                }
                if (ax >= body + 2 && ax <= hx && Math.abs(by) <= panelHeight && Math.abs(bz) <= 0.5) {
                    boolean line = Math.floorMod((int) Math.floor(ax - body - 2), 4) == 3 || Math.abs(Math.abs(by) - panelHeight / 2) < 0.5;
                    return line ? Part.D : Part.C;
                }
                if (dish && by > bodyTop) {
                    double radial = Math.sqrt(bx * bx + bz * bz);
                    double dishBase = bodyTop + 1;
                    if (radial < 0.6 && by <= dishBase + dishSize * 0.5) {
                        return Part.B;
                    }
                    if (radial <= dishSize && Math.abs(by - dishBase - radial * radial / dishSize * 0.6) <= 0.7) {
                        return Part.B;
                    }
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.GOLD_BLOCK);
                case B -> state(Blocks.IRON_BLOCK);
                case C -> state(Blocks.BLUE_TERRACOTTA);
                default -> state(Blocks.BLACK_CONCRETE);
            });
        }
    }

    // ---- Meteor ----

    static final class Meteor extends Coloured {
        final float[] roughness = {0.25f};
        boolean trail = true;

        public String key() {
            return "meteor";
        }

        float[] size() {
            return new float[] {31, 31, 15};
        }

        boolean options(boolean[] changed) {
            boolean c = slider("world.roughness", this.roughness, 0f, 0.5f);
            this.trail = toggle("world.trail", this.trail, changed);
            ImGui.textWrapped(t("world.meteor_hint"));
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            boolean trail = this.trail;
            double radius = Math.min(hz, Math.min(hx, hy) * (trail ? 0.4 : 0.95));
            double cx = trail ? -hx + radius * 1.1 : 0;
            double cy = trail ? -hy + radius * 1.1 : 0;
            double rough = this.roughness[0];
            // Trail points up and to +X, away from the flight direction
            double dirX = hx - cx;
            double dirY = hy - cy;
            double length = Math.sqrt(dirX * dirX + dirY * dirY);
            double nx = dirX / length;
            double ny = dirY / length;

            ShapePart part = (bx, by, bz) -> {
                double dx = bx - cx;
                double dy = by - cy;
                double distance = Math.sqrt(dx * dx + dy * dy + bz * bz);
                double bumpy = radius * (1 + rough * ShapePack.noise(bx / 3, by / 3, bz / 3, 7));
                if (distance <= bumpy) {
                    return ShapePack.noise(bx / 2, by / 2, bz / 2, 11) > 0.45 ? Part.B : Part.A;
                }
                if (trail) {
                    double along = dx * nx + dy * ny;
                    if (along > 0 && along < length) {
                        double across = Math.sqrt(sq(dx - along * nx) + sq(dy - along * ny) + bz * bz);
                        double t = along / length;
                        double width = radius * (1 - t) * (0.85 + 0.25 * ShapePack.noise(bx / 2.5, by / 2.5, bz / 2.5, 3));
                        if (across <= width) {
                            double inner = across / Math.max(0.1, width);
                            return t < 0.3 && inner < 0.5 ? Part.E : (t < 0.65 ? Part.D : Part.C);
                        }
                    }
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> state(Blocks.BLACKSTONE);
                case B -> state(Blocks.MAGMA_BLOCK);
                case C -> state(Blocks.RED_CONCRETE);
                case D -> state(Blocks.ORANGE_CONCRETE);
                default -> state(Blocks.YELLOW_CONCRETE);
            });
        }
    }

    // ---- Pine Tree ----

    static final class PineTree extends Coloured {
        final int[] tiers = {4};
        boolean snow = true;

        public String key() {
            return "pine_tree";
        }

        float[] size() {
            return new float[] {19, 37, 19};
        }

        boolean options(boolean[] changed) {
            boolean c = slider("world.tiers", this.tiers, 2, 8);
            this.snow = toggle("world.snow", this.snow, changed);
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double outer = Math.min(hx, hz) - 0.3;
            double trunk = Math.max(0.8, outer * 0.13);
            double crownBottom = -hy + 2 * hy * 0.15;
            int tiers = this.tiers[0];
            double tierHeight = (hy - crownBottom) / (tiers * 0.7 + 0.3);
            boolean snow = this.snow;

            ShapePart leaves = (bx, by, bz) -> {
                double radial = Math.sqrt(bx * bx + bz * bz);
                for (int i = 0; i < tiers; i++) {
                    double base = crownBottom + i * tierHeight * 0.7;
                    double top = base + tierHeight;
                    if (by >= base && by <= Math.min(top, hy)) {
                        double scale = 1 - i / (double) (tiers + 1);
                        double angle = Math.atan2(bz, bx);
                        double ragged = 1 - 0.1 * Math.abs(Math.sin(angle * 5 + i));
                        if (radial <= outer * scale * ragged * (top - by) / tierHeight) {
                            return Part.A;
                        }
                    }
                }
                return null;
            };
            ShapePart part = (bx, by, bz) -> {
                if (leaves.at(bx, by, bz) != null) {
                    return snow && leaves.at(bx, by + 1, bz) == null ? Part.C : Part.A;
                }
                return bx * bx + bz * bz <= trunk * trunk && by >= -hy && by <= hy - tierHeight ? Part.B : null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> leaves(Blocks.SPRUCE_LEAVES);
                case B -> state(Blocks.SPRUCE_LOG);
                default -> state(Blocks.SNOW_BLOCK);
            });
        }
    }

    // ---- Palm Tree ----

    static final class PalmTree extends Coloured {
        final int[] fronds = {7};
        final float[] bend = {0.5f};
        boolean coconuts = true;

        public String key() {
            return "palm_tree";
        }

        float[] size() {
            return new float[] {29, 37, 29};
        }

        boolean options(boolean[] changed) {
            boolean c = slider("world.fronds", this.fronds, 4, 12);
            c |= slider("world.bend", this.bend, 0f, 1f);
            this.coconuts = toggle("world.coconuts", this.coconuts, changed);
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double outer = Math.min(hx, hz);
            double frondLength = outer * 0.75;
            double topY = hy - frondLength * 0.25;
            double topX = outer * 0.3 * this.bend[0];
            double trunk = Math.max(0.8, outer * 0.1);

            List<double[]> trunkSegments = new ArrayList<>();
            double previousX = -topX * 0.3;
            double previousY = -hy;
            for (int i = 1; i <= 10; i++) {
                double t = i / 10.0;
                double x = -topX * 0.3 + (topX * 1.3) * t * t;
                double y = -hy + (topY + hy) * t;
                trunkSegments.add(segment(previousX, previousY, 0, x, y, 0, trunk * 1.25 - trunk * 0.35 * t, trunk * 1.25 - trunk * 0.35 * t));
                previousX = x;
                previousY = y;
            }

            List<double[]> frondSegments = new ArrayList<>();
            int count = this.fronds[0];
            for (int f = 0; f < count; f++) {
                double angle = f * 2 * Math.PI / count + 0.3;
                double px = topX;
                double py = topY;
                double pz = 0;
                for (int s = 1; s <= 8; s++) {
                    double t = s / 8.0;
                    double out = frondLength * t;
                    double x = topX + Math.cos(angle) * out;
                    double z = Math.sin(angle) * out;
                    double y = topY + frondLength * (0.35 * t - 0.75 * t * t);
                    double width = Math.max(0.7, outer * 0.14 * (1 - t * 0.6));
                    frondSegments.add(segment(px, py, pz, x, y, z, width, width));
                    px = x;
                    py = y;
                    pz = z;
                }
            }
            boolean coconuts = this.coconuts;
            double nut = Math.max(0.7, trunk * 0.9);

            ShapePart part = (bx, by, bz) -> {
                if (insideSegments(bx, by, bz, frondSegments)) {
                    return Part.A;
                }
                if (coconuts) {
                    for (int i = 0; i < 3; i++) {
                        double angle = i * 2.1;
                        if (sq(bx - topX - Math.cos(angle) * trunk * 1.6) + sq(by - topY + nut * 1.2) + sq(bz - Math.sin(angle) * trunk * 1.6) <= nut * nut) {
                            return Part.C;
                        }
                    }
                }
                if (insideSegments(bx, by, bz, trunkSegments)) {
                    return Math.floorMod((int) Math.floor(by / 1.5), 2) == 0 ? Part.B : Part.D;
                }
                return null;
            };
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> leaves(Blocks.JUNGLE_LEAVES);
                case B -> state(Blocks.STRIPPED_JUNGLE_WOOD);
                case C -> state(Blocks.BROWN_CONCRETE);
                default -> state(Blocks.JUNGLE_WOOD);
            });
        }
    }

    // ---- Flower ----

    static final class Flower extends Coloured {
        final int[] petals = {8};
        final int[] petalColour = {1};

        public String key() {
            return "flower";
        }

        float[] size() {
            return new float[] {21, 37, 5};
        }

        boolean options(boolean[] changed) {
            boolean c = slider("world.petals", this.petals, 4, 14);
            if (this.autoColours) {
                c |= colourCombo("world.petal_colour", this.petalColour);
            }
            ImGui.textWrapped(t("world.flower_hint"));
            return c;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            double hx = sizeX / 2;
            double hy = sizeY / 2;
            double hz = sizeZ / 2;
            double head = Math.max(2, Math.min(hx, hy * 0.45));
            double headY = hy - head;
            double center = head * 0.32;
            double depth = Math.max(0.5, Math.min(hz, head * 0.18));
            double stem = Math.max(0.6, head * 0.08);
            int petals = this.petals[0];
            double period = 2 * Math.PI / petals;
            double petalWidth = Math.max(0.8, Math.min(head * 0.32, Math.PI * (center + head) / petals * 0.55));

            List<double[]> stemSegments = List.of(segment(0, -hy, 0, 0, headY, 0, stem, stem));
            double leafY = -hy + (headY + hy) * 0.35;

            ShapePart part = (bx, by, bz) -> {
                double dy = by - headY;
                double r = Math.sqrt(bx * bx + dy * dy);
                if (r <= center && Math.abs(bz) <= depth + 0.5) {
                    return Part.C;
                }
                if (r <= head && Math.abs(bz) <= depth) {
                    double angle = Math.atan2(dy, bx);
                    double nearest = Math.round(angle / period) * period;
                    double along = r * Math.cos(angle - nearest);
                    double across = r * Math.sin(angle - nearest);
                    double mid = (center + head) / 2;
                    double halfLength = (head - center * 0.6) / 2;
                    if (sq((along - mid) / halfLength) + sq(across / petalWidth) <= 1) {
                        return Part.A;
                    }
                }
                if (insideSegments(bx, by, bz, stemSegments)) {
                    return Part.B;
                }
                // Two leaves on the stem
                for (int side = -1; side <= 1; side += 2) {
                    double lx = bx - side * head * 0.4;
                    double ly = by - leafY - side * head * 0.15;
                    double u = lx * 0.8 - ly * 0.6 * side;
                    double v = lx * 0.6 * side + ly * 0.8;
                    if (sq(u / (head * 0.45)) + sq(v / (head * 0.15)) + sq(bz / depth) <= 1) {
                        return Part.B;
                    }
                }
                return null;
            };
            int petalColour = this.petalColour[0];
            return part.definition(hx, hy, hz, this.autoColours, p -> switch (p) {
                case A -> colour(petalColour);
                case C -> state(Blocks.YELLOW_CONCRETE);
                default -> state(Blocks.GREEN_CONCRETE);
            });
        }
    }

}
