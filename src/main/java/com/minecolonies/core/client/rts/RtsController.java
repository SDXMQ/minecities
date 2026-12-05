package com.minecolonies.core.client.rts;

import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.MineColonies;
import com.minecolonies.core.rts.RtsZoneBounds;
import com.minecolonies.core.rts.RtsZoneData;
import com.minecolonies.core.rts.RtsZoneService;
import com.minecolonies.core.rts.RtsZoneCategory;
import com.minecolonies.core.rts.RtsZoneType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Client brain of RTS mode: toggling, the camera, keyboard and mouse input, hover, drag and citizen selection.
 * Rendering and HUD read their state from here; world-changing actions go through {@link RtsActions}.
 */
public final class RtsController
{
    /**
     * Cursor travel, in window pixels, that turns a click into a drag.
     */
    public static final double DRAG_THRESHOLD_PX = 6.0D;

    /**
     * Window border, in pixels, that scrolls the camera when the cursor rests in it.
     */
    private static final int EDGE_SCROLL_BORDER_PX = 4;

    /**
     * Pick distance of mouse rays.
     */
    public static final double PICK_DISTANCE = 192.0D;

    /**
     * Speed multiplier while the sprint key is held.
     */
    private static final double FAST_PAN_FACTOR = 2.5D;

    /**
     * Maximum frame time fed to the camera, so a stall does not teleport it.
     */
    private static final double MAX_FRAME_SECONDS = 0.1D;

    private static final RtsCamera    CAMERA = new RtsCamera();
    private static final RtsToolState TOOLS  = new RtsToolState();

    private static final Set<Integer> SELECTED_CITIZENS = new LinkedHashSet<>();

    private static boolean active;
    /**
     * City games never leave the strategy view.
     */
    private static boolean locked;
    private static int     idleCursor = -1;
    private static boolean helpVisible;
    private static long    lastFrameNanos;

    private static boolean middleDragging;
    private static double  lastMouseX;
    private static double  lastMouseY;

    private static boolean  leftDown;
    private static boolean  dragging;
    private static boolean  boxSelecting;
    private static double   pressScreenX;
    private static double   pressScreenY;
    @Nullable
    private static BlockPos dragAnchor;
    @Nullable
    private static BlockPos dragCorner;

    @Nullable
    private static BlockPos hoveredBlock;
    @Nullable
    private static BlockPos hoveredBuilding;
    @Nullable
    private static Entity   hoveredCitizen;

    private RtsController()
    {
    }

    // ------------------------------------------------------------------ state accessors

    public static boolean isActive()
    {
        return active;
    }

    @NotNull
    public static RtsCamera camera()
    {
        return CAMERA;
    }

    @NotNull
    public static RtsToolState tools()
    {
        return TOOLS;
    }

    public static boolean isHelpVisible()
    {
        return helpVisible;
    }

    @NotNull
    public static Set<Integer> selectedCitizens()
    {
        return Collections.unmodifiableSet(SELECTED_CITIZENS);
    }

    @Nullable
    public static BlockPos hoveredBlock()
    {
        return hoveredBlock;
    }

    @Nullable
    public static BlockPos hoveredBuilding()
    {
        return hoveredBuilding;
    }

    @Nullable
    public static Entity hoveredCitizen()
    {
        return hoveredCitizen;
    }

    public static boolean isDragging()
    {
        return dragging && dragAnchor != null && dragCorner != null;
    }

    public static boolean isBoxSelecting()
    {
        return boxSelecting;
    }

    /**
     * The exact box the current drag would create, identical to what the server will compute.
     */
    @Nullable
    public static BoundingBox dragBox()
    {
        final Minecraft mc = Minecraft.getInstance();
        if (!isDragging() || mc.level == null)
        {
            return null;
        }
        return RtsZoneBounds.fromDrag(dragAnchor, dragCorner, mc.level.getMinBuildHeight(), mc.level.getMaxBuildHeight());
    }

