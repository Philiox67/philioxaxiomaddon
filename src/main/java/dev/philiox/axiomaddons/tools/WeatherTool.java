package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.UserAction;
import com.moulberry.axiom.clipboard.Selection;
import com.moulberry.axiom.clipboard.SelectionBuffer;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import imgui.moulberry92.ImGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Frozen weather as glass: mark an object (a cloud, a roof, a cliff) with a selection, and the tool lets rain or
 * snow fall below it, lays snow on top and lets snow spill over the edges, all as glass, glass panes and snow.
 * In effect mode it builds fire, auras, heat, magic, frost, lightning, tornados, clouds, fog or lava around it.
 */
public class WeatherTool extends LiveEditTool {

    private static final String[] MODE_KEYS = {"weather", "effect"};
    private static final String[] COLOUR_KEYS = Fx.colourKeys();
    private static final String[] BELOW_KEYS = {"none", "rain", "snow"};
    private static final String[] RAIN_COLOUR_KEYS = {"clear", "light_blue", "blue", "grey", "mixed"};
    private static final String[] SNOW_COLOUR_KEYS = {"white", "white_clear", "icy"};

    private static final Block[][] RAIN_PANES = {
        {Blocks.GLASS_PANE},
        {Blocks.LIGHT_BLUE_STAINED_GLASS_PANE, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE, Blocks.GLASS_PANE},
        {Blocks.BLUE_STAINED_GLASS_PANE, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE, Blocks.CYAN_STAINED_GLASS_PANE},
        {Blocks.LIGHT_GRAY_STAINED_GLASS_PANE, Blocks.GRAY_STAINED_GLASS_PANE, Blocks.GLASS_PANE},
        {Blocks.LIGHT_BLUE_STAINED_GLASS_PANE, Blocks.GLASS_PANE, Blocks.WHITE_STAINED_GLASS_PANE, Blocks.CYAN_STAINED_GLASS_PANE},
    };
    private static final Block[][] RAIN_BLOCKS = {
        {Blocks.GLASS},
        {Blocks.LIGHT_BLUE_STAINED_GLASS},
        {Blocks.BLUE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS},
        {Blocks.LIGHT_GRAY_STAINED_GLASS, Blocks.GLASS},
        {Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.GLASS, Blocks.CYAN_STAINED_GLASS},
    };
    private static final Block[][] SNOW_PANES = {
        {Blocks.WHITE_STAINED_GLASS_PANE},
        {Blocks.WHITE_STAINED_GLASS_PANE, Blocks.GLASS_PANE},
        {Blocks.WHITE_STAINED_GLASS_PANE, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE},
    };
    private static final Block[][] SNOW_BLOCKS = {
        {Blocks.WHITE_STAINED_GLASS},
        {Blocks.WHITE_STAINED_GLASS, Blocks.GLASS},
        {Blocks.WHITE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.PACKED_ICE},
    };

    private final int[] below = {WeatherGenerator.BELOW_RAIN};
    private final int[] fallDistance = {24};
    private final float[] density = {0.35f};
    private final int[] dropLength = {3};
    private final float[] windX = {0};
    private final float[] windZ = {0};
    private boolean thinOut = true;
    private boolean splashes = true;
    private final float[] dropHeads = {0.25f};
    private final int[] rainColour = {1};

    private boolean snowCover = true;
    private final int[] coverThickness = {3};
    private boolean edgeSnow = true;
    private final float[] edgeAmount = {0.6f};
    private final int[] edgeLength = {12};
    private boolean cornices = true;
    private boolean snowPiles = true;
    private final int[] snowColour = {0};

    private final int[] variant = {1};

    private final int[] mode = {0};
    private final int[] effect = {EffectGenerator.FIRE};
    private final float[] intensity = {0.5f};
    private final int[] effectRadius = {6};
    private final int[] effectHeight = {16};
    private final int[] effectColour = {0};
    private final int[] effectCount = {3};
    private boolean changeSurface = true;
    private boolean stormCloud = false;

    private SelectionBuffer lastSelection = null;
    private boolean dirty = true;
    private boolean tooLarge = false;
    private long lastVolume = 0;
    private int particleCount = 0;

