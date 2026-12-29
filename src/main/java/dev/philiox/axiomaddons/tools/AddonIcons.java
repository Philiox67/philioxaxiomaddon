package dev.philiox.axiomaddons.tools;

import imgui.moulberry92.ImDrawList;
import imgui.moulberry92.ImGui;
import imgui.moulberry92.flag.ImGuiCol;

/**
 * Own vector icons for the addon tools in Axiom's tool bar.
 *
 * A tool returns one of the marker chars below as iconChar. They sit in the private use area, so Axiom's icon
 * font has no glyph for them. ToolsWindowMixin swaps the button label for an invisible one and calls
 * {@link #draw} with the button rectangle, which draws the icon with ImGui shapes in the text colour.
 */
public final class AddonIcons {

    private static final char BASE = '';

    public static final char TREE = BASE;
    public static final char BRIDGE = BASE + 1;
    public static final char SHIP = BASE + 2;
    public static final char WAVE = BASE + 3;
    public static final char OCEAN_PAINTER = BASE + 4;
    public static final char WEATHERING = BASE + 5;
    public static final char RUIN = BASE + 6;
    public static final char GRADIENT = BASE + 7;
    public static final char PALETTE = BASE + 8;
    public static final char BLOCK_DISPLAY = BASE + 9;
    public static final char WEATHER = BASE + 10;
    public static final char EXPLOSION = BASE + 11;
    public static final char DECAY = BASE + 12;
    public static final char CAVE = BASE + 13;
    public static final char CRYSTAL = BASE + 14;
    public static final char FOREST = BASE + 15;
    public static final char VINES = BASE + 16;
    public static final char RIVER = BASE + 17;
    public static final char MOUNTAIN = BASE + 18;
    public static final char EROSION = BASE + 19;
    public static final char VORTEX = BASE + 20;
    public static final char SKY = BASE + 21;
    public static final char PORTAL = BASE + 22;
    public static final char ISLAND = BASE + 23;
    public static final char IMAGE = BASE + 24;
    public static final char MUSHROOM = BASE + 25;
    public static final char ASTEROID = BASE + 26;
    public static final char DUNGEON = BASE + 27;
    public static final char COBWEB = BASE + 28;
    public static final char CORAL = BASE + 29;
    public static final char ROAD = BASE + 30;
    public static final char RAILS = BASE + 31;
    public static final char CANYON = BASE + 32;
    public static final char FARM = BASE + 33;
    public static final char SKELETON = BASE + 34;
    public static final char CHAIN = BASE + 35;
    public static final char WORLD_TREE = BASE + 36;
    public static final char REPLACE = BASE + 37;
    public static final char SHAPE_PAINTER = BASE + 38;
    public static final char CLUTTER = BASE + 39;
    public static final char STRATA = BASE + 40;
    public static final char CLIFF = BASE + 41;
    public static final char SPLAT = BASE + 42;
    public static final char TREE_BUILDER = BASE + 43;
    public static final char DUNES = BASE + 44;
    public static final char OASIS = BASE + 45;
    public static final char CACTUS = BASE + 46;
    public static final char DESERT_ROCK = BASE + 47;
    public static final char PYRAMID = BASE + 48;
    public static final char TERRA = BASE + 49;
    public static final char MARKET = BASE + 50;
    private static final char LAST = MARKET;

    private static ImDrawList list;
    private static float originX;
    private static float originY;
    private static float size;
    private static int colour;
    private static float stroke;

    private AddonIcons() {
    }

    public static boolean isIcon(String label) {
        return label != null && label.length() == 1 && label.charAt(0) >= BASE && label.charAt(0) <= LAST;
    }

