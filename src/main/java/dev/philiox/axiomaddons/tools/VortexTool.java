package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.editor.ImGuiHelper;
import dev.philiox.axiomaddons.ShapeSmoothing;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Black hole, whirlpool and magic vortex: blocks are torn from the ground and pulled in on spiral arms, getting
 * smaller on the way in (block, slab, button). The black hole has a glowing accretion disk, the whirlpool a glass
 * funnel in the water with foam bands, the vortex glows in the chosen colour.
 */
public class VortexTool extends PointEditTool {

    private static final String[] TYPE_KEYS = {"black_hole", "whirlpool", "vortex"};
    private static final int BLACK_HOLE = 0;
    private static final int WHIRLPOOL = 1;
    private static final int VORTEX = 2;

    private final int[] type = {BLACK_HOLE};
    private final int[] radius = {5};
    private final float[] pull = {3.0f};
    private final int[] arms = {3};
    private final float[] debris = {0.5f};
    private final float[] tilt = {0.25f};
    private final float[] height = {1.5f};
    private boolean tearGround = true;
    private final int[] colour = {0};
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "vortex";
    }

    @Override
    public String name() {
        return t("tool.vortex");
    }

    @Override
    public char iconChar() {
        return AddonIcons.VORTEX;
    }

    @Override
    protected String historyKey() {
        return "history.vortex";
    }

    @Override
    protected void build(Canvas canvas, BlockPos anchor, Direction face) {
        Random random = new Random(this.variant[0] * 4099L + this.type[0]);
        if (this.type[0] == WHIRLPOOL) {
            this.whirlpool(canvas, anchor, random);
            return;
        }
        double r = Math.max(2, this.radius[0]);
        double outer = r * Math.max(1.5, this.pull[0]);
        double cx = anchor.getX() + 0.5;
        double cy = anchor.getY() + 1 + r * this.height[0] + 1;
        double cz = anchor.getZ() + 0.5;
        // Disk plane: tilted around the x axis
        double angle = this.tilt[0] * Math.PI / 2;
        double[] u = {1, 0, 0};
        double[] v = {0, Math.sin(angle), Math.cos(angle)};

        List<BlockState> material = new ArrayList<>();
        if (this.tearGround) {
            this.tear(canvas, anchor, outer, material, random);
        }
        if (material.isEmpty()) {
            for (Block b : new Block[] {Blocks.STONE, Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COBBLESTONE, Blocks.OAK_LOG, Blocks.ANDESITE}) {
                material.add(b.defaultBlockState());
            }
        }

        // Core and glowing rim
        int reach = (int) Math.ceil(r + 1);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    int x = (int) Math.floor(cx) + dx;
                    int y = (int) Math.floor(cy) + dy;
                    int z = (int) Math.floor(cz) + dz;
                    Block block;
                    if (this.type[0] == VORTEX) {
                        Fx.Colour c = Fx.colour(this.colour[0], dy);
                        block = d < r * 0.45 ? c.glow() : d < r * 0.8 ? c.glass() : d < r + 0.6 && random.nextDouble() < 0.4 ? c.pane() : null;
                    } else {
                        block = d < r * 0.6 ? Blocks.BLACK_CONCRETE : d < r ? Blocks.BLACK_STAINED_GLASS
                            : d < r + 0.6 && random.nextDouble() < 0.5 ? Blocks.PURPLE_STAINED_GLASS : null;
                    }
                    if (block != null) {
                        canvas.set(x, y, z, block.defaultBlockState());
                    }
                }
            }
        }

        // Accretion disk
        double diskInner = r * 1.25;
        double diskOuter = r * 3;
        int armCount = Math.max(1, this.arms[0]);
        for (double rr = diskInner; rr <= diskOuter; rr += 0.4) {
            int steps = (int) (rr * Math.PI * 2 * 2.2);
            for (int i = 0; i < steps; i++) {
                double a = Math.PI * 2 * i / steps;
                double t = (rr - diskInner) / (diskOuter - diskInner);
                double arm = 0.5 + 0.5 * Math.cos(armCount * (a - Math.log(rr) * 2.2));
                if (random.nextDouble() > 0.25 + arm * 0.55 - t * 0.3) {
                    continue;
                }
                double px = cx + (u[0] * Math.cos(a) + v[0] * Math.sin(a)) * rr;
                double py = cy + (u[1] * Math.cos(a) + v[1] * Math.sin(a)) * rr;
                double pz = cz + (u[2] * Math.cos(a) + v[2] * Math.sin(a)) * rr;
                Block block;
                if (this.type[0] == VORTEX) {
                    Fx.Colour c = Fx.colour(this.colour[0], (int) (t * 7));
                    block = t < 0.3 ? c.light() : t < 0.7 ? c.glass() : c.pane();
                } else {
                    block = t < 0.15 ? Blocks.WHITE_STAINED_GLASS : t < 0.35 ? Blocks.YELLOW_STAINED_GLASS
                        : t < 0.6 ? Blocks.ORANGE_STAINED_GLASS : t < 0.8 ? Blocks.RED_STAINED_GLASS : Blocks.RED_STAINED_GLASS_PANE;
                    if (t < 0.12 && random.nextDouble() < 0.15) {
                        block = Blocks.SHROOMLIGHT;
                    }
                }
                canvas.setIfFree((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz), block.defaultBlockState());
            }
        }

        // Debris spiralling in, shrinking on the way
        int pieces = (int) (outer * outer * this.debris[0] * 3.5);
        for (int i = 0; i < pieces; i++) {
            int arm = i % armCount;
            double s = Math.pow(random.nextDouble(), 0.8);
            double rr = outer * (1 - s) + diskInner * s;
            double a = Math.PI * 2 * arm / armCount + s * Math.PI * 2.4 + (random.nextDouble() - 0.5) * 0.5;
            double lift = (random.nextDouble() - 0.5) * (1 - s) * r * 0.8;
            // Outer debris still rises from the ground towards the disk
            double groundPull = (1 - s) * (1 - s);
            double px = cx + (u[0] * Math.cos(a) + v[0] * Math.sin(a)) * rr;
            double py = cy + (u[1] * Math.cos(a) + v[1] * Math.sin(a)) * rr + lift - groundPull * (cy - anchor.getY() - 1) * 0.8;
            double pz = cz + (u[2] * Math.cos(a) + v[2] * Math.sin(a)) * rr;
            BlockState source = material.get(random.nextInt(material.size()));
            BlockState piece = shrink(source, s, random);
            if (piece != null) {
                canvas.setIfFree((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz), piece);
            }
        }
    }

    /** Full block far out, slab or stairs closer in, a button right before it vanishes. */
    private static BlockState shrink(BlockState source, double s, Random random) {
        if (s < 0.45) {
            return source.getBlock().defaultBlockState().hasProperty(BlockStateProperties.AXIS)
                ? source.getBlock().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.values()[random.nextInt(3)])
                : source.getBlock().defaultBlockState();
        }
        ShapeSmoothing.Variants variants = ShapeSmoothing.variantsFor(source.getBlock().defaultBlockState());
        if (s < 0.75) {
            if (variants != null && variants.slab() != null) {
                return variants.slab().defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, random.nextBoolean() ? SlabType.TOP : SlabType.BOTTOM);
            }
            if (variants != null && variants.stairs() != null) {
                return variants.stairs().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(random.nextInt(4)));
            }
            return source.getBlock().defaultBlockState();
        }
        if (s < 0.93) {
            String path = BuiltInRegistries.BLOCK.getKey(source.getBlock()).getPath();
            Block button = path.contains("log") || path.contains("plank") || path.contains("wood") ? Blocks.OAK_BUTTON
                : path.contains("deepslate") || path.contains("blackstone") ? Blocks.POLISHED_BLACKSTONE_BUTTON : Blocks.STONE_BUTTON;
            return button.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(random.nextInt(4)));
        }
        return null;
    }

    /** Tears the surface under the vortex open, most in the middle, and returns what was torn out. */
    private void tear(Canvas canvas, BlockPos anchor, double outer, List<BlockState> material, Random random) {
        int reach = (int) Math.ceil(outer);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / outer;
                if (d > 1) {
                    continue;
                }
                int x = anchor.getX() + dx;
                int z = anchor.getZ() + dz;
                int depth = (int) Math.round((1 - d) * (1 - d) * 4 + random.nextDouble() * (1 - d));
                for (int y = anchor.getY() + 6; y > anchor.getY() - 12; y--) {
                    if (canvas.solid(x, y, z) && canvas.free(x, y + 1, z)) {
                        for (int k = 0; k < depth; k++) {
                            BlockState state = canvas.get(x, y - k, z);
                            if (!canvas.solid(x, y - k, z) || state.getBlock().defaultDestroyTime() < 0) {
                                break;
                            }
                            material.add(state);
                            canvas.set(x, y - k, z, Blocks.AIR.defaultBlockState());
                        }
                        // Plants on top go too
                        if (!canvas.get(x, y + 1, z).isAir() && depth > 0) {
                            canvas.set(x, y + 1, z, Blocks.AIR.defaultBlockState());
                        }
                        break;
                    }
                }
            }
        }
    }

    private void whirlpool(Canvas canvas, BlockPos anchor, Random random) {
        // Find the water surface at the clicked spot
        int level = anchor.getY();
        for (int y = anchor.getY() + 4; y > anchor.getY() - 8; y--) {
            if (canvas.get(anchor.getX(), y, anchor.getZ()).is(Blocks.WATER) && !canvas.get(anchor.getX(), y + 1, anchor.getZ()).is(Blocks.WATER)) {
                level = y;
                break;
            }
        }
        double outer = Math.max(4, this.radius[0] * this.pull[0]);
        double depth = Math.max(3, this.radius[0] * 1.6);
        int armCount = Math.max(1, this.arms[0]);
        int reach = (int) Math.ceil(outer);
        double cx = anchor.getX() + 0.5;
        double cz = anchor.getZ() + 0.5;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz) / outer;
                if (r > 1) {
                    continue;
                }
                int x = anchor.getX() + dx;
                int z = anchor.getZ() + dz;
                double coneDepth = depth * Math.pow(1 - r, 2.2);
                int floor = level - (int) Math.round(coneDepth);
                double a = Math.atan2(dz, dx);
                double band = Math.cos(armCount * (a + r * 9));
                for (int y = level; y > floor; y--) {
                    if (canvas.get(x, y, z).is(Blocks.WATER)) {
                        canvas.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
                if (canvas.get(x, floor, z).is(Blocks.WATER) || canvas.air(x, floor, z)) {
                    Block wall = band > 0.55 ? Blocks.WHITE_STAINED_GLASS : band > 0 ? Blocks.LIGHT_BLUE_STAINED_GLASS
                        : r < 0.3 ? Blocks.BLUE_STAINED_GLASS : Blocks.CYAN_STAINED_GLASS;
                    canvas.set(x, floor, z, wall.defaultBlockState());
                }
                if (r > 0.7 && band > 0.6 && random.nextDouble() < 0.6 && canvas.air(x, level + 1, z)) {
                    canvas.set(x, level + 1, z, Blocks.WHITE_STAINED_GLASS_PANE.defaultBlockState());
                }
            }
        }
        // Flotsam circling the funnel
        Block[] flotsam = {Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.BARREL, Blocks.SPRUCE_SLAB, Blocks.OAK_FENCE};
        int pieces = (int) (outer * this.debris[0] * 6);
        for (int i = 0; i < pieces; i++) {
            double s = random.nextDouble();
            double rr = outer * (1 - s * 0.8);
            double a = Math.PI * 2 * (i % armCount) / armCount + s * Math.PI * 3;
            int x = (int) Math.floor(cx + Math.cos(a) * rr);
            int z = (int) Math.floor(cz + Math.sin(a) * rr);
            int y = level - (int) Math.round(depth * Math.pow(s * 0.8, 2.2)) + 1;
            BlockState state = flotsam[random.nextInt(flotsam.length)].defaultBlockState();
            if (state.hasProperty(BlockStateProperties.AXIS)) {
                state = state.setValue(BlockStateProperties.AXIS, random.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z);
            }
            canvas.setIfFree(x, y, z, state);
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("vortex.type", this.type, TYPE_KEYS, "vortex.type.");
        changed |= ImGui.sliderInt(t("vortex.radius"), this.radius, 2, 20);
        changed |= ImGui.sliderFloat(t("vortex.pull"), this.pull, 1.5f, 6.0f, "%.1f");
        changed |= ImGui.sliderInt(t("vortex.arms"), this.arms, 1, 8);
        changed |= ImGui.sliderFloat(t("vortex.debris"), this.debris, 0.0f, 1.0f, "%.2f");
        if (this.type[0] != WHIRLPOOL) {
            changed |= ImGui.sliderFloat(t("vortex.tilt"), this.tilt, 0.0f, 1.0f, "%.2f");
            changed |= ImGui.sliderFloat(t("vortex.height"), this.height, 0.5f, 6.0f, "%.1f");
            if (ImGui.checkbox(t("vortex.tear"), this.tearGround)) {
                this.tearGround = !this.tearGround;
                changed = true;
            }
        }
        if (this.type[0] == VORTEX) {
            changed |= TreeTool.combo("effect.colour", this.colour, Fx.colourKeys(), "colour.");
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        if (this.type[0] == WHIRLPOOL) {
            ImGui.textWrapped(t("vortex.whirlpool_hint"));
        }
        this.footer(changed);
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Type", this.type[0]);
        tag.putInt("Radius", this.radius[0]);
        tag.putFloat("Pull", this.pull[0]);
        tag.putInt("Arms", this.arms[0]);
        tag.putFloat("Debris", this.debris[0]);
        tag.putFloat("Tilt", this.tilt[0]);
        tag.putFloat("Height", this.height[0]);
        tag.putBoolean("Tear", this.tearGround);
        tag.putInt("Colour", this.colour[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.type[0] = Math.clamp(tag.getIntOr("Type", 0), 0, TYPE_KEYS.length - 1);
        this.radius[0] = Math.clamp(tag.getIntOr("Radius", 5), 2, 20);
        this.pull[0] = tag.getFloatOr("Pull", 3.0f);
        this.arms[0] = Math.clamp(tag.getIntOr("Arms", 3), 1, 8);
        this.debris[0] = tag.getFloatOr("Debris", 0.5f);
        this.tilt[0] = tag.getFloatOr("Tilt", 0.25f);
        this.height[0] = tag.getFloatOr("Height", 1.5f);
        this.tearGround = tag.getBooleanOr("Tear", true);
        this.colour[0] = Math.clamp(tag.getIntOr("Colour", 0), 0, Fx.colourKeys().length - 1);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
