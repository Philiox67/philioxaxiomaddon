package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;
import java.util.Random;

/**
 * Organic vines, roots and tentacles drawn along clicked points: thick at the start, thin at the end, with side
 * shoots that branch off and decorations like leaves, flowers or glowing berries. Roots hug and dig into the
 * ground, lianas sag between the points.
 */
public class VineTool extends PathEditTool {

    private static final String[] STYLE_KEYS = {"roots", "lianas", "sculk", "coral", "tentacles", "nether", "crystal"};
    private static final int ROOTS = 0;
    private static final int LIANAS = 1;
    private static final int SCULK = 2;
    private static final int CORAL = 3;
    private static final int TENTACLES = 4;
    private static final int NETHER = 5;
    private static final int CRYSTAL = 6;

    private final int[] style = {ROOTS};
    private final float[] startRadius = {2.5f};
    private final float[] endRadius = {0.4f};
    private final float[] wobble = {0.5f};
    private final float[] sag = {0.3f};
    private final int[] branches = {6};
    private final float[] decoration = {0.5f};
    private boolean followGround = true;
    private final int[] colour = {0};
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "vines";
    }

    @Override
    public String name() {
        return t("tool.vines");
    }

    @Override
    public char iconChar() {
        return AddonIcons.VINES;
    }

    @Override
    protected String historyKey() {
        return "history.vines";
    }

    @Override
    protected void build(Canvas canvas, List<Point> points) {
        Random random = new Random(this.variant[0] * 31L + this.style[0]);
        List<double[]> path = curve(points, 0.5);
        // Sag between points (lianas hang down), wobble along the way
        int n = path.size();
        long seed = this.variant[0];
        for (int i = 0; i < n; i++) {
            double t = i / (double) Math.max(1, n - 1);
            double[] p = path.get(i);
            double w = this.wobble[0] * 2.5;
            p[0] += Fx.noise(t * 6, 0, 0, seed) * w;
            p[1] += Fx.noise(t * 6, 5, 0, seed) * w * 0.6 - Math.sin(t * Math.PI) * this.sag[0] * n * 0.08;
            p[2] += Fx.noise(t * 6, 9, 0, seed) * w;
            if (this.followGround && (this.style[0] == ROOTS || this.style[0] == SCULK)) {
                p[1] = this.hugGround(canvas, p[0], p[1], p[2]);
            }
        }
        this.tube(canvas, path, this.startRadius[0], this.endRadius[0], random, 0);
        // Side shoots
        int count = this.branches[0];
        for (int b = 0; b < count && n > 4; b++) {
            int at = (int) (n * (0.1 + random.nextDouble() * 0.8));
            double[] start = path.get(at);
            double t = at / (double) (n - 1);
            double radius = (this.startRadius[0] + (this.endRadius[0] - this.startRadius[0]) * t) * 0.55;
            double angle = random.nextDouble() * Math.PI * 2;
            double length = 4 + random.nextDouble() * (6 + radius * 4);
            double down = this.style[0] == LIANAS ? -0.8 : this.style[0] == ROOTS ? -0.3 : (random.nextDouble() - 0.4) * 0.8;
            java.util.ArrayList<double[]> shoot = new java.util.ArrayList<>();
            double x = start[0];
            double y = start[1];
            double z = start[2];
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            double dy = down;
            for (double k = 0; k < length; k += 0.5) {
                dx += (random.nextDouble() - 0.5) * 0.3;
                dz += (random.nextDouble() - 0.5) * 0.3;
                double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                x += dx / l * 0.5;
                y += dy / l * 0.5;
                z += dz / l * 0.5;
                if (this.followGround && this.style[0] == ROOTS) {
                    y = this.hugGround(canvas, x, y, z);
                }
                shoot.add(new double[] {x, y, z});
            }
            this.tube(canvas, shoot, Math.max(0.4, radius), 0.3, random, 1);
        }
    }

    /** Moves a point down onto the ground below (or up out of it), a bit sunk in so roots look grown in. */
    private double hugGround(Canvas canvas, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int by = (int) Math.floor(y);
        for (int k = 0; k < 12; k++) {
            if (canvas.solid(bx, by - k - 1, bz) && !canvas.solid(bx, by - k, bz)) {
                return by - k - 0.2;
            }
            if (canvas.solid(bx, by + k, bz) && !canvas.solid(bx, by + k + 1, bz)) {
                return by + k + 0.8;
            }
        }
        return y;
    }

    private void tube(Canvas canvas, List<double[]> path, double r0, double r1, Random random, int depth) {
        int n = path.size();
        for (int i = 0; i < n; i++) {
            double t = i / (double) Math.max(1, n - 1);
            double r = r0 + (r1 - r0) * Math.pow(t, 0.8);
            double[] p = path.get(i);
            double[] next = path.get(Math.min(n - 1, i + 1));
            Direction.Axis axis = axis(next[0] - p[0], next[1] - p[1], next[2] - p[2]);
            int reach = (int) Math.ceil(r);
            for (int ox = -reach; ox <= reach; ox++) {
                for (int oy = -reach; oy <= reach; oy++) {
                    for (int oz = -reach; oz <= reach; oz++) {
                        if (r >= 0.7 && ox * ox + oy * oy + oz * oz > r * r + 0.3) {
                            continue;
                        }
                        if (r < 0.7 && (ox != 0 || oy != 0 || oz != 0)) {
                            continue;
                        }
                        int x = (int) Math.floor(p[0]) + ox;
                        int y = (int) Math.floor(p[1]) + oy;
                        int z = (int) Math.floor(p[2]) + oz;
                        boolean surface = ox * ox + oy * oy + oz * oz > (r - 1) * (r - 1);
                        BlockState state = this.body(x, y, z, t, surface, axis, r, random);
                        if (this.style[0] == ROOTS && canvas.solid(x, y, z)) {
                            // Roots push through dirt, but leave stone alone
                            BlockState here = canvas.get(x, y, z);
                            if (!(here.is(Blocks.DIRT) || here.is(Blocks.GRASS_BLOCK) || here.is(Blocks.COARSE_DIRT) || here.is(Blocks.PODZOL))) {
                                continue;
                            }
                            canvas.set(x, y, z, t > 0.5 ? Blocks.ROOTED_DIRT.defaultBlockState() : state);
                            continue;
                        }
                        canvas.setIfFree(x, y, z, state);
                    }
                }
            }
            if (random.nextDouble() < this.decoration[0] * 0.35) {
                this.decorate(canvas, p, r, random);
            }
        }
    }

    private static Direction.Axis axis(double dx, double dy, double dz) {
        return Math.abs(dy) >= Math.abs(dx) && Math.abs(dy) >= Math.abs(dz) ? Direction.Axis.Y
            : Math.abs(dx) >= Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z;
    }

    private static BlockState pillar(Block block, Direction.Axis axis) {
        BlockState state = block.defaultBlockState();
        return state.hasProperty(BlockStateProperties.AXIS) ? state.setValue(BlockStateProperties.AXIS, axis) : state;
    }

    private BlockState body(int x, int y, int z, double t, boolean surface, Direction.Axis axis, double r, Random random) {
        double n = Fx.rand(x, y, z, this.variant[0]);
        return switch (this.style[0]) {
            case LIANAS -> r < 0.7 ? Blocks.MOSS_BLOCK.defaultBlockState()
                : surface && n < 0.4 ? Blocks.MOSS_BLOCK.defaultBlockState() : pillar(Blocks.JUNGLE_LOG, axis);
            case SCULK -> r < 0.7 || surface ? (n < 0.12 ? Blocks.SCULK_CATALYST.defaultBlockState() : Blocks.SCULK.defaultBlockState())
                : Blocks.DEEPSLATE.defaultBlockState();
            case CORAL -> {
                Block[] coral = {Blocks.BRAIN_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK, Blocks.TUBE_CORAL_BLOCK};
                yield coral[Math.floorMod(Fx.hash((int) (t * 8), 0, 0, this.variant[0]), coral.length)].defaultBlockState();
            }
            case TENTACLES -> surface && n < 0.18 && t < 0.85 ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState()
                : t > 0.75 ? Blocks.PURPLE_TERRACOTTA.defaultBlockState() : Blocks.PURPUR_BLOCK.defaultBlockState();
            case NETHER -> surface && n < 0.3 ? Blocks.CRIMSON_NYLIUM.defaultBlockState()
                : n < 0.5 ? pillar(Blocks.CRIMSON_STEM, axis) : Blocks.NETHER_WART_BLOCK.defaultBlockState();
            case CRYSTAL -> {
                Fx.Colour c = Fx.colour(this.colour[0], (int) (t * 8));
                yield (surface ? (t > 0.7 ? c.light() : c.glass()) : c.core()).defaultBlockState();
            }
            default -> t > 0.6 && n < 0.25 ? Blocks.MANGROVE_ROOTS.defaultBlockState()
                : pillar(t < 0.3 ? Blocks.DARK_OAK_LOG : Blocks.OAK_LOG, axis);
        };
    }

    private void decorate(Canvas canvas, double[] p, double r, Random random) {
        double angle = random.nextDouble() * Math.PI * 2;
        double up = random.nextDouble() * 2 - 1;
        int x = (int) Math.floor(p[0] + Math.cos(angle) * (r + 0.6));
        int y = (int) Math.floor(p[1] + up * (r + 0.6));
        int z = (int) Math.floor(p[2] + Math.sin(angle) * (r + 0.6));
        if (!canvas.free(x, y, z)) {
            return;
        }
        BlockState state = switch (this.style[0]) {
            case LIANAS -> random.nextDouble() < 0.6 ? Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true)
                : random.nextBoolean() ? Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true)
                : Blocks.MOSS_BLOCK.defaultBlockState();
            case SCULK -> canvas.solid(x, y - 1, z) ? (random.nextBoolean() ? Blocks.SCULK_SENSOR : Blocks.SCULK_SHRIEKER).defaultBlockState() : null;
            case CORAL -> {
                Block[] fans = {Blocks.BRAIN_CORAL, Blocks.BUBBLE_CORAL, Blocks.FIRE_CORAL, Blocks.HORN_CORAL, Blocks.TUBE_CORAL};
                yield canvas.solid(x, y - 1, z) ? fans[random.nextInt(fans.length)].defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false) : null;
            }
            case TENTACLES -> Blocks.SHROOMLIGHT.defaultBlockState();
            case NETHER -> canvas.solid(x, y - 1, z) ? Blocks.CRIMSON_FUNGUS.defaultBlockState() : Blocks.SHROOMLIGHT.defaultBlockState();
            case CRYSTAL -> Fx.colour(this.colour[0], random.nextInt(8)).glow().defaultBlockState();
            default -> canvas.solid(x, y - 1, z) ? (random.nextBoolean() ? Blocks.MOSS_CARPET : Blocks.FERN).defaultBlockState()
                : Blocks.HANGING_ROOTS.defaultBlockState();
        };
        if (state == null) {
            return;
        }
        if (state.is(Blocks.HANGING_ROOTS) && !canvas.solid(x, y + 1, z)) {
            return;
        }
        canvas.set(x, y, z, state);
        if (this.style[0] == LIANAS && random.nextDouble() < 0.5) {
            // Vines hanging from the liana
            int length = 2 + random.nextInt(5);
            for (int k = 1; k <= length && canvas.air(x, y - k, z); k++) {
                canvas.set(x, y - k, z, Blocks.VINE.defaultBlockState().setValue(BlockStateProperties.NORTH, true));
            }
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("vines.style", this.style, STYLE_KEYS, "vines.style.");
        changed |= ImGui.sliderFloat(t("vines.start_radius"), this.startRadius, 0.3f, 8.0f, "%.1f");
        changed |= ImGui.sliderFloat(t("vines.end_radius"), this.endRadius, 0.3f, 4.0f, "%.1f");
        changed |= ImGui.sliderFloat(t("vines.wobble"), this.wobble, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("vines.sag"), this.sag, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderInt(t("vines.branches"), this.branches, 0, 30);
        changed |= ImGui.sliderFloat(t("vines.decoration"), this.decoration, 0.0f, 1.0f, "%.2f");
        if (this.style[0] == CRYSTAL) {
            changed |= TreeTool.combo("effect.colour", this.colour, Fx.colourKeys(), "colour.");
        }
        if ((this.style[0] == ROOTS || this.style[0] == SCULK) && ImGui.checkbox(t("vines.follow_ground"), this.followGround)) {
            this.followGround = !this.followGround;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Style", this.style[0]);
        tag.putFloat("StartRadius", this.startRadius[0]);
        tag.putFloat("EndRadius", this.endRadius[0]);
        tag.putFloat("Wobble", this.wobble[0]);
        tag.putFloat("Sag", this.sag[0]);
        tag.putInt("Branches", this.branches[0]);
        tag.putFloat("Decoration", this.decoration[0]);
        tag.putBoolean("FollowGround", this.followGround);
        tag.putInt("Colour", this.colour[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.style[0] = Math.clamp(tag.getIntOr("Style", 0), 0, STYLE_KEYS.length - 1);
        this.startRadius[0] = tag.getFloatOr("StartRadius", 2.5f);
        this.endRadius[0] = tag.getFloatOr("EndRadius", 0.4f);
        this.wobble[0] = tag.getFloatOr("Wobble", 0.5f);
        this.sag[0] = tag.getFloatOr("Sag", 0.3f);
        this.branches[0] = Math.clamp(tag.getIntOr("Branches", 6), 0, 30);
        this.decoration[0] = tag.getFloatOr("Decoration", 0.5f);
        this.followGround = tag.getBooleanOr("FollowGround", true);
        this.colour[0] = Math.clamp(tag.getIntOr("Colour", 0), 0, Fx.colourKeys().length - 1);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
