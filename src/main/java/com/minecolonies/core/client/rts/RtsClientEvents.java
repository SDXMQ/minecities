package com.minecolonies.core.client.rts;

import com.minecolonies.api.util.constant.Constants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.NamedGuiOverlay;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Wires RTS mode into the client game loop. Every handler is a no-op unless RTS mode is active (the toggle key is
 * always watched).
 */
@Mod.EventBusSubscriber(modid = Constants.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RtsClientEvents
{
    /**
     * Vanilla HUD parts that describe the player avatar, which is irrelevant from the commander's view.
     */
    private static final Set<ResourceLocation> HIDDEN_OVERLAYS = Stream.of(
        VanillaGuiOverlay.CROSSHAIR,
        VanillaGuiOverlay.HOTBAR,
        VanillaGuiOverlay.PLAYER_HEALTH,
        VanillaGuiOverlay.ARMOR_LEVEL,
        VanillaGuiOverlay.FOOD_LEVEL,
        VanillaGuiOverlay.AIR_LEVEL,
        VanillaGuiOverlay.MOUNT_HEALTH,
        VanillaGuiOverlay.JUMP_BAR,
        VanillaGuiOverlay.EXPERIENCE_BAR,
        VanillaGuiOverlay.ITEM_NAME)
      .map(VanillaGuiOverlay::id)
      .collect(Collectors.toUnmodifiableSet());

    /**
     * Further vanilla HUD parts hidden in city games, where the avatar never matters.
     */
    private static final Set<ResourceLocation> CITY_HIDDEN_OVERLAYS = Stream.of(
        VanillaGuiOverlay.POTION_ICONS,
        VanillaGuiOverlay.VIGNETTE,
        VanillaGuiOverlay.HELMET,
        VanillaGuiOverlay.FROSTBITE,
        VanillaGuiOverlay.PORTAL,
        VanillaGuiOverlay.SPYGLASS)
      .map(VanillaGuiOverlay::id)
      .collect(Collectors.toUnmodifiableSet());

    private RtsClientEvents()
    {
    }

    @SubscribeEvent
    public static void onClientTick(@NotNull final TickEvent.ClientTickEvent event)
    {
        final Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START)
        {
            RtsController.onTickStart(mc);
        }
        else
        {
            RtsController.onTickEnd(mc);
            RtsTutorial.tick(mc);
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(@NotNull final ViewportEvent.ComputeCameraAngles event)
    {
        if (!RtsController.isActive())
        {
            return;
        }
        RtsController.updateCamera(Minecraft.getInstance());
        final RtsCamera camera = RtsController.camera();
        event.setYaw(camera.yaw());
        event.setPitch(camera.pitch());
        event.setRoll(0.0F);
        final Vec3 position = camera.position();
        event.getCamera().setPosition(position.x, position.y, position.z);
    }

    @SubscribeEvent
    public static void onMovementInput(@NotNull final MovementInputUpdateEvent event)
    {
        if (!RtsController.isActive())
        {
            return;
        }
        // WASD steer the camera, not the avatar.
        final Input input = event.getInput();
        input.forwardImpulse = 0.0F;
        input.leftImpulse = 0.0F;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onMouseButton(@NotNull final InputEvent.MouseButton.Pre event)
    {
        if (RtsController.onMouseButton(Minecraft.getInstance(), event.getButton(), event.getAction()))
        {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScroll(@NotNull final InputEvent.MouseScrollingEvent event)
    {
        if (RtsController.onScroll(Minecraft.getInstance(), event.getScrollDelta()))
        {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onInteractionKey(@NotNull final InputEvent.InteractionKeyMappingTriggered event)
    {
        if (RtsController.isActive())
        {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onRenderStage(@NotNull final RenderLevelStageEvent event)
    {
        RtsWorldRenderer.onRenderStage(event);
    }

    @SubscribeEvent
    public static void onRenderOverlay(@NotNull final RenderGuiOverlayEvent.Pre event)
    {
        final NamedGuiOverlay overlay = event.getOverlay();
        if (RtsController.isActive() && (HIDDEN_OVERLAYS.contains(overlay.id()) || RtsGameClient.isCityGame() && CITY_HIDDEN_OVERLAYS.contains(overlay.id())))
        {
            event.setCanceled(true);
        }
    }

    /**
     * Lifts the chat above the RTS tool bar.
     */
    @SubscribeEvent
    public static void onChatPosition(@NotNull final CustomizeGuiOverlayEvent.Chat event)
    {
        if (RtsController.isActive())
        {
            event.setPosY(event.getPosY() - RtsHud.TOOLBAR_RESERVED_HEIGHT);
        }
    }

    @SubscribeEvent
    public static void onBlockHighlight(@NotNull final RenderHighlightEvent.Block event)
    {
        if (RtsController.isActive())
        {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(@NotNull final RenderHandEvent event)
    {
        if (RtsController.isActive())
        {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(@NotNull final ClientPlayerNetworkEvent.LoggingOut event)
    {
        RtsController.reset();
        RtsGameClient.reset();
    }
}
