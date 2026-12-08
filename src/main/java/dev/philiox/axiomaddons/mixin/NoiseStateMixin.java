package dev.philiox.axiomaddons.mixin;

import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.noise.NoiseInterface;
import com.moulberry.axiom.tools.noise_painter.NoiseState;
import dev.philiox.axiomaddons.ExtraNoises;
import imgui.moulberry92.type.ImString;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the noises of {@link ExtraNoises} to Axiom's Noise Painter: the names go behind Axiom's six in the noise
 * dropdown, and for those indices the noise is built here, because Axiom throws for an index it does not know.
 */
@Mixin(value = NoiseState.class, remap = false)
public abstract class NoiseStateMixin {

    @Shadow private NoiseInterface currentNoise;
    @Shadow @Final private int[] noiseType;
    @Shadow @Final private ImString noiseSeed;
    @Shadow @Final private int[] octaves;
    @Shadow @Final private float[] lacunarity;
    @Shadow @Final private float[] gain;
    @Shadow @Final private static int DEFAULT_RANDOM_VALUE;

    @ModifyArg(method = "displayImguiOptions", at = @At(value = "INVOKE",
        target = "Lcom/moulberry/axiom/editor/ImGuiHelper;combo(Ljava/lang/String;[I[Ljava/lang/String;)Z", ordinal = 0), index = 2)
    private String[] philiox$appendNoises(String[] names) {
        return ExtraNoises.appendNames(names);
    }

    @Inject(method = "updateNoise", at = @At("HEAD"), cancellable = true)
    private void philiox$extraNoise(CallbackInfo ci) {
        int type = this.noiseType[0];
        if (!ExtraNoises.isExtra(type)) {
            return;
        }
        // Same seed rule as Axiom: a number is used as it is, any other text is hashed, empty means random
        String text = ImGuiHelper.getString(this.noiseSeed).trim();
        int seed;
        if (text.isEmpty()) {
            seed = DEFAULT_RANDOM_VALUE;
        } else {
            try {
                seed = Integer.parseInt(text);
            } catch (NumberFormatException e) {
                seed = 0;
                for (char c : text.toCharArray()) {
                    seed = 31 * seed + c;
                }
            }
        }
        this.currentNoise = ExtraNoises.create(type, seed, this.octaves[0], this.lacunarity[0], this.gain[0]);
        ci.cancel();
    }
}
