package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.RayCaster;
import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.tools.Tool;
import imgui.moulberry92.ImGui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Base for tools drawn along a path: every right click adds a point, the result follows the points live.
 * Delete removes the last point, Escape clears the path, Enter applies.
 */
public abstract class PathEditTool extends LiveEditTool {

    /** A clicked point: the block and the face that was hit. */
    public record Point(BlockPos pos, Direction face) {
    }

    protected final List<Point> points = new ArrayList<>();
    protected boolean dirty = false;

    protected abstract void build(Canvas canvas, List<Point> points);

    protected abstract String historyKey();

    /** Fewest points before anything is built. */
    protected int minPoints() {
        return 2;
    }

    @Override
    public void reset() {
        super.reset();
        this.points.clear();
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
                this.points.add(new Point(hit.blockPos(), hit.direction()));
                this.dirty = true;
            }
            return UserAction.ActionResult.USED_STOP;
        }
        if (action == UserAction.DELETE && !this.points.isEmpty()) {
            this.points.removeLast();
            this.dirty = true;
            return UserAction.ActionResult.USED_STOP;
        }
        if (action == UserAction.ENTER && !this.changes.isEmpty()) {
            this.apply();
            return UserAction.ActionResult.USED_STOP;
        }
        if (action == UserAction.ESCAPE && !this.points.isEmpty()) {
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
        this.points.clear();
    }

    @Override
    public void render(AxiomWorldRenderContext rc) {
        if (this.dirty) {
            this.dirty = false;
            this.changes.clear();
            Canvas canvas = this.canvas();
            if (canvas != null && this.points.size() >= this.minPoints()) {
                this.build(canvas, List.copyOf(this.points));
            }
            this.showChanges();
        }
        for (Point point : this.points) {
            Tool.renderRaycastOverlay(rc, point.pos());
        }
        RayCaster.RaycastResult hit = raycast();
        if (hit != null) {
            Tool.renderRaycastOverlay(rc, hit.blockPos());
        }
        this.renderPreview(rc);
    }

    protected void footer(boolean changed) {
        if (ImGui.checkbox(t("live.preview"), this.livePreview)) {
            this.livePreview = !this.livePreview;
            changed = true;
        }
        if (changed) {
            this.dirty = true;
        }
        ImGui.textWrapped(t("path.hint"));
        ImGui.text(t("path.points", this.points.size()));
        if (!this.points.isEmpty()) {
            if (!this.changes.isEmpty() && ImGui.button(t("point.apply"))) {
                this.apply();
            }
            ImGui.sameLine();
            if (ImGui.button(t("path.undo_point"))) {
                this.points.removeLast();
                this.dirty = true;
            }
            ImGui.sameLine();
            if (ImGui.button(t("point.cancel"))) {
                this.reset();
            }
        }
    }

    // ---- Path helpers ----

    /** Smooth Catmull-Rom curve through the points, sampled about every step blocks: {x, y, z} per sample. */
    public static List<double[]> curve(List<Point> points, double step) {
        List<double[]> result = new ArrayList<>();
        int n = points.size();
        if (n == 0) {
            return result;
        }
        if (n == 1) {
            BlockPos p = points.getFirst().pos();
            result.add(new double[] {p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5});
            return result;
        }
        for (int i = 0; i < n - 1; i++) {
            double[] p0 = centre(points.get(Math.max(0, i - 1)));
            double[] p1 = centre(points.get(i));
            double[] p2 = centre(points.get(i + 1));
            double[] p3 = centre(points.get(Math.min(n - 1, i + 2)));
            double length = Math.sqrt(sq(p2[0] - p1[0]) + sq(p2[1] - p1[1]) + sq(p2[2] - p1[2]));
            int steps = Math.max(1, (int) Math.ceil(length / step));
            for (int s = 0; s < steps; s++) {
                double t = s / (double) steps;
                result.add(catmull(p0, p1, p2, p3, t));
            }
        }
        result.add(centre(points.getLast()));
        return result;
    }

    private static double[] centre(Point point) {
        return new double[] {point.pos().getX() + 0.5, point.pos().getY() + 0.5, point.pos().getZ() + 0.5};
    }

    private static double[] catmull(double[] p0, double[] p1, double[] p2, double[] p3, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        double[] out = new double[3];
        for (int k = 0; k < 3; k++) {
            out[k] = 0.5 * (2 * p1[k] + (-p0[k] + p2[k]) * t + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * t2
                + (-p0[k] + 3 * p1[k] - 3 * p2[k] + p3[k]) * t3);
        }
        return out;
    }

    static double sq(double v) {
        return v * v;
    }

}