    /**
     * Predicted server verdict of the current drag. Erasing is always allowed.
     */
    @NotNull
    public static RtsDragCheck.Verdict dragVerdict()
    {
        final BoundingBox box = dragBox();
        if (box == null || TOOLS.deleteMode() || boxSelecting)
        {
            return RtsDragCheck.Verdict.VALID;
        }
        final Minecraft mc = Minecraft.getInstance();
        final IColonyView colony = RtsActions.managedColonyView(mc);
        return RtsDragCheck.check(box, RtsClientState.snapshot().zones(), pos -> colony != null && mc.level != null && colony.isCoordInColony(mc.level, pos));
    }

    // ------------------------------------------------------------------ mode toggle

    public static void toggle(@NotNull final Minecraft mc)
    {
        if (locked)
        {
            mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.mode.locked"), false);
            return;
        }
        if (active)
        {
            deactivate(mc);
        }
        else
        {
            activate(mc);
        }
    }

    /**
     * Enters the strategy view for good: the toggle key no longer leaves it until the world is left.
     */
    public static void lockActive(@NotNull final Minecraft mc)
    {
        locked = true;
        if (!active)
        {
            activate(mc);
        }
    }

    private static void activate(@NotNull final Minecraft mc)
    {
        if (mc.player == null || mc.level == null)
        {
            return;
        }
        active = true;
        resetInteraction();
        RtsKeyMappings.drainAll();
        TOOLS.setPlacementMode(MineColonies.getConfig().getClient().rtsZonePlacementMode.get());

        final Vec3 playerPos = mc.player.position();
        CAMERA.snapTo(playerPos.x, sampleGroundY(mc, playerPos.x, playerPos.z, playerPos.y), playerPos.z, mc.player.getYRot());
        lastFrameNanos = 0L;

        mc.player.setDeltaMovement(0.0D, mc.player.getDeltaMovement().y, 0.0D);
        mc.mouseHandler.releaseMouse();
        RtsActions.announceMode(true);
        mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.mode.entered", keyName(RtsKeyMappings.TOGGLE_HELP.get())), false);
    }

    public static void deactivate(@NotNull final Minecraft mc)
    {
        if (!active)
        {
            return;
        }
        active = false;
        resetInteraction();
        SELECTED_CITIZENS.clear();
        if (mc.screen == null)
        {
            mc.mouseHandler.grabMouse();
        }
        if (mc.getConnection() != null)
        {
            RtsActions.announceMode(false);
        }
        mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.mode.left"), false);
    }

    /**
     * Called when the client leaves a world: forget everything without talking to the server.
     */
    public static void reset()
    {
        RtsNotifications.clear();
        active = false;
        locked = false;
        helpVisible = false;
        resetInteraction();
        SELECTED_CITIZENS.clear();
        RtsClientState.reset();
    }

    private static void resetInteraction()
    {
        leftDown = false;
        dragging = false;
        boxSelecting = false;
        dragAnchor = null;
        dragCorner = null;
        middleDragging = false;
        hoveredBlock = null;
        hoveredBuilding = null;
        hoveredCitizen = null;
    }

    // ------------------------------------------------------------------ tick

    /**
     * Start of client tick: swallow vanilla key presses that make no sense from the RTS camera, before vanilla handles them.
     * The hotbar number keys open building catalog tabs instead.
     */
    public static void onTickStart(@NotNull final Minecraft mc)
    {
        if (!active || mc.player == null)
        {
            return;
        }
        final KeyMapping[] hotbar = mc.options.keyHotbarSlots;
        final RtsZoneCategory[] categories = RtsZoneCategory.values();
        for (int i = 0; i < hotbar.length; i++)
        {
            while (hotbar[i].consumeClick())
            {
                if (i < categories.length)
                {
                    selectCategory(mc, categories[i]);
                }
            }
        }
        for (final KeyMapping blocked : Arrays.asList(mc.options.keyInventory, mc.options.keyDrop, mc.options.keySwapOffhand, mc.options.keyPickItem, mc.options.keyTogglePerspective))
        {
            while (blocked.consumeClick())
            {
                // Swallowed: these would act on the player avatar, not on the colony.
            }
        }
    }

