package com.minecolonies.core.rts;

import com.minecolonies.api.util.constant.Constants;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

/**
 * Game speed of a single-player city game: at 2x or 3x the server runs extra full ticks after each normal one, so
 * citizens, construction and the day cycle all run faster.
 */
@Mod.EventBusSubscriber(modid = Constants.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RtsGameSpeed
{
    public static final int MAX_SPEED = 3;

    private static int     speed = 1;
    private static boolean extraTicking;

    private RtsGameSpeed()
    {
    }

    public static int speed()
    {
        return speed;
    }

    /**
     * Changes the speed. Only the single-player city game may run faster than normal.
     */
    public static void set(@NotNull final MinecraftServer server, final int requested)
    {
        speed = server.isSingleplayer() && RtsCityGame.isCityGame(server) ? Math.max(1, Math.min(MAX_SPEED, requested)) : 1;
    }

    @SubscribeEvent
    public static void onServerTick(@NotNull final TickEvent.ServerTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END || speed <= 1 || extraTicking)
        {
            return;
        }
        final MinecraftServer server = event.getServer();
        extraTicking = true;
        try
        {
            for (int i = 1; i < speed; i++)
            {
                server.tickServer(() -> false);
            }
        }
        finally
        {
            extraTicking = false;
        }
    }

    @SubscribeEvent
    public static void onServerStopped(@NotNull final ServerStoppedEvent event)
    {
        speed = 1;
    }
}
