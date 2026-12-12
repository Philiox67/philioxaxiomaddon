package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import dev.philiox.axiomaddons.Dice;
import imgui.moulberry92.ImGui;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The pattern source of the gradient fill: floor and wall patterns made of fixed blocks, without any colour
 * transition. Every part of a pattern (bricks, joints, border, field, ...) has its own block list; with several
 * blocks in a list every brick, plank or tile takes one of them at random, or every single block does.
 *
 * The pattern lies on the thinnest side of the selection (a floor, a wall or a ceiling) and starts at its corner,
 * so the selection size decides where borders and the middle of a rug are.
 */
final class FloorPatternFill {

    /** A pattern with its parts; patterns with joints get a joint part after them. */
    private record Pattern(String key, boolean joints, boolean length, boolean border, String... parts) {
    }

    private static final Pattern[] PATTERNS = {
        new Pattern("running_bond", true, true, false, "bricks"),
        new Pattern("stack_bond", true, true, false, "bricks"),
        new Pattern("flemish_bond", true, true, false, "bricks", "headers"),
        new Pattern("herringbone", true, true, false, "bricks", "bricks_b"),
        new Pattern("basket_weave", true, true, false, "bricks", "bricks_b"),
        new Pattern("hopscotch", true, true, false, "big", "small"),
        new Pattern("planks", true, true, false, "planks"),
        new Pattern("wood_herringbone", true, true, false, "planks", "planks_b"),
        new Pattern("chevron", true, true, false, "planks", "planks_b"),
        new Pattern("parquet", true, true, false, "planks", "planks_b"),
        new Pattern("rug_classic", false, false, true, "border", "trim", "field", "motif"),
        new Pattern("rug_diamonds", false, false, true, "border", "trim", "field", "motif"),
        new Pattern("rug_stripes", false, false, true, "border", "trim", "field", "motif"),
        new Pattern("rug_checker", false, false, true, "border", "trim", "field", "motif"),
        new Pattern("rug_round", false, false, true, "border", "trim", "field", "motif"),
        new Pattern("checker", false, false, false, "tiles", "tiles_b"),
        new Pattern("diagonal_checker", false, false, false, "tiles", "tiles_b"),
        new Pattern("tiles", true, false, false, "tiles"),
        new Pattern("octagon_dot", false, false, false, "tiles", "dots"),
        new Pattern("hexagons", true, false, false, "tiles", "tiles_b", "tiles_c"),
        new Pattern("stones", true, false, false, "stones"),
        new Pattern("stripes", false, false, false, "tiles", "tiles_b"),
        new Pattern("squares", false, false, false, "tiles", "tiles_b"),
        new Pattern("random", false, false, false, "tiles"),
    };
    private static final String[] PATTERN_KEYS = keys();

    private static String[] keys() {
        String[] result = new String[PATTERNS.length];
        for (int i = 0; i < PATTERNS.length; i++) {
            result[i] = PATTERNS[i].key();
        }
        return result;
    }

    private static final String JOINTS = "joints";
    private static final String[] MIX_KEYS = {"piece", "block"};

    private final int[] pattern = {0};
    private final int[] width = {2};
    private final int[] length = {4};
    private final int[] joint = {0};
    private final int[] border = {2};
    private final int[] mix = {0};
    private final int[] variant = {1};
    private boolean rotate = false;
    private final Map<String, BlockListUi> parts = new LinkedHashMap<>();

