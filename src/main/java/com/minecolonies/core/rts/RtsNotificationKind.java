package com.minecolonies.core.rts;

/**
 * Kinds of city news shown in the RTS notification feed. Sent over the network by ordinal: append only.
 */
public enum RtsNotificationKind
{
    BUILDING_DONE(0xFF6CE07A),
    CITIZEN_JOINED(0xFF7FC8F8),
    CITIZEN_DIED(0xFFE06060),
    RAID_STARTED(0xFFE04040),
    RAID_ENDED(0xFF6CE07A),
    RESEARCH_DONE(0xFFB07AE0),
    GOAL_READY(0xFFF2C744);

    private final int color;

    RtsNotificationKind(final int color)
    {
        this.color = color;
    }

    public int color()
    {
        return color;
    }

    public static RtsNotificationKind byOrdinal(final int ordinal)
    {
        final RtsNotificationKind[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : BUILDING_DONE;
    }
}
