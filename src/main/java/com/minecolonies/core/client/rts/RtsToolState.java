package com.minecolonies.core.client.rts;

import com.minecolonies.api.configuration.RtsZonePlacementMode;
import com.minecolonies.core.rts.RtsCitizenCommandService;
import com.minecolonies.core.rts.RtsZoneCategory;
import com.minecolonies.core.rts.RtsZoneType;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The currently selected RTS tool: which zone a drag paints (or whether it erases), how huts are placed, and
 * which job ordered citizens take. Pure state, no client access.
 */
public final class RtsToolState
{
    /**
     * Job a citizen order assigns. {@link #ZONE_DEFAULT} uses the job of the clicked zone.
     */
    public enum JobChoice
    {
        ZONE_DEFAULT(null),
        BUILDER("builder"),
        LUMBERJACK("lumberjack"),
        MINER("miner"),
        FARMER("farmer"),
        DELIVERYMAN("deliveryman"),
        KNIGHT("knight"),
        RANGER("ranger"),
        HOME(RtsCitizenCommandService.HOME_JOB);

        @Nullable
        private final String jobId;

        JobChoice(@Nullable final String jobId)
        {
            this.jobId = jobId;
        }

        @Nullable
        public String jobId()
        {
            return jobId;
        }

        @NotNull
        public Component displayName()
        {
            return Component.translatable("minecolonies.rts.job." + name().toLowerCase(java.util.Locale.ROOT));
        }

        @NotNull
        public Component shortName()
        {
            return Component.translatable("minecolonies.rts.job." + name().toLowerCase(java.util.Locale.ROOT) + ".short");
        }

        public JobChoice next()
        {
            final JobChoice[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    private RtsZoneType          zoneType      = RtsZoneType.RESIDENTIAL;
    private final Map<RtsZoneCategory, RtsZoneType> lastInCategory = new EnumMap<>(RtsZoneCategory.class);
    private boolean              deleteMode;
    private RtsZonePlacementMode placementMode = RtsZonePlacementMode.MODE_A_AUTO_PLACE;
    private JobChoice            job           = JobChoice.ZONE_DEFAULT;

    @NotNull
    public RtsZoneType zoneType()
    {
        return zoneType;
    }

    /**
     * Selects a zone type; leaves delete mode, since picking a zone means the player wants to paint.
     */
    public void selectZone(@NotNull final RtsZoneType type)
    {
        zoneType = type;
        lastInCategory.put(type.category(), type);
        deleteMode = false;
    }

    /**
     * Opens a catalog tab: picks the type last used in it, or the next one when the tab is already open.
     */
    public void selectCategory(@NotNull final RtsZoneCategory category)
    {
        final List<RtsZoneType> types = category.types();
        if (!deleteMode && zoneType.category() == category)
        {
            selectZone(types.get((types.indexOf(zoneType) + 1) % types.size()));
            return;
        }
        selectZone(lastInCategory.getOrDefault(category, types.get(0)));
    }

    public void cycleZone()
    {
        selectZone(deleteMode ? zoneType : zoneType.next());
    }

    public boolean deleteMode()
    {
        return deleteMode;
    }

    public boolean toggleDeleteMode()
    {
        deleteMode = !deleteMode;
        return deleteMode;
    }

    @NotNull
    public RtsZonePlacementMode placementMode()
    {
        return placementMode;
    }

    public void setPlacementMode(@NotNull final RtsZonePlacementMode mode)
    {
        placementMode = mode;
    }

    @NotNull
    public RtsZonePlacementMode cyclePlacementMode()
    {
        placementMode = placementMode.next();
        return placementMode;
    }

    @NotNull
    public JobChoice job()
    {
        return job;
    }

    @NotNull
    public JobChoice cycleJob()
    {
        job = job.next();
        return job;
    }
}
