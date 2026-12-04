package com.minecolonies.core.network.messages.server;

import com.minecolonies.api.network.IMessage;
import com.minecolonies.core.rts.RtsPlayerSessions;
import com.minecolonies.core.rts.RtsSnapshotService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Client to server: the player entered or left RTS mode. Only RTS-mode players receive colony snapshots.
 */
public class RtsModeMessage implements IMessage
{
    private boolean active;

    public RtsModeMessage()
    {
    }

    public RtsModeMessage(final boolean active)
    {
        this.active = active;
    }

    public boolean isActive()
    {
        return active;
    }

    @Override
    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        buf.writeBoolean(active);
    }

    @Override
    public void fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        active = buf.readBoolean();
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
        RtsPlayerSessions.setRtsActive(player, active);
        if (active && player.level() instanceof ServerLevel level)
        {
            RtsSnapshotService.syncNow(level, player);
        }
    }
}
