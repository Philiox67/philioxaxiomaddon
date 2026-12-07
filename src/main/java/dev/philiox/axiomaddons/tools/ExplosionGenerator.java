package dev.philiox.axiomaddons.tools;

import dev.philiox.axiomaddons.ShapeSmoothing;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A frozen explosion: a crater, flying debris made of the blasted blocks, a fireball of glass, scorched and
 * cracked ground and fire. Types: bomb, mushroom cloud, meteor impact and magic blast. "Aftermath" shows the
 * moment after: debris lies on the ground and only smoke is left.
 */
public final class ExplosionGenerator {

    public static final int BOMB = 0;
    public static final int MUSHROOM = 1;
    public static final int METEOR = 2;
    public static final int MAGIC = 3;
    public static final String[] TYPE_KEYS = {"bomb", "mushroom", "meteor", "magic"};

    public int type = BOMB;
    public int radius = 8;
    public float debris = 0.5f;
    public float debrisRange = 1.5f;
    public boolean fireball = true;
    public boolean aftermath = false;
    public boolean scorch = true;
    public boolean cracks = true;
    public int colour = 0;
    /** Direction the meteor comes from, as yaw in degrees. */
    public float meteorYaw = 0;
    public long seed = 1;

    private LiveEditTool.Canvas canvas;
    private Random random;

