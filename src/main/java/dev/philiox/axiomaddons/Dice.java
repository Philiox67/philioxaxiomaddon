package dev.philiox.axiomaddons;

import imgui.moulberry92.ImGui;
import net.minecraft.client.resources.language.I18n;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;

/**
 * The variant slider with a dice button next to it: "Roll" picks a new random variant, "Back" returns to the
 * variants rolled before, one step per click. Every slider (identified by its value array) keeps its own history.
 */
public final class Dice {

    private static final int HISTORY = 32;
    private static final Map<int[], ArrayDeque<Integer>> HISTORIES = new IdentityHashMap<>();
    private static final Random RANDOM = new Random();

    private Dice() {
    }

    /** Slider, roll and back buttons; true if the value changed. */
    public static boolean slider(String label, int[] value, int min, int max) {
        boolean changed = ImGui.sliderInt(label, value, min, max);
        String id = "##philiox_dice_" + System.identityHashCode(value);
        ImGui.sameLine();
        if (ImGui.button(I18n.get("philioxaxiomaddons.dice.roll") + id)) {
            roll(value, min, max);
            changed = true;
        }
        if (ImGui.isItemHovered()) {
            ImGui.setTooltip(I18n.get("philioxaxiomaddons.dice.roll_tooltip"));
        }
        ArrayDeque<Integer> history = HISTORIES.get(value);
        if (history != null && !history.isEmpty()) {
            ImGui.sameLine();
            if (ImGui.button(I18n.get("philioxaxiomaddons.dice.back") + id + "_back")) {
                value[0] = Math.clamp(history.pop(), min, max);
                changed = true;
            }
            if (ImGui.isItemHovered()) {
                ImGui.setTooltip(I18n.get("philioxaxiomaddons.dice.back_tooltip", history.size() + 1));
            }
        }
        return changed;
    }

    /** A new random value, never the current one; the old one goes into the history. */
    public static void roll(int[] value, int min, int max) {
        if (max <= min) {
            return;
        }
        ArrayDeque<Integer> history = HISTORIES.computeIfAbsent(value, key -> new ArrayDeque<>());
        history.push(value[0]);
        while (history.size() > HISTORY) {
            history.removeLast();
        }
        int next = min + RANDOM.nextInt(max - min);
        if (next >= value[0]) {
            next++;
        }
        value[0] = Math.clamp(next, min, max);
    }

}
