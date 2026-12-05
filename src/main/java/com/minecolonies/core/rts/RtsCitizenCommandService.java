package com.minecolonies.core.rts;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IVisitorData;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.jobs.registry.JobEntry;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import com.minecolonies.core.colony.buildings.modules.LivingBuildingModule;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import com.minecolonies.core.entity.ai.workers.AbstractEntityAIBasic;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Executes move / job orders that a player gives to selected citizens in RTS mode.
 * Only citizens of a colony the player may manage can be commanded.
 */
public final class RtsCitizenCommandService
{
    /**
     * Upper bound of citizens in one command; protects the server from oversized packets.
     */
    public static final int MAX_CITIZENS_PER_COMMAND = 64;

    /**
     * Special job id that assigns the citizen a home instead of a job.
     */
    public static final String HOME_JOB = "home";

    /**
     * How long, in ticks, the worker AI leaves the citizen alone after a move order.
     */
    private static final int MOVE_ORDER_GRACE_TICKS = 20 * 10;

    private static final double MOVE_SPEED = 1.15D;

    /**
     * Maximum distance between a commanded citizen and the target.
     */
    private static final double MAX_ORDER_DISTANCE = 192.0D;

    private RtsCitizenCommandService()
    {
    }

    /**
     * @param entityIds  network entity ids of the selected citizens.
     * @param targetPos  where to walk, or null to only change the job.
     * @param jobId      job to assume (path or full id, e.g. {@code farmer}), {@link #HOME_JOB}, or null for none.
     */
    public static void command(
      @NotNull final ServerPlayer player,
      final int colonyId,
      @NotNull final List<Integer> entityIds,
      @Nullable final BlockPos targetPos,
      @Nullable final String jobId)
    {
        if (!(player.level() instanceof ServerLevel level) || !RtsPlayerSessions.tryAct(player))
        {
            return;
        }

        final IColony colony = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (colony == null || !colony.getPermissions().hasPermission(player, Action.MANAGE_HUTS))
        {
            RtsFeedback.error(player, Component.translatable("minecolonies.rts.no_permission"));
            return;
        }

        int moved = 0;
        int assigned = 0;
        for (final int entityId : entityIds.subList(0, Math.min(entityIds.size(), MAX_CITIZENS_PER_COMMAND)))
        {
            final ICitizenData citizen = resolveOwnCitizen(level, colony, entityId);
            if (citizen == null)
            {
                continue;
            }

            if (jobId != null && !jobId.isEmpty() && !(citizen instanceof IVisitorData) && assignJob(colony, citizen, jobId, targetPos))
            {
                assigned++;
            }
            if (targetPos != null && moveTo(citizen, targetPos))
            {
                moved++;
            }
        }

        if (assigned > 0)
        {
            RtsFeedback.success(player, Component.translatable("minecolonies.rts.citizen.assigned", assigned));
        }
        else if (moved > 0)
        {
            RtsFeedback.info(player, Component.translatable("minecolonies.rts.citizen.moved", moved));
        }
        else if (jobId != null && !jobId.isEmpty())
        {
            RtsFeedback.warning(player, Component.translatable("minecolonies.rts.citizen.no_free_slot"));
        }
    }

    /**
     * Resolves an entity id to citizen data, but only if the citizen belongs to the given colony.
     */
    @Nullable
    private static ICitizenData resolveOwnCitizen(@NotNull final ServerLevel level, @NotNull final IColony colony, final int entityId)
    {
        if (!(level.getEntity(entityId) instanceof AbstractEntityCitizen entity))
        {
            return null;
        }
        final ICitizenData data = entity.getCitizenData();
        return data != null && data.getColony() != null && data.getColony().getID() == colony.getID() ? data : null;
    }

    private static boolean moveTo(@NotNull final ICitizenData citizen, @NotNull final BlockPos target)
    {
        final AbstractEntityCitizen entity = citizen.getEntity().orElse(null);
        if (entity == null || entity.blockPosition().distSqr(target) > MAX_ORDER_DISTANCE * MAX_ORDER_DISTANCE)
        {
            return false;
        }

        if (citizen.getJob() != null && citizen.getJob().getWorkerAI() instanceof AbstractEntityAIBasic<?, ?> workerAi)
        {
            workerAi.setDelay(MOVE_ORDER_GRACE_TICKS);
        }
        entity.getNavigation().moveTo(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, MOVE_SPEED);
        if (citizen.getWorkBuilding() instanceof AbstractBuildingGuards guards)
        {
            guards.setTempNextPatrolPoint(target);
        }
        return true;
    }

    /**
     * Assigns the job, preferring the building at {@code preferredPos} (the clicked hut), otherwise any building with a free slot.
     */
    private static boolean assignJob(@NotNull final IColony colony, @NotNull final ICitizenData citizen, @NotNull final String jobId, @Nullable final BlockPos preferredPos)
    {
        if (preferredPos != null)
        {
            final IBuilding preferred = colony.getServerBuildingManager().getBuilding(preferredPos);
            if (preferred != null && tryAssign(preferred, citizen, jobId))
            {
                return true;
            }
        }
        for (final IBuilding building : colony.getServerBuildingManager().getBuildings().values())
        {
            if (tryAssign(building, citizen, jobId))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean tryAssign(@NotNull final IBuilding building, @NotNull final ICitizenData citizen, @NotNull final String jobId)
    {
        if (HOME_JOB.equalsIgnoreCase(jobId))
        {
            final LivingBuildingModule living = building.getModule(LivingBuildingModule.class);
            if (living == null || living.isFull() || building.equals(citizen.getHomeBuilding()))
            {
                return false;
            }
            living.assignCitizen(citizen);
            return true;
        }

        final WorkerBuildingModule worker = building.getModule(WorkerBuildingModule.class, module -> matchesJob(module.getJobEntry(), jobId) && !module.isFull());
        if (worker == null || worker.getAssignedCitizen().contains(citizen))
        {
            return false;
        }
        citizen.setPaused(false);
        worker.assignCitizen(citizen);
        return true;
    }

    static boolean matchesJob(@Nullable final JobEntry entry, @NotNull final String jobId)
    {
        if (entry == null)
        {
            return false;
        }
        final ResourceLocation key = entry.getKey();
        return key != null && (key.toString().equalsIgnoreCase(jobId) || key.getPath().equalsIgnoreCase(jobId));
    }
}
