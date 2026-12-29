package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.RayCaster;
import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.tools.Tool;
import imgui.moulberry92.ImGui;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

/**
 * Base for the painted desert tools: hold right click and drag over the ground, like the forest painter. Releasing
 * the mouse applies the whole stroke as one undo step, Escape throws it away.
 *
 * Every column remembers how close the brush centre came to it during the stroke. Tools that shape the terrain
 * (dunes, the oasis pond) rebuild a column whenever the brush comes closer, so the middle of a stroke is always
 * the middle of the dune or the pond, wherever the column was first touched. Tools that place things (plants,
 * rocks) get every column once, when it is first inside the brush, and once more when the stroke ends.
 */
public abstract class PaintBrushTool extends LiveEditTool {

    private static final double NO_REACH = Double.MAX_VALUE;

    protected final int[] radius = {8};
    protected final Random random = new Random();
    protected boolean painting = false;
    /** Ground height where the stroke started, for things that need one level for the whole stroke. */
    protected int strokeY = 0;
    /** Height of the block under the cursor in the current frame. */
    protected int brushY = 0;

    private final Long2DoubleOpenHashMap reach = new Long2DoubleOpenHashMap();
    private final Long2ObjectOpenHashMap<LongArrayList> columnBlocks = new Long2ObjectOpenHashMap<>();
    private boolean previewDirty = false;
    private int frames = 0;

    protected abstract String historyKey();

    /**
     * Builds the terrain of one column from scratch. The canvas shows the world without this column's earlier
     * result. dist is the closest the brush centre came, rel the same divided by the radius (0 centre, 1 edge).
     * Return false for tools without a terrain layer.
     */
    protected boolean shapeColumn(Canvas canvas, int x, int z, double dist, double rel) {
        return false;
    }

    /** Called once for every column when it first comes inside the brush; for placing things live. */
    protected void touchColumn(Canvas canvas, int x, int z, double rel) {
    }

    /** Called when the stroke ends, before it is applied, with every column the stroke reached. */
    protected void finishStroke(Canvas canvas, Long2DoubleOpenHashMap reach, int radius) {
    }

    /** Whether shapeColumn does anything; tools that only place things skip the rebuild bookkeeping. */
    protected boolean shapesTerrain() {
        return false;
    }

    @Override
    public void reset() {
        super.reset();
        this.reach.clear();
        this.columnBlocks.clear();
        this.painting = false;
        this.previewDirty = false;
    }

    @Override
    public UserAction.ActionResult callAction(UserAction action, Object data) {
        if (action == UserAction.RIGHT_MOUSE) {
            this.reset();
            this.painting = true;
            this.random.setSeed(System.nanoTime());
            RayCaster.RaycastResult hit = raycast();
            this.strokeY = hit != null ? hit.blockPos().getY() : 0;
            this.startStroke();
            return UserAction.ActionResult.USED_STOP;
        }
        if (action == UserAction.ESCAPE && this.painting) {
            this.reset();
            return UserAction.ActionResult.USED_STOP;
        }
        return UserAction.ActionResult.NOT_HANDLED;
    }

    /** Called when a new stroke starts, after strokeY is known. */
    protected void startStroke() {
    }

    @Override
    public void render(AxiomWorldRenderContext rc) {
        RayCaster.RaycastResult hit = raycast();
        if (this.painting) {
            if (Tool.isMouseDown(GLFW.GLFW_MOUSE_BUTTON_RIGHT)) {
                if (hit != null) {
                    this.paint(hit.blockPos());
                }
            } else {
                Canvas canvas = this.canvas();
                if (canvas != null) {
                    this.finishStroke(this.recording(canvas, null), this.reach, Math.max(1, this.radius[0]));
                }
                this.applyChanges(this.historyKey());
                this.reset();
            }
        }
        if (hit != null) {
            Tool.renderRaycastOverlay(rc, hit.blockPos());
        }
        this.frames++;
        if (this.previewDirty && (this.frames % 3 == 0 || !this.painting)) {
            this.rebuildPreview();
        }
        if (!this.preview.isEmpty()) {
            this.preview.render(rc, Vec3.ZERO, 0.85f, 0.25f);
        }
    }

