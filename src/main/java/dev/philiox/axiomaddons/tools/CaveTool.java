package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Carves caves into the marked mountain: winding tunnels, big chambers, stalactites and stalagmites that merge
 * into columns, amethyst nests, glow lichen, moss or sculk, underground lakes of water or lava and an entrance on
 * the side. A shell of a few blocks is kept, so the mountain stays closed except where the entrance is.
 */
public class CaveTool extends SelectionEditTool {

    private static final String[] LAKE_KEYS = {"none", "water", "lava"};
    private static final String[] STYLE_KEYS = {"stone", "lush", "deep_dark", "ice"};

    private final int[] tunnels = {5};
    private final int[] tunnelRadius = {2};
    private final int[] chambers = {3};
    private final int[] chamberSize = {8};
    private final float[] dripstone = {0.5f};
    private final float[] crystals = {0.3f};
    private final float[] lichen = {0.4f};
    private final int[] lake = {1};
    private final int[] style = {0};
    private boolean entrance = true;
    private final int[] shell = {3};
    private final int[] variant = {1};

    private byte[] depth;
    private int ox;
    private int oy;
    private int oz;
    private int sx;
    private int sy;
    private int sz;

    @Override
    protected String id() {
        return "caves";
    }

    @Override
    public String name() {
        return t("tool.caves");
    }

    @Override
    public char iconChar() {
        return AddonIcons.CAVE;
    }

    @Override
    protected String historyKey() {
        return "history.caves";
    }

    private int index(int x, int y, int z) {
        return ((x - this.ox) * this.sy + (y - this.oy)) * this.sz + (z - this.oz);
    }

    private boolean inBox(int x, int y, int z) {
        return x >= this.ox && y >= this.oy && z >= this.oz && x < this.ox + this.sx && y < this.oy + this.sy && z < this.oz + this.sz;
    }

    /** How deep inside the mountain a block is: 0 outside, 1 on the surface, more further in. */
    private int depthAt(int x, int y, int z) {
        return this.inBox(x, y, z) ? this.depth[this.index(x, y, z)] : 0;
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        this.ox = min.getX();
        this.oy = min.getY();
        this.oz = min.getZ();
        this.sx = max.getX() - min.getX() + 1;
        this.sy = max.getY() - min.getY() + 1;
        this.sz = max.getZ() - min.getZ() + 1;
        this.depth = new byte[this.sx * this.sy * this.sz];
        Random random = new Random(this.variant[0] * 2654435761L + 97);
        long seed = this.variant[0];

        // Depth field: distance to the outside, in 6 neighbour steps
        int[] queue = new int[this.depth.length];
        int head = 0;
        int tail = 0;
        List<int[]> inside = new ArrayList<>();
        for (int x = 0; x < this.sx; x++) {
            for (int y = 0; y < this.sy; y++) {
                for (int z = 0; z < this.sz; z++) {
                    int wx = this.ox + x;
                    int wy = this.oy + y;
                    int wz = this.oz + z;
                    if (!selection.contains(wx, wy, wz) || !canvas.solid(wx, wy, wz)) {
                        continue;
                    }
                    int i = this.index(wx, wy, wz);
                    boolean edge = false;
                    for (Direction d : Direction.values()) {
                        int nx = wx + d.getStepX();
                        int ny = wy + d.getStepY();
                        int nz = wz + d.getStepZ();
                        if (!this.inBox(nx, ny, nz) || !selection.contains(nx, ny, nz) || !canvas.solid(nx, ny, nz)) {
                            edge = true;
                            break;
                        }
                    }
                    if (edge) {
                        this.depth[i] = 1;
                        queue[tail++] = i;
                    } else {
                        this.depth[i] = -1;
                    }
                }
            }
        }
        while (head < tail) {
            int i = queue[head++];
            int z = i % this.sz;
            int rest = i / this.sz;
            int y = rest % this.sy;
            int x = rest / this.sy;
            int d = this.depth[i];
            for (Direction dir : Direction.values()) {
                int nx = x + dir.getStepX();
                int ny = y + dir.getStepY();
                int nz = z + dir.getStepZ();
                if (nx < 0 || ny < 0 || nz < 0 || nx >= this.sx || ny >= this.sy || nz >= this.sz) {
                    continue;
                }
                int n = (nx * this.sy + ny) * this.sz + nz;
                if (this.depth[n] == -1) {
                    this.depth[n] = (byte) Math.min(120, d + 1);
                    queue[tail++] = n;
                    if (d + 1 > this.shell[0] + this.tunnelRadius[0]) {
                        inside.add(new int[] {nx + this.ox, ny + this.oy, nz + this.oz});
                    }
                }
            }
        }
        if (inside.isEmpty()) {
            this.depth = null;
            return;
        }

        CarveSet carved = new CarveSet();
        int minDepth = this.shell[0];
        // Chambers
        List<double[]> chamberList = new ArrayList<>();
        for (int i = 0; i < this.chambers[0]; i++) {
            int[] at = inside.get(random.nextInt(inside.size()));
            double size = this.chamberSize[0] * (0.6 + random.nextDouble() * 0.6);
            double[] chamber = {at[0] + 0.5, at[1] + 0.5, at[2] + 0.5, size, size * (0.45 + random.nextDouble() * 0.25), size * (0.7 + random.nextDouble() * 0.5)};
            chamberList.add(chamber);
            this.carveChamber(canvas, chamber, seed + i, minDepth, carved);
        }
        // Tunnels, from chamber to chamber where possible
        for (int i = 0; i < this.tunnels[0]; i++) {
            double[] start;
            if (!chamberList.isEmpty() && random.nextDouble() < 0.7) {
                double[] c = chamberList.get(random.nextInt(chamberList.size()));
                start = new double[] {c[0], c[1] - c[4] * 0.3, c[2]};
            } else {
                int[] at = inside.get(random.nextInt(inside.size()));
                start = new double[] {at[0] + 0.5, at[1] + 0.5, at[2] + 0.5};
            }
            int length = 30 + random.nextInt(60) + Math.max(this.sx, this.sz) / 2;
            this.worm(canvas, start[0], start[1], start[2], random.nextDouble() * Math.PI * 2, length, random, minDepth, carved, false);
        }
        // Entrance: a tunnel from the side of the mountain into the nearest chamber or deep point
        if (this.entrance) {
            this.entrance(canvas, random, chamberList, inside, carved);
        }

        this.decorate(canvas, carved, chamberList, random, seed);
        this.depth = null;
    }

