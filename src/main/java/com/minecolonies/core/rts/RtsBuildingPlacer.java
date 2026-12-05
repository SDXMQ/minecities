package com.minecolonies.core.rts;

import com.minecolonies.api.MinecoloniesAPIProxy;
import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildingextensions.IBuildingExtension;
import com.minecolonies.api.colony.buildingextensions.registry.BuildingExtensionRegistries;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.minecolonies.api.util.WorldUtil;
import com.minecolonies.core.MineColonies;
import com.minecolonies.core.blocks.BlockScarecrow;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import com.minecolonies.core.colony.buildings.modules.BuildingExtensionsModule;
import com.minecolonies.core.colony.buildings.modules.BuildingModules;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingBuilder;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingLumberjack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Tuple;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Places, links and configures the MineColonies hut that services a zone ("Mode A" automatic placement).
 * <p>
 * Survival players pay for automatically placed huts and scarecrows with the matching item from their inventory,
 * exactly as if they had placed the block themselves; otherwise breaking the free block would duplicate items.
 */
public final class RtsBuildingPlacer
{
    /**
     * Builders further away than this cannot take the work order of a new hut.
     */
    private static final double BUILDER_RANGE_SQ = 100.0D * 100.0D;

    /**
     * Minimum Chebyshev distance between the farm hut and its scarecrow, tried from most to least preferred.
     */
    private static final int[] SCARECROW_HUT_DISTANCES = {4, 2};

    /**
     * Result of a placement attempt.
     *
     * @param linkedBuildingPos the hut now servicing the zone, or null.
     * @param notice            an optional message explaining a partial result.
     */
    public record Outcome(@Nullable BlockPos linkedBuildingPos, @Nullable Component notice)
    {
        static Outcome linked(@NotNull final BlockPos pos, @Nullable final Component notice)
        {
            return new Outcome(pos, notice);
        }

        static Outcome notPlaced(@NotNull final Component notice)
        {
            return new Outcome(null, notice);
        }
    }

    private RtsBuildingPlacer()
    {
    }

    /**
     * Links the zone to a hut already inside it, or places a new level-0 hut and queues its construction.
     */
    @NotNull
    public static Outcome placeOrLink(
      @NotNull final ServerLevel level,
      @NotNull final ServerPlayer player,
      @NotNull final IColony colony,
      @NotNull final RtsZoneType zoneType,
      @NotNull final BoundingBox zone)
    {
        final AbstractBlockHut<?> hutBlock = zoneType.hutBlock();
        if (hutBlock == null)
        {
            return Outcome.notPlaced(Component.translatable("minecolonies.rts.placement.no_hut"));
        }

        final IBuilding existing = findBuildingInside(level, colony, zone, hutBlock);
        if (existing != null)
        {
            configureForZone(level, player, colony, existing, zoneType, zone);
            return Outcome.linked(existing.getPosition(), queueConstruction(player, colony, existing, zoneType));
        }

        if (!RtsSandbox.isSandbox(level.getServer()) && isResearchLocked(colony, hutBlock))
        {
            return Outcome.notPlaced(Component.translatable("minecolonies.rts.placement.research_locked", zoneType.displayName()));
        }

        final boolean paysWithItems = requiresItems(player);
        if (paysWithItems && findItemSlot(player, hutBlock.asItem()) < 0)
        {
            return Outcome.notPlaced(Component.translatable("minecolonies.rts.placement.missing_hut", hutBlock.getName()));
        }

        final BlockPos hutPos = findHutPosition(level, colony, zone);
        if (hutPos == null)
        {
            return Outcome.notPlaced(Component.translatable("minecolonies.rts.placement.no_space"));
        }

        final IBuilding building = placeHut(level, player, colony, hutBlock, hutPos, zoneType);
        if (building == null)
        {
            return Outcome.notPlaced(Component.translatable("minecolonies.rts.placement.failed"));
        }
        if (paysWithItems)
        {
            consumeItem(player, hutBlock.asItem());
        }

        configureForZone(level, player, colony, building, zoneType, zone);
        return Outcome.linked(hutPos, queueConstruction(player, colony, building, zoneType));
    }