    /** Draws the icon of the marker char centred in the given rectangle. */
    public static void draw(char icon, float minX, float minY, float maxX, float maxY) {
        float width = maxX - minX;
        float height = maxY - minY;
        size = Math.min(width, height) * 0.58f;
        originX = minX + (width - size) / 2;
        originY = minY + (height - size) / 2;
        list = ImGui.getWindowDrawList();
        colour = ImGui.getColorU32(ImGuiCol.Text);
        stroke = Math.max(1.5f, size * 0.085f);

        switch (icon) {
            case TREE -> tree();
            case BRIDGE -> bridge();
            case SHIP -> ship();
            case WAVE -> wave();
            case OCEAN_PAINTER -> oceanPainter();
            case WEATHERING -> weathering();
            case RUIN -> ruin();
            case GRADIENT -> gradient();
            case PALETTE -> palette();
            case BLOCK_DISPLAY -> blockDisplay();
            case WEATHER -> weather();
            case EXPLOSION -> explosion();
            case DECAY -> decay();
            case CAVE -> cave();
            case CRYSTAL -> crystal();
            case FOREST -> forest();
            case VINES -> vines();
            case RIVER -> river();
            case MOUNTAIN -> mountain();
            case EROSION -> erosion();
            case VORTEX -> vortex();
            case SKY -> sky();
            case PORTAL -> portal();
            case ISLAND -> island();
            case IMAGE -> image();
            case MUSHROOM -> mushroom();
            case ASTEROID -> asteroid();
            case DUNGEON -> dungeon();
            case COBWEB -> cobweb();
            case CORAL -> coral();
            case ROAD -> road();
            case RAILS -> rails();
            case CANYON -> canyon();
            case FARM -> farm();
            case SKELETON -> skeleton();
            case CHAIN -> chain();
            case WORLD_TREE -> worldTree();
            case REPLACE -> replace();
            case SHAPE_PAINTER -> shapePainter();
            case CLUTTER -> clutter();
            case STRATA -> strata();
            case CLIFF -> cliff();
            case SPLAT -> splat();
            case MARKET -> {
                rect(.15f,.44f,.85f,.9f);
                line(.15f,.7f,.85f,.7f);
                line(.05f,.44f,.23f,.12f);
                line(.23f,.12f,.77f,.12f);
                line(.77f,.12f,.95f,.44f);
                line(.05f,.44f,.95f,.44f);
                quadFilled(.42f,.12f,.58f,.12f,.65f,.44f,.35f,.44f);
            }
            case TERRA -> {
                line(.05f,.85f,.28f,.32f);
                line(.28f,.32f,.53f,.17f);
                line(.53f,.17f,.94f,.85f);
                line(.05f,.85f,.94f,.85f);
                line(.16f,.6f,.68f,.42f);
                line(.1f,.74f,.77f,.57f);
            }
            case TREE_BUILDER -> treeBuilder();
            case DUNES -> dunes();
            case OASIS -> oasis();
            case CACTUS -> cactus();
            case DESERT_ROCK -> desertRock();
            case PYRAMID -> pyramid();
            default -> {
            }
        }
        list = null;
    }

    // ---- Icons, drawn in a 0..1 square ----

    private static void tree() {
        rectFilled(0.43f, 0.58f, 0.57f, 0.98f);
        circleFilled(0.5f, 0.36f, 0.27f);
        circleFilled(0.28f, 0.52f, 0.18f);
        circleFilled(0.72f, 0.52f, 0.18f);
    }

    private static void bridge() {
        line(0.0f, 0.42f, 1.0f, 0.42f);
        line(0.05f, 0.42f, 0.05f, 0.98f);
        line(0.95f, 0.42f, 0.95f, 0.98f);
        // Arch under the deck
        float previousX = 0.08f;
        float previousY = 0.98f;
        for (int i = 1; i <= 16; i++) {
            double angle = Math.PI - Math.PI * i / 16;
            float x = (float) (0.5 + Math.cos(angle) * 0.42);
            float y = (float) (0.98 - Math.sin(angle) * 0.42);
            line(previousX, previousY, x, y);
            previousX = x;
            previousY = y;
        }
        line(0.3f, 0.42f, 0.3f, 0.62f);
        line(0.5f, 0.42f, 0.5f, 0.56f);
        line(0.7f, 0.42f, 0.7f, 0.62f);
    }

    private static void ship() {
        quadFilled(0.02f, 0.66f, 0.98f, 0.66f, 0.8f, 0.9f, 0.2f, 0.9f);
        line(0.5f, 0.06f, 0.5f, 0.66f);
        triangleFilled(0.55f, 0.1f, 0.55f, 0.58f, 0.88f, 0.58f);
        triangleFilled(0.45f, 0.22f, 0.45f, 0.58f, 0.18f, 0.58f);
    }

    private static void wave() {
        for (float baseY : new float[] {0.22f, 0.5f, 0.78f}) {
            sine(baseY, 0.09f, 2);
        }
    }

    private static void oceanPainter() {
        triangleFilled(0.5f, 0.0f, 0.24f, 0.5f, 0.76f, 0.5f);
        circleFilled(0.5f, 0.58f, 0.27f);
        sine(0.96f, 0.04f, 3);
    }

    private static void weathering() {
        rect(0.1f, 0.1f, 0.9f, 0.9f);
        polyline(0.52f, 0.1f, 0.42f, 0.34f, 0.58f, 0.5f, 0.44f, 0.7f, 0.54f, 0.9f);
        line(0.58f, 0.5f, 0.8f, 0.58f);
        circleFilled(0.24f, 0.76f, 0.07f);
        circleFilled(0.34f, 0.82f, 0.05f);
        circleFilled(0.2f, 0.62f, 0.045f);
    }

    private static void ruin() {
        float block = 0.28f;
        float[][] blocks = {{0.04f, 0.7f}, {0.36f, 0.7f}, {0.68f, 0.7f}, {0.04f, 0.38f}, {0.36f, 0.38f}, {0.04f, 0.06f}};
        for (float[] b : blocks) {
            rectFilled(b[0], b[1], b[0] + block, b[1] + block);
        }
        // Loose stone that fell down
        quadFilled(0.72f, 0.52f, 0.9f, 0.46f, 0.96f, 0.62f, 0.78f, 0.67f);
    }

