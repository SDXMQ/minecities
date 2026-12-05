package com.minecolonies.core.client.rts.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Random;

/**
 * Shared look of the city game's own screens: a dusk sky over a city skyline, flat panels and gold accents.
 */
public final class RtsScreenTheme
{
    public static final int BG_SOLID        = 0xFF0A111D;
    public static final int PANEL_BG        = 0xE6101A2A;
    public static final int PANEL_HEADER_BG = 0xFF172740;
    public static final int ACCENT_GOLD     = 0xFFE6B84C;
    public static final int ACCENT_CYAN     = 0xFF4CA8E6;
    public static final int ACCENT_MUTED    = 0xFF6B809E;
    public static final int TEXT_PRIMARY    = 0xFFF3F6FB;
    public static final int TEXT_SECONDARY  = 0xFFB0C0D6;
    public static final int STATUS_GOOD     = 0xFF6CE07A;
    public static final int STATUS_WARN     = 0xFFFFD166;
    public static final int STATUS_ERROR    = 0xFFFF7A7A;

    private static final int SKY_TOP    = 0xFF0B1426;
    private static final int SKY_BOTTOM = 0xFF3A2A4A;
    private static final int HORIZON    = 0xFF6A3F4E;

    /**
     * Skyline building silhouettes, generated once: {x offset in tiles, width in tiles, height fraction}.
     */
    private static final int[][] FAR_SKYLINE  = generateSkyline(41L, 60, 2, 5, 18, 46);
    private static final int[][] NEAR_SKYLINE = generateSkyline(97L, 44, 3, 7, 14, 38);

    private RtsScreenTheme()
    {
    }

    /**
     * Full-screen animated backdrop: gradient sky, two skyline layers and lit windows.
     */
    public static void renderBackdrop(@NotNull final GuiGraphics graphics, final int width, final int height)
    {
        final int horizonY = height * 3 / 4;
        graphics.fillGradient(0, 0, width, horizonY, SKY_TOP, SKY_BOTTOM);
        graphics.fillGradient(0, horizonY - height / 6, width, horizonY, 0x00000000, HORIZON);
        graphics.fill(0, horizonY, width, height, 0xFF070B14);

        final long now = System.currentTimeMillis();
        renderStars(graphics, width, horizonY, now);

        final double drift = (now % 240_000L) / 240_000.0D;
        renderSkyline(graphics, FAR_SKYLINE, width, horizonY, 5, height * 2 / 7, 0xFF1C2238, drift, false, now);
        renderSkyline(graphics, NEAR_SKYLINE, width, horizonY, 7, height / 4, 0xFF0D1220, drift * 2.0D, true, now);
        graphics.fill(0, horizonY, width, horizonY + 1, 0x60E6B84C);
    }

    public static void renderOverlayScrim(@NotNull final GuiGraphics graphics, final int width, final int height)
    {
        graphics.fillGradient(0, 0, width, height, 0xB0070D17, 0xD0070D17);
    }

    public static void renderCard(
      @NotNull final GuiGraphics graphics,
      final int x,
      final int y,
      final int width,
      final int height,
      final int accentColor)
    {
        graphics.fill(x + 3, y + 3, x + width + 3, y + height + 3, 0x50000000);
        graphics.fill(x, y, x + width, y + height, PANEL_BG);
        graphics.fill(x, y, x + width, y + 2, accentColor);
        graphics.renderOutline(x, y, width, height, 0x40FFFFFF);
    }

