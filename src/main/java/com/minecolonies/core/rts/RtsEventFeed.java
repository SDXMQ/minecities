package com.minecolonies.core.rts;

import com.minecolonies.api.IMinecoloniesAPI;
import com.minecolonies.api.colony.ICitizen;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.workorders.WorkOrderType;
import com.minecolonies.api.eventbus.events.colony.buildings.BuildingConstructionModEvent;
import com.minecolonies.api.eventbus.events.colony.citizens.CitizenAddedModEvent;
import com.minecolonies.api.eventbus.events.colony.citizens.CitizenDiedModEvent;
import com.minecolonies.core.Network;
import com.minecolonies.core.network.messages.client.RtsNotificationMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Turns MineColonies happenings (finished construction, new and lost citizens, raids, research, goals) into city news
 * for the RTS notification feed of the colony's players.
 */
public final class RtsEventFeed
{
    /**
     * Last observed state of a colony, to report changes only.
     */
    private static final class Watch
    {
        boolean raided;
        int     research;
        int     readyGoal = -1;
    }

    private static final Map<Integer, Watch> WATCHES = new HashMap<>();

    private RtsEventFeed()
    {
    }

    /**
     * Subscribes to the MineColonies event bus. Called once during common setup.
     */
    public static void init()
    {
        IMinecoloniesAPI.getInstance().getEventBus().subscribe(BuildingConstructionModEvent.class, RtsEventFeed::onConstruction);
        IMinecoloniesAPI.getInstance().getEventBus().subscribe(CitizenAddedModEvent.class, RtsEventFeed::onCitizenAdded);
        IMinecoloniesAPI.getInstance().getEventBus().subscribe(CitizenDiedModEvent.class, RtsEventFeed::onCitizenDied);
    }

    private static void onConstruction(@NotNull final BuildingConstructionModEvent event)
    {
        final WorkOrderType type = event.getWorkOrder().getWorkOrderType();
        if (type != WorkOrderType.BUILD && type != WorkOrderType.UPGRADE)
        {
            return;
        }
        final IBuilding building = event.getBuilding();
        post(event.getColony(), RtsNotificationKind.BUILDING_DONE,
          Component.translatable("minecolonies.rts.news.building_done", Component.translatable(building.getBuildingDisplayName()), event.getWorkOrder().getTargetLevel()),
          building.getPosition());
    }

    private static void onCitizenAdded(@NotNull final CitizenAddedModEvent event)
    {
        final String key = switch (event.getSource())
        {
            case BORN -> "minecolonies.rts.news.citizen_born";
            case HIRED -> "minecolonies.rts.news.citizen_hired";
            case RESURRECTED -> "minecolonies.rts.news.citizen_revived";
            default -> null;
        };
        if (key != null)
        {
            post(event.getColony(), RtsNotificationKind.CITIZEN_JOINED, Component.translatable(key, event.getCitizen().getName()), positionOf(event.getCitizen()));
        }
    }

    private static void onCitizenDied(@NotNull final CitizenDiedModEvent event)
    {
        post(event.getColony(), RtsNotificationKind.CITIZEN_DIED, Component.translatable("minecolonies.rts.news.citizen_died", event.getCitizen().getName()),
          positionOf(event.getCitizen()));
    }

    @Nullable
    private static BlockPos positionOf(@NotNull final ICitizen citizen)
    {
        return citizen instanceof ICitizenData data ? data.getLastPosition() : null;
    }

    /**
     * Reports changes that MineColonies posts no event for. Called on the RTS sync tick.
     */
    public static void poll(@NotNull final ServerLevel level, @NotNull final IColony colony)
    {
        final boolean raided = colony.getRaiderManager().isRaided();
        final int research = colony.getResearchManager().getResearchTree().getCompletedList().size();
        final RtsMilestones.Progress goal = RtsMilestones.progressOf(level, colony);
        final int readyGoal = goal.isComplete() ? goal.index() : -1;

        final Watch watch = WATCHES.get(colony.getID());
        if (watch == null)
        {
            final Watch first = new Watch();
            first.raided = raided;
            first.research = research;
            first.readyGoal = readyGoal;
            WATCHES.put(colony.getID(), first);
            return;
        }

        if (raided != watch.raided)
        {
            post(colony, raided ? RtsNotificationKind.RAID_STARTED : RtsNotificationKind.RAID_ENDED,
              Component.translatable(raided ? "minecolonies.rts.news.raid_started" : "minecolonies.rts.news.raid_ended"),
              raided && !colony.getRaiderManager().getLastSpawnPoints().isEmpty() ? colony.getRaiderManager().getLastSpawnPoints().get(0) : null);
        }
        if (research > watch.research)
        {
            post(colony, RtsNotificationKind.RESEARCH_DONE, Component.translatable("minecolonies.rts.news.research_done", research - watch.research), null);
        }
        if (readyGoal >= 0 && readyGoal != watch.readyGoal && showsGoals(level) && goal.milestone() != null)
        {
            post(colony, RtsNotificationKind.GOAL_READY,
              Component.translatable("minecolonies.rts.news.goal_ready", Component.translatable(goal.milestone().translationKey())), null);
        }
        watch.raided = raided;
        watch.research = research;
        watch.readyGoal = readyGoal;
    }

    private static boolean showsGoals(@NotNull final ServerLevel level)
    {
        final RtsGameSettings settings = RtsCityGame.settings(level.getServer());
        return settings == null || settings.mode().hasGoals();
    }

    public static void forget(final int colonyId)
    {
        WATCHES.remove(colonyId);
    }

    public static void clear()
    {
        WATCHES.clear();
    }

    private static void post(@NotNull final IColony colony, @NotNull final RtsNotificationKind kind, @NotNull final Component text, @Nullable final BlockPos pos)
    {
        if (colony.getWorld() == null || colony.getWorld().isClientSide)
        {
            return;
        }
        for (final Player player : colony.getMessagePlayerEntities())
        {
            if (player instanceof ServerPlayer serverPlayer)
            {
                Network.getNetwork().sendToPlayer(new RtsNotificationMessage(kind, text, pos), serverPlayer);
            }
        }
    }
}