    private static void gradient() {
        float left = 0.04f;
        float width = 0.92f / 5;
        for (int i = 0; i < 5; i++) {
            int faded = ImGui.getColorU32(ImGuiCol.Text, 1.0f - i * 0.2f);
            list.addRectFilled(x(left + i * width), y(0.08f), x(left + (i + 1) * width), y(0.92f), faded);
        }
        rect(0.04f, 0.08f, 0.96f, 0.92f);
    }

    private static void palette() {
        circle(0.5f, 0.5f, 0.44f);
        float alpha = ImGui.getStyle().getAlpha();
        dot(0.32f, 0.34f, 0.92f, 0.3f, 0.3f, alpha);
        dot(0.58f, 0.26f, 0.98f, 0.82f, 0.25f, alpha);
        dot(0.74f, 0.48f, 0.35f, 0.82f, 0.4f, alpha);
        dot(0.28f, 0.6f, 0.35f, 0.6f, 0.98f, alpha);
        circleFilled(0.6f, 0.72f, 0.09f);
    }

    private static void blockDisplay() {
        polyline(0.5f, 0.06f, 0.92f, 0.28f, 0.5f, 0.5f, 0.08f, 0.28f, 0.5f, 0.06f);
        line(0.08f, 0.28f, 0.08f, 0.72f);
        line(0.92f, 0.28f, 0.92f, 0.72f);
        line(0.5f, 0.5f, 0.5f, 0.94f);
        polyline(0.08f, 0.72f, 0.5f, 0.94f, 0.92f, 0.72f);
        quadFilled(0.5f, 0.5f, 0.92f, 0.28f, 0.92f, 0.72f, 0.5f, 0.94f);
    }

    private static void weather() {
        // Cloud with a snow cap, rain streaks below
        circleFilled(0.34f, 0.34f, 0.18f);
        circleFilled(0.58f, 0.26f, 0.22f);
        circleFilled(0.78f, 0.38f, 0.15f);
        rectFilled(0.2f, 0.36f, 0.86f, 0.52f);
        line(0.28f, 0.64f, 0.24f, 0.8f);
        line(0.5f, 0.62f, 0.46f, 0.96f);
        line(0.72f, 0.64f, 0.68f, 0.84f);
    }

    private static void explosion() {
        // Starburst with a core
        int spikes = 9;
        float[] points = new float[(spikes * 2 + 1) * 2];
        for (int i = 0; i <= spikes * 2; i++) {
            double angle = Math.PI * 2 * i / (spikes * 2) - Math.PI / 2;
            float r = i % 2 == 0 ? 0.5f : 0.24f;
            points[i * 2] = (float) (0.5 + Math.cos(angle) * r);
            points[i * 2 + 1] = (float) (0.52 + Math.sin(angle) * r);
        }
        polyline(points);
        circleFilled(0.5f, 0.52f, 0.17f);
    }

    private static void decay() {
        // Hourglass
        line(0.2f, 0.06f, 0.8f, 0.06f);
        line(0.2f, 0.94f, 0.8f, 0.94f);
        polyline(0.26f, 0.06f, 0.26f, 0.2f, 0.5f, 0.5f, 0.26f, 0.8f, 0.26f, 0.94f);
        polyline(0.74f, 0.06f, 0.74f, 0.2f, 0.5f, 0.5f, 0.74f, 0.8f, 0.74f, 0.94f);
        triangleFilled(0.34f, 0.2f, 0.66f, 0.2f, 0.5f, 0.42f);
        triangleFilled(0.5f, 0.68f, 0.3f, 0.9f, 0.7f, 0.9f);
    }

    private static void cave() {
        // Mountain with a cave mouth
        polyline(0.02f, 0.94f, 0.36f, 0.22f, 0.5f, 0.4f, 0.66f, 0.1f, 0.98f, 0.94f, 0.02f, 0.94f);
        float previousX = 0.32f;
        float previousY = 0.94f;
        for (int i = 1; i <= 10; i++) {
            double angle = Math.PI - Math.PI * i / 10;
            float x = (float) (0.5 + Math.cos(angle) * 0.18);
            float y = (float) (0.94 - Math.sin(angle) * 0.24);
            triangleFilled(0.5f, 0.94f, previousX, previousY, x, y);
            previousX = x;
            previousY = y;
        }
    }

    private static void crystal() {
        // Three hexagonal crystals
        quadFilled(0.42f, 0.32f, 0.58f, 0.32f, 0.58f, 0.92f, 0.42f, 0.92f);
        triangleFilled(0.42f, 0.32f, 0.58f, 0.32f, 0.5f, 0.06f);
        polyline(0.18f, 0.92f, 0.12f, 0.56f, 0.22f, 0.36f, 0.32f, 0.56f, 0.36f, 0.92f);
        polyline(0.64f, 0.92f, 0.68f, 0.48f, 0.8f, 0.3f, 0.9f, 0.5f, 0.84f, 0.92f);
        line(0.06f, 0.94f, 0.94f, 0.94f);
    }

