package dev.philiox.axiomaddons;

import dev.philiox.axiomaddons.ExtraShapes.ShapeDefinition;
import dev.philiox.axiomaddons.ShapePack.PackShape;
import imgui.moulberry92.ImGui;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

import static dev.philiox.axiomaddons.ShapePack.header;
import static dev.philiox.axiomaddons.ShapePack.slider;
import static dev.philiox.axiomaddons.ShapePack.sq;
import static dev.philiox.axiomaddons.ShapePack.t;
import static dev.philiox.axiomaddons.SweetShapes.hash;
import static dev.philiox.axiomaddons.SweetShapes.toggle;

/**
 * Rock forms for building rocky mountains: Boulder, Cliff Face, Rock Spire, Mesa, Layered Rock, Jagged Peak,
 * Mountain Ridge, Rock Arch, Overhang, Crag, Tor, Scree Pile, Sea Stack, Hoodoo and Volcano.
 *
 * They share one set of options (roughness, detail size in blocks, variant, stone palette, moss and snow on top),
 * so pieces built with different forms fit together. The fine noise works in block units, so the detail stays the
 * same size whether the rock is 10 or 100 blocks big.
 */
final class RockShapes {

    static final String[] PALETTE_KEYS = {"stone", "granite", "deepslate", "sandstone", "badlands", "volcanic",
        "limestone", "mossy", "colourful"};
    /** Every stone of a stack in its own colour. */
    static final int COLOURFUL = 8;
    static final String[] COLOUR_MATERIAL_KEYS = {"wool", "concrete", "terracotta", "concrete_powder", "glass"};

    /** The stone the last inside test hit, so the colourful palette can colour every stone on its own. */
    static final ThreadLocal<int[]> HIT = ThreadLocal.withInitial(() -> new int[] {-1});

    private RockShapes() {
    }

    static List<PackShape> all() {
        return List.of(new Boulder(), new CliffFace(), new RockSpire(), new Mesa(), new LayeredRock(),
            new JaggedPeak(), new MountainRidge(), new RockArch(), new Overhang(), new Crag(), new Tor(),
            new ScreePile(), new SeaStack(), new Hoodoo(), new Volcano());
    }

    /** Parts a rock can have besides plain stone. */
    enum Kind {
        STONE, ACCENT, LAVA
    }

    /** Everything a rock test needs: size in blocks, seed and the noise helpers. */
    static final class Ctx {
        final double hx, hy, hz;
        final long seed;
        final double rough;
        final double detail;

        Ctx(double hx, double hy, double hz, long seed, double rough, double detail) {
            this.hx = hx;
            this.hy = hy;
            this.hz = hz;
            this.seed = seed;
            this.rough = rough;
            this.detail = detail;
        }

        /** Big shapes of the rock, in normalized coordinates. -1..1 */
        double large(double nx, double ny, double nz, int k) {
            return ShapePack.noise(nx * 1.7, ny * 1.7, nz * 1.7, this.seed + k) * 0.7
                + ShapePack.noise(nx * 3.6, ny * 3.6, nz * 3.6, this.seed + k + 1) * 0.3;
        }

        /** Small cracks and bumps, in block units so they keep their size. -1..1 */
        double fine(double nx, double ny, double nz, int k) {
            double bx = nx * this.hx / this.detail;
            double by = ny * this.hy / this.detail;
            double bz = nz * this.hz / this.detail;
            return ShapePack.noise(bx, by, bz, this.seed + 50 + k) * 0.65
                + ShapePack.noise(bx * 2.2, by * 2.2, bz * 2.2, this.seed + 60 + k) * 0.35;
        }

        /** Like fine, but stretched vertically for ribs and gullies running down a face. */
        double vertical(double nx, double ny, double nz, int k) {
            return this.fine(nx, ny * 0.25, nz, k);
        }

        /** Sharp ridges: 1 on the ridge lines, 0 in between. */
        double ridged(double nx, double nz, double frequency, int k) {
            return 1 - Math.abs(ShapePack.noise(nx * frequency, 0.5, nz * frequency, this.seed + 90 + k));
        }

        double radial(double nx, double nz) {
            return Math.sqrt(nx * nx + nz * nz);
        }


        double blockY(double ny) {
            return ny * this.hy;
        }
    }

    /** Base with the shared options and the stone colouring. */
    abstract static class Rock implements PackShape {
        final float[] roughness = {0.35f};
        final float[] detail = {5f};
        final int[] variant = {1};
        final int[] palette = {0};
        final float[] snowLine = {0.65f};
        boolean autoColours = true;
        boolean moss = false;
        boolean snow = false;
        final int[] colourMaterial = {0};
        final boolean[] colours = allColours();

        abstract float[] size();

        abstract boolean inside(Ctx c, double nx, double ny, double nz);

        Kind kind(Ctx c, double nx, double ny, double nz) {
            return Kind.STONE;
        }

        /** Shape specific options, shown above the shared ones. */
        boolean options(boolean[] changed) {
            return false;
        }

        int defaultPalette() {
            return 0;
        }

        public float[] defaultSize() {
            return this.size();
        }

