package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.List;

/**
 * Hanging connections between clicked points, for floating islands and fantasy builds: thin or giant chains,
 * lantern garlands, overgrown vine ropes, rope bridges, glowing crystal bridges, ice arches and straight energy
 * beams. Each span between two points sags like a real chain, or arches up with a negative sag.
 */
public class ChainBridgeTool extends PathEditTool {

    private static final String[] STYLE_KEYS = {"chain", "giant_chain", "garland", "vine_rope", "rope_bridge",
        "crystal_bridge", "ice_bridge", "energy_beam"};
    private static final int CHAIN = 0;
    private static final int GIANT_CHAIN = 1;
    private static final int GARLAND = 2;
    private static final int VINE_ROPE = 3;
    private static final int ROPE_BRIDGE = 4;
    private static final int CRYSTAL_BRIDGE = 5;
    private static final int ICE_BRIDGE = 6;
    private static final int ENERGY_BEAM = 7;

    private final int[] style = {CHAIN};
    private final float[] sag = {0.15f};
    private final int[] width = {3};
    private final int[] thickness = {2};
    private final int[] spacing = {6};
    private final int[] colour = {0};
    private boolean anchors = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "chain_bridge";
    }

    @Override
    public String name() {
        return t("tool.chain_bridge");
    }

    @Override
    public char iconChar() {
        return AddonIcons.CHAIN;
    }

    @Override
    protected String historyKey() {
        return "history.chain_bridge";
    }

    private static boolean isBridge(int style) {
        return style == ROPE_BRIDGE || style == CRYSTAL_BRIDGE || style == ICE_BRIDGE;
    }

    @Override
    protected void build(Canvas canvas, List<Point> points) {
        long seed = this.variant[0] * 2203L;
        LongOpenHashSet rails = new LongOpenHashSet();
        for (int i = 0; i + 1 < points.size(); i++) {
            double[] a = start(points.get(i));
            double[] b = start(points.get(i + 1));
            this.span(canvas, a, b, rails, seed + i);
        }
        if (!rails.isEmpty()) {
            Build.connectAll(canvas, rails);
        }
        if (this.anchors) {
            for (Point p : points) {
                double[] c = start(p);
                this.anchor(canvas, (int) Math.floor(c[0]), (int) Math.floor(c[1]), (int) Math.floor(c[2]), seed);
            }
        }
    }

    /** Middle of the block in front of the clicked face. */
    private static double[] start(Point p) {
        BlockPos pos = p.pos().relative(p.face());
        return new double[] {pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5};
    }

    private void span(Canvas canvas, double[] a, double[] b, LongOpenHashSet rails, long seed) {
        double dx = b[0] - a[0];
        double dy = b[1] - a[1];
        double dz = b[2] - a[2];
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1) {
            return;
        }
        double drop = this.style[0] == ENERGY_BEAM ? 0 : this.sag[0] * length;
        int steps = Math.max(2, (int) Math.ceil(length * 3));
        // Side vector for decks: horizontal, across the span
        double sx = horizontal < 1e-6 ? 1 : -dz / horizontal;
        double sz = horizontal < 1e-6 ? 0 : dx / horizontal;
        Fx.Colour colour = Fx.colour(this.colour[0], 0);
        double travelled = 0;
        double lastFeature = -999;
        double[] prev = null;
        int linkIndex = 0;
        double nextLink = 0;

        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double x = a[0] + dx * t;
            double z = a[2] + dz * t;
            // Parabola, close enough to a hanging chain
            double y = a[1] + dy * t - drop * 4 * t * (1 - t);
            if (prev != null) {
                travelled += Math.sqrt(Build.sq(x - prev[0]) + Build.sq(y - prev[1]) + Build.sq(z - prev[2]));
            }
            double[] here = {x, y, z};
            // Local direction of the chain, for the chain axis
            double ty = dy - drop * 4 * (1 - 2 * t);
            Direction.Axis axis = Math.abs(ty) > horizontal * 0.9 ? Direction.Axis.Y
                : Math.abs(dx) >= Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z;
            int bx = (int) Math.floor(x);
            int by = (int) Math.floor(y);
            int bz = (int) Math.floor(z);
            boolean feature = travelled - lastFeature >= this.spacing[0];

            switch (this.style[0]) {
                case GIANT_CHAIN -> {
                    if (travelled >= nextLink) {
                        this.link(canvas, here, dx / length, (dy - drop * 4 * (1 - 2 * t)) / length, dz / length, linkIndex % 2 == 0);
                        linkIndex++;
                        nextLink = travelled + this.thickness[0] * 2.4;
                    }
                }
                case GARLAND -> {
                    canvas.setIfFree(bx, by, bz, Build.axis(Blocks.IRON_CHAIN.defaultBlockState(), axis));
                    if (feature && i > 0 && i < steps) {
                        lastFeature = travelled;
                        int hang = 1 + (int) (Fx.rand(bx, by, bz, seed) * 2);
                        for (int k = 1; k <= hang; k++) {
                            canvas.setIfFree(bx, by - k, bz, Blocks.IRON_CHAIN.defaultBlockState());
                        }
                        Block lamp = Fx.rand(bx, 1, bz, seed) < 0.25 ? Blocks.SOUL_LANTERN : Blocks.LANTERN;
                        canvas.setIfFree(bx, by - hang - 1, bz, Build.flag(lamp.defaultBlockState(), BlockStateProperties.HANGING, true));
                    }
                }
                case VINE_ROPE -> {
                    canvas.setIfFree(bx, by, bz, Blocks.MANGROVE_ROOTS.defaultBlockState());
                    if (Fx.rand(bx, by, bz, seed) < 0.35) {
                        canvas.setIfFree(bx, by + 1, bz, Blocks.MOSS_CARPET.defaultBlockState());
                    }
                    if (Fx.rand(bx, by - 1, bz, seed + 1) < 0.3) {
                        int hang = 1 + (int) (Fx.rand(bx, 0, bz, seed) * 5);
                        for (int k = 1; k <= hang; k++) {
                            boolean tip = k == hang;
                            BlockState vine = (tip ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                                .setValue(CaveVines.BERRIES, Fx.rand(bx, by - k, bz, seed) < 0.2);
                            if (!canvas.free(bx, by - k, bz)) {
                                break;
                            }
                            canvas.set(bx, by - k, bz, vine);
                        }
                    }
                }
                case ENERGY_BEAM -> {
                    int r = Math.max(0, this.thickness[0] - 1);
                    for (int ox = -r; ox <= r; ox++) {
                        for (int oy = -r; oy <= r; oy++) {
                            for (int oz = -r; oz <= r; oz++) {
                                double d = Math.sqrt(ox * ox + oy * oy + oz * oz);
                                if (d > r + 0.3) {
                                    continue;
                                }
                                Block block = d < r * 0.4 ? colour.glow() : d < r * 0.75 ? colour.light() : colour.glass();
                                if (r == 0) {
                                    block = colour.glow();
                                }
                                canvas.setIfFree(bx + ox, by + oy, bz + oz, block.defaultBlockState());
                            }
                        }
                    }
                }
                case ROPE_BRIDGE, CRYSTAL_BRIDGE, ICE_BRIDGE -> {
                    double half = this.width[0] / 2.0;
                    for (double o = -half + 0.5; o <= half - 0.5 + 1e-6; o += 0.5) {
                        int px = (int) Math.floor(x + sx * o);
                        int pz = (int) Math.floor(z + sz * o);
                        canvas.setIfFree(px, by, pz, this.deck(o, half, px, by, pz, seed, colour));
                    }
                    // Rails on both sides
                    for (int side = -1; side <= 1; side += 2) {
                        int px = (int) Math.floor(x + sx * side * (half + 0.5));
                        int pz = (int) Math.floor(z + sz * side * (half + 0.5));
                        BlockState rail = switch (this.style[0]) {
                            case CRYSTAL_BRIDGE -> colour.pane().defaultBlockState();
                            case ICE_BRIDGE -> Blocks.PACKED_ICE.defaultBlockState();
                            default -> Blocks.SPRUCE_FENCE.defaultBlockState();
                        };
                        if (this.style[0] == ICE_BRIDGE) {
                            canvas.setIfFree(px, by, pz, Blocks.PACKED_ICE.defaultBlockState());
                            if (Fx.rand(px, by, pz, seed) < 0.3) {
                                canvas.setIfFree(px, by + 1, pz, Blocks.SNOW.defaultBlockState());
                            }
                        } else if (canvas.free(px, by + 1, pz)) {
                            canvas.set(px, by + 1, pz, rail);
                            rails.add(BlockPos.asLong(px, by + 1, pz));
                            if (this.style[0] == ROPE_BRIDGE && feature) {
                                canvas.setIfFree(px, by + 2, pz, Blocks.SPRUCE_FENCE.defaultBlockState());
                                rails.add(BlockPos.asLong(px, by + 2, pz));
                                canvas.setIfFree(px, by + 3, pz, Build.flag(Blocks.LANTERN.defaultBlockState(), BlockStateProperties.HANGING, false));
                            }
                        }
                    }
                    if (feature) {
                        lastFeature = travelled;
                    }
                    // Crystals hanging under the crystal bridge
                    if (this.style[0] == CRYSTAL_BRIDGE && Fx.rand(bx, by, bz, seed + 4) < 0.25) {
                        int ox = (int) Math.floor(x + sx * (Fx.rand(bx, 0, bz, seed) - 0.5) * this.width[0]);
                        int oz = (int) Math.floor(z + sz * (Fx.rand(bx, 0, bz, seed) - 0.5) * this.width[0]);
                        int hang = 1 + (int) (Fx.rand(ox, by, oz, seed) * 3);
                        for (int k = 1; k < hang; k++) {
                            canvas.setIfFree(ox, by - k, oz, colour.glass().defaultBlockState());
                        }
                        canvas.setIfFree(ox, by - hang, oz, Blocks.AMETHYST_CLUSTER.defaultBlockState()
                            .setValue(BlockStateProperties.FACING, Direction.DOWN));
                    }
                }
                default -> {
                    // Plain chain, thicker ones are bundles of chains
                    int r = this.thickness[0] - 1;
                    for (int u = -r; u <= r; u++) {
                        for (int v = -r; v <= r; v++) {
                            if (u * u + v * v <= r * r) {
                                // Offsets across the chain direction
                                int px = axis == Direction.Axis.X ? bx : bx + u;
                                int py = axis == Direction.Axis.Y ? by : by + (axis == Direction.Axis.X ? u : v);
                                int pz = axis == Direction.Axis.Z ? bz : bz + v;
                                canvas.setIfFree(px, py, pz, Build.axis(Blocks.IRON_CHAIN.defaultBlockState(), axis));
                            }
                        }
                    }
                }
            }
            prev = here;
        }
    }

    private BlockState deck(double offset, double half, int x, int y, int z, long seed, Fx.Colour colour) {
        boolean edge = Math.abs(offset) > half - 1;
        return switch (this.style[0]) {
            case CRYSTAL_BRIDGE -> (edge ? colour.glass() : Fx.rand(x, y, z, seed) < 0.12 ? colour.glow() : colour.core()).defaultBlockState();
            case ICE_BRIDGE -> (Fx.rand(x, y, z, seed) < 0.3 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState();
            default -> Fx.rand(x, y, z, seed) < 0.07 ? Blocks.AIR.defaultBlockState()
                : Build.slab(Fx.rand(x, y, z, seed + 1) < 0.7 ? Blocks.SPRUCE_SLAB : Blocks.OAK_SLAB, SlabType.TOP);
        };
    }

    /** One oval link of a giant chain, lying flat or standing up, around the centre. */
    private void link(Canvas canvas, double[] c, double fx, double fy, double fz, boolean flat) {
        double t = this.thickness[0];
        double len = Math.sqrt(fx * fx + fy * fy + fz * fz);
        fx /= len;
        fy /= len;
        fz /= len;
        // Second axis of the ring: up, or sideways for the standing links
        double ux;
        double uy;
        double uz;
        if (flat) {
            double h = Math.max(1e-6, Math.sqrt(fx * fx + fz * fz));
            ux = -fz / h;
            uy = 0;
            uz = fx / h;
        } else {
            ux = -fx * fy;
            uy = 1 - fy * fy;
            uz = -fz * fy;
            double l = Math.max(1e-6, Math.sqrt(ux * ux + uy * uy + uz * uz));
            ux /= l;
            uy /= l;
            uz /= l;
        }
        int steps = (int) Math.ceil(t * 14);
        for (int i = 0; i < steps; i++) {
            double a = i / (double) steps * Math.PI * 2;
            double along = Math.cos(a) * t * 1.6;
            double across = Math.sin(a) * t;
            int x = (int) Math.floor(c[0] + fx * along + ux * across);
            int y = (int) Math.floor(c[1] + fy * along + uy * across);
            int z = (int) Math.floor(c[2] + fz * along + uz * across);
            canvas.setIfFree(x, y, z, Blocks.IRON_BLOCK.defaultBlockState());
        }
    }

    private void anchor(Canvas canvas, int x, int y, int z, long seed) {
        Fx.Colour colour = Fx.colour(this.colour[0], 0);
        switch (this.style[0]) {
            case CRYSTAL_BRIDGE, ENERGY_BEAM -> {
                canvas.setIfFree(x, y, z, colour.glow().defaultBlockState());
                for (Direction d : Direction.values()) {
                    canvas.setIfFree(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ(), colour.core().defaultBlockState());
                }
                canvas.setIfFree(x, y + 2, z, Blocks.AMETHYST_CLUSTER.defaultBlockState());
            }
            case ROPE_BRIDGE -> {
                for (int k = 0; k < 3; k++) {
                    canvas.setIfFree(x, y + k, z, Blocks.SPRUCE_LOG.defaultBlockState());
                }
            }
            case ICE_BRIDGE -> canvas.setIfFree(x, y, z, Blocks.BLUE_ICE.defaultBlockState());
            case VINE_ROPE -> canvas.setIfFree(x, y, z, Blocks.MOSS_BLOCK.defaultBlockState());
            default -> {
                canvas.setIfFree(x, y, z, Blocks.IRON_BLOCK.defaultBlockState());
                canvas.setIfFree(x, y - 1, z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            }
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        int style = this.style[0];
        boolean changed = TreeTool.combo("chain.style", this.style, STYLE_KEYS, "chain.style.");
        if (style != ENERGY_BEAM) {
            changed |= ImGui.sliderFloat(t("chain.sag"), this.sag, -0.4f, 0.6f, "%.2f");
        }
        if (isBridge(style)) {
            changed |= ImGui.sliderInt(t("chain.width"), this.width, 1, 9);
        }
        if (style == CHAIN || style == GIANT_CHAIN || style == ENERGY_BEAM) {
            changed |= ImGui.sliderInt(t("chain.thickness"), this.thickness, 1, 6);
        }
        if (style == GARLAND || style == ROPE_BRIDGE) {
            changed |= ImGui.sliderInt(t("chain.spacing"), this.spacing, 2, 16);
        }
        if (style == CRYSTAL_BRIDGE || style == ENERGY_BEAM) {
            changed |= TreeTool.combo("effect.colour", this.colour, java.util.Arrays.copyOf(Fx.colourKeys(), Fx.COLOURS.length), "colour.");
        }
        if (ImGui.checkbox(t("chain.anchors"), this.anchors)) {
            this.anchors = !this.anchors;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        ImGui.textWrapped(t("chain.hint"));
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Style", this.style[0]);
        tag.putFloat("Sag", this.sag[0]);
        tag.putInt("Width", this.width[0]);
        tag.putInt("Thickness", this.thickness[0]);
        tag.putInt("Spacing", this.spacing[0]);
        tag.putInt("Colour", this.colour[0]);
        tag.putBoolean("Anchors", this.anchors);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.style[0] = Math.clamp(tag.getIntOr("Style", CHAIN), 0, STYLE_KEYS.length - 1);
        this.sag[0] = Math.clamp(tag.getFloatOr("Sag", 0.15f), -0.4f, 0.6f);
        this.width[0] = Math.clamp(tag.getIntOr("Width", 3), 1, 9);
        this.thickness[0] = Math.clamp(tag.getIntOr("Thickness", 2), 1, 6);
        this.spacing[0] = Math.clamp(tag.getIntOr("Spacing", 6), 2, 16);
        this.colour[0] = Math.clamp(tag.getIntOr("Colour", 0), 0, Fx.COLOURS.length - 1);
        this.anchors = tag.getBooleanOr("Anchors", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