    FloorPatternFill() {
        this.part("bricks", Blocks.BRICKS);
        this.part("bricks_b", Blocks.MUD_BRICKS);
        this.part("headers", Blocks.POLISHED_GRANITE);
        this.part("big", Blocks.POLISHED_ANDESITE);
        this.part("small", Blocks.POLISHED_DEEPSLATE);
        this.part("planks", Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS);
        this.part("planks_b", Blocks.DARK_OAK_PLANKS);
        this.part("border", Blocks.BLUE_WOOL);
        this.part("trim", Blocks.YELLOW_WOOL);
        this.part("field", Blocks.RED_WOOL);
        this.part("motif", Blocks.ORANGE_WOOL);
        this.part("tiles", Blocks.WHITE_CONCRETE);
        this.part("tiles_b", Blocks.BLACK_CONCRETE);
        this.part("tiles_c", Blocks.GRAY_CONCRETE);
        this.part("dots", Blocks.BLACK_CONCRETE);
        this.part("stones", Blocks.STONE, Blocks.ANDESITE, Blocks.COBBLESTONE);
        this.part(JOINTS, Blocks.SMOOTH_STONE);
    }

    private void part(String key, Block... defaults) {
        List<BlockState> states = new ArrayList<>();
        for (Block block : defaults) {
            states.add(block.defaultBlockState());
        }
        this.parts.put(key, new BlockListUi(states, 1, 8, 6000 + this.parts.size() * 40));
    }

    private static String t(String key) {
        return I18n.get("philioxaxiomaddons." + key);
    }

    // ---- Pattern evaluation ----

    /** Result of one lookup: the part index (-1 leaves the block alone) and the piece it belongs to. */
    private static final class Piece {
        int part;
        int p1;
        int p2;
        int p3;

        void set(int part, int p1, int p2, int p3) {
            this.part = part;
            this.p1 = p1;
            this.p2 = p2;
            this.p3 = p3;
        }

        boolean same(Piece other) {
            return this.part == other.part && this.p1 == other.p1 && this.p2 == other.p2 && this.p3 == other.p3;
        }
    }

    /** Evaluates the pattern at (a, b) on the surface; wa and wb are the surface size. */
    private void eval(int a, int b, int wa, int wb, long seed, Piece out) {
        int w = Math.max(1, this.width[0]);
        int l = Math.max(1, this.length[0]);
        switch (PATTERNS[this.pattern[0]].key()) {
            case "running_bond" -> {
                int row = Math.floorDiv(b, w);
                int offset = Math.floorMod(row, 2) == 1 ? l / 2 : 0;
                out.set(0, row, Math.floorDiv(a + offset, l), 0);
            }
            case "stack_bond" -> out.set(0, Math.floorDiv(b, w), Math.floorDiv(a, l), 0);
            case "flemish_bond" -> {
                int row = Math.floorDiv(b, w);
                int unit = l + w;
                int aa = a + (Math.floorMod(row, 2) == 1 ? unit / 2 : 0);
                int part = Math.floorMod(aa, unit) < l ? 0 : 1;
                out.set(part, row, Math.floorDiv(aa, unit), part);
            }
            case "herringbone", "wood_herringbone" -> herringbone(a, b, w, l, out);
            case "basket_weave" -> {
                int n = Math.max(2, Math.round(l / (float) w));
                int i = Math.floorDiv(a, w);
                int j = Math.floorDiv(b, w);
                int bi = Math.floorDiv(i, n);
                int bj = Math.floorDiv(j, n);
                if (Math.floorMod(bi + bj, 2) == 0) {
                    out.set(0, bi, bj, j * 2);
                } else {
                    out.set(1, bi, bj, i * 2 + 1);
                }
            }
            case "hopscotch" -> hopscotch(a, b, l, w, out);
            case "planks" -> {
                int row = Math.floorDiv(b, w);
                int aa = a + (int) (Fx.rand(row, 0, 0, seed) * l);
                int k = Math.floorDiv(aa, l);
                if (aa < k * l + (int) (Fx.rand(row, k, 1, seed) * l * 0.5)) {
                    k--;
                }
                out.set(0, row, k, 0);
            }
            case "chevron" -> {
                int column = Math.floorDiv(a, l);
                int inside = Math.floorMod(a, l);
                int v = b + (Math.floorMod(column, 2) == 0 ? inside : l - 1 - inside);
                int part = Math.floorMod(column, 2);
                out.set(part, column, Math.floorDiv(v, w), part);
            }
            case "parquet" -> {
                int size = Math.max(w * 2, l);
                int bi = Math.floorDiv(a, size);
                int bj = Math.floorDiv(b, size);
                if (Math.floorMod(bi + bj, 2) == 0) {
                    out.set(0, bi, bj, Math.floorDiv(b, w) * 2);
                } else {
                    out.set(1, bi, bj, Math.floorDiv(a, w) * 2 + 1);
                }
            }
            case "rug_classic", "rug_diamonds", "rug_stripes", "rug_checker" -> this.rug(a, b, wa, wb, w, out);
            case "rug_round" -> this.roundRug(a, b, wa, wb, w, out);
            case "checker" -> {
                int i = Math.floorDiv(a, w);
                int j = Math.floorDiv(b, w);
                out.set(Math.floorMod(i + j, 2), i, j, 0);
            }
            case "diagonal_checker" -> {
                int i = Math.floorDiv(a + b, w);
                int j = Math.floorDiv(a - b, w);
                out.set(Math.floorMod(i + j, 2), i, j, 0);
            }
            case "tiles" -> out.set(0, Math.floorDiv(a, w), Math.floorDiv(b, w), 0);
            case "octagon_dot" -> octagon(a, b, Math.max(3, w), out);
            case "hexagons" -> hexagon(a, b, w, out);
            case "stones" -> stones(a, b, Math.max(2, w), seed, out);
            case "stripes" -> {
                int i = Math.floorDiv(a, w);
                out.set(Math.floorMod(i, 2), i, 0, 0);
            }
            case "squares" -> {
                int ring = Math.floorDiv(Math.min(Math.min(a, wa - 1 - a), Math.min(b, wb - 1 - b)), w);
                out.set(Math.floorMod(ring, 2), ring, 0, 0);
            }
            default -> out.set(0, a, b, 7);
        }
    }