        public boolean displayOptions() {
            header(this.key());
            boolean[] changed = {false};
            changed[0] |= this.options(changed);
            changed[0] |= slider("rock.roughness", this.roughness, 0f, 1f);
            changed[0] |= slider("rock.detail", this.detail, 1.5f, 16f);
            changed[0] |= slider("crystal.variant", this.variant, 1, 99);
            this.autoColours = toggle("fun.auto_colours", this.autoColours, changed);
            if (this.autoColours) {
                String[] keys = new String[PALETTE_KEYS.length];
                for (int i = 0; i < keys.length; i++) {
                    keys[i] = "philioxaxiomaddons.rock.palette." + PALETTE_KEYS[i];
                }
                changed[0] |= ExtraShapes.combo("philioxaxiomaddons.rock.palette", this.palette, keys);
                if (this.palette[0] == COLOURFUL) {
                    changed[0] |= this.colourOptions();
                }
                this.moss = toggle("rock.moss", this.moss, changed);
                this.snow = toggle("rock.snow", this.snow, changed);
                if (this.snow) {
                    changed[0] |= slider("rock.snow_line", this.snowLine, 0f, 1f);
                }
            }
            ImGui.textWrapped(t("rock.hint"));
            return changed[0];
        }

        Rock() {
            this.palette[0] = this.defaultPalette();
        }

        /** Material of the colourful stones and which of the 16 colours may be used. */
        private boolean colourOptions() {
            String[] keys = new String[COLOUR_MATERIAL_KEYS.length];
            for (int i = 0; i < keys.length; i++) {
                keys[i] = "philioxaxiomaddons.rock.colour_material." + COLOUR_MATERIAL_KEYS[i];
            }
            boolean changed = ExtraShapes.combo("philioxaxiomaddons.rock.colour_material", this.colourMaterial, keys);
            ImGui.text(t("rock.colours"));
            DyeColor[] dyes = DyeColor.values();
            for (int i = 0; i < dyes.length; i++) {
                if (i % 4 != 0) {
                    ImGui.sameLine(ImGui.getContentRegionAvailX() * 0 + (i % 4) * 110 * com.moulberry.axiom.editor.EditorUI.getUiScale());
                }
                int rgb = dyes[i].getTextureDiffuseColor();
                ImGui.colorButton("##rock_colour_" + i, ((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, 1f,
                    imgui.moulberry92.flag.ImGuiColorEditFlags.NoTooltip, 14, 14);
                ImGui.sameLine();
                if (ImGui.checkbox(I18n.get("color.minecraft." + dyes[i].getName()) + "##rock_colour_on_" + i, this.colours[i])) {
                    this.colours[i] = !this.colours[i];
                    changed = true;
                }
            }
            if (ImGui.button(t("rock.colours_all"))) {
                java.util.Arrays.fill(this.colours, true);
                changed = true;
            }
            ImGui.sameLine();
            if (ImGui.button(t("rock.colours_none"))) {
                java.util.Arrays.fill(this.colours, false);
                changed = true;
            }
            ImGui.textWrapped(t("rock.colours_hint"));
            return changed;
        }

        public ShapeDefinition create(float sizeX, float sizeY, float sizeZ) {
            Ctx c = new Ctx(sizeX / 2.0, sizeY / 2.0, sizeZ / 2.0, this.variant[0] * 7919L,
                this.roughness[0], Math.max(1, this.detail[0]));
            ShapeDefinition definition = ShapeDefinition.simple((x, y, z) ->
                ShapePack.inBox(x, y, z) && this.inside(c, x, y, z));
            if (!this.autoColours) {
                return definition;
            }
            int palette = this.palette[0];
            BlockState[] colourful = palette == COLOURFUL ? colourBlocks(this.colourMaterial[0], this.colours, c.seed) : null;
            boolean moss = this.moss;
            boolean snow = this.snow;
            double snowLine = this.snowLine[0] * 2 - 1;
            double up = 1.0 / c.hy;
            return definition.withMaterial((x, y, z) -> {
                Kind kind = this.kind(c, x, y, z);
                if (kind == Kind.LAVA) {
                    return Blocks.MAGMA_BLOCK.defaultBlockState();
                }
                boolean top = y + up > 1 || !this.inside(c, x, y + up, z);
                if (top && snow && y >= snowLine + c.large(x, 0, z, 300) * 0.08) {
                    return Blocks.SNOW_BLOCK.defaultBlockState();
                }
                if (top && moss) {
                    return Blocks.MOSS_BLOCK.defaultBlockState();
                }
                if (colourful != null) {
                    // Which stone is this block part of? Neighbouring stones have neighbouring numbers
                    int[] hit = HIT.get();
                    hit[0] = -1;
                    this.inside(c, x, y, z);
                    return colourful[Math.floorMod(hit[0], colourful.length)];
                }
                return stone(palette, kind == Kind.ACCENT, c, x, y, z);
            });
        }
    }

    static boolean[] allColours() {
        boolean[] all = new boolean[DyeColor.values().length];
        java.util.Arrays.fill(all, true);
        return all;
    }

    /** The chosen colours as blocks, shuffled by the seed so every variant has its own order. */
    static BlockState[] colourBlocks(int material, boolean[] allowed, long seed) {
        java.util.List<BlockState> list = new java.util.ArrayList<>();
        DyeColor[] dyes = DyeColor.values();
        String suffix = switch (material) {
            case 1 -> "_concrete";
            case 2 -> "_terracotta";
            case 3 -> "_concrete_powder";
            case 4 -> "_stained_glass";
            default -> "_wool";
        };
        for (int i = 0; i < dyes.length; i++) {
            if (allowed[i]) {
                list.add(BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(dyes[i].getName() + suffix)).defaultBlockState());
            }
        }
        if (list.isEmpty()) {
            list.add(BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("white" + suffix)).defaultBlockState());
        }
        java.util.Collections.shuffle(list, new java.util.Random(seed));
        return list.toArray(new BlockState[0]);
    }

