package com.minecolonies.core.client.rts;

import com.minecolonies.core.rts.RtsColonySnapshot;
import com.minecolonies.core.rts.RtsMilestones;
import com.minecolonies.core.rts.RtsZoneData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Client-side copy of the latest colony snapshot, plus derived information the HUD needs: resource trends and
 * one-shot notifications when something important changes (goal reached, raid started).
 */
public final class RtsClientState
{
    /**
     * Time window over which resource trends are measured.
     */
    private static final long TREND_WINDOW_MS = 60_000L;

    private static RtsColonySnapshot snapshot = RtsColonySnapshot.EMPTY;

    private static final Deque<Sample> SAMPLES = new ArrayDeque<>();

    private record Sample(long timeMs, RtsColonySnapshot.Resources resources)
    {
    }

    /**
     * Change of each resource per minute, measured over {@link #TREND_WINDOW_MS}.
     */
    public record Trend(int food, int wood, int stone, int minerals)
    {
        public static final Trend NONE = new Trend(0, 0, 0, 0);
    }

    private RtsClientState()
    {
    }

    @NotNull
    public static RtsColonySnapshot snapshot()
    {
        return snapshot;
    }

    public static void acceptSnapshot(@NotNull final RtsColonySnapshot next)
    {
        final RtsColonySnapshot previous = snapshot;
        snapshot = next;

        if (previous.colonyId() != next.colonyId())
        {
            SAMPLES.clear();
        }
        else
        {
            announceChanges(previous, next);
        }
        recordSample(next.resources(), System.currentTimeMillis());
    }

    public static void reset()
    {
        snapshot = RtsColonySnapshot.EMPTY;
        SAMPLES.clear();
    }

    @NotNull
    public static Trend trend()
    {
        if (SAMPLES.size() < 2)
        {
            return Trend.NONE;
        }
        final Sample oldest = SAMPLES.peekFirst();
        final Sample newest = SAMPLES.peekLast();
        final long elapsed = newest.timeMs() - oldest.timeMs();
        if (elapsed < 5_000L)
        {
            return Trend.NONE;
        }
        final double perMinute = 60_000.0D / elapsed;
        return new Trend(
          (int) Math.round((newest.resources().food() - oldest.resources().food()) * perMinute),
          (int) Math.round((newest.resources().wood() - oldest.resources().wood()) * perMinute),
          (int) Math.round((newest.resources().stone() - oldest.resources().stone()) * perMinute),
          (int) Math.round((newest.resources().minerals() - oldest.resources().minerals()) * perMinute));
    }

    /**
     * Finds the zone whose footprint contains the column of the given position.
     */
    @Nullable
    public static RtsZoneData zoneAt(@Nullable final BlockPos pos)
    {
        for (final RtsZoneData zone : snapshot.zones())
        {
            if (zone.containsColumn(pos))
            {
                return zone;
            }
        }
        return null;
    }

    private static void recordSample(@NotNull final RtsColonySnapshot.Resources resources, final long now)
    {
        SAMPLES.addLast(new Sample(now, resources));
        while (!SAMPLES.isEmpty() && now - SAMPLES.peekFirst().timeMs() > TREND_WINDOW_MS)
        {
            SAMPLES.removeFirst();
        }
    }

    private static void announceChanges(@NotNull final RtsColonySnapshot previous, @NotNull final RtsColonySnapshot next)
    {
        final RtsMilestones.Progress before = previous.milestone();
        final RtsMilestones.Progress after = next.milestone();
        if (after.isComplete() && (before.index() != after.index() || !before.isComplete()) && after.milestone() != null)
        {
            notify(Component.translatable("minecolonies.rts.toast.goal_reached"), Component.translatable(after.milestone().translationKey()));
            playSound(true);
        }
        if (next.underAttack() && !previous.underAttack())
        {
            notify(Component.translatable("minecolonies.rts.toast.raid"), Component.translatable("minecolonies.rts.toast.raid.desc", next.colonyName()));
            playSound(false);
        }
    }

    private static void notify(@NotNull final Component title, @NotNull final Component description)
    {
        final Minecraft mc = Minecraft.getInstance();
        SystemToast.add(mc.getToasts(), SystemToast.SystemToastIds.TUTORIAL_HINT, title, description);
    }

    private static void playSound(final boolean positive)
    {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player != null)
        {
            mc.player.playSound(positive ? SoundEvents.PLAYER_LEVELUP : SoundEvents.BELL_BLOCK, 0.6F, positive ? 1.2F : 0.8F);
        }
    }
}
