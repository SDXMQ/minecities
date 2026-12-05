package com.minecolonies.core.client.rts.screen;

import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LanguageSelectScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The few settings a city player needs, in the game's own style. Everything else is one click away under "advanced".
 */
public class RtsSettingsScreen extends Screen
{
    private static final int PANEL_WIDTH  = 330;
    private static final int ROW_HEIGHT   = 20;
    private static final int ROW_GAP      = 4;

    @Nullable
    private final Screen parent;

    public RtsSettingsScreen(@Nullable final Screen parent)
    {
        super(Component.translatable("minecolonies.rts.settings.title"));
        this.parent = parent;
    }

    @Override
    protected void init()
    {
        final Options options = this.minecraft.options;
        final int left = (this.width - PANEL_WIDTH) / 2 + 10;
        final int half = (PANEL_WIDTH - 30) / 2;
        final int right = left + half + 10;
        int y = panelTop() + 34;

        addRenderableWidget(options.getSoundSourceOptionInstance(SoundSource.MASTER).createButton(options, left, y, half));
        addRenderableWidget(options.getSoundSourceOptionInstance(SoundSource.MUSIC).createButton(options, right, y, half));
        y += ROW_HEIGHT + ROW_GAP;
        addRenderableWidget(options.renderDistance().createButton(options, left, y, half));
        addRenderableWidget(options.sensitivity().createButton(options, right, y, half));
        y += ROW_HEIGHT + ROW_GAP;
        addRenderableWidget(options.fullscreen().createButton(options, left, y, half));
        addRenderableWidget(options.framerateLimit().createButton(options, right, y, half));
        y += ROW_HEIGHT + ROW_GAP * 3;

        addRenderableWidget(new RtsButton(left, y, half, ROW_HEIGHT, Component.translatable("minecolonies.rts.settings.controls"), RtsButton.Style.SECONDARY,
          b -> this.minecraft.setScreen(new KeyBindsScreen(this, options))));
        addRenderableWidget(new RtsButton(right, y, half, ROW_HEIGHT, Component.translatable("minecolonies.rts.settings.language"), RtsButton.Style.SECONDARY,
          b -> this.minecraft.setScreen(new LanguageSelectScreen(this, options, this.minecraft.getLanguageManager()))));
        y += ROW_HEIGHT + ROW_GAP;
        addRenderableWidget(new RtsButton(left, y, PANEL_WIDTH - 20, ROW_HEIGHT, Component.translatable("minecolonies.rts.settings.advanced"), RtsButton.Style.SECONDARY,
          b -> this.minecraft.setScreen(new OptionsScreen(this, options))));
        y += ROW_HEIGHT + ROW_GAP * 3;

        addRenderableWidget(new RtsButton(left, y, PANEL_WIDTH - 20, ROW_HEIGHT + 2, Component.translatable("minecolonies.rts.common.done"), RtsButton.Style.PRIMARY,
          b -> onClose()));
    }

    private int panelTop()
    {
        return Math.max(16, (this.height - panelHeight()) / 2);
    }

    private static int panelHeight()
    {
        return 34 + 3 * (ROW_HEIGHT + ROW_GAP) + ROW_GAP * 2 + 2 * (ROW_HEIGHT + ROW_GAP) + ROW_GAP * 2 + ROW_HEIGHT + 16;
    }

    @Override
    public void onClose()
    {
        this.minecraft.options.save();
        this.minecraft.setScreen(parent);
    }

    @Override
    public void render(@NotNull final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick)
    {
        if (this.minecraft.level == null)
        {
            RtsScreenTheme.renderBackdrop(graphics, this.width, this.height);
        }
        else
        {
            RtsScreenTheme.renderOverlayScrim(graphics, this.width, this.height);
        }
        final int x = (this.width - PANEL_WIDTH) / 2;
        final int y = panelTop();
        RtsScreenTheme.renderCard(graphics, x, y, PANEL_WIDTH, panelHeight(), RtsScreenTheme.ACCENT_GOLD);
        RtsScreenTheme.drawScaledCentered(graphics, this.font, this.title, this.width / 2, y + 10, 1.5F, RtsScreenTheme.ACCENT_GOLD);
        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
