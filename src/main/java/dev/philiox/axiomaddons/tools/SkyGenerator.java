package dev.philiox.axiomaddons.tools;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fills a sky area with clouds in different styles and the things that belong to a sky: birds, floating islands,
 * a rainbow, hot air balloons, sun or moon, lightning and rain under storm clouds.
 */
public final class SkyGenerator {

    public static final String[] STYLE_KEYS = {"cumulus", "storm", "stratus", "cirrus", "sunset", "fantasy", "mixed"};
    public static final int CUMULUS = 0;
    public static final int STORM = 1;
    public static final int STRATUS = 2;
    public static final int CIRRUS = 3;
    public static final int SUNSET = 4;
    public static final int FANTASY = 5;
    public static final int MIXED = 6;

    public static final String[] MATERIAL_KEYS = {"wool", "glass", "snow"};
    public static final int WOOL = 0;
    public static final int GLASS = 1;
    public static final int SNOW = 2;

    public static final String[] CELESTIAL_KEYS = {"none", "sun", "moon"};

    public interface Area {
        boolean contains(int x, int y, int z);
    }

    // Settings
    public int style = MIXED;
    public int material = WOOL;
    public int clouds = 8;
    public int size = 12;
    public float puffiness = 0.6f;
    public int colour = 0;
    public int birds = 4;
    public int islands = 2;
    public int balloons = 1;
    public int celestial = 1;
    public boolean rainbow = true;
    public boolean rain = true;
    public boolean lightning = true;
    public long seed = 1;

    private LiveEditTool.Canvas canvas;
    private Area area;

    public void generate(LiveEditTool.Canvas canvas, Area area, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.canvas = canvas;
        this.area = area;
        Random random = new Random(this.seed * 92821L + this.style * 31L + this.material);
        int width = maxX - minX + 1;
        int length = maxZ - minZ + 1;
        int tall = maxY - minY + 1;

        // Sun or moon first, the clouds may cover a part of it
        if (this.celestial > 0) {
            int r = Math.max(3, Math.min(Math.min(width, length) / 8, 9));
            int x = minX + r + 2 + random.nextInt(Math.max(1, width - 2 * r - 4));
            int z = minZ + r + 2 + random.nextInt(Math.max(1, length - 2 * r - 4));
            int y = maxY - r - 1;
            this.celestial(x, Math.max(minY + r, y), z, r, this.celestial == 2, random);
        }

        if (this.rainbow) {
            boolean alongX = width >= length;
            int span = alongX ? width : length;
            int radius = Math.max(6, Math.min(span / 2 - 9, tall - 9));
            int cx = (minX + maxX) / 2;
            int cz = (minZ + maxZ) / 2;
            this.rainbow(cx, minY, cz, radius, alongX);
        }

        List<int[]> storms = new ArrayList<>();
        for (int i = 0; i < this.clouds; i++) {
            int style = this.style == MIXED ? new int[] {CUMULUS, CUMULUS, CUMULUS, STORM, STRATUS, CIRRUS}[random.nextInt(6)] : this.style;
            double scale = this.size * (0.6 + random.nextDouble() * 0.8);
            int x = minX + random.nextInt(width);
            int z = minZ + random.nextInt(length);
            // Cirrus high up, storms low and thick, the rest in between
            double band = style == CIRRUS ? 0.75 + random.nextDouble() * 0.2 : style == STORM ? 0.15 + random.nextDouble() * 0.2
                : 0.3 + random.nextDouble() * 0.35;
            int y = minY + (int) (tall * band);
            switch (style) {
                case STORM -> {
                    this.storm(x, y, z, scale, random);
                    storms.add(new int[] {x, y, z, (int) scale});
                }
                case STRATUS -> this.stratus(x, y, z, scale, random);
                case CIRRUS -> this.cirrus(x, y, z, scale, random);
                default -> this.cumulus(x, y, z, scale, style, random);
            }
        }

        for (int[] s : storms) {
            if (this.rain) {
                this.rain(s[0], s[1], s[2], s[3], random);
            }
            if (this.lightning) {
                int bolts = 1 + random.nextInt(2);
                for (int b = 0; b < bolts; b++) {
                    this.lightning(s[0] + (random.nextInt(s[3] + 1) - s[3] / 2), s[1], s[2] + (random.nextInt(s[3] + 1) - s[3] / 2), random);
                }
            }
        }

        for (int i = 0; i < this.islands; i++) {
            int r = 3 + random.nextInt(5);
            int x = minX + r + random.nextInt(Math.max(1, width - 2 * r));
            int z = minZ + r + random.nextInt(Math.max(1, length - 2 * r));
            int y = minY + (int) (tall * (0.35 + random.nextDouble() * 0.4));
            this.island(x, y, z, r, random);
        }

        for (int i = 0; i < this.balloons; i++) {
            int x = minX + 5 + random.nextInt(Math.max(1, width - 10));
            int z = minZ + 5 + random.nextInt(Math.max(1, length - 10));
            int y = minY + (int) (tall * (0.25 + random.nextDouble() * 0.45));
            this.balloon(x, y, z, random);
        }

        for (int i = 0; i < this.birds; i++) {
            int x = minX + random.nextInt(width);
            int z = minZ + random.nextInt(length);
            int y = minY + (int) (tall * (0.2 + random.nextDouble() * 0.6));
            this.flock(x, y, z, random);
        }
    }

