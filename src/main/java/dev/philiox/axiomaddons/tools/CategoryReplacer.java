package dev.philiox.axiomaddons.tools;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.BlockFamilies;
import net.minecraft.data.BlockFamily;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Swaps blocks by category while keeping their shape: every oak block (planks, logs, stairs, slabs, fences, doors,
 * trapdoors, signs, leaves, ...) becomes the same block in spruce, every stone brick stair a deepslate brick stair,
 * every red wool, concrete or glass the blue one, copper gets older or younger. Stairs keep their facing, slabs their
 * half, doors their hinge, because all matching block state properties are copied over.
 *
 * Kept free of any tool so it can also be used from other places, like Axiom's own replace dialog.
 */
public final class CategoryReplacer {

    public static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry",
        "pale_oak", "bamboo", "crimson", "warped"};
    public static final String[] COLOURS = {"white", "light_gray", "gray", "black", "brown", "red", "orange", "yellow",
        "lime", "green", "cyan", "light_blue", "blue", "purple", "magenta", "pink"};
    public static final String[] COPPER_AGES = {"", "exposed_", "weathered_", "oxidized_"};

    private static Map<String, Block> byId = null;
    private static Map<Block, FamilySlot> families = null;

    /** Where a block sits in a vanilla block family. */
    private record FamilySlot(BlockFamily family, @Nullable BlockFamily.Variant variant) {
    }

    private CategoryReplacer() {
    }

    private static Map<String, Block> ids() {
        if (byId == null) {
            Map<String, Block> map = new HashMap<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                map.put(BuiltInRegistries.BLOCK.getKey(block).toString(), block);
            }
            byId = map;
        }
        return byId;
    }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    private static @Nullable Block block(String id) {
        return ids().get(id);
    }

    /** The block with the same shape and properties, or null if nothing changes. */
    public static @Nullable BlockState swap(BlockState state, @Nullable Block target) {
        if (target == null || target == state.getBlock()) {
            return null;
        }
        BlockState result = target.defaultBlockState();
        for (Property<?> property : state.getProperties()) {
            if (result.hasProperty(property)) {
                result = copy(result, state, property);
            }
        }
        return result;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState to, BlockState from, Property<T> property) {
        return to.setValue(property, from.getValue(property));
    }

    // ---- Wood ----

    /** Index of the wood a block is made of, or -1. The longest name wins, so dark_oak is not taken for oak. */
    public static int woodOf(Block block) {
        String path = path(block);
        if (path.equals("nether_wart_block")) {
            return indexOf(WOODS, "crimson");
        }
        String core = path.startsWith("stripped_") ? path.substring("stripped_".length()) : path;
        int best = -1;
        int bestLength = 0;
        for (int i = 0; i < WOODS.length; i++) {
            if (core.startsWith(WOODS[i] + "_") && WOODS[i].length() > bestLength) {
                best = i;
                bestLength = WOODS[i].length();
            }
        }
        return best;
    }

    private static int indexOf(String[] values, String value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) {
                return i;
            }
        }
        return -1;
    }

    /** The same block in another wood, or null if that wood has no such block. */
    public static @Nullable Block inWood(Block block, int toWood) {
        int fromWood = woodOf(block);
        if (fromWood < 0 || fromWood == toWood) {
            return null;
        }
        String id = id(block);
        String ns = id.substring(0, id.indexOf(':') + 1);
        String path = id.substring(ns.length());
        String from = WOODS[fromWood];
        String to = WOODS[toWood];
        // Leaves: the nether woods have wart blocks instead
        if (path.endsWith("_leaves") || path.endsWith("_wart_block")) {
            String leaves = to.equals("crimson") ? "nether_wart_block" : to.equals("warped") ? "warped_wart_block" : to + "_leaves";
            return block(ns + leaves);
        }
        // To a neutral form first: nether stems and hyphae, bamboo blocks
        String generic = path.replaceFirst(java.util.regex.Pattern.quote(from), "#");
        if (isNether(from)) {
            generic = generic.replace("#_stem", "#_log").replace("#_hyphae", "#_wood");
        } else if (from.equals("bamboo")) {
            generic = generic.replace("#_block", "#_log");
        }
        String target = generic;
        if (isNether(to)) {
            target = target.replace("#_log", "#_stem").replace("#_wood", "#_hyphae");
        } else if (to.equals("bamboo")) {
            target = target.replace("#_log", "#_block");
        }
        return block(ns + target.replace("#", to));
    }

    private static boolean isNether(String wood) {
        return wood.equals("crimson") || wood.equals("warped");
    }

    // ---- Colours ----

    /** Index of the dye colour in the block's name, or -1. */
    public static int colourOf(Block block) {
        String path = path(block);
        int best = -1;
        int bestLength = 0;
        for (int i = 0; i < COLOURS.length; i++) {
            if (path.startsWith(COLOURS[i] + "_") && COLOURS[i].length() > bestLength) {
                best = i;
                bestLength = COLOURS[i].length();
            }
        }
        return best;
    }

    public static @Nullable Block inColour(Block block, int toColour) {
        int from = colourOf(block);
        if (from < 0 || from == toColour) {
            return null;
        }
        String id = id(block);
        String ns = id.substring(0, id.indexOf(':') + 1);
        String path = id.substring(ns.length());
        return block(ns + COLOURS[toColour] + path.substring(COLOURS[from].length()));
    }

    // ---- Copper ----

    public static int copperAgeOf(Block block) {
        String path = path(block).replaceFirst("^waxed_", "");
        if (!path.contains("copper")) {
            return -1;
        }
        for (int i = COPPER_AGES.length - 1; i > 0; i--) {
            if (path.startsWith(COPPER_AGES[i])) {
                return i;
            }
        }
        return 0;
    }

    public static @Nullable Block inCopperAge(Block block, int toAge) {
        int from = copperAgeOf(block);
        if (from < 0 || from == toAge) {
            return null;
        }
        String id = id(block);
        String ns = id.substring(0, id.indexOf(':') + 1);
        String path = id.substring(ns.length());
        boolean waxed = path.startsWith("waxed_");
        String bare = waxed ? path.substring(6) : path;
        bare = bare.substring(COPPER_AGES[from].length());
        String target = (waxed ? "waxed_" : "") + COPPER_AGES[toAge] + bare;
        Block result = block(ns + target);
        // The raw copper block is called copper_block, the aged ones just exposed_copper
        if (result == null && bare.equals("copper_block")) {
            result = block(ns + (waxed ? "waxed_" : "") + COPPER_AGES[toAge] + "copper");
        }
        if (result == null && toAge == 0 && bare.equals("copper")) {
            result = block(ns + (waxed ? "waxed_" : "") + "copper_block");
        }
        return result;
    }

    // ---- Block families (stone bricks to deepslate bricks, ...) ----

    private static Map<Block, FamilySlot> families() {
        if (families == null) {
            Map<Block, FamilySlot> map = new HashMap<>();
            BlockFamilies.getAllFamilies().forEach(family -> {
                map.putIfAbsent(family.getBaseBlock(), new FamilySlot(family, null));
                for (Map.Entry<BlockFamily.Variant, Block> entry : family.getVariants().entrySet()) {
                    map.putIfAbsent(entry.getValue(), new FamilySlot(family, entry.getKey()));
                }
            });
            families = map;
        }
        return families;
    }

    /** Whether the block belongs to the same family as the source block. */
    public static boolean sameFamily(Block block, Block source) {
        FamilySlot a = families().get(block);
        FamilySlot b = families().get(source);
        return a != null && b != null && a.family() == b.family();
    }

    /**
     * The block in the target block's family that has the same role (base, stairs, slab, wall, door, ...) as the
     * given block has in its own family. Null if the target family has no such block.
     */
    public static @Nullable Block inFamilyOf(Block block, Block target) {
        FamilySlot from = families().get(block);
        FamilySlot to = families().get(target);
        if (from == null) {
            return null;
        }
        if (to == null) {
            // Target without a family: only the base block can become it
            return from.variant() == null ? target : null;
        }
        if (from.variant() == null) {
            return to.family().getBaseBlock();
        }
        return to.family().get(from.variant());
    }

    // ---- Free text ----

    /** Replaces a piece of the block's name, e.g. "stone_brick" with "mud_brick". */
    public static @Nullable Block byText(Block block, String from, String to) {
        if (from.isEmpty()) {
            return null;
        }
        String id = id(block);
        String ns = id.substring(0, id.indexOf(':') + 1);
        String path = id.substring(ns.length());
        if (!path.contains(from)) {
            return null;
        }
        return block(ns + path.replace(from, to));
    }

    private static String path(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

}
