package com.minecolonies.core.client.rts;

import com.minecolonies.core.rts.RtsNotificationKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Recent city news for the RTS HUD feed. Entries fade out after a while; clicking one with a position moves the camera there.
 */
public final class RtsNotifications
{
    public static final long SHOW_MS = 12_000L;
    public static final long FADE_MS = 2_000L;
    public static final int  MAX     = 5;

    public record Entry(@NotNull RtsNotificationKind kind, @NotNull Component text, @Nullable BlockPos pos, long createdAt)
    {
        public float alpha(final long now)
        {
            final long age = now - createdAt;
            if (age <= SHOW_MS - FADE_MS)
            {
                return 1.0F;
            }
            return Math.max(0.0F, (SHOW_MS - age) / (float) FADE_MS);
        }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();

    private RtsNotifications()
    {
    }

    public static void add(@NotNull final RtsNotificationKind kind, @NotNull final Component text, @Nullable final BlockPos pos)
    {
        ENTRIES.add(0, new Entry(kind, text, pos, System.currentTimeMillis()));
        while (ENTRIES.size() > MAX)
        {
            ENTRIES.remove(ENTRIES.size() - 1);
        }
        final Minecraft mc = Minecraft.getInstance();
        if (RtsController.isActive())
        {
            final boolean alarm = kind == RtsNotificationKind.RAID_STARTED || kind == RtsNotificationKind.CITIZEN_DIED;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(alarm ? SoundEvents.NOTE_BLOCK_BASS.value() : SoundEvents.NOTE_BLOCK_CHIME.value(), alarm ? 0.8F : 1.4F, 0.5F));
        }
    }

    /**
     * Entries still visible, newest first; expired ones are dropped.
     */
    @NotNull
    public static List<Entry> visible()
    {
        final long now = System.currentTimeMillis();
        ENTRIES.removeIf(entry -> now - entry.createdAt() >= SHOW_MS);
        return List.copyOf(ENTRIES);
    }

    public static void clear()
    {
        ENTRIES.clear();
    }
}
