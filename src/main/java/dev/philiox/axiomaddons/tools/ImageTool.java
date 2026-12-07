package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.block_maps.BlockColourMap;
import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import imgui.moulberry92.type.ImString;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds a picture from an image file: pixel art on a wall or the floor, a relief whose depth follows the
 * brightness, or a cut out statue (the silhouette extruded). Colours are matched to blocks by their texture
 * colour, optionally with dithering and a smaller palette.
 */
public class ImageTool extends PointEditTool {

    private static final String[] MODE_KEYS = {"wall", "floor", "relief", "cutout"};
    private static final int WALL = 0;
    private static final int FLOOR = 1;
    private static final int RELIEF = 2;
    private static final int CUTOUT = 3;

    private static final String[] PALETTE_KEYS = {"all", "wool", "concrete", "terracotta", "colourful", "grey"};

    private final ImString path = new ImString(512);
    private final int[] mode = {WALL};
    private final int[] width = {64};
    private final int[] palette = {0};
    private boolean dither = true;
    private final int[] depth = {6};
    private boolean invertDepth = false;
    private final float[] brightness = {0f};
    private final float[] saturation = {1f};

    private BufferedImage image = null;
    private String loadedPath = "";
    private long loadedModified = 0;
    private String error = null;

    @Override
    protected String id() {
        return "image";
    }

    @Override
    public String name() {
        return t("tool.image");
    }

    @Override
    public char iconChar() {
        return AddonIcons.IMAGE;
    }

    @Override
    protected String historyKey() {
        return "history.image";
    }

    private void load() {
        String file = this.path.get().trim();
        if (file.startsWith("\"") && file.endsWith("\"") && file.length() > 1) {
            file = file.substring(1, file.length() - 1);
        }
        File f = new File(file);
        if (file.isEmpty()) {
            this.image = null;
            this.error = null;
            return;
        }
        if (file.equals(this.loadedPath) && f.lastModified() == this.loadedModified && this.image != null) {
            return;
        }
        try {
            this.image = ImageIO.read(f);
            this.error = this.image == null ? t("image.error_format") : null;
        } catch (Exception e) {
            this.image = null;
            this.error = t("image.error_read", e.getMessage());
        }
        this.loadedPath = file;
        this.loadedModified = f.lastModified();
    }

    // Colour matching

