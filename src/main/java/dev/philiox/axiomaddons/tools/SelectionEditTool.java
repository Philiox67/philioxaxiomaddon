package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.clipboard.Selection;
import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;

/**
 * Base for tools that change the build in Axiom's selection: the result is shown in the world right away, follows
 * every option change and is applied with Enter.
 */
public abstract class SelectionEditTool extends LiveEditTool {

    private SelectionBuffer lastSelection = null;
    protected boolean dirty = true;
    private boolean tooLarge = false;
    private long lastVolume = 0;

    protected abstract void build(Canvas canvas, SelectionBuffer selection, BlockPos min, BlockPos max);

    protected abstract String historyKey();

    /** Largest selection in blocks the tool works on. Tools whose work does not grow with the volume allow more. */
    protected long maxVolume() {
        return ToolLimits.maxVolume();
    }

    /** A fixed message for tools with their own limit; null shows the shared limit with its slider. */
    protected String tooLargeKey() {
        return null;
    }

    @Override
    public void reset() {
        super.reset();
        this.lastSelection = null;
        this.dirty = true;
    }

    @Override
    protected void onDeselected() {
        this.dirty = true;
    }

    @Override
    public UserAction.ActionResult callAction(UserAction action, Object data) {
        if (action == UserAction.ENTER && !this.changes.isEmpty()) {
            this.apply();
            return UserAction.ActionResult.USED_STOP;
        }
        return UserAction.ActionResult.NOT_HANDLED;
    }

    @Override
    public String listenForEnter() {
        return this.changes.isEmpty() ? null : t("point.apply");
    }

    protected void apply() {
        this.applyChanges(this.historyKey());
        // Keep the selection, but do not change the result again until something is changed
    }

    @Override
    public void render(AxiomWorldRenderContext rc) {
        SelectionBuffer selection = Selection.getSelectionBuffer();
        if (selection != this.lastSelection) {
            this.lastSelection = selection;
            this.dirty = true;
        }
        if (this.dirty) {
            this.dirty = false;
            this.changes.clear();
            this.tooLarge = false;
            Canvas canvas = this.canvas();
            if (canvas != null && selection != null && !selection.isEmpty()) {
                BlockPos min = selection.min();
                BlockPos max = selection.max();
                long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
                this.lastVolume = volume;
                if (volume > this.maxVolume()) {
                    this.tooLarge = true;
                } else {
                    this.build(canvas, selection, min, max);
                }
            }
            this.showChanges();
        }
        this.renderPreview(rc);
    }

    protected void footer(boolean changed, String hintKey) {
        if (ImGui.checkbox(t("live.preview"), this.livePreview)) {
            this.livePreview = !this.livePreview;
            changed = true;
        }
        if (changed) {
            this.dirty = true;
        }
        if (this.tooLarge) {
            if (this.tooLargeKey() != null) {
                ImGui.textWrapped(t(this.tooLargeKey()));
            } else if (ToolLimits.tooLargeUi(this.lastVolume)) {
                this.dirty = true;
            }
        } else if (this.lastSelection == null || this.lastSelection.isEmpty()) {
            ImGui.textWrapped(t(hintKey));
        } else {
            ImGui.text(t("point.count", this.changes.size()));
            if (!this.changes.isEmpty() && ImGui.button(t("point.apply"))) {
                this.apply();
            }
            ImGui.sameLine();
            if (ImGui.button(t("gradient.refresh"))) {
                this.dirty = true;
            }
        }
    }

}
