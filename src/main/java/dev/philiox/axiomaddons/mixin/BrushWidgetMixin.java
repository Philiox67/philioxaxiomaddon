package dev.philiox.axiomaddons.mixin;

import com.moulberry.axiom.brush_shapes.BrushShape;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.editor.widgets.BrushWidget;
import dev.philiox.axiomaddons.BrushTips;
import dev.philiox.axiomaddons.ExtraShapes;
import dev.philiox.axiomaddons.ShapePicker;
import dev.philiox.axiomaddons.VoxelBrushShape;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;

/**
 * Adds the addon shapes to Axiom's brush widget, which the Rock tool and every other brush tool (paint, sculpt,
 * smooth, ...) share. Indices after Axiom's 8 brush shapes are addon shapes; radius is the X and Z size, height
 * the Y size. Axiom switches over the shape index and throws for unknown ones, so those places are covered here.
 */
@Mixin(value = BrushWidget.class, remap = false)
public abstract class BrushWidgetMixin {

    @Unique
    private static final String COMBO = "Lcom/moulberry/axiom/editor/ImGuiHelper;combo(Ljava/lang/String;[I[Ljava/lang/String;)Z";
    @Unique
    private static final int AXIOM_BRUSH_SHAPES = 8;
    @Unique
    private static final String TAG = "PhilioxBrushShape";
    @Unique
    private static final String TIP_TAG = "PhilioxBrushTip";

    @Shadow @Final private int[] shape;
    @Shadow @Final private int[] radius;
    @Shadow @Final private int[] height;
    @Shadow private boolean dirty;

    @Unique
    private BrushShape philiox$cached = null;
    @Unique
    private long philiox$cachedKey = Long.MIN_VALUE;
    @Unique
    private int philiox$swapped = -1;

    @Unique
    private boolean philiox$isExtra() {
        return this.shape[0] >= AXIOM_BRUSH_SHAPES && this.shape[0] < AXIOM_BRUSH_SHAPES + ExtraShapes.extraShapeCount();
    }

    /** Brush-only styles (spray, splatter, ...) come after the addon shapes. */
    @Unique
    private boolean philiox$isTip() {
        int first = AXIOM_BRUSH_SHAPES + ExtraShapes.extraShapeCount();
        return this.shape[0] >= first && this.shape[0] < first + BrushTips.count();
    }

    @Unique
    private int philiox$tipIndex() {
        return this.shape[0] - AXIOM_BRUSH_SHAPES - ExtraShapes.extraShapeCount();
    }

    @Unique
    private int philiox$extraIndex() {
        return ExtraShapes.STAR + this.shape[0] - AXIOM_BRUSH_SHAPES;
    }

    @Redirect(method = "displayImgui", at = @At(value = "INVOKE", target = COMBO, ordinal = 0))
    private boolean philiox$shapeCombo(String label, int[] value, String[] names) {
        if (names.length != AXIOM_BRUSH_SHAPES) {
            return ImGuiHelper.combo(label, value, names);
        }
        String[] extra = ExtraShapes.extraShapeNames();
        String[] tips = BrushTips.names();
        String[] all = Arrays.copyOf(names, names.length + extra.length + tips.length);
        System.arraycopy(extra, 0, all, names.length, extra.length);
        System.arraycopy(tips, 0, all, names.length + extra.length, tips.length);
        boolean changed = ShapePicker.drawBrush(value, all);
        if (this.philiox$isExtra() && ExtraShapes.displayOptions(this.philiox$extraIndex())) {
            this.philiox$cachedKey = Long.MIN_VALUE;
            changed = true;
        }
        if (this.philiox$isTip() && BrushTips.displayOptions(this.philiox$tipIndex())) {
            this.philiox$cachedKey = Long.MIN_VALUE;
            changed = true;
        }
        return changed;
    }

    @Inject(method = "hasHeight", at = @At("HEAD"), cancellable = true)
    private static void philiox$hasHeight(int shape, CallbackInfoReturnable<Boolean> cir) {
        if (shape >= AXIOM_BRUSH_SHAPES) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getBrushShape", at = @At("HEAD"), cancellable = true)
    private void philiox$getBrushShape(CallbackInfoReturnable<BrushShape> cir) {
        if (this.philiox$isExtra() || this.philiox$isTip()) {
            this.dirty = false;
            cir.setReturnValue(this.philiox$create(0));
        }
    }

    @Inject(method = "createBrushShapeWithAdditional", at = @At("HEAD"), cancellable = true)
    private void philiox$createWithAdditional(int additional, CallbackInfoReturnable<BrushShape> cir) {
        if (this.philiox$isExtra() || this.philiox$isTip()) {
            cir.setReturnValue(this.philiox$create(additional));
        }
    }

    @Unique
    private BrushShape philiox$create(int additional) {
        boolean tip = this.philiox$isTip();
        int shape = tip ? 1000 + this.philiox$tipIndex() : this.philiox$extraIndex();
        int sizeXZ = this.radius[0] * 2 + 1 + additional * 2;
        int sizeY = this.height[0] * 2 + 1 + additional * 2;
        long key = ((long) shape << 40) | ((long) sizeXZ << 20) | sizeY;
        if (additional == 0 && key == this.philiox$cachedKey && this.philiox$cached != null) {
            return this.philiox$cached;
        }
        ExtraShapes.Voxels voxels = tip ? BrushTips.voxelize(this.philiox$tipIndex(), sizeXZ, sizeY)
            : ExtraShapes.voxelize(shape, sizeXZ, sizeY, sizeXZ);
        BrushShape result = voxels == null ? new VoxelBrushShape(new ExtraShapes.Voxels(0, 0, 0, new java.util.BitSet()))
            : new VoxelBrushShape(voxels);
        if (additional == 0) {
            this.philiox$cached = result;
            this.philiox$cachedKey = key;
        }
        return result;
    }

    @Inject(method = "writeSettings", at = @At("HEAD"))
    private void philiox$writeHead(CompoundTag tag, CallbackInfo ci) {
        if (this.philiox$isExtra() || this.philiox$isTip()) {
            this.philiox$swapped = this.shape[0];
            this.shape[0] = 4; // Ellipsoid: saves radius and height
        }
    }

    @Inject(method = "writeSettings", at = @At("TAIL"))
    private void philiox$writeTail(CompoundTag tag, CallbackInfo ci) {
        if (this.philiox$swapped >= 0) {
            this.shape[0] = this.philiox$swapped;
            this.philiox$swapped = -1;
            if (this.philiox$isTip()) {
                tag.putInt(TIP_TAG, this.philiox$tipIndex());
            } else {
                tag.putInt(TAG, this.shape[0] - AXIOM_BRUSH_SHAPES);
            }
        }
    }

    @Inject(method = "loadSettings", at = @At("TAIL"))
    private void philiox$loadTail(CompoundTag tag, CallbackInfo ci) {
        int extra = tag.getIntOr(TAG, -1);
        if (extra >= 0 && extra < ExtraShapes.extraShapeCount()) {
            this.shape[0] = AXIOM_BRUSH_SHAPES + extra;
            this.philiox$cachedKey = Long.MIN_VALUE;
        }
        int tip = tag.getIntOr(TIP_TAG, -1);
        if (tip >= 0 && tip < BrushTips.count()) {
            this.shape[0] = AXIOM_BRUSH_SHAPES + ExtraShapes.extraShapeCount() + tip;
            this.philiox$cachedKey = Long.MIN_VALUE;
        }
    }

}