    private static void forest() {
        // Two pine trees and a round tree
        triangleFilled(0.06f, 0.7f, 0.34f, 0.7f, 0.2f, 0.2f);
        rectFilled(0.17f, 0.7f, 0.23f, 0.86f);
        circleFilled(0.52f, 0.42f, 0.2f);
        rectFilled(0.49f, 0.6f, 0.55f, 0.86f);
        triangleFilled(0.68f, 0.72f, 0.96f, 0.72f, 0.82f, 0.08f);
        rectFilled(0.79f, 0.72f, 0.85f, 0.86f);
        line(0.02f, 0.88f, 0.98f, 0.88f);
    }

    private static void vines() {
        // A curling vine with leaves
        polyline(0.12f, 0.92f, 0.22f, 0.62f, 0.42f, 0.5f, 0.5f, 0.3f, 0.7f, 0.2f, 0.86f, 0.08f);
        polyline(0.42f, 0.5f, 0.64f, 0.58f, 0.78f, 0.76f);
        circleFilled(0.3f, 0.66f, 0.07f);
        circleFilled(0.6f, 0.32f, 0.07f);
        circleFilled(0.8f, 0.8f, 0.06f);
        circleFilled(0.76f, 0.24f, 0.05f);
    }

    private static void river() {
        // A waterfall over a cliff into a winding river
        rectFilled(0.06f, 0.1f, 0.36f, 0.56f);
        line(0.36f, 0.12f, 0.36f, 0.56f);
        line(0.44f, 0.12f, 0.44f, 0.56f);
        line(0.4f, 0.16f, 0.4f, 0.6f);
        polyline(0.3f, 0.66f, 0.5f, 0.68f, 0.7f, 0.62f, 0.94f, 0.66f);
        polyline(0.2f, 0.86f, 0.46f, 0.84f, 0.66f, 0.78f, 0.94f, 0.82f);
    }

    private static void mountain() {
        // Two peaks with snow caps
        triangleFilled(0.02f, 0.9f, 0.62f, 0.9f, 0.34f, 0.14f);
        triangleFilled(0.4f, 0.9f, 0.98f, 0.9f, 0.7f, 0.32f);
        int previous = colour;
        colour = ImGui.getColorU32(ImGuiCol.WindowBg);
        triangleFilled(0.26f, 0.36f, 0.42f, 0.36f, 0.34f, 0.16f);
        colour = previous;
    }

    private static void erosion() {
        // A slope cut by gullies, with drops running down
        polyline(0.04f, 0.3f, 0.3f, 0.36f, 0.56f, 0.6f, 0.96f, 0.82f);
        line(0.04f, 0.92f, 0.96f, 0.92f);
        line(0.04f, 0.3f, 0.04f, 0.92f);
        line(0.96f, 0.82f, 0.96f, 0.92f);
        polyline(0.24f, 0.4f, 0.3f, 0.62f, 0.26f, 0.84f);
        polyline(0.5f, 0.6f, 0.56f, 0.74f, 0.52f, 0.88f);
        circleFilled(0.34f, 0.16f, 0.05f);
        circleFilled(0.56f, 0.26f, 0.05f);
    }

    private static void vortex() {
        // Spiral arms around a black core
        int steps = 40;
        for (int arm = 0; arm < 3; arm++) {
            float previousX = 0.5f;
            float previousY = 0.5f;
            for (int i = 1; i <= steps; i++) {
                float t = i / (float) steps;
                double a = arm * Math.PI * 2 / 3 + t * Math.PI * 1.6;
                float r = 0.1f + t * 0.38f;
                float px = (float) (0.5 + Math.cos(a) * r);
                float py = (float) (0.5 + Math.sin(a) * r * 0.75);
                line(previousX, previousY, px, py);
                previousX = px;
                previousY = py;
            }
        }
        circleFilled(0.5f, 0.5f, 0.11f);
    }

    private static void sky() {
        // Sun behind a cloud, a bird
        circle(0.68f, 0.3f, 0.16f);
        circleFilled(0.3f, 0.64f, 0.16f);
        circleFilled(0.52f, 0.58f, 0.2f);
        circleFilled(0.72f, 0.68f, 0.13f);
        rectFilled(0.16f, 0.66f, 0.84f, 0.8f);
        polyline(0.08f, 0.24f, 0.16f, 0.3f, 0.24f, 0.24f);
    }

    private static void portal() {
        // A round portal frame on steps with a spiral inside
        circle(0.5f, 0.44f, 0.36f);
        circle(0.5f, 0.44f, 0.28f);
        int steps = 24;
        float previousX = 0.5f;
        float previousY = 0.44f;
        for (int i = 1; i <= steps; i++) {
            float t = i / (float) steps;
            double a = t * Math.PI * 3;
            float px = (float) (0.5 + Math.cos(a) * t * 0.22);
            float py = (float) (0.44 + Math.sin(a) * t * 0.22);
            line(previousX, previousY, px, py);
            previousX = px;
            previousY = py;
        }
        rectFilled(0.2f, 0.84f, 0.8f, 0.92f);
        rectFilled(0.08f, 0.92f, 0.92f, 0.98f);
    }

