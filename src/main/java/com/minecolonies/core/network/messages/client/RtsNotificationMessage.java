package com.minecolonies.core.network.messages.client;

import com.minecolonies.api.network.IMessage;
import com.minecolonies.core.client.rts.RtsNotifications;
import com.minecolonies.core.rts.RtsNotificationKind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Server to client: one piece of city news for the RTS notification feed.
 */
public class RtsNotificationMessage implements IMessage
{
    private RtsNotificationKind kind = RtsNotificationKind.BUILDING_DONE;
    private Component           text = Component.empty();
    @Nullable
    private BlockPos            pos;

    public RtsNotificationMessage()
    {
    }

    public RtsNotificationMessage(@NotNull final RtsNotificationKind kind, @NotNull final Component text, @Nullable final BlockPos pos)
    {
        this.kind = kind;
        this.text = text;
        this.pos = pos;
    }

    @Override
    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        buf.writeVarInt(kind.ordinal());
        buf.writeComponent(text);
        buf.writeBoolean(pos != null);
        if (pos != null)
        {
            buf.writeBlockPos(pos);
        }
    }

    @Override
    public void fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        kind = RtsNotificationKind.byOrdinal(buf.readVarInt());
        text = buf.readComponent();
        pos = buf.readBoolean() ? buf.readBlockPos() : null;
    }

    @Nullable
    @Override
    public LogicalSide getExecutionSide()
    {
        return LogicalSide.CLIENT;
    }

    @Override
    public void onExecute(final NetworkEvent.Context ctxIn, final boolean isLogicalServer)
    {
        RtsNotifications.add(kind, text, pos);
    }
}
