package com.minecolonies.core.rts;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.util.constant.Constants;
import com.minecolonies.core.MineColonies;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

/**
 * Server-side lifecycle of the RTS feature: periodic sync, road boost, clean-up and session tracking.
 */
@Mod.EventBusSubscriber(modid = Constants.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RtsServerEvents
{
    private static final long SYNC_INTERVAL_TICKS    = 20L;
    private static final long LINK_INTERVAL_TICKS     = 20L * 5L;
    private static final long CLEAN_UP_INTERVAL_TICKS = 20L * 60L;

    private RtsServerEvents()
    {
    }

    @SubscribeEvent
    public static void onLevelTick(@NotNull final TickEvent.LevelTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level))
        {
            return;
        }

        final long time = level.getGameTime();
        if (time % SYNC_INTERVAL_TICKS == 0)
        {
            final boolean roadBoost = MineColonies.getConfig().getServer().rtsRoadSpeedBoost.get();
            final boolean relink = time % LINK_INTERVAL_TICKS == 0;
            for (final IColony colony : IColonyManager.getInstance().getIColonies(level))
            {
                RtsRoadSpeedBoost.update(level, colony, roadBoost);
                RtsEventFeed.poll(level, colony);
                if (relink)
                {
                    RtsZoneLinker.refresh(level, colony);
                    RtsBuildingPlacer.retryWaitingConstruction(level, colony);
                }
            }
            RtsSnapshotService.syncAll(level);
        }
        if (time % CLEAN_UP_INTERVAL_TICKS == 0)
        {
            RtsSnapshotService.cleanUpDeletedColonies(level);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(@NotNull final PlayerEvent.PlayerLoggedOutEvent event)
    {
        RtsPlayerSessions.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(@NotNull final ServerStoppedEvent event)
    {
        RtsEventFeed.clear();
        RtsPlayerSessions.clear();
        RtsSnapshotService.clearCaches();
    }
}