    private static void island() {
        // A palm on a mound in the water
        circleFilled(0.5f, 0.86f, 0.3f);
        int previous = colour;
        colour = ImGui.getColorU32(ImGuiCol.WindowBg);
        rectFilled(0.0f, 0.78f, 1.0f, 1.0f);
        colour = previous;
        rectFilled(0.14f, 0.74f, 0.86f, 0.8f);
        polyline(0.5f, 0.76f, 0.52f, 0.5f, 0.58f, 0.24f);
        polyline(0.58f, 0.24f, 0.36f, 0.2f, 0.24f, 0.32f);
        polyline(0.58f, 0.24f, 0.8f, 0.18f, 0.9f, 0.32f);
        polyline(0.58f, 0.24f, 0.62f, 0.08f);
        sine(0.92f, 0.03f, 3);
    }

    private static void image() {
        // A picture frame with a mountain and a sun
        rect(0.06f, 0.14f, 0.94f, 0.86f);
        triangleFilled(0.12f, 0.8f, 0.52f, 0.8f, 0.34f, 0.44f);
        triangleFilled(0.4f, 0.8f, 0.88f, 0.8f, 0.64f, 0.52f);
        circleFilled(0.72f, 0.32f, 0.08f);
    }

    private static void mushroom() {
        // A big mushroom cap on a stem with spots
        circleFilled(0.5f, 0.5f, 0.4f);
        int previous = colour;
        colour = ImGui.getColorU32(ImGuiCol.WindowBg);
        rectFilled(0.0f, 0.5f, 1.0f, 1.0f);
        circleFilled(0.36f, 0.32f, 0.06f);
        circleFilled(0.62f, 0.24f, 0.05f);
        colour = previous;
        rectFilled(0.42f, 0.5f, 0.58f, 0.92f);
        rectFilled(0.3f, 0.9f, 0.7f, 0.96f);
    }

    private static void asteroid() {
        // A rock with craters and a trail
        circleFilled(0.6f, 0.42f, 0.3f);
        int previous = colour;
        colour = ImGui.getColorU32(ImGuiCol.WindowBg);
        circleFilled(0.52f, 0.34f, 0.07f);
        circleFilled(0.7f, 0.52f, 0.05f);
        colour = previous;
        line(0.06f, 0.94f, 0.36f, 0.64f);
        line(0.16f, 0.96f, 0.4f, 0.72f);
        circleFilled(0.2f, 0.3f, 0.05f);
    }

    private static void dungeon() {
        // A stone arch with a gate
        polyline(0.14f, 0.94f, 0.14f, 0.4f);
        polyline(0.86f, 0.94f, 0.86f, 0.4f);
        int steps = 16;
        float previousX = 0.14f;
        float previousY = 0.4f;
        for (int i = 1; i <= steps; i++) {
            double a = Math.PI - i / (double) steps * Math.PI;
            float px = (float) (0.5 + Math.cos(a) * 0.36);
            float py = (float) (0.4 - Math.sin(a) * 0.32);
            line(previousX, previousY, px, py);
            previousX = px;
            previousY = py;
        }
        line(0.36f, 0.16f, 0.36f, 0.94f);
        line(0.5f, 0.1f, 0.5f, 0.94f);
        line(0.64f, 0.16f, 0.64f, 0.94f);
        line(0.14f, 0.56f, 0.86f, 0.56f);
        line(0.04f, 0.94f, 0.96f, 0.94f);
    }

    private static void cobweb() {
        // Spokes and rings of a spider web in a corner
        for (int i = 0; i <= 4; i++) {
            double a = i / 4.0 * Math.PI / 2;
            line(0.06f, 0.06f, (float) (0.06 + Math.cos(a) * 0.9), (float) (0.06 + Math.sin(a) * 0.9));
        }
        for (int ring = 1; ring <= 3; ring++) {
            float r = ring * 0.26f;
            for (int i = 0; i < 4; i++) {
                double a1 = i / 4.0 * Math.PI / 2;
                double a2 = (i + 1) / 4.0 * Math.PI / 2;
                line((float) (0.06 + Math.cos(a1) * r), (float) (0.06 + Math.sin(a1) * r),
                    (float) (0.06 + Math.cos(a2) * r), (float) (0.06 + Math.sin(a2) * r));
            }
        }
        line(0.62f, 0.62f, 0.62f, 0.8f);
        circleFilled(0.62f, 0.84f, 0.06f);
    }

    private static void coral() {
        // A branching coral on the sea floor with a fish
        polyline(0.4f, 0.92f, 0.4f, 0.62f, 0.24f, 0.4f, 0.22f, 0.22f);
        polyline(0.4f, 0.62f, 0.5f, 0.42f, 0.48f, 0.18f);
        polyline(0.5f, 0.42f, 0.64f, 0.3f);
        polyline(0.24f, 0.4f, 0.12f, 0.32f);
        circleFilled(0.22f, 0.2f, 0.05f);
        circleFilled(0.48f, 0.16f, 0.05f);
        circleFilled(0.65f, 0.28f, 0.05f);
        circleFilled(0.11f, 0.3f, 0.04f);
        line(0.04f, 0.94f, 0.96f, 0.94f);
        triangleFilled(0.7f, 0.66f, 0.84f, 0.58f, 0.84f, 0.74f);
        triangleFilled(0.84f, 0.66f, 0.96f, 0.58f, 0.96f, 0.74f);
    }

