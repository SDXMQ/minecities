package com.minecolonies.core.rts;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Keeps zones and buildings connected: a zone picks up a matching hut that was built inside it later (for example
 * through the blueprint preview or by hand), and lets go of a hut that no longer exists.
 */
public final class RtsZoneLinker
{
    private RtsZoneLinker()
    {
    }

    /**
     * Re-links every zone of the colony.
     *
     * @return whether any zone changed.
     */
    public static boolean refresh(@NotNull final ServerLevel level, @NotNull final IColony colony)
    {
        final RtsZoneSavedData data = RtsZoneSavedData.get(level);
        final List<RtsZoneData> zones = data.getZonesForColony(colony.getID());
        if (zones.isEmpty())
        {
            return false;
        }

        final Map<BlockPos, IBuilding> buildings = colony.getServerBuildingManager().getBuildings();
        final Set<BlockPos> taken = new HashSet<>();
        for (final RtsZoneData zone : zones)
        {
            if (zone.linkedBuildingPos() != null && buildings.containsKey(zone.linkedBuildingPos()))
            {
                taken.add(zone.linkedBuildingPos());
            }
        }

        boolean changed = false;
        for (final RtsZoneData zone : zones)
        {
            final BlockPos linked = zone.linkedBuildingPos();
            if (linked != null && buildings.containsKey(linked))
            {
                continue;
            }
            final BlockPos replacement = findMatchingBuilding(zone, buildings, taken);
            if (replacement != null)
            {
                taken.add(replacement);
            }
            if (!Objects.equals(linked, replacement))
            {
                data.putZone(zone.withLinkedBuilding(replacement));
                changed = true;
            }
        }
        return changed;
    }

    @Nullable
    private static BlockPos findMatchingBuilding(@NotNull final RtsZoneData zone, @NotNull final Map<BlockPos, IBuilding> buildings, @NotNull final Set<BlockPos> taken)
    {
        for (final Map.Entry<BlockPos, IBuilding> entry : buildings.entrySet())
        {
            final BlockPos pos = entry.getKey();
            if (!taken.contains(pos) && zone.containsColumn(pos) && entry.getValue().getBuildingType().getBuildingBlock() == zone.type().hutBlock())
            {
                return pos;
            }
        }
        return null;
    }
}
