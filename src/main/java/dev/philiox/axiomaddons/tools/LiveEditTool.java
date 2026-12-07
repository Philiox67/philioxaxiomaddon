package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.render.ChunkRenderOverrider;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import com.moulberry.axiom.utils.RegionHelper;
import dev.philiox.axiomaddons.mixin.ChunkRenderOverriderAccessor;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Base for tools that add, replace and remove blocks. The changes are shown in the world itself through Axiom's
 * chunk render overrider, so removed blocks disappear in the preview too. If another tool holds the overrider,
 * the added blocks are shown as a ghost preview instead.
 */
public abstract class LiveEditTool extends AddonTool {

    protected final Long2ObjectOpenHashMap<BlockState> changes = new Long2ObjectOpenHashMap<>();
    private boolean overriding = false;
    protected boolean livePreview = true;

    private String overrideId() {
        return "Philiox " + this.id();
    }

    @Override
    public void reset() {
        super.reset();
        this.releaseOverride();
        this.changes.clear();
    }

    @Override
    public void toolDeselected() {
        this.releaseOverride();
        this.preview.clear();
        this.onDeselected();
    }

    /** Called when the tool is put away; the subclass marks itself dirty so the preview comes back. */
    protected void onDeselected() {
    }

    /** Shows the current changes, after they were computed. */
    protected void showChanges() {
        this.releaseOverride();
        this.preview.clear();
        if (this.changes.isEmpty()) {
            return;
        }
        boolean live = false;
        if (this.livePreview) {
            try {
                if (ChunkRenderOverriderAccessor.philiox$getLockedBy() == null) {
                    ChunkRenderOverrider.acquire(this.overrideId());
                    this.overriding = true;
                    for (Long2ObjectMap.Entry<BlockState> entry : this.changes.long2ObjectEntrySet()) {
                        long key = entry.getLongKey();
                        ChunkRenderOverrider.setBlock(BlockPos.getX(key), BlockPos.getY(key), BlockPos.getZ(key), entry.getValue());
                    }
                    live = true;
                }
            } catch (Throwable e) {
                this.overriding = false;
            }
        }
        if (!live) {
            for (Long2ObjectMap.Entry<BlockState> entry : this.changes.long2ObjectEntrySet()) {
                if (!entry.getValue().isAir()) {
                    long key = entry.getLongKey();
                    this.preview.addBlock(BlockPos.getX(key), BlockPos.getY(key), BlockPos.getZ(key), entry.getValue());
                }
            }
        }
    }

    protected boolean isOverriding() {
        return this.overriding;
    }

    protected void releaseOverride() {
        if (this.overriding) {
            try {
                ChunkRenderOverrider.release(this.overrideId());
            } catch (Throwable ignored) {
                // Already released by Axiom
            }
            this.overriding = false;
        }
    }

    @Override
    protected void renderPreview(AxiomWorldRenderContext rc) {
        if (!this.overriding) {
            super.renderPreview(rc);
        }
    }

    /** Pushes the changes into the world through Axiom's history. */
    protected void applyChanges(String historyKey) {
        this.releaseOverride();
        this.preview.clear();
        if (this.changes.isEmpty()) {
            return;
        }
        ChunkedBlockRegion region = new ChunkedBlockRegion();
        for (Long2ObjectMap.Entry<BlockState> entry : this.changes.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            region.addBlock(BlockPos.getX(key), BlockPos.getY(key), BlockPos.getZ(key), entry.getValue());
        }
        this.changes.clear();
        RegionHelper.pushBlockRegionChange(region, t(historyKey));
    }

    /** A canvas over the client level that writes into {@link #changes}. */
    protected Canvas canvas() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? null : new LevelCanvas(level, this.changes);
    }

    /** Read and write access to blocks for the generators, so they also run without a world in tests. */
    public interface Canvas {
        BlockState get(int x, int y, int z);

        void set(int x, int y, int z, BlockState state);

        int minY();

        int maxY();

        default boolean air(int x, int y, int z) {
            return y >= this.minY() && y <= this.maxY() && this.get(x, y, z).isAir();
        }

        /** Free for a particle: air, or a plant or snow layer that may be replaced. */
        default boolean free(int x, int y, int z) {
            if (y < this.minY() || y > this.maxY()) {
                return false;
            }
            BlockState state = this.get(x, y, z);
            return state.isAir() || (state.canBeReplaced() && state.getFluidState().isEmpty());
        }


        /** Glass and panes do not count, so effect particles are never taken for ground. */
        default boolean solid(int x, int y, int z) {
            BlockState state = this.get(x, y, z);
            return !state.isAir() && !state.canBeReplaced() && state.getFluidState().isEmpty()
                && !(state.getBlock() instanceof net.minecraft.world.level.block.TransparentBlock)
                && !(state.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock);
        }

        default void setIfFree(int x, int y, int z, BlockState state) {
            if (this.free(x, y, z)) {
                this.set(x, y, z, state);
            }
        }
    }

    static final class LevelCanvas implements Canvas {
        private final ClientLevel level;
        private final Long2ObjectOpenHashMap<BlockState> changes;
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        LevelCanvas(ClientLevel level, Long2ObjectOpenHashMap<BlockState> changes) {
            this.level = level;
            this.changes = changes;
        }

        @Override
        public BlockState get(int x, int y, int z) {
            BlockState changed = this.changes.get(BlockPos.asLong(x, y, z));
            if (changed != null) {
                return changed;
            }
            if (y < this.level.getMinY() || y > this.level.getMaxY()) {
                return Blocks.AIR.defaultBlockState();
            }
            return this.level.getBlockState(this.pos.set(x, y, z));
        }

        @Override
        public void set(int x, int y, int z, BlockState state) {
            if (y < this.level.getMinY() || y > this.level.getMaxY()) {
                return;
            }
            this.changes.put(BlockPos.asLong(x, y, z), state);
        }

        @Override
        public int minY() {
            return this.level.getMinY();
        }

        @Override
        public int maxY() {
            return this.level.getMaxY();
        }
    }

}