    /** The stone block for a position: a noisy mix, or height bands for the layered palettes. */
    static BlockState stone(int palette, boolean accent, Ctx c, double nx, double ny, double nz) {
        double mix = c.fine(nx * 0.8, ny * 0.8, nz * 0.8, 200) + 0.25 * (hash(nx * c.hx, ny * c.hy, nz * c.hz) - 0.5);
        int band = (int) Math.floor((c.blockY(ny) + c.large(nx, 0, nz, 210) * 2) / 2.5);
        Block[] blocks = switch (palette) {
            case 1 -> new Block[] {Blocks.GRANITE, Blocks.STONE, Blocks.ANDESITE, Blocks.DIORITE};
            case 2 -> new Block[] {Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF, Blocks.BLACKSTONE};
            case 3 -> new Block[] {Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.YELLOW_TERRACOTTA, Blocks.WHITE_TERRACOTTA};
            case 4 -> new Block[] {Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.WHITE_TERRACOTTA,
                Blocks.YELLOW_TERRACOTTA, Blocks.RED_SANDSTONE};
            case 5 -> new Block[] {Blocks.BASALT, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.TUFF};
            case 6 -> new Block[] {Blocks.CALCITE, Blocks.DIORITE, Blocks.STONE, Blocks.ANDESITE};
            case 7 -> new Block[] {Blocks.STONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.ANDESITE};
            default -> new Block[] {Blocks.STONE, Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.TUFF};
        };
        if (accent) {
            return blocks[blocks.length - 1].defaultBlockState();
        }
        if (palette == 3 || palette == 4) {
            int index = Math.floorMod(band * 7 + (int) (Math.floorMod(band, 3) * 1.5), blocks.length);
            return blocks[index].defaultBlockState();
        }
        Block block = mix < -0.3 ? blocks[2] : mix < 0.15 ? blocks[0] : mix < 0.45 ? blocks[1] : blocks[3];
        return block.defaultBlockState();
    }

    // ---- 1 Boulder ----

    static final class Boulder extends Rock {
        public String key() {
            return "boulder";
        }

        float[] size() {
            return new float[] {15, 11, 13};
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            if (ny < -0.85 + c.fine(nx, 0, nz, 1) * 0.05) {
                return false;
            }
            double distance = Math.sqrt(nx * nx + ny * ny + nz * nz);
            double surface = 1 - c.rough * 0.45 + c.rough * 0.45 * (0.6 * c.large(nx, ny, nz, 0) + 0.4 * c.fine(nx, ny, nz, 0));
            return distance <= surface;
        }
    }

    // ---- 2 Cliff Face ----

    static final class CliffFace extends Rock {
        public String key() {
            return "cliff_face";
        }

        float[] size() {
            return new float[] {31, 31, 11};
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            // Steep face towards +Z with vertical ribs, flat back
            double face = 0.25 + c.rough * (0.45 * c.large(nx, ny * 0.4, 0, 2) + 0.55 * c.vertical(nx, ny, 0, 2));
            if (nz > face) {
                return false;
            }
            double top = 1 - c.rough * 0.25 * (1 + c.large(nx * 1.5, 0, nz, 3));
            double side = 1 - c.rough * 0.2 * (1 + c.vertical(0, ny, nz, 4)) - Math.max(0, ny) * 0.15;
            return ny <= top && Math.abs(nx) <= side;
        }
    }

    // ---- 3 Rock Spire ----

    static final class RockSpire extends Rock {
        final float[] lean = {0.2f};

        public String key() {
            return "rock_spire";
        }

        float[] size() {
            return new float[] {11, 35, 11};
        }

        boolean options(boolean[] changed) {
            return slider("rock.lean", this.lean, -0.6f, 0.6f);
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            double h = (ny + 1) / 2;
            double x = nx - this.lean[0] * h * h;
            double radius = (1 - 0.72 * h) * (1 + c.rough * 0.35 * c.vertical(nx, ny, nz, 5));
            double top = 0.97 - c.rough * 0.12 * (1 + c.fine(nx, 0, nz, 6));
            return ny <= top && Math.sqrt(x * x + nz * nz) <= radius;
        }
    }

    // ---- 4 Mesa ----

    static final class Mesa extends Rock {
        public String key() {
            return "mesa";
        }

        float[] size() {
            return new float[] {41, 21, 41};
        }

        int defaultPalette() {
            return 4;
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            double top = 0.75 + c.fine(nx, 0, nz, 7) * 0.08 * c.rough;
            if (ny > top) {
                return false;
            }
            double radius = 0.72;
            // Talus slope at the foot
            if (ny < -0.55) {
                radius += (-0.55 - ny) * 0.6;
            }
            // Ledges where harder layers stick out
            int layer = (int) Math.floor(c.blockY(ny) / 3);
            radius += Math.floorMod(layer, 3) == 0 ? 0.04 : 0;
            radius *= 1 + c.rough * (0.25 * c.large(nx, 0, nz, 8) + 0.12 * c.vertical(nx, ny, nz, 9));
            return c.radial(nx, nz) <= radius;
        }
    }

    // ---- 5 Layered Rock ----

    static final class LayeredRock extends Rock {
        final float[] layerHeight = {3f};

        public String key() {
            return "layered_rock";
        }

