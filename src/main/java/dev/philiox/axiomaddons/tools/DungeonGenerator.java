package dev.philiox.axiomaddons.tools;

import dev.philiox.axiomaddons.ShapeSmoothing;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.Half;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Dungeons inside a selection: rooms on one or more floors, joined by corridors and staircases. Rooms get a
 * purpose (library, prison, storage, crypt, flooded, trap, spawner, treasure) and the biggest room on the
 * lowest floor becomes the boss room. Six styles, an optional entrance stair up to the surface.
 */
public final class DungeonGenerator {

    public static final String[] STYLE_KEYS = {"stone", "deepslate", "nether", "prison", "temple", "mossy"};
    public static final int STONE = 0;
    public static final int DEEPSLATE = 1;
    public static final int NETHER = 2;
    public static final int PRISON = 3;
    public static final int TEMPLE = 4;
    public static final int MOSSY = 5;

    public interface Area {
        boolean contains(int x, int y, int z);
    }

    public int style = STONE;
    public int floors = 1;
    public int rooms = 10;
    public int minRoom = 5;
    public int maxRoom = 11;
    public int roomHeight = 4;
    public int corridorWidth = 1;
    public float decoration = 0.5f;
    public float lights = 0.5f;
    public boolean entrance = true;
    public long seed = 1;

    private LiveEditTool.Canvas canvas;
    private Area area;
    private Random random;
    private Palette palette;

    private record Palette(Block[] wall, Block floor, Block floor2, Block ceiling, Block pillar, Block light, Block accent, Block stairs) {
    }

    private record Room(int x0, int z0, int x1, int z1, int floor) {
        int cx() {
            return (this.x0 + this.x1) / 2;
        }

        int cz() {
            return (this.z0 + this.z1) / 2;
        }

        int area() {
            return (this.x1 - this.x0 + 1) * (this.z1 - this.z0 + 1);
        }
    }

    private Palette palette() {
        return switch (this.style) {
            case DEEPSLATE -> new Palette(new Block[] {Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES},
                Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS, Blocks.CHISELED_DEEPSLATE,
                Blocks.SOUL_LANTERN, Blocks.SCULK, Blocks.DEEPSLATE_BRICK_STAIRS);
            case NETHER -> new Palette(new Block[] {Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.RED_NETHER_BRICKS},
                Blocks.NETHER_BRICKS, Blocks.BLACKSTONE, Blocks.NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS,
                Blocks.SOUL_LANTERN, Blocks.MAGMA_BLOCK, Blocks.NETHER_BRICK_STAIRS);
            case PRISON -> new Palette(new Block[] {Blocks.POLISHED_ANDESITE, Blocks.ANDESITE, Blocks.STONE_BRICKS},
                Blocks.SMOOTH_STONE, Blocks.ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.IRON_BLOCK,
                Blocks.LANTERN, Blocks.IRON_BARS, Blocks.POLISHED_ANDESITE_STAIRS);
            case TEMPLE -> new Palette(new Block[] {Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE},
                Blocks.SMOOTH_SANDSTONE, Blocks.ORANGE_TERRACOTTA, Blocks.CUT_SANDSTONE, Blocks.CHISELED_SANDSTONE,
                Blocks.LANTERN, Blocks.GOLD_BLOCK, Blocks.SANDSTONE_STAIRS);
            case MOSSY -> new Palette(new Block[] {Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS},
                Blocks.COBBLESTONE, Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_STONE_BRICKS,
                Blocks.LANTERN, Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE_STAIRS);
            default -> new Palette(new Block[] {Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS},
                Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS,
                Blocks.LANTERN, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICK_STAIRS);
        };
    }

