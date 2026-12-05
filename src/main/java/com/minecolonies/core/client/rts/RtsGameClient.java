package com.minecolonies.core.client.rts;

import com.minecolonies.core.rts.RtsGameSettings;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Client view of the running city game. Null settings mean the world is not a city game.
 */
public final class RtsGameClient
{
    @Nullable
    private static RtsGameSettings settings;

    private RtsGameClient()
    {
    }

    /**
     * The server says this world is a city game: lock the strategy view.
     */
    public static void accept(@NotNull final RtsGameSettings received)
    {
        settings = received;
        RtsController.lockActive(Minecraft.getInstance());
    }

    @Nullable
    public static RtsGameSettings settings()
    {
        return settings;
    }

    public static boolean isCityGame()
    {
        return settings != null;
    }

    public static void reset()
    {
        settings = null;
    }
}