    /**
     * End of client tick: RTS key bindings, hover picking and selection upkeep.
     */
    public static void onTickEnd(@NotNull final Minecraft mc)
    {
        if (mc.player == null || mc.level == null)
        {
            if (active)
            {
                reset();
            }
            return;
        }

        while (RtsKeyMappings.TOGGLE_RTS_CAMERA.get().consumeClick())
        {
            toggle(mc);
        }
        if (locked && !active)
        {
            activate(mc);
        }
        if (!active)
        {
            return;
        }

        handleKeys(mc);
        pruneSelection(mc);

        if (mc.screen != null)
        {
            resetInteraction();
            return;
        }
        if (mc.mouseHandler.isMouseGrabbed())
        {
            mc.mouseHandler.releaseMouse();
        }
        updateHover(mc);
        CAMERA.setTargetGroundY(sampleGroundY(mc, CAMERA.targetPivotX(), CAMERA.targetPivotZ(), CAMERA.pivot().y));
    }

    private static void handleKeys(@NotNull final Minecraft mc)
    {
        while (RtsKeyMappings.UNDO.get().consumeClick())
        {
            RtsActions.undoLastZone();
        }
        while (RtsKeyMappings.CYCLE_ZONE_TYPE.get().consumeClick())
        {
            TOOLS.cycleZone();
            announceTool(mc);
        }
        while (RtsKeyMappings.TOGGLE_DELETE_MODE.get().consumeClick())
        {
            toggleDeleteMode(mc);
        }
        while (RtsKeyMappings.CYCLE_CITIZEN_JOB.get().consumeClick())
        {
            cycleJob(mc);
        }
        while (RtsKeyMappings.TOGGLE_PLACEMENT_MODE.get().consumeClick())
        {
            cyclePlacementMode(mc);
        }
        while (RtsKeyMappings.FOCUS_TOWN_HALL.get().consumeClick())
        {
            focusTownHall(mc);
        }
        while (RtsKeyMappings.FIND_IDLE_CITIZEN.get().consumeClick())
        {
            focusNextIdleCitizen(mc);
        }
        while (RtsKeyMappings.TOGGLE_CITY_PANEL.get().consumeClick())
        {
            RtsCityPanel.toggle();
        }
        while (RtsKeyMappings.CYCLE_SPEED.get().consumeClick())
        {
            RtsGameClient.cycleSpeed(mc);
        }
        while (RtsKeyMappings.TOGGLE_HELP.get().consumeClick())
        {
            helpVisible = !helpVisible;
            RtsActions.playUiSound();
        }
    }

    // ------------------------------------------------------------------ tool changes (keys and toolbar)

    public static void selectZone(@NotNull final Minecraft mc, @NotNull final RtsZoneType type)
    {
        TOOLS.selectZone(type);
        announceTool(mc);
    }

    public static void selectCategory(@NotNull final Minecraft mc, @NotNull final RtsZoneCategory category)
    {
        TOOLS.selectCategory(category);
        announceTool(mc);
    }

    public static void toggleDeleteMode(@NotNull final Minecraft mc)
    {
        TOOLS.toggleDeleteMode();
        announceTool(mc);
    }

    public static void cycleJob(@NotNull final Minecraft mc)
    {
        mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.tool.job", TOOLS.cycleJob().displayName()), false);
        RtsActions.playUiSound();
    }

    public static void cyclePlacementMode(@NotNull final Minecraft mc)
    {
        final var mode = TOOLS.cyclePlacementMode();
        MineColonies.getConfig().getClient().rtsZonePlacementMode.set(mode);
        mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.tool.placement", mode.displayName()), false);
        RtsActions.playUiSound();
    }

    public static void toggleHelp()
    {
        helpVisible = !helpVisible;
        RtsActions.playUiSound();
    }

    private static void announceTool(@NotNull final Minecraft mc)
    {
        mc.gui.setOverlayMessage(TOOLS.deleteMode()
                                   ? Component.translatable("minecolonies.rts.tool.erase")
                                   : Component.translatable("minecolonies.rts.tool.zone", TOOLS.zoneType().displayName()), false);
        RtsActions.playUiSound();
    }

