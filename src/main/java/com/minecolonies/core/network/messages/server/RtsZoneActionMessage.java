package com.minecolonies.core.network.messages.server;

import com.minecolonies.api.configuration.RtsZonePlacementMode;
import com.minecolonies.api.network.IMessage;
import com.minecolonies.core.rts.RtsZoneService;
import com.minecolonies.core.rts.RtsZoneType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Client to server: create zones, remove zones in an area, or undo the last created zone.
 */
public class RtsZoneActionMessage implements IMessage
{
    public enum Action
    {
        CREATE,
        REMOVE_AREA,
        UNDO
    }

    private Action               action        = Action.UNDO;
    private BlockPos             anchor        = BlockPos.ZERO;
    private BlockPos             corner        = BlockPos.ZERO;
    private RtsZoneType          zoneType      = RtsZoneType.RESIDENTIAL;
    private RtsZonePlacementMode placementMode = RtsZonePlacementMode.MODE_A_AUTO_PLACE;

    public RtsZoneActionMessage()
    {
    }

    private RtsZoneActionMessage(
      @NotNull final Action action,
      @NotNull final BlockPos anchor,
      @NotNull final BlockPos corner,
      @NotNull final RtsZoneType zoneType,
      @NotNull final RtsZonePlacementMode placementMode)
    {
        this.action = action;
        this.anchor = anchor;
        this.corner = corner;
        this.zoneType = zoneType;
        this.placementMode = placementMode;
    }

    @NotNull
    public static RtsZoneActionMessage create(@NotNull final BlockPos anchor, @NotNull final BlockPos corner, @NotNull final RtsZoneType type, @NotNull final RtsZonePlacementMode mode)
    {
        return new RtsZoneActionMessage(Action.CREATE, anchor, corner, type, mode);
    }

    @NotNull
    public static RtsZoneActionMessage removeArea(@NotNull final BlockPos anchor, @NotNull final BlockPos corner)
    {
        return new RtsZoneActionMessage(Action.REMOVE_AREA, anchor, corner, RtsZoneType.RESIDENTIAL, RtsZonePlacementMode.MODE_A_AUTO_PLACE);
    }

    @NotNull
    public static RtsZoneActionMessage undo()
    {
        return new RtsZoneActionMessage();
    }

    public Action getAction()
    {
        return action;
    }

    public BlockPos getAnchor()
    {
        return anchor;
    }

    public BlockPos getCorner()
    {
        return corner;
    }

    public RtsZoneType getZoneType()
    {
        return zoneType;
    }

    public RtsZonePlacementMode getPlacementMode()
    {
        return placementMode;
    }

    @Override
    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        buf.writeEnum(action);
        buf.writeBlockPos(anchor);
        buf.writeBlockPos(corner);
        buf.writeVarInt(zoneType.id());
        buf.writeEnum(placementMode);
    }

    @Override
    public void fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        action = buf.readEnum(Action.class);
        anchor = buf.readBlockPos();
        corner = buf.readBlockPos();
        zoneType = RtsZoneType.byId(buf.readVarInt());
        placementMode = buf.readEnum(RtsZonePlacementMode.class);
    }

    @Nullable
    @Override
    public LogicalSide getExecutionSide()
    {
        return LogicalSide.SERVER;
    }

    @Override
    public void onExecute(final NetworkEvent.Context ctxIn, final boolean isLogicalServer)
    {
        final ServerPlayer player = ctxIn.getSender();
        if (player == null)
        {
            return;
        }
        switch (action)
        {
            case CREATE -> RtsZoneService.createZone(player, anchor, corner, zoneType, placementMode);
            case REMOVE_AREA -> RtsZoneService.removeZonesInArea(player, anchor, corner);
            case UNDO -> RtsZoneService.undoLastZone(player);
        }
    }
}
