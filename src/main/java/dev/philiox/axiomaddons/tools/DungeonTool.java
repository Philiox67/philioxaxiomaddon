package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Dungeon generator: the selection is the space the dungeon is built into. */
public class DungeonTool extends SelectionEditTool {

    private final DungeonGenerator dungeon = new DungeonGenerator();

    private final int[] style = {DungeonGenerator.STONE};
    private final int[] floors = {1};
    private final int[] rooms = {10};
    private final int[] minRoom = {5};
    private final int[] maxRoom = {11};
    private final int[] roomHeight = {4};
    private final int[] corridorWidth = {1};
    private final float[] decoration = {0.5f};
    private final float[] lights = {0.5f};
    private boolean entrance = true;
    private final int[] variant = {1};

    @Override
    protected String id() {
        return "dungeon";
    }

    @Override
    public String name() {
        return t("tool.dungeon");
    }

    @Override
    public char iconChar() {
        return AddonIcons.DUNGEON;
    }

    @Override
    protected String historyKey() {
        return "history.dungeon";
    }

    @Override
    protected void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max) {
        DungeonGenerator g = this.dungeon;
        g.style = this.style[0];
        g.floors = this.floors[0];
        g.rooms = this.rooms[0];
        g.minRoom = Math.min(this.minRoom[0], this.maxRoom[0]);
        g.maxRoom = Math.max(this.minRoom[0], this.maxRoom[0]);
        g.roomHeight = this.roomHeight[0];
        g.corridorWidth = this.corridorWidth[0];
        g.decoration = this.decoration[0];
        g.lights = this.lights[0];
        g.entrance = this.entrance;
        g.seed = this.variant[0];
        g.generate(canvas, selection::contains, min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("dungeon.style", this.style, DungeonGenerator.STYLE_KEYS, "dungeon.style.");
        changed |= ImGui.sliderInt(t("dungeon.floors"), this.floors, 1, 6);
        changed |= ImGui.sliderInt(t("dungeon.rooms"), this.rooms, 2, 60);
        changed |= ImGui.sliderInt(t("dungeon.min_room"), this.minRoom, 3, 20);
        changed |= ImGui.sliderInt(t("dungeon.max_room"), this.maxRoom, 3, 30);
        changed |= ImGui.sliderInt(t("dungeon.room_height"), this.roomHeight, 3, 10);
        changed |= ImGui.sliderInt(t("dungeon.corridor_width"), this.corridorWidth, 1, 4);
        changed |= ImGui.sliderFloat(t("dungeon.decoration"), this.decoration, 0.0f, 1.0f, "%.2f");
        changed |= ImGui.sliderFloat(t("dungeon.lights"), this.lights, 0.0f, 1.0f, "%.2f");
        if (ImGui.checkbox(t("dungeon.entrance"), this.entrance)) {
            this.entrance = !this.entrance;
            changed = true;
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        this.footer(changed, "dungeon.hint");
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Style", this.style[0]);
        tag.putInt("Floors", this.floors[0]);
        tag.putInt("Rooms", this.rooms[0]);
        tag.putInt("MinRoom", this.minRoom[0]);
        tag.putInt("MaxRoom", this.maxRoom[0]);
        tag.putInt("RoomHeight", this.roomHeight[0]);
        tag.putInt("CorridorWidth", this.corridorWidth[0]);
        tag.putFloat("Decoration", this.decoration[0]);
        tag.putFloat("Lights", this.lights[0]);
        tag.putBoolean("Entrance", this.entrance);
        tag.putInt("Variant", this.variant[0]);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.style[0] = Math.clamp(tag.getIntOr("Style", 0), 0, DungeonGenerator.STYLE_KEYS.length - 1);
        this.floors[0] = Math.clamp(tag.getIntOr("Floors", 1), 1, 6);
        this.rooms[0] = Math.clamp(tag.getIntOr("Rooms", 10), 2, 60);
        this.minRoom[0] = Math.clamp(tag.getIntOr("MinRoom", 5), 3, 20);
        this.maxRoom[0] = Math.clamp(tag.getIntOr("MaxRoom", 11), 3, 30);
        this.roomHeight[0] = Math.clamp(tag.getIntOr("RoomHeight", 4), 3, 10);
        this.corridorWidth[0] = Math.clamp(tag.getIntOr("CorridorWidth", 1), 1, 4);
        this.decoration[0] = tag.getFloatOr("Decoration", 0.5f);
        this.lights[0] = tag.getFloatOr("Lights", 0.5f);
        this.entrance = tag.getBooleanOr("Entrance", true);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
    }

}