    private static void road() {
        // A road running into the distance with a dashed middle line
        line(0.3f, 0.02f, 0.02f, 0.98f);
        line(0.7f, 0.02f, 0.98f, 0.98f);
        rectFilled(0.47f, 0.08f, 0.53f, 0.22f);
        rectFilled(0.465f, 0.36f, 0.535f, 0.54f);
        rectFilled(0.46f, 0.7f, 0.54f, 0.94f);
    }

    private static void rails() {
        // Track with sleepers curving away
        line(0.2f, 0.98f, 0.38f, 0.04f);
        line(0.8f, 0.98f, 0.62f, 0.04f);
        for (int i = 0; i < 5; i++) {
            float y = 0.12f + i * 0.2f;
            float left = 0.38f - (y - 0.04f) / 0.94f * 0.18f;
            line(left - 0.06f, y, 1 - left + 0.06f, y);
        }
    }

    private static void canyon() {
        // Two cliffs with layers and a river between
        quadFilled(0.0f, 0.2f, 0.36f, 0.2f, 0.44f, 0.98f, 0.0f, 0.98f);
        quadFilled(1.0f, 0.3f, 0.66f, 0.3f, 0.58f, 0.98f, 1.0f, 0.98f);
        list.addLine(x(0.0f), y(0.45f), x(0.39f), y(0.45f), ImGui.getColorU32(0, 0, 0, 0.45f), stroke);
        list.addLine(x(0.0f), y(0.7f), x(0.41f), y(0.7f), ImGui.getColorU32(0, 0, 0, 0.45f), stroke);
        list.addLine(x(0.63f), y(0.55f), x(1.0f), y(0.55f), ImGui.getColorU32(0, 0, 0, 0.45f), stroke);
        list.addLine(x(0.61f), y(0.8f), x(1.0f), y(0.8f), ImGui.getColorU32(0, 0, 0, 0.45f), stroke);
        dot(0.51f, 0.9f, 0.3f, 0.6f, 1.0f, 1.0f);
    }

    private static void farm() {
        // Rows of crops over furrows
        for (int i = 0; i < 3; i++) {
            float x0 = 0.12f + i * 0.32f;
            line(x0 + 0.08f, 0.95f, x0 + 0.08f, 0.45f);
            polyline(x0 + 0.08f, 0.62f, x0 - 0.02f, 0.5f);
            polyline(x0 + 0.08f, 0.55f, x0 + 0.18f, 0.43f);
            circleFilled(x0 + 0.08f, 0.38f, 0.07f);
        }
        line(0.0f, 0.95f, 1.0f, 0.95f);
        circle(0.82f, 0.14f, 0.1f);
    }

    private static void skeleton() {
        // Spine with ribs and a skull
        polyline(0.05f, 0.75f, 0.3f, 0.55f, 0.6f, 0.5f, 0.78f, 0.36f);
        for (int i = 0; i < 4; i++) {
            float x0 = 0.3f + i * 0.09f;
            float y0 = 0.55f - i * 0.015f;
            polyline(x0, y0, x0 - 0.04f, y0 + 0.2f, x0 + 0.02f, y0 + 0.36f);
        }
        circleFilled(0.84f, 0.28f, 0.13f);
        list.addCircleFilled(x(0.87f), y(0.26f), 0.035f * size, ImGui.getColorU32(0, 0, 0, 0.8f));
        line(0.3f, 0.55f, 0.24f, 0.98f);
        line(0.62f, 0.5f, 0.68f, 0.98f);
    }

    private static void chain() {
        // Hanging chain between two islands
        triangleFilled(0.0f, 0.2f, 0.26f, 0.2f, 0.13f, 0.45f);
        triangleFilled(0.74f, 0.2f, 1.0f, 0.2f, 0.87f, 0.45f);
        float px = 0.2f;
        float py = 0.22f;
        for (int i = 1; i <= 6; i++) {
            float t = i / 6.0f;
            float cx = 0.2f + 0.6f * t;
            float cy = 0.22f + 0.5f * 4 * t * (1 - t) * 0.6f;
            circle((px + cx) / 2, (py + cy) / 2, 0.055f);
            px = cx;
            py = cy;
        }
    }

    private static void worldTree() {
        // Huge trunk with roots and a wide crown
        quadFilled(0.42f, 0.42f, 0.58f, 0.42f, 0.66f, 0.92f, 0.34f, 0.92f);
        polyline(0.36f, 0.88f, 0.16f, 0.94f, 0.04f, 0.99f);
        polyline(0.64f, 0.88f, 0.84f, 0.94f, 0.96f, 0.99f);
        circleFilled(0.5f, 0.24f, 0.2f);
        circleFilled(0.24f, 0.32f, 0.17f);
        circleFilled(0.76f, 0.32f, 0.17f);
        circleFilled(0.36f, 0.14f, 0.14f);
        circleFilled(0.64f, 0.14f, 0.14f);
    }