    public void generate(LiveEditTool.Canvas canvas, Area area, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.canvas = canvas;
        this.area = area;
        this.random = new Random(this.seed * 9973L + this.style);
        this.palette = this.palette();
        int storey = this.roomHeight + 2;
        int floorCount = Math.max(1, Math.min(this.floors, (maxY - minY + 1) / storey));
        if (maxX - minX < this.minRoom + 2 || maxZ - minZ < this.minRoom + 2 || maxY - minY + 1 < storey) {
            return;
        }
        int width = maxX - minX + 1;
        int length = maxZ - minZ + 1;
        List<List<Room>> all = new ArrayList<>();
        Room link = null;
        for (int f = 0; f < floorCount; f++) {
            // Floor 0 is the top floor, the next ones go down
            int floorY = maxY - storey + 1 - f * storey;
            List<Room> rooms = new ArrayList<>();
            if (link != null) {
                rooms.add(new Room(link.x0, link.z0, link.x1, link.z1, f));
            }
            int target = Math.max(2, this.rooms / floorCount + (f == 0 ? this.rooms % floorCount : 0));
            for (int tries = 0; rooms.size() < target && tries < target * 60; tries++) {
                int rw = this.minRoom + this.random.nextInt(Math.max(1, this.maxRoom - this.minRoom + 1));
                int rl = this.minRoom + this.random.nextInt(Math.max(1, this.maxRoom - this.minRoom + 1));
                if (rw > width - 2 || rl > length - 2) {
                    continue;
                }
                int x0 = minX + 1 + this.random.nextInt(width - rw - 1);
                int z0 = minZ + 1 + this.random.nextInt(length - rl - 1);
                Room room = new Room(x0, z0, x0 + rw - 1, z0 + rl - 1, f);
                boolean overlap = false;
                for (Room other : rooms) {
                    if (room.x0 <= other.x1 + 3 && room.x1 >= other.x0 - 3 && room.z0 <= other.z1 + 3 && room.z1 >= other.z0 - 3) {
                        overlap = true;
                        break;
                    }
                }
                if (!overlap) {
                    rooms.add(room);
                }
            }
            all.add(rooms);
            int[][] grid = new int[width][length]; // 0 rock, 1 room, 2 corridor
            for (Room room : rooms) {
                for (int x = room.x0; x <= room.x1; x++) {
                    for (int z = room.z0; z <= room.z1; z++) {
                        grid[x - minX][z - minZ] = 1;
                    }
                }
            }
            this.connect(rooms, grid, minX, minZ);
            this.build(grid, minX, minZ, floorY);
            // Stair room down to the next floor
            if (f + 1 < floorCount && rooms.size() > 1) {
                link = rooms.get(rooms.size() - 1);
            } else {
                link = null;
            }
            for (int i = 0; i < rooms.size(); i++) {
                Room room = rooms.get(i);
                boolean stairDown = link != null && room == link;
                boolean stairUp = f > 0 && i == 0;
                this.furnish(room, floorY, f == 0 && i == 0, stairDown, stairUp);
            }
            if (link != null) {
                this.stairs(link, floorY, floorY - storey);
            }
        }
        // Boss room: biggest room on the lowest floor
        List<Room> lowest = all.get(all.size() - 1);
        Room boss = null;
        for (int i = 0; i < lowest.size(); i++) {
            if ((all.size() == 1 || i > 0) && (boss == null || lowest.get(i).area() > boss.area())) {
                boss = lowest.get(i);
            }
        }
        if (boss != null) {
            this.bossRoom(boss, maxY - storey + 1 - (all.size() - 1) * storey);
        }
        if (this.entrance && !all.get(0).isEmpty()) {
            this.entrance(all.get(0).get(0), maxY - storey + 1);
        }
    }

    // Layout

