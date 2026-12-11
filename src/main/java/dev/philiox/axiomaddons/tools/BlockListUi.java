package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.custom_blocks.CustomBlockState;
import com.moulberry.axiom.custom_blocks.ServerCustomBlocks;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.editor.widgets.SelectBlockWidget;
import com.moulberry.axiom.tools.Tool;
import imgui.moulberry92.ImGui;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * An editable list of blocks: a click on a block opens Axiom's block list, arrows move it, x removes it.
 */
final class BlockListUi {

    private final List<BlockState> blocks;
    private final List<SelectBlockWidget> widgets = new ArrayList<>();
    private final int min;
    private final int max;
    private final int idBase;

    BlockListUi(List<BlockState> initial, int min, int max, int idBase) {
        this.blocks = new ArrayList<>(initial);
        this.min = min;
        this.max = max;
        this.idBase = idBase;
    }

    List<BlockState> blocks() {
        return this.blocks;
    }

    /** @return whether the list changed */
    boolean display(String addLabel) {
        while (this.widgets.size() < this.blocks.size()) {
            this.widgets.add(new SelectBlockWidget(false));
        }
        boolean changed = false;
        int remove = -1;
        int moveUp = -1;
        for (int i = 0; i < this.blocks.size(); i++) {
            ImGui.pushID(this.idBase + i);
            ImGui.beginDisabled(i == 0);
            if (ImGui.arrowButton("up", 2)) {
                moveUp = i;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            ImGui.beginDisabled(i == this.blocks.size() - 1);
            if (ImGui.arrowButton("down", 3)) {
                moveUp = i + 1;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            ImGui.beginDisabled(this.blocks.size() <= this.min);
            if (ImGui.button("x")) {
                remove = i;
            }
            ImGui.endDisabled();
            ImGui.sameLine();
            BlockState old = this.blocks.get(i);
            CustomBlockState picked = ImGuiHelper.blockStateWidget(this.widgets.get(i),
                ServerCustomBlocks.getCustomOrVanillaStateFor(old), (i + 1) + ". ", this.idBase + 500 + i);
            if (picked != null && picked.getVanillaState() != old) {
                this.blocks.set(i, picked.getVanillaState());
                changed = true;
            }
            ImGui.popID();
        }
        if (moveUp > 0) {
            this.blocks.add(moveUp - 1, this.blocks.remove(moveUp));
            changed = true;
        }
        if (remove >= 0) {
            this.blocks.remove(remove);
            this.widgets.remove(remove);
            changed = true;
        }
        ImGui.beginDisabled(this.blocks.size() >= this.max);
        if (ImGui.button(addLabel + "##" + this.idBase)) {
            this.blocks.add(Tool.getActiveBlock());
            changed = true;
        }
        ImGui.endDisabled();
        return changed;
    }

    void write(CompoundTag tag, String key) {
        StringBuilder ids = new StringBuilder();
        for (BlockState state : this.blocks) {
            if (!ids.isEmpty()) {
                ids.append(',');
            }
            ids.append(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        }
        tag.putString(key, ids.toString());
    }

    void read(CompoundTag tag, String key) {
        List<BlockState> loaded = new ArrayList<>();
        for (String id : tag.getStringOr(key, "").split(",")) {
            Identifier location = Identifier.tryParse(id.trim());
            if (location != null && BuiltInRegistries.BLOCK.containsKey(location) && loaded.size() < this.max) {
                loaded.add(BuiltInRegistries.BLOCK.getValue(location).defaultBlockState());
            }
        }
        if (loaded.size() >= this.min) {
            this.blocks.clear();
            this.blocks.addAll(loaded);
            this.widgets.clear();
        }
    }
}
