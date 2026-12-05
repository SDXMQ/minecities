package com.minecolonies.core.rts;

import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.util.FireworkUtils;
import com.minecolonies.core.MineColonies;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Tuple;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;
import java.util.function.ToIntBiFunction;

/**
 * A short campaign of colony goals that guides new players through the RTS loop (zone, build, grow, defend) and
 * rewards each step. Goals are completed in order; the player claims the reward from the HUD.
 */
public final class RtsMilestones
{
    /**
     * Colony metric a milestone measures.
     */
    private enum Metric
    {
        ZONES((colony, zones) -> zones),
        POPULATION((colony, zones) -> colony.getCitizenManager().getCurrentCitizenCount()),
        HAPPINESS_TENTHS((colony, zones) -> (int) Math.floor(colony.getOverallHappiness() * 10.0D)),
        TOWN_HALL_LEVEL((colony, zones) -> colony.getServerBuildingManager().hasTownHall() ? colony.getServerBuildingManager().getTownHall().getBuildingLevel() : 0),
        RESEARCH_COMPLETED((colony, zones) -> colony.getResearchManager().getResearchTree().getCompletedList().size()),
        INDUSTRY_BUILDINGS((colony, zones) -> countBuilt(colony, RtsZoneCategory.INDUSTRY)),
        BUILDINGS((colony, zones) -> countBuilt(colony, null));

        private final ToIntBiFunction<IColony, Integer> evaluator;

        Metric(final ToIntBiFunction<IColony, Integer> evaluator)
        {
            this.evaluator = evaluator;
        }
    }

    /**
     * The goals, in the order they must be completed. Never reorder: progress is stored as an index.
     */
    public enum Milestone
    {
        FIRST_ZONES("first_zones", Metric.ZONES, null, 3, () -> List.of(new ItemStack(Items.BREAD, 16))),
        BUILDER_READY("builder_ready", null, () -> ModBlocks.blockHutBuilder, 1,
          () -> List.of(new ItemStack(Items.OAK_LOG, 32), new ItemStack(Items.COBBLESTONE, 32))),
        FIRST_HOME("first_home", null, () -> ModBlocks.blockHutHome, 1, () -> List.of(new ItemStack(Items.TORCH, 16), new ItemStack(Items.GLASS, 16))),
        FARM_RUNNING("farm_running", null, () -> ModBlocks.blockHutFarmer, 1, () -> List.of(new ItemStack(Items.WHEAT_SEEDS, 32), new ItemStack(Items.BONE_MEAL, 16))),
        STORAGE_READY("storage_ready", null, () -> ModBlocks.blockHutWareHouse, 1, () -> List.of(new ItemStack(Items.CHEST, 8))),
        DEFENSE_READY("defense_ready", null, () -> ModBlocks.blockHutGuardTower, 1, () -> List.of(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.SHIELD))),
        POPULATION_10("population_10", Metric.POPULATION, null, 10, () -> List.of(new ItemStack(Items.COOKED_BEEF, 24))),
        HAPPY_COLONY("happy_colony", Metric.HAPPINESS_TENTHS, null, 70, () -> List.of(new ItemStack(Items.GOLD_INGOT, 8))),
        TOWN_HALL_2("town_hall_2", Metric.TOWN_HALL_LEVEL, null, 2, () -> List.of(new ItemStack(Items.IRON_INGOT, 16))),
        POPULATION_20("population_20", Metric.POPULATION, null, 20, () -> List.of(new ItemStack(Items.DIAMOND, 4))),
        TOWN_HALL_3("town_hall_3", Metric.TOWN_HALL_LEVEL, null, 3, () -> List.of(new ItemStack(Items.EMERALD, 16))),
        // Mid and late game: walk the player through the rest of the building tree.
        RESTAURANT("restaurant", null, () -> ModBlocks.blockHutCook, 1, () -> List.of(new ItemStack(Items.COOKED_PORKCHOP, 32))),
        UNIVERSITY("university", null, () -> ModBlocks.blockHutUniversity, 1, () -> List.of(new ItemStack(Items.BOOK, 16))),
        FIRST_RESEARCH("first_research", Metric.RESEARCH_COMPLETED, null, 1, () -> List.of(new ItemStack(Items.EXPERIENCE_BOTTLE, 16))),
        WORKSHOPS("workshops", Metric.INDUSTRY_BUILDINGS, null, 3, () -> List.of(new ItemStack(Items.IRON_INGOT, 32))),
        HOSPITAL("hospital", null, () -> ModBlocks.blockHutHospital, 1, () -> List.of(new ItemStack(Items.GOLDEN_APPLE, 4))),
        SCHOOL("school", null, () -> ModBlocks.blockHutSchool, 1, () -> List.of(new ItemStack(Items.PAPER, 32))),
        BARRACKS("barracks", null, () -> ModBlocks.blockHutBarracks, 1, () -> List.of(new ItemStack(Items.IRON_CHESTPLATE, 2))),
        POPULATION_35("population_35", Metric.POPULATION, null, 35, () -> List.of(new ItemStack(Items.DIAMOND, 8))),
        RESEARCH_5("research_5", Metric.RESEARCH_COMPLETED, null, 5, () -> List.of(new ItemStack(Items.EMERALD, 24))),
        TOWN_HALL_4("town_hall_4", Metric.TOWN_HALL_LEVEL, null, 4, () -> List.of(new ItemStack(Items.GOLD_BLOCK, 4))),
        BUILDINGS_25("buildings_25", Metric.BUILDINGS, null, 25, () -> List.of(new ItemStack(Items.DIAMOND, 12))),
        POPULATION_50("population_50", Metric.POPULATION, null, 50, () -> List.of(new ItemStack(Items.EMERALD_BLOCK, 8))),
        TOWN_HALL_5("town_hall_5", Metric.TOWN_HALL_LEVEL, null, 5, () -> List.of(new ItemStack(Items.NETHER_STAR)));