        float[] size() {
            return new float[] {25, 21, 25};
        }

        int defaultPalette() {
            return 3;
        }

        boolean options(boolean[] changed) {
            return slider("rock.layer_height", this.layerHeight, 1f, 8f);
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            int layer = (int) Math.floor((c.blockY(ny) + c.hy) / Math.max(1, this.layerHeight[0]));
            // Every layer is shifted and sized a little differently
            double ox = (hash(layer, 1, c.seed) - 0.5) * 0.25 * (0.4 + c.rough);
            double oz = (hash(layer, 2, c.seed) - 0.5) * 0.25 * (0.4 + c.rough);
            double scale = 0.85 + hash(layer, 3, c.seed) * 0.15;
            double h = (ny + 1) / 2;
            double radius = (1 - 0.55 * h) * scale * (1 + c.rough * 0.2 * c.fine(nx, ny * 0.2, nz, 10));
            return Math.sqrt(sq(nx - ox) + sq(nz - oz)) <= radius;
        }
    }

    // ---- 6 Jagged Peak ----

    static final class JaggedPeak extends Rock {
        final float[] steepness = {1.2f};

        public String key() {
            return "jagged_peak";
        }

        float[] size() {
            return new float[] {41, 41, 41};
        }

        boolean options(boolean[] changed) {
            return slider("rock.steepness", this.steepness, 0.6f, 2.5f);
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            // Summit moved off centre a bit, so the peak is not a perfect cone
            double distance = c.radial(nx - c.large(0, 0.3, 0, 40) * 0.2, nz - c.large(0, 0.6, 0, 41) * 0.2);
            double base = Math.pow(Math.max(0, 1 - distance), this.steepness[0]);
            double ridges = c.ridged(nx, nz, 2.2, 11) * 0.35 + c.ridged(nx, nz, 5, 12) * 0.12;
            double height = base * (1 + c.rough * ridges * 1.4) - c.rough * 0.3 * (1 - base) * c.ridged(nx, nz, 3, 13);
            height += c.rough * 0.1 * c.fine(nx, ny * 0.5, nz, 14);
            return ny <= height * 2 - 1;
        }
    }

    // ---- 7 Mountain Ridge ----

    static final class MountainRidge extends Rock {
        final int[] peaks = {3};

        public String key() {
            return "mountain_ridge";
        }

        float[] size() {
            return new float[] {61, 25, 25};
        }

        boolean options(boolean[] changed) {
            return slider("rock.peaks", this.peaks, 1, 7);
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            // Ridge runs along X, peaks spread along it
            double crest = 0;
            int count = this.peaks[0];
            for (int i = 0; i < count; i++) {
                double px = count == 1 ? 0 : -0.75 + 1.5 * i / (count - 1) + (hash(i, 7, c.seed) - 0.5) * 0.2;
                double peak = 0.7 + hash(i, 8, c.seed) * 0.3;
                crest = Math.max(crest, peak * Math.max(0, 1 - Math.abs(nx - px) * 1.6));
            }
            double along = 1 - Math.pow(Math.abs(nx), 6);
            double across = Math.max(0, 1 - Math.abs(nz) / Math.max(0.15, 0.3 + crest * 0.7));
            double height = Math.pow(across, 1.3) * (0.35 + crest * 0.65) * along;
            height *= 1 + c.rough * 0.3 * c.ridged(nx, nz, 3.5, 15);
            height += c.rough * 0.04 * c.fine(nx, ny, nz, 16);
            return ny <= height * 2 - 1;
        }
    }

    // ---- 8 Rock Arch ----

    static final class RockArch extends Rock {
        public String key() {
            return "rock_arch";
        }

        float[] size() {
            return new float[] {31, 23, 11};
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            double fromCenter = Math.sqrt(nx * nx + sq(ny + 1));
            double thickness = 0.32 + Math.max(0, -ny) * 0.22 + c.rough * 0.15 * c.large(nx, ny, nz, 17);
            double ring = Math.abs(fromCenter - 1.28) + c.rough * 0.08 * c.fine(nx, ny, nz, 18);
            double depth = 0.75 + c.rough * 0.25 * c.large(nx, ny, 0, 19) + Math.max(0, -ny) * 0.25;
            return ring <= thickness && Math.abs(nz) <= depth;
        }
    }

    // ---- 9 Overhang ----

    static final class Overhang extends Rock {
        final float[] reach = {0.7f};

        public String key() {
            return "overhang";
        }

        float[] size() {
            return new float[] {25, 25, 15};
        }

        boolean options(boolean[] changed) {
            return slider("rock.reach", this.reach, 0.2f, 1.2f);
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            // Face leans out towards +Z the higher it goes
            double h = (ny + 1) / 2;
            double face = -0.3 + this.reach[0] * h * h + c.rough * (0.2 * c.large(nx, ny, 0, 20) + 0.15 * c.vertical(nx, ny, 0, 21));
            double top = 0.9 + c.rough * 0.1 * c.fine(nx, 0, nz, 22);
            double side = 1 - c.rough * 0.15 * (1 + c.vertical(0, ny, nz, 23));
            return nz <= face && ny <= top && Math.abs(nx) <= side;
        }
    }

    // ---- 10 Crag ----

    static final class Crag extends Rock {
        public String key() {
            return "crag";
        }

