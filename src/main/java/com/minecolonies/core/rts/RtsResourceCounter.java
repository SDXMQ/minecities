package com.minecolonies.core.rts;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.minecolonies.api.util.WorldUtil;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingWareHouse;
import com.minecolonies.core.tileentities.TileEntityRack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.common.Tags;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Counts the colony's stored food, wood, stone and minerals: warehouse racks, hut inventories and every container
 * placed inside the colony's storage zones.
 */
public final class RtsResourceCounter
{
    public enum Category
    {
        FOOD,
        WOOD,
        STONE,
        MINERALS,
        OTHER
    }

    private RtsResourceCounter()
    {
    }

    @NotNull
    public static Category classify(@NotNull final ItemStack stack)
    {
        if (stack.isEmpty())
        {
            return Category.OTHER;
        }
        if (stack.isEdible() || stack.is(Tags.Items.CROPS) || stack.is(ItemTags.FISHES) || stack.is(Tags.Items.SEEDS))
        {
            return Category.FOOD;
        }
        if (stack.is(ItemTags.LOGS) || stack.is(ItemTags.PLANKS))
        {
            return Category.WOOD;
        }
        if (stack.is(Tags.Items.STONE) || stack.is(Tags.Items.COBBLESTONE) || stack.is(ItemTags.STONE_BRICKS))
        {
            return Category.STONE;
        }
        if (stack.is(Tags.Items.INGOTS) || stack.is(Tags.Items.GEMS) || stack.is(Tags.Items.ORES) || stack.is(Tags.Items.RAW_MATERIALS) || stack.is(ItemTags.COALS))
        {
            return Category.MINERALS;
        }
        return Category.OTHER;
    }

    /**
     * Sums the colony's resources.
     *
     * @param storageContainers containers inside the colony's storage zones (see {@link #findContainers}).
     */
    @NotNull
    public static RtsColonySnapshot.Resources count(@NotNull final ServerLevel level, @NotNull final IColony colony, @NotNull final List<BlockPos> storageContainers)
    {
        final Tally tally = new Tally();
        final Set<BlockPos> visited = new HashSet<>();

        for (final IBuilding building : colony.getServerBuildingManager().getBuildings().values())
        {
            if (building instanceof BuildingWareHouse warehouse)
            {
                for (final BlockPos pos : warehouse.getContainers())
                {
                    countContainer(level, pos, visited, tally);
                }
            }
            else if (visited.add(building.getPosition()) && WorldUtil.isBlockLoaded(level, building.getPosition()))
            {
                final AbstractTileEntityColonyBuilding hut = building.getTileEntity();
                if (hut != null && hut.getInventory() != null)
                {
                    countHandler(hut.getInventory(), tally);
                }
            }
        }
        for (final BlockPos pos : storageContainers)
        {
            countContainer(level, pos, visited, tally);
        }
        return tally.toResources();
    }

    /**
     * Finds all racks and containers inside the given boxes. Unloaded chunks are skipped.
     */
    @NotNull
    public static List<BlockPos> findContainers(@NotNull final ServerLevel level, @NotNull final List<BoundingBox> boxes)
    {
        final List<BlockPos> found = new ArrayList<>();
        final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (final BoundingBox box : boxes)
        {
            for (int x = box.minX(); x <= box.maxX(); x++)
            {
                for (int z = box.minZ(); z <= box.maxZ(); z++)
                {
                    if (!WorldUtil.isBlockLoaded(level, cursor.set(x, box.minY(), z)))
                    {
                        continue;
                    }
                    for (int y = box.minY(); y <= box.maxY(); y++)
                    {
                        final BlockEntity blockEntity = level.getBlockEntity(cursor.set(x, y, z));
                        if (blockEntity instanceof TileEntityRack || blockEntity instanceof Container)
                        {
                            found.add(cursor.immutable());
                        }
                    }
                }
            }
        }
        return found;
    }

    private static void countContainer(@NotNull final ServerLevel level, @NotNull final BlockPos pos, @NotNull final Set<BlockPos> visited, @NotNull final Tally tally)
    {
        if (!visited.add(pos.immutable()) || !WorldUtil.isBlockLoaded(level, pos))
        {
            return;
        }
        final BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof TileEntityRack rack)
        {
            for (final Map.Entry<ItemStorage, Integer> entry : rack.getAllContent().entrySet())
            {
                tally.add(entry.getKey().getItemStack(), Math.max(0, entry.getValue()));
            }
        }
        else if (blockEntity instanceof Container container)
        {
            for (int slot = 0; slot < container.getContainerSize(); slot++)
            {
                final ItemStack stack = container.getItem(slot);
                tally.add(stack, stack.getCount());
            }
        }
    }

    private static void countHandler(@NotNull final IItemHandler handler, @NotNull final Tally tally)
    {
        for (int slot = 0; slot < handler.getSlots(); slot++)
        {
            final ItemStack stack = handler.getStackInSlot(slot);
            tally.add(stack, stack.getCount());
        }
    }

    private static final class Tally
    {
        private long food;
        private long wood;
        private long stone;
        private long minerals;

        void add(@NotNull final ItemStack stack, final int count)
        {
            if (count <= 0)
            {
                return;
            }
            switch (classify(stack))
            {
                case FOOD -> food += count;
                case WOOD -> wood += count;
                case STONE -> stone += count;
                case MINERALS -> minerals += count;
                default ->
                {
                }
            }
        }

        RtsColonySnapshot.Resources toResources()
        {
            return new RtsColonySnapshot.Resources(saturate(food), saturate(wood), saturate(stone), saturate(minerals));
        }

        private static int saturate(final long value)
        {
            return (int) Math.min(Integer.MAX_VALUE, value);
        }
    }
}