    private static void replace() {
        // Two blocks with arrows between them
        rect(0.04f, 0.08f, 0.38f, 0.42f);
        rectFilled(0.62f, 0.58f, 0.96f, 0.92f);
        polyline(0.24f, 0.52f, 0.24f, 0.76f, 0.5f, 0.76f);
        triangleFilled(0.5f, 0.68f, 0.5f, 0.84f, 0.6f, 0.76f);
        polyline(0.78f, 0.48f, 0.78f, 0.24f, 0.52f, 0.24f);
        triangleFilled(0.52f, 0.16f, 0.52f, 0.32f, 0.42f, 0.24f);
    }

    private static void shapePainter() {
        // A brush painting a row of shapes: a ball, a box and a cone
        circleFilled(0.18f, 0.82f, 0.13f);
        rectFilled(0.38f, 0.7f, 0.6f, 0.94f);
        list.addTriangleFilled(x(0.7f), y(0.94f), x(0.98f), y(0.94f), x(0.84f), y(0.66f), colour);
        line(0.3f, 0.5f, 0.78f, 0.06f);
        list.addQuadFilled(x(0.2f), y(0.6f), x(0.3f), y(0.46f), x(0.4f), y(0.54f), x(0.3f), y(0.66f), colour);
    }

    private static void clutter() {
        // A barrel, a stone and a mushroom on the ground
        rect(0.06f, 0.42f, 0.38f, 0.92f);
        line(0.06f, 0.58f, 0.38f, 0.58f);
        line(0.06f, 0.76f, 0.38f, 0.76f);
        circleFilled(0.6f, 0.86f, 0.08f);
        rectFilled(0.8f, 0.7f, 0.86f, 0.92f);
        circleFilled(0.83f, 0.66f, 0.12f);
        line(0.0f, 0.94f, 1.0f, 0.94f);
    }

    private static void strata() {
        // Tilted rock layers in a block
        rect(0.06f, 0.1f, 0.94f, 0.9f);
        line(0.06f, 0.34f, 0.94f, 0.18f);
        line(0.06f, 0.52f, 0.94f, 0.36f);
        line(0.06f, 0.62f, 0.94f, 0.46f);
        line(0.06f, 0.82f, 0.94f, 0.66f);
        quadFilled(0.06f, 0.52f, 0.94f, 0.36f, 0.94f, 0.46f, 0.06f, 0.62f);
    }

    private static void cliff() {
        // A tall wall with a ledge and an overhang, ground in front
        polyline(0.0f, 0.95f, 0.35f, 0.95f, 0.38f, 0.62f, 0.5f, 0.6f, 0.46f, 0.3f, 0.32f, 0.18f, 0.36f, 0.08f, 1.0f, 0.08f);
        quadFilled(0.36f, 0.08f, 1.0f, 0.08f, 1.0f, 0.95f, 0.5f, 0.95f);
        triangleFilled(0.36f, 0.08f, 0.5f, 0.3f, 0.5f, 0.08f);
        line(0.0f, 0.95f, 1.0f, 0.95f);
    }

    private static void splat() {
        // A slope painted in three zones: snow on top, rock, grass at the bottom
        polyline(0.0f, 0.95f, 0.3f, 0.75f, 0.55f, 0.35f, 0.72f, 0.12f, 1.0f, 0.3f);
        triangleFilled(0.6f, 0.28f, 0.72f, 0.12f, 0.84f, 0.2f);
        line(0.3f, 0.75f, 0.42f, 0.95f);
        line(0.48f, 0.47f, 0.64f, 0.66f);
        circleFilled(0.16f, 0.94f, 0.05f);
        circleFilled(0.84f, 0.84f, 0.1f);
    }

    private static void treeBuilder() {
        // A branching tree skeleton with leaf clusters
        line(0.5f, 0.98f, 0.5f, 0.55f);
        line(0.5f, 0.7f, 0.25f, 0.45f);
        line(0.5f, 0.6f, 0.78f, 0.38f);
        line(0.5f, 0.55f, 0.52f, 0.25f);
        circleFilled(0.22f, 0.4f, 0.13f);
        circleFilled(0.8f, 0.33f, 0.13f);
        circleFilled(0.52f, 0.18f, 0.15f);
        line(0.42f, 0.98f, 0.58f, 0.98f);
    }

    private static void dunes() {
        // Two dunes with a gentle windward side and a steep slip face, sun above
        quadFilled(0.0f, 0.95f, 0.38f, 0.45f, 0.5f, 0.95f, 0.0f, 0.95f);
        quadFilled(0.35f, 0.95f, 0.78f, 0.6f, 0.9f, 0.95f, 0.35f, 0.95f);
        polyline(0.0f, 0.95f, 1.0f, 0.95f);
        circle(0.8f, 0.2f, 0.11f);
    }

