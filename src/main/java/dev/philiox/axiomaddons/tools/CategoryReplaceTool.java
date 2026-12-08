package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.custom_blocks.ServerCustomBlocks;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.tools.Tool;
import imgui.moulberry92.ImGui;
import imgui.moulberry92.type.ImString;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Replaces blocks in the selection by category and keeps their shape: a whole oak house becomes spruce with all its
 * stairs, slabs, fences, doors and leaves; stone bricks become deepslate bricks including every stair and wall;
 * red wool, concrete and glass turn blue; copper ages or gets polished; or any piece of the block names is swapped.
 */
public class CategoryReplaceTool extends SelectionEditTool {

    private static final String[] MODE_KEYS = {"wood", "family", "colour", "copper", "text"};
    private static final int WOOD = 0;
    private static final int FAMILY = 1;
    private static final int COLOUR = 2;
    private static final int COPPER = 3;
    private static final int TEXT = 4;

    private static final String[] COPPER_KEYS = {"fresh", "exposed", "weathered", "oxidized"};

    private final int[] mode = {WOOD};
    /** 0 is "any", then the woods or colours. */
    private final int[] fromWood = {0};
    private final int[] toWood = {1};
    private final int[] fromColour = {0};
    private final int[] toColour = {12};
    private final int[] copperAge = {3};
    private BlockState familySource = Blocks.STONE_BRICKS.defaultBlockState();
    private BlockState familyTarget = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    private final ImString textFrom = new ImString(64);
    private final ImString textTo = new ImString(64);
    private int skipped = 0;

    @Override
    protected String id() {
        return "category_replace";
    }

    @Override
    public String name() {
        return t("tool.category_replace");
    }

    @Override
    public char iconChar() {
        return AddonIcons.REPLACE;
    }

