package com.minecolonies.core.client.rts.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/**
 * The city game's main menu. Replaces vanilla's title screen entirely.
 */
public class RtsTitleScreen extends Screen
{
    private static final int MENU_WIDTH    = 200;
    private static final int BUTTON_HEIGHT = 22;
    private static final int BUTTON_GAP    = 6;

    public RtsTitleScreen()
    {
        super(Component.translatable("minecolonies.rts.menu.title"));
    }

    @Override
    protected void init()
    {
        final int x = menuX();
        int y = this.height / 2 - 30;

        addRenderableWidget(new RtsButton(x, y, MENU_WIDTH, BUTTON_HEIGHT, Component.translatable("minecolonies.rts.menu.new_game"), RtsButton.Style.PRIMARY,
          b -> this.minecraft.setScreen(new RtsCreateCityScreen(this))));
        y += BUTTON_HEIGHT + BUTTON_GAP;

        addRenderableWidget(new RtsButton(x, y, MENU_WIDTH, BUTTON_HEIGHT, Component.translatable("minecolonies.rts.menu.load_game"), RtsButton.Style.SECONDARY,
          b -> this.minecraft.setScreen(new RtsCityManagerScreen(this))));
        y += BUTTON_HEIGHT + BUTTON_GAP;

        addRenderableWidget(new RtsButton(x, y, MENU_WIDTH, BUTTON_HEIGHT, Component.translatable("minecolonies.rts.menu.settings"), RtsButton.Style.SECONDARY,
          b -> this.minecraft.setScreen(new RtsSettingsScreen(this))));
        y += BUTTON_HEIGHT + BUTTON_GAP * 3;

        addRenderableWidget(new RtsButton(x, y, MENU_WIDTH, BUTTON_HEIGHT, Component.translatable("minecolonies.rts.menu.quit"), RtsButton.Style.DANGER,
          b -> this.minecraft.stop()));
    }

    private int menuX()
    {
        return Math.max(24, this.width / 10);
    }

    @Override
    public boolean shouldCloseOnEsc()
    {
        return false;
    }

    @Override
    public void render(@NotNull final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick)
    {
        RtsScreenTheme.renderBackdrop(graphics, this.width, this.height);

        final int x = menuX();
        final int sideRight = x + MENU_WIDTH + 28;
        graphics.fill(0, 0, sideRight, this.height, 0xA6070D17);
        graphics.fill(sideRight, 0, sideRight + 1, this.height, 0x60E6B84C);

        final int titleY = this.height / 2 - 96;
        RtsScreenTheme.drawScaled(graphics, this.font, Component.literal("MINECITIES"), x, titleY, 3.5F, RtsScreenTheme.ACCENT_GOLD);
        graphics.drawString(this.font, Component.translatable("minecolonies.rts.menu.subtitle"), x + 2, titleY + 40, RtsScreenTheme.TEXT_SECONDARY, true);
        graphics.fill(x, titleY + 54, x + MENU_WIDTH, titleY + 55, 0x80E6B84C);

        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawString(this.font, Component.translatable("minecolonies.rts.menu.footer"), x, this.height - 16, RtsScreenTheme.ACCENT_MUTED, false);
    }
}
