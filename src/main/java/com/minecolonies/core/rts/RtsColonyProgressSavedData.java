package com.minecolonies.core.rts;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-dimension persistent RTS progression of each colony (claimed milestones).
 */
public class RtsColonyProgressSavedData extends SavedData
{
    public static final String DATA_NAME = "minecolonies_rts_progress";
    private static final String TAG_CLAIMED = "claimedMilestones";

    private final Map<Integer, Integer> claimedMilestones = new HashMap<>();

    @NotNull
    public static RtsColonyProgressSavedData get(@NotNull final ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(RtsColonyProgressSavedData::load, RtsColonyProgressSavedData::new, DATA_NAME);
    }

    @NotNull
    public static RtsColonyProgressSavedData load(@NotNull final CompoundTag tag)
    {
        final RtsColonyProgressSavedData data = new RtsColonyProgressSavedData();
        final CompoundTag claimed = tag.getCompound(TAG_CLAIMED);
        for (final String key : claimed.getAllKeys())
        {
            try
            {
                data.claimedMilestones.put(Integer.parseInt(key), claimed.getInt(key));
            }
            catch (final NumberFormatException ignored)
            {
                // Skip corrupt entries instead of failing the whole load.
            }
        }
        return data;
    }

    @NotNull
    @Override
    public CompoundTag save(@NotNull final CompoundTag tag)
    {
        final CompoundTag claimed = new CompoundTag();
        claimedMilestones.forEach((colonyId, count) -> claimed.putInt(Integer.toString(colonyId), count));
        tag.put(TAG_CLAIMED, claimed);
        return tag;
    }

    public int getClaimedMilestones(final int colonyId)
    {
        return claimedMilestones.getOrDefault(colonyId, 0);
    }

    public void setClaimedMilestones(final int colonyId, final int claimed)
    {
        claimedMilestones.put(colonyId, claimed);
        setDirty();
    }

    public void forgetColony(final int colonyId)
    {
        if (claimedMilestones.remove(colonyId) != null)
        {
            setDirty();
        }
    }
}