    /**
     * Draws text scaled up, left aligned at (x, y).
     */
    public static void drawScaled(@NotNull final GuiGraphics graphics, @NotNull final Font font, @NotNull final Component text, final int x, final int y, final float scale, final int color)
    {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, true);
        graphics.pose().popPose();
    }

    /**
     * Draws text scaled up and centered on x.
     */
    public static void drawScaledCentered(@NotNull final GuiGraphics graphics, @NotNull final Font font, @NotNull final Component text, final int centerX, final int y, final float scale, final int color)
    {
        final int scaledWidth = Math.round(font.width(text) * scale);
        drawScaled(graphics, font, text, centerX - scaledWidth / 2, y, scale, color);
    }

    /**
     * Draws word-wrapped text and returns the y below the last line.
     */
    public static int drawWrapped(@NotNull final GuiGraphics graphics, @NotNull final Font font, @NotNull final Component text, final int x, final int y, final int maxWidth, final int color)
    {
        final List<FormattedCharSequence> lines = font.split(text, maxWidth);
        int lineY = y;
        for (final FormattedCharSequence line : lines)
        {
            graphics.drawString(font, line, x, lineY, color, false);
            lineY += font.lineHeight + 1;
        }
        return lineY;
    }

    /**
     * Animated dots for loading messages.
     */
    @NotNull
    public static String loadingDots()
    {
        return ".".repeat((int) ((System.currentTimeMillis() / 400L) % 4L));
    }

    private static void renderStars(@NotNull final GuiGraphics graphics, final int width, final int maxY, final long now)
    {
        final Random random = new Random(7L);
        for (int i = 0; i < 70; i++)
        {
            final int x = random.nextInt(Math.max(1, width));
            final int y = random.nextInt(Math.max(1, maxY * 2 / 3));
            final float twinkle = 0.5F + 0.5F * Mth.sin((now % 6000L) / 6000.0F * Mth.TWO_PI + i);
            final int alpha = (int) (60 + 120 * twinkle);
            graphics.fill(x, y, x + 1, y + 1, (alpha << 24) | 0xDDE6FF);
        }
    }

    private static void renderSkyline(
      @NotNull final GuiGraphics graphics,
      @NotNull final int[][] skyline,
      final int width,
      final int baseY,
      final int tile,
      final int maxHeight,
      final int color,
      final double drift,
      final boolean windows,
      final long now)
    {
        final int totalTiles = skyline[skyline.length - 1][0] + skyline[skyline.length - 1][1];
        final int loopWidth = totalTiles * tile;
        final int offset = (int) (drift * loopWidth);
        for (int copy = -1; copy * loopWidth - offset < width; copy++)
        {
            final int base = copy * loopWidth - offset;
            for (final int[] building : skyline)
            {
                final int x0 = base + building[0] * tile;
                final int x1 = x0 + building[1] * tile;
                if (x1 < 0 || x0 > width)
                {
                    continue;
                }
                final int top = baseY - maxHeight * building[2] / 100;
                graphics.fill(x0, top, x1, baseY, color);
                if (windows)
                {
                    renderWindows(graphics, x0, top, x1, baseY, building[0], now);
                }
            }
        }
    }

    private static void renderWindows(@NotNull final GuiGraphics graphics, final int x0, final int top, final int x1, final int bottom, final int seed, final long now)
    {
        final Random random = new Random(seed * 31L + (now / 9000L) % 3L);
        for (int y = top + 4; y < bottom - 4; y += 6)
        {
            for (int x = x0 + 3; x < x1 - 3; x += 5)
            {
                if (random.nextInt(5) == 0)
                {
                    graphics.fill(x, y, x + 2, y + 3, 0xC0FFD27A);
                }
            }
        }
    }

    @NotNull
    private static int[][] generateSkyline(final long seed, final int count, final int minWidth, final int maxWidth, final int minHeight, final int maxHeight)
    {
        final Random random = new Random(seed);
        final int[][] skyline = new int[count][];
        int x = 0;
        for (int i = 0; i < count; i++)
        {
            final int w = minWidth + random.nextInt(maxWidth - minWidth + 1);
            final int h = minHeight + random.nextInt(maxHeight - minHeight + 1) + (random.nextInt(9) == 0 ? 30 : 0);
            skyline[i] = new int[] {x, w, Math.min(100, h * 2)};
            x += w + random.nextInt(2);
        }
        return skyline;
    }
}
