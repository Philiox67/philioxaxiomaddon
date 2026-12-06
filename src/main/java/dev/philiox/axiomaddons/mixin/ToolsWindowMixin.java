package dev.philiox.axiomaddons.mixin;

import com.moulberry.axiom.editor.windows.ToolsWindow;
import dev.philiox.axiomaddons.tools.AddonIcons;
import imgui.moulberry92.ImGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Draws the addon's own icons on the tool bar buttons. Axiom uses iconChar as the button label in its icon
 * font; for our marker chars the label becomes invisible and the icon is drawn on top of the button.
 */
@Mixin(value = ToolsWindow.class, remap = false)
public abstract class ToolsWindowMixin {

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Limgui/moulberry92/ImGui;button(Ljava/lang/String;FF)Z"))
    private static boolean philiox$iconButton(String label, float width, float height) {
        if (!AddonIcons.isIcon(label)) {
            return ImGui.button(label, width, height);
        }
        boolean pressed = ImGui.button("##philiox_icon", width, height);
        AddonIcons.draw(label.charAt(0), ImGui.getItemRectMinX(), ImGui.getItemRectMinY(),
            ImGui.getItemRectMaxX(), ImGui.getItemRectMaxY());
        return pressed;
    }

}