    /** Volume brushes handle vertical strokes independently of the column reach map. */
    protected boolean paintVolume(Canvas canvas, BlockPos centre, int radius) {
        return false;
    }

    private void paint(BlockPos centre) {
        Canvas canvas = this.canvas();
        if (canvas == null) {
            return;
        }
        this.brushY = centre.getY();
        int r = Math.max(1, this.radius[0]);
        if (this.paintVolume(this.recording(canvas, null), centre, r)) {
            return;
        }
        boolean terrain = this.shapesTerrain();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > r) {
                    continue;
                }
                int x = centre.getX() + dx;
                int z = centre.getZ() + dz;
                long key = BlockPos.asLong(x, 0, z);
                double old = this.reach.getOrDefault(key, NO_REACH);
                boolean first = old == NO_REACH;
                // Rebuild only when the brush came noticeably closer
                if (!first && dist > old - 0.75) {
                    continue;
                }
                this.reach.put(key, dist);
                if (terrain) {
                    this.clearColumn(key);
                    LongArrayList written = new LongArrayList();
                    this.shapeColumn(this.recording(canvas, written), x, z, dist, dist / r);
                    if (!written.isEmpty()) {
                        this.columnBlocks.put(key, written);
                    }
                    this.previewDirty = true;
                }
                if (first) {
                    this.touchColumn(this.recording(canvas, null), x, z, dist / r);
                }
            }
        }
    }

    /** Takes the earlier result of a column back out of the changes. */
    private void clearColumn(long key) {
        LongArrayList old = this.columnBlocks.remove(key);
        if (old != null) {
            for (int i = 0; i < old.size(); i++) {
                this.changes.remove(old.getLong(i));
            }
        }
    }

    /** A canvas that writes into the changes, remembers the written blocks and marks the preview. */
    private Canvas recording(Canvas base, LongArrayList written) {
        PaintBrushTool tool = this;
        return new Canvas() {
            @Override
            public BlockState get(int x, int y, int z) {
                return base.get(x, y, z);
            }

            @Override
            public void set(int x, int y, int z, BlockState state) {
                base.set(x, y, z, state);
                if (written != null) {
                    written.add(BlockPos.asLong(x, y, z));
                }
                tool.previewDirty = true;
            }

            @Override
            public int minY() {
                return base.minY();
            }

            @Override
            public int maxY() {
                return base.maxY();
            }
        };
    }

    private void rebuildPreview() {
        this.previewDirty = false;
        this.preview.clear();
        BlockState voidState = Blocks.STRUCTURE_VOID.defaultBlockState();
        for (Long2ObjectMap.Entry<BlockState> entry : this.changes.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            BlockState state = entry.getValue();
            this.preview.addBlock(BlockPos.getX(key), BlockPos.getY(key), BlockPos.getZ(key), state.isAir() ? voidState : state);
        }
    }

    // ---- Helpers for the tools ----

    /** Highest ground in the column near the given height, past plants; MIN_VALUE if none. */
    protected static int groundNear(Canvas canvas, int x, int y, int z, int up, int down) {
        for (int yy = y + up; yy >= y - down; yy--) {
            if (canvas.solid(x, yy, z) && canvas.free(x, yy + 1, z)) {
                return yy;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** The radius slider shared by the brushes. */
    protected boolean radiusSlider() {
        return ImGui.sliderInt(t("brush.radius"), this.radius, 1, 48);
    }

    protected void writeRadius(CompoundTag tag) {
        tag.putInt("Radius", this.radius[0]);
    }

    protected void readRadius(CompoundTag tag, int fallback) {
        this.radius[0] = Math.clamp(tag.getIntOr("Radius", fallback), 1, 48);
    }

    protected void brushHint(String hintKey) {
        ImGui.textWrapped(t(hintKey));
        ImGui.textDisabled(t("brush.hint"));
    }
}
