package com.minecolonies.core.rts;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.configuration.RtsZonePlacementMode;
import com.minecolonies.core.MineColonies;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Authoritative server logic for creating and removing zones. Every request coming from a client is validated here:
 * distance, size, colony ownership, permissions, overlap and per-colony limits.
 */
public final class RtsZoneService
{
    /**
     * Maximum distance between the player and a zone corner. The RTS camera cannot pan further than this.
     */
    public static final double MAX_INTERACTION_DISTANCE = 320.0D;

    private RtsZoneService()
    {
    }

    /**
     * Creates a zone from a drag and, in Mode A, places or links its hut.
     */
    public static void createZone(
      @NotNull final ServerPlayer player,
      @NotNull final BlockPos anchor,
      @NotNull final BlockPos corner,
      @NotNull final RtsZoneType type,
      @NotNull final RtsZonePlacementMode placementMode)
    {
        if (!(player.level() instanceof ServerLevel level) || !isWithinReach(player, anchor) || !isWithinReach(player, corner) || !RtsPlayerSessions.tryAct(player))
        {
            return;
        }

        final BoundingBox box = RtsZoneBounds.fromDrag(anchor, corner, level.getMinBuildHeight(), level.getMaxBuildHeight());
        if (!RtsZoneBounds.isLargeEnough(box))
        {
            RtsFeedback.warning(player, Component.translatable("minecolonies.rts.zone.too_small", RtsZoneBounds.MIN_EDGE));
            return;
        }

        final IColony colony = IColonyManager.getInstance().getColonyByPosFromWorld(level, box.getCenter());
        if (colony == null)
        {
            RtsFeedback.error(player, Component.translatable("minecolonies.rts.zone.outside_colony"));
            return;
        }
        if (!colony.getPermissions().hasPermission(player, Action.MANAGE_HUTS))
        {
            RtsFeedback.error(player, Component.translatable("minecolonies.rts.no_permission"));
            return;
        }

        final RtsZoneSavedData zones = RtsZoneSavedData.get(level);
        final List<RtsZoneData> overlapping = zones.getZonesOverlapping(box);
        if (!overlapping.isEmpty())
        {
            RtsFeedback.error(player, Component.translatable("minecolonies.rts.zone.overlap", overlapping.get(0).type().displayName()));
            return;
        }

        final int limit = MineColonies.getConfig().getServer().rtsMaxZonesPerColony.get();
        if (zones.countZonesForColony(colony.getID()) >= limit)
        {
            RtsFeedback.error(player, Component.translatable("minecolonies.rts.zone.limit", limit));
            return;
        }

        RtsBuildingPlacer.Outcome outcome = new RtsBuildingPlacer.Outcome(null, null);
        if (placementMode == RtsZonePlacementMode.MODE_A_AUTO_PLACE)
        {
            outcome = RtsBuildingPlacer.placeOrLink(level, player, colony, type, box);
        }

        final RtsZoneData zone = RtsZoneData.create(colony.getID(), type, box, outcome.linkedBuildingPos());
        zones.putZone(zone);
        RtsPlayerSessions.rememberCreatedZone(player, zone.id());

        if (outcome.notice() != null)
        {
            RtsFeedback.warning(player, outcome.notice());
        }
        else
        {
            RtsFeedback.success(player, Component.translatable("minecolonies.rts.zone.created", type.displayName(), box.getXSpan(), box.getZSpan()));
        }
        RtsSnapshotService.syncNow(level, player);
    }

    /**
     * Removes every zone the player is allowed to manage that overlaps the dragged area.
     */
    public static void removeZonesInArea(@NotNull final ServerPlayer player, @NotNull final BlockPos anchor, @NotNull final BlockPos corner)
    {
        if (!(player.level() instanceof ServerLevel level) || !isWithinReach(player, anchor) || !isWithinReach(player, corner) || !RtsPlayerSessions.tryAct(player))
        {
            return;
        }

        final BoundingBox area = RtsZoneBounds.fromDrag(anchor, corner, level.getMinBuildHeight(), level.getMaxBuildHeight());
        int removed = 0;
        int denied = 0;
        for (final RtsZoneData zone : RtsZoneSavedData.get(level).getZonesOverlapping(area))
        {
            if (removeZone(level, player, zone))
            {
                removed++;
            }
            else
            {
                denied++;
            }
        }

        if (removed > 0)
        {
            RtsFeedback.info(player, Component.translatable("minecolonies.rts.zone.removed", removed));
        }
        else if (denied > 0)
        {
            RtsFeedback.error(player, Component.translatable("minecolonies.rts.no_permission"));
        }
        else
        {
            RtsFeedback.warning(player, Component.translatable("minecolonies.rts.zone.none_in_area"));
        }
        RtsSnapshotService.syncNow(level, player);
    }

    /**
     * Removes the most recent zone the player created this session.
     */
    public static void undoLastZone(@NotNull final ServerPlayer player)
    {
        if (!(player.level() instanceof ServerLevel level) || !RtsPlayerSessions.tryAct(player))
        {
            return;
        }

        final RtsZoneSavedData zones = RtsZoneSavedData.get(level);
        UUID zoneId;
        while ((zoneId = RtsPlayerSessions.popCreatedZone(player)) != null)
        {
            final Optional<RtsZoneData> zone = zones.getZone(zoneId);
            if (zone.isPresent())
            {
                if (removeZone(level, player, zone.get()))
                {
                    RtsFeedback.info(player, Component.translatable("minecolonies.rts.zone.undone", zone.get().type().displayName()));
                    RtsSnapshotService.syncNow(level, player);
                }
                return;
            }
        }
        RtsFeedback.warning(player, Component.translatable("minecolonies.rts.zone.nothing_to_undo"));
    }

    /**
     * Removes a single zone if the player may manage its colony. Unbuilt placeholder huts of the zone are removed too.
     *
     * @return true if the zone was removed.
     */
    private static boolean removeZone(@NotNull final ServerLevel level, @NotNull final ServerPlayer player, @NotNull final RtsZoneData zone)
    {
        final IColony colony = IColonyManager.getInstance().getColonyByWorld(zone.colonyId(), level);
        if (colony != null && !colony.getPermissions().hasPermission(player, Action.MANAGE_HUTS))
        {
            return false;
        }

        if (colony != null && zone.linkedBuildingPos() != null)
        {
            RtsBuildingPlacer.removeUnbuiltHut(level, player, colony, zone.linkedBuildingPos());
        }
        return RtsZoneSavedData.get(level).removeZone(zone.id());
    }

    private static boolean isWithinReach(@NotNull final ServerPlayer player, @Nullable final BlockPos pos)
    {
        return pos != null && player.position().distanceToSqr(pos.getX() + 0.5D, player.getY(), pos.getZ() + 0.5D) <= MAX_INTERACTION_DISTANCE * MAX_INTERACTION_DISTANCE;
    }
}