        float[] size() {
            return new float[] {21, 19, 21};
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            // Shards: blocky cells that each stick out by their own amount
            double cell = c.detail * 1.3;
            double bx = nx * c.hx;
            double by = ny * c.hy;
            double bz = nz * c.hz;
            double skew = c.large(nx, ny, nz, 24) * cell * 0.5;
            double shard = hash(Math.floor((bx + skew) / cell), Math.floor((by * 0.8 - skew) / cell), Math.floor((bz + by * 0.3) / cell) + c.seed);
            double distance = 0.5 * Math.max(Math.abs(nx), Math.max(Math.abs(ny), Math.abs(nz))) + 0.5 * Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (ny < -0.9) {
                return false;
            }
            return distance <= 0.95 - c.rough * 0.7 * shard - (ny > 0 ? ny * 0.25 : 0);
        }
    }

    // ---- 11 Tor ----

    static final class Tor extends Rock {
        final int[] stones = {4};

        public String key() {
            return "tor";
        }

        float[] size() {
            return new float[] {15, 23, 15};
        }

        int defaultPalette() {
            return 1;
        }

        boolean options(boolean[] changed) {
            return slider("rock.stones", this.stones, 2, 7);
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            int count = this.stones[0];
            double level = 2.0 / count;
            for (int i = 0; i < count; i++) {
                double cy = -1 + level * (i + 0.5);
                double shrink = 1 - i * 0.6 / count;
                double ox = (hash(i, 11, c.seed) - 0.5) * 0.5;
                double oz = (hash(i, 12, c.seed) - 0.5) * 0.5;
                double a = (0.75 + hash(i, 13, c.seed) * 0.25) * shrink;
                double b = level * 0.56;
                double d = (0.75 + hash(i, 14, c.seed) * 0.25) * shrink;
                double rounded = Math.pow(Math.abs(nx - ox) / a, 4) + Math.pow(Math.abs(ny - cy) / b, 4) + Math.pow(Math.abs(nz - oz) / d, 4);
                if (rounded <= 1 + c.rough * 0.4 * c.fine(nx, ny, nz, 25 + i)) {
                    HIT.get()[0] = i;
                    return true;
                }
            }
            return false;
        }
    }

    // ---- 12 Scree Pile ----

    static final class ScreePile extends Rock {
        public String key() {
            return "scree_pile";
        }

        float[] size() {
            return new float[] {31, 13, 31};
        }

        int defaultPalette() {
            return 0;
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            double bx = nx * c.hx;
            double by = ny * c.hy;
            double bz = nz * c.hz;
            double chunk = Math.max(1.5, c.detail * 0.4);
            double cell = hash(Math.floor(bx / chunk), Math.floor(by / chunk), Math.floor(bz / chunk) + c.seed);
            double distance = c.radial(nx, nz);
            double height = Math.pow(Math.max(0, 1 - distance), 1.1) * 2 - 1 + (cell - 0.5) * 0.25 * (0.5 + c.rough);
            // Small gaps between loose stones
            return ny <= height && cell > 0.08 * c.rough;
        }
    }

    // ---- 13 Sea Stack ----

    static final class SeaStack extends Rock {
        public String key() {
            return "sea_stack";
        }

        float[] size() {
            return new float[] {15, 31, 15};
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            double radius = 0.68 * (1 + c.rough * 0.3 * c.vertical(nx, ny, nz, 30));
            // Notch cut by the waves near the bottom, wave cut platform below it
            if (ny < -0.85) {
                radius = 0.95;
            } else if (ny < -0.55) {
                radius *= 0.65 + 0.35 * Math.abs(ny + 0.7) / 0.15;
            }
            double top = 0.92 - c.rough * 0.15 * (1 + c.large(nx * 2, 0, nz * 2, 31));
            return ny <= top && c.radial(nx, nz) <= radius;
        }
    }

    // ---- 14 Hoodoo ----

    static final class Hoodoo extends Rock {
        public String key() {
            return "hoodoo";
        }

        float[] size() {
            return new float[] {9, 25, 9};
        }

        int defaultPalette() {
            return 4;
        }

        Kind kind(Ctx c, double nx, double ny, double nz) {
            return ny > 0.68 ? Kind.ACCENT : Kind.STONE;
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            double radial = c.radial(nx, nz);
            // Hard cap rock on a soft pillar that got worn into bulges
            if (ny > 0.68) {
                return sq(radial / 0.95) + sq((ny - 0.8) / 0.2) <= 1 + c.rough * 0.2 * c.fine(nx, ny, nz, 32);
            }
            double radius = 0.42 * (1 + 0.22 * Math.sin(c.blockY(ny) * 0.9 + c.large(0, ny, 0, 33) * 2)) + Math.max(0, -ny - 0.4) * 0.8;
            radius *= 1 + c.rough * 0.15 * c.fine(nx, ny, nz, 34);
            return radial <= radius;
        }
    }

    // ---- 15 Volcano ----

    static final class Volcano extends Rock {
        final float[] crater = {0.22f};
        boolean lava = true;

        public String key() {
            return "volcano";
        }

        float[] size() {
            return new float[] {61, 29, 61};
        }

        int defaultPalette() {
            return 5;
        }

        boolean options(boolean[] changed) {
            boolean c = slider("rock.crater", this.crater, 0.08f, 0.45f);
            this.lava = toggle("rock.lava", this.lava, changed);
            return c;
        }

