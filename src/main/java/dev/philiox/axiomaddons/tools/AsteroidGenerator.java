package dev.philiox.axiomaddons.tools;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Asteroid fields: lumpy rocks with craters in a cloud or a flat belt, rocky, icy, metallic with ore veins,
 * molten with glowing cracks, crystal or mixed. Optional planetoid in the middle, space dust and burning
 * meteor trails.
 */
public final class AsteroidGenerator {

    public static final String[] TYPE_KEYS = {"rocky", "icy", "metallic", "molten", "crystal", "mixed"};
    public static final int ROCKY = 0;
    public static final int ICY = 1;
    public static final int METALLIC = 2;
    public static final int MOLTEN = 3;
    public static final int CRYSTAL = 4;
    public static final int MIXED = 5;

    public int type = MIXED;
    public int count = 25;
    public int minSize = 2;
    public int maxSize = 9;
    public int spread = 50;
    public float flatness = 0.4f;
    public int craters = 4;
    public boolean planetoid = false;
    public int planetoidSize = 18;
    public int dust = 60;
    public int trails = 3;
    public long seed = 1;

    private LiveEditTool.Canvas canvas;
    private Random random;

    private record Rock(double x, double y, double z, double r, int type) {
    }

    public void generate(LiveEditTool.Canvas canvas, int cx, int cy, int cz) {
        this.canvas = canvas;
        this.random = new Random(this.seed * 5309L + this.type);
        List<Rock> rocks = new ArrayList<>();
        if (this.planetoid) {
            Rock p = new Rock(cx + 0.5, cy + 0.5, cz + 0.5, this.planetoidSize, this.pickType());
            rocks.add(p);
            this.asteroid(p);
        }
        int lo = Math.max(1, Math.min(this.minSize, this.maxSize));
        int hi = Math.max(lo, this.maxSize);
        for (int i = 0, tries = 0; i < this.count && tries < this.count * 20; tries++) {
            // Mostly small rocks, a few big ones
            double size = lo + (hi - lo) * Math.pow(this.random.nextDouble(), 2.2);
            double a = this.random.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(this.random.nextDouble()) * this.spread;
            if (this.planetoid) {
                d = this.planetoidSize + 4 + size + this.random.nextDouble() * this.spread;
            }
            double y = (this.random.nextDouble() * 2 - 1) * this.spread * (1 - this.flatness) * 0.6;
            Rock rock = new Rock(cx + Math.cos(a) * d, cy + y, cz + Math.sin(a) * d, size, this.pickType());
            boolean free = true;
            for (Rock other : rocks) {
                double dx = other.x - rock.x;
                double dy = other.y - rock.y;
                double dz = other.z - rock.z;
                if (Math.sqrt(dx * dx + dy * dy + dz * dz) < other.r + rock.r + 2) {
                    free = false;
                    break;
                }
            }
            if (!free) {
                continue;
            }
            rocks.add(rock);
            this.asteroid(rock);
            i++;
        }
        for (int i = 0; i < this.dust; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(this.random.nextDouble()) * this.spread * 1.1;
            int x = (int) Math.floor(cx + Math.cos(a) * d);
            int z = (int) Math.floor(cz + Math.sin(a) * d);
            int y = (int) Math.floor(cy + (this.random.nextDouble() * 2 - 1) * this.spread * (1 - this.flatness) * 0.6);
            Block block = switch (this.random.nextInt(5)) {
                case 0 -> Blocks.GRAY_STAINED_GLASS_PANE;
                case 1 -> Blocks.COBBLESTONE_WALL;
                case 2 -> Blocks.STONE_BUTTON;
                case 3 -> Blocks.TUFF;
                default -> Blocks.LIGHT_GRAY_STAINED_GLASS_PANE;
            };
            this.canvas.setIfFree(x, y, z, block.defaultBlockState());
        }
        for (int i = 0; i < this.trails && !rocks.isEmpty(); i++) {
            this.trail(rocks.get(this.random.nextInt(rocks.size())));
        }
    }

    private int pickType() {
        return this.type == MIXED ? this.random.nextInt(MIXED) : this.type;
    }

