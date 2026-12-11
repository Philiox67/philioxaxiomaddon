package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;

/**
 * Hydraulic erosion on the marked terrain: thousands of rain drops run downhill, carry material away from steep
 * parts and drop it where they slow down. Gullies form down the slopes, ridges get sharp, and the foot of every
 * slope fills with scree. An extra thermal pass lets loose material slide until it rests.
 */
public class ErosionTool extends SelectionEditTool {

    private static final String[] DEPOSIT_KEYS = {"auto", "gravel", "dirt", "sand", "scree"};

    private final float[] strength = {0.5f};
    private final int[] iterations = {4};
    private final float[] thermal = {0.3f};
    private final int[] deposit = {0};
    private boolean paintGullies = true;
    private boolean streams = false;
    private final int[] variant = {1};
    private boolean expert = false;
    private final int[] radius = {3};
    private final float[] inertia = {0.3f};
    private final float[] capacity = {4f};
    private final float[] depositSpeed = {0.3f};
    private final float[] evaporation = {0.02f};
    private final int[] lifetime = {64};
    private final float[] hardRock = {0.4f};

    @Override
    protected String id() {
        return "erosion";
    }

    @Override
    public String name() {
        return t("tool.erosion");
    }

    @Override
    public char iconChar() {
        return AddonIcons.EROSION;
    }

