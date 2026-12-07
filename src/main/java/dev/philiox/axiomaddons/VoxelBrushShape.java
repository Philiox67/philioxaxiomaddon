package dev.philiox.axiomaddons;

import com.moulberry.axiom.brush_shapes.BrushShape;
import com.moulberry.axiom.utils.Box;

/** Brush shape from a voxel grid; the distance is an ellipsoid estimate, 1 at the edge of the box. */
public final class VoxelBrushShape implements BrushShape {
    private final ExtraShapes.Voxels voxels;
    private final float invX, invY, invZ;
    private final Box box;

    public VoxelBrushShape(ExtraShapes.Voxels voxels) {
        this.voxels = voxels;
        this.invX = 1f / Math.max(1, voxels.extentX() * voxels.extentX());
        this.invY = 1f / Math.max(1, voxels.extentY() * voxels.extentY());
        this.invZ = 1f / Math.max(1, voxels.extentZ() * voxels.extentZ());
        this.box = new Box(-voxels.extentX(), -voxels.extentY(), -voxels.extentZ(), voxels.extentX(), voxels.extentY(), voxels.extentZ());
    }

    @Override
    public boolean isInsideShape(int x, int y, int z) {
        return this.voxels.contains(x, y, z);
    }

    @Override
    public float sdfSq(int x, int y, int z) {
        float d = x * x * this.invX + y * y * this.invY + z * z * this.invZ;
        return this.voxels.contains(x, y, z) ? Math.min(d, 1f) : Math.max(d, 1.0001f);
    }

    @Override
    public Box boundingBox() {
        return this.box;
    }
}
