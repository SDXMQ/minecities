package com.minecolonies.core.network.messages.server;

import com.minecolonies.api.network.IMessage;
import com.minecolonies.core.rts.RtsGameSavedData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Client to server: the player finished tutorial lessons up to this index.
 */
public class RtsTutorialProgressMessage implements IMessage
{
    private static final int MAX_STEP = 64;

    private int step;

    public RtsTutorialProgressMessage()
    {
    }

    public RtsTutorialProgressMessage(final int step)
    {
        this.step = step;
    }

    @Override
    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        buf.writeVarInt(step);
    }

    @Override
    public void fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        step = buf.readVarInt();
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
        if (player == null || step < 0 || step > MAX_STEP)
        {
            return;
        }
        final RtsGameSavedData data = RtsGameSavedData.get(player.server);
        if (data.settings() != null)
        {
            data.advanceTutorial(step);
        }
    }
}
