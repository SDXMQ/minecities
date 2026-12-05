package com.minecolonies.core.client.rts;

import com.minecolonies.core.Network;
import com.minecolonies.core.network.messages.server.RtsGameSpeedMessage;
import com.minecolonies.core.rts.RtsGameMode;
import com.minecolonies.core.rts.RtsGameSpeed;
import net.minecraft.network.chat.Component;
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
    private static int             speed = 1;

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

    public static int speed()
    {
        return speed;
    }

    /**
     * Sets the city game's speed (1x to 3x) and tells the server.
     */
    public static void setSpeed(@NotNull final Minecraft mc, final int requested)
    {
        if (!isCityGame())
        {
            return;
        }
        speed = Math.max(1, Math.min(RtsGameSpeed.MAX_SPEED, requested));
        Network.getNetwork().sendToServer(new RtsGameSpeedMessage(speed));
        mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.speed.changed", speed), false);
        RtsActions.playUiSound();
    }

    public static void cycleSpeed(@NotNull final Minecraft mc)
    {
        setSpeed(mc, speed % RtsGameSpeed.MAX_SPEED + 1);
    }

    public static void reset()
    {
        settings = null;
        speed = 1;
        RtsTutorial.reset();
    }
}