    private void connect(List<Room> rooms, int[][] grid, int minX, int minZ) {
        if (rooms.size() < 2) {
            return;
        }
        // Prim's minimum spanning tree over the room centres, plus a few loops
        boolean[] in = new boolean[rooms.size()];
        in[0] = true;
        for (int added = 1; added < rooms.size(); added++) {
            int bestA = -1;
            int bestB = -1;
            double best = Double.MAX_VALUE;
            for (int a = 0; a < rooms.size(); a++) {
                if (!in[a]) {
                    continue;
                }
                for (int b = 0; b < rooms.size(); b++) {
                    if (in[b]) {
                        continue;
                    }
                    double d = Math.hypot(rooms.get(a).cx() - rooms.get(b).cx(), rooms.get(a).cz() - rooms.get(b).cz());
                    if (d < best) {
                        best = d;
                        bestA = a;
                        bestB = b;
                    }
                }
            }
            in[bestB] = true;
            this.corridor(rooms.get(bestA), rooms.get(bestB), grid, minX, minZ);
        }
        for (int i = 0; i < rooms.size() / 4; i++) {
            Room a = rooms.get(this.random.nextInt(rooms.size()));
            Room b = rooms.get(this.random.nextInt(rooms.size()));
            if (a != b) {
                this.corridor(a, b, grid, minX, minZ);
            }
        }
    }

    private void corridor(Room a, Room b, int[][] grid, int minX, int minZ) {
        int x = a.cx();
        int z = a.cz();
        boolean xFirst = this.random.nextBoolean();
        int half = (this.corridorWidth - 1) / 2;
        int extra = this.corridorWidth - 1 - half;
        for (int pass = 0; pass < 2; pass++) {
            boolean alongX = (pass == 0) == xFirst;
            int target = alongX ? b.cx() : b.cz();
            while ((alongX ? x : z) != target) {
                if (alongX) {
                    x += Integer.signum(target - x);
                } else {
                    z += Integer.signum(target - z);
                }
                for (int o = -half; o <= extra; o++) {
                    int gx = (alongX ? x : x + o) - minX;
                    int gz = (alongX ? z + o : z) - minZ;
                    if (gx > 0 && gz > 0 && gx < grid.length - 1 && gz < grid[0].length - 1 && grid[gx][gz] == 0) {
                        grid[gx][gz] = 2;
                    }
                }
            }
        }
    }

    private BlockState wall(int x, int y, int z) {
        Block[] wall = this.palette.wall();
        double r = Fx.rand(x, y, z, this.seed);
        return (r < 0.6 ? wall[0] : r < 0.82 ? wall[1] : wall[2]).defaultBlockState();
    }

    private void put(int x, int y, int z, BlockState state) {
        if (this.area.contains(x, y, z)) {
            this.canvas.set(x, y, z, state);
        }
    }

