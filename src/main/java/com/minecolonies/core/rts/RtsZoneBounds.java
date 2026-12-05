package com.minecolonies.core.rts;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

/**
 * Pure geometry rules for RTS zones. Shared by the client (drag preview) and the server (authoritative validation),
 * so both sides always agree on the exact area a drag produces.
 */
public final class RtsZoneBounds
{
    /**
     * Maximum horizontal edge length of a zone, in blocks.
     */
    public static final int MAX_EDGE = 64;

    /**
     * Minimum horizontal edge length of a zone, in blocks. Smaller drags are treated as clicks.
     */
    public static final int MIN_EDGE = 3;

    /**
     * Blocks below the lowest dragged corner that still belong to the zone (basements, dug-in huts).
     */
    public static final int DEPTH_BELOW = 4;

    /**
     * Blocks above the highest dragged corner that still belong to the zone (hut and building height).
     */
    public static final int HEIGHT_ABOVE = 16;

    /**
     * Maximum vertical difference between the two dragged corners that is honoured.
     */
    public static final int MAX_CORNER_HEIGHT_DIFFERENCE = 32;

    private RtsZoneBounds()
    {
    }

    /**
     * Turns two dragged corner blocks into the zone box. The first corner anchors the box: when the drag exceeds
     * {@link #MAX_EDGE} the far edge is pulled towards the anchor so the result never exceeds the limit.
     *
     * @param anchor     the block where the drag started.
     * @param corner     the block where the drag ended.
     * @param minBuildY  the level's minimum build height.
     * @param maxBuildY  the level's maximum build height (exclusive).
     * @return the clamped zone box.
     */
    @NotNull
    public static BoundingBox fromDrag(@NotNull final BlockPos anchor, @NotNull final BlockPos corner, final int minBuildY, final int maxBuildY)
    {
        final int endX = clampEdge(anchor.getX(), corner.getX());
        final int endZ = clampEdge(anchor.getZ(), corner.getZ());

        final int lowY = Math.min(anchor.getY(), corner.getY());
        final int highY = Math.min(Math.max(anchor.getY(), corner.getY()), lowY + MAX_CORNER_HEIGHT_DIFFERENCE);
        final int minY = Mth.clamp(lowY - DEPTH_BELOW, minBuildY, maxBuildY - 1);
        final int maxY = Mth.clamp(highY + HEIGHT_ABOVE, minY, maxBuildY - 1);

        return new BoundingBox(
          Math.min(anchor.getX(), endX),
          minY,
          Math.min(anchor.getZ(), endZ),
          Math.max(anchor.getX(), endX),
          maxY,
          Math.max(anchor.getZ(), endZ));
    }

    /**
     * Whether a box is large enough to become a zone.
     */
    public static boolean isLargeEnough(@NotNull final BoundingBox box)
    {
        return box.getXSpan() >= MIN_EDGE && box.getZSpan() >= MIN_EDGE;
    }

    /**
     * Horizontal footprint area in blocks.
     */
    public static int area(@NotNull final BoundingBox box)
    {
        return box.getXSpan() * box.getZSpan();
    }

    /**
     * Whether two boxes share at least one column, ignoring height.
     */
    public static boolean overlapsHorizontally(@NotNull final BoundingBox a, @NotNull final BoundingBox b)
    {
        return a.minX() <= b.maxX() && a.maxX() >= b.minX() && a.minZ() <= b.maxZ() && a.maxZ() >= b.minZ();
    }

    private static int clampEdge(final int anchor, final int target)
    {
        final int maxOffset = MAX_EDGE - 1;
        return anchor + Mth.clamp(target - anchor, -maxOffset, maxOffset);
    }
}
