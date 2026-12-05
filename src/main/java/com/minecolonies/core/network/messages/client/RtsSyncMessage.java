package com.minecolonies.core.network.messages.client;

import com.minecolonies.api.network.IMessage;
import com.minecolonies.core.client.rts.RtsClientState;
import com.minecolonies.core.rts.RtsColonySnapshot;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Server to client: the colony snapshot shown by the RTS HUD.
 */
public class RtsSyncMessage implements IMessage
{
    private RtsColonySnapshot snapshot = RtsColonySnapshot.EMPTY;

    public RtsSyncMessage()
    {
    }

    public RtsSyncMessage(@NotNull final RtsColonySnapshot snapshot)
    {
        this.snapshot = snapshot;
    }

    @NotNull
    public RtsColonySnapshot getSnapshot()
    {
        return snapshot;
    }

    @Override
    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        snapshot.toBytes(buf);
    }

    @Override
    public void fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        snapshot = RtsColonySnapshot.fromBytes(buf);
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
        RtsClientState.acceptSnapshot(snapshot);
    }
}
