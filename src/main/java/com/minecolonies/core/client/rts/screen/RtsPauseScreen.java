package com.minecolonies.core.client.rts.screen;

import com.minecolonies.core.client.rts.RtsController;
import com.minecolonies.core.client.rts.RtsGameClient;
import com.minecolonies.core.rts.RtsGameSettings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/**
 * Pause menu of a city game, replacing vanilla's.
 */
public class RtsPauseScreen extends Screen
{
    private static final int CARD_WIDTH    = 260;
    private static final int BUTTON_WIDTH  = 220;
    private static final int BUTTON_HEIGHT = 22;
    private static final int BUTTON_GAP    = 6;
    private static final int BUTTON_COUNT  = 5;

    public RtsPauseScreen()
    {
        super(Component.translatable("minecolonies.rts.pause.title"));
    }

    @Override
    protected void init()
    {
        final int x = (this.width - BUTTON_WIDTH) / 2;
        int y = cardTop() + 46;

        addRenderableWidget(new RtsButton(x, y, BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("minecolonies.rts.pause.resume"), RtsButton.Style.PRIMARY, b -> onClose()));
        y += BUTTON_HEIGHT + BUTTON_GAP;
        addRenderableWidget(new RtsButton(x, y, BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("minecolonies.rts.pause.town_hall"), RtsButton.Style.SECONDARY, b -> {
            RtsController.focusTownHall(this.minecraft);
            onClose();
        }));
        y += BUTTON_HEIGHT + BUTTON_GAP;
        addRenderableWidget(new RtsButton(x, y, BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("minecolonies.rts.pause.controls"), RtsButton.Style.SECONDARY, b -> {
            onClose();
            if (!RtsController.isHelpVisible())
            {
                RtsController.toggleHelp();
            }
        }));
        y += BUTTON_HEIGHT + BUTTON_GAP;
        addRenderableWidget(new RtsButton(x, y, BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("minecolonies.rts.menu.settings"), RtsButton.Style.SECONDARY,
          b -> this.minecraft.setScreen(new RtsSettingsScreen(this))));
        y += BUTTON_HEIGHT + BUTTON_GAP * 3;
        addRenderableWidget(new RtsButton(x, y, BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("minecolonies.rts.pause.save_quit"), RtsButton.Style.DANGER,
          b -> saveAndQuit()));
    }

    private int cardTop()
    {
        return Math.max(16, (this.height - cardHeight()) / 2);
    }

    private static int cardHeight()
    {
        return 46 + BUTTON_COUNT * (BUTTON_HEIGHT + BUTTON_GAP) + BUTTON_GAP * 2 + 14;
    }

    @Override
    public boolean isPauseScreen()
    {
        return true;
    }

    @Override
    public void onClose()
    {
        this.minecraft.setScreen(null);
        if (RtsController.isActive())
        {
            this.minecraft.mouseHandler.releaseMouse();
        }
    }

    private void saveAndQuit()
    {
        final boolean local = this.minecraft.isLocalServer();
        if (this.minecraft.level != null)
        {
            this.minecraft.level.disconnect();
        }
        if (local)
        {
            this.minecraft.clearLevel(new GenericDirtMessageScreen(Component.translatable("minecolonies.rts.loading.saving")));
        }
        else
        {
            this.minecraft.clearLevel();
        }
        this.minecraft.setScreen(new RtsTitleScreen());
    }

    @Override
    public void render(@NotNull final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick)
    {
        RtsScreenTheme.renderOverlayScrim(graphics, this.width, this.height);
        final int cardX = (this.width - CARD_WIDTH) / 2;
        final int cardY = cardTop();
        RtsScreenTheme.renderCard(graphics, cardX, cardY, CARD_WIDTH, cardHeight(), RtsScreenTheme.ACCENT_GOLD);
        RtsScreenTheme.drawScaledCentered(graphics, this.font, this.title, this.width / 2, cardY + 10, 1.5F, RtsScreenTheme.ACCENT_GOLD);

        final RtsGameSettings settings = RtsGameClient.settings();
        if (settings != null)
        {
            final Component info = Component.translatable("minecolonies.rts.pause.info", settings.cityName(), settings.mode().displayName(), settings.difficulty().displayName());
            graphics.drawCenteredString(this.font, info, this.width / 2, cardY + 28, RtsScreenTheme.TEXT_SECONDARY);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
