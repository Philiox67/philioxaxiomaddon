package dev.philiox.axiomaddons.tools;

import com.moulberry.axiom.tools.ToolManager;

/**
 * Adds the addon's tools to Axiom's tool list, after Axiom's own tools.
 */
public final class AddonTools {

    private static boolean registered = false;

    private AddonTools() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        ToolManager.addTool(new TreeTool());
        ToolManager.addTool(new BridgeTool());
        ToolManager.addTool(new ShipTool());
        ToolManager.addTool(new WaveTool());
        ToolManager.addTool(new OceanPainterTool());
        ToolManager.addTool(new WeatheringTool());
        ToolManager.addTool(new RuinTool());
        ToolManager.addTool(new GradientFillTool());
        ToolManager.addTool(new ColorPaletteTool());
        ToolManager.addTool(new BlockDisplayTool());
        ToolManager.addTool(new WeatherTool());
        ToolManager.addTool(new ExplosionTool());
        ToolManager.addTool(new DecayTool());
        ToolManager.addTool(new CaveTool());
        ToolManager.addTool(new CrystalTool());
        ToolManager.addTool(new ForestTool());
        ToolManager.addTool(new VineTool());
        ToolManager.addTool(new RiverTool());
        ToolManager.addTool(new MountainTool());
        ToolManager.addTool(new ErosionTool());
        ToolManager.addTool(new VortexTool());
        ToolManager.addTool(new SkyTool());
        ToolManager.addTool(new PortalTool());
        ToolManager.addTool(new IslandTool());
        ToolManager.addTool(new ImageTool());
        ToolManager.addTool(new FantasyPlantTool());
        ToolManager.addTool(new AsteroidTool());
        ToolManager.addTool(new DungeonTool());
        ToolManager.addTool(new CaveDecoTool());
        ToolManager.addTool(new CoralReefTool());
        ToolManager.addTool(new RoadTool());
        ToolManager.addTool(new RailTool());
        ToolManager.addTool(new CanyonTool());
        ToolManager.addTool(new FarmTool());
        ToolManager.addTool(new SkeletonTool());
        ToolManager.addTool(new ChainBridgeTool());
        ToolManager.addTool(new WorldTreeTool());
        ToolManager.addTool(new CategoryReplaceTool());
        ToolManager.addTool(new ShadowTool());
        ToolManager.addTool(new ClutterBrushTool());
    }

}