    /**
     * Herringbone of 1 x n bricks on a grid of w blocks. One staircase of bricks covers 2n diagonals: the n
     * diagonals right of it are the lying bricks of each row, the n left of it the standing bricks of each column.
     */
    private static void herringbone(int a, int b, int w, int l, Piece out) {
        int n = Math.max(2, Math.round(l / (float) w));
        int i = Math.floorDiv(a, w);
        int j = Math.floorDiv(b, w);
        int d = i - j;
        int stair = Math.floorDiv(d + n, 2 * n);
        int s = Math.floorMod(d + n, 2 * n) - n;
        if (s >= 0) {
            out.set(0, stair, j, 0);
        } else {
            out.set(1, stair, i, 1);
        }
    }

    /** Big squares of size big with small squares between them, on the lattice (big, small) and (-small, big). */
    private static void hopscotch(int a, int b, int big, int small, Piece out) {
        if (small >= big) {
            small = Math.max(1, big / 2);
        }
        double det = (double) big * big + (double) small * small;
        int k0 = (int) Math.floor((a * (double) big + b * (double) small) / det);
        int m0 = (int) Math.floor((-a * (double) small + b * (double) big) / det);
        for (int dk = -2; dk <= 2; dk++) {
            for (int dm = -2; dm <= 2; dm++) {
                int k = k0 + dk;
                int m = m0 + dm;
                int rx = a - (k * big - m * small);
                int ry = b - (k * small + m * big);
                if (rx >= 0 && rx < big && ry >= 0 && ry < big) {
                    out.set(0, k, m, 0);
                    return;
                }
                if (rx >= big - small && rx < big && ry >= big && ry < big + small) {
                    out.set(1, k, m, 1);
                    return;
                }
            }
        }
        out.set(0, k0, m0, 0);
    }