    @Override
    protected String historyKey() {
        return "history.erosion";
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        int sx = max.getX() - min.getX() + 1;
        int sz = max.getZ() - min.getZ() + 1;
        if (sx < 3 || sz < 3) {
            return;
        }
        int[] top = new int[sx * sz];
        float[] h = new float[sx * sz];
        boolean[] inside = new boolean[sx * sz];
        for (int x = 0; x < sx; x++) {
            for (int z = 0; z < sz; z++) {
                int wx = min.getX() + x;
                int wz = min.getZ() + z;
                int t = Integer.MIN_VALUE;
                for (int y = max.getY(); y >= min.getY(); y--) {
                    if (selection.contains(wx, y, wz) && canvas.solid(wx, y, wz)) {
                        t = y;
                        break;
                    }
                }
                int i = x * sz + z;
                inside[i] = t != Integer.MIN_VALUE;
                top[i] = inside[i] ? t : min.getY() - 1;
                h[i] = top[i];
            }
        }
        float[] flow = new float[sx * sz];
        Random random = new Random(this.variant[0] * 7919L);

        // ---- Hydraulic droplets ----
        // Rock wears away slower than soil
        float[] softness = new float[sx * sz];
        for (int x = 0; x < sx; x++) {
            for (int z = 0; z < sz; z++) {
                int i = x * sz + z;
                if (inside[i]) {
                    BlockState surface = canvas.get(min.getX() + x, top[i], min.getZ() + z);
                    softness[i] = soft(surface) ? 1f : 1f - this.hardRock[0] * 0.85f;
                }
            }
        }
        // Erosion brush: every drop takes material from a disc of cells, so gullies are smooth and not pitted
        int brushR = Math.max(1, this.radius[0]);
        List<int[]> brush = new java.util.ArrayList<>();
        double brushTotal = 0;
        for (int ox = -brushR; ox <= brushR; ox++) {
            for (int oz = -brushR; oz <= brushR; oz++) {
                double d = Math.sqrt(ox * ox + oz * oz);
                if (d <= brushR) {
                    double w = 1 - d / (brushR + 0.5);
                    brush.add(new int[] {ox, oz, (int) Math.round(w * 1000)});
                    brushTotal += w;
                }
            }
        }
        int drops = sx * sz * Math.max(1, this.iterations[0]);
        // Tuned for block heights: one drop moves at most a fraction of a block per step
        double erodeRate = 0.02 + this.strength[0] * 0.08;
        double depositRate = this.depositSpeed[0];
        double inertia = this.inertia[0];
        double capacityFactor = this.capacity[0] * 0.25 * (0.6 + this.strength[0]);
        double evaporate = this.evaporation[0];
        double gravity = 4;
        int life = this.lifetime[0];
        for (int d = 0; d < drops; d++) {
            double px = random.nextDouble() * (sx - 1);
            double pz = random.nextDouble() * (sz - 1);
            double dx = 0;
            double dz = 0;
            double speed = 1;
            double waterAmount = 1;
            double sediment = 0;
            for (int step = 0; step < life; step++) {
                int cx = (int) px;
                int cz = (int) pz;
                if (cx < 0 || cz < 0 || cx >= sx - 1 || cz >= sz - 1) {
                    break;
                }
                double fx = px - cx;
                double fz = pz - cz;
                int i00 = cx * sz + cz;
                int i10 = (cx + 1) * sz + cz;
                int i01 = cx * sz + cz + 1;
                int i11 = (cx + 1) * sz + cz + 1;
                if (!inside[i00]) {
                    break;
                }
                double gx = (h[i10] - h[i00]) * (1 - fz) + (h[i11] - h[i01]) * fz;
                double gz = (h[i01] - h[i00]) * (1 - fx) + (h[i11] - h[i10]) * fx;
                double height = h[i00] * (1 - fx) * (1 - fz) + h[i10] * fx * (1 - fz) + h[i01] * (1 - fx) * fz + h[i11] * fx * fz;
                dx = dx * inertia - gx * (1 - inertia);
                dz = dz * inertia - gz * (1 - inertia);
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len < 1e-6) {
                    double a = random.nextDouble() * Math.PI * 2;
                    dx = Math.cos(a);
                    dz = Math.sin(a);
                    len = 1;
                }
                dx /= len;
                dz /= len;
                px += dx;
                pz += dz;
                int nx = (int) px;
                int nz = (int) pz;
                if (nx < 0 || nz < 0 || nx >= sx - 1 || nz >= sz - 1 || !inside[nx * sz + nz]) {
                    break;
                }
                double nfx = px - nx;
                double nfz = pz - nz;
                int j = nx * sz + nz;
                double newHeight = h[j] * (1 - nfx) * (1 - nfz) + h[j + sz] * nfx * (1 - nfz) + h[j + 1] * (1 - nfx) * nfz + h[j + sz + 1] * nfx * nfz;
                double delta = newHeight - height;
                flow[i00] += (float) waterAmount;
                double capacityNow = Math.max(-delta, 0.01) * speed * waterAmount * capacityFactor;
                if (sediment > capacityNow || delta > 0) {
                    // Drop sediment where the water slows down or fills a pit, at the four corners
                    double amount = delta > 0 ? Math.min(delta, sediment) : (sediment - capacityNow) * depositRate;
                    sediment -= amount;
                    h[i00] += (float) (amount * (1 - fx) * (1 - fz));
                    h[i10] += (float) (amount * fx * (1 - fz));
                    h[i01] += (float) (amount * (1 - fx) * fz);
                    h[i11] += (float) (amount * fx * fz);
                } else {
                    double amount = Math.min((capacityNow - sediment) * erodeRate, -delta);
                    for (int[] bcell : brush) {
                        int ex = cx + bcell[0];
                        int ez = cz + bcell[1];
                        if (ex < 0 || ez < 0 || ex >= sx || ez >= sz) {
                            continue;
                        }
                        int e = ex * sz + ez;
                        if (!inside[e]) {
                            continue;
                        }
                        double take = amount * (bcell[2] / 1000.0) / brushTotal * softness[e];
                        take = Math.min(take, Math.max(0, h[e] - (top[e] - 24)));
                        h[e] -= (float) take;
                        sediment += take;
                    }
                }
                speed = Math.min(5, Math.sqrt(Math.max(0, speed * speed - delta * gravity)));
                waterAmount *= 1 - evaporate;
            }
        }

