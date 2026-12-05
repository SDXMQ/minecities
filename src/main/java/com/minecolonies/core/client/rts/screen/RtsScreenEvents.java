package com.minecolonies.core.client.rts.screen;

import com.minecolonies.api.util.constant.Constants;
import com.minecolonies.core.client.rts.RtsGameClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

/**
 * Swaps vanilla's menus for the city game's own screens and restyles the loading screens.
 */
@Mod.EventBusSubscriber(modid = Constants.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RtsScreenEvents
{
    private RtsScreenEvents()
    {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScreenOpening(@NotNull final ScreenEvent.Opening event)
    {
        if (event.getNewScreen() instanceof TitleScreen)
        {
            disableVanillaTutorial(Minecraft.getInstance());
            event.setNewScreen(new RtsTitleScreen());
        }
        else if (event.getNewScreen() instanceof PauseScreen && RtsGameClient.isCityGame())
        {
            event.setNewScreen(new RtsPauseScreen());
        }
    }

    /**
     * Draws a themed loading screen instead of vanilla's dirt background.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScreenRender(@NotNull final ScreenEvent.Render.Pre event)
    {
        final Screen screen = event.getScreen();
        if (!isLoadingScreen(screen))
        {
            return;
        }
        event.setCanceled(true);
        renderLoading(event.getGuiGraphics(), Minecraft.getInstance().font, screen);
    }

    private static boolean isLoadingScreen(@NotNull final Screen screen)
    {
        return screen instanceof LevelLoadingScreen
                 || screen instanceof ReceivingLevelScreen
                 || screen instanceof ProgressScreen
                 || screen instanceof GenericDirtMessageScreen
                 || screen instanceof ConnectScreen;
    }

    private static void renderLoading(@NotNull final GuiGraphics graphics, @NotNull final Font font, @NotNull final Screen screen)
    {
        final int width = screen.width;
        final int height = screen.height;
        RtsScreenTheme.renderBackdrop(graphics, width, height);
        RtsScreenTheme.renderOverlayScrim(graphics, width, height);

        final Component headline = screen instanceof GenericDirtMessageScreen
                                     ? Component.translatable("minecolonies.rts.loading.saving")
                                     : Component.translatable("minecolonies.rts.loading.preparing");
        final int centerX = width / 2;
        final int y = height / 2 - 20;
        RtsScreenTheme.drawScaledCentered(graphics, font, Component.literal("MINECITIES"), centerX, y - 34, 2.0F, RtsScreenTheme.ACCENT_GOLD);
        graphics.drawCenteredString(font, Component.literal(headline.getString() + RtsScreenTheme.loadingDots()), centerX, y, RtsScreenTheme.TEXT_PRIMARY);

        final int barWidth = 180;
        final int barX = centerX - barWidth / 2;
        final int barY = y + 16;
        graphics.fill(barX, barY, barX + barWidth, barY + 4, 0xFF1A2333);
        final float phase = (System.currentTimeMillis() % 1600L) / 1600.0F;
        final int segment = barWidth / 4;
        final int start = barX + (int) (Mth.sin(phase * Mth.TWO_PI) * 0.5F * (barWidth - segment) + (barWidth - segment) / 2.0F);
        graphics.fill(start, barY, start + segment, barY + 4, RtsScreenTheme.ACCENT_GOLD);

        graphics.drawCenteredString(font, Component.translatable("minecolonies.rts.loading.tip"), centerX, barY + 20, RtsScreenTheme.TEXT_SECONDARY);
    }

    /**
     * Vanilla's "punch a tree" hints make no sense in a city game.
     */
    private static void disableVanillaTutorial(@NotNull final Minecraft mc)
    {
        if (mc.options.tutorialStep != TutorialSteps.NONE)
        {
            mc.options.tutorialStep = TutorialSteps.NONE;
            mc.getTutorial().setStep(TutorialSteps.NONE);
            mc.options.save();
        }
    }
}
