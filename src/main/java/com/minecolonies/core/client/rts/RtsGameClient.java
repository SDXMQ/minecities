package com.minecolonies.core.client.rts;

import com.minecolonies.core.rts.RtsGameMode;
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
    public static void accept(@NotNull final RtsGameSettings received, final int tutorialStep)
    {
        settings = received;
        RtsController.lockActive(Minecraft.getInstance());
        if (received.mode() == RtsGameMode.TUTORIAL)
        {
            RtsTutorial.start(tutorialStep);
        }
        else
        {
            RtsTutorial.reset();
        }
    }

    /**
     * Whether the goal campaign is part of this game. Plain RTS mode outside city games always shows it.
     */
    public static boolean showsGoals()
    {
        return settings == null || settings.mode().hasGoals();
    }

    /**
     * Whether goals carry a hint line (city games with goals).
     */
    public static boolean showsHints()
    {
        return settings != null && settings.mode().hasGoals();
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
        RtsTutorial.reset();
    }
}