    /** Border, a trim line and the field of a rectangular rug with its motif. */
    private void rug(int a, int b, int wa, int wb, int w, Piece out) {
        int edge = Math.min(Math.min(a, wa - 1 - a), Math.min(b, wb - 1 - b));
        int frame = Math.max(1, this.border[0]);
        if (edge < frame) {
            out.set(0, 0, 0, 0);
            return;
        }
        if (edge < frame + 1) {
            out.set(1, 0, 0, 0);
            return;
        }
        int ia = a - frame - 1;
        int ib = b - frame - 1;
        int iwa = wa - 2 * (frame + 1);
        int iwb = wb - 2 * (frame + 1);
        int part = switch (PATTERNS[this.pattern[0]].key()) {
            case "rug_diamonds" -> {
                int period = 2 * w;
                double da = Math.abs(Math.floorMod(ia, period) - (period - 1) / 2.0);
                double db = Math.abs(Math.floorMod(ib, period) - (period - 1) / 2.0);
                yield da + db <= w / 2.0 ? 3 : 2;
            }
            case "rug_stripes" -> Math.floorMod(Math.floorDiv(ib, w), 2) == 1 ? 3 : 2;
            case "rug_checker" -> Math.floorMod(Math.floorDiv(ia, w) + Math.floorDiv(ib, w), 2) == 1 ? 3 : 2;
            default -> {
                // A diamond medallion in the middle with a trim outline and a centre, plus corner pieces
                double ca = (iwa - 1) / 2.0;
                double cb = (iwb - 1) / 2.0;
                double dd = Math.abs(ia - ca) / Math.max(1, iwa / 2.0) + Math.abs(ib - cb) / Math.max(1, iwb / 2.0);
                if (dd < 0.15 || (dd >= 0.5 && dd < 0.58)) {
                    yield 1;
                }
                int corner = Math.min(Math.min(ia + ib, (iwa - 1 - ia) + ib), Math.min(ia + (iwb - 1 - ib), (iwa - 1 - ia) + (iwb - 1 - ib)));
                yield dd < 0.5 || corner < w * 2 ? 3 : 2;
            }
        };
        out.set(part, 0, 0, 0);
    }

    /** A round rug: blocks outside the circle stay as they are. */
    private void roundRug(int a, int b, int wa, int wb, int w, Piece out) {
        double radius = Math.min(wa, wb) / 2.0;
        double r = Math.hypot(a + 0.5 - wa / 2.0, b + 0.5 - wb / 2.0);
        if (r > radius) {
            out.set(-1, 0, 0, 0);
            return;
        }
        double fromEdge = radius - r;
        int frame = Math.max(1, this.border[0]);
        if (fromEdge < frame) {
            out.set(0, 0, 0, 0);
        } else if (fromEdge < frame + 1 || r < Math.max(1, w * 0.75)) {
            out.set(1, 0, 0, 0);
        } else {
            int ring = (int) Math.floor((fromEdge - frame - 1) / w);
            out.set(Math.floorMod(ring, 2) == 0 ? 2 : 3, ring, 0, 0);
        }
    }

    /** Octagon tiles of size p with small square dots where four of them meet. */
    private static void octagon(int a, int b, int p, Piece out) {
        int i = Math.floorDiv(a, p);
        int j = Math.floorDiv(b, p);
        int x = Math.floorMod(a, p);
        int y = Math.floorMod(b, p);
        int cut = Math.max(1, p / 3);
        if (x + y < cut) {
            out.set(1, i, j, 1);
        } else if ((p - 1 - x) + y < cut) {
            out.set(1, i + 1, j, 1);
        } else if (x + (p - 1 - y) < cut) {
            out.set(1, i, j + 1, 1);
        } else if ((p - 1 - x) + (p - 1 - y) < cut) {
            out.set(1, i + 1, j + 1, 1);
        } else {
            out.set(0, i, j, 0);
        }
    }