    private void build(int[][] grid, int minX, int minZ, int floorY) {
        int h = this.roomHeight;
        int w = grid.length;
        int l = grid[0].length;
        for (int gx = 0; gx < w; gx++) {
            for (int gz = 0; gz < l; gz++) {
                int x = minX + gx;
                int z = minZ + gz;
                int cell = grid[gx][gz];
                if (cell != 0) {
                    int ceiling = cell == 2 ? floorY + Math.min(h, 3) + 1 : floorY + h + 1;
                    Block floor = Fx.rand(x, floorY, z, this.seed + 1) < 0.25 ? this.palette.floor2() : this.palette.floor();
                    this.put(x, floorY, z, floor.defaultBlockState());
                    for (int y = floorY + 1; y < ceiling; y++) {
                        this.put(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                    this.put(x, ceiling, z, this.palette.ceiling().defaultBlockState());
                    // Corridors lower than rooms: fill the space above them with wall
                    if (cell == 2) {
                        for (int y = ceiling + 1; y <= floorY + h + 1; y++) {
                            if (!this.canvas.solid(x, y, z)) {
                                this.put(x, y, z, this.wall(x, y, z));
                            }
                        }
                    }
                    continue;
                }
                boolean edge = false;
                for (int dx = -1; dx <= 1 && !edge; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int nx = gx + dx;
                        int nz = gz + dz;
                        if (nx >= 0 && nz >= 0 && nx < w && nz < l && grid[nx][nz] != 0) {
                            edge = true;
                            break;
                        }
                    }
                }
                if (edge) {
                    for (int y = floorY; y <= floorY + h + 1; y++) {
                        this.put(x, y, z, this.wall(x, y, z));
                    }
                }
            }
        }
    }

    // Furnishing

    private void furnish(Room room, int floorY, boolean first, boolean stairDown, boolean stairUp) {
        int y = floorY + 1;
        int top = floorY + this.roomHeight;
        // Pillars in the corners of big rooms
        if (room.area() >= 64) {
            for (int[] c : new int[][] {{room.x0 + 1, room.z0 + 1}, {room.x1 - 1, room.z0 + 1}, {room.x0 + 1, room.z1 - 1}, {room.x1 - 1, room.z1 - 1}}) {
                for (int k = y; k <= top; k++) {
                    this.put(c[0], k, c[1], this.palette.pillar().defaultBlockState());
                }
            }
        }
        this.lights(room, top);
        this.cornerDecor(room, y, top);
        if (first || stairDown || stairUp) {
            return;
        }
        int purpose = this.random.nextInt(9);
        switch (purpose) {
            case 0 -> this.library(room, y, top);
            case 1 -> this.prison(room, y, top);
            case 2 -> this.storage(room, y);
            case 3 -> this.crypt(room, y);
            case 4 -> this.flooded(room, floorY);
            case 5 -> this.trap(room, floorY);
            case 6 -> this.spawnerRoom(room, y);
            case 7 -> this.treasure(room, y);
            default -> {
            }
        }
    }

    private void lights(Room room, int top) {
        if (this.lights <= 0) {
            return;
        }
        int spacing = Math.max(3, (int) Math.round(9 - this.lights * 6));
        BlockState lantern = this.palette.light().defaultBlockState().setValue(BlockStateProperties.HANGING, true);
        for (int x = room.x0 + spacing / 2; x <= room.x1; x += spacing) {
            for (int z = room.z0 + spacing / 2; z <= room.z1; z += spacing) {
                if (this.roomHeight >= 4) {
                    this.put(x, top, z, Blocks.IRON_CHAIN.defaultBlockState());
                    this.put(x, top - 1, z, lantern);
                } else {
                    this.put(x, top, z, lantern);
                }
            }
        }
    }

    private void cornerDecor(Room room, int y, int top) {
        double d = this.decoration;
        for (int x = room.x0; x <= room.x1; x++) {
            for (int z = room.z0; z <= room.z1; z++) {
                boolean wallX = x == room.x0 || x == room.x1;
                boolean wallZ = z == room.z0 || z == room.z1;
                double r = Fx.rand(x, y, z, this.seed + 7);
                if (wallX && wallZ && r < d * 0.8) {
                    this.putFree(x, top, z, Blocks.COBWEB.defaultBlockState());
                } else if ((wallX || wallZ) && r < d * 0.06) {
                    this.putFree(x, y, z, (r < d * 0.03 ? Blocks.SKELETON_SKULL : Blocks.BONE_BLOCK).defaultBlockState());
                } else if (r > 1 - d * 0.04) {
                    this.putFree(x, y, z, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 1 + this.random.nextInt(4))
                        .setValue(BlockStateProperties.LIT, true));
                } else if (this.style == MOSSY && r > 1 - d * 0.15) {
                    this.putFree(x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
                } else if (this.style == DEEPSLATE && r > 1 - d * 0.12) {
                    this.put(x, y - 1, z, Blocks.SCULK.defaultBlockState());
                }
            }
        }
    }

    private void putFree(int x, int y, int z, BlockState state) {
        if (this.area.contains(x, y, z) && this.canvas.air(x, y, z)) {
            this.canvas.set(x, y, z, state);
        }
    }

    private Direction inward(Room room, int x, int z) {
        if (x == room.x0) {
            return Direction.EAST;
        }
        if (x == room.x1) {
            return Direction.WEST;
        }
        if (z == room.z0) {
            return Direction.SOUTH;
        }
        return Direction.NORTH;
    }

    private void library(Room room, int y, int top) {
        for (int x = room.x0; x <= room.x1; x++) {
            for (int z = room.z0; z <= room.z1; z++) {
                boolean border = x == room.x0 || x == room.x1 || z == room.z0 || z == room.z1;
                if (border && (x + z) % 5 != 0) {
                    for (int k = y; k < top; k++) {
                        this.putFree(x, k, z, Blocks.BOOKSHELF.defaultBlockState());
                    }
                }
            }
        }
        this.putFree(room.cx(), y, room.cz(), Blocks.LECTERN.defaultBlockState());
        this.putFree(room.cx() + 1, y, room.cz(), Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
    }

    private void prison(Room room, int y, int top) {
        // Cells along one side, closed with iron bars
        int cellDepth = 2;
        for (int x = room.x0; x <= room.x1; x++) {
            for (int k = y; k < top; k++) {
                if ((x - room.x0) % 3 == 0) {
                    this.putFree(x, k, room.z0 + cellDepth, this.wall(x, k, room.z0).getBlock().defaultBlockState());
                    for (int z = room.z0; z < room.z0 + cellDepth; z++) {
                        this.putFree(x, k, z, this.wall(x, k, z));
                    }
                } else {
                    this.putFree(x, k, room.z0 + cellDepth, Blocks.IRON_BARS.defaultBlockState());
                }
            }
            if ((x - room.x0) % 3 == 1) {
                this.putFree(x, y, room.z0, Blocks.SKELETON_SKULL.defaultBlockState());
                this.putFree(x + 1, top - 1, room.z0 + 1, Blocks.IRON_CHAIN.defaultBlockState());
            }
        }
    }

    private void storage(Room room, int y) {
        for (int x = room.x0; x <= room.x1; x++) {
            for (int z = room.z0; z <= room.z1; z++) {
                boolean border = x == room.x0 || x == room.x1 || z == room.z0 || z == room.z1;
                double r = Fx.rand(x, y, z, this.seed + 3);
                if (border && r < 0.55) {
                    Block block = r < 0.25 ? Blocks.BARREL : r < 0.35 ? Blocks.CHEST : r < 0.45 ? Blocks.HAY_BLOCK : Blocks.SPRUCE_PLANKS;
                    BlockState state = block.defaultBlockState();
                    if (block == Blocks.CHEST) {
                        state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, this.inward(room, x, z));
                    }
                    this.putFree(x, y, z, state);
                    if (r < 0.15) {
                        this.putFree(x, y + 1, z, Blocks.BARREL.defaultBlockState());
                    }
                }
            }
        }
    }

    private void crypt(Room room, int y) {
        for (int x = room.x0 + 1; x < room.x1; x += 3) {
            for (int z = room.z0 + 1; z < room.z1 - 1; z += 4) {
                // A tomb: stone slab lid on a coffin of polished blocks
                for (int k = 0; k < 2; k++) {
                    this.putFree(x, y, z + k, Blocks.POLISHED_ANDESITE.defaultBlockState());
                    this.putFree(x, y + 1, z + k, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
                }
                this.putFree(x, y, z - 1 < room.z0 ? z : z - 1, Blocks.SKELETON_SKULL.defaultBlockState());
            }
        }
    }

    private void flooded(Room room, int floorY) {
        for (int x = room.x0; x <= room.x1; x++) {
            for (int z = room.z0; z <= room.z1; z++) {
                this.put(x, floorY, z, Blocks.WATER.defaultBlockState());
                this.put(x, floorY - 1, z, (Fx.rand(x, floorY, z, this.seed) < 0.3 ? Blocks.CLAY : Blocks.GRAVEL).defaultBlockState());
                if (Fx.rand(x, floorY, z, this.seed + 4) < 0.15) {
                    this.put(x, floorY, z, Blocks.SEAGRASS.defaultBlockState());
                }
            }
        }
    }

    private void trap(Room room, int floorY) {
        // Pressure plates over hidden TNT, arrows in the walls are left to the builder
        for (int i = 0; i < Math.max(2, room.area() / 12); i++) {
            int x = room.x0 + 1 + this.random.nextInt(Math.max(1, room.x1 - room.x0 - 1));
            int z = room.z0 + 1 + this.random.nextInt(Math.max(1, room.z1 - room.z0 - 1));
            this.putFree(x, floorY + 1, z, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
            this.put(x, floorY - 1, z, Blocks.TNT.defaultBlockState());
        }
        // Lava pit in the middle
        if (room.area() >= 49) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    this.put(room.cx() + dx, floorY, room.cz() + dz, Blocks.LAVA.defaultBlockState());
                    this.put(room.cx() + dx, floorY - 1, room.cz() + dz, Blocks.MAGMA_BLOCK.defaultBlockState());
                }
            }
        }
    }