    private void put(int x, int y, int z, Block block) {
        this.put(x, y, z, block.defaultBlockState());
    }

    private void put(int x, int y, int z, BlockState state) {
        if (this.area.contains(x, y, z) && this.canvas.free(x, y, z)) {
            this.canvas.set(x, y, z, state);
        }
    }

    /** Outside the area too: rain and lightning reach down to the ground. */
    private void putBelow(int x, int y, int z, Block block) {
        if (this.canvas.free(x, y, z)) {
            this.canvas.set(x, y, z, block.defaultBlockState());
        }
    }

    // Clouds

    private record Puff(double x, double y, double z, double r) {
    }

    /** Metaball field with noise: above the threshold is cloud. */
    private static double field(List<Puff> puffs, double x, double y, double z, double squash) {
        double sum = 0;
        for (Puff p : puffs) {
            double dx = x - p.x;
            double dy = (y - p.y) / squash;
            double dz = z - p.z;
            double d = (dx * dx + dy * dy + dz * dz) / (p.r * p.r);
            if (d < 1) {
                sum += (1 - d) * (1 - d);
            }
        }
        return sum;
    }

    private void fillPuffs(List<Puff> puffs, int base, double squash, CloudPaint paint) {
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (Puff p : puffs) {
            minX = Math.min(minX, p.x - p.r);
            maxX = Math.max(maxX, p.x + p.r);
            minZ = Math.min(minZ, p.z - p.r);
            maxZ = Math.max(maxZ, p.z + p.r);
            maxY = Math.max(maxY, p.y + p.r * squash);
        }
        double top = Math.max(base + 1, maxY);
        for (int x = (int) Math.floor(minX); x <= maxX; x++) {
            for (int z = (int) Math.floor(minZ); z <= maxZ; z++) {
                for (int y = base; y <= top; y++) {
                    double f = field(puffs, x + 0.5, y + 0.5, z + 0.5, squash);
                    if (f <= 0) {
                        continue;
                    }
                    double n = Fx.fbm(x * 0.15, y * 0.15, z * 0.15, this.seed, 3);
                    if (f + n * 0.25 * this.puffiness > 0.18) {
                        double rel = (y - base) / Math.max(1.0, top - base);
                        BlockState state = paint.paint(x, y, z, rel);
                        if (state != null) {
                            this.put(x, y, z, state);
                        }
                    }
                }
            }
        }
    }

    private interface CloudPaint {
        BlockState paint(int x, int y, int z, double rel);
    }

    private Block shade(int tone) {
        // tone 0 = bright top, 1 = middle, 2 = shadow, 3 = dark storm
        return switch (this.material) {
            case GLASS -> new Block[] {Blocks.WHITE_STAINED_GLASS, Blocks.GLASS, Blocks.LIGHT_GRAY_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS}[tone];
            case SNOW -> new Block[] {Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW, Blocks.LIGHT_GRAY_CONCRETE_POWDER, Blocks.GRAY_CONCRETE_POWDER}[tone];
            default -> new Block[] {Blocks.WHITE_WOOL, Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_WOOL, Blocks.GRAY_WOOL}[tone];
        };
    }

