package com.minecolonies.core.client.rts;

import com.minecolonies.api.util.constant.Constants;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

/**
 * Registers RTS key bindings and the HUD overlay on the mod event bus.
 */
@Mod.EventBusSubscriber(modid = Constants.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RtsClientModEvents
{
    private RtsClientModEvents()
    {
    }

    @SubscribeEvent
    public static void onRegisterKeys(@NotNull final RegisterKeyMappingsEvent event)
    {
        RtsKeyMappings.register(event);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(@NotNull final RegisterGuiOverlaysEvent event)
    {
        event.registerBelow(VanillaGuiOverlay.CHAT_PANEL.id(), "rts_hud", RtsHud.OVERLAY);
    }
}
