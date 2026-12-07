package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.RayCaster;
import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.tools.Tool;
import imgui.moulberry92.ImGui;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Base for tools that are placed on a clicked block: right click sets the spot, the result is shown in the world
 * and can still be tuned with the options, Enter applies it. Right click again moves it, Escape drops it.
 */
public abstract class PointEditTool extends LiveEditTool {

    protected BlockPos anchor = null;
    protected Direction face = Direction.UP;
    /** Where the player looked from when the spot was set. */
    protected Vec3 viewFrom = Vec3.ZERO;
    protected boolean dirty = false;

    protected abstract void build(Canvas canvas, BlockPos anchor, Direction face);

    protected abstract String historyKey();

    @Override
    public void reset() {
        super.reset();
        this.anchor = null;
    }

    @Override
    protected void onDeselected() {
        this.dirty = true;
    }

    @Override
    public UserAction.ActionResult callAction(UserAction action, Object data) {
        if (action == UserAction.RIGHT_MOUSE) {
            RayCaster.RaycastResult hit = raycast();
            if (hit != null) {
                this.anchor = hit.blockPos();
                this.face = hit.direction();
                if (Minecraft.getInstance().player != null) {
                    this.viewFrom = Minecraft.getInstance().player.getEyePosition();
                }
                this.dirty = true;
            }
            return UserAction.ActionResult.USED_STOP;
        }
        if (action == UserAction.ENTER && !this.changes.isEmpty()) {
            this.apply();
            return UserAction.ActionResult.USED_STOP;
        }
        if (action == UserAction.ESCAPE && this.anchor != null) {
            this.reset();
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
        this.anchor = null;
    }

    @Override
    public void render(AxiomWorldRenderContext rc) {
        if (this.dirty) {
            this.dirty = false;
            this.changes.clear();
            Canvas canvas = this.canvas();
            if (this.anchor != null && canvas != null) {
                this.build(canvas, this.anchor, this.face);
            }
            this.showChanges();
        }
        RayCaster.RaycastResult hit = raycast();
        if (hit != null) {
            Tool.renderRaycastOverlay(rc, hit.blockPos());
        }
        this.renderPreview(rc);
    }

    /** Status line and buttons under the options. */
    protected void footer(boolean changed) {
        if (ImGui.checkbox(t("live.preview"), this.livePreview)) {
            this.livePreview = !this.livePreview;
            changed = true;
        }
        if (changed) {
            this.dirty = true;
        }
        if (this.anchor == null) {
            ImGui.textWrapped(t("point.hint"));
        } else {
            ImGui.text(t("point.count", this.changes.size()));
            if (ImGui.button(t("point.apply"))) {
                this.apply();
            }
            ImGui.sameLine();
            if (ImGui.button(t("point.cancel"))) {
                this.reset();
            }
        }
    }

}
