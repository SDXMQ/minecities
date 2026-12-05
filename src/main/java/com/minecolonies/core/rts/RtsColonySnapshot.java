package com.minecolonies.core.rts;

import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything the RTS HUD shows about the colony a player is managing. Sent server to client once per second.
 *
 * @param colonyId           colony id, or 0 when the player manages no colony.
 * @param colonyName         display name of the colony.
 * @param resources          stored resource totals.
 * @param citizens           current citizen count.
 * @param maxCitizens        housing capacity.
 * @param idleCitizens       citizens without a job or idling at it.
 * @param happiness          overall happiness, 0-10.
 * @param pendingWorkOrders  queued construction jobs.
 * @param underAttack        whether a raid is in progress.
 * @param milestone          the current colony goal.
 * @param zones              the colony's zones.
 */
public record RtsColonySnapshot(
  int colonyId,
  @NotNull String colonyName,
  @NotNull Resources resources,
  int citizens,
  int maxCitizens,
  int idleCitizens,
  double happiness,
  int pendingWorkOrders,
  boolean underAttack,
  @NotNull RtsMilestones.Progress milestone,
  @NotNull List<RtsZoneData> zones)
{
    /**
     * Upper bound on zones accepted from the network.
     */
    private static final int MAX_NETWORK_ZONES = 1024;

    public static final RtsColonySnapshot EMPTY =
      new RtsColonySnapshot(0, "", Resources.NONE, 0, 0, 0, 0.0D, 0, false, RtsMilestones.Progress.NONE, List.of());

    /**
     * Stored resource totals, grouped the way the HUD shows them.
     */
    public record Resources(int food, int wood, int stone, int minerals)
    {
        public static final Resources NONE = new Resources(0, 0, 0, 0);
    }

    public boolean hasColony()
    {
        return colonyId > 0;
    }

    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        buf.writeVarInt(colonyId);
        buf.writeUtf(colonyName, 128);
        buf.writeVarInt(resources.food());
        buf.writeVarInt(resources.wood());
        buf.writeVarInt(resources.stone());
        buf.writeVarInt(resources.minerals());
        buf.writeVarInt(citizens);
        buf.writeVarInt(maxCitizens);
        buf.writeVarInt(idleCitizens);
        buf.writeDouble(happiness);
        buf.writeVarInt(pendingWorkOrders);
        buf.writeBoolean(underAttack);
        milestone.toBytes(buf);
        buf.writeVarInt(zones.size());
        for (final RtsZoneData zone : zones)
        {
            zone.toBytes(buf);
        }
    }

    @NotNull
    public static RtsColonySnapshot fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        final int colonyId = buf.readVarInt();
        final String colonyName = buf.readUtf(128);
        final Resources resources = new Resources(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        final int citizens = buf.readVarInt();
        final int maxCitizens = buf.readVarInt();
        final int idle = buf.readVarInt();
        final double happiness = buf.readDouble();
        final int workOrders = buf.readVarInt();
        final boolean underAttack = buf.readBoolean();
        final RtsMilestones.Progress milestone = RtsMilestones.Progress.fromBytes(buf);
        final int zoneCount = Math.min(buf.readVarInt(), MAX_NETWORK_ZONES);
        final List<RtsZoneData> zones = new ArrayList<>(zoneCount);
        for (int i = 0; i < zoneCount; i++)
        {
            zones.add(RtsZoneData.fromBytes(buf));
        }
        return new RtsColonySnapshot(colonyId, colonyName, resources, citizens, maxCitizens, idle, happiness, workOrders, underAttack, milestone, List.copyOf(zones));
    }
}
