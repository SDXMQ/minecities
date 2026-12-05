package com.minecolonies.core.rts;

import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side, per-player RTS state: whether the player is in RTS mode, action rate limiting and undo history.
 * Only touched from the server thread.
 */
public final class RtsPlayerSessions
{
    /**
     * Minimum time between two world-changing RTS actions of the same player.
     */
    public static final long ACTION_COOLDOWN_MS = 150L;

    /**
     * Number of zone creations a player can undo.
     */
    public static final int UNDO_DEPTH = 16;

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private RtsPlayerSessions()
    {
    }

    private static final class Session
    {
        private boolean           rtsActive;
        private long              lastActionMs;
        private final Deque<UUID> createdZones = new ArrayDeque<>();
    }

    @NotNull
    private static Session session(@NotNull final ServerPlayer player)
    {
        return SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
    }

    public static void setRtsActive(@NotNull final ServerPlayer player, final boolean active)
    {
        session(player).rtsActive = active;
    }

    public static boolean isRtsActive(@NotNull final ServerPlayer player)
    {
        final Session session = SESSIONS.get(player.getUUID());
        return session != null && session.rtsActive;
    }

    /**
     * Rate limits world-changing actions. Returns false if the player acted too recently.
     */
    public static boolean tryAct(@NotNull final ServerPlayer player)
    {
        final Session session = session(player);
        final long now = System.currentTimeMillis();
        if (now - session.lastActionMs < ACTION_COOLDOWN_MS)
        {
            return false;
        }
        session.lastActionMs = now;
        return true;
    }

    public static void rememberCreatedZone(@NotNull final ServerPlayer player, @NotNull final UUID zoneId)
    {
        final Deque<UUID> history = session(player).createdZones;
        history.push(zoneId);
        while (history.size() > UNDO_DEPTH)
        {
            history.removeLast();
        }
    }

    @Nullable
    public static UUID popCreatedZone(@NotNull final ServerPlayer player)
    {
        final Session session = SESSIONS.get(player.getUUID());
        return session == null ? null : session.createdZones.poll();
    }

    public static void forget(@NotNull final UUID playerId)
    {
        SESSIONS.remove(playerId);
    }

    public static void clear()
    {
        SESSIONS.clear();
    }
}