    @Override
    protected String id() {
        return "weather";
    }

    @Override
    public String name() {
        return t("tool.weather");
    }

    @Override
    public char iconChar() {
        return AddonIcons.WEATHER;
    }

    @Override
    public void reset() {
        super.reset();
        this.lastSelection = null;
        this.dirty = true;
    }

    @Override
    protected void onDeselected() {
        this.dirty = true;
    }

    @Override
    public UserAction.ActionResult callAction(UserAction action, Object data) {
        if (action == UserAction.ENTER && !this.changes.isEmpty()) {
            this.apply();
            return UserAction.ActionResult.USED_STOP;
        }
        return UserAction.ActionResult.NOT_HANDLED;
    }

    @Override
    public String listenForEnter() {
        return this.changes.isEmpty() ? null : t("weather.apply");
    }

    private void apply() {
        this.applyChanges(this.mode[0] == 1 ? "history.effect" : "history.weather");
        this.dirty = true;
    }

    @Override
    public void render(AxiomWorldRenderContext rc) {
        SelectionBuffer selection = Selection.getSelectionBuffer();
        if (selection != this.lastSelection) {
            this.lastSelection = selection;
            this.dirty = true;
        }
        if (this.dirty) {
            this.dirty = false;
            this.changes.clear();
            this.compute(selection);
            this.showChanges();
        }
        this.renderPreview(rc);
    }

    private void compute(SelectionBuffer selection) {
        this.tooLarge = false;
        this.particleCount = 0;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || selection == null || selection.isEmpty()) {
            return;
        }
        BlockPos min = selection.min();
        BlockPos max = selection.max();
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        this.lastVolume = volume;
        if (volume > ToolLimits.maxVolume()) {
            this.tooLarge = true;
            return;
        }
        Canvas canvas = this.canvas();
        if (canvas == null) {
            return;
        }
        if (this.mode[0] == 1) {
            EffectGenerator effects = new EffectGenerator();
            effects.effect = this.effect[0];
            effects.intensity = this.intensity[0];
            effects.radius = this.effectRadius[0];
            effects.height = this.effectHeight[0];
            effects.colour = this.effectColour[0];
            effects.count = this.effectCount[0];
            effects.surface = this.changeSurface;
            effects.stormCloud = this.stormCloud;
            effects.windX = this.windX[0];
            effects.windZ = this.windZ[0];
            effects.seed = this.variant[0];
            effects.generate(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ(), selection::contains, canvas);
            this.particleCount = this.changes.size();
            return;
        }

        WeatherGenerator generator = new WeatherGenerator();
        generator.below = this.below[0];
        generator.fallDistance = this.fallDistance[0];
        generator.density = this.density[0];
        generator.dropLength = this.dropLength[0];
        generator.windX = this.windX[0];
        generator.windZ = this.windZ[0];
        generator.thinOut = this.thinOut;
        generator.splashes = this.splashes;
        generator.dropHeads = this.dropHeads[0];
        generator.snowCover = this.snowCover;
        generator.coverThickness = this.coverThickness[0];
        generator.edgeSnow = this.edgeSnow;
        generator.edgeAmount = this.edgeAmount[0];
        generator.edgeLength = this.edgeLength[0];
        generator.cornices = this.cornices;
        generator.snowPiles = this.snowPiles;
        generator.seed = this.variant[0];