    @Override
    protected String historyKey() {
        return "history.category_replace";
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        this.skipped = 0;
        String from = this.textFrom.get().trim();
        String to = this.textTo.get().trim();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    if (!selection.contains(x, y, z)) {
                        continue;
                    }
                    BlockState state = canvas.get(x, y, z);
                    if (state.isAir()) {
                        continue;
                    }
                    Block block = state.getBlock();
                    Block target = null;
                    boolean matches = false;
                    switch (this.mode[0]) {
                        case WOOD -> {
                            int wood = CategoryReplacer.woodOf(block);
                            matches = wood >= 0 && (this.fromWood[0] == 0 || wood == this.fromWood[0] - 1);
                            if (matches) {
                                target = CategoryReplacer.inWood(block, this.toWood[0]);
                            }
                        }
                        case FAMILY -> {
                            matches = block == this.familySource.getBlock()
                                || CategoryReplacer.sameFamily(block, this.familySource.getBlock());
                            if (matches) {
                                target = CategoryReplacer.inFamilyOf(block, this.familyTarget.getBlock());
                            }
                        }
                        case COLOUR -> {
                            int colour = CategoryReplacer.colourOf(block);
                            matches = colour >= 0 && (this.fromColour[0] == 0 || colour == this.fromColour[0] - 1);
                            if (matches) {
                                target = CategoryReplacer.inColour(block, this.toColour[0]);
                            }
                        }
                        case COPPER -> {
                            matches = CategoryReplacer.copperAgeOf(block) >= 0;
                            if (matches) {
                                target = CategoryReplacer.inCopperAge(block, this.copperAge[0]);
                            }
                        }
                        default -> {
                            matches = !from.isEmpty() && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath().contains(from);
                            if (matches) {
                                target = CategoryReplacer.byText(block, from, to);
                            }
                        }
                    }
                    BlockState swapped = CategoryReplacer.swap(state, target);
                    if (swapped != null) {
                        canvas.set(x, y, z, swapped);
                    } else if (matches && target == null) {
                        this.skipped++;
                    }
                }
            }
        }
    }

    private static String[] withAny(String[] keys) {
        String[] result = new String[keys.length + 1];
        result[0] = "any";
        System.arraycopy(keys, 0, result, 1, keys.length);
        return result;
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("replace.mode", this.mode, MODE_KEYS, "replace.mode.");
        switch (this.mode[0]) {
            case WOOD -> {
                changed |= TreeTool.combo("replace.from", this.fromWood, withAny(CategoryReplacer.WOODS), "replace.wood.");
                changed |= TreeTool.combo("replace.to", this.toWood, CategoryReplacer.WOODS, "replace.wood.");
            }
            case FAMILY -> {
                ImGui.text(t("replace.from"));
                ImGui.sameLine();
                if (ImGuiHelper.blockStateButton(ServerCustomBlocks.getCustomOrVanillaStateFor(this.familySource), 11, 32)) {
                    this.familySource = Tool.getActiveBlock();
                    changed = true;
                }
                ImGui.sameLine();
                ImGui.text(t("replace.to"));
                ImGui.sameLine();
                if (ImGuiHelper.blockStateButton(ServerCustomBlocks.getCustomOrVanillaStateFor(this.familyTarget), 12, 32)) {
                    this.familyTarget = Tool.getActiveBlock();
                    changed = true;
                }
                if (ImGui.button(t("gradient.swap"))) {
                    BlockState swap = this.familySource;
                    this.familySource = this.familyTarget;
                    this.familyTarget = swap;
                    changed = true;
                }
                ImGui.textWrapped(t("replace.family_hint"));
            }
            case COLOUR -> {
                changed |= TreeTool.combo("replace.from", this.fromColour, withAny(CategoryReplacer.COLOURS), "replace.colour.");
                changed |= TreeTool.combo("replace.to", this.toColour, CategoryReplacer.COLOURS, "replace.colour.");
            }
            case COPPER -> changed |= TreeTool.combo("replace.copper", this.copperAge, COPPER_KEYS, "replace.copper.");
            default -> {
                ImGui.text(t("replace.from"));
                ImGui.sameLine();
                changed |= ImGui.inputText("##philiox_replace_from", this.textFrom);
                ImGui.text(t("replace.to"));
                ImGui.sameLine();
                changed |= ImGui.inputText("##philiox_replace_to", this.textTo);
                ImGui.textWrapped(t("replace.text_hint"));
            }
        }
        if (this.skipped > 0) {
            ImGui.textWrapped(t("replace.skipped", this.skipped));
        }
        this.footer(changed, "replace.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Mode", this.mode[0]);
        tag.putInt("FromWood", this.fromWood[0]);
        tag.putInt("ToWood", this.toWood[0]);
        tag.putInt("FromColour", this.fromColour[0]);
        tag.putInt("ToColour", this.toColour[0]);
        tag.putInt("CopperAge", this.copperAge[0]);
        tag.putString("TextFrom", this.textFrom.get());
        tag.putString("TextTo", this.textTo.get());
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.mode[0] = Math.clamp(tag.getIntOr("Mode", WOOD), 0, MODE_KEYS.length - 1);
        this.fromWood[0] = Math.clamp(tag.getIntOr("FromWood", 0), 0, CategoryReplacer.WOODS.length);
        this.toWood[0] = Math.clamp(tag.getIntOr("ToWood", 1), 0, CategoryReplacer.WOODS.length - 1);
        this.fromColour[0] = Math.clamp(tag.getIntOr("FromColour", 0), 0, CategoryReplacer.COLOURS.length);
        this.toColour[0] = Math.clamp(tag.getIntOr("ToColour", 12), 0, CategoryReplacer.COLOURS.length - 1);
        this.copperAge[0] = Math.clamp(tag.getIntOr("CopperAge", 3), 0, COPPER_KEYS.length - 1);
        this.textFrom.set(tag.getStringOr("TextFrom", ""));
        this.textTo.set(tag.getStringOr("TextTo", ""));
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
