package com.minecolonies.core.client.rts;

import com.ldtteam.blockui.Pane;
import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.blueprints.v1.BlueprintTagUtils;
import com.ldtteam.structurize.client.gui.WindowExtendedBuildTool;
import com.ldtteam.structurize.storage.StructurePackMeta;
import com.ldtteam.structurize.storage.StructurePacks;
import com.ldtteam.structurize.storage.rendering.RenderingCache;
import com.ldtteam.structurize.storage.rendering.types.BlueprintPreviewData;
import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.configuration.RtsZonePlacementMode;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.util.Log;
import com.minecolonies.core.MineColonies;
import com.minecolonies.core.Network;
import com.minecolonies.core.blocks.huts.BlockHutTownHall;
import com.minecolonies.core.client.gui.WindowBuildBuilding;
import com.minecolonies.core.client.gui.WindowInteraction;
import com.minecolonies.core.client.gui.citizen.MainWindowCitizen;
import com.minecolonies.core.network.messages.server.GetColonyInfoMessage;
import com.minecolonies.core.network.messages.server.RtsCitizenCommandMessage;
import com.minecolonies.core.network.messages.server.RtsClaimMilestoneMessage;
import com.minecolonies.core.network.messages.server.RtsModeMessage;
import com.minecolonies.core.network.messages.server.RtsZoneActionMessage;
import com.minecolonies.core.network.messages.server.SwitchBuildingWithToolMessage;
import com.minecolonies.core.network.messages.server.colony.building.BuildRequestMessage;
import com.minecolonies.core.rts.RtsBlueprintResolver;
import com.minecolonies.core.rts.RtsZoneData;
import com.minecolonies.core.rts.RtsZoneType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;

import static com.ldtteam.structurize.api.util.constant.Constants.GROUNDSTYLE_RELATIVE;

/**
 * Everything RTS mode can do on the player's behalf: send commands to the server and open MineColonies and
 * Structurize windows remotely, without walking to the hut.
 */
public final class RtsActions
{
    private RtsActions()
    {
    }

    public static void announceMode(final boolean active)
    {
        Network.getNetwork().sendToServer(new RtsModeMessage(active));
    }

    public static void submitZone(@NotNull final BlockPos anchor, @NotNull final BlockPos corner, @NotNull final RtsZoneType type, @NotNull final RtsZonePlacementMode mode)
    {
        Network.getNetwork().sendToServer(RtsZoneActionMessage.create(anchor, corner, type, mode));
        if (mode == RtsZonePlacementMode.MODE_B_BLUEPRINT_PREVIEW)
        {
            openBlueprintPreview(groundCenter(anchor, corner), type);
        }
    }

    public static void removeZonesInArea(@NotNull final BlockPos anchor, @NotNull final BlockPos corner)
    {
        Network.getNetwork().sendToServer(RtsZoneActionMessage.removeArea(anchor, corner));
    }

    public static void undoLastZone()
    {
        Network.getNetwork().sendToServer(RtsZoneActionMessage.undo());
    }

    public static void claimMilestone()
    {
        final int colonyId = RtsClientState.snapshot().colonyId();
        if (colonyId > 0)
        {
            Network.getNetwork().sendToServer(new RtsClaimMilestoneMessage(colonyId));
        }
    }

    public static void commandCitizens(@NotNull final Collection<Integer> entityIds, @Nullable final BlockPos target, @Nullable final String jobId)
    {
        final int colonyId = RtsClientState.snapshot().colonyId();
        if (colonyId > 0 && !entityIds.isEmpty())
        {
            Network.getNetwork().sendToServer(new RtsCitizenCommandMessage(colonyId, List.copyOf(entityIds), target, jobId));
        }
    }

    /**
     * Right click in RTS mode on a world position that is not a citizen.
     * Buildings open their window (Shift: upgrade, Alt: build options), unfounded town halls open the founding dialog,
     * zones open the blueprint preview of their hut when hybrid right click is enabled.
     */
    public static void interactWithWorld(@NotNull final Minecraft mc, @NotNull final BlockPos hitPos, @NotNull final RtsZoneType activeZone, final boolean shift, final boolean alt)
    {
        if (mc.level == null)
        {
            return;
        }

        final boolean hybridPreview = MineColonies.getConfig().getClient().rtsHybridRightClickModeB.get();
        final RtsZoneData zone = RtsClientState.zoneAt(hitPos);

        IBuildingView building = RtsMousePicker.pickBuildingView(mc, hitPos);
        if (building == null && zone != null && zone.linkedBuildingPos() != null)
        {
            building = RtsMousePicker.pickBuildingView(mc, zone.linkedBuildingPos());
        }

        if (building != null)
        {
            if (alt && hybridPreview)
            {
                new WindowBuildBuilding(building.getColony(), building).open();
            }
            else if (shift)
            {
                requestUpgrade(building);
            }
            else
            {
                building.openGui(false);
            }
            RtsTutorial.onBuildingOpened();
            return;
        }

        if (mc.level.getBlockState(hitPos).getBlock() instanceof BlockHutTownHall)
        {
            if (System.currentTimeMillis() > BlockHutTownHall.timeout)
            {
                Network.getNetwork().sendToServer(new GetColonyInfoMessage(hitPos));
                BlockHutTownHall.timeout = System.currentTimeMillis() + 1000L;
            }
            return;
        }

        if (hybridPreview && (zone != null || alt))
        {
            final RtsZoneType type = zone != null ? zone.type() : activeZone;
            openBlueprintPreview(zone != null && zone.linkedBuildingPos() != null ? zone.linkedBuildingPos() : hitPos.above(), type);
        }
    }