        private double height(Ctx c, double nx, double nz) {
            double distance = c.radial(nx, nz);
            double craterRadius = this.crater[0];
            double rim = Math.pow(Math.max(0, 1 - craterRadius), 1.4);
            double height = distance >= craterRadius
                ? Math.pow(Math.max(0, 1 - distance), 1.4)
                : rim - (craterRadius - distance) / craterRadius * 0.35;
            // Gullies running down the slope
            double angle = Math.atan2(nz, nx);
            height -= c.rough * 0.08 * Math.abs(Math.sin(angle * 9 + c.large(nx, 0, nz, 35) * 3)) * distance;
            return height + c.rough * 0.03 * c.fine(nx, 0, nz, 36);
        }

        Kind kind(Ctx c, double nx, double ny, double nz) {
            return this.lava && c.radial(nx, nz) < this.crater[0] && ny > this.height(c, nx, nz) * 2 - 1
                ? Kind.LAVA : Kind.STONE;
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            double surface = this.height(c, nx, nz) * 2 - 1;
            if (ny <= surface) {
                return true;
            }
            // Lava lake fills the crater up to a bit below the rim
            if (this.lava && c.radial(nx, nz) < this.crater[0]) {
                double rim = Math.pow(Math.max(0, 1 - this.crater[0]), 1.4) * 2 - 1;
                return ny <= rim - 0.25;
            }
            return false;
        }
    }

    // ---- Stacked stones in other styles, kept apart so the indices of the 15 above stay the same ----

    static List<PackShape> stacked() {
        return List.of(new SlabStack(), new Cairn(), new BlockStack(), new LeaningStack(), new BoulderPile(),
            new StackedRidge(), new TorCluster(), new BasaltStack());
    }

    /**
     * One stone of a stack: a rounded box turned around the vertical axis. Power 2 is an egg, 4 a pillow, 10 and
     * more almost a box. Sizes are half widths in normalized coordinates.
     */
    static boolean stone(Ctx c, double nx, double ny, double nz, double cx, double cy, double cz,
                         double a, double b, double d, double angle, double power, int k) {
        double dx = nx - cx;
        double dy = ny - cy;
        double dz = nz - cz;
        double reach = Math.max(a, d) * 1.6;
        if (Math.abs(dy) > b * 1.6 || dx * dx + dz * dz > reach * reach) {
            return false;
        }
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double lx = dx * cos - dz * sin;
        double lz = dx * sin + dz * cos;
        double v = Math.pow(Math.abs(lx) / a, power) + Math.pow(Math.abs(dy) / b, power) + Math.pow(Math.abs(lz) / d, power);
        if (v <= 1 + c.rough * 0.4 * c.fine(nx, ny, nz, k)) {
            HIT.get()[0] = k;
            return true;
        }
        return false;
    }

    /**
     * A tower of stones from the ground up to top (normalized y), centred on cx/cz with the given radius.
     * Stones get smaller and shift a little on the way up, like the Tor.
     */
    static boolean tower(Ctx c, double nx, double ny, double nz, double cx, double cz, double rx, double rz,
                         double top, int count, double power, int k) {
        if (ny > top + 0.3) {
            return false;
        }
        double level = (top + 1) / count;
        for (int i = 0; i < count; i++) {
            double cy = -1 + level * (i + 0.5);
            double shrink = 1 - i * 0.45 / count;
            double ox = cx + (hash(i, 11 + k, c.seed) - 0.5) * rx * 0.6;
            double oz = cz + (hash(i, 12 + k, c.seed) - 0.5) * rz * 0.6;
            double a = rx * (0.75 + hash(i, 13 + k, c.seed) * 0.25) * shrink;
            double d = rz * (0.75 + hash(i, 14 + k, c.seed) * 0.25) * shrink;
            double angle = hash(i, 15 + k, c.seed) * Math.PI;
            if (stone(c, nx, ny, nz, ox, cy, oz, a, level * 0.56, d, angle, power, 25 + k + i)) {
                return true;
            }
        }
        return false;
    }

    // ---- 16 Slab Stack: thin flat flagstones piled up ----

    static final class SlabStack extends Rock {
        final int[] stones = {7};

        public String key() {
            return "slab_stack";
        }

        float[] size() {
            return new float[] {17, 17, 17};
        }

        int defaultPalette() {
            return 6;
        }

        boolean options(boolean[] changed) {
            return slider("rock.stones", this.stones, 3, 14);
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            int count = this.stones[0];
            double level = 2.0 / count;
            for (int i = 0; i < count; i++) {
                double cy = -1 + level * (i + 0.5);
                double shrink = 1 - i * 0.4 / count;
                double ox = (hash(i, 31, c.seed) - 0.5) * 0.35;
                double oz = (hash(i, 32, c.seed) - 0.5) * 0.35;
                double a = (0.65 + hash(i, 33, c.seed) * 0.3) * shrink;
                double d = (0.5 + hash(i, 34, c.seed) * 0.35) * shrink;
                double angle = hash(i, 35, c.seed) * Math.PI;
                if (stone(c, nx, ny, nz, ox, cy, oz, a, level * 0.54, d, angle, 6, 40 + i)) {
                    return true;
                }
            }
            return false;
        }
    }

    // ---- 17 Cairn: smooth round pebbles balanced on each other ----

    static final class Cairn extends Rock {
        final int[] stones = {6};

        public String key() {
            return "cairn";
        }

        float[] size() {
            return new float[] {11, 21, 11};
        }

        int defaultPalette() {
            return 2;
        }

