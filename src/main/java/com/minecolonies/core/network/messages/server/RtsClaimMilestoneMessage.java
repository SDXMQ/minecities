package com.minecolonies.core.network.messages.server;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.network.IMessage;
import com.minecolonies.core.rts.RtsMilestones;
import com.minecolonies.core.rts.RtsPlayerSessions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Client to server: claim the reward of the colony's completed milestone.
 */
public class RtsClaimMilestoneMessage implements IMessage
{
    private int colonyId;

    public RtsClaimMilestoneMessage()
    {
    }

    public RtsClaimMilestoneMessage(final int colonyId)
    {
        this.colonyId = colonyId;
    }

    @Override
    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        buf.writeVarInt(colonyId);
    }

    @Override
    public void fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        colonyId = buf.readVarInt();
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
        if (player == null || !RtsPlayerSessions.tryAct(player))
        {
            return;
        }
        final IColony colony = IColonyManager.getInstance().getColonyByWorld(colonyId, player.level());
        if (colony != null && colony.getPermissions().hasPermission(player, Action.MANAGE_HUTS))
        {
            RtsMilestones.claim(player, colony);
        }
    }
}