    /** Pointy topped hexagons of radius size, in three colours so no two neighbours match. */
    private static void hexagon(int a, int b, int size, Piece out) {
        double x = a + 0.5;
        double y = b + 0.5;
        double q = (Math.sqrt(3) / 3 * x - y / 3) / size;
        double r = (2.0 / 3 * y) / size;
        double s = -q - r;
        long rq = Math.round(q);
        long rr = Math.round(r);
        long rs = Math.round(s);
        double dq = Math.abs(rq - q);
        double dr = Math.abs(rr - r);
        double ds = Math.abs(rs - s);
        if (dq > dr && dq > ds) {
            rq = -rr - rs;
        } else if (dr > ds) {
            rr = -rq - rs;
        }
        out.set((int) Math.floorMod(rq - rr, 3), (int) rq, (int) rr, 0);
    }

    /** Irregular stones: every block belongs to the nearest of jittered points on a grid of size. */
    private static void stones(int a, int b, int size, long seed, Piece out) {
        int ci = Math.floorDiv(a, size);
        int cj = Math.floorDiv(b, size);
        double best = Double.MAX_VALUE;
        int bi = ci;
        int bj = cj;
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                double px = (i + 0.15 + Fx.rand(i, j, 2, seed) * 0.7) * size;
                double py = (j + 0.15 + Fx.rand(i, j, 3, seed) * 0.7) * size;
                double d = Build.sq(a + 0.5 - px) + Build.sq(b + 0.5 - py);
                if (d < best) {
                    best = d;
                    bi = i;
                    bj = j;
                }
            }
        }
        out.set(0, bi, bj, 0);
    }

    // ---- Filling ----

    void fill(ChunkedBlockRegion out, SelectionBuffer selection, ClientLevel level, BlockPos min, BlockPos max,
              boolean onlyExisting) {
        Pattern p = PATTERNS[this.pattern[0]];
        int extentX = max.getX() - min.getX();
        int extentY = max.getY() - min.getY();
        int extentZ = max.getZ() - min.getZ();
        int normal = extentY <= extentX && extentY <= extentZ ? 1 : extentX <= extentZ ? 0 : 2;
        int wa = (normal == 0 ? extentZ : extentX) + 1;
        int wb = (normal == 1 ? extentZ : extentY) + 1;
        if (this.rotate) {
            int swap = wa;
            wa = wb;
            wb = swap;
        }
        List<List<BlockState>> blocks = new ArrayList<>();
        for (String part : p.parts()) {
            blocks.add(this.parts.get(part).blocks());
        }
        int jointPart = blocks.size();
        blocks.add(this.parts.get(JOINTS).blocks());
        int joint = p.joints() ? this.joint[0] : 0;
        boolean perPiece = this.mix[0] == 0;
        long seed = this.variant[0] * 92821L;
        Piece piece = new Piece();
        Piece other = new Piece();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    if (!selection.contains(x, y, z) || (onlyExisting && level.getBlockState(pos.set(x, y, z)).isAir())) {
                        continue;
                    }
                    int a = (normal == 0 ? z - min.getZ() : x - min.getX());
                    int b = (normal == 1 ? z - min.getZ() : y - min.getY());
                    if (this.rotate) {
                        int swap = a;
                        a = b;
                        b = swap;
                    }
                    this.eval(a, b, wa, wb, seed, piece);
                    if (piece.part < 0) {
                        continue;
                    }
                    int part = piece.part;
                    if (joint > 0 && this.isJoint(a, b, wa, wb, seed, joint, piece, other)) {
                        part = jointPart;
                    }
                    List<BlockState> list = blocks.get(part);
                    if (list.isEmpty()) {
                        continue;
                    }
                    BlockState state;
                    if (list.size() == 1) {
                        state = list.getFirst();
                    } else if (perPiece && part != jointPart) {
                        state = list.get((int) (Fx.rand(piece.p1, piece.p2, piece.p3 * 31 + part, seed) * list.size()));
                    } else {
                        state = list.get((int) (Fx.rand(x, y, z, seed) * list.size()));
                    }
                    out.addBlock(x, y, z, state);
                }
            }
        }
    }

    /**
     * A block is a joint when a block up to joint blocks further along a (or along b, if the pieces are thicker
     * than the joint) belongs to another piece. So every piece gets the joint on two of its sides.
     */
    private boolean isJoint(int a, int b, int wa, int wb, long seed, int joint, Piece piece, Piece other) {
        boolean acrossToo = this.width[0] > joint;
        for (int d = 1; d <= joint; d++) {
            this.eval(a + d, b, wa, wb, seed, other);
            if (!other.same(piece)) {
                return true;
            }
            if (acrossToo) {
                this.eval(a, b + d, wa, wb, seed, other);
                if (!other.same(piece)) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---- Options ----

    /** @return whether something changed */
    boolean display() {
        Pattern p = PATTERNS[this.pattern[0]];
        boolean changed = TreeTool.combo("floor.pattern", this.pattern, PATTERN_KEYS, "floor.pattern.");
        p = PATTERNS[this.pattern[0]];
        changed |= ImGui.sliderInt(t(p.length() ? "floor.width" : "floor.size"), this.width, 1, 16);
        if (p.length()) {
            changed |= ImGui.sliderInt(t("floor.length"), this.length, 1, 32);
        }
        if (p.border()) {
            changed |= ImGui.sliderInt(t("floor.border"), this.border, 1, 16);
        }
        if (p.joints()) {
            changed |= ImGui.sliderInt(t("floor.joint"), this.joint, 0, 4);
        }
        if (ImGui.checkbox(t("floor.rotate"), this.rotate)) {
            this.rotate = !this.rotate;
            changed = true;
        }
        changed |= TreeTool.combo("floor.mix", this.mix, MIX_KEYS, "floor.mix.");
        changed |= Dice.slider(t("weather.variant"), this.variant, 1, 99);
        for (String part : p.parts()) {
            ImGuiHelper.separatorWithText(t("floor.part." + part));
            changed |= this.parts.get(part).display(t("floor.add_block"));
        }
        if (p.joints() && this.joint[0] > 0) {
            ImGuiHelper.separatorWithText(t("floor.part." + JOINTS));
            changed |= this.parts.get(JOINTS).display(t("floor.add_block"));
        }
        ImGui.textWrapped(t("floor.hint"));
        return changed;
    }

    void write(CompoundTag tag) {
        tag.putInt("FloorPattern", this.pattern[0]);
        tag.putInt("FloorWidth", this.width[0]);
        tag.putInt("FloorLength", this.length[0]);
        tag.putInt("FloorJoint", this.joint[0]);
        tag.putInt("FloorBorder", this.border[0]);
        tag.putInt("FloorMix", this.mix[0]);
        tag.putInt("FloorVariant", this.variant[0]);
        tag.putBoolean("FloorRotate", this.rotate);
        for (Map.Entry<String, BlockListUi> entry : this.parts.entrySet()) {
            entry.getValue().write(tag, "FloorPart_" + entry.getKey());
        }
    }

    void read(CompoundTag tag) {
        this.pattern[0] = Math.clamp(tag.getIntOr("FloorPattern", 0), 0, PATTERNS.length - 1);
        this.width[0] = Math.clamp(tag.getIntOr("FloorWidth", 2), 1, 16);
        this.length[0] = Math.clamp(tag.getIntOr("FloorLength", 4), 1, 32);
        this.joint[0] = Math.clamp(tag.getIntOr("FloorJoint", 0), 0, 4);
        this.border[0] = Math.clamp(tag.getIntOr("FloorBorder", 2), 1, 16);
        this.mix[0] = Math.clamp(tag.getIntOr("FloorMix", 0), 0, MIX_KEYS.length - 1);
        this.variant[0] = Math.clamp(tag.getIntOr("FloorVariant", 1), 1, 99);
        this.rotate = tag.getBooleanOr("FloorRotate", false);
        for (Map.Entry<String, BlockListUi> entry : this.parts.entrySet()) {
            entry.getValue().read(tag, "FloorPart_" + entry.getKey());
        }
    }
}