        boolean options(boolean[] changed) {
            return slider("rock.stones", this.stones, 3, 10);
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            int count = this.stones[0];
            double[] weights = new double[count];
            double total = 0;
            for (int i = 0; i < count; i++) {
                // Lower pebbles are thicker
                weights[i] = (1.4 - i * 0.6 / count) * (0.8 + hash(i, 41, c.seed) * 0.4);
                total += weights[i];
            }
            double y = -1;
            for (int i = 0; i < count; i++) {
                double thickness = weights[i] / total * 2;
                double cy = y + thickness / 2;
                y += thickness;
                double shrink = 1 - i * 0.6 / count;
                double ox = (hash(i, 42, c.seed) - 0.5) * 0.15;
                double oz = (hash(i, 43, c.seed) - 0.5) * 0.15;
                double a = (0.8 + hash(i, 44, c.seed) * 0.2) * shrink;
                double d = (0.7 + hash(i, 45, c.seed) * 0.25) * shrink;
                if (stone(c, nx, ny, nz, ox, cy, oz, a, thickness * 0.6, d, hash(i, 46, c.seed) * Math.PI, 2.2, 50 + i)) {
                    return true;
                }
            }
            return false;
        }
    }

    // ---- 18 Block Stack: sharp edged cubes piled crooked ----

    static final class BlockStack extends Rock {
        final int[] stones = {5};

        public String key() {
            return "block_stack";
        }

        float[] size() {
            return new float[] {17, 23, 17};
        }

        int defaultPalette() {
            return 1;
        }

        boolean options(boolean[] changed) {
            return slider("rock.stones", this.stones, 2, 9);
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            int count = this.stones[0];
            double level = 2.0 / count;
            for (int i = 0; i < count; i++) {
                double cy = -1 + level * (i + 0.5);
                double shrink = 1 - i * 0.5 / count;
                double ox = (hash(i, 51, c.seed) - 0.5) * 0.4;
                double oz = (hash(i, 52, c.seed) - 0.5) * 0.4;
                double a = (0.5 + hash(i, 53, c.seed) * 0.25) * shrink;
                double d = (0.5 + hash(i, 54, c.seed) * 0.25) * shrink;
                double b = level * (0.5 + hash(i, 56, c.seed) * 0.08);
                if (stone(c, nx, ny, nz, ox, cy, oz, a, b, d, hash(i, 55, c.seed) * Math.PI, 12, 60 + i)) {
                    return true;
                }
            }
            return false;
        }
    }

    // ---- 19 Leaning Stack: a tower whose stones drift more and more to one side ----

    static final class LeaningStack extends Rock {
        final int[] stones = {6};
        final float[] lean = {0.45f};

        public String key() {
            return "leaning_stack";
        }

        float[] size() {
            return new float[] {21, 25, 21};
        }

        boolean options(boolean[] changed) {
            boolean c = slider("rock.stones", this.stones, 2, 10);
            c |= slider("rock.lean", this.lean, 0f, 0.8f);
            return c;
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            int count = this.stones[0];
            double level = 2.0 / count;
            double direction = hash(7, 61, c.seed) * Math.PI * 2;
            double lean = this.lean[0];
            for (int i = 0; i < count; i++) {
                double t = (i + 0.5) / count;
                double cy = -1 + level * (i + 0.5);
                double shift = lean * Math.pow(t, 1.5) - lean * 0.5;
                double shrink = 1 - i * 0.45 / count;
                double ox = Math.cos(direction) * shift + (hash(i, 62, c.seed) - 0.5) * 0.12;
                double oz = Math.sin(direction) * shift + (hash(i, 63, c.seed) - 0.5) * 0.12;
                double a = (0.42 + hash(i, 64, c.seed) * 0.15) * shrink;
                double d = (0.42 + hash(i, 65, c.seed) * 0.15) * shrink;
                if (stone(c, nx, ny, nz, ox, cy, oz, a, level * 0.56, d, hash(i, 66, c.seed) * Math.PI, 4, 70 + i)) {
                    return true;
                }
            }
            return false;
        }
    }

    // ---- 20 Boulder Pile: a hill made of many round boulders ----

    static final class BoulderPile extends Rock {
        final int[] stones = {30};

        public String key() {
            return "boulder_pile";
        }

        float[] size() {
            return new float[] {41, 23, 41};
        }

        int defaultPalette() {
            return 1;
        }

        boolean options(boolean[] changed) {
            return slider("rock.stones", this.stones, 8, 80);
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            double distance = c.radial(nx, nz);
            // A low core so the pile has no holes, hidden under the boulders
            if (ny <= -1 + 2 * 0.8 * Math.max(0, 1 - distance / 0.85)) {
                return true;
            }
            int count = this.stones[0];
            double size = 0.16 + 1.2 / Math.sqrt(count) * 0.12;
            for (int i = 0; i < count; i++) {
                double angle = hash(i, 71, c.seed) * Math.PI * 2;
                double r = Math.sqrt(hash(i, 72, c.seed)) * 0.8;
                double cx = Math.cos(angle) * r;
                double cz = Math.sin(angle) * r;
                double surface = 1 - r / 0.9;
                double cy = -1 + 2 * surface * (0.7 + hash(i, 73, c.seed) * 0.35);
                double a = size * (0.7 + hash(i, 74, c.seed) * 0.6);
                double b = a * c.hx / c.hy * (0.7 + hash(i, 75, c.seed) * 0.3);
                double d = a * (0.75 + hash(i, 76, c.seed) * 0.35);
                if (stone(c, nx, ny, nz, cx, cy, cz, a, b, d, hash(i, 77, c.seed) * Math.PI, 2.6, 80 + i % 40)) {
                    return true;
                }
            }
            return false;
        }
    }

