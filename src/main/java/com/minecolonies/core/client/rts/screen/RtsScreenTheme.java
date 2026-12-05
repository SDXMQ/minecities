package com.minecolonies.core.client.rts.screen;

import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.NotNull;

/**
 * Shared visual primitives for custom RTS startup, city management, and pause screens.
 */
final class RtsScreenTheme
{
    static final int BG_SOLID = 0xFF0A111D;
    static final int PANEL_BG = 0xEE101C2E;
    static final int PANEL_HEADER_BG = 0xFF172740;
    static final int ACCENT_GOLD = 0xFFE6B84C;
    static final int ACCENT_CYAN = 0xFF4CA8E6;
    static final int ACCENT_MUTED = 0xFF6B809E;
    static final int TEXT_PRIMARY = 0xFFF3F6FB;
    static final int TEXT_SECONDARY = 0xFFB0C0D6;
    static final int STATUS_WARN = 0xFFFFD166;
    static final int STATUS_ERROR = 0xFFFF7A7A;

    private RtsScreenTheme()
    {
    }

    static void renderBackdrop(@NotNull final GuiGraphics graphics, final int width, final int height)
    {
        graphics.fill(0, 0, width, height, BG_SOLID);
        graphics.fill(0, 0, width, Math.max(1, height / 2), 0xFF0E1829);

        final int gridStep = 32;
        final int gridColor = 0x16385880;
        for (int x = 0; x < width; x += gridStep)
        {
            graphics.vLine(x, 0, height - 1, gridColor);
        }
        for (int y = 0; y < height; y += gridStep)
        {
            graphics.hLine(0, width - 1, y, gridColor);
        }
    }

    static void renderOverlayScrim(@NotNull final GuiGraphics graphics, final int width, final int height)
    {
        graphics.fill(0, 0, width, height, 0xA8070D17);
    }

    static void renderCard(
        @NotNull final GuiGraphics graphics,
        final int x,
        final int y,
        final int width,
        final int height,
        final int borderColor)
    {
        graphics.fill(x, y, x + width, y + height, PANEL_BG);
        graphics.fill(x, y, x + width, y + 3, borderColor);
        graphics.renderOutline(x, y, width, height, borderColor);
    }
}
