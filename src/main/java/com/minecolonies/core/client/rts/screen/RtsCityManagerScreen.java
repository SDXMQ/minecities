package com.minecolonies.core.client.rts.screen;

import com.minecolonies.api.util.Log;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Lists the player's cities and loads or deletes them.
 */
public class RtsCityManagerScreen extends Screen
{
    private static final int  PANEL_WIDTH      = 400;
    private static final int  PAD              = 14;
    private static final int  ROW_H            = 34;
    private static final int  ROW_GAP          = 4;
    private static final int  VISIBLE_ROWS     = 5;
    private static final int  BUTTON_H         = 22;
    private static final long DELETE_CONFIRM_MS = 3000L;

    @Nullable
    private final Screen parent;

    @Nullable
    private List<RtsCitySaves.CitySave> saves;
    private int  scroll;
    private int  selected = -1;
    private long deleteArmedUntil;

    private final List<RtsButton> rowButtons = new ArrayList<>();
    private RtsButton loadButton;
    private RtsButton deleteButton;

    public RtsCityManagerScreen(@Nullable final Screen parent)
    {
        super(Component.translatable("minecolonies.rts.load.title"));
        this.parent = parent;
    }

    @Override
    protected void init()
    {
        if (saves == null)
        {
            RtsCitySaves.list(this.minecraft).thenAcceptAsync(list -> {
                saves = list;
                selected = list.isEmpty() ? -1 : 0;
                rebuildWidgets();
            }, this.minecraft);
        }

        rowButtons.clear();
        final int left = panelLeft() + PAD;
        final int inner = PANEL_WIDTH - 2 * PAD;
        int y = panelTop() + 34;
        if (saves != null)
        {
            for (int i = scroll; i < Math.min(saves.size(), scroll + VISIBLE_ROWS); i++)
            {
                final int index = i;
                final RtsCitySaves.CitySave save = saves.get(i);
                final RtsButton row = new RtsButton(left, y, inner, ROW_H, Component.literal(save.settings().cityName()), RtsButton.Style.SECONDARY, b -> {
                    if (selected == index)
                    {
                        loadSelected();
                    }
                    selected = index;
                    deleteArmedUntil = 0L;
                    refresh();
                }).withSubtitle(describe(save));
                row.active = !save.locked();
                rowButtons.add(addRenderableWidget(row));
                y += ROW_H + ROW_GAP;
            }
        }

        final int actionsY = actionsY();
        addRenderableWidget(new RtsButton(left, actionsY, 90, BUTTON_H, Component.translatable("minecolonies.rts.common.back"), RtsButton.Style.SECONDARY, b -> onClose()));
        deleteButton = addRenderableWidget(new RtsButton(left + inner - 260, actionsY, 90, BUTTON_H, Component.translatable("minecolonies.rts.load.delete"), RtsButton.Style.DANGER,
          b -> deleteSelected()));
        loadButton = addRenderableWidget(new RtsButton(left + inner - 160, actionsY, 160, BUTTON_H, Component.translatable("minecolonies.rts.load.play"), RtsButton.Style.PRIMARY,
          b -> loadSelected()));
        refresh();
    }

    @NotNull
    private static Component describe(@NotNull final RtsCitySaves.CitySave save)
    {
        final String played = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(save.lastPlayed()));
        return Component.translatable("minecolonies.rts.load.row", save.settings().mode().displayName(), save.settings().difficulty().displayName(), played);
    }

    private void refresh()
    {
        for (int i = 0; i < rowButtons.size(); i++)
        {
            rowButtons.get(i).setSelected(scroll + i == selected);
        }
        final boolean hasSelection = saves != null && selected >= 0 && selected < saves.size() && !saves.get(selected).locked();
        loadButton.active = hasSelection;
        deleteButton.active = hasSelection;
        deleteButton.setMessage(System.currentTimeMillis() < deleteArmedUntil
                                  ? Component.translatable("minecolonies.rts.load.delete.confirm")
                                  : Component.translatable("minecolonies.rts.load.delete"));
    }

    private void loadSelected()
    {
        if (saves != null && selected >= 0 && selected < saves.size())
        {
            RtsCitySaves.load(this.minecraft, saves.get(selected), this);
        }
    }

    private void deleteSelected()
    {
        if (saves == null || selected < 0 || selected >= saves.size())
        {
            return;
        }
        if (System.currentTimeMillis() >= deleteArmedUntil)
        {
            deleteArmedUntil = System.currentTimeMillis() + DELETE_CONFIRM_MS;
            refresh();
            return;
        }
        try
        {
            RtsCitySaves.delete(this.minecraft, saves.get(selected));
        }
        catch (final Exception e)
        {
            Log.getLogger().error("Could not delete city save", e);
        }
        saves = null;
        selected = -1;
        scroll = 0;
        deleteArmedUntil = 0L;
        rebuildWidgets();
    }

    @Override
    public void tick()
    {
        if (deleteArmedUntil != 0L && System.currentTimeMillis() >= deleteArmedUntil)
        {
            deleteArmedUntil = 0L;
            refresh();
        }
    }

    @Override
    public boolean mouseScrolled(final double mouseX, final double mouseY, final double delta)
    {
        if (saves != null && saves.size() > VISIBLE_ROWS)
        {
            final int next = Math.max(0, Math.min(saves.size() - VISIBLE_ROWS, scroll - (int) Math.signum(delta)));
            if (next != scroll)
            {
                scroll = next;
                rebuildWidgets();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private int panelLeft()
    {
        return (this.width - PANEL_WIDTH) / 2;
    }

    private int panelTop()
    {
        return Math.max(8, (this.height - panelHeight()) / 2);
    }

    private static int panelHeight()
    {
        return 34 + VISIBLE_ROWS * (ROW_H + ROW_GAP) + 8 + BUTTON_H + PAD;
    }

    private int actionsY()
    {
        return panelTop() + 34 + VISIBLE_ROWS * (ROW_H + ROW_GAP) + 8;
    }

    @Override
    public void onClose()
    {
        this.minecraft.setScreen(parent);
    }

    @Override
    public void render(@NotNull final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick)
    {
        RtsScreenTheme.renderBackdrop(graphics, this.width, this.height);
        final int x = panelLeft();
        final int top = panelTop();
        RtsScreenTheme.renderCard(graphics, x, top, PANEL_WIDTH, panelHeight(), RtsScreenTheme.ACCENT_GOLD);
        RtsScreenTheme.drawScaled(graphics, this.font, this.title, x + PAD, top + 12, 1.5F, RtsScreenTheme.ACCENT_GOLD);

        if (saves == null)
        {
            graphics.drawCenteredString(this.font, Component.literal(Component.translatable("minecolonies.rts.load.loading").getString() + RtsScreenTheme.loadingDots()),
              this.width / 2, top + 80, RtsScreenTheme.TEXT_SECONDARY);
        }
        else if (saves.isEmpty())
        {
            graphics.drawCenteredString(this.font, Component.translatable("minecolonies.rts.load.empty"), this.width / 2, top + 80, RtsScreenTheme.TEXT_SECONDARY);
        }
        else if (saves.size() > VISIBLE_ROWS)
        {
            final String page = (scroll + 1) + "-" + Math.min(saves.size(), scroll + VISIBLE_ROWS) + " / " + saves.size();
            graphics.drawString(this.font, page, x + PANEL_WIDTH - PAD - this.font.width(page), top + 16, RtsScreenTheme.ACCENT_MUTED, false);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
