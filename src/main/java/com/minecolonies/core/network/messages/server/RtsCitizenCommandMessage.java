package com.minecolonies.core.network.messages.server;

import com.minecolonies.api.network.IMessage;
import com.minecolonies.core.rts.RtsCitizenCommandService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Client to server: order selected citizens to move and/or take a job.
 */
public class RtsCitizenCommandMessage implements IMessage
{
    private static final int MAX_JOB_ID_LENGTH = 128;

    private int           colonyId;
    private List<Integer> entityIds = List.of();
    @Nullable
    private BlockPos      targetPos;
    @Nullable
    private String        jobId;

    public RtsCitizenCommandMessage()
    {
    }

    public RtsCitizenCommandMessage(final int colonyId, @NotNull final List<Integer> entityIds, @Nullable final BlockPos targetPos, @Nullable final String jobId)
    {
        this.colonyId = colonyId;
        this.entityIds = List.copyOf(entityIds.subList(0, Math.min(entityIds.size(), RtsCitizenCommandService.MAX_CITIZENS_PER_COMMAND)));
        this.targetPos = targetPos;
        this.jobId = jobId == null || jobId.isEmpty() ? null : jobId;
    }

    public int getColonyId()
    {
        return colonyId;
    }

    @NotNull
    public List<Integer> getEntityIds()
    {
        return entityIds;
    }

    @Nullable
    public BlockPos getTargetPos()
    {
        return targetPos;
    }

    @Nullable
    public String getJobId()
    {
        return jobId;
    }

    @Override
    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        buf.writeVarInt(colonyId);
        buf.writeVarInt(entityIds.size());
        for (final int id : entityIds)
        {
            buf.writeVarInt(id);
        }
        buf.writeNullable(targetPos, FriendlyByteBuf::writeBlockPos);
        buf.writeNullable(jobId, (b, id) -> b.writeUtf(id, MAX_JOB_ID_LENGTH));
    }

    @Override
    public void fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        colonyId = buf.readVarInt();
        final int count = Math.min(buf.readVarInt(), RtsCitizenCommandService.MAX_CITIZENS_PER_COMMAND);
        final List<Integer> ids = new ArrayList<>(Math.max(0, count));
        for (int i = 0; i < count; i++)
        {
            ids.add(buf.readVarInt());
        }
        entityIds = List.copyOf(ids);
        targetPos = buf.readNullable(FriendlyByteBuf::readBlockPos);
        jobId = buf.readNullable(b -> b.readUtf(MAX_JOB_ID_LENGTH));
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
        if (player != null)
        {
            RtsCitizenCommandService.command(player, colonyId, entityIds, targetPos, jobId);
        }
    }
}