    private Block sunsetShade(double rel) {
        boolean glass = this.material == GLASS;
        if (rel < 0.2) {
            return glass ? Blocks.PURPLE_STAINED_GLASS : Blocks.PURPLE_WOOL;
        }
        if (rel < 0.45) {
            return glass ? Blocks.MAGENTA_STAINED_GLASS : Blocks.MAGENTA_WOOL;
        }
        if (rel < 0.7) {
            return glass ? Blocks.PINK_STAINED_GLASS : Blocks.PINK_WOOL;
        }
        return glass ? Blocks.ORANGE_STAINED_GLASS : rel < 0.88 ? Blocks.ORANGE_WOOL : Blocks.YELLOW_WOOL;
    }

    private void cumulus(int x, int y, int z, double scale, int style, Random random) {
        List<Puff> puffs = new ArrayList<>();
        int count = 3 + random.nextInt(4);
        double angle = random.nextDouble() * Math.PI;
        for (int i = 0; i < count; i++) {
            double along = (i - (count - 1) / 2.0) * scale * 0.55 + (random.nextDouble() - 0.5) * scale * 0.3;
            double side = (random.nextDouble() - 0.5) * scale * 0.5;
            double middle = 1 - Math.abs(i - (count - 1) / 2.0) / count;
            double r = scale * (0.45 + random.nextDouble() * 0.25) * (0.7 + middle * 0.5);
            puffs.add(new Puff(x + Math.cos(angle) * along - Math.sin(angle) * side, y + r * 0.2,
                z + Math.sin(angle) * along + Math.cos(angle) * side, r));
        }
        // A few small puffs on top for the cauliflower look
        for (int i = 0; i < count / 2 + 1; i++) {
            Puff p = puffs.get(random.nextInt(puffs.size()));
            puffs.add(new Puff(p.x + (random.nextDouble() - 0.5) * p.r, p.y + p.r * 0.55, p.z + (random.nextDouble() - 0.5) * p.r, p.r * 0.6));
        }
        this.fillPuffs(puffs, y, 0.75, (px, py, pz, rel) -> {
            if (style == SUNSET) {
                return this.sunsetShade(rel).defaultBlockState();
            }
            if (style == FANTASY) {
                Fx.Colour c = Fx.colour(this.colour, py);
                return (rel < 0.25 ? c.glass() : rel < 0.75 ? c.light() : Blocks.WHITE_STAINED_GLASS).defaultBlockState();
            }
            return this.shade(rel < 0.12 ? 2 : rel < 0.3 ? 1 : 0).defaultBlockState();
        });
    }

    private void storm(int x, int y, int z, double scale, Random random) {
        double big = scale * 1.4;
        List<Puff> puffs = new ArrayList<>();
        int count = 5 + random.nextInt(4);
        for (int i = 0; i < count; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double d = random.nextDouble() * big * 0.6;
            double r = big * (0.4 + random.nextDouble() * 0.25);
            puffs.add(new Puff(x + Math.cos(a) * d, y + r * 0.3 + random.nextDouble() * big * 0.4, z + Math.sin(a) * d, r));
        }
        // Anvil: a wide flat layer on top
        double anvilY = y + big * 1.1;
        for (int i = 0; i < 4; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            puffs.add(new Puff(x + Math.cos(a) * big * 0.5, anvilY, z + Math.sin(a) * big * 0.5, big * 0.8));
        }
        this.fillPuffs(puffs, y, 0.55, (px, py, pz, rel) -> this.shade(rel < 0.25 ? 3 : rel < 0.6 ? 2 : rel < 0.85 ? 1 : 0).defaultBlockState());
    }

