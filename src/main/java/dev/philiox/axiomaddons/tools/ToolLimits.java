package dev.philiox.axiomaddons.tools;

import dev.philiox.axiomaddons.PhilioxConfig;
import imgui.moulberry92.ImGui;
import net.minecraft.client.resources.language.I18n;

/**
 * The largest selection the selection based tools work on, shared by all of them and saved in the config.
 * When a selection is too large the tool shows the message with a slider to raise the limit right there.
 */
public final class ToolLimits {

    public static final int MIN_MILLIONS = 1;
    public static final int MAX_MILLIONS = 500;

    private static final int[] SLIDER = {0};
    private static boolean dragging = false;

    private ToolLimits() {
    }

    public static long maxVolume() {
        return PhilioxConfig.getMaxVolumeMillions() * 1_000_000L;
    }

    public static long volume(net.minecraft.core.BlockPos min, net.minecraft.core.BlockPos max) {
        return (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
    }

    /**
     * Shows that the selection is too large, with the limit slider.
     * @return whether the limit changed and the tool should try again
     */
    public static boolean tooLargeUi(long volume) {
        int millions = PhilioxConfig.getMaxVolumeMillions();
        ImGui.textWrapped(I18n.get("philioxaxiomaddons.limit.too_large", millions, (volume + 999_999) / 1_000_000));
        return slider();
    }

    /** The limit slider alone; returns true once the slider is released with a new value. */
    public static boolean slider() {
        if (!dragging) {
            SLIDER[0] = PhilioxConfig.getMaxVolumeMillions();
        }
        ImGui.sliderInt(I18n.get("philioxaxiomaddons.limit.slider"), SLIDER, MIN_MILLIONS, MAX_MILLIONS);
        dragging = ImGui.isItemActive();
        // Saved and applied once the slider is let go, not on every frame while dragging
        if (!dragging && SLIDER[0] != PhilioxConfig.getMaxVolumeMillions()) {
            PhilioxConfig.setMaxVolumeMillions(SLIDER[0]);
            return true;
        }
        return false;
    }
}