        private final String                                   key;
        @Nullable
        private final Metric                                   metric;
        @Nullable
        private final Supplier<AbstractBlockHut<?>>            hut;
        private final int                                      target;
        private final Supplier<List<ItemStack>>                rewards;

        Milestone(
          final String key,
          @Nullable final Metric metric,
          @Nullable final Supplier<AbstractBlockHut<?>> hut,
          final int target,
          final Supplier<List<ItemStack>> rewards)
        {
            this.key = key;
            this.metric = metric;
            this.hut = hut;
            this.target = target;
            this.rewards = rewards;
        }

        public String translationKey()
        {
            return "minecolonies.rts.milestone." + key;
        }

        public int target()
        {
            return target;
        }

        /**
         * Reward items; a fresh copy on every call.
         */
        @NotNull
        public List<ItemStack> rewards()
        {
            return rewards.get();
        }

        int evaluate(@NotNull final IColony colony, final int zoneCount)
        {
            if (metric != null)
            {
                return metric.evaluator.applyAsInt(colony, zoneCount);
            }
            return hut == null ? 0 : highestLevelOf(colony, hut.get());
        }

        @Nullable
        public static Milestone byIndex(final int index)
        {
            final Milestone[] all = values();
            return index >= 0 && index < all.length ? all[index] : null;
        }
    }

    /**
     * Progress of the current milestone, as shown in the HUD.
     *
     * @param index   milestone index, or -1 when there is no colony or every goal is done.
     * @param current current metric value (capped at target).
     * @param target  value needed to complete.
     */
    public record Progress(int index, int current, int target)
    {
        public static final Progress NONE = new Progress(-1, 0, 0);

        @Nullable
        public Milestone milestone()
        {
            return Milestone.byIndex(index);
        }

        public boolean isComplete()
        {
            return index >= 0 && current >= target;
        }

        public boolean allDone()
        {
            return index >= Milestone.values().length;
        }

        public void toBytes(@NotNull final FriendlyByteBuf buf)
        {
            buf.writeVarInt(index + 1);
            buf.writeVarInt(current);
            buf.writeVarInt(target);
        }

        @NotNull
        public static Progress fromBytes(@NotNull final FriendlyByteBuf buf)
        {
            return new Progress(buf.readVarInt() - 1, buf.readVarInt(), buf.readVarInt());
        }
    }

    private RtsMilestones()
    {
    }

    /**
     * Computes the progress of the first unclaimed milestone of the colony.
     */
    @NotNull
    public static Progress progressOf(@NotNull final ServerLevel level, @NotNull final IColony colony)
    {
        final int claimed = RtsColonyProgressSavedData.get(level).getClaimedMilestones(colony.getID());
        final Milestone milestone = Milestone.byIndex(claimed);
        if (milestone == null)
        {
            return new Progress(Milestone.values().length, 0, 0);
        }
        final int zoneCount = RtsZoneSavedData.get(level).countZonesForColony(colony.getID());
        return new Progress(claimed, Math.min(milestone.evaluate(colony, zoneCount), milestone.target()), milestone.target());
    }

    /**
     * Claims the reward of the current milestone if it is complete. Rewards go to the claiming player and the colony celebrates.
     */
    public static void claim(@NotNull final ServerPlayer player, @NotNull final IColony colony)
    {
        if (!(player.level() instanceof ServerLevel level))
        {
            return;
        }

        final Progress progress = progressOf(level, colony);
        final Milestone milestone = progress.milestone();
        if (milestone == null || !progress.isComplete())
        {
            RtsFeedback.warning(player, Component.translatable("minecolonies.rts.milestone.not_complete"));
            return;
        }

        RtsColonyProgressSavedData.get(level).setClaimedMilestones(colony.getID(), progress.index() + 1);
        if (MineColonies.getConfig().getServer().rtsMilestoneRewards.get())
        {
            final RtsGameSettings game = RtsCityGame.settings(level.getServer());
            for (final ItemStack reward : milestone.rewards())
            {
                if (game != null)
                {
                    reward.setCount(Math.min(reward.getMaxStackSize(), game.difficulty().scale(reward.getCount())));
                }
                if (!player.getInventory().add(reward))
                {
                    player.drop(reward, false);
                }
            }
        }
        celebrate(level, colony);
        RtsFeedback.success(player, Component.translatable("minecolonies.rts.milestone.claimed", Component.translatable(milestone.translationKey())));
        RtsSnapshotService.syncNow(level, player);
    }

    private static void celebrate(@NotNull final ServerLevel level, @NotNull final IColony colony)
    {
        if (!colony.getServerBuildingManager().hasTownHall())
        {
            return;
        }
        final BlockPos center = colony.getServerBuildingManager().getTownHall().getPosition();
        FireworkUtils.spawnFireworksAtAABBCorners(new Tuple<>(center.offset(-3, 4, -3), center.offset(3, 4, 3)), level, 1);
    }

    /**
     * Built buildings (level 1 or more), optionally only those of one catalog category.
     */
    private static int countBuilt(@NotNull final IColony colony, @Nullable final RtsZoneCategory category)
    {
        int count = 0;
        for (final IBuilding building : colony.getServerBuildingManager().getBuildings().values())
        {
            if (building.getBuildingLevel() <= 0)
            {
                continue;
            }
            if (category == null || categoryOf(building) == category)
            {
                count++;
            }
        }
        return count;
    }

    @Nullable
    private static RtsZoneCategory categoryOf(@NotNull final IBuilding building)
    {
        for (final RtsZoneType type : RtsZoneType.values())
        {
            if (type.hutBlock() == building.getBuildingType().getBuildingBlock())
            {
                return type.category();
            }
        }
        return null;
    }

    private static int highestLevelOf(@NotNull final IColony colony, @NotNull final AbstractBlockHut<?> hut)
    {
        int highest = 0;
        for (final IBuilding building : colony.getServerBuildingManager().getBuildings().values())
        {
            if (building.getBuildingType().getBuildingBlock() == hut)
            {
                highest = Math.max(highest, building.getBuildingLevel());
            }
        }
        return highest;
    }
}
