package com.minecolonies.core.rts;

import com.ldtteam.structurize.storage.StructurePacks;
import com.minecolonies.api.IMinecoloniesAPI;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.eventbus.events.colony.ColonyCreatedModEvent;
import com.minecolonies.api.util.Log;
import com.minecolonies.api.util.constant.Constants;
import com.minecolonies.core.Network;
import com.minecolonies.core.network.messages.client.RtsGameStateMessage;
import com.minecolonies.core.tileentities.TileEntityColonyBuilding;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import com.minecolonies.api.colony.buildings.IBuilding;

/**
 * Turns a world created from the new game screen into a city game: stores the settings, founds the city around the
 * world spawn, applies the difficulty and puts the player in the commander's seat.
 */
@Mod.EventBusSubscriber(modid = Constants.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RtsCityGame
{
    /**
     * How far from the world spawn the town hall site may be.
     */
    private static final int SITE_SEARCH_RADIUS = 64;

    /**
     * Half size of the area that must be dry and roughly flat around the town hall.
     */
    private static final int SITE_HALF_SIZE = 4;

    /**
     * Largest height difference allowed within the town hall area.
     */
    private static final int SITE_MAX_SLOPE = 2;

    /**
     * Half size and height of the area cleared of trees around the town hall.
     */
    private static final int CLEARING_RADIUS = 14;
    private static final int CLEARING_HEIGHT = 40;

    /**
     * Starting materials at normal difficulty, scaled by the difficulty's multiplier.
     */
    private static final List<Kit> STARTING_KIT = List.of(
      new Kit(Items.OAK_LOG, 64),
      new Kit(Items.OAK_PLANKS, 128),
      new Kit(Items.COBBLESTONE, 128),
      new Kit(Items.STONE, 64),
      new Kit(Items.OAK_STAIRS, 32),
      new Kit(Items.OAK_SLAB, 32),
      new Kit(Items.OAK_FENCE, 16),
      new Kit(Items.GLASS_PANE, 32),
      new Kit(Items.TORCH, 32),
      new Kit(Items.WHITE_WOOL, 8),
      new Kit(Items.BREAD, 32));

    private record Kit(Item item, int count)
    {
    }

    private RtsCityGame()
    {
    }

    /**
     * The settings of the running city game, or null if this world is not one.
     */
    @Nullable
    public static RtsGameSettings settings(@Nullable final MinecraftServer server)
    {
        return server == null ? null : RtsGameSavedData.get(server).settings();
    }

    public static boolean isCityGame(@Nullable final MinecraftServer server)
    {
        return settings(server) != null;
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(@NotNull final PlayerEvent.PlayerLoggedInEvent event)
    {
        if (!(event.getEntity() instanceof ServerPlayer player))
        {
            return;
        }
        final MinecraftServer server = player.server;
        final RtsGameSavedData data = RtsGameSavedData.get(server);
        if (data.settings() == null)
        {
            final RtsGameSettings pending = RtsPendingGame.consume();
            if (pending == null || !server.isSingleplayer())
            {
                return;
            }
            data.setSettings(pending);
        }
        final RtsGameSettings settings = data.settings();

        server.setDifficulty(settings.difficulty().worldDifficulty(), true);
        server.setDifficultyLocked(true);
        setUpCommander(player, settings);

        if (!data.isFounded())
        {
            found(player, data, settings);
        }

        final IColony colony = colony(server, data);
        if (colony != null)
        {
            colony.getRaiderManager().setCanHaveRaiderEvents(settings.difficulty().raids() && !settings.mode().isSandbox());
            final BlockPos center = colony.getCenter();
            player.teleportTo(server.overworld(), center.getX() + 0.5D, center.getY() + 6.0D, center.getZ() + 0.5D, player.getYRot(), player.getXRot());
        }

        if (!data.isKitGiven() && settings.mode().gameType().isSurvival())
        {
            giveStartingKit(player, settings.difficulty());
            data.markKitGiven();
        }

        Network.getNetwork().sendToPlayer(new RtsGameStateMessage(settings, data.tutorialStep()), player);
    }

    @Nullable
    private static IColony colony(@NotNull final MinecraftServer server, @NotNull final RtsGameSavedData data)
    {
        return data.isFounded() ? IColonyManager.getInstance().getColonyByWorld(data.colonyId(), server.overworld()) : null;
    }

    /**
     * The player is only the commander's eye: invisible, untouchable and floating above the city.
     */
    private static void setUpCommander(@NotNull final ServerPlayer player, @NotNull final RtsGameSettings settings)
    {
        player.setGameMode(settings.mode().gameType());
        player.getAbilities().invulnerable = true;
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.setInvisible(true);
        player.setSilent(true);
    }

    /**
     * Places the town hall on a dry, flat spot near the world spawn and founds the colony around it.
     */
    private static void found(@NotNull final ServerPlayer player, @NotNull final RtsGameSavedData data, @NotNull final RtsGameSettings settings)
    {
        final ServerLevel level = player.server.overworld();
        if (IColonyManager.getInstance().getIColonyByOwner(level, player) != null)
        {
            final IColony owned = IColonyManager.getInstance().getIColonyByOwner(level, player);
            data.markFounded(owned.getID());
            return;
        }

        final BlockPos site = findTownHallSite(level, level.getSharedSpawnPos());
        clearTrees(level, site);
        final BlockState hallState = ModBlocks.blockHutTownHall.defaultBlockState();
        level.setBlockAndUpdate(site, hallState);
        if (!(level.getBlockEntity(site) instanceof TileEntityColonyBuilding hut))
        {
            Log.getLogger().error("City game: could not place the town hall at {}", site);
            level.removeBlock(site, false);
            return;
        }

        final String pack = StructurePacks.hasPack(settings.stylePack()) ? settings.stylePack() : RtsGameSettings.DEFAULT_STYLE_PACK;
        hut.setStructurePack(StructurePacks.getStructurePack(pack));
        hut.setBlueprintPath(RtsBlueprintResolver.resolveFallbackBlueprintPath(pack, "townhall"));

        final IColony colony = IColonyManager.getInstance().createColony(level, site, player, settings.cityName(), pack);
        colony.getServerBuildingManager().addNewBuilding(hut, level);
        IMinecoloniesAPI.getInstance().getEventBus().post(new ColonyCreatedModEvent(colony));
        final IBuilding townHall = colony.getServerBuildingManager().getBuilding(site);
        if (settings.mode().isSandbox() && townHall != null)
        {
            RtsSandbox.buildInstantly(townHall, player);
        }

        level.setDefaultSpawnPos(site.above(), 0.0F);
        data.markFounded(colony.getID());
        Log.getLogger().info("City game: founded {} at {}", settings.cityName(), site);
    }

    /**
     * Searches outward from the spawn for a dry, roughly flat surface, first in the open, then also under trees;
     * falls back to the spawn column.
     */
    @NotNull
    static BlockPos findTownHallSite(@NotNull final ServerLevel level, @NotNull final BlockPos spawn)
    {
        final BlockPos open = searchSite(level, spawn, true);
        if (open != null)
        {
            return open;
        }
        final BlockPos wooded = searchSite(level, spawn, false);
        return wooded != null ? wooded : surface(level, spawn.getX(), spawn.getZ());
    }

    @Nullable
    private static BlockPos searchSite(@NotNull final ServerLevel level, @NotNull final BlockPos spawn, final boolean openOnly)
    {
        for (int radius = 0; radius <= SITE_SEARCH_RADIUS; radius += 2)
        {
            for (int dx = -radius; dx <= radius; dx += 2)
            {
                for (int dz = -radius; dz <= radius; dz += 2)
                {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius)
                    {
                        continue;
                    }
                    final BlockPos candidate = surface(level, spawn.getX() + dx, spawn.getZ() + dz);
                    if (isGoodSite(level, candidate, openOnly))
                    {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    @NotNull
    private static BlockPos surface(@NotNull final ServerLevel level, final int x, final int z)
    {
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    private static boolean isGoodSite(@NotNull final ServerLevel level, @NotNull final BlockPos center, final boolean openOnly)
    {
        if (openOnly && hasCanopy(level, center))
        {
            return false;
        }
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int dx = -SITE_HALF_SIZE; dx <= SITE_HALF_SIZE; dx++)
        {
            for (int dz = -SITE_HALF_SIZE; dz <= SITE_HALF_SIZE; dz++)
            {
                final BlockPos top = surface(level, center.getX() + dx, center.getZ() + dz);
                final BlockState ground = level.getBlockState(top.below());
                if (!ground.getFluidState().isEmpty() || !level.getBlockState(top).getFluidState().isEmpty()
                      || ground.is(BlockTags.LEAVES) || ground.is(BlockTags.LOGS) || ground.is(BlockTags.ICE) || !ground.isSolid())
                {
                    return false;
                }
                minY = Math.min(minY, top.getY());
                maxY = Math.max(maxY, top.getY());
                if (maxY - minY > SITE_MAX_SLOPE)
                {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Fells the trees around the town hall so the camera has a clear view and builders have room.
     */
    private static void clearTrees(@NotNull final ServerLevel level, @NotNull final BlockPos site)
    {
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -CLEARING_RADIUS; dx <= CLEARING_RADIUS; dx++)
        {
            for (int dz = -CLEARING_RADIUS; dz <= CLEARING_RADIUS; dz++)
            {
                for (int dy = 0; dy <= CLEARING_HEIGHT; dy++)
                {
                    pos.set(site.getX() + dx, site.getY() + dy, site.getZ() + dz);
                    final BlockState state = level.getBlockState(pos);
                    if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(Blocks.VINE) || state.is(Blocks.BAMBOO) || state.is(Blocks.COCOA))
                    {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        }
    }

    /**
     * Whether leaves hang over any column of a wider area around the site, i.e. it lies in a forest.
     */
    private static boolean hasCanopy(@NotNull final ServerLevel level, @NotNull final BlockPos center)
    {
        final int reach = SITE_HALF_SIZE * 2;
        for (int dx = -reach; dx <= reach; dx += 2)
        {
            for (int dz = -reach; dz <= reach; dz += 2)
            {
                final int x = center.getX() + dx;
                final int z = center.getZ() + dz;
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) > level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private static void giveStartingKit(@NotNull final ServerPlayer player, @NotNull final RtsGameDifficulty difficulty)
    {
        for (final Kit kit : STARTING_KIT)
        {
            int remaining = difficulty.scale(kit.count());
            while (remaining > 0)
            {
                final int amount = Math.min(remaining, kit.item().getMaxStackSize());
                final ItemStack stack = new ItemStack(kit.item(), amount);
                if (!player.getInventory().add(stack))
                {
                    player.drop(stack, false);
                }
                remaining -= amount;
            }
        }
    }
}
