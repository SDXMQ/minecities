package com.minecolonies.core.network.messages.server;

import com.minecolonies.api.network.IMessage;
import com.minecolonies.core.rts.RtsGameSpeed;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Client to server: the city game should run at this speed.
 */
public class RtsGameSpeedMessage implements IMessage
{
    private int speed;

    public RtsGameSpeedMessage()
    {
    }

    public RtsGameSpeedMessage(final int speed)
    {
        this.speed = speed;
    }

    @Override
    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        buf.writeVarInt(speed);
    }

    @Override
    public void fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        speed = buf.readVarInt();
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
        if (player != null && player.server.isSingleplayerOwner(player.getGameProfile()))
        {
            RtsGameSpeed.set(player.server, speed);
        }
    }
}
