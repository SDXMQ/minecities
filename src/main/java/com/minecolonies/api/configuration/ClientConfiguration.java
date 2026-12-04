package com.minecolonies.api.configuration;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Mod client configuration. Loaded clientside, not synced.
 */
public class ClientConfiguration extends AbstractConfiguration
{
    public final ForgeConfigSpec.BooleanValue citizenVoices;
    public final ForgeConfigSpec.BooleanValue neighborbuildingrendering;
    public final ForgeConfigSpec.IntValue neighborbuildingrange;
    public final ForgeConfigSpec.IntValue buildgogglerange;
    public final ForgeConfigSpec.BooleanValue colonyteamborders;
    public final ForgeConfigSpec.BooleanValue holidayFeatures;
    public final ForgeConfigSpec.BooleanValue showdyetooltips;
    public final ForgeConfigSpec.EnumValue<RtsZonePlacementMode> rtsZonePlacementMode;
    public final ForgeConfigSpec.BooleanValue rtsHybridRightClickModeB;
    public final ForgeConfigSpec.BooleanValue rtsEdgeScroll;
    public final ForgeConfigSpec.BooleanValue rtsShowZoneLabels;

    /**
     * Builds client configuration.
     *
     * @param builder config builder
     */
    protected ClientConfiguration(final ForgeConfigSpec.Builder builder)
    {
        createCategory(builder, "gameplay");
        citizenVoices = defineBoolean(builder, "enablecitizenvoices", true);
        neighborbuildingrendering = defineBoolean(builder, "neighborbuildingrendering", true);
        neighborbuildingrange = defineInteger(builder, "neighborbuildingrange", 4, -2, 16);
        buildgogglerange = defineInteger(builder, "buildgogglerange", 50, 1, 250);
        colonyteamborders = defineBoolean(builder, "colonyteamborders", true);
        holidayFeatures = defineBoolean(builder, "holidayfeatures", true);
        showdyetooltips = defineBoolean(builder, "showdyetooltips", true);
        rtsZonePlacementMode = defineEnum(builder, "rtszoneplacementmode", RtsZonePlacementMode.MODE_A_AUTO_PLACE);
        rtsHybridRightClickModeB = defineBoolean(builder, "rtshybridrightclickmodeb", true);
        rtsEdgeScroll = defineBoolean(builder, "rtsedgescroll", true);
        rtsShowZoneLabels = defineBoolean(builder, "rtsshowzonelabels", true);

        swapToCategory(builder, "pathfinding");

        finishCategory(builder);
    }
}