    private void asteroid(Rock rock) {
        long s = this.seed + (long) (rock.x * 31 + rock.z * 17 + rock.y);
        double r = rock.r;
        // Craters: points on the surface
        int craterCount = r < 3 ? 0 : Math.min(this.craters, (int) (r * 0.8));
        double[][] craterPos = new double[craterCount][4];
        for (int i = 0; i < craterCount; i++) {
            double u = this.random.nextDouble() * 2 - 1;
            double t = this.random.nextDouble() * Math.PI * 2;
            double w = Math.sqrt(1 - u * u);
            double cr = r * (0.2 + this.random.nextDouble() * 0.25);
            craterPos[i] = new double[] {rock.x + w * Math.cos(t) * r, rock.y + u * r, rock.z + w * Math.sin(t) * r, cr};
        }
        int reach = (int) Math.ceil(r * 1.4);
        // Random squash so not every rock is a ball
        double sx = 0.8 + this.random.nextDouble() * 0.5;
        double sy = 0.7 + this.random.nextDouble() * 0.4;
        double sz = 0.8 + this.random.nextDouble() * 0.5;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double px = rock.x + dx;
                    double py = rock.y + dy;
                    double pz = rock.z + dz;
                    double nx = dx / sx;
                    double ny = dy / sy;
                    double nz = dz / sz;
                    double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
                    if (len > r * 1.4) {
                        continue;
                    }
                    double surface = r * (1 + 0.28 * Fx.fbm(nx / Math.max(1, len) * 1.6 + s % 97, ny / Math.max(1, len) * 1.6, nz / Math.max(1, len) * 1.6, s, 3));
                    if (len > surface) {
                        continue;
                    }
                    boolean carved = false;
                    for (double[] c : craterPos) {
                        double cdx = px - c[0];
                        double cdy = py - c[1];
                        double cdz = pz - c[2];
                        if (cdx * cdx + cdy * cdy + cdz * cdz < c[3] * c[3]) {
                            carved = true;
                            break;
                        }
                    }
                    if (carved) {
                        continue;
                    }
                    int x = (int) Math.floor(px);
                    int y = (int) Math.floor(py);
                    int z = (int) Math.floor(pz);
                    double depth = surface - len;
                    this.canvas.set(x, y, z, this.material(rock.type, x, y, z, depth, len / surface, s).defaultBlockState());
                }
            }
        }
    }

    private Block material(int type, int x, int y, int z, double depth, double rel, long s) {
        double r = Fx.rand(x, y, z, s);
        double vein = Fx.noise(x * 0.3, y * 0.3, z * 0.3, s + 5);
        return switch (type) {
            case ICY -> depth < 1.2 ? (r < 0.5 ? Blocks.SNOW_BLOCK : Blocks.PACKED_ICE)
                : r < 0.2 ? Blocks.BLUE_ICE : r < 0.3 ? Blocks.STONE : Blocks.PACKED_ICE;
            case METALLIC -> vein > 0.45 ? (r < 0.5 ? Blocks.RAW_IRON_BLOCK : Blocks.IRON_ORE)
                : vein < -0.5 ? (r < 0.3 ? Blocks.RAW_GOLD_BLOCK : Blocks.DEEPSLATE_GOLD_ORE)
                : r < 0.05 ? Blocks.DEEPSLATE_DIAMOND_ORE : r < 0.5 ? Blocks.DEEPSLATE : Blocks.COBBLED_DEEPSLATE;
            case MOLTEN -> rel < 0.45 ? (r < 0.5 ? Blocks.MAGMA_BLOCK : Blocks.SHROOMLIGHT)
                : Math.abs(vein) < 0.08 ? Blocks.MAGMA_BLOCK
                : depth < 1.2 ? (r < 0.5 ? Blocks.BLACKSTONE : Blocks.BASALT) : Blocks.BLACKSTONE;
            case CRYSTAL -> depth < 1.2 ? (r < 0.6 ? Blocks.SMOOTH_BASALT : Blocks.CALCITE)
                : rel < 0.55 ? (r < 0.3 ? Blocks.BUDDING_AMETHYST : Blocks.AMETHYST_BLOCK) : Blocks.CALCITE;
            default -> depth < 1.2 ? (r < 0.3 ? Blocks.TUFF : r < 0.55 ? Blocks.COBBLESTONE : r < 0.75 ? Blocks.ANDESITE : Blocks.STONE)
                : vein > 0.55 ? Blocks.COAL_ORE : vein < -0.6 ? Blocks.COPPER_ORE : r < 0.4 ? Blocks.STONE : Blocks.ANDESITE;
        };
    }

    private void trail(Rock rock) {
        double a = this.random.nextDouble() * Math.PI * 2;
        double tilt = 0.3 + this.random.nextDouble() * 0.4;
        double length = rock.r * 4 + 10;
        double dx = Math.cos(a) * Math.cos(tilt);
        double dy = Math.sin(tilt);
        double dz = Math.sin(a) * Math.cos(tilt);
        for (double l = rock.r; l < length; l += 0.5) {
            double t = (l - rock.r) / (length - rock.r);
            double width = rock.r * (1 - t) * 0.7;
            int wi = (int) Math.ceil(width);
            double px = rock.x + dx * l;
            double py = rock.y + dy * l;
            double pz = rock.z + dz * l;
            for (int ox = -wi; ox <= wi; ox++) {
                for (int oy = -wi; oy <= wi; oy++) {
                    for (int oz = -wi; oz <= wi; oz++) {
                        if (ox * ox + oy * oy + oz * oz > width * width || this.random.nextDouble() > 0.25 * (1 - t) + 0.03) {
                            continue;
                        }
                        Block block = t < 0.25 ? Blocks.YELLOW_STAINED_GLASS : t < 0.5 ? Blocks.ORANGE_STAINED_GLASS
                            : t < 0.75 ? Blocks.RED_STAINED_GLASS_PANE : Blocks.GRAY_STAINED_GLASS_PANE;
                        this.canvas.setIfFree((int) Math.floor(px) + ox, (int) Math.floor(py) + oy, (int) Math.floor(pz) + oz, block.defaultBlockState());
                    }
                }
            }
        }
    }
}