    /**
     * In city games, queues construction for zoned huts that could not start when their zone was drawn, for example
     * because no citizen was free to become the builder yet.
     */
    public static void retryWaitingConstruction(@NotNull final ServerLevel level, @NotNull final IColony colony)
    {
        if (!RtsCityGame.isCityGame(level.getServer()) || RtsSandbox.isSandbox(level.getServer()))
        {
            return;
        }
        final ServerPlayer owner = level.getServer().getPlayerList().getPlayer(colony.getPermissions().getOwner());
        if (owner == null)
        {
            return;
        }
        for (final RtsZoneData zone : RtsZoneSavedData.get(level).getZonesForColony(colony.getID()))
        {
            final BlockPos hutPos = zone.linkedBuildingPos();
            final IBuilding building = hutPos == null ? null : colony.getServerBuildingManager().getBuilding(hutPos);
            if (building != null && building.getBuildingLevel() == 0 && !building.isPendingConstruction())
            {
                queueConstruction(owner, colony, building, zone.type());
            }
        }
    }

    /**
     * Removes the hut that services a deleted zone, but only while it is still an unbuilt level-0 placeholder.
     * Completed buildings are never destroyed by unzoning. The hut item is refunded to survival players.
     *
     * @return true if a hut was removed.
     */
    public static boolean removeUnbuiltHut(@NotNull final ServerLevel level, @NotNull final ServerPlayer player, @NotNull final IColony colony, @NotNull final BlockPos hutPos)
    {
        if (!WorldUtil.isBlockLoaded(level, hutPos))
        {
            return false;
        }

        final IBuilding building = colony.getServerBuildingManager().getBuilding(hutPos);
        if (building == null || building.getBuildingLevel() > 0)
        {
            return false;
        }

        final Block block = level.getBlockState(hutPos).getBlock();
        building.removeWorkOrder();
        building.destroy();
        if (block instanceof AbstractBlockHut<?>)
        {
            level.removeBlock(hutPos, false);
            if (requiresItems(player))
            {
                giveOrDrop(player, new ItemStack(block));
            }
        }
        return true;
    }

    public static boolean requiresItems(@NotNull final ServerPlayer player)
    {
        return !player.isCreative() && MineColonies.getConfig().getServer().rtsRequireHutItems.get() && !RtsCityGame.isCityGame(player.server);
    }

    @Nullable
    private static IBuilding findBuildingInside(
      @NotNull final ServerLevel level,
      @NotNull final IColony colony,
      @NotNull final BoundingBox zone,
      @NotNull final AbstractBlockHut<?> preferredHut)
    {
        IBuilding fallback = null;
        for (final IBuilding building : colony.getServerBuildingManager().getBuildings().values())
        {
            if (!zone.isInside(building.getPosition()))
            {
                continue;
            }
            if (level.getBlockState(building.getPosition()).is(preferredHut))
            {
                return building;
            }
            if (fallback == null)
            {
                fallback = building;
            }
        }
        return fallback;
    }

    private static boolean isResearchLocked(@NotNull final IColony colony, @NotNull final AbstractBlockHut<?> hutBlock)
    {
        final ResourceLocation effect = colony.getResearchManager().getResearchEffectIdFrom(hutBlock);
        return MinecoloniesAPIProxy.getInstance().getGlobalResearchTree().hasResearchEffect(effect)
                 && colony.getResearchManager().getResearchEffects().getEffectStrength(effect) < 1;
    }

    @Nullable
    private static IBuilding placeHut(
      @NotNull final ServerLevel level,
      @NotNull final ServerPlayer player,
      @NotNull final IColony colony,
      @NotNull final AbstractBlockHut<?> hutBlock,
      @NotNull final BlockPos hutPos,
      @NotNull final RtsZoneType zoneType)
    {
        final String stylePack = colony.getStructurePack().isEmpty() ? RtsBlueprintResolver.DEFAULT_STYLE_PACK : colony.getStructurePack();
        final String blueprintPath = RtsBlueprintResolver.resolveBlueprintPath(stylePack, zoneType);
        final BlockState hutState = hutBlock.defaultBlockState();
        final ItemStack hutStack = new ItemStack(hutBlock);

        level.setBlockAndUpdate(hutPos, hutState);
        if (!(level.getBlockEntity(hutPos) instanceof AbstractTileEntityColonyBuilding))
        {
            level.removeBlock(hutPos, false);
            return null;
        }
        hutBlock.onBlockPlacedByBuildTool(level, hutPos, hutState, player, hutStack, false, stylePack, blueprintPath);

        final IBuilding building = colony.getServerBuildingManager().getBuilding(hutPos);
        if (building == null)
        {
            level.removeBlock(hutPos, false);
            return null;
        }
        building.setStructurePack(stylePack);
        building.setBlueprintPath(blueprintPath);
        return building;
    }