        // ---- Thermal: loose material slides down until slopes are stable ----
        double talus = 3.0 - this.thermal[0] * 1.8;
        int passes = (int) (this.thermal[0] * 30);
        for (int pass = 0; pass < passes; pass++) {
            for (int x = 1; x < sx - 1; x++) {
                for (int z = 1; z < sz - 1; z++) {
                    int i = x * sz + z;
                    if (!inside[i]) {
                        continue;
                    }
                    int lowest = -1;
                    float drop = 0;
                    for (int[] o : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        int j = (x + o[0]) * sz + z + o[1];
                        if (inside[j] && h[i] - h[j] > drop) {
                            drop = h[i] - h[j];
                            lowest = j;
                        }
                    }
                    if (lowest >= 0 && drop > talus) {
                        float move = (float) ((drop - talus) * 0.5);
                        h[i] -= move;
                        h[lowest] += move;
                    }
                }
            }
        }

        // ---- Write back ----
        float maxFlow = 0;
        for (float f : flow) {
            maxFlow = Math.max(maxFlow, f);
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = 0; x < sx; x++) {
            for (int z = 0; z < sz; z++) {
                int i = x * sz + z;
                if (!inside[i]) {
                    continue;
                }
                int wx = min.getX() + x;
                int wz = min.getZ() + z;
                int oldTop = top[i];
                int newTop = Math.round(h[i]);
                BlockState surface = canvas.get(wx, oldTop, wz);
                BlockState plant = canvas.get(wx, oldTop + 1, wz);
                if (newTop < oldTop) {
                    for (int y = oldTop + (plant.canBeReplaced() && !plant.isAir() ? 1 : 0); y > newTop; y--) {
                        canvas.set(wx, y, wz, air);
                    }
                    // Grass grows back on exposed dirt
                    if (surface.is(Blocks.GRASS_BLOCK) && canvas.get(wx, newTop, wz).is(Blocks.DIRT)) {
                        canvas.set(wx, newTop, wz, Blocks.GRASS_BLOCK.defaultBlockState());
                    }
                } else if (newTop > oldTop) {
                    for (int y = oldTop + 1; y <= newTop; y++) {
                        canvas.set(wx, y, wz, this.depositBlock(surface, wx, y, wz, random).defaultBlockState());
                    }
                }
                double share = maxFlow > 0 ? flow[i] / maxFlow : 0;
                int finalTop = Math.max(newTop, Math.min(oldTop, newTop));
                if (this.paintGullies && share > 0.12) {
                    canvas.set(wx, finalTop, wz, (share > 0.3 ? Blocks.GRAVEL : random.nextBoolean() ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState());
                }
                if (this.streams && share > 0.35 && canvas.air(wx, finalTop + 1, wz)) {
                    canvas.set(wx, finalTop, wz, Blocks.WATER.defaultBlockState());
                }
            }
        }
    }

