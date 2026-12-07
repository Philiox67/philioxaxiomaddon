package dev.philiox.axiomaddons.tools;

import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.Random;

/**
 * Coral reefs and underwater decoration inside a selection: coral mounds and spires on the sea floor, corals and
 * fans on and around them, sea pickles, seagrass meadows, kelp forests, sand and gravel patches and bubble columns.
 * Only water is replaced, so the land and anything above the surface stays as it is.
 */
public final class CoralReefGenerator {

    public static final String[] STYLE_KEYS = {"tropical", "dead", "kelp_forest", "seagrass", "deep", "mixed"};
    public static final int TROPICAL = 0;
    public static final int DEAD = 1;
    public static final int KELP_FOREST = 2;
    public static final int SEAGRASS = 3;
    public static final int DEEP = 4;
    public static final int MIXED = 5;

    public interface Area {
        boolean contains(int x, int y, int z);
    }

    public int style = TROPICAL;
    /** How much of the floor the coral mounds cover, 0..1. */
    public float reef = 0.5f;
    public int reefHeight = 6;
    public float plants = 0.6f;
    public float kelp = 0.3f;
    public int kelpHeight = 12;
    public float pickles = 0.3f;
    public float floor = 0.4f;
    public int bubbles = 0;
    public long seed = 1;

    // Coral families: block, coral, fan, wall fan, and the dead versions
    private static final Block[][] ALIVE = {
        {Blocks.TUBE_CORAL_BLOCK, Blocks.TUBE_CORAL, Blocks.TUBE_CORAL_FAN, Blocks.TUBE_CORAL_WALL_FAN},
        {Blocks.BRAIN_CORAL_BLOCK, Blocks.BRAIN_CORAL, Blocks.BRAIN_CORAL_FAN, Blocks.BRAIN_CORAL_WALL_FAN},
        {Blocks.BUBBLE_CORAL_BLOCK, Blocks.BUBBLE_CORAL, Blocks.BUBBLE_CORAL_FAN, Blocks.BUBBLE_CORAL_WALL_FAN},
        {Blocks.FIRE_CORAL_BLOCK, Blocks.FIRE_CORAL, Blocks.FIRE_CORAL_FAN, Blocks.FIRE_CORAL_WALL_FAN},
        {Blocks.HORN_CORAL_BLOCK, Blocks.HORN_CORAL, Blocks.HORN_CORAL_FAN, Blocks.HORN_CORAL_WALL_FAN},
    };
    private static final Block[][] DEAD_CORAL = {
        {Blocks.DEAD_TUBE_CORAL_BLOCK, Blocks.DEAD_TUBE_CORAL, Blocks.DEAD_TUBE_CORAL_FAN, Blocks.DEAD_TUBE_CORAL_WALL_FAN},
        {Blocks.DEAD_BRAIN_CORAL_BLOCK, Blocks.DEAD_BRAIN_CORAL, Blocks.DEAD_BRAIN_CORAL_FAN, Blocks.DEAD_BRAIN_CORAL_WALL_FAN},
        {Blocks.DEAD_BUBBLE_CORAL_BLOCK, Blocks.DEAD_BUBBLE_CORAL, Blocks.DEAD_BUBBLE_CORAL_FAN, Blocks.DEAD_BUBBLE_CORAL_WALL_FAN},
        {Blocks.DEAD_FIRE_CORAL_BLOCK, Blocks.DEAD_FIRE_CORAL, Blocks.DEAD_FIRE_CORAL_FAN, Blocks.DEAD_FIRE_CORAL_WALL_FAN},
        {Blocks.DEAD_HORN_CORAL_BLOCK, Blocks.DEAD_HORN_CORAL, Blocks.DEAD_HORN_CORAL_FAN, Blocks.DEAD_HORN_CORAL_WALL_FAN},
    };
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    private LiveEditTool.Canvas canvas;
    private Area area;
    private Random random;