    public static void focusOn(@NotNull final BlockPos pos)
    {
        CAMERA.focusOn(pos.getX() + 0.5D, pos.getZ() + 0.5D);
    }

    public static void focusTownHall(@NotNull final Minecraft mc)
    {
        RtsTutorial.onTownHallFocused();
        final IColonyView colony = RtsActions.managedColonyView(mc);
        if (colony != null && colony.getCenter() != null)
        {
            CAMERA.focusOn(colony.getCenter().getX() + 0.5D, colony.getCenter().getZ() + 0.5D);
        }
        else if (mc.player != null)
        {
            CAMERA.focusOn(mc.player.getX(), mc.player.getZ());
        }
    }

    /**
     * Jumps to the next citizen without a job and selects it, cycling through all of them on repeated use.
     */
    public static void focusNextIdleCitizen(@NotNull final Minecraft mc)
    {
        final IColonyView colony = RtsActions.managedColonyView(mc);
        if (colony == null || mc.level == null)
        {
            return;
        }
        final List<Entity> idle = new ArrayList<>();
        for (final ICitizenDataView citizen : colony.getCitizens().values())
        {
            final Entity entity = mc.level.getEntity(citizen.getEntityId());
            if ((citizen.getJob() == null || citizen.getJob().isEmpty()) && entity != null && entity.isAlive())
            {
                idle.add(entity);
            }
        }
        if (idle.isEmpty())
        {
            mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.idle.none"), false);
            return;
        }
        idle.sort(Comparator.comparingInt(Entity::getId));
        idleCursor = (idleCursor + 1) % idle.size();
        final Entity target = idle.get(idleCursor);
        SELECTED_CITIZENS.clear();
        SELECTED_CITIZENS.add(target.getId());
        CAMERA.focusOn(target.getX(), target.getZ());
        mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.idle.found", target.getDisplayName(), idleCursor + 1, idle.size()), false);
        RtsActions.playUiSound();
    }

    // ------------------------------------------------------------------ per-frame camera

    /**
     * Advances the camera by the real frame time. Called once per rendered frame.
     */
    public static void updateCamera(@NotNull final Minecraft mc)
    {
        final long now = System.nanoTime();
        final double seconds = lastFrameNanos == 0L ? 0.0D : Math.min(MAX_FRAME_SECONDS, (now - lastFrameNanos) / 1.0E9D);
        lastFrameNanos = now;

        if (mc.screen == null && mc.isWindowActive())
        {
            applyCameraInput(mc, seconds);
        }
        else
        {
            middleDragging = false;
        }

        if (mc.player != null)
        {
            final double radius = Math.min(mc.options.getEffectiveRenderDistance() * 16.0D - 16.0D, RtsZoneService.MAX_INTERACTION_DISTANCE - 16.0D);
            CAMERA.constrainPivot(mc.player.getX(), mc.player.getZ(), Math.max(32.0D, radius));
        }
        CAMERA.update(seconds);
    }