    private void stratus(int x, int y, int z, double scale, Random random) {
        double rx = scale * 2.2;
        double rz = scale * 1.4;
        int thickness = 1 + random.nextInt(2);
        double angle = random.nextDouble() * Math.PI;
        int reach = (int) Math.ceil(Math.max(rx, rz));
        long s = this.seed + 17;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double ax = dx * Math.cos(angle) + dz * Math.sin(angle);
                double az = -dx * Math.sin(angle) + dz * Math.cos(angle);
                double d = (ax * ax) / (rx * rx) + (az * az) / (rz * rz);
                double n = Fx.fbm((x + dx) * 0.09, y * 0.1, (z + dz) * 0.09, s, 3);
                if (d + n * 0.6 > 1 || n < -0.25) {
                    continue;
                }
                int t = thickness + (n > 0.2 ? 1 : 0);
                for (int k = 0; k < t; k++) {
                    this.put(x + dx, y + k, z + dz, this.shade(k == 0 ? 1 : 0));
                }
            }
        }
    }

    private void cirrus(int x, int y, int z, double scale, Random random) {
        int streaks = 3 + random.nextInt(4);
        double angle = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < streaks; i++) {
            double offset = (i - streaks / 2.0) * 3 + random.nextDouble() * 2;
            double length = scale * (1.5 + random.nextDouble() * 1.5);
            double curve = (random.nextDouble() - 0.5) * 0.06;
            double sx = x - Math.sin(angle) * offset;
            double sz = z + Math.cos(angle) * offset;
            int sy = y + random.nextInt(3);
            for (double l = 0; l < length; l += 0.7) {
                double a = angle + curve * l;
                double px = sx + Math.cos(a) * l;
                double pz = sz + Math.sin(a) * l;
                double fray = Math.sin(l / length * Math.PI);
                if (random.nextDouble() > 0.35 + fray * 0.6) {
                    continue;
                }
                Block block = this.material == WOOL ? (fray > 0.7 ? Blocks.WHITE_STAINED_GLASS : Blocks.WHITE_STAINED_GLASS_PANE)
                    : Blocks.WHITE_STAINED_GLASS_PANE;
                this.put((int) Math.floor(px), sy, (int) Math.floor(pz), block);
                // Wispy tails hanging down
                if (random.nextDouble() < 0.08) {
                    this.put((int) Math.floor(px), sy - 1, (int) Math.floor(pz), Blocks.WHITE_STAINED_GLASS_PANE);
                }
            }
        }
    }

    // Weather under storms

    private int ground(int x, int y, int z) {
        for (int k = 0; k < 320 && y - k > this.canvas.minY(); k++) {
            if (this.canvas.solid(x, y - k, z) || !this.canvas.get(x, y - k, z).getFluidState().isEmpty()) {
                return y - k;
            }
        }
        return this.canvas.minY();
    }

    private void rain(int x, int y, int z, int scale, Random random) {
        int streaks = scale * scale / 2;
        for (int i = 0; i < streaks; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(random.nextDouble()) * scale * 1.1;
            int px = x + (int) Math.round(Math.cos(a) * d);
            int pz = z + (int) Math.round(Math.sin(a) * d);
            int top = y - 1;
            while (top > y - 6 && !this.canvas.air(px, top, pz)) {
                top--;
            }
            int floor = this.ground(px, top, pz);
            for (int py = top - random.nextInt(4); py > floor; py -= 3 + random.nextInt(5)) {
                int len = 1 + random.nextInt(3);
                for (int k = 0; k < len && py - k > floor; k++) {
                    this.putBelow(px, py - k, pz, random.nextInt(3) == 0 ? Blocks.LIGHT_GRAY_STAINED_GLASS_PANE : Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
                }
            }
        }
    }

    private void lightning(int x, int y, int z, Random random) {
        int floor = this.ground(x, y - 1, z);
        if (y - floor < 6) {
            return;
        }
        Fx.bolt(x + 0.5, y, z + 0.5, x + 0.5 + (random.nextDouble() - 0.5) * 6, floor + 1, z + 0.5 + (random.nextDouble() - 0.5) * 6,
            0.35, 0, 0, 0.3, random, (ax, ay, az, bx, by, bz, depth) ->
                Fx.line(ax, ay, az, bx, by, bz, (px, py, pz, t) -> {
                    this.putBelow(px, py, pz, depth == 0 ? Blocks.WHITE_STAINED_GLASS : Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
                    if (depth == 0 && random.nextDouble() < 0.25) {
                        this.putBelow(px + random.nextInt(3) - 1, py, pz + random.nextInt(3) - 1, Blocks.YELLOW_STAINED_GLASS_PANE);
                    }
                }));
        // Strike mark
        this.canvas.set(x, floor, z, Blocks.MAGMA_BLOCK.defaultBlockState());
        this.putBelow(x, floor + 1, z, Blocks.FIRE);
    }

    // Extras

    private void celestial(int x, int y, int z, int r, boolean moon, Random random) {
        for (int dx = -r - 2; dx <= r + 2; dx++) {
            for (int dy = -r - 2; dy <= r + 2; dy++) {
                for (int dz = -r - 2; dz <= r + 2; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    Block block = null;
                    if (moon) {
                        if (d < r - 0.5) {
                            double crater = Fx.fbm((x + dx) * 0.4, (y + dy) * 0.4, (z + dz) * 0.4, this.seed + 5, 2);
                            block = crater > 0.3 ? Blocks.LIGHT_GRAY_CONCRETE : crater > 0.15 ? Blocks.SMOOTH_STONE : Blocks.WHITE_CONCRETE;
                        } else if (d < r + 0.5) {
                            block = Blocks.WHITE_STAINED_GLASS;
                        } else if (d < r + 2 && random.nextDouble() < 0.12) {
                            block = Blocks.LIGHT_BLUE_STAINED_GLASS_PANE;
                        }
                    } else {
                        if (d < r * 0.6) {
                            block = Blocks.SHROOMLIGHT;
                        } else if (d < r - 0.5) {
                            block = Blocks.GLOWSTONE;
                        } else if (d < r + 0.5) {
                            block = Blocks.YELLOW_STAINED_GLASS;
                        } else if (d < r + 2 && random.nextDouble() < 0.25) {
                            block = Blocks.ORANGE_STAINED_GLASS_PANE;
                        }
                    }
                    if (block != null) {
                        this.put(x + dx, y + dy, z + dz, block);
                    }
                }
            }
        }
    }

    private static final Block[] RAINBOW = {Blocks.RED_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS,
        Blocks.LIME_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS};

    private void rainbow(int cx, int baseY, int cz, int radius, boolean alongX) {
        int outer = radius + RAINBOW.length;
        for (int a = -outer; a <= outer; a++) {
            for (int dy = 0; dy <= outer; dy++) {
                double d = Math.sqrt(a * a + dy * dy);
                int band = (int) Math.floor(outer - d);
                if (band < 0 || band >= RAINBOW.length) {
                    continue;
                }
                int x = alongX ? cx + a : cx;
                int z = alongX ? cz : cz + a;
                this.put(x, baseY + dy, z, RAINBOW[band]);
            }
        }
    }

    private void island(int x, int y, int z, int r, Random random) {
        long s = this.seed + x * 31L + z;
        int depth = (int) (r * 1.6);
        for (int dx = -r - 1; dx <= r + 1; dx++) {
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) + Fx.noise((x + dx) * 0.3, y * 0.3, (z + dz) * 0.3, s) * 1.2;
                if (d > r) {
                    continue;
                }
                double t = 1 - d / r;
                int bottom = (int) Math.round(depth * Math.pow(t, 0.7) + Fx.rand(x + dx, 0, z + dz, s) * 2);
                for (int k = 0; k <= bottom; k++) {
                    Block block = k == 0 ? Blocks.GRASS_BLOCK : k < 3 ? Blocks.DIRT : Fx.rand(x + dx, y - k, z + dz, s) < 0.2 ? Blocks.ANDESITE
                        : Fx.rand(x + dx, y - k, z + dz, s + 1) < 0.08 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE;
                    this.put(x + dx, y - k, z + dz, block);
                }
                // Hanging roots and vines under the island
                if (random.nextDouble() < 0.12) {
                    int len = 1 + random.nextInt(3);
                    for (int k = 1; k <= len; k++) {
                        this.put(x + dx, y - bottom - k, z + dz, k == len && random.nextBoolean() ? Blocks.HANGING_ROOTS : Blocks.ROOTED_DIRT);
                    }
                }
                if (plant(random)) {
                    this.put(x + dx, y + 1, z + dz, random.nextInt(4) == 0 ? (random.nextBoolean() ? Blocks.POPPY : Blocks.DANDELION) : Blocks.SHORT_GRASS);
                }
            }
        }
        // A small tree in the middle
        if (r >= 4) {
            int h = 4 + random.nextInt(2);
            for (int k = 1; k <= h; k++) {
                this.put(x, y + k, z, Blocks.OAK_LOG);
            }
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy <= 2; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (dx * dx + dy * dy * 1.5 + dz * dz <= 5.5) {
                            this.put(x + dx, y + h + dy, z + dz, Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
                        }
                    }
                }
            }
        }
        // A little waterfall over the edge
        if (r >= 5 && random.nextBoolean()) {
            double a = random.nextDouble() * Math.PI * 2;
            int ex = x + (int) Math.round(Math.cos(a) * (r - 1));
            int ez = z + (int) Math.round(Math.sin(a) * (r - 1));
            this.canvas.set(ex, y, ez, Blocks.WATER.defaultBlockState());
        }
    }

    private static boolean plant(Random random) {
        return random.nextDouble() < 0.35;
    }

    private static final Block[][] BALLOON_COLOURS = {
        {Blocks.RED_WOOL, Blocks.YELLOW_WOOL}, {Blocks.BLUE_WOOL, Blocks.WHITE_WOOL}, {Blocks.ORANGE_WOOL, Blocks.PURPLE_WOOL},
        {Blocks.LIME_WOOL, Blocks.MAGENTA_WOOL}, {Blocks.CYAN_WOOL, Blocks.PINK_WOOL}};

    private void balloon(int x, int y, int z, Random random) {
        Block[] colours = BALLOON_COLOURS[random.nextInt(BALLOON_COLOURS.length)];
        int r = 4 + random.nextInt(2);
        int stripes = 6 + random.nextInt(3) * 2;
        int centre = y + r + 4;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r - 2; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    // Teardrop: narrower towards the bottom
                    double squeeze = dy < 0 ? 1 + (-dy / (double) r) * 0.6 : 1;
                    double d = Math.sqrt(dx * dx * squeeze * squeeze + dy * dy + dz * dz * squeeze * squeeze);
                    if (d > r || d < r - 1.2) {
                        continue;
                    }
                    double a = Math.atan2(dz, dx);
                    int stripe = (int) Math.floor((a + Math.PI) / (Math.PI * 2) * stripes);
                    this.put(x + dx, centre + dy, z + dz, colours[stripe % 2]);
                }
            }
        }
        // Burner and basket
        int basketTop = y + 1;
        this.put(x, centre - r - 2, z, Blocks.SHROOMLIGHT);
        for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            for (int k = basketTop + 1; k < centre - r - 1; k++) {
                this.put(x + c[0], k, z + c[1], Blocks.OAK_FENCE);
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                this.put(x + dx, y, z + dz, Blocks.SPRUCE_PLANKS);
                if (dx != 0 || dz != 0) {
                    this.put(x + dx, basketTop, z + dz, Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                        .setValue(BlockStateProperties.OPEN, true)
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, dx == 0 ? (dz < 0 ? Direction.SOUTH : Direction.NORTH)
                            : dx < 0 ? Direction.EAST : Direction.WEST));
                }
            }
        }
        this.put(x, basketTop, z, Blocks.CAMPFIRE);
    }

    private void flock(int x, int y, int z, Random random) {
        int count = 3 + random.nextInt(5);
        double angle = random.nextDouble() * Math.PI * 2;
        double fx = Math.cos(angle);
        double fz = Math.sin(angle);
        for (int i = 0; i < count; i++) {
            // V formation: the leader in front, the others behind on both sides
            int rank = (i + 1) / 2;
            int side = i % 2 == 0 ? 1 : -1;
            double back = rank * 3;
            double lateral = i == 0 ? 0 : side * rank * 3;
            int bx = (int) Math.round(x - fx * back - fz * lateral);
            int bz = (int) Math.round(z - fz * back + fx * lateral);
            int by = y + random.nextInt(2);
            this.bird(bx, by, bz, Math.abs(fx) > Math.abs(fz), random.nextBoolean());
        }
    }

    private void bird(int x, int y, int z, boolean wingsAlongZ, boolean wingsUp) {
        BlockState body = Blocks.BLACK_CONCRETE.defaultBlockState();
        this.put(x, y, z, body);
        int wy = wingsUp ? 1 : 0;
        for (int side : new int[] {-1, 1}) {
            int wx = wingsAlongZ ? 0 : side;
            int wz = wingsAlongZ ? side : 0;
            this.put(x + wx, y + wy, z + wz, Blocks.BLACK_STAINED_GLASS_PANE);
            this.put(x + wx * 2, y + wy, z + wz * 2, Blocks.BLACK_STAINED_GLASS_PANE);
        }
    }
}
