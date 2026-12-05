package com.minecolonies.core.network.messages.client;

import com.minecolonies.api.network.IMessage;
import com.minecolonies.core.client.rts.RtsGameClient;
import com.minecolonies.core.rts.RtsGameSettings;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Server to client: this world is a city game with these settings and tutorial progress.
 */
public class RtsGameStateMessage implements IMessage
{
    @Nullable
    private RtsGameSettings settings;
    private int             tutorialStep;

    public RtsGameStateMessage()
    {
    }

    public RtsGameStateMessage(@NotNull final RtsGameSettings settings, final int tutorialStep)
    {
        this.settings = settings;
        this.tutorialStep = tutorialStep;
    }

    @Override
    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        if (settings == null)
        {
            throw new IllegalStateException("RtsGameStateMessage without settings");
        }
        settings.toBytes(buf);
        buf.writeVarInt(tutorialStep);
    }

    @Override
    public void fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        settings = RtsGameSettings.fromBytes(buf);
        tutorialStep = buf.readVarInt();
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
        if (settings != null)
        {
            RtsGameClient.accept(settings, tutorialStep);
        }
    }
}