    private static void applyCameraInput(@NotNull final Minecraft mc, final double seconds)
    {
        double forward = 0.0D;
        double strafe = 0.0D;
        if (mc.options.keyUp.isDown())
        {
            forward += 1.0D;
        }
        if (mc.options.keyDown.isDown())
        {
            forward -= 1.0D;
        }
        if (mc.options.keyLeft.isDown())
        {
            strafe += 1.0D;
        }
        if (mc.options.keyRight.isDown())
        {
            strafe -= 1.0D;
        }

        final double mouseX = mc.mouseHandler.xpos();
        final double mouseY = mc.mouseHandler.ypos();
        if (MineColonies.getConfig().getClient().rtsEdgeScroll.get() && !middleDragging && !leftDown)
        {
            final int width = mc.getWindow().getScreenWidth();
            final int height = mc.getWindow().getScreenHeight();
            if (mouseX >= 0 && mouseY >= 0 && mouseX < width && mouseY < height)
            {
                if (mouseX <= EDGE_SCROLL_BORDER_PX)
                {
                    strafe += 1.0D;
                }
                else if (mouseX >= width - 1 - EDGE_SCROLL_BORDER_PX)
                {
                    strafe -= 1.0D;
                }
                if (mouseY <= EDGE_SCROLL_BORDER_PX)
                {
                    forward += 1.0D;
                }
                else if (mouseY >= height - 1 - EDGE_SCROLL_BORDER_PX)
                {
                    forward -= 1.0D;
                }
            }
        }

        if (forward != 0.0D || strafe != 0.0D)
        {
            final double length = Math.sqrt(forward * forward + strafe * strafe);
            CAMERA.pan(forward / length, strafe / length, seconds, mc.options.keySprint.isDown() ? FAST_PAN_FACTOR : 1.0D);
        }

        if (RtsKeyMappings.ROTATE_LEFT.get().isDown())
        {
            CAMERA.rotate(-RtsCamera.ROTATE_SPEED * (float) seconds);
        }
        if (RtsKeyMappings.ROTATE_RIGHT.get().isDown())
        {
            CAMERA.rotate(RtsCamera.ROTATE_SPEED * (float) seconds);
        }

        final boolean middleDown = GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS;
        if (middleDown && middleDragging)
        {
            CAMERA.rotate((float) ((mouseX - lastMouseX) * 0.35D));
            CAMERA.tilt((float) ((mouseY - lastMouseY) * 0.25D));
        }
        middleDragging = middleDown;
        lastMouseX = mouseX;
        lastMouseY = mouseY;
    }

    // ------------------------------------------------------------------ mouse

    /**
     * Mouse wheel: zoom. Returns true if the event was consumed.
     */
    public static boolean onScroll(@NotNull final Minecraft mc, final double delta)
    {
        if (!active || mc.screen != null || delta == 0.0D)
        {
            return false;
        }
        CAMERA.zoom(delta);
        return true;
    }