    /**
     * Searches outward from the zone center for a dry, solid, unoccupied surface block inside the colony border.
     */
    @Nullable
    private static BlockPos findHutPosition(@NotNull final ServerLevel level, @NotNull final IColony colony, @NotNull final BoundingBox zone)
    {
        final BlockPos center = zone.getCenter();
        final int maxRadius = Math.max(zone.getXSpan(), zone.getZSpan()) / 2 + 1;
        BlockPos crowded = null;

        for (int radius = 0; radius <= maxRadius; radius++)
        {
            for (int dx = -radius; dx <= radius; dx++)
            {
                for (int dz = -radius; dz <= radius; dz++)
                {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius)
                    {
                        continue;
                    }
                    final BlockPos candidate = surfaceAt(level, center.getX() + dx, center.getZ() + dz);
                    if (candidate == null || !zone.isInside(new BlockPos(candidate.getX(), zone.minY(), candidate.getZ()))
                          || !colony.isCoordInColony(level, candidate) || !isBuildableSurface(level, candidate, 1))
                    {
                        continue;
                    }
                    if (!isNearExistingBuilding(colony, candidate))
                    {
                        return candidate;
                    }
                    if (crowded == null)
                    {
                        crowded = candidate;
                    }
                }
            }
        }
        return crowded;
    }

    @Nullable
    private static BlockPos surfaceAt(@NotNull final ServerLevel level, final int x, final int z)
    {
        final BlockPos column = new BlockPos(x, level.getMinBuildHeight(), z);
        if (!WorldUtil.isBlockLoaded(level, column))
        {
            return null;
        }
        final int y = Mth.clamp(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 3);
        return new BlockPos(x, y, z);
    }

    /**
     * Whether {@code height} blocks starting at {@code pos} are free and stand on a sturdy, dry, natural floor.
     */
    private static boolean isBuildableSurface(@NotNull final ServerLevel level, @NotNull final BlockPos pos, final int height)
    {
        for (int i = 0; i < height; i++)
        {
            final BlockState state = level.getBlockState(pos.above(i));
            if (!(state.isAir() || state.canBeReplaced()) || !state.getFluidState().isEmpty())
            {
                return false;
            }
        }
        final BlockPos floorPos = pos.below();
        final BlockState floor = level.getBlockState(floorPos);
        return !floor.isAir()
                 && floor.getFluidState().isEmpty()
                 && floor.isFaceSturdy(level, floorPos, Direction.UP)
                 && !floor.is(BlockTags.LOGS)
                 && !floor.is(BlockTags.LEAVES)
                 && !(floor.getBlock() instanceof AbstractBlockHut<?>);
    }

    private static boolean isNearExistingBuilding(@NotNull final IColony colony, @NotNull final BlockPos candidate)
    {
        for (final IBuilding existing : colony.getServerBuildingManager().getBuildings().values())
        {
            final BlockPos pos = existing.getPosition();
            if (Math.abs(pos.getX() - candidate.getX()) <= 2 && Math.abs(pos.getZ() - candidate.getZ()) <= 2)
            {
                return true;
            }
            final Tuple<BlockPos, BlockPos> corners = existing.getCorners();
            if (corners != null && !corners.getA().equals(corners.getB()))
            {
                final BoundingBox footprint = BoundingBox.fromCorners(corners.getA(), corners.getB());
                if (candidate.getX() >= footprint.minX() && candidate.getX() <= footprint.maxX()
                      && candidate.getZ() >= footprint.minZ() && candidate.getZ() <= footprint.maxZ())
                {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Makes sure someone can build the hut and queues its level-1 construction.
     *
     * @return a notice when construction could not be queued yet, otherwise null.
     */
    @Nullable
    private static Component queueConstruction(@NotNull final ServerPlayer player, @NotNull final IColony colony, @NotNull final IBuilding building, @NotNull final RtsZoneType zoneType)
    {
        if (building.getBuildingLevel() > 0 || building.isPendingConstruction())
        {
            return null;
        }
        if (RtsSandbox.isSandbox(player.server))
        {
            building.requestUpgrade(player, BlockPos.ZERO);
            return null;
        }

        if (building instanceof BuildingBuilder)
        {
            hireJoblessBuilder(colony, building);
            if (building.getAllAssignedCitizen().isEmpty())
            {
                return Component.translatable("minecolonies.rts.placement.builder_no_worker");
            }
            building.requestUpgrade(player, BlockPos.ZERO);
            return null;
        }

        hireBuilderInRange(colony, building.getPosition());
        if (!building.canBeBuiltByBuilder(1) && !hasBuilderInRange(colony, building.getPosition(), 1))
        {
            return hasBuilderInRange(colony, building.getPosition(), 0)
                     ? Component.translatable("minecolonies.rts.placement.wait_builder_level", zoneType.displayName())
                     : Component.translatable("minecolonies.rts.placement.need_builder", zoneType.displayName());
        }
        building.requestUpgrade(player, BlockPos.ZERO);
        return null;
    }

    private static void hireJoblessBuilder(@NotNull final IColony colony, @NotNull final IBuilding builderHut)
    {
        if (!builderHut.getAllAssignedCitizen().isEmpty())
        {
            return;
        }
        final WorkerBuildingModule module = builderHut.getModule(BuildingModules.BUILDER_WORK);
        final ICitizenData jobless = colony.getCitizenManager().getJoblessCitizen();
        if (module != null && !module.isFull() && jobless != null)
        {
            jobless.setPaused(false);
            module.assignCitizen(jobless);
        }
    }

    private static void hireBuilderInRange(@NotNull final IColony colony, @NotNull final BlockPos site)
    {
        for (final IBuilding candidate : colony.getServerBuildingManager().getBuildings().values())
        {
            if (candidate instanceof BuildingBuilder && candidate.getPosition().distSqr(site) <= BUILDER_RANGE_SQ && candidate.getAllAssignedCitizen().isEmpty())
            {
                hireJoblessBuilder(colony, candidate);
                if (!candidate.getAllAssignedCitizen().isEmpty())
                {
                    return;
                }
            }
        }
    }

    private static boolean hasBuilderInRange(@NotNull final IColony colony, @NotNull final BlockPos site, final int minLevel)
    {
        for (final IBuilding candidate : colony.getServerBuildingManager().getBuildings().values())
        {
            if (candidate instanceof BuildingBuilder
                  && candidate.getBuildingLevel() >= minLevel
                  && !candidate.getAllAssignedCitizen().isEmpty()
                  && candidate.getPosition().distSqr(site) <= BUILDER_RANGE_SQ)
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Applies zone-specific behaviour: lumberjack work area, guard patrol corners, mine guarding and farm fields.
     */
    private static void configureForZone(
      @NotNull final ServerLevel level,
      @NotNull final ServerPlayer player,
      @NotNull final IColony colony,
      @NotNull final IBuilding building,
      @NotNull final RtsZoneType zoneType,
      @NotNull final BoundingBox zone)
    {
        final BlockPos minCorner = new BlockPos(zone.minX(), zone.minY(), zone.minZ());
        final BlockPos maxCorner = new BlockPos(zone.maxX(), zone.maxY(), zone.maxZ());

        switch (zoneType)
        {
            case LOGGING ->
            {
                if (building instanceof BuildingLumberjack lumberjack)
                {
                    lumberjack.setRestrictedArea(minCorner, maxCorner);
                }
            }
            case DEFENSE ->
            {
                if (building instanceof AbstractBuildingGuards guards)
                {
                    guards.addPatrolTarget(minCorner);
                    guards.addPatrolTarget(maxCorner);
                }
            }
            case MINING ->
            {
                for (final IBuilding other : colony.getServerBuildingManager().getBuildings().values())
                {
                    if (other instanceof AbstractBuildingGuards guards && guards.getMinePos() == null)
                    {
                        guards.setMinePos(building.getPosition());
                    }
                }
            }
            case FARMING -> ensureFarmField(level, player, colony, building, zone);
            default ->
            {
            }
        }
    }

    private static void ensureFarmField(
      @NotNull final ServerLevel level,
      @NotNull final ServerPlayer player,
      @NotNull final IColony colony,
      @NotNull final IBuilding farm,
      @NotNull final BoundingBox zone)
    {
        final BuildingExtensionsModule fieldsModule = farm.getFirstModuleOccurance(BuildingExtensionsModule.class);
        final List<IBuildingExtension> fieldsInZone = colony.getServerBuildingManager().getBuildingExtensions(
          ext -> ext.getBuildingExtensionType() == BuildingExtensionRegistries.farmField.get() && zone.isInside(ext.getPosition()));

        if (!fieldsInZone.isEmpty())
        {
            for (final IBuildingExtension field : fieldsInZone)
            {
                if (field instanceof FarmField farmField && farmField.getSeed().isEmpty())
                {
                    farmField.setSeed(new ItemStack(Items.WHEAT_SEEDS));
                }
                if (fieldsModule != null && !field.isTaken())
                {
                    fieldsModule.assignExtension(field);
                }
            }
            return;
        }

        final Item scarecrowItem = ModBlocks.blockScarecrow.asItem();
        final boolean paysWithItems = requiresItems(player);
        if (paysWithItems && findItemSlot(player, scarecrowItem) < 0)
        {
            player.displayClientMessage(Component.translatable("minecolonies.rts.placement.missing_scarecrow"), false);
            return;
        }

        final BlockPos scarecrowPos = findScarecrowPosition(level, colony, zone, farm.getPosition());
        if (scarecrowPos == null)
        {
            return;
        }

        final BlockState lower = ModBlocks.blockScarecrow.defaultBlockState().setValue(BlockScarecrow.HALF, DoubleBlockHalf.LOWER);
        level.setBlockAndUpdate(scarecrowPos, lower);
        level.setBlockAndUpdate(scarecrowPos.above(), lower.setValue(BlockScarecrow.HALF, DoubleBlockHalf.UPPER));
        if (paysWithItems)
        {
            consumeItem(player, scarecrowItem);
        }

        final FarmField farmField = FarmField.create(scarecrowPos, level);
        if (farmField != null)
        {
            farmField.setSeed(new ItemStack(Items.WHEAT_SEEDS));
            colony.getServerBuildingManager().addBuildingExtension(farmField);
            if (fieldsModule != null)
            {
                fieldsModule.assignExtension(farmField);
            }
        }
    }

    @Nullable
    private static BlockPos findScarecrowPosition(@NotNull final ServerLevel level, @NotNull final IColony colony, @NotNull final BoundingBox zone, @NotNull final BlockPos hutPos)
    {
        final BlockPos center = zone.getCenter();
        for (final int minDistance : SCARECROW_HUT_DISTANCES)
        {
            BlockPos best = null;
            long bestDistSq = Long.MAX_VALUE;
            for (int x = zone.minX(); x <= zone.maxX(); x++)
            {
                for (int z = zone.minZ(); z <= zone.maxZ(); z++)
                {
                    if (Math.max(Math.abs(x - hutPos.getX()), Math.abs(z - hutPos.getZ())) < minDistance)
                    {
                        continue;
                    }
                    final BlockPos candidate = surfaceAt(level, x, z);
                    if (candidate == null || !colony.isCoordInColony(level, candidate) || !isBuildableSurface(level, candidate, 2))
                    {
                        continue;
                    }
                    final long distSq = (long) (x - center.getX()) * (x - center.getX()) + (long) (z - center.getZ()) * (z - center.getZ());
                    if (distSq < bestDistSq)
                    {
                        bestDistSq = distSq;
                        best = candidate;
                    }
                }
            }
            if (best != null)
            {
                return best;
            }
        }
        return null;
    }

    private static int findItemSlot(@NotNull final ServerPlayer player, @NotNull final Item item)
    {
        final var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            if (inventory.getItem(slot).is(item))
            {
                return slot;
            }
        }
        return -1;
    }

    private static void consumeItem(@NotNull final ServerPlayer player, @NotNull final Item item)
    {
        final int slot = findItemSlot(player, item);
        if (slot >= 0)
        {
            player.getInventory().removeItem(slot, 1);
        }
    }

    private static void giveOrDrop(@NotNull final ServerPlayer player, @NotNull final ItemStack stack)
    {
        if (!player.getInventory().add(stack))
        {
            player.drop(stack, false);
        }
    }
}