    private static boolean soft(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
            || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.MUD)
            || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.CLAY);
    }

    private Block depositBlock(BlockState surface, int x, int y, int z, Random random) {
        return switch (this.deposit[0]) {
            case 1 -> Blocks.GRAVEL;
            case 2 -> Blocks.COARSE_DIRT;
            case 3 -> Blocks.SAND;
            case 4 -> random.nextDouble() < 0.5 ? Blocks.GRAVEL : random.nextBoolean() ? Blocks.COBBLESTONE : Blocks.ANDESITE;
            default -> {
                if (surface.is(Blocks.SAND) || surface.is(Blocks.SANDSTONE)) {
                    yield Blocks.SAND;
                }
                if (surface.is(Blocks.RED_SAND) || surface.is(Blocks.TERRACOTTA)) {
                    yield Blocks.RED_SAND;
                }
                if (surface.is(Blocks.GRASS_BLOCK) || surface.is(Blocks.DIRT)) {
                    yield random.nextDouble() < 0.7 ? Blocks.COARSE_DIRT : Blocks.GRAVEL;
                }
                yield random.nextDouble() < 0.6 ? Blocks.GRAVEL : Blocks.COBBLESTONE;
            }
        };
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = ImGui.sliderFloat(t("erosion.strength"), this.strength, 0.05f, 1.0f, "%.2f");
        changed |= ImGui.sliderInt(t("erosion.iterations"), this.iterations, 1, 20);
        changed |= ImGui.sliderFloat(t("erosion.thermal"), this.thermal, 0.0f, 1.0f, "%.2f");
        changed |= TreeTool.combo("erosion.deposit", this.deposit, DEPOSIT_KEYS, "erosion.deposit.");
        if (ImGui.checkbox(t("erosion.gullies"), this.paintGullies)) {
            this.paintGullies = !this.paintGullies;
            changed = true;
        }
        if (ImGui.checkbox(t("erosion.streams"), this.streams)) {
            this.streams = !this.streams;
            changed = true;
        }
        changed |= ImGui.sliderFloat(t("erosion.hard_rock"), this.hardRock, 0f, 1f, "%.2f");
        if (ImGui.checkbox(t("erosion.expert"), this.expert)) {
            this.expert = !this.expert;
        }
        if (this.expert) {
            changed |= ImGui.sliderInt(t("erosion.radius"), this.radius, 1, 6);
            changed |= ImGui.sliderFloat(t("erosion.inertia"), this.inertia, 0f, 0.9f, "%.2f");
            changed |= ImGui.sliderFloat(t("erosion.capacity"), this.capacity, 1f, 12f, "%.1f");
            changed |= ImGui.sliderFloat(t("erosion.deposit_speed"), this.depositSpeed, 0.05f, 1f, "%.2f");
            changed |= ImGui.sliderFloat(t("erosion.evaporation"), this.evaporation, 0.005f, 0.1f, "%.3f");
            changed |= ImGui.sliderInt(t("erosion.lifetime"), this.lifetime, 16, 160);
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "erosion.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putFloat("Strength", this.strength[0]);
        tag.putInt("Iterations", this.iterations[0]);
        tag.putFloat("Thermal", this.thermal[0]);
        tag.putInt("Deposit", this.deposit[0]);
        tag.putBoolean("Gullies", this.paintGullies);
        tag.putBoolean("Streams", this.streams);
        tag.putInt("Variant", this.variant[0]);
        tag.putInt("Radius", this.radius[0]);
        tag.putFloat("Inertia", this.inertia[0]);
        tag.putFloat("Capacity", this.capacity[0]);
        tag.putFloat("DepositSpeed", this.depositSpeed[0]);
        tag.putFloat("Evaporation", this.evaporation[0]);
        tag.putInt("Lifetime", this.lifetime[0]);
        tag.putFloat("HardRock", this.hardRock[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.strength[0] = tag.getFloatOr("Strength", 0.5f);
        this.iterations[0] = Math.clamp(tag.getIntOr("Iterations", 4), 1, 20);
        this.thermal[0] = tag.getFloatOr("Thermal", 0.3f);
        this.deposit[0] = Math.clamp(tag.getIntOr("Deposit", 0), 0, DEPOSIT_KEYS.length - 1);
        this.paintGullies = tag.getBooleanOr("Gullies", true);
        this.streams = tag.getBooleanOr("Streams", false);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.radius[0] = Math.clamp(tag.getIntOr("Radius", 3), 1, 6);
        this.inertia[0] = tag.getFloatOr("Inertia", 0.3f);
        this.capacity[0] = tag.getFloatOr("Capacity", 4f);
        this.depositSpeed[0] = tag.getFloatOr("DepositSpeed", 0.3f);
        this.evaporation[0] = tag.getFloatOr("Evaporation", 0.02f);
        this.lifetime[0] = Math.clamp(tag.getIntOr("Lifetime", 64), 16, 160);
        this.hardRock[0] = tag.getFloatOr("HardRock", 0.4f);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }

}