    private static void oasis() {
        // A palm leaning over a pond
        polyline(0.3f, 0.78f, 0.36f, 0.5f, 0.48f, 0.25f);
        polyline(0.48f, 0.25f, 0.2f, 0.2f, 0.08f, 0.32f);
        polyline(0.48f, 0.25f, 0.78f, 0.14f, 0.92f, 0.28f);
        polyline(0.48f, 0.25f, 0.42f, 0.04f);
        polyline(0.48f, 0.25f, 0.7f, 0.42f);
        quadFilled(0.1f, 0.85f, 0.9f, 0.85f, 0.78f, 0.98f, 0.22f, 0.98f);
    }

    private static void cactus() {
        // A saguaro with two arms
        line(0.5f, 0.98f, 0.5f, 0.1f);
        polyline(0.5f, 0.62f, 0.25f, 0.62f, 0.25f, 0.32f);
        polyline(0.5f, 0.5f, 0.75f, 0.5f, 0.75f, 0.24f);
        line(0.3f, 0.98f, 0.7f, 0.98f);
        circleFilled(0.5f, 0.08f, 0.06f);
    }

    private static void desertRock() {
        // A natural rock arch with bands
        quadFilled(0.05f, 0.98f, 0.12f, 0.3f, 0.32f, 0.3f, 0.32f, 0.98f);
        quadFilled(0.68f, 0.98f, 0.68f, 0.3f, 0.88f, 0.3f, 0.95f, 0.98f);
        quadFilled(0.12f, 0.3f, 0.3f, 0.1f, 0.7f, 0.1f, 0.88f, 0.3f);
        list.addLine(x(0.07f), y(0.62f), x(0.32f), y(0.62f), ImGui.getColorU32(0, 0, 0, 0.45f), stroke);
        list.addLine(x(0.68f), y(0.62f), x(0.93f), y(0.62f), ImGui.getColorU32(0, 0, 0, 0.45f), stroke);
        list.addLine(x(0.2f), y(0.22f), x(0.8f), y(0.22f), ImGui.getColorU32(0, 0, 0, 0.45f), stroke);
    }

    private static void pyramid() {
        // A stepped pyramid with a stairway and the sun
        rectFilled(0.05f, 0.82f, 0.95f, 0.98f);
        rectFilled(0.18f, 0.64f, 0.82f, 0.82f);
        rectFilled(0.31f, 0.46f, 0.69f, 0.64f);
        rectFilled(0.42f, 0.3f, 0.58f, 0.46f);
        list.addLine(x(0.5f), y(0.98f), x(0.5f), y(0.3f), ImGui.getColorU32(0, 0, 0, 0.45f), stroke * 2.2f);
        circle(0.85f, 0.18f, 0.1f);
    }

    // ---- Drawing helpers ----

    private static float x(float value) {
        return originX + value * size;
    }

    private static float y(float value) {
        return originY + value * size;
    }

    private static void line(float x1, float y1, float x2, float y2) {
        list.addLine(x(x1), y(y1), x(x2), y(y2), colour, stroke);
    }

    private static void polyline(float... points) {
        for (int i = 0; i + 3 < points.length; i += 2) {
            line(points[i], points[i + 1], points[i + 2], points[i + 3]);
        }
    }

    private static void sine(float baseY, float amplitude, int periods) {
        int steps = 24;
        float previousX = 0;
        float previousY = baseY;
        for (int i = 1; i <= steps; i++) {
            float t = i / (float) steps;
            float value = (float) (baseY - Math.sin(t * periods * 2 * Math.PI) * amplitude);
            line(previousX, previousY, t, value);
            previousX = t;
            previousY = value;
        }
    }

    private static void rect(float x1, float y1, float x2, float y2) {
        list.addRect(x(x1), y(y1), x(x2), y(y2), colour, 0, 0, stroke);
    }

    private static void rectFilled(float x1, float y1, float x2, float y2) {
        list.addRectFilled(x(x1), y(y1), x(x2), y(y2), colour);
    }

    private static void circle(float cx, float cy, float radius) {
        list.addCircle(x(cx), y(cy), radius * size, colour, 0, stroke);
    }

    private static void circleFilled(float cx, float cy, float radius) {
        list.addCircleFilled(x(cx), y(cy), radius * size, colour);
    }

    private static void dot(float cx, float cy, float r, float g, float b, float alpha) {
        list.addCircleFilled(x(cx), y(cy), 0.1f * size, ImGui.getColorU32(r, g, b, alpha));
    }

    private static void triangleFilled(float x1, float y1, float x2, float y2, float x3, float y3) {
        list.addTriangleFilled(x(x1), y(y1), x(x2), y(y2), x(x3), y(y3), colour);
    }

    private static void quadFilled(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4) {
        list.addQuadFilled(x(x1), y(y1), x(x2), y(y2), x(x3), y(y3), x(x4), y(y4), colour);
    }

}