    private void spawnerRoom(Room room, int y) {
        this.putFree(room.cx(), y, room.cz(), Blocks.SPAWNER.defaultBlockState());
        for (int x = room.x0; x <= room.x1; x++) {
            for (int z = room.z0; z <= room.z1; z++) {
                if (Fx.rand(x, y, z, this.seed + 9) < 0.18 && (x != room.cx() || z != room.cz())) {
                    this.putFree(x, y + this.random.nextInt(Math.max(1, this.roomHeight - 1)), z, Blocks.COBWEB.defaultBlockState());
                }
            }
        }
        this.putFree(room.x0, y, room.z0, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
    }

    private void treasure(Room room, int y) {
        int cx = room.cx();
        int cz = room.cz();
        this.putFree(cx, y, cz, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
            .setValue(BlockStateProperties.CHEST_TYPE, ChestType.SINGLE));
        int[][] around = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, 1}};
        for (int[] o : around) {
            Block block = this.random.nextInt(3) == 0 ? Blocks.GOLD_BLOCK : this.random.nextBoolean() ? Blocks.RAW_GOLD_BLOCK : Blocks.EMERALD_BLOCK;
            this.putFree(cx + o[0], y, cz + o[1], block.defaultBlockState());
        }
        this.put(cx, y - 1, cz, this.palette.accent().defaultBlockState());
    }

    private void bossRoom(Room room, int floorY) {
        int y = floorY + 1;
        int top = floorY + this.roomHeight;
        // Clear the room's furniture, then a ring of pillars, an altar and a spawner
        for (int x = room.x0; x <= room.x1; x++) {
            for (int z = room.z0; z <= room.z1; z++) {
                for (int k = y; k <= top; k++) {
                    this.put(x, k, z, Blocks.AIR.defaultBlockState());
                }
                boolean ring = Math.abs(Math.hypot(x - room.cx(), z - room.cz()) - Math.min(room.x1 - room.x0, room.z1 - room.z0) * 0.3) < 0.6;
                this.put(x, floorY, z, (ring ? this.palette.accent() : this.palette.floor()).defaultBlockState());
            }
        }
        int rx = (room.x1 - room.x0) / 2 - 1;
        int rz = (room.z1 - room.z0) / 2 - 1;
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            int px = room.cx() + (int) Math.round(Math.cos(a) * rx);
            int pz = room.cz() + (int) Math.round(Math.sin(a) * rz);
            for (int k = y; k <= top; k++) {
                this.put(px, k, pz, this.palette.pillar().defaultBlockState());
            }
            this.put(px, top - 1, pz + (pz < room.cz() ? 1 : -1), this.palette.light().defaultBlockState().setValue(BlockStateProperties.HANGING, false));
        }
        this.put(room.cx(), y, room.cz(), this.palette.pillar().defaultBlockState());
        this.put(room.cx(), y + 1, room.cz(), Blocks.SPAWNER.defaultBlockState());
        this.put(room.cx() + 1, y, room.cz(), Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        this.put(room.cx() - 1, y, room.cz(), Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        this.lights(room, top);
    }

    private BlockState stair(Direction facing) {
        BlockState state = this.palette.stairs().defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(BlockStateProperties.HALF, Half.BOTTOM);
        }
        return state;
    }

    /** A straight staircase in the room from this floor down to the floor below. */
    private void stairs(Room room, int upperFloor, int lowerFloor) {
        int drop = upperFloor - lowerFloor;
        int z = room.cz();
        int startX = room.x0 + 1;
        for (int i = 0; i < drop; i++) {
            int x = startX + i;
            if (x > room.x1) {
                break;
            }
            int stepY = upperFloor - i;
            // Opening in the floor and room above the steps
            for (int k = stepY; k <= upperFloor + 3 && k <= upperFloor + this.roomHeight; k++) {
                this.put(x, k, z, Blocks.AIR.defaultBlockState());
                this.put(x, k, z + 1, Blocks.AIR.defaultBlockState());
            }
            for (int k = stepY + 1; k < stepY + 4; k++) {
                this.put(x, k, z, Blocks.AIR.defaultBlockState());
                this.put(x, k, z + 1, Blocks.AIR.defaultBlockState());
            }
            this.put(x, stepY, z, this.stair(Direction.WEST));
            this.put(x, stepY, z + 1, this.stair(Direction.WEST));
            this.put(x, stepY - 1, z, this.wall(x, stepY, z));
            this.put(x, stepY - 1, z + 1, this.wall(x, stepY, z + 1));
        }
    }

    /** Stairs from the first room up to the surface above the selection's top. */
    private void entrance(Room room, int floorY) {
        int x = room.x0;
        int z = room.z0 + 1;
        int y = floorY + 1;
        ShapeSmoothing.Variants variants = ShapeSmoothing.variantsFor(this.palette.wall()[0].defaultBlockState());
        for (int i = 0; i < 120; i++) {
            int sx = x - 1 - i;
            int sy = y + i;
            boolean open = this.canvas.air(sx, sy + 1, z) && this.canvas.air(sx, sy + 2, z) && this.canvas.air(sx, sy + 3, z);
            for (int k = 1; k <= 3; k++) {
                this.canvas.set(sx, sy + k, z, Blocks.AIR.defaultBlockState());
                this.canvas.set(sx, sy + k, z + 1, Blocks.AIR.defaultBlockState());
            }
            this.canvas.set(sx, sy, z, this.stair(Direction.WEST));
            this.canvas.set(sx, sy, z + 1, this.stair(Direction.WEST));
            // Walls and roof of the tunnel
            for (int k = 0; k <= 4; k++) {
                if (!this.canvas.air(sx, sy + k, z - 1) || k == 0) {
                    this.canvas.set(sx, sy + k, z - 1, this.wall(sx, sy + k, z - 1));
                }
                if (!this.canvas.air(sx, sy + k, z + 2) || k == 0) {
                    this.canvas.set(sx, sy + k, z + 2, this.wall(sx, sy + k, z + 2));
                }
            }
            if (!open) {
                this.canvas.set(sx, sy + 4, z, this.palette.ceiling().defaultBlockState());
                this.canvas.set(sx, sy + 4, z + 1, this.palette.ceiling().defaultBlockState());
            } else {
                // Reached the open air: an arch over the opening
                for (int k = 1; k <= 4; k++) {
                    this.canvas.set(sx, sy + k, z - 1, this.palette.pillar().defaultBlockState());
                    this.canvas.set(sx, sy + k, z + 2, this.palette.pillar().defaultBlockState());
                }
                this.canvas.set(sx, sy + 4, z, (variants != null && variants.slab() != null ? variants.slab() : this.palette.ceiling()).defaultBlockState());
                this.canvas.set(sx, sy + 4, z + 1, (variants != null && variants.slab() != null ? variants.slab() : this.palette.ceiling()).defaultBlockState());
                this.canvas.set(sx, sy + 3, z - 1, this.palette.light().defaultBlockState().setValue(BlockStateProperties.HANGING, false));
                break;
            }
        }
    }
}
