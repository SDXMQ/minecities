package com.minecolonies.core.rts;

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.management.Manager;
import com.ldtteam.structurize.operations.PlaceStructureOperation;
import com.ldtteam.structurize.placement.StructurePlacer;
import com.ldtteam.structurize.storage.StructurePacks;
import com.ldtteam.structurize.util.PlacementSettings;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.util.BlockPosUtil;
import com.minecolonies.api.util.CreativeBuildingStructureHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Mirror;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Cheats of the sandbox city mode: buildings go up at once, without builders, materials or research.
 */
public final class RtsSandbox
{
    private static final String BLUEPRINT_EXTENSION = ".blueprint";

    private RtsSandbox()
    {
    }

    public static boolean isSandbox(@Nullable final MinecraftServer server)
    {
        final RtsGameSettings settings = RtsCityGame.settings(server);
        return settings != null && settings.mode().isSandbox();
    }

    /**
     * Pastes the building's next level in place right away; the hut picks up the new level once the paste is done.
     *
     * @return false when there is no next level or its blueprint is missing.
     */
    public static boolean buildInstantly(@NotNull final IBuilding building, @Nullable final ServerPlayer player)
    {
        if (!(building.getColony().getWorld() instanceof ServerLevel level))
        {
            return false;
        }
        final int nextLevel = building.getBuildingLevel() + 1;
        final String pack = building.getStructurePack();
        final String path = pathForLevel(building.getBlueprintPath(), nextLevel);
        final Blueprint blueprint = nextLevel > building.getMaxBuildingLevel() ? null : StructurePacks.getBlueprint(pack, path, true);
        if (blueprint == null)
        {
            return false;
        }

        if (building.isPendingConstruction())
        {
            building.removeWorkOrder();
        }
        // Hand the loaded blueprint over directly: a still-loading blueprint would make the paste silently do nothing.
        final PlacementSettings settings = new PlacementSettings(building.isMirrored() ? Mirror.FRONT_BACK : Mirror.NONE,
          BlockPosUtil.getRotationFromRotations(Math.max(0, building.getRotation())));
        final CreativeBuildingStructureHandler structure = new CreativeBuildingStructureHandler(level, building.getPosition(), blueprint, settings, true);
        Manager.addToQueue(new PlaceStructureOperation(new StructurePlacer(structure), player));
        return true;
    }

    /**
     * "fundamentals/builder1.blueprint" at level 3 becomes "fundamentals/builder3.blueprint".
     */
    @NotNull
    static String pathForLevel(@NotNull final String path, final int level)
    {
        String base = path.endsWith(BLUEPRINT_EXTENSION) ? path.substring(0, path.length() - BLUEPRINT_EXTENSION.length()) : path;
        if (!base.isEmpty() && Character.isDigit(base.charAt(base.length() - 1)))
        {
            base = base.substring(0, base.length() - 1);
        }
        return base + level + BLUEPRINT_EXTENSION;
    }
}