    // ---- 21 Stacked Ridge: a row of stone towers, tallest in the middle ----

    static final class StackedRidge extends Rock {
        final int[] towers = {5};
        final int[] stones = {4};

        public String key() {
            return "stacked_ridge";
        }

        float[] size() {
            return new float[] {49, 25, 17};
        }

        boolean options(boolean[] changed) {
            boolean c = slider("rock.towers", this.towers, 2, 9);
            c |= slider("rock.stones", this.stones, 2, 7);
            return c;
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            int count = this.towers[0];
            double spacing = 1.8 / count;
            for (int j = 0; j < count; j++) {
                double cx = -0.9 + spacing * (j + 0.5) + (hash(j, 81, c.seed) - 0.5) * spacing * 0.4;
                double cz = (hash(j, 82, c.seed) - 0.5) * 0.3;
                double top = Math.min(1, 1 - Math.abs(cx) * 0.9 + (hash(j, 83, c.seed) - 0.5) * 0.5);
                double rx = spacing * (0.55 + hash(j, 84, c.seed) * 0.2);
                double rz = 0.55 + hash(j, 85, c.seed) * 0.2;
                int stones = Math.max(2, (int) Math.round(this.stones[0] * (top + 1) / 2));
                if (tower(c, nx, ny, nz, cx, cz, rx, rz, top, stones, 4, j * 10)) {
                    return true;
                }
            }
            return false;
        }
    }

    // ---- 22 Tor Cluster: a mountain of stone towers around a tall middle one ----

    static final class TorCluster extends Rock {
        final int[] towers = {7};
        final int[] stones = {5};

        public String key() {
            return "tor_cluster";
        }

        float[] size() {
            return new float[] {41, 31, 41};
        }

        int defaultPalette() {
            return 1;
        }

        boolean options(boolean[] changed) {
            boolean c = slider("rock.towers", this.towers, 3, 14);
            c |= slider("rock.stones", this.stones, 2, 8);
            return c;
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            int count = this.towers[0];
            for (int j = 0; j < count; j++) {
                double angle = (j + hash(j, 91, c.seed) * 0.6) / Math.max(1, count - 1) * Math.PI * 2;
                double r = j == 0 ? 0 : 0.3 + hash(j, 92, c.seed) * 0.45;
                double cx = Math.cos(angle) * r;
                double cz = Math.sin(angle) * r;
                double top = j == 0 ? 1 : Math.min(0.85, 1 - r * 1.6 + (hash(j, 93, c.seed) - 0.5) * 0.4);
                double radius = (j == 0 ? 0.3 : 0.2) + hash(j, 94, c.seed) * 0.1;
                int stones = Math.max(2, (int) Math.round(this.stones[0] * (top + 1) / 2));
                if (tower(c, nx, ny, nz, cx, cz, radius, radius, top, stones, 4, j * 10)) {
                    return true;
                }
            }
            return false;
        }
    }

    // ---- 23 Basalt Stack: hexagonal columns built from stacked segments ----

    static final class BasaltStack extends Rock {
        final int[] width = {3};

        public String key() {
            return "basalt_stack";
        }

        float[] size() {
            return new float[] {31, 25, 31};
        }

        int defaultPalette() {
            return 5;
        }

        boolean options(boolean[] changed) {
            return slider("rock.column_width", this.width, 2, 7);
        }

        /** Centre of the hexagon a block lies in, in blocks: {x, z, cell id}. */
        private double[] cell(Ctx c, double nx, double nz) {
            double w = this.width[0];
            double h = w * Math.sqrt(3);
            double px = nx * c.hx;
            double pz = nz * c.hz;
            double ax = Math.round(px / w) * w;
            double az = Math.round(pz / h) * h;
            double bx = Math.floor(px / w) * w + w / 2;
            double bz = Math.floor(pz / h) * h + h / 2;
            boolean a = sq(px - ax) + sq(pz - az) <= sq(px - bx) + sq(pz - bz);
            double cx = a ? ax : bx;
            double cz = a ? az : bz;
            return new double[] {cx, cz, hash(Math.round(cx * 2), Math.round(cz * 2), c.seed)};
        }

        private double top(Ctx c, double[] cell) {
            double r = Math.sqrt(sq(cell[0] / c.hx) + sq(cell[1] / c.hz));
            if (r > 0.95) {
                return -2;
            }
            double mound = 1 - r * r / 0.9;
            return -1 + 2 * mound * (0.7 + cell[2] * 0.3) + c.rough * 0.1 * c.large(cell[0] / c.hx, 0, cell[1] / c.hz, 95);
        }

        Kind kind(Ctx c, double nx, double ny, double nz) {
            double[] cell = this.cell(c, nx, nz);
            // Joints between the segments of a column, at a different height in every column
            double y = (ny + 1) * c.hy + cell[2] * 4;
            return Math.floorMod((int) Math.floor(y), 4) == 0 ? Kind.ACCENT : Kind.STONE;
        }

        boolean inside(Ctx c, double nx, double ny, double nz) {
            double[] cell = this.cell(c, nx, nz);
            // Every column counts as its own stone for the colourful palette
            HIT.get()[0] = (int) Math.round(cell[0] * 7 + cell[1] * 13);
            return ny <= this.top(c, cell);
        }
    }

}