    /**
     * Mouse button. Returns true if the event was consumed (always, in RTS mode without a screen).
     */
    public static boolean onMouseButton(@NotNull final Minecraft mc, final int button, final int action)
    {
        if (!active || mc.screen != null || mc.level == null || mc.player == null)
        {
            return false;
        }

        final double guiX = toGuiX(mc, mc.mouseHandler.xpos());
        final double guiY = toGuiY(mc, mc.mouseHandler.ypos());

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT)
        {
            if (action == GLFW.GLFW_PRESS)
            {
                onLeftPress(mc, guiX, guiY);
            }
            else if (action == GLFW.GLFW_RELEASE)
            {
                onLeftRelease(mc);
            }
        }
        else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && action == GLFW.GLFW_PRESS)
        {
            if (!RtsHud.isOverHud(mc, guiX, guiY))
            {
                onRightClick(mc);
            }
        }
        return true;
    }

    private static void onLeftPress(@NotNull final Minecraft mc, final double guiX, final double guiY)
    {
        if (RtsHud.handleClick(mc, guiX, guiY))
        {
            return;
        }

        leftDown = true;
        pressScreenX = mc.mouseHandler.xpos();
        pressScreenY = mc.mouseHandler.ypos();
        boxSelecting = Screen.hasShiftDown();

        final BlockHitResult hit = RtsMousePicker.pickBlock(mc, PICK_DISTANCE);
        dragAnchor = hit != null && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
        dragCorner = dragAnchor;
        dragging = false;
    }

    private static void onLeftRelease(@NotNull final Minecraft mc)
    {
        if (!leftDown)
        {
            return;
        }
        final boolean wasDrag = dragging;
        final BlockPos anchor = dragAnchor;
        final BlockPos corner = hoveredBlock != null ? hoveredBlock : dragCorner;
        final boolean shift = boxSelecting;
        final RtsDragCheck.Verdict verdict = dragVerdict();

        leftDown = false;
        dragging = false;
        boxSelecting = false;
        dragAnchor = null;
        dragCorner = null;

        if (!wasDrag || anchor == null || corner == null)
        {
            onLeftClick(mc, shift);
            return;
        }
        if (shift)
        {
            selectCitizensInBox(mc, anchor, corner);
        }
        else if (TOOLS.deleteMode())
        {
            RtsActions.removeZonesInArea(anchor, corner);
        }
        else if (verdict.isValid())
        {
            RtsActions.submitZone(anchor, corner, TOOLS.zoneType(), TOOLS.placementMode());
        }
        else
        {
            mc.gui.setOverlayMessage(verdict.message(), false);
            RtsActions.playUiSound();
        }
    }

    private static void onLeftClick(@NotNull final Minecraft mc, final boolean shift)
    {
        final EntityHitResult entityHit = RtsMousePicker.pickEntity(mc, PICK_DISTANCE);
        if (entityHit != null && entityHit.getEntity() instanceof AbstractEntityCitizen citizen)
        {
            final int id = citizen.getId();
            if (shift)
            {
                if (!SELECTED_CITIZENS.remove(id))
                {
                    SELECTED_CITIZENS.add(id);
                }
            }
            else
            {
                final boolean wasOnlySelection = SELECTED_CITIZENS.size() == 1 && SELECTED_CITIZENS.contains(id);
                SELECTED_CITIZENS.clear();
                if (!wasOnlySelection)
                {
                    SELECTED_CITIZENS.add(id);
                }
            }
            RtsActions.playUiSound();
            return;
        }

        if (!shift && !SELECTED_CITIZENS.isEmpty())
        {
            SELECTED_CITIZENS.clear();
            return;
        }

        if (hoveredBuilding != null)
        {
            final IBuildingView building = RtsMousePicker.pickBuildingView(mc, hoveredBuilding);
            if (building != null)
            {
                building.openGui(false);
                RtsTutorial.onBuildingOpened();
            }
        }
    }

    private static void onRightClick(@NotNull final Minecraft mc)
    {
        final BlockHitResult blockHit = RtsMousePicker.pickBlock(mc, PICK_DISTANCE);
        final BlockPos hitPos = blockHit != null && blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getBlockPos() : null;

        if (!SELECTED_CITIZENS.isEmpty())
        {
            if (hitPos != null)
            {
                orderSelectedCitizens(mc, hitPos);
            }
            return;
        }

        final EntityHitResult entityHit = RtsMousePicker.pickEntity(mc, PICK_DISTANCE);
        if (entityHit != null && entityHit.getEntity() instanceof AbstractEntityCitizen citizen)
        {
            RtsActions.openCitizenWindow(citizen, !Screen.hasShiftDown());
            return;
        }
        if (hitPos != null)
        {
            RtsActions.interactWithWorld(mc, hitPos, TOOLS.zoneType(), Screen.hasShiftDown(), Screen.hasAltDown());
        }
    }

    /**
     * Right click with citizens selected: walk to the clicked spot; a building or zone also assigns the matching job.
     */
    private static void orderSelectedCitizens(@NotNull final Minecraft mc, @NotNull final BlockPos hitPos)
    {
        final IBuildingView building = RtsMousePicker.pickBuildingView(mc, hitPos);
        final RtsZoneData zone = RtsClientState.zoneAt(hitPos);

        String job = TOOLS.job().jobId();
        BlockPos target = hitPos.above();
        if (building != null)
        {
            target = building.getPosition();
        }
        else if (zone != null)
        {
            if (job == null)
            {
                job = RtsActions.defaultJobOf(zone);
            }
            if (zone.linkedBuildingPos() != null)
            {
                target = zone.linkedBuildingPos();
            }
        }

        RtsActions.commandCitizens(SELECTED_CITIZENS, target, job);
        RtsWorldRenderer.markOrderTarget(target);
    }

    private static void selectCitizensInBox(@NotNull final Minecraft mc, @NotNull final BlockPos a, @NotNull final BlockPos b)
    {
        if (mc.level == null)
        {
            return;
        }
        final AABB area = new AABB(
          Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()) - 24.0D, Math.min(a.getZ(), b.getZ()),
          Math.max(a.getX(), b.getX()) + 1.0D, Math.max(a.getY(), b.getY()) + 24.0D, Math.max(a.getZ(), b.getZ()) + 1.0D);
        SELECTED_CITIZENS.clear();
        for (final AbstractEntityCitizen citizen : mc.level.getEntitiesOfClass(AbstractEntityCitizen.class, area))
        {
            SELECTED_CITIZENS.add(citizen.getId());
        }
        mc.gui.setOverlayMessage(Component.translatable("minecolonies.rts.selection.count", SELECTED_CITIZENS.size()), false);
        RtsActions.playUiSound();
    }

    // ------------------------------------------------------------------ hover

    private static void updateHover(@NotNull final Minecraft mc)
    {
        final EntityHitResult entityHit = RtsMousePicker.pickEntity(mc, PICK_DISTANCE);
        hoveredCitizen = entityHit != null && entityHit.getEntity() instanceof AbstractEntityCitizen ? entityHit.getEntity() : null;

        final BlockHitResult hit = RtsMousePicker.pickBlock(mc, PICK_DISTANCE);
        if (hit == null || hit.getType() != HitResult.Type.BLOCK)
        {
            hoveredBlock = null;
            hoveredBuilding = null;
            return;
        }

        hoveredBlock = hit.getBlockPos();
        final IBuildingView building = RtsMousePicker.pickBuildingView(mc, hoveredBlock);
        hoveredBuilding = building != null ? building.getPosition() : RtsMousePicker.isHutBlock(mc, hoveredBlock) ? hoveredBlock : null;

        if (leftDown && dragAnchor != null)
        {
            dragCorner = hoveredBlock;
            if (!dragging)
            {
                final double dx = mc.mouseHandler.xpos() - pressScreenX;
                final double dy = mc.mouseHandler.ypos() - pressScreenY;
                dragging = dx * dx + dy * dy >= DRAG_THRESHOLD_PX * DRAG_THRESHOLD_PX;
            }
        }
    }

    private static void pruneSelection(@NotNull final Minecraft mc)
    {
        if (mc.level != null)
        {
            SELECTED_CITIZENS.removeIf(id -> {
                final Entity entity = mc.level.getEntity(id);
                return entity == null || !entity.isAlive();
            });
        }
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Median surface height around a column, so the camera does not bob over single trees or holes.
     */
    private static double sampleGroundY(@NotNull final Minecraft mc, final double x, final double z, final double fallback)
    {
        if (mc.level == null)
        {
            return fallback;
        }
        final int[][] offsets = {{0, 0}, {-3, 0}, {3, 0}, {0, -3}, {0, 3}};
        final int[] samples = new int[offsets.length];
        int count = 0;
        for (final int[] offset : offsets)
        {
            final int sx = Mth.floor(x) + offset[0];
            final int sz = Mth.floor(z) + offset[1];
            if (mc.level.hasChunkAt(new BlockPos(sx, 0, sz)))
            {
                final int height = RtsWorldRenderer.groundHeight(mc.level, sx, sz);
                if (height > mc.level.getMinBuildHeight())
                {
                    samples[count++] = height;
                }
            }
        }
        if (count == 0)
        {
            return fallback;
        }
        Arrays.sort(samples, 0, count);
        return samples[count / 2];
    }

    public static double toGuiX(@NotNull final Minecraft mc, final double screenX)
    {
        return screenX * mc.getWindow().getGuiScaledWidth() / Math.max(1.0D, mc.getWindow().getScreenWidth());
    }

    public static double toGuiY(@NotNull final Minecraft mc, final double screenY)
    {
        return screenY * mc.getWindow().getGuiScaledHeight() / Math.max(1.0D, mc.getWindow().getScreenHeight());
    }

    @NotNull
    public static Component keyName(@NotNull final KeyMapping mapping)
    {
        return mapping.getTranslatedKeyMessage();
    }
}
