package com.minecolonies.core.rts;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Hands the new game settings from the client's new game screen to the integrated server that starts right after it,
 * in the same JVM. The server stores them with the world on the first login.
 */
public final class RtsPendingGame
{
    @Nullable
    private static RtsGameSettings pending;

    private RtsPendingGame()
    {
    }

    public static synchronized void set(@NotNull final RtsGameSettings settings)
    {
        pending = settings;
    }

    @Nullable
    public static synchronized RtsGameSettings consume()
    {
        final RtsGameSettings settings = pending;
        pending = null;
        return settings;
    }

    public static synchronized void clear()
    {
        pending = null;
    }
}