    public void generate(int cx, int cy, int cz, LiveEditTool.Canvas canvas) {
        this.canvas = canvas;
        this.random = new Random(this.seed * 341873128712L + this.type);
        int r = Math.max(2, this.radius);
        List<BlockState> blasted = new ArrayList<>();

        // Meteor craters are a bit wider and shallower, and pushed away from where it came from
        double stretch = this.type == METEOR ? 1.25 : 1.0;
        double depth = this.type == METEOR ? 0.6 : this.type == MUSHROOM ? 0.75 : 0.85;
        double yaw = Math.toRadians(this.meteorYaw);
        double shiftX = this.type == METEOR ? -Math.sin(yaw) * r * 0.25 : 0;
        double shiftZ = this.type == METEOR ? Math.cos(yaw) * r * 0.25 : 0;

        // 1. Crater, then the rim around it once the crater is open
        List<double[]> rim = new ArrayList<>();
        int reach = (int) Math.ceil(r * stretch * 1.5) + 2;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    int x = cx + dx;
                    int y = cy + dy;
                    int z = cz + dz;
                    double px = (dx - shiftX) / stretch;
                    double pz = (dz - shiftZ) / stretch;
                    double py = dy < 0 ? dy / depth : dy * 0.8;
                    double d = Math.sqrt(px * px + py * py + pz * pz);
                    double edge = r * (0.8 + 0.35 * Fx.fbm(x / 4.0, y / 4.0, z / 4.0, this.seed, 3));
                    BlockState state = canvas.get(x, y, z);
                    if (d < edge) {
                        if (!state.isAir() && state.getBlock().defaultDestroyTime() >= 0) {
                            if (state.getFluidState().isEmpty() && !state.canBeReplaced()) {
                                blasted.add(state);
                            }
                            canvas.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    } else if (d < edge * 1.45 && !state.isAir() && state.getFluidState().isEmpty()) {
                        rim.add(new double[] {x, y, z, (d - edge) / (edge * 0.45)});
                    }
                }
            }
        }
        for (double[] cell : rim) {
            int x = (int) cell[0];
            int y = (int) cell[1];
            int z = (int) cell[2];
            double outer = cell[3];
            BlockState state = canvas.get(x, y, z);
            boolean exposed = false;
            for (Direction side : Direction.values()) {
                if (canvas.free(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ())) {
                    exposed = true;
                    break;
                }
            }
            if (this.scorch && exposed && this.random.nextDouble() > outer * 1.1) {
                canvas.set(x, y, z, this.scorched(state, outer).defaultBlockState());
            } else if (this.cracks && this.random.nextDouble() < 0.6 * (1 - outer)) {
                BlockState aged = WeatheringTool.agedVariant(state, this.random);
                if (aged != null) {
                    canvas.set(x, y, z, aged);
                }
            }
        }

        // 2. Fire and smoke on the scorched ring
        int ring = (int) Math.ceil(r * stretch * 2);
        for (int dx = -ring; dx <= ring; dx++) {
            for (int dz = -ring; dz <= ring; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / (r * stretch);
                if (d < 0.6 || d > 2) {
                    continue;
                }
                int ground = this.groundBelow(cx + dx, cy + r, cz + dz, r * 3);
                if (ground == Integer.MIN_VALUE) {
                    continue;
                }
                if (this.random.nextDouble() < 0.18 * (2 - d)) {
                    canvas.setIfFree(cx + dx, ground + 1, cz + dz, Blocks.FIRE.defaultBlockState());
                }
            }
        }

        // 3. Debris
        int pieces = (int) Math.min(4000, blasted.size() * this.debris * 0.35);
        for (int i = 0; i < pieces && !blasted.isEmpty(); i++) {
            BlockState source = blasted.get(this.random.nextInt(blasted.size()));
            BlockState piece = this.debrisBlock(source);
            if (this.aftermath) {
                double angle = this.random.nextDouble() * Math.PI * 2;
                double dist = r * (0.9 + Math.pow(this.random.nextDouble(), 1.6) * this.debrisRange * 1.8);
                int x = cx + (int) Math.round(Math.cos(angle) * dist);
                int z = cz + (int) Math.round(Math.sin(angle) * dist);
                int ground = this.groundBelow(x, cy + r * 2, z, r * 5);
                if (ground != Integer.MIN_VALUE) {
                    canvas.setIfFree(x, ground + 1, z, piece);
                }
                continue;
            }
            // Flying outwards and upwards in a cone, frozen mid air
            double angle = this.random.nextDouble() * Math.PI * 2;
            double up = this.type == MUSHROOM ? 0.4 + this.random.nextDouble() * 0.6 : 0.15 + this.random.nextDouble() * 0.85;
            double dist = r * (0.8 + Math.pow(this.random.nextDouble(), 0.8) * this.debrisRange * 1.6);
            double horizontal = Math.sqrt(1 - up * up);
            int x = cx + (int) Math.round(Math.cos(angle) * horizontal * dist);
            int y = cy + (int) Math.round(up * dist * 0.9);
            int z = cz + (int) Math.round(Math.sin(angle) * horizontal * dist);
            canvas.setIfFree(x, y, z, piece);
            if (this.random.nextDouble() < 0.12) {
                // A bigger chunk of a few blocks
                for (Direction d : Direction.values()) {
                    if (this.random.nextDouble() < 0.4) {
                        canvas.setIfFree(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ(), source.getBlock().defaultBlockState());
                    }
                }
            }
            if (this.random.nextDouble() < 0.3) {
                // A smoke trail behind it, pointing back to the centre
                for (int k = 1; k <= 3; k++) {
                    int tx = x - (int) Math.round(Math.cos(angle) * horizontal * k);
                    int ty = y - (int) Math.round(up * k);
                    int tz = z - (int) Math.round(Math.sin(angle) * horizontal * k);
                    canvas.setIfFree(tx, ty, tz, (k == 1 ? Blocks.GRAY_STAINED_GLASS_PANE : Blocks.LIGHT_GRAY_STAINED_GLASS_PANE).defaultBlockState());
                }
            }
        }

        // 4. Fireball or what is left of it
        if (this.fireball) {
            if (this.aftermath) {
                for (int i = 0; i < 3 + r / 3; i++) {
                    double angle = this.random.nextDouble() * Math.PI * 2;
                    double dist = this.random.nextDouble() * r;
                    int x = cx + (int) Math.round(Math.cos(angle) * dist);
                    int z = cz + (int) Math.round(Math.sin(angle) * dist);
                    int ground = this.groundBelow(x, cy + r, z, r * 3);
                    this.smokeColumn(x, (ground == Integer.MIN_VALUE ? cy : ground) + 1, z, r * 2);
                }
            } else if (this.type == MUSHROOM) {
                this.mushroom(cx, cy, cz, r);
            } else {
                this.ball(cx + 0.5, cy + r * 0.35, cz + 0.5, r * 0.95, 1.0);
            }
        }

        // 5. Meteor: the glowing rock in the crater and its trail through the sky
        if (this.type == METEOR) {
            int bottom = this.groundBelow(cx + (int) shiftX, cy, cz + (int) shiftZ, r * 3);
            int my = (bottom == Integer.MIN_VALUE ? cy - (int) (r * depth) : bottom) + 1;
            this.meteorRock(cx + (int) shiftX, my, cz + (int) shiftZ, Math.max(1.5, r * 0.28));
            if (!this.aftermath) {
                double tx = Math.sin(yaw);
                double tz = -Math.cos(yaw);
                double length = r * 5;
                for (double k = r * 0.6; k < length; k += 0.5) {
                    double t = k / length;
                    double width = 1 + t * r * 0.35;
                    double px = cx + tx * k * 0.8;
                    double py = cy + k * 0.75;
                    double pz = cz + tz * k * 0.8;
                    int w = (int) Math.ceil(width);
                    for (int ox = -w; ox <= w; ox++) {
                        for (int oy = -w; oy <= w; oy++) {
                            for (int oz = -w; oz <= w; oz++) {
                                double dd = Math.sqrt(ox * ox + oy * oy + oz * oz) / width;
                                if (dd > 1 || this.random.nextDouble() > (1 - dd) * (1 - t) * 0.5) {
                                    continue;
                                }
                                Block block = t < 0.2 ? (dd < 0.5 ? Blocks.YELLOW_STAINED_GLASS : Blocks.ORANGE_STAINED_GLASS)
                                    : t < 0.45 ? (dd < 0.4 ? Blocks.ORANGE_STAINED_GLASS : Blocks.RED_STAINED_GLASS_PANE)
                                    : (this.random.nextBoolean() ? Blocks.GRAY_STAINED_GLASS_PANE : Blocks.LIGHT_GRAY_STAINED_GLASS_PANE);
                                canvas.setIfFree((int) Math.floor(px) + ox, (int) Math.floor(py) + oy, (int) Math.floor(pz) + oz, block.defaultBlockState());
                            }
                        }
                    }
                }
            }
        }
        this.canvas = null;
    }

    private Block scorched(BlockState state, double outer) {
        if (this.type == MAGIC) {
            Fx.Colour c = Fx.colour(this.colour, this.random.nextInt(8));
            return outer < 0.3 && this.random.nextDouble() < 0.5 ? Blocks.CRYING_OBSIDIAN : this.random.nextDouble() < 0.3 ? c.core() : Blocks.OBSIDIAN;
        }
        if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) {
            return outer < 0.4 ? Blocks.TINTED_GLASS : Blocks.GLASS;
        }
        double roll = this.random.nextDouble();
        if (outer < 0.25 && roll < 0.35) {
            return Blocks.MAGMA_BLOCK;
        }
        return roll < 0.35 ? Blocks.BLACKSTONE : roll < 0.6 ? Blocks.COAL_BLOCK : roll < 0.8 ? Blocks.SMOOTH_BASALT : Blocks.BLACK_CONCRETE_POWDER;
    }

    private BlockState debrisBlock(BlockState source) {
        ShapeSmoothing.Variants variants = ShapeSmoothing.variantsFor(source);
        double roll = this.random.nextDouble();
        if (variants != null && variants.slab() != null && roll < 0.3) {
            return variants.slab().defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, this.random.nextBoolean() ? SlabType.BOTTOM : SlabType.TOP);
        }
        if (variants != null && variants.stairs() != null && roll < 0.5) {
            return variants.stairs().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(this.random.nextInt(4)));
        }
        BlockState aged = WeatheringTool.agedVariant(source.getBlock().defaultBlockState(), this.random);
        if (aged != null && roll < 0.75) {
            return aged;
        }
        if (source.is(Blocks.GRASS_BLOCK)) {
            return Blocks.DIRT.defaultBlockState();
        }
        return source.getBlock().defaultBlockState();
    }

    /** A billowing fireball: white and yellow core, orange, red, then dark smoke on the outside. */
    private void ball(double cx, double cy, double cz, double r, double density) {
        int reach = (int) Math.ceil(r * 1.3);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    int x = (int) Math.floor(cx) + dx;
                    int y = (int) Math.floor(cy) + dy;
                    int z = (int) Math.floor(cz) + dz;
                    double billow = 1 + 0.35 * Fx.fbm(x / (r * 0.35 + 1), y / (r * 0.35 + 1), z / (r * 0.35 + 1), this.seed + 3, 3);
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz) / (r * billow);
                    if (d > 1) {
                        continue;
                    }
                    double p;
                    Block block;
                    if (this.type == MAGIC) {
                        Fx.Colour c = Fx.colour(this.colour, (int) (d * 6));
                        if (d < 0.3) {
                            block = this.random.nextDouble() < 0.25 ? c.glow() : c.light();
                            p = 0.7;
                        } else if (d < 0.7) {
                            block = c.glass();
                            p = 0.45;
                        } else {
                            block = c.pane();
                            p = 0.35;
                        }
                    } else if (d < 0.25) {
                        block = this.random.nextDouble() < 0.3 ? Blocks.SHROOMLIGHT : this.random.nextBoolean() ? Blocks.WHITE_STAINED_GLASS : Blocks.YELLOW_STAINED_GLASS;
                        p = 0.75;
                    } else if (d < 0.5) {
                        block = this.random.nextDouble() < 0.7 ? Blocks.ORANGE_STAINED_GLASS : Blocks.YELLOW_STAINED_GLASS;
                        p = 0.55;
                    } else if (d < 0.75) {
                        block = this.random.nextDouble() < 0.6 ? Blocks.RED_STAINED_GLASS : Blocks.ORANGE_STAINED_GLASS;
                        p = 0.45;
                    } else {
                        double roll = this.random.nextDouble();
                        block = roll < 0.3 ? Blocks.GRAY_STAINED_GLASS : roll < 0.55 ? Blocks.BLACK_STAINED_GLASS_PANE : Blocks.GRAY_STAINED_GLASS_PANE;
                        p = 0.4;
                    }
                    if (this.random.nextDouble() < p * density) {
                        this.canvas.setIfFree(x, y, z, block.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Mushroom cloud: a ring of dust on the ground, a rising stem and a wide, rolling cap. */
    private void mushroom(int cx, int cy, int cz, int r) {
        int stemHeight = r * 3;
        for (int k = 0; k < stemHeight; k++) {
            double t = k / (double) stemHeight;
            double width = r * (0.35 - t * 0.12) + 0.8;
            this.ball(cx + 0.5, cy + k, cz + 0.5, width, t < 0.2 ? 0.8 : 0.35);
        }
        double capY = cy + stemHeight + r * 0.4;
        // Cap: flattened, with a rolling rim
        this.ball(cx + 0.5, capY, cz + 0.5, r * 1.1, 0.9);
        int rimSteps = 14;
        for (int i = 0; i < rimSteps; i++) {
            double angle = Math.PI * 2 * i / rimSteps;
            this.ball(cx + 0.5 + Math.cos(angle) * r * 1.25, capY - r * 0.2, cz + 0.5 + Math.sin(angle) * r * 1.25, r * 0.55, 0.7);
        }
        // Dust ring on the ground
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2 * i / 24;
            this.smokeColumn(cx + (int) Math.round(Math.cos(angle) * r * 1.8), cy, cz + (int) Math.round(Math.sin(angle) * r * 1.8), 3);
        }
    }

    private void smokeColumn(int x, int y, int z, int length) {
        for (int k = 0; k < length; k++) {
            double width = 0.5 + k * 0.1;
            int w = (int) Math.ceil(width);
            for (int dx = -w; dx <= w; dx++) {
                for (int dz = -w; dz <= w; dz++) {
                    if (dx * dx + dz * dz > width * width + 0.5 || this.random.nextDouble() > 0.45 * (1 - k / (double) length)) {
                        continue;
                    }
                    Block block = this.random.nextDouble() < 0.3 ? Blocks.GRAY_STAINED_GLASS : this.random.nextBoolean()
                        ? Blocks.GRAY_STAINED_GLASS_PANE : Blocks.LIGHT_GRAY_STAINED_GLASS_PANE;
                    this.canvas.setIfFree(x + dx, y + k, z + dz, block.defaultBlockState());
                }
            }
        }
    }

    private void meteorRock(int cx, int cy, int cz, double r) {
        int reach = (int) Math.ceil(r) + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz) / (r * (1 + 0.25 * Fx.noise(dx * 0.7, dy * 0.7, dz * 0.7, this.seed + 8)));
                    if (d > 1) {
                        continue;
                    }
                    Block block = d < 0.45 ? (this.random.nextDouble() < 0.5 ? Blocks.MAGMA_BLOCK : Blocks.SHROOMLIGHT)
                        : d < 0.8 ? (this.random.nextDouble() < 0.6 ? Blocks.BLACKSTONE : Blocks.MAGMA_BLOCK)
                        : (this.random.nextDouble() < 0.5 ? Blocks.OBSIDIAN : Blocks.BLACKSTONE);
                    this.canvas.set(cx + dx, cy + dy, cz + dz, block.defaultBlockState());
                }
            }
        }
    }

    private int groundBelow(int x, int startY, int z, int depth) {
        for (int y = startY; y > startY - depth; y--) {
            if (this.canvas.solid(x, y, z) && this.canvas.free(x, y + 1, z)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

}