    private static double[] lab(int rgb) {
        double r = lin(((rgb >> 16) & 255) / 255.0);
        double g = lin(((rgb >> 8) & 255) / 255.0);
        double b = lin((rgb & 255) / 255.0);
        double x = (r * 0.4124 + g * 0.3576 + b * 0.1805) / 0.95047;
        double y = r * 0.2126 + g * 0.7152 + b * 0.0722;
        double z = (r * 0.0193 + g * 0.1192 + b * 0.9505) / 1.08883;
        double fx = f(x);
        double fy = f(y);
        double fz = f(z);
        return new double[] {116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)};
    }

    private static double lin(double c) {
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double f(double t) {
        return t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16.0 / 116;
    }

    private record Entry(BlockState state, double l, double a, double b) {
    }

    private List<Entry> restricted() {
        String filter = PALETTE_KEYS[this.palette[0]];
        if (filter.equals("all")) {
            return null;
        }
        List<Entry> list = new ArrayList<>();
        for (Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
            boolean ok = switch (filter) {
                case "wool" -> id.endsWith("_wool");
                case "concrete" -> id.endsWith("_concrete");
                case "terracotta" -> id.endsWith("terracotta") && !id.contains("glazed");
                case "colourful" -> id.endsWith("_wool") || id.endsWith("_concrete") || (id.endsWith("terracotta") && !id.contains("glazed"));
                case "grey" -> id.equals("white_concrete") || id.equals("light_gray_concrete") || id.equals("gray_concrete")
                    || id.equals("black_concrete") || id.equals("white_wool") || id.equals("light_gray_wool") || id.equals("gray_wool")
                    || id.equals("black_wool") || id.equals("smooth_stone") || id.equals("stone") || id.equals("andesite")
                    || id.equals("deepslate") || id.equals("blackstone") || id.equals("calcite") || id.equals("tuff");
                default -> false;
            };
            if (ok) {
                Vec3 lab = BlockColourMap.getLab(block);
                list.add(new Entry(block.defaultBlockState(), lab.x, lab.y, lab.z));
            }
        }
        return list;
    }

    private BlockState match(double l, double a, double b, List<Entry> restricted, Int2ObjectOpenHashMap<BlockState> cache) {
        int key = ((int) Math.clamp(l, 0, 100) * 2) << 18 | ((int) Math.clamp(a + 128, 0, 255)) << 9 | (int) Math.clamp(b + 128, 0, 255);
        BlockState cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        BlockState best = null;
        if (restricted != null) {
            double bestD = Double.MAX_VALUE;
            for (Entry e : restricted) {
                double d = (e.l - l) * (e.l - l) + (e.a - a) * (e.a - a) + (e.b - b) * (e.b - b);
                if (d < bestD) {
                    bestD = d;
                    best = e.state;
                }
            }
        } else {
            int flags = BlockColourMap.FLAG_SOLID | BlockColourMap.FLAG_OPAQUE | BlockColourMap.FLAG_FULL_CUBE
                | BlockColourMap.FLAG_NO_ORES | BlockColourMap.FLAG_NO_GLAZED_TERRACOTTA | BlockColourMap.FLAG_NO_TILE_ENTITIES;
            best = BlockFilter.firstAllowed(BlockColourMap.getNearestLabN(l, a, b, 32, flags), true);
        }
        if (best == null) {
            best = Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        cache.put(key, best);
        return best;
    }

    // Building

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        this.load();
        BufferedImage img = this.image;
        if (img == null) {
            return;
        }
        int w = Math.max(1, this.width[0]);
        int h = Math.max(1, (int) Math.round(w * img.getHeight() / (double) img.getWidth()));
        // Average colour and alpha per block
        double[][] l = new double[w][h];
        double[][] a = new double[w][h];
        double[][] b = new double[w][h];
        boolean[][] solid = new boolean[w][h];
        double sx = img.getWidth() / (double) w;
        double sy = img.getHeight() / (double) h;
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                int x0 = (int) (i * sx);
                int x1 = Math.max(x0 + 1, (int) ((i + 1) * sx));
                int y0 = (int) (j * sy);
                int y1 = Math.max(y0 + 1, (int) ((j + 1) * sy));
                double r = 0, g = 0, bl = 0, al = 0;
                int n = 0;
                int stepX = Math.max(1, (x1 - x0) / 6);
                int stepY = Math.max(1, (y1 - y0) / 6);
                for (int px = x0; px < x1 && px < img.getWidth(); px += stepX) {
                    for (int py = y0; py < y1 && py < img.getHeight(); py += stepY) {
                        int argb = img.getRGB(px, py);
                        double alpha = ((argb >>> 24) & 255) / 255.0;
                        r += ((argb >> 16) & 255) * alpha;
                        g += ((argb >> 8) & 255) * alpha;
                        bl += (argb & 255) * alpha;
                        al += alpha;
                        n++;
                    }
                }
                solid[i][j] = n > 0 && al / n >= 0.5;
                if (al > 0) {
                    int rgb = adjust((int) (r / al), (int) (g / al), (int) (bl / al), this.brightness[0], this.saturation[0]);
                    double[] lab = lab(rgb);
                    l[i][j] = lab[0];
                    a[i][j] = lab[1];
                    b[i][j] = lab[2];
                }
            }
        }

        // Orientation: the picture faces the player, its left edge at their left
        double vx = this.viewFrom.x - (anchor.getX() + 0.5);
        double vz = this.viewFrom.z - (anchor.getZ() + 0.5);
        boolean alongX = Math.abs(vz) >= Math.abs(vx);
        int right;
        if (alongX) {
            right = vz >= 0 ? 1 : -1;
        } else {
            right = vx >= 0 ? -1 : 1;
        }
        int toward = alongX ? (vz >= 0 ? 1 : -1) : (vx >= 0 ? 1 : -1);

        List<Entry> restricted = this.restricted();
        Int2ObjectOpenHashMap<BlockState> cache = new Int2ObjectOpenHashMap<>();
        boolean doDither = this.dither;
        for (int j = h - 1; j >= 0; j--) {
            for (int i = 0; i < w; i++) {
                if (!solid[i][j]) {
                    continue;
                }
                BlockState state = this.match(l[i][j], a[i][j], b[i][j], restricted, cache);
                if (doDither) {
                    Vec3 got = BlockColourMap.getLab(state.getBlock());
                    double el = l[i][j] - got.x;
                    double ea = a[i][j] - got.y;
                    double eb = b[i][j] - got.z;
                    spread(l, a, b, solid, i + 1, j, el, ea, eb, 7 / 16.0);
                    spread(l, a, b, solid, i - 1, j - 1, el, ea, eb, 3 / 16.0);
                    spread(l, a, b, solid, i, j - 1, el, ea, eb, 5 / 16.0);
                    spread(l, a, b, solid, i + 1, j - 1, el, ea, eb, 1 / 16.0);
                }
                int u = i - w / 2;
                int up = h - 1 - j; // image row 0 is the top
                switch (this.mode[0]) {
                    case FLOOR -> {
                        // Lying on the clicked block, the top of the picture away from the player
                        int far = (h - 1 - up) - h / 2;
                        int x = alongX ? anchor.getX() + u * right : anchor.getX() + far * toward;
                        int z = alongX ? anchor.getZ() + far * toward : anchor.getZ() + u * right;
                        canvas.set(x, anchor.getY(), z, state);
                    }
                    case RELIEF, CUTOUT -> {
                        int layers;
                        if (this.mode[0] == RELIEF) {
                            double lum = l[i][j] / 100.0;
                            layers = 1 + (int) Math.round((this.invertDepth ? 1 - lum : lum) * (this.depth[0] - 1));
                        } else {
                            layers = this.depth[0];
                        }
                        for (int k = 0; k < layers; k++) {
                            int x = alongX ? anchor.getX() + u * right : anchor.getX() + k * toward;
                            int z = alongX ? anchor.getZ() + k * toward : anchor.getZ() + u * right;
                            canvas.set(x, anchor.getY() + 1 + up, z, state);
                        }
                    }
                    default -> {
                        int x = alongX ? anchor.getX() + u * right : anchor.getX();
                        int z = alongX ? anchor.getZ() : anchor.getZ() + u * right;
                        canvas.set(x, anchor.getY() + 1 + up, z, state);
                    }
                }
            }
        }
    }

    private static void spread(double[][] l, double[][] a, double[][] b, boolean[][] solid, int i, int j,
                               double el, double ea, double eb, double weight) {
        if (i < 0 || j < 0 || i >= l.length || j >= l[0].length || !solid[i][j]) {
            return;
        }
        l[i][j] += el * weight;
        a[i][j] += ea * weight;
        b[i][j] += eb * weight;
    }

    private static int adjust(int r, int g, int b, float brightness, float saturation) {
        double grey = r * 0.299 + g * 0.587 + b * 0.114;
        double nr = grey + (r - grey) * saturation + brightness * 255;
        double ng = grey + (g - grey) * saturation + brightness * 255;
        double nb = grey + (b - grey) * saturation + brightness * 255;
        return ((int) Math.clamp(nr, 0, 255) << 16) | ((int) Math.clamp(ng, 0, 255) << 8) | (int) Math.clamp(nb, 0, 255);
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = false;
        ImGui.textWrapped(t("image.path_hint"));
        ImGui.setNextItemWidth(-1);
        if (ImGui.inputText("##philiox_image_path", this.path)) {
            changed = true;
        }
        if (ImGui.button(t("image.reload"))) {
            this.loadedPath = "";
            changed = true;
        }
        this.load();
        if (this.error != null) {
            ImGui.textWrapped(this.error);
        } else if (this.image != null) {
            int h = (int) Math.round(this.width[0] * this.image.getHeight() / (double) this.image.getWidth());
            ImGui.sameLine();
            ImGui.text(t("image.size", this.image.getWidth(), this.image.getHeight(), this.width[0], h));
        }
        changed |= TreeTool.combo("image.mode", this.mode, MODE_KEYS, "image.mode.");
        changed |= ImGui.sliderInt(t("image.width"), this.width, 4, 512);
        if (this.mode[0] == RELIEF || this.mode[0] == CUTOUT) {
            changed |= ImGui.sliderInt(t("image.depth"), this.depth, 1, 32);
        }
        if (this.mode[0] == RELIEF) {
            if (ImGui.checkbox(t("image.invert"), this.invertDepth)) {
                this.invertDepth = !this.invertDepth;
                changed = true;
            }
        }
        changed |= TreeTool.combo("image.palette", this.palette, PALETTE_KEYS, "image.palette.");
        if (ImGui.checkbox(t("image.dither"), this.dither)) {
            this.dither = !this.dither;
            changed = true;
        }
        changed |= ImGui.sliderFloat(t("image.brightness"), this.brightness, -0.5f, 0.5f, "%.2f");
        changed |= ImGui.sliderFloat(t("image.saturation"), this.saturation, 0.0f, 2.0f, "%.2f");
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putString("Path", this.path.get());
        tag.putInt("Mode", this.mode[0]);
        tag.putInt("Width", this.width[0]);
        tag.putInt("Palette", this.palette[0]);
        tag.putBoolean("Dither", this.dither);
        tag.putInt("Depth", this.depth[0]);
        tag.putBoolean("Invert", this.invertDepth);
        tag.putFloat("Brightness", this.brightness[0]);
        tag.putFloat("Saturation", this.saturation[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.path.set(tag.getStringOr("Path", ""));
        this.mode[0] = Math.clamp(tag.getIntOr("Mode", 0), 0, MODE_KEYS.length - 1);
        this.width[0] = Math.clamp(tag.getIntOr("Width", 64), 4, 512);
        this.palette[0] = Math.clamp(tag.getIntOr("Palette", 0), 0, PALETTE_KEYS.length - 1);
        this.dither = tag.getBooleanOr("Dither", true);
        this.depth[0] = Math.clamp(tag.getIntOr("Depth", 6), 1, 32);
        this.invertDepth = tag.getBooleanOr("Invert", false);
        this.brightness[0] = tag.getFloatOr("Brightness", 0f);
        this.saturation[0] = tag.getFloatOr("Saturation", 1f);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
