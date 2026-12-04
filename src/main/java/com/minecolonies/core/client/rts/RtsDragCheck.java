package com.minecolonies.core.client.rts;

import com.minecolonies.core.rts.RtsZoneBounds;
import com.minecolonies.core.rts.RtsZoneData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Client-side prediction of whether a zone drag will be accepted, mirroring the server rules so the preview can turn
 * red and explain the problem before the player releases the mouse.
 */
public final class RtsDragCheck
{
    public enum Verdict
    {
        VALID(null),
        TOO_SMALL("minecolonies.rts.zone.too_small"),
        OVERLAP("minecolonies.rts.zone.overlap.short"),
        OUTSIDE_COLONY("minecolonies.rts.zone.outside_colony");

        @Nullable
        private final String messageKey;

        Verdict(@Nullable final String messageKey)
        {
            this.messageKey = messageKey;
        }

        public boolean isValid()
        {
            return this == VALID;
        }

        @Nullable
        public Component message()
        {
            if (messageKey == null)
            {
                return null;
            }
            return this == TOO_SMALL ? Component.translatable(messageKey, RtsZoneBounds.MIN_EDGE) : Component.translatable(messageKey);
        }
    }

    private RtsDragCheck()
    {
    }

    /**
     * @param box             the dragged box (see {@link RtsZoneBounds#fromDrag}).
     * @param existingZones   zones known to the client.
     * @param insideOwnColony whether a position lies inside the managed colony.
     */
    @NotNull
    public static Verdict check(@NotNull final BoundingBox box, @NotNull final List<RtsZoneData> existingZones, @NotNull final Predicate<BlockPos> insideOwnColony)
    {
        if (!RtsZoneBounds.isLargeEnough(box))
        {
            return Verdict.TOO_SMALL;
        }
        for (final RtsZoneData zone : existingZones)
        {
            if (RtsZoneBounds.overlapsHorizontally(zone.bounds(), box))
            {
                return Verdict.OVERLAP;
            }
        }
        if (!insideOwnColony.test(box.getCenter()))
        {
            return Verdict.OUTSIDE_COLONY;
        }
        return Verdict.VALID;
    }
}