    public static void requestUpgrade(@NotNull final IBuildingView building)
    {
        Network.getNetwork().sendToServer(new BuildRequestMessage(building, BuildRequestMessage.Mode.BUILD, BlockPos.ZERO));
        final Minecraft mc = Minecraft.getInstance();
        mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.building.upgrade_requested", building.getBuildingLevel() + 1), false);
        playUiSound();
    }

    public static void openCitizenWindow(@NotNull final AbstractEntityCitizen citizen, final boolean mainWindow)
    {
        final ICitizenDataView view = citizen.getCitizenDataView();
        if (view == null)
        {
            return;
        }
        if (mainWindow)
        {
            new MainWindowCitizen(view).open();
        }
        else
        {
            new WindowInteraction(view).open();
        }
    }

    /**
     * Opens the Structurize build tool at {@code targetPos} pre-loaded with the level-1 blueprint of the zone's hut ("Mode B").
     */
    public static void openBlueprintPreview(@NotNull final BlockPos targetPos, @NotNull final RtsZoneType zoneType)
    {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null)
        {
            return;
        }

        final IBuildingView existing = RtsMousePicker.pickBuildingView(mc, targetPos);
        if (existing != null && existing.getColony() != null)
        {
            new WindowBuildBuilding(existing.getColony(), existing).open();
            return;
        }

        final AbstractBlockHut<?> hutBlock = zoneType.hutBlock();
        final String pack = selectStructurePack();
        final Blueprint blueprint = hutBlock == null ? null : RtsBlueprintResolver.findLevelOneBlueprint(pack, hutBlock, zoneType.schematicName());

        final BlueprintPreviewData preview = RenderingCache.getOrCreateBlueprintPreviewData("blueprint");
        preview.setPos(targetPos);
        final WindowExtendedBuildTool window = new WindowExtendedBuildTool(targetPos, GROUNDSTYLE_RELATIVE);
        if (blueprint != null)
        {
            preview.setBlueprint(blueprint);
            preview.syncChangesToServer();
            window.selectedBlueprint = blueprint;
            final Pane manipulator = window.findPaneByID("manipulator");
            if (manipulator != null)
            {
                manipulator.setVisible(true);
            }
        }
        else if (hutBlock != null)
        {
            preview.setBlueprintFuture(StructurePacks.findBlueprintFuture(
              pack,
              bp -> !BlueprintTagUtils.isInvisible(bp) && bp.getBlockState(bp.getPrimaryBlockOffset()).getBlock() == hutBlock));
        }

        if (hutBlock != null)
        {
            Network.getNetwork().sendToServer(new SwitchBuildingWithToolMessage(new net.minecraft.world.item.ItemStack(hutBlock)));
        }
        window.open();
        mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.preview.opened", zoneType.displayName()), false);
    }

    /**
     * The colony view of the colony the server says the player manages, falling back to the nearest one.
     */
    @Nullable
    public static IColonyView managedColonyView(@NotNull final Minecraft mc)
    {
        if (mc.level == null || mc.player == null)
        {
            return null;
        }
        final int colonyId = RtsClientState.snapshot().colonyId();
        if (colonyId > 0)
        {
            final IColonyView view = IColonyManager.getInstance().getColonyView(colonyId, mc.level.dimension());
            if (view != null)
            {
                return view;
            }
        }
        return IColonyManager.getInstance().getClosestColonyView(mc.level, mc.player.blockPosition());
    }

    public static void playUiSound()
    {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player != null)
        {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25F, 1.0F);
        }
    }

    @NotNull
    private static BlockPos groundCenter(@NotNull final BlockPos anchor, @NotNull final BlockPos corner)
    {
        final Minecraft mc = Minecraft.getInstance();
        final int x = (anchor.getX() + corner.getX()) / 2;
        final int z = (anchor.getZ() + corner.getZ()) / 2;
        int y = Math.max(anchor.getY(), corner.getY()) + 1;
        if (mc.level != null && mc.level.hasChunkAt(new BlockPos(x, y, z)))
        {
            final int ground = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (ground > mc.level.getMinBuildHeight())
            {
                y = ground;
            }
        }
        return new BlockPos(x, y, z);
    }

    /**
     * Selects the colony's structure pack in Structurize (falling back to the default) and returns its name.
     */
    @NotNull
    private static String selectStructurePack()
    {
        final IColonyView colony = managedColonyView(Minecraft.getInstance());
        final String preferred = colony != null && !colony.getStructurePack().isEmpty() ? colony.getStructurePack() : RtsBlueprintResolver.DEFAULT_STYLE_PACK;
        try
        {
            if (StructurePacks.hasPack(preferred))
            {
                StructurePacks.switchSelectedPack(preferred);
            }
            else
            {
                StructurePacks.ensureSelectedPack();
            }
            final StructurePackMeta selected = StructurePacks.getSelectedPack();
            if (selected != null && selected.getName() != null && !selected.getName().isEmpty())
            {
                return selected.getName();
            }
        }
        catch (final RuntimeException e)
        {
            Log.getLogger().debug("RTS: could not select structure pack {}", preferred, e);
        }
        return preferred;
    }

    /**
     * Job id of the zone's default job, used when ordering citizens into a zone with no explicit job selected.
     */
    @Nullable
    public static String defaultJobOf(@Nullable final RtsZoneData zone)
    {
        if (zone == null)
        {
            return null;
        }
        final ResourceLocation job = zone.type().defaultJobId();
        return job == null ? null : job.getPath();
    }
}
