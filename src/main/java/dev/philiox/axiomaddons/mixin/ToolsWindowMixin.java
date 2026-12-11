package dev.philiox.axiomaddons.mixin;

import com.moulberry.axiom.AxiomClient;
import com.moulberry.axiom.editor.windows.ToolsWindow;
import com.moulberry.axiom.tools.Tool;
import com.moulberry.axiom.tools.ToolManager;
import dev.philiox.axiomaddons.tools.AddonIcons;
import imgui.moulberry92.ImGui;
import imgui.moulberry92.flag.ImGuiInputTextFlags;
import imgui.moulberry92.type.ImString;
import net.minecraft.client.resources.language.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Locale;

/**
 * Draws the addon's own icons on the tool bar buttons. Axiom uses iconChar as the button label in its icon
 * font; for our marker chars the label becomes invisible and the icon is drawn on top of the button.
 * Also adds a search field above the buttons: while it has text, the window lists the matching tools by name
 * instead of the button grid.
 */
@Mixin(value = ToolsWindow.class, remap = false)
public abstract class ToolsWindowMixin {

    @Unique
    private static final ImString philiox$search = new ImString(64);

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

    /** Right after the window opened, before Axiom measures where the button grid starts. */
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Limgui/moulberry92/ImGui;getWindowSizeX()F", ordinal = 0))
    private static void philiox$searchField(CallbackInfo ci) {
        ImGui.setNextItemWidth(-1);
        boolean enter = ImGui.inputTextWithHint("##philiox_tool_search", I18n.get("philioxaxiomaddons.tool_search.hint"),
            philiox$search, ImGuiInputTextFlags.EnterReturnsTrue);
        String query = philiox$search.get().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return;
        }
        List<Tool> tools = ToolManager.getTools();
        int current = ToolManager.isToolActive() ? ToolManager.getCurrentToolIndex() : -1;
        int found = 0;
        for (int i = 0; i < tools.size(); i++) {
            Tool tool = tools.get(i);
            String name = tool.name();
            if (name == null || !name.toLowerCase(Locale.ROOT).contains(query)
                || !AxiomClient.hasPermissions(tool.requiredPermissions())) {
                continue;
            }
            ImGui.pushID(9100 + i);
            boolean clicked = ImGui.selectable(name, i == current);
            ImGui.popID();
            // Enter picks the first match
            if (clicked || (enter && found == 0)) {
                ToolManager.setCurrentToolIndex(i);
                ToolManager.setToolSelected(true);
                philiox$search.set("");
                return;
            }
            found++;
        }
        if (found == 0) {
            ImGui.textDisabled(I18n.get("philioxaxiomaddons.tool_search.none"));
        }
    }

    /** The button grid loops over the tool list; while searching it sees an empty list and draws nothing. */
    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/List;size()I", ordinal = 1))
    private static int philiox$hideGridWhileSearching(List<?> list) {
        return philiox$search.get().isBlank() ? list.size() : 0;
    }

}
