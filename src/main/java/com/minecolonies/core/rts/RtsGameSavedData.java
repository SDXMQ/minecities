package com.minecolonies.core.rts;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Marks a world as a city game and remembers its settings and setup progress. Stored with the overworld, so the
 * file {@code data/minecolonies_rts_game.dat} also identifies city saves on the load screen.
 */
public class RtsGameSavedData extends SavedData
{
    public static final String DATA_NAME = "minecolonies_rts_game";

    public static final String TAG_SETTINGS     = "settings";
    private static final String TAG_FOUNDED     = "founded";
    private static final String TAG_KIT_GIVEN   = "kitGiven";
    private static final String TAG_COLONY_ID   = "colonyId";
    private static final String TAG_TUTORIAL    = "tutorialStep";

    @Nullable
    private RtsGameSettings settings;
    private boolean         founded;
    private boolean         kitGiven;
    private int             colonyId;
    private int             tutorialStep;

    @NotNull
    public static RtsGameSavedData get(@NotNull final MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(RtsGameSavedData::load, RtsGameSavedData::new, DATA_NAME);
    }

    @NotNull
    public static RtsGameSavedData load(@NotNull final CompoundTag tag)
    {
        final RtsGameSavedData data = new RtsGameSavedData();
        if (tag.contains(TAG_SETTINGS))
        {
            data.settings = RtsGameSettings.read(tag.getCompound(TAG_SETTINGS));
        }
        data.founded = tag.getBoolean(TAG_FOUNDED);
        data.kitGiven = tag.getBoolean(TAG_KIT_GIVEN);
        data.colonyId = tag.getInt(TAG_COLONY_ID);
        data.tutorialStep = tag.getInt(TAG_TUTORIAL);
        return data;
    }

    @NotNull
    @Override
    public CompoundTag save(@NotNull final CompoundTag tag)
    {
        if (settings != null)
        {
            tag.put(TAG_SETTINGS, settings.write(new CompoundTag()));
        }
        tag.putBoolean(TAG_FOUNDED, founded);
        tag.putBoolean(TAG_KIT_GIVEN, kitGiven);
        tag.putInt(TAG_COLONY_ID, colonyId);
        tag.putInt(TAG_TUTORIAL, tutorialStep);
        return tag;
    }

    /**
     * The game settings, or null if this world is not a city game.
     */
    @Nullable
    public RtsGameSettings settings()
    {
        return settings;
    }

    public void setSettings(@NotNull final RtsGameSettings settings)
    {
        this.settings = settings;
        setDirty();
    }

    public boolean isFounded()
    {
        return founded;
    }

    public int colonyId()
    {
        return colonyId;
    }

    public void markFounded(final int colonyId)
    {
        this.founded = true;
        this.colonyId = colonyId;
        setDirty();
    }

    /**
     * Number of finished tutorial lessons.
     */
    public int tutorialStep()
    {
        return tutorialStep;
    }

    /**
     * Records tutorial progress; it never goes backwards.
     */
    public void advanceTutorial(final int step)
    {
        if (step > tutorialStep)
        {
            tutorialStep = step;
            setDirty();
        }
    }

    public boolean isKitGiven()
    {
        return kitGiven;
    }

    public void markKitGiven()
    {
        this.kitGiven = true;
        setDirty();
    }
}
