package com.minecolonies.core.rts;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.Network;
import com.minecolonies.core.network.messages.client.RtsSyncMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds {@link RtsColonySnapshot}s and sends them to players in RTS mode. Snapshots are computed once per colony per
 * sync, and only for colonies the receiving player may access.
 */
public final class RtsSnapshotService
{
    /**
     * Ticks between two container scans of the same storage zones, unless the zones change.
     */
    private static final long CONTAINER_CACHE_TICKS = 100L;

    /**
     * Cached container positions of each colony's storage zones.
     */
    private static final Map<Integer, ContainerCache> CONTAINER_CACHE = new HashMap<>();

    private record ContainerCache(long zoneRevision, long scannedAt, List<BlockPos> containers)
    {
    }

    private RtsSnapshotService()
    {
    }

    /**
     * Sends a fresh snapshot to every RTS-mode player of the level.
     */
    public static void syncAll(@NotNull final ServerLevel level)
    {
        final Map<Integer, RtsColonySnapshot> computed = new HashMap<>();
        for (final ServerPlayer player : level.players())
        {
            if (RtsPlayerSessions.isRtsActive(player))
            {
                final IColony colony = resolveManagedColony(level, player);
                final RtsColonySnapshot snapshot = colony == null ? RtsColonySnapshot.EMPTY : computed.computeIfAbsent(colony.getID(), id -> build(level, colony));
                send(player, snapshot);
            }
        }
    }

    /**
     * Immediately sends a fresh snapshot to one player, e.g. after an action so the HUD reacts without delay.
     */
    public static void syncNow(@NotNull final ServerLevel level, @NotNull final ServerPlayer player)
    {
        if (RtsPlayerSessions.isRtsActive(player))
        {
            final IColony colony = resolveManagedColony(level, player);
            send(player, colony == null ? RtsColonySnapshot.EMPTY : build(level, colony));
        }
    }

    /**
     * The colony a player manages in RTS mode: the one they stand in if they may access it, otherwise the one they own.
     */
    @Nullable
    public static IColony resolveManagedColony(@NotNull final ServerLevel level, @NotNull final ServerPlayer player)
    {
        final IColony here = IColonyManager.getInstance().getColonyByPosFromWorld(level, player.blockPosition());
        if (here != null && here.getPermissions().hasPermission(player, Action.ACCESS_HUTS))
        {
            return here;
        }
        return IColonyManager.getInstance().getIColonyByOwner(level, player);
    }

    @NotNull
    public static RtsColonySnapshot build(@NotNull final ServerLevel level, @NotNull final IColony colony)
    {
        final RtsZoneSavedData zoneData = RtsZoneSavedData.get(level);
        final List<RtsZoneData> zones = zoneData.getZonesForColony(colony.getID());

        int idle = 0;
        for (final ICitizenData citizen : colony.getCitizenManager().getCitizens())
        {
            if (citizen.getJob() == null || citizen.isIdleAtJob())
            {
                idle++;
            }
        }

        return new RtsColonySnapshot(
          colony.getID(),
          colony.getName(),
          RtsResourceCounter.count(level, colony, storageContainers(level, colony.getID(), zones, zoneData.getRevision())),
          colony.getCitizenManager().getCurrentCitizenCount(),
          colony.getCitizenManager().getMaxCitizens(),
          idle,
          colony.getOverallHappiness(),
          colony.getWorkManager().getWorkOrders().size(),
          colony.getRaiderManager().isRaided(),
          RtsMilestones.progressOf(level, colony),
          List.copyOf(zones));
    }

    /**
     * Drops cached data of colonies that no longer exist and removes their orphaned zones.
     */
    public static void cleanUpDeletedColonies(@NotNull final ServerLevel level)
    {
        final RtsZoneSavedData zoneData = RtsZoneSavedData.get(level);
        for (final RtsZoneData zone : zoneData.getAllZones())
        {
            if (IColonyManager.getInstance().getColonyByWorld(zone.colonyId(), level) == null)
            {
                zoneData.removeZonesOfColony(zone.colonyId());
                RtsColonyProgressSavedData.get(level).forgetColony(zone.colonyId());
                CONTAINER_CACHE.remove(zone.colonyId());
            }
        }
    }

    public static void clearCaches()
    {
        CONTAINER_CACHE.clear();
    }

    @NotNull
    private static List<BlockPos> storageContainers(@NotNull final ServerLevel level, final int colonyId, @NotNull final List<RtsZoneData> zones, final long zoneRevision)
    {
        final long now = level.getGameTime();
        final ContainerCache cached = CONTAINER_CACHE.get(colonyId);
        if (cached != null && cached.zoneRevision() == zoneRevision && now - cached.scannedAt() < CONTAINER_CACHE_TICKS)
        {
            return cached.containers();
        }

        final List<BoundingBox> storageBoxes = new ArrayList<>();
        for (final RtsZoneData zone : zones)
        {
            if (zone.type() == RtsZoneType.STORAGE)
            {
                storageBoxes.add(zone.bounds());
            }
        }
        final List<BlockPos> containers = List.copyOf(RtsResourceCounter.findContainers(level, storageBoxes));
        CONTAINER_CACHE.put(colonyId, new ContainerCache(zoneRevision, now, containers));
        return containers;
    }

    private static void send(@NotNull final ServerPlayer player, @NotNull final RtsColonySnapshot snapshot)
    {
        Network.getNetwork().sendToPlayer(new RtsSyncMessage(snapshot), player);
    }
}