        WeatherGenerator.World world = new WeatherGenerator.World() {
            @Override
            public boolean object(int x, int y, int z) {
                return selection.contains(x, y, z) && !canvas.get(x, y, z).isAir();
            }

            @Override
            public boolean air(int x, int y, int z) {
                return canvas.air(x, y, z);
            }
        };
        int rainColour = Math.clamp(this.rainColour[0], 0, RAIN_PANES.length - 1);
        int snowColour = Math.clamp(this.snowColour[0], 0, SNOW_PANES.length - 1);
        generator.generate(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ(), world, (x, y, z, particle, layers) -> {
            int hash = hash(x, y, z, this.variant[0]);
            BlockState state = switch (particle) {
                case RAIN_PANE, SPLASH -> pick(RAIN_PANES[rainColour], hash);
                case RAIN_BLOCK -> pick(RAIN_BLOCKS[rainColour], hash);
                case FLAKE_PANE, SNOW_PANE -> pick(SNOW_PANES[snowColour], hash);
                case FLAKE_BLOCK, SNOW_GLASS -> pick(SNOW_BLOCKS[snowColour], hash);
                case SNOW_CHUNK, CORNICE -> Blocks.SNOW_BLOCK.defaultBlockState();
                case SNOW_LAYER -> Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.clamp(layers, 1, 8));
            };
            canvas.set(x, y, z, state);
            this.particleCount++;
        });
    }

    private static BlockState pick(Block[] blocks, int hash) {
        // Panes keep their default, unconnected state: a thin upright post, like a falling streak
        return blocks[Math.floorMod(hash, blocks.length)].defaultBlockState();
    }

    private static int hash(int x, int y, int z, int seed) {
        int h = x * 73856093 ^ y * 19349663 ^ z * 83492791 ^ seed * 668265263;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        return h ^ (h >>> 15);
    }

    @Override
    public void displayImguiOptions() {
        ImGuiHelper.separatorWithText(this.name());
        boolean changed = TreeTool.combo("weather.mode", this.mode, MODE_KEYS, "weather.mode.");
        if (this.mode[0] == 1) {
            changed |= this.effectOptions();
        } else {
            changed |= this.weatherOptions();
        }
        changed |= dev.philiox.axiomaddons.Dice.slider(t("weather.variant"), this.variant, 1, 99);
        if (ImGui.checkbox(t("live.preview"), this.livePreview)) {
            this.livePreview = !this.livePreview;
            changed = true;
        }
        if (changed) {
            this.dirty = true;
        }

        if (this.tooLarge) {
            if (ToolLimits.tooLargeUi(this.lastVolume)) {
                this.dirty = true;
            }
        } else if (this.lastSelection == null || this.lastSelection.isEmpty()) {
            ImGui.textWrapped(t(this.mode[0] == 1 ? "effect.hint" : "weather.hint"));
        } else {
            ImGui.text(t("weather.count", this.particleCount));
            if (ImGui.button(t("weather.apply"))) {
                this.apply();
            }
            ImGui.sameLine();
            if (ImGui.button(t("gradient.refresh"))) {
                this.dirty = true;
            }
        }
    }

    private boolean effectOptions() {
        int e = this.effect[0];
        boolean changed = TreeTool.combo("effect.type", this.effect, EffectGenerator.KEYS, "effect.type.");
        ImGui.textWrapped(t("effect.info." + EffectGenerator.KEYS[Math.clamp(e, 0, EffectGenerator.KEYS.length - 1)]));
        changed |= ImGui.sliderFloat(t("effect.intensity"), this.intensity, 0.05f, 1.0f, "%.2f");
        if (EffectGenerator.usesRadius(e)) {
            changed |= ImGui.sliderInt(t(e == EffectGenerator.LAVA ? "effect.width" : "effect.radius"), this.effectRadius, 1, 24);
        }
        if (e != EffectGenerator.TORNADO && e != EffectGenerator.CLOUD) {
            changed |= ImGui.sliderInt(t(e == EffectGenerator.LAVA ? "effect.length" : e == EffectGenerator.FOG ? "effect.fog_height" : "effect.height"), this.effectHeight, 2, 64);
        }
        if (EffectGenerator.usesCount(e)) {
            changed |= ImGui.sliderInt(t("effect.count." + EffectGenerator.KEYS[e]), this.effectCount, 1, 12);
        }
        if (EffectGenerator.usesColour(e)) {
            changed |= TreeTool.combo("effect.colour", this.effectColour, COLOUR_KEYS, "colour.");
        }
        if (EffectGenerator.usesSurface(e) && ImGui.checkbox(t("effect.surface"), this.changeSurface)) {
            this.changeSurface = !this.changeSurface;
            changed = true;
        }
        if (e == EffectGenerator.CLOUD && ImGui.checkbox(t("effect.storm_cloud"), this.stormCloud)) {
            this.stormCloud = !this.stormCloud;
            changed = true;
        }
        if (e == EffectGenerator.FIRE || e == EffectGenerator.LAVA || e == EffectGenerator.LIGHTNING) {
            changed |= ImGui.sliderFloat(t("weather.wind_x"), this.windX, -1.0f, 1.0f, "%.2f");
            changed |= ImGui.sliderFloat(t("weather.wind_z"), this.windZ, -1.0f, 1.0f, "%.2f");
        }
        return changed;
    }

    private boolean weatherOptions() {
        boolean changed = false;

        ImGuiHelper.separatorWithText(t("weather.section.below"));
        changed |= TreeTool.combo("weather.below", this.below, BELOW_KEYS, "weather.below.");
        if (this.below[0] != WeatherGenerator.BELOW_NONE) {
            changed |= ImGui.sliderInt(t("weather.fall_distance"), this.fallDistance, 2, 96);
            changed |= ImGui.sliderFloat(t("weather.density"), this.density, 0.02f, 1.0f, "%.2f");
            if (this.below[0] == WeatherGenerator.BELOW_RAIN) {
                changed |= ImGui.sliderInt(t("weather.drop_length"), this.dropLength, 1, 8);
                changed |= ImGui.sliderFloat(t("weather.drop_heads"), this.dropHeads, 0.0f, 1.0f, "%.2f");
                changed |= TreeTool.combo("weather.rain_colour", this.rainColour, RAIN_COLOUR_KEYS, "weather.rain_colour.");
                if (ImGui.checkbox(t("weather.splashes"), this.splashes)) {
                    this.splashes = !this.splashes;
                    changed = true;
                }
            }
            changed |= ImGui.sliderFloat(t("weather.wind_x"), this.windX, -1.0f, 1.0f, "%.2f");
            changed |= ImGui.sliderFloat(t("weather.wind_z"), this.windZ, -1.0f, 1.0f, "%.2f");
            if (ImGui.checkbox(t("weather.thin_out"), this.thinOut)) {
                this.thinOut = !this.thinOut;
                changed = true;
            }
        }

        ImGuiHelper.separatorWithText(t("weather.section.top"));
        if (ImGui.checkbox(t("weather.snow_cover"), this.snowCover)) {
            this.snowCover = !this.snowCover;
            changed = true;
        }
        if (this.snowCover) {
            changed |= ImGui.sliderInt(t("weather.cover_thickness"), this.coverThickness, 1, 8);
        }
        if (ImGui.checkbox(t("weather.edge_snow"), this.edgeSnow)) {
            this.edgeSnow = !this.edgeSnow;
            changed = true;
        }
        if (this.edgeSnow) {
            changed |= ImGui.sliderFloat(t("weather.edge_amount"), this.edgeAmount, 0.05f, 1.0f, "%.2f");
            changed |= ImGui.sliderInt(t("weather.edge_length"), this.edgeLength, 2, 48);
            if (ImGui.checkbox(t("weather.cornices"), this.cornices)) {
                this.cornices = !this.cornices;
                changed = true;
            }
            if (ImGui.checkbox(t("weather.snow_piles"), this.snowPiles)) {
                this.snowPiles = !this.snowPiles;
                changed = true;
            }
        }
        if (this.edgeSnow || this.below[0] == WeatherGenerator.BELOW_SNOW) {
            changed |= TreeTool.combo("weather.snow_colour", this.snowColour, SNOW_COLOUR_KEYS, "weather.snow_colour.");
        }

        ImGui.separator();
        return changed;
    }

    @Override
    public void writeSettings(CompoundTag tag) {
        tag.putInt("Below", this.below[0]);
        tag.putInt("FallDistance", this.fallDistance[0]);
        tag.putFloat("Density", this.density[0]);
        tag.putInt("DropLength", this.dropLength[0]);
        tag.putFloat("WindX", this.windX[0]);
        tag.putFloat("WindZ", this.windZ[0]);
        tag.putBoolean("ThinOut", this.thinOut);
        tag.putBoolean("Splashes", this.splashes);
        tag.putFloat("DropHeads", this.dropHeads[0]);
        tag.putInt("RainColour", this.rainColour[0]);
        tag.putBoolean("SnowCover", this.snowCover);
        tag.putInt("CoverThickness", this.coverThickness[0]);
        tag.putBoolean("EdgeSnow", this.edgeSnow);
        tag.putFloat("EdgeAmount", this.edgeAmount[0]);
        tag.putInt("EdgeLength", this.edgeLength[0]);
        tag.putBoolean("Cornices", this.cornices);
        tag.putBoolean("SnowPiles", this.snowPiles);
        tag.putInt("SnowColour", this.snowColour[0]);
        tag.putInt("Variant", this.variant[0]);
        tag.putInt("Mode", this.mode[0]);
        tag.putInt("Effect", this.effect[0]);
        tag.putFloat("Intensity", this.intensity[0]);
        tag.putInt("EffectRadius", this.effectRadius[0]);
        tag.putInt("EffectHeight", this.effectHeight[0]);
        tag.putInt("EffectColour", this.effectColour[0]);
        tag.putInt("EffectCount", this.effectCount[0]);
        tag.putBoolean("ChangeSurface", this.changeSurface);
        tag.putBoolean("StormCloud", this.stormCloud);
        tag.putBoolean("LivePreview", this.livePreview);
    }

    @Override
    public void loadSettings(CompoundTag tag) {
        this.below[0] = Math.clamp(tag.getIntOr("Below", WeatherGenerator.BELOW_RAIN), 0, BELOW_KEYS.length - 1);
        this.fallDistance[0] = Math.clamp(tag.getIntOr("FallDistance", 24), 2, 96);
        this.density[0] = tag.getFloatOr("Density", 0.35f);
        this.dropLength[0] = Math.clamp(tag.getIntOr("DropLength", 3), 1, 8);
        this.windX[0] = tag.getFloatOr("WindX", 0);
        this.windZ[0] = tag.getFloatOr("WindZ", 0);
        this.thinOut = tag.getBooleanOr("ThinOut", true);
        this.splashes = tag.getBooleanOr("Splashes", true);
        this.dropHeads[0] = tag.getFloatOr("DropHeads", 0.25f);
        this.rainColour[0] = Math.clamp(tag.getIntOr("RainColour", 1), 0, RAIN_COLOUR_KEYS.length - 1);
        this.snowCover = tag.getBooleanOr("SnowCover", true);
        this.coverThickness[0] = Math.clamp(tag.getIntOr("CoverThickness", 3), 1, 8);
        this.edgeSnow = tag.getBooleanOr("EdgeSnow", true);
        this.edgeAmount[0] = tag.getFloatOr("EdgeAmount", 0.6f);
        this.edgeLength[0] = Math.clamp(tag.getIntOr("EdgeLength", 12), 2, 48);
        this.cornices = tag.getBooleanOr("Cornices", true);
        this.snowPiles = tag.getBooleanOr("SnowPiles", true);
        this.snowColour[0] = Math.clamp(tag.getIntOr("SnowColour", 0), 0, SNOW_COLOUR_KEYS.length - 1);
        this.variant[0] = Math.clamp(tag.getIntOr("Variant", 1), 1, 99);
        this.mode[0] = Math.clamp(tag.getIntOr("Mode", 0), 0, MODE_KEYS.length - 1);
        this.effect[0] = Math.clamp(tag.getIntOr("Effect", 0), 0, EffectGenerator.KEYS.length - 1);
        this.intensity[0] = tag.getFloatOr("Intensity", 0.5f);
        this.effectRadius[0] = Math.clamp(tag.getIntOr("EffectRadius", 6), 1, 24);
        this.effectHeight[0] = Math.clamp(tag.getIntOr("EffectHeight", 16), 2, 64);
        this.effectColour[0] = Math.clamp(tag.getIntOr("EffectColour", 0), 0, COLOUR_KEYS.length - 1);
        this.effectCount[0] = Math.clamp(tag.getIntOr("EffectCount", 3), 1, 12);
        this.changeSurface = tag.getBooleanOr("ChangeSurface", true);
        this.stormCloud = tag.getBooleanOr("StormCloud", false);
        this.livePreview = tag.getBooleanOr("LivePreview", true);
        this.dirty = true;
    }

}