    public void generate(LiveEditTool.Canvas canvas, Area area, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.canvas = canvas;
        this.area = area;
        this.random = new Random(this.seed * 31337L + this.style);
        int sizeX = maxX - minX + 1;
        int sizeZ = maxZ - minZ + 1;
        // Sea floor (top solid block under water) per column, -inf where there is none
        int[] floorY = new int[sizeX * sizeZ];
        int[] surfaceY = new int[sizeX * sizeZ];
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int index = (x - minX) * sizeZ + (z - minZ);
                floorY[index] = Integer.MIN_VALUE;
                int top = Integer.MIN_VALUE;
                for (int y = maxY; y >= minY; y--) {
                    BlockState state = canvas.get(x, y, z);
                    if (this.wet(state)) {
                        if (top == Integer.MIN_VALUE) {
                            top = y;
                        }
                        continue;
                    }
                    if (top != Integer.MIN_VALUE && canvas.solid(x, y, z)) {
                        floorY[index] = y;
                        surfaceY[index] = top;
                        break;
                    }
                    top = Integer.MIN_VALUE;
                }
            }
        }

        double reefAmount = this.reefAmount();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int index = (x - minX) * sizeZ + (z - minZ);
                int fy = floorY[index];
                if (fy == Integer.MIN_VALUE || !area.contains(x, fy, z)) {
                    continue;
                }
                int depth = surfaceY[index] - fy;
                this.floorPatch(x, fy, z);
                // Coral mounds from a noise field, with now and then a thin spire
                double n = Fx.fbm(x * 0.07, 0, z * 0.07, this.seed + 3, 4) * 0.5 + 0.5;
                double mound = (n - (1 - reefAmount)) / Math.max(0.05, reefAmount);
                int height = mound > 0 ? (int) Math.round(Math.pow(mound, 0.8) * this.reefHeight + Fx.noise(x * 0.4, 0, z * 0.4, this.seed + 4)) : 0;
                if (mound > 0.2 && Fx.rand(x, 0, z, this.seed + 5) < 0.02 * reefAmount) {
                    height += 2 + this.random.nextInt(Math.max(1, this.reefHeight));
                }
                height = Math.min(height, depth - 2);
                for (int k = 1; k <= height; k++) {
                    // Hollows and arches: carve some cells out of the middle of tall mounds
                    if (k > 1 && k < height && Fx.noise(x * 0.25, (fy + k) * 0.25, z * 0.25, this.seed + 6) > 0.45) {
                        continue;
                    }
                    this.setWet(x, fy + k, z, this.coralBlock(x, fy + k, z).defaultBlockState());
                }
            }
        }

        // Decoration on top of everything: the floor is scanned again because the mounds raised it
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int index = (x - minX) * sizeZ + (z - minZ);
                if (floorY[index] == Integer.MIN_VALUE) {
                    continue;
                }
                int surface = surfaceY[index];
                for (int y = floorY[index]; y < surface; y++) {
                    if (!canvas.solid(x, y, z) || !this.wet(canvas.get(x, y + 1, z)) || !area.contains(x, y + 1, z)) {
                        continue;
                    }
                    this.decorateTop(x, y, z, surface);
                }
                // Wall fans on the sides of coral blocks
                for (int y = floorY[index] + 1; y < surface; y++) {
                    BlockState state = canvas.get(x, y, z);
                    if (!this.isCoralBlock(state)) {
                        continue;
                    }
                    for (Direction side : SIDES) {
                        int nx = x + side.getStepX();
                        int nz = z + side.getStepZ();
                        if (this.random.nextDouble() < 0.25 * this.plants && this.wet(canvas.get(nx, y, nz)) && area.contains(nx, y, nz)) {
                            Block fan = this.family(state.getBlock())[3];
                            this.setWet(nx, y, nz, fan.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, side));
                        }
                    }
                }
            }
        }

        this.bubbleColumns(minX, minZ, sizeX, sizeZ, floorY, surfaceY);
    }

    private double reefAmount() {
        return switch (this.style) {
            case KELP_FOREST, SEAGRASS -> this.reef * 0.25;
            default -> this.reef;
        };
    }

    private boolean dead(int x, int z) {
        if (this.style == DEAD) {
            return true;
        }
        if (this.style == MIXED || this.style == DEEP) {
            return Fx.noise(x * 0.03, 0, z * 0.03, this.seed + 9) > 0.25;
        }
        return false;
    }

    private Block[] family(Block block) {
        for (Block[] f : ALIVE) {
            if (f[0] == block) {
                return f;
            }
        }
        for (Block[] f : DEAD_CORAL) {
            if (f[0] == block) {
                return f;
            }
        }
        return ALIVE[0];
    }

    private boolean isCoralBlock(BlockState state) {
        for (int i = 0; i < ALIVE.length; i++) {
            if (state.is(ALIVE[i][0]) || state.is(DEAD_CORAL[i][0])) {
                return true;
            }
        }
        return false;
    }

    /** Coral colour in patches, so a reef has blue, pink, purple, red and yellow areas. */
    private Block coralBlock(int x, int y, int z) {
        if (this.style == DEEP && Fx.noise(x * 0.1, y * 0.1, z * 0.1, this.seed + 12) > -0.1) {
            double r = Fx.rand(x, y, z, this.seed + 13);
            return r < 0.04 ? Blocks.SEA_LANTERN : r < 0.5 ? Blocks.DARK_PRISMARINE : Blocks.PRISMARINE;
        }
        double n = Fx.noise(x * 0.09, y * 0.05, z * 0.09, this.seed + 10) * 0.5 + 0.5;
        int index = Math.clamp((int) (n * ALIVE.length + Fx.rand(x, y, z, this.seed + 11) * 0.6 - 0.3), 0, ALIVE.length - 1);
        return (this.dead(x, z) ? DEAD_CORAL : ALIVE)[index][0];
    }

    private void floorPatch(int x, int y, int z) {
        if (this.floor <= 0) {
            return;
        }
        double n = Fx.fbm(x * 0.1, 0, z * 0.1, this.seed + 20, 3);
        if (Math.abs(n) > this.floor * 0.6) {
            return;
        }
        double r = Fx.noise(x * 0.05, 0, z * 0.05, this.seed + 21);
        Block block = r < -0.3 ? Blocks.GRAVEL : r > 0.55 ? Blocks.CLAY : this.style == DEEP && r > 0.1 ? Blocks.MUD : Blocks.SAND;
        this.canvas.set(x, y, z, block.defaultBlockState());
    }

    private void decorateTop(int x, int y, int z, int surface) {
        BlockState ground = this.canvas.get(x, y, z);
        double r = this.random.nextDouble();
        int room = surface - y;
        if (this.isCoralBlock(ground) || ground.is(Blocks.PRISMARINE) || ground.is(Blocks.DARK_PRISMARINE)) {
            if (r < this.pickles * 0.25) {
                this.pickle(x, y + 1, z);
            } else if (r < this.plants * 0.75) {
                Block[] f = this.isCoralBlock(ground) ? this.family(ground.getBlock()) : (this.dead(x, z) ? DEAD_CORAL : ALIVE)[this.random.nextInt(ALIVE.length)];
                this.setWet(x, y + 1, z, (this.random.nextBoolean() ? f[1] : f[2]).defaultBlockState());
            }
            return;
        }
        // Sand, gravel and the rest of the sea floor
        double kelpChance = this.style == KELP_FOREST ? 0.25 + this.kelp * 0.5 : this.kelp * 0.12;
        double grassChance = this.style == SEAGRASS ? 0.4 + this.plants * 0.55 : this.plants * 0.35;
        if (r < kelpChance && room > 3) {
            this.kelp(x, y + 1, z, room);
        } else if (r < kelpChance + grassChance) {
            if (room > 3 && this.random.nextDouble() < 0.3) {
                this.setWet(x, y + 1, z, Blocks.TALL_SEAGRASS.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
                this.setWet(x, y + 2, z, Blocks.TALL_SEAGRASS.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
            } else {
                this.setWet(x, y + 1, z, Blocks.SEAGRASS.defaultBlockState());
            }
        } else if (r < kelpChance + grassChance + this.pickles * 0.05) {
            this.pickle(x, y + 1, z);
        } else if (this.style != SEAGRASS && this.style != KELP_FOREST && r < kelpChance + grassChance + this.pickles * 0.05 + this.plants * 0.06) {
            Block[] f = (this.dead(x, z) ? DEAD_CORAL : ALIVE)[this.random.nextInt(ALIVE.length)];
            this.setWet(x, y + 1, z, (this.random.nextBoolean() ? f[1] : f[2]).defaultBlockState());
        }
    }

    private void pickle(int x, int y, int z) {
        int count = 1 + this.random.nextInt(4);
        this.setWet(x, y, z, Blocks.SEA_PICKLE.defaultBlockState().setValue(BlockStateProperties.PICKLES, count)
            .setValue(BlockStateProperties.WATERLOGGED, true));
    }

    private void kelp(int x, int y, int z, int room) {
        int max = Math.max(2, Math.min(this.kelpHeight, room - 2));
        int length = Math.max(2, (int) (max * (0.5 + this.random.nextDouble() * 0.5)));
        for (int k = 0; k < length - 1; k++) {
            if (!this.wet(this.canvas.get(x, y + k, z))) {
                return;
            }
            this.setWet(x, y + k, z, Blocks.KELP_PLANT.defaultBlockState());
        }
        this.setWet(x, y + length - 1, z, Blocks.KELP.defaultBlockState().setValue(BlockStateProperties.AGE_25, 25));
    }

    /** Soul sand on the floor sends a column of bubbles up to the surface. */
    private void bubbleColumns(int minX, int minZ, int sizeX, int sizeZ, int[] floorY, int[] surfaceY) {
        for (int i = 0; i < this.bubbles; i++) {
            int lx = this.random.nextInt(sizeX);
            int lz = this.random.nextInt(sizeZ);
            int index = lx * sizeZ + lz;
            if (floorY[index] == Integer.MIN_VALUE) {
                continue;
            }
            int x = minX + lx;
            int z = minZ + lz;
            int y = floorY[index];
            while (y < surfaceY[index] && this.canvas.solid(x, y + 1, z)) {
                y++;
            }
            if (!this.area.contains(x, y, z)) {
                continue;
            }
            this.canvas.set(x, y, z, Blocks.SOUL_SAND.defaultBlockState());
            BlockState bubble = Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, false);
            for (int k = y + 1; k <= surfaceY[index]; k++) {
                BlockState state = this.canvas.get(x, k, z);
                if (!this.wet(state)) {
                    break;
                }
                this.canvas.set(x, k, z, bubble);
            }
        }
    }

    /** Water, or a plant standing in water. */
    private boolean wet(BlockState state) {
        return !state.getFluidState().isEmpty() && state.getFluidState().getType().isSame(Fluids.WATER) && !state.is(Blocks.BUBBLE_COLUMN)
            && (state.is(Blocks.WATER) || state.canBeReplaced() || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT));
    }

    private void setWet(int x, int y, int z, BlockState state) {
        if (this.area.contains(x, y, z) && this.wet(this.canvas.get(x, y, z))) {
            this.canvas.set(x, y, z, state);
        }
    }
}
