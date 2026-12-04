package com.minecolonies.core.rts;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Per-dimension persistent store of all RTS zones. Only accessed from the server thread.
 */
public class RtsZoneSavedData extends SavedData
{
    public static final String DATA_NAME = "minecolonies_rts_zones";
    private static final String TAG_ZONES = "zones";

    private final Map<UUID, RtsZoneData> zones = new LinkedHashMap<>();

    /**
     * Incremented on every change, lets caches detect stale data cheaply.
     */
    private long revision;

    @NotNull
    public static RtsZoneSavedData get(@NotNull final ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(RtsZoneSavedData::load, RtsZoneSavedData::new, DATA_NAME);
    }

    @NotNull
    public static RtsZoneSavedData load(@NotNull final CompoundTag tag)
    {
        final RtsZoneSavedData data = new RtsZoneSavedData();
        final ListTag list = tag.getList(TAG_ZONES, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++)
        {
            final RtsZoneData zone = RtsZoneData.fromNbt(list.getCompound(i));
            data.zones.put(zone.id(), zone);
        }
        return data;
    }

    @NotNull
    @Override
    public CompoundTag save(@NotNull final CompoundTag tag)
    {
        final ListTag list = new ListTag();
        for (final RtsZoneData zone : zones.values())
        {
            list.add(zone.toNbt());
        }
        tag.put(TAG_ZONES, list);
        return tag;
    }

    public long getRevision()
    {
        return revision;
    }

    @NotNull
    public List<RtsZoneData> getAllZones()
    {
        return List.copyOf(zones.values());
    }

    @NotNull
    public List<RtsZoneData> getZonesForColony(final int colonyId)
    {
        final List<RtsZoneData> result = new ArrayList<>();
        for (final RtsZoneData zone : zones.values())
        {
            if (zone.colonyId() == colonyId)
            {
                result.add(zone);
            }
        }
        return result;
    }

    public int countZonesForColony(final int colonyId)
    {
        int count = 0;
        for (final RtsZoneData zone : zones.values())
        {
            if (zone.colonyId() == colonyId)
            {
                count++;
            }
        }
        return count;
    }

    @NotNull
    public Optional<RtsZoneData> getZone(@Nullable final UUID id)
    {
        return id == null ? Optional.empty() : Optional.ofNullable(zones.get(id));
    }

    /**
     * Finds the zone whose footprint contains the column of the given position.
     */
    @NotNull
    public Optional<RtsZoneData> getZoneAt(@Nullable final BlockPos pos)
    {
        for (final RtsZoneData zone : zones.values())
        {
            if (zone.containsColumn(pos))
            {
                return Optional.of(zone);
            }
        }
        return Optional.empty();
    }

    /**
     * All zones (of any colony) whose footprint overlaps the given box horizontally.
     */
    @NotNull
    public List<RtsZoneData> getZonesOverlapping(@NotNull final BoundingBox box)
    {
        final List<RtsZoneData> result = new ArrayList<>();
        for (final RtsZoneData zone : zones.values())
        {
            if (RtsZoneBounds.overlapsHorizontally(zone.bounds(), box))
            {
                result.add(zone);
            }
        }
        return result;
    }

    /**
     * Finds the zone linked to the hut at the given position.
     */
    @NotNull
    public Optional<RtsZoneData> getZoneLinkedTo(@NotNull final BlockPos buildingPos)
    {
        for (final RtsZoneData zone : zones.values())
        {
            if (buildingPos.equals(zone.linkedBuildingPos()))
            {
                return Optional.of(zone);
            }
        }
        return Optional.empty();
    }

    /**
     * Inserts or replaces the zone with the same id.
     */
    public void putZone(@NotNull final RtsZoneData zone)
    {
        zones.put(zone.id(), zone);
        markChanged();
    }

    public boolean removeZone(@Nullable final UUID zoneId)
    {
        if (zoneId != null && zones.remove(zoneId) != null)
        {
            markChanged();
            return true;
        }
        return false;
    }

    /**
     * Removes all zones of a colony, e.g. when the colony is deleted.
     *
     * @return the number of removed zones.
     */
    public int removeZonesOfColony(final int colonyId)
    {
        final int before = zones.size();
        zones.values().removeIf(zone -> zone.colonyId() == colonyId);
        final int removed = before - zones.size();
        if (removed > 0)
        {
            markChanged();
        }
        return removed;
    }

    private void markChanged()
    {
        revision++;
        setDirty();
    }
}
