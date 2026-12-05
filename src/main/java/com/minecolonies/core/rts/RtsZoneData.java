package com.minecolonies.core.rts;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable description of a player-designated RTS zone belonging to one colony.
 *
 * @param id                unique zone id.
 * @param colonyId          owning colony id.
 * @param type              zone category.
 * @param bounds            world-space area of the zone (inclusive).
 * @param linkedBuildingPos position of the hut that services the zone, if any.
 */
public record RtsZoneData(
  @NotNull UUID id,
  int colonyId,
  @NotNull RtsZoneType type,
  @NotNull BoundingBox bounds,
  @Nullable BlockPos linkedBuildingPos)
{
    private static final String TAG_ID              = "id";
    private static final String TAG_COLONY_ID       = "colonyId";
    private static final String TAG_TYPE            = "type";
    private static final String TAG_MIN_X           = "minX";
    private static final String TAG_MIN_Y           = "minY";
    private static final String TAG_MIN_Z           = "minZ";
    private static final String TAG_MAX_X           = "maxX";
    private static final String TAG_MAX_Y           = "maxY";
    private static final String TAG_MAX_Z           = "maxZ";
    private static final String TAG_LINKED_BUILDING = "linkedBuilding";

    public RtsZoneData
    {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(bounds, "bounds");
        linkedBuildingPos = linkedBuildingPos == null ? null : linkedBuildingPos.immutable();
    }

    @NotNull
    public static RtsZoneData create(final int colonyId, @NotNull final RtsZoneType type, @NotNull final BoundingBox bounds, @Nullable final BlockPos linkedBuildingPos)
    {
        return new RtsZoneData(UUID.randomUUID(), colonyId, type, bounds, linkedBuildingPos);
    }

    @NotNull
    public RtsZoneData withLinkedBuilding(@Nullable final BlockPos buildingPos)
    {
        return new RtsZoneData(id, colonyId, type, bounds, buildingPos);
    }

    @NotNull
    public BlockPos center()
    {
        return bounds.getCenter();
    }

    public int width()
    {
        return bounds.getXSpan();
    }

    public int depth()
    {
        return bounds.getZSpan();
    }

    /**
     * Whether the given position lies inside the zone's horizontal footprint, regardless of height.
     */
    public boolean containsColumn(@Nullable final BlockPos pos)
    {
        return pos != null
                 && pos.getX() >= bounds.minX() && pos.getX() <= bounds.maxX()
                 && pos.getZ() >= bounds.minZ() && pos.getZ() <= bounds.maxZ();
    }

    public boolean contains(@Nullable final BlockPos pos)
    {
        return pos != null && bounds.isInside(pos);
    }

    public boolean intersects(@Nullable final BoundingBox other)
    {
        return other != null && bounds.intersects(other);
    }

    @NotNull
    public CompoundTag toNbt()
    {
        final CompoundTag tag = new CompoundTag();
        tag.putUUID(TAG_ID, id);
        tag.putInt(TAG_COLONY_ID, colonyId);
        tag.putInt(TAG_TYPE, type.id());
        tag.putInt(TAG_MIN_X, bounds.minX());
        tag.putInt(TAG_MIN_Y, bounds.minY());
        tag.putInt(TAG_MIN_Z, bounds.minZ());
        tag.putInt(TAG_MAX_X, bounds.maxX());
        tag.putInt(TAG_MAX_Y, bounds.maxY());
        tag.putInt(TAG_MAX_Z, bounds.maxZ());
        if (linkedBuildingPos != null)
        {
            tag.put(TAG_LINKED_BUILDING, NbtUtils.writeBlockPos(linkedBuildingPos));
        }
        return tag;
    }

    @NotNull
    public static RtsZoneData fromNbt(@NotNull final CompoundTag tag)
    {
        final UUID id = tag.hasUUID(TAG_ID) ? tag.getUUID(TAG_ID) : UUID.randomUUID();
        final BoundingBox box = new BoundingBox(
          tag.getInt(TAG_MIN_X),
          tag.getInt(TAG_MIN_Y),
          tag.getInt(TAG_MIN_Z),
          tag.getInt(TAG_MAX_X),
          tag.getInt(TAG_MAX_Y),
          tag.getInt(TAG_MAX_Z));
        final BlockPos linked = tag.contains(TAG_LINKED_BUILDING) ? NbtUtils.readBlockPos(tag.getCompound(TAG_LINKED_BUILDING)) : null;
        return new RtsZoneData(id, tag.getInt(TAG_COLONY_ID), RtsZoneType.byId(tag.getInt(TAG_TYPE)), box, linked);
    }

    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        buf.writeUUID(id);
        buf.writeVarInt(colonyId);
        buf.writeVarInt(type.id());
        buf.writeVarInt(bounds.minX());
        buf.writeVarInt(bounds.minY());
        buf.writeVarInt(bounds.minZ());
        buf.writeVarInt(bounds.maxX());
        buf.writeVarInt(bounds.maxY());
        buf.writeVarInt(bounds.maxZ());
        buf.writeBoolean(linkedBuildingPos != null);
        if (linkedBuildingPos != null)
        {
            buf.writeBlockPos(linkedBuildingPos);
        }
    }

    @NotNull
    public static RtsZoneData fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        final UUID id = buf.readUUID();
        final int colonyId = buf.readVarInt();
        final RtsZoneType type = RtsZoneType.byId(buf.readVarInt());
        final BoundingBox box = new BoundingBox(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        final BlockPos linked = buf.readBoolean() ? buf.readBlockPos() : null;
        return new RtsZoneData(id, colonyId, type, box, linked);
    }
}
