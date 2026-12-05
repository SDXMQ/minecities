package com.minecolonies.core.client.rts.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Flat button in the city game style, replacing vanilla's stone buttons. Can carry a second, smaller line and a
 * selected state for option cards.
 */
public class RtsButton extends AbstractButton
{
    public enum Style
    {
        PRIMARY(0xE0B3862A, 0xF0D9A23A, 0xFF1A1206),
        SECONDARY(0xD0182538, 0xE0243650, RtsScreenTheme.TEXT_PRIMARY),
        DANGER(0xD0561E22, 0xE0782A2E, RtsScreenTheme.TEXT_PRIMARY);

        private final int fill;
        private final int hoverFill;
        private final int text;

        Style(final int fill, final int hoverFill, final int text)
        {
            this.fill = fill;
            this.hoverFill = hoverFill;
            this.text = text;
        }
    }

    private final Consumer<RtsButton> onPress;
    private final Style               style;
    @Nullable
    private Component                 subtitle;
    private boolean                   selected;

    public RtsButton(final int x, final int y, final int width, final int height, @NotNull final Component label, @NotNull final Style style, @NotNull final Consumer<RtsButton> onPress)
    {
        super(x, y, width, height, label);
        this.style = style;
        this.onPress = onPress;
    }

    @NotNull
    public RtsButton withSubtitle(@Nullable final Component subtitle)
    {
        this.subtitle = subtitle;
        return this;
    }

    public void setSelected(final boolean selected)
    {
        this.selected = selected;
    }

    public boolean isSelected()
    {
        return selected;
    }

    @Override
    public void onPress()
    {
        onPress.accept(this);
    }

    @Override
    protected void renderWidget(@NotNull final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick)
    {
        final Font font = Minecraft.getInstance().font;
        final boolean hot = this.active && this.isHoveredOrFocused();
        final int x = getX();
        final int y = getY();

        int fill = hot ? style.hoverFill : style.fill;
        if (!this.active)
        {
            fill = 0x80151C28;
        }
        graphics.fill(x, y, x + width, y + height, fill);
        if (selected)
        {
            graphics.renderOutline(x, y, width, height, RtsScreenTheme.ACCENT_GOLD);
            graphics.fill(x, y, x + 3, y + height, RtsScreenTheme.ACCENT_GOLD);
        }
        else if (hot)
        {
            graphics.renderOutline(x, y, width, height, 0x80FFFFFF);
        }
        else
        {
            graphics.renderOutline(x, y, width, height, 0x30FFFFFF);
        }

        final int textColor = this.active ? (selected ? RtsScreenTheme.ACCENT_GOLD : style.text) : RtsScreenTheme.ACCENT_MUTED;
        if (subtitle == null)
        {
            graphics.drawCenteredString(font, getMessage(), x + width / 2, y + (height - 8) / 2, textColor);
        }
        else
        {
            graphics.drawString(font, getMessage(), x + 10, y + 6, textColor, false);
            final int subColor = this.active ? RtsScreenTheme.TEXT_SECONDARY : RtsScreenTheme.ACCENT_MUTED;
            RtsScreenTheme.drawWrapped(graphics, font, subtitle, x + 10, y + 18, width - 20, subColor);
        }
    }

    @Override
    protected void updateWidgetNarration(@NotNull final NarrationElementOutput output)
    {
        this.defaultButtonNarrationText(output);
    }
}