    /** Positions that were carved out, for the decoration pass. */
    private static final class CarveSet {
        final it.unimi.dsi.fastutil.longs.LongOpenHashSet set = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    }

    private void carve(Canvas canvas, int x, int y, int z, int minDepth, CarveSet carved) {
        if (this.depthAt(x, y, z) <= minDepth && minDepth > 0) {
            return;
        }
        if (this.depthAt(x, y, z) == 0 && minDepth > 0) {
            return;
        }
        if (!canvas.solid(x, y, z) && !carved.set.contains(BlockPos.asLong(x, y, z))) {
            return;
        }
        canvas.set(x, y, z, Blocks.CAVE_AIR.defaultBlockState());
        carved.set.add(BlockPos.asLong(x, y, z));
    }

    private void sphere(Canvas canvas, double cx, double cy, double cz, double r, int minDepth, CarveSet carved) {
        int reach = (int) Math.ceil(r);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (dx * dx + dy * dy + dz * dz <= r * r) {
                        this.carve(canvas, (int) Math.floor(cx) + dx, (int) Math.floor(cy) + dy, (int) Math.floor(cz) + dz, minDepth, carved);
                    }
                }
            }
        }
    }

    private void carveChamber(Canvas canvas, double[] c, long seed, int minDepth, CarveSet carved) {
        int rx = (int) Math.ceil(c[3] * 1.3);
        int ry = (int) Math.ceil(c[4] * 1.3);
        int rz = (int) Math.ceil(c[5] * 1.3);
        for (int dx = -rx; dx <= rx; dx++) {
            for (int dy = -ry; dy <= ry; dy++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    double nx = dx / c[3];
                    double ny = dy / c[4];
                    double nz = dz / c[5];
                    if (ny < -0.55) {
                        // Flatter floor
                        ny = -0.55 + (ny + 0.55) * 2.2;
                    }
                    double d = Math.sqrt(nx * nx + ny * ny + nz * nz);
                    double wobble = 1 + 0.3 * Fx.fbm((c[0] + dx) / 5.0, (c[1] + dy) / 5.0, (c[2] + dz) / 5.0, seed, 3);
                    if (d < wobble) {
                        this.carve(canvas, (int) Math.floor(c[0]) + dx, (int) Math.floor(c[1]) + dy, (int) Math.floor(c[2]) + dz, minDepth, carved);
                    }
                }
            }
        }
    }

    private void worm(Canvas canvas, double x, double y, double z, double yaw, int length, Random random, int minDepth,
                      CarveSet carved, boolean breakOut) {
        double pitch = 0;
        double baseRadius = Math.max(1, this.tunnelRadius[0]);
        for (int step = 0; step < length; step++) {
            double r = baseRadius * (0.75 + 0.5 * (0.5 + 0.5 * Fx.noise(step / 9.0, 0, 0, (long) (x * 31 + z))));
            this.sphere(canvas, x, y, z, r, breakOut ? 0 : minDepth, carved);
            yaw += (random.nextDouble() - 0.5) * 0.5;
            pitch = pitch * 0.8 + (random.nextDouble() - 0.5) * 0.25;
            pitch = Math.clamp(pitch, -0.5, 0.5);
            double nx = x + Math.cos(yaw) * Math.cos(pitch);
            double ny = y + Math.sin(pitch);
            double nz = z + Math.sin(yaw) * Math.cos(pitch);
            if (!breakOut && this.depthAt((int) Math.floor(nx), (int) Math.floor(ny), (int) Math.floor(nz)) <= minDepth + r) {
                // Turn away from the outside instead of breaking through
                yaw += Math.PI * (0.5 + random.nextDouble() * 0.5);
                pitch = -pitch;
                continue;
            }
            x = nx;
            y = ny;
            z = nz;
            if (!breakOut && step > 10 && random.nextDouble() < 0.02) {
                this.worm(canvas, x, y, z, yaw + (random.nextBoolean() ? 1.2 : -1.2), length / 2, random, minDepth, carved, false);
            }
        }
    }

    private void entrance(Canvas canvas, Random random, List<double[]> chambers, List<int[]> inside, CarveSet carved) {
        double[] target;
        if (!chambers.isEmpty()) {
            target = chambers.get(0);
        } else {
            int[] at = inside.get(random.nextInt(inside.size()));
            target = new double[] {at[0], at[1], at[2]};
        }
        // Walk outwards horizontally from the target until we leave the mountain, then dig back in
        double best = Double.MAX_VALUE;
        double bestYaw = 0;
        for (int i = 0; i < 16; i++) {
            double yaw = Math.PI * 2 * i / 16;
            for (int k = 1; k < 200; k++) {
                int x = (int) Math.floor(target[0] + Math.cos(yaw) * k);
                int z = (int) Math.floor(target[2] + Math.sin(yaw) * k);
                if (this.depthAt(x, (int) Math.floor(target[1]), z) == 0) {
                    if (k < best) {
                        best = k;
                        bestYaw = yaw;
                    }
                    break;
                }
            }
        }
        if (best == Double.MAX_VALUE) {
            return;
        }
        double sx = target[0] + Math.cos(bestYaw) * (best + 1);
        double sz = target[2] + Math.sin(bestYaw) * (best + 1);
        double r = Math.max(1.5, this.tunnelRadius[0] + 0.5);
        for (double k = 0; k <= best + 1; k += 0.7) {
            double t = k / (best + 1);
            double x = sx + (target[0] - sx) * t + Math.sin(k * 0.3) * 1.2;
            double z = sz + (target[2] - sz) * t + Math.cos(k * 0.25) * 1.2;
            double y = target[1] - (1 - t) * 1.5;
            this.sphere(canvas, x, y + (1 - t) * r * 0.4, z, r * (1 + (1 - t) * 0.4), 0, carved);
        }
    }

    private void decorate(Canvas canvas, CarveSet carved, List<double[]> chambers, Random random, long seed) {
        int st = this.style[0];
        List<long[]> floors = new ArrayList<>();
        List<long[]> ceilings = new ArrayList<>();
        for (long key : carved.set) {
            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            if (!canvas.air(x, y, z)) {
                continue;
            }
            if (canvas.solid(x, y - 1, z)) {
                floors.add(new long[] {x, y, z});
            }
            if (canvas.solid(x, y + 1, z)) {
                ceilings.add(new long[] {x, y, z});
            }
        }

        // Lakes in the bottom of the chambers
        if (this.lake[0] != 0) {
            BlockState fluid = (this.lake[0] == 2 ? Blocks.LAVA : Blocks.WATER).defaultBlockState();
            for (double[] c : chambers) {
                int level = (int) Math.floor(c[1] - c[4] * 0.35);
                int rx = (int) Math.ceil(c[3] * 1.3);
                int rz = (int) Math.ceil(c[5] * 1.3);
                for (int dx = -rx; dx <= rx; dx++) {
                    for (int dz = -rz; dz <= rz; dz++) {
                        for (int y = level - (int) c[4]; y <= level; y++) {
                            int x = (int) Math.floor(c[0]) + dx;
                            int z = (int) Math.floor(c[2]) + dz;
                            if (carved.set.contains(BlockPos.asLong(x, y, z)) && canvas.air(x, y, z) && this.enclosed(canvas, x, y, z, carved, level)) {
                                canvas.set(x, y, z, fluid);
                            }
                        }
                    }
                }
            }
        }

        // Floors: moss, sculk, ice or dripstone patches, and stalagmites
        for (long[] f : floors) {
            int x = (int) f[0];
            int y = (int) f[1];
            int z = (int) f[2];
            if (!canvas.air(x, y, z)) {
                continue;
            }
            double patch = Fx.fbm(x / 6.0, y / 6.0, z / 6.0, seed + 5, 2);
            BlockState floor = canvas.get(x, y - 1, z);
            switch (st) {
                case 1 -> {
                    if (patch > -0.2) {
                        canvas.set(x, y - 1, z, Blocks.MOSS_BLOCK.defaultBlockState());
                        double roll = random.nextDouble();
                        if (roll < 0.25) {
                            canvas.set(x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
                        } else if (roll < 0.33) {
                            canvas.set(x, y, z, Blocks.AZALEA.defaultBlockState());
                        } else if (roll < 0.36) {
                            canvas.set(x, y, z, Blocks.FLOWERING_AZALEA.defaultBlockState());
                        }
                        continue;
                    }
                }
                case 2 -> {
                    if (patch > -0.3) {
                        canvas.set(x, y - 1, z, Blocks.SCULK.defaultBlockState());
                        if (random.nextDouble() < 0.02) {
                            canvas.set(x, y, z, (random.nextBoolean() ? Blocks.SCULK_SENSOR : Blocks.SCULK_SHRIEKER).defaultBlockState());
                        }
                        continue;
                    }
                }
                case 3 -> {
                    if (patch > -0.1) {
                        canvas.set(x, y - 1, z, (patch > 0.3 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState());
                    }
                }
                default -> {
                }
            }
            if (patch > 0.25 && st == 0 && random.nextDouble() < this.dripstone[0]) {
                canvas.set(x, y - 1, z, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
            }
            if (st != 3 && floor.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
                && random.nextDouble() < this.dripstone[0] * 0.07) {
                this.spike(canvas, x, y, z, Direction.UP, 1 + random.nextInt(2 + (int) (this.dripstone[0] * 5)));
            }
            if (st == 3 && random.nextDouble() < this.dripstone[0] * 0.05) {
                this.iceSpike(canvas, x, y, z, Direction.UP, 1 + random.nextInt(5), random);
            }
        }

        // Ceilings: stalactites, or columns when the floor is close
        for (long[] c : ceilings) {
            int x = (int) c[0];
            int y = (int) c[1];
            int z = (int) c[2];
            if (!canvas.air(x, y, z)) {
                continue;
            }
            if (st == 1 && random.nextDouble() < 0.06) {
                // Hanging roots and glow berries
                int length = 1 + random.nextInt(4);
                for (int k = 0; k < length && canvas.air(x, y - k, z); k++) {
                    boolean end = k == length - 1 || !canvas.air(x, y - k - 1, z);
                    canvas.set(x, y - k, z, (random.nextDouble() < 0.4
                        ? (end ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                            .setValue(net.minecraft.world.level.block.CaveVines.BERRIES, random.nextBoolean())
                        : Blocks.HANGING_ROOTS.defaultBlockState()));
                    if (end) {
                        break;
                    }
                }
                continue;
            }
            if (random.nextDouble() < this.dripstone[0] * 0.09) {
                int gap = 0;
                while (gap < 24 && canvas.air(x, y - gap, z)) {
                    gap++;
                }
                if (st == 3) {
                    this.iceSpike(canvas, x, y, z, Direction.DOWN, Math.min(gap, 1 + random.nextInt(6)), random);
                } else if (gap <= 6 && random.nextDouble() < 0.4) {
                    // Column from ceiling to floor
                    for (int k = 0; k < gap; k++) {
                        canvas.set(x, y - k, z, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
                    }
                } else {
                    this.spike(canvas, x, y, z, Direction.DOWN, Math.min(gap - 1, 1 + random.nextInt(2 + (int) (this.dripstone[0] * 6))));
                }
            }
        }

        // Walls: lichen and amethyst nests
        for (long key : carved.set) {
            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            if (!canvas.air(x, y, z)) {
                continue;
            }
            for (Direction d : Direction.values()) {
                int wx = x + d.getStepX();
                int wy = y + d.getStepY();
                int wz = z + d.getStepZ();
                if (!canvas.solid(wx, wy, wz)) {
                    continue;
                }
                double roll = random.nextDouble();
                if (roll < this.crystals[0] * 0.006) {
                    this.nest(canvas, wx, wy, wz, random);
                } else if (roll < this.crystals[0] * 0.006 + this.lichen[0] * 0.08 && canvas.air(x, y, z) && st != 3) {
                    Block lichenBlock = st == 2 ? Blocks.SCULK_VEIN : Blocks.GLOW_LICHEN;
                    canvas.set(x, y, z, lichenBlock.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(d), true));
                }
            }
        }
    }

    /** True if water placed here stays: every side at this level is a wall or more lake. */
    private boolean enclosed(Canvas canvas, int x, int y, int z, CarveSet carved, int level) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int nx = x + d.getStepX();
            int nz = z + d.getStepZ();
            if (!canvas.solid(nx, y, nz) && !carved.set.contains(BlockPos.asLong(nx, y, nz))) {
                return false;
            }
        }
        return canvas.solid(x, y - 1, z) || carved.set.contains(BlockPos.asLong(x, y - 1, z));
    }

    /** A stalagmite (up) or stalactite (down) made of pointed dripstone with the right thickness. */
    private void spike(Canvas canvas, int x, int y, int z, Direction direction, int length) {
        if (length <= 0) {
            return;
        }
        int step = direction == Direction.UP ? 1 : -1;
        for (int k = 0; k < length; k++) {
            if (!canvas.air(x, y + k * step, z)) {
                length = k;
                break;
            }
        }
        for (int k = 0; k < length; k++) {
            DripstoneThickness thickness;
            int fromTip = length - 1 - k;
            if (fromTip == 0) {
                thickness = DripstoneThickness.TIP;
            } else if (fromTip == 1) {
                thickness = DripstoneThickness.FRUSTUM;
            } else if (k == 0) {
                thickness = DripstoneThickness.BASE;
            } else {
                thickness = DripstoneThickness.MIDDLE;
            }
            canvas.set(x, y + k * step, z, Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(PointedDripstoneBlock.TIP_DIRECTION, direction)
                .setValue(PointedDripstoneBlock.THICKNESS, thickness));
        }
    }

    private void iceSpike(Canvas canvas, int x, int y, int z, Direction direction, int length, Random random) {
        int step = direction == Direction.UP ? 1 : -1;
        for (int k = 0; k < length; k++) {
            if (!canvas.air(x, y + k * step, z)) {
                break;
            }
            double t = k / (double) length;
            canvas.set(x, y + k * step, z, (t < 0.5 ? Blocks.PACKED_ICE : t < 0.85 ? Blocks.ICE : Blocks.LIGHT_BLUE_STAINED_GLASS_PANE).defaultBlockState());
        }
    }

    /** A small amethyst geode in the wall: budding amethyst with crystals growing into the cave. */
    private void nest(Canvas canvas, int cx, int cy, int cz, Random random) {
        int r = 1 + random.nextInt(2);
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r * r + 1) {
                        continue;
                    }
                    int x = cx + dx;
                    int y = cy + dy;
                    int z = cz + dz;
                    if (!canvas.solid(x, y, z)) {
                        continue;
                    }
                    canvas.set(x, y, z, (random.nextDouble() < 0.4 ? Blocks.BUDDING_AMETHYST : Blocks.AMETHYST_BLOCK).defaultBlockState());
                    for (Direction d : Direction.values()) {
                        int ax = x + d.getStepX();
                        int ay = y + d.getStepY();
                        int az = z + d.getStepZ();
                        if (canvas.air(ax, ay, az) && random.nextDouble() < 0.5) {
                            Block bud = switch (random.nextInt(4)) {
                                case 0 -> Blocks.SMALL_AMETHYST_BUD;
                                case 1 -> Blocks.MEDIUM_AMETHYST_BUD;
                                case 2 -> Blocks.LARGE_AMETHYST_BUD;
                                default -> Blocks.AMETHYST_CLUSTER;
                            };
                            canvas.set(ax, ay, az, bud.defaultBlockState().setValue(AmethystClusterBlock.FACING, d));
                        }
                    }
                }
            }
        }
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("caves.style", this.style, STYLE_KEYS, "caves.style.");
        changed |= ImGui.sliderInt(t("caves.tunnels"), this.tunnels, 0, 20);
        changed |= ImGui.sliderInt(t("caves.tunnel_radius"), this.tunnelRadius, 1, 6);
        changed |= ImGui.sliderInt(t("caves.chambers"), this.chambers, 0, 10);
        changed |= ImGui.sliderInt(t("caves.chamber_size"), this.chamberSize, 3, 24);
        changed |= ImGui.sliderFloat(t("caves.dripstone"), this.dripstone, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("caves.crystals"), this.crystals, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("caves.lichen"), this.lichen, 0.0f, 1.0f, "%.2f");
        changed |= TreeTool.combo("caves.lake", this.lake, LAKE_KEYS, "caves.lake.");
        changed |= ImGui.sliderInt(t("caves.shell"), this.shell, 1, 10);
        if (ImGui.checkbox(t("caves.entrance"), this.entrance)) {
            this.entrance = !this.entrance;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        if (ImGui.button(t("tree.reroll"))) {
            this.variant[0] = ThreadLocalRandom.current().nextInt(1, 100);
            changed = true;
        }
        this.footer(changed, "caves.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Tunnels", this.tunnels[0]);
        tag.putInt("TunnelRadius", this.tunnelRadius[0]);
        tag.putInt("Chambers", this.chambers[0]);
        tag.putInt("ChamberSize", this.chamberSize[0]);
        tag.putFloat("Dripstone", this.dripstone[0]);
        tag.putFloat("Crystals", this.crystals[0]);
        tag.putFloat("Lichen", this.lichen[0]);
        tag.putInt("Lake", this.lake[0]);
        tag.putInt("Style", this.style[0]);
        tag.putBoolean("Entrance", this.entrance);
        tag.putInt("Shell", this.shell[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.tunnels[0] = Math.clamp(tag.getIntOr("Tunnels", 5), 0, 20);
        this.tunnelRadius[0] = Math.clamp(tag.getIntOr("TunnelRadius", 2), 1, 6);
        this.chambers[0] = Math.clamp(tag.getIntOr("Chambers", 3), 0, 10);
        this.chamberSize[0] = Math.clamp(tag.getIntOr("ChamberSize", 8), 3, 24);
        this.dripstone[0] = tag.getFloatOr("Dripstone", 0.5f);
        this.crystals[0] = tag.getFloatOr("Crystals", 0.3f);
        this.lichen[0] = tag.getFloatOr("Lichen", 0.4f);
        this.lake[0] = Math.clamp(tag.getIntOr("Lake", 1), 0, LAKE_KEYS.length - 1);
        this.style[0] = Math.clamp(tag.getIntOr("Style", 0), 0, STYLE_KEYS.length - 1);
        this.entrance = tag.getBooleanOr("Entrance", true);
        this.shell[0] = Math.clamp(tag.getIntOr("Shell", 3), 1, 10);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }

}
