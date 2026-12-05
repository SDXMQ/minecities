package com.minecolonies.core.client.rts;

import com.minecolonies.core.rts.RtsGameSpeed;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.rts.RtsColonySnapshot;
import com.minecolonies.core.rts.RtsMilestones;
import com.minecolonies.core.rts.RtsZoneData;
import com.minecolonies.core.rts.RtsZoneCategory;
import com.minecolonies.core.rts.RtsZoneType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The RTS heads-up display: resource bar, colony goal, raid warning, tool bar, context panel, drag size and the help
 * sheet. Everything clickable is laid out once per frame into {@link #hitAreas}, which mouse handling reuses, so
 * what is drawn and what is clickable can never disagree.
 */
public final class RtsHud
{
    public static final IGuiOverlay OVERLAY = RtsHud::render;

    private static final int BAR_HEIGHT     = 20;
    private static final int BUTTON_HEIGHT  = 20;
    private static final int BUTTON_GAP     = 2;
    private static final int MAX_BUTTON_W   = 42;
    private static final int PANEL_PADDING  = 5;
    private static final int GOAL_PANEL_W   = 156;
    private static final int TUTORIAL_PANEL_W = 190;
    private static final int CITY_PANEL_MIN_W = 200;
    private static final int CITY_PANEL_MAX_W = 280;
    private static final int BOTTOM_MARGIN  = 4;

    /**
     * Height kept free above the bottom of the screen for the tool bar; the chat is lifted by this much.
     */
    public static final int TOOLBAR_RESERVED_HEIGHT = BUTTON_HEIGHT + BOTTOM_MARGIN + 6;

    private static final int COLOR_BAR        = 0xC0101418;
    private static final int COLOR_PANEL      = 0xB0101418;
    private static final int COLOR_BUTTON     = 0xC0202830;
    private static final int COLOR_BUTTON_HOT = 0xE0303C48;
    private static final int COLOR_ACTIVE     = 0xFFFFFFFF;
    private static final int COLOR_ERASE      = 0xFFE04040;
    private static final int COLOR_TEXT       = 0xFFE8E8E8;
    private static final int COLOR_MUTED      = 0xFF9AA4AE;
    private static final int COLOR_GOOD       = 0xFF6CE07A;
    private static final int COLOR_BAD        = 0xFFE06060;
    private static final int COLOR_GOLD       = 0xFFF2C744;

    /**
     * A clickable or click-blocking rectangle of the last frame.
     */
    private record HitArea(int x, int y, int width, int height, @Nullable Consumer<Minecraft> action, @NotNull List<Component> tooltip)
    {
        boolean contains(final double px, final double py)
        {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }

    private static final List<HitArea> hitAreas = new ArrayList<>();

    private RtsHud()
    {
    }

    // ------------------------------------------------------------------ input

    /**
     * Whether a GUI-scaled point lies on any part of the HUD, so world clicks there are ignored.
     */
    public static boolean isOverHud(@NotNull final Minecraft mc, final double guiX, final double guiY)
    {
        if (RtsController.isHelpVisible())
        {
            return true;
        }
        for (final HitArea area : hitAreas)
        {
            if (area.contains(guiX, guiY))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Handles a left click on the HUD. Returns true if the click belonged to the HUD.
     */
    public static boolean handleClick(@NotNull final Minecraft mc, final double guiX, final double guiY)
    {
        if (RtsController.isHelpVisible())
        {
            RtsController.toggleHelp();
            return true;
        }
        for (int i = hitAreas.size() - 1; i >= 0; i--)
        {
            final HitArea area = hitAreas.get(i);
            if (area.contains(guiX, guiY))
            {
                if (area.action() != null)
                {
                    area.action().accept(mc);
                }
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ rendering

    private static void render(@NotNull final ForgeGui gui, @NotNull final GuiGraphics graphics, final float partialTick, final int width, final int height)
    {
        final Minecraft mc = Minecraft.getInstance();
        hitAreas.clear();
        if (!RtsController.isActive() || mc.options.hideGui || mc.player == null)
        {
            return;
        }

        final Font font = mc.font;
        final int mouseX = (int) RtsController.toGuiX(mc, mc.mouseHandler.xpos());
        final int mouseY = (int) RtsController.toGuiY(mc, mc.mouseHandler.ypos());
        final RtsColonySnapshot snapshot = RtsClientState.snapshot();

        renderTopBar(graphics, font, snapshot, width);
        if (snapshot.hasColony())
        {
            int rightTop = BAR_HEIGHT + 4;
            if (RtsGameClient.showsGoals())
            {
                rightTop = renderGoalPanel(graphics, font, snapshot.milestone(), width) + 4;
            }
            renderNotifications(graphics, font, width, rightTop, mouseX, mouseY);
            renderRaidBanner(graphics, font, snapshot, width);
        }
        else
        {
            renderNoColonyHint(graphics, font, width);
        }
        if (RtsTutorial.isActive())
        {
            renderTutorialPanel(graphics, font);
        }
        if (RtsCityPanel.isOpen() && snapshot.hasColony())
        {
            renderCityPanel(mc, graphics, font, mouseX, mouseY);
        }
        final int toolbarTop = renderToolbar(graphics, font, width, height);
        renderContextPanel(mc, graphics, font, width, toolbarTop);
        renderDragLabel(graphics, font, mouseX, mouseY);

        if (RtsController.isHelpVisible())
        {
            renderHelp(graphics, font, width, height);
        }
        else if (mc.screen == null)
        {
            renderTooltip(graphics, font, mouseX, mouseY);
        }
    }

    private static void renderTopBar(@NotNull final GuiGraphics graphics, @NotNull final Font font, @NotNull final RtsColonySnapshot snapshot, final int width)
    {
        graphics.fill(0, 0, width, BAR_HEIGHT, COLOR_BAR);
        graphics.fill(0, BAR_HEIGHT, width, BAR_HEIGHT + 1, 0x60FFFFFF);
        hitAreas.add(new HitArea(0, 0, width, BAR_HEIGHT + 1, null, List.of()));
        if (RtsGameClient.isCityGame())
        {
            renderSpeedButtons(graphics, font, width);
        }

        final int textY = (BAR_HEIGHT - font.lineHeight) / 2 + 1;
        int x = PANEL_PADDING;
        final Component name = snapshot.hasColony() ? Component.literal(snapshot.colonyName()) : Component.translatable("minecolonies.rts.hud.no_colony");
        graphics.drawString(font, name, x, textY, COLOR_GOLD, true);
        x += font.width(name) + 10;
        if (!snapshot.hasColony())
        {
            return;
        }

        final RtsColonySnapshot.Resources res = snapshot.resources();
        final RtsClientState.Trend trend = RtsClientState.trend();
        x = renderStat(graphics, font, x, new ItemStack(Items.PLAYER_HEAD), citizenValue(snapshot),
          snapshot.citizens() >= snapshot.maxCitizens() ? COLOR_BAD : COLOR_TEXT, 0,
          List.of(Component.translatable("minecolonies.rts.hud.citizens"),
            Component.translatable("minecolonies.rts.hud.citizens.desc", snapshot.citizens(), snapshot.maxCitizens(), snapshot.idleCitizens()).withStyle(ChatFormatting.GRAY),
            Component.translatable("minecolonies.rts.hud.citizens.click", keyHint(RtsKeyMappings.FIND_IDLE_CITIZEN.get())).withStyle(ChatFormatting.DARK_GRAY)),
          RtsController::focusNextIdleCitizen);
        x = renderStat(graphics, font, x, new ItemStack(Items.POPPY), Component.literal(String.format(Locale.ROOT, "%.1f", snapshot.happiness())),
          snapshot.happiness() < 5.0D ? COLOR_BAD : snapshot.happiness() >= 7.5D ? COLOR_GOOD : COLOR_TEXT, 0,
          List.of(Component.translatable("minecolonies.rts.hud.happiness"),
            Component.translatable("minecolonies.rts.hud.open_city_tab").withStyle(ChatFormatting.DARK_GRAY)),
          mc -> RtsCityPanel.selectTab(RtsCityPanel.Tab.CITIZENS));
        x = renderResource(graphics, font, x, new ItemStack(Items.BREAD), res.food(), trend.food(), "food");
        x = renderResource(graphics, font, x, new ItemStack(Items.OAK_LOG), res.wood(), trend.wood(), "wood");
        x = renderResource(graphics, font, x, new ItemStack(Items.COBBLESTONE), res.stone(), trend.stone(), "stone");
        x = renderResource(graphics, font, x, new ItemStack(Items.IRON_INGOT), res.minerals(), trend.minerals(), "minerals");
        x = renderStat(graphics, font, x, new ItemStack(Items.IRON_PICKAXE), Component.literal(Integer.toString(snapshot.pendingWorkOrders())), COLOR_TEXT, 0,
          List.of(Component.translatable("minecolonies.rts.hud.work_orders"),
            Component.translatable("minecolonies.rts.hud.open_city_tab").withStyle(ChatFormatting.DARK_GRAY)),
          mc -> RtsCityPanel.selectTab(RtsCityPanel.Tab.CONSTRUCTION));
        renderStat(graphics, font, x, new ItemStack(Items.WRITABLE_BOOK), Component.translatable("minecolonies.rts.city.title"),
          RtsCityPanel.isOpen() ? COLOR_GOLD : COLOR_TEXT, 0,
          List.of(Component.translatable("minecolonies.rts.city.title"),
            Component.translatable("minecolonies.rts.city.title.desc", keyHint(RtsKeyMappings.TOGGLE_CITY_PANEL.get())).withStyle(ChatFormatting.GRAY)),
          mc -> RtsCityPanel.toggle());
    }

    /**
     * The city overview window: tab strip, then the open tab's rows. Rows with an action are clickable.
     */
    private static void renderCityPanel(@NotNull final Minecraft mc, @NotNull final GuiGraphics graphics, @NotNull final Font font, final int mouseX, final int mouseY)
    {
        final List<RtsCityPanel.Row> rows = RtsCityPanel.rows(mc);
        final RtsCityPanel.Tab[] tabs = RtsCityPanel.Tab.values();
        final int w = Math.max(CITY_PANEL_MIN_W, Math.min(CITY_PANEL_MAX_W, RtsCityPanel.width(font, rows) + 2 * PANEL_PADDING));
        final int x = RtsTutorial.isActive() ? TUTORIAL_PANEL_W + 2 * PANEL_PADDING : PANEL_PADDING;
        final int y = BAR_HEIGHT + 4;
        final int tabH = 16;
        final int rowH = font.lineHeight + 3;
        final int h = tabH + 2 * PANEL_PADDING + rows.size() * rowH;

        graphics.fill(x, y, x + w, y + h, COLOR_PANEL);
        graphics.renderOutline(x, y, w, h, 0x60FFFFFF);
        hitAreas.add(new HitArea(x, y, w, h, null, List.of()));

        final int closeW = 12;
        final int tabW = (w - closeW) / tabs.length;
        for (int i = 0; i < tabs.length; i++)
        {
            final RtsCityPanel.Tab tab = tabs[i];
            final int tx = x + i * tabW;
            final boolean selected = RtsCityPanel.tab() == tab;
            final boolean hot = mouseX >= tx && mouseY >= y && mouseX < tx + tabW && mouseY < y + tabH;
            graphics.fill(tx, y, tx + tabW - 1, y + tabH, selected ? 0xC0303C48 : hot ? COLOR_BUTTON_HOT : COLOR_BUTTON);
            if (selected)
            {
                graphics.fill(tx, y + tabH - 2, tx + tabW - 1, y + tabH, COLOR_GOLD);
            }
            final String label = font.plainSubstrByWidth(tab.title().getString(), tabW - 4);
            graphics.drawString(font, label, tx + (tabW - 1 - font.width(label)) / 2, y + 4, selected ? COLOR_GOLD : COLOR_TEXT, true);
            hitAreas.add(new HitArea(tx, y, tabW - 1, tabH, m -> RtsCityPanel.selectTab(tab), List.of()));
        }
        final int cx = x + w - closeW;
        graphics.drawString(font, "×", cx + (closeW - font.width("×")) / 2, y + 4, COLOR_MUTED, true);
        hitAreas.add(new HitArea(cx, y, closeW, tabH, m -> RtsCityPanel.toggle(), List.of(Component.translatable("minecolonies.rts.city.close"))));

        int rowY = y + tabH + PANEL_PADDING;
        final int inner = w - 2 * PANEL_PADDING;
        for (final RtsCityPanel.Row row : rows)
        {
            final boolean hot = mouseX >= x && mouseX < x + w && mouseY >= rowY - 1 && mouseY < rowY + rowH - 1;
            RtsCityPanel.drawRow(graphics, font, row, x + PANEL_PADDING, rowY, inner, hot);
            if (row.action() != null)
            {
                hitAreas.add(new HitArea(x, rowY - 1, w, rowH, row.action(), List.of()));
            }
            rowY += rowH;
        }
    }

    /**
     * 1x / 2x / 3x game speed switches at the right end of the top bar.
     */
    private static void renderSpeedButtons(@NotNull final GuiGraphics graphics, @NotNull final Font font, final int width)
    {
        final int segment = 18;
        final int y = 2;
        final int h = BAR_HEIGHT - 4;
        int x = width - PANEL_PADDING - segment * RtsGameSpeed.MAX_SPEED;
        final List<Component> tooltip = List.of(Component.translatable("minecolonies.rts.hud.speed"),
          Component.translatable("minecolonies.rts.hud.speed.desc", keyHint(RtsKeyMappings.CYCLE_SPEED.get())).withStyle(ChatFormatting.GRAY));
        for (int speed = 1; speed <= RtsGameSpeed.MAX_SPEED; speed++)
        {
            final boolean active = RtsGameClient.speed() == speed;
            graphics.fill(x, y, x + segment - 1, y + h, active ? 0xC0E6B84C : 0x60FFFFFF);
            final String label = speed + "×";
            graphics.drawString(font, label, x + (segment - 1 - font.width(label)) / 2, y + (h - font.lineHeight) / 2 + 1, active ? 0xFF1A1A1A : COLOR_TEXT, false);
            final int chosen = speed;
            hitAreas.add(new HitArea(x, y, segment - 1, h, mc -> RtsGameClient.setSpeed(mc, chosen), tooltip));
            x += segment;
        }
    }

    @NotNull
    private static Component citizenValue(@NotNull final RtsColonySnapshot snapshot)
    {
        final MutableComponent value = Component.literal(snapshot.citizens() + "/" + snapshot.maxCitizens());
        if (snapshot.idleCitizens() > 0)
        {
            value.append(Component.literal(" (" + snapshot.idleCitizens() + ")").withStyle(ChatFormatting.YELLOW));
        }
        return value;
    }

    private static int renderResource(@NotNull final GuiGraphics graphics, @NotNull final Font font, final int x, @NotNull final ItemStack icon, final int amount, final int perMinute, @NotNull final String key)
    {
        final List<Component> tooltip = new ArrayList<>();
        tooltip.add(Component.translatable("minecolonies.rts.hud." + key));
        tooltip.add(Component.translatable("minecolonies.rts.hud.stored", amount).withStyle(ChatFormatting.GRAY));
        tooltip.add(perMinute == 0
                      ? Component.translatable("minecolonies.rts.hud.trend.stable").withStyle(ChatFormatting.GRAY)
                      : Component.translatable("minecolonies.rts.hud.trend", signed(perMinute)).withStyle(perMinute > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        return renderStat(graphics, font, x, icon, Component.literal(compact(amount)), COLOR_TEXT, perMinute, tooltip);
    }

    /**
     * Draws an icon, a value and an optional trend; returns the x after it.
     */
    private static int renderStat(
      @NotNull final GuiGraphics graphics,
      @NotNull final Font font,
      final int x,
      @NotNull final ItemStack icon,
      @NotNull final Component value,
      final int color,
      final int trend,
      @NotNull final List<Component> tooltip)
    {
        return renderStat(graphics, font, x, icon, value, color, trend, tooltip, null);
    }

    private static int renderStat(
      @NotNull final GuiGraphics graphics,
      @NotNull final Font font,
      final int x,
      @NotNull final ItemStack icon,
      @NotNull final Component value,
      final int color,
      final int trend,
      @NotNull final List<Component> tooltip,
      @Nullable final Consumer<Minecraft> action)
    {
        final int textY = (BAR_HEIGHT - font.lineHeight) / 2 + 1;
        graphics.renderItem(icon, x, 2);
        int end = x + 18;
        graphics.drawString(font, value, end, textY, color, true);
        end += font.width(value);
        if (trend != 0)
        {
            final String text = (trend > 0 ? "▲" : "▼") + compact(Math.abs(trend));
            graphics.drawString(font, text, end + 2, textY, trend > 0 ? COLOR_GOOD : COLOR_BAD, true);
            end += font.width(text) + 2;
        }
        hitAreas.add(new HitArea(x, 0, end - x, BAR_HEIGHT, action, tooltip));
        return end + 10;
    }

    private static int renderGoalPanel(@NotNull final GuiGraphics graphics, @NotNull final Font font, @NotNull final RtsMilestones.Progress progress, final int width)
    {
        final RtsMilestones.Milestone milestone = progress.milestone();
        final int x = width - GOAL_PANEL_W - PANEL_PADDING;
        final int y = BAR_HEIGHT + 4;
        final boolean claimable = milestone != null && progress.isComplete();
        final List<FormattedCharSequence> hint = milestone != null && !claimable && RtsGameClient.showsHints()
                                                   ? font.split(Component.translatable(milestone.translationKey() + ".hint"), GOAL_PANEL_W - 2 * PANEL_PADDING)
                                                   : List.of();
        final int panelHeight = milestone == null ? 22 : claimable ? 50 : 36 + (hint.isEmpty() ? 0 : 2 + hint.size() * (font.lineHeight + 1));

        graphics.fill(x, y, x + GOAL_PANEL_W, y + panelHeight, COLOR_PANEL);
        hitAreas.add(new HitArea(x, y, GOAL_PANEL_W, panelHeight, null, List.of()));

        if (milestone == null)
        {
            graphics.drawString(font, Component.translatable("minecolonies.rts.goal.all_done"), x + PANEL_PADDING, y + 7, COLOR_GOLD, true);
            return y + panelHeight;
        }

        final int total = RtsMilestones.Milestone.values().length;
        graphics.drawString(font, Component.translatable("minecolonies.rts.goal.title", progress.index() + 1, total), x + PANEL_PADDING, y + 4, COLOR_MUTED, false);
        final Component goal = Component.translatable(milestone.translationKey());
        graphics.drawString(font, font.plainSubstrByWidth(goal.getString(), GOAL_PANEL_W - 2 * PANEL_PADDING), x + PANEL_PADDING, y + 14, COLOR_TEXT, true);

        final int barX = x + PANEL_PADDING;
        final int barY = y + 26;
        final int barW = GOAL_PANEL_W - 2 * PANEL_PADDING;
        final float fraction = progress.target() <= 0 ? 1.0F : Mth.clamp(progress.current() / (float) progress.target(), 0.0F, 1.0F);
        graphics.fill(barX, barY, barX + barW, barY + 5, 0xFF2A2F35);
        graphics.fill(barX, barY, barX + Math.round(barW * fraction), barY + 5, claimable ? COLOR_GOOD : COLOR_GOLD);
        final String count = Math.min(progress.current(), progress.target()) + "/" + progress.target();
        graphics.drawString(font, count, x + GOAL_PANEL_W - PANEL_PADDING - font.width(count), y + 4, COLOR_MUTED, false);

        int hintY = y + 36;
        for (final FormattedCharSequence line : hint)
        {
            graphics.drawString(font, line, x + PANEL_PADDING, hintY, COLOR_MUTED, false);
            hintY += font.lineHeight + 1;
        }

        if (claimable)
        {
            final int bx = x + PANEL_PADDING;
            final int by = y + 34;
            final int bw = GOAL_PANEL_W - 2 * PANEL_PADDING;
            final boolean pulse = (System.currentTimeMillis() / 500L) % 2L == 0L;
            graphics.fill(bx, by, bx + bw, by + 13, pulse ? 0xE0308040 : 0xE0286C36);
            final Component label = Component.translatable("minecolonies.rts.goal.claim");
            graphics.drawString(font, label, bx + (bw - font.width(label)) / 2, by + 3, COLOR_ACTIVE, true);
            final List<Component> rewards = new ArrayList<>();
            rewards.add(Component.translatable("minecolonies.rts.goal.rewards"));
            for (final ItemStack reward : milestone.rewards())
            {
                rewards.add(Component.literal(reward.getCount() + "x ").append(reward.getHoverName()).withStyle(ChatFormatting.GRAY));
            }
            hitAreas.add(new HitArea(bx, by, bw, 13, mc -> {
                RtsActions.claimMilestone();
                RtsActions.playUiSound();
            }, rewards));
        }
        return y + panelHeight;
    }

    /**
     * The current tutorial lesson, top left, with a skip button.
     */
    private static void renderTutorialPanel(@NotNull final GuiGraphics graphics, @NotNull final Font font)
    {
        final RtsTutorial.Step step = RtsTutorial.currentStep();
        if (step == null)
        {
            return;
        }
        final int x = PANEL_PADDING;
        final int y = BAR_HEIGHT + 4;
        final int inner = TUTORIAL_PANEL_W - 2 * PANEL_PADDING;
        final List<FormattedCharSequence> description = font.split(step.description(), inner);
        final int panelHeight = 30 + description.size() * (font.lineHeight + 1) + 18;

        graphics.fill(x, y, x + TUTORIAL_PANEL_W, y + panelHeight, COLOR_PANEL);
        graphics.fill(x, y, x + 2, y + panelHeight, COLOR_GOLD);
        hitAreas.add(new HitArea(x, y, TUTORIAL_PANEL_W, panelHeight, null, List.of()));

        graphics.drawString(font, Component.translatable("minecolonies.rts.tutorial.title", RtsTutorial.stepNumber(), RtsTutorial.stepCount()),
          x + PANEL_PADDING + 2, y + 4, COLOR_MUTED, false);
        graphics.drawString(font, step.title(), x + PANEL_PADDING + 2, y + 15, COLOR_GOLD, true);
        int lineY = y + 28;
        for (final FormattedCharSequence line : description)
        {
            graphics.drawString(font, line, x + PANEL_PADDING + 2, lineY, COLOR_TEXT, false);
            lineY += font.lineHeight + 1;
        }

        final Component skip = Component.translatable("minecolonies.rts.tutorial.skip");
        final int skipW = font.width(skip) + 8;
        final int skipX = x + TUTORIAL_PANEL_W - PANEL_PADDING - skipW;
        final int skipY = y + panelHeight - 15;
        graphics.fill(skipX, skipY, skipX + skipW, skipY + 12, COLOR_BUTTON);
        graphics.drawString(font, skip, skipX + 4, skipY + 2, COLOR_MUTED, false);
        hitAreas.add(new HitArea(skipX, skipY, skipW, 12, mc -> {
            RtsTutorial.skip();
            RtsActions.playUiSound();
        }, List.of(Component.translatable("minecolonies.rts.tutorial.skip.tooltip"))));
    }

    /**
     * City news feed on the right, newest on top. Entries with a place move the camera there when clicked.
     */
    private static void renderNotifications(@NotNull final GuiGraphics graphics, @NotNull final Font font, final int width, final int top, final int mouseX, final int mouseY)
    {
        final long now = System.currentTimeMillis();
        final int x = width - GOAL_PANEL_W - PANEL_PADDING;
        final int rowH = font.lineHeight + 6;
        int y = top;
        for (final RtsNotifications.Entry entry : RtsNotifications.visible())
        {
            final int alpha = Math.round(entry.alpha(now) * 255.0F);
            if (alpha < 8)
            {
                continue;
            }
            final boolean hot = entry.pos() != null && mouseX >= x && mouseX < x + GOAL_PANEL_W && mouseY >= y && mouseY < y + rowH;
            graphics.fill(x, y, x + GOAL_PANEL_W, y + rowH, ((alpha * (hot ? 0xE0 : 0xB0) / 255) << 24) | 0x101418);
            graphics.fill(x, y, x + 2, y + rowH, (alpha << 24) | (entry.kind().color() & 0xFFFFFF));
            final int textColor = (Math.max(alpha, 8) << 24) | 0xE8E8E8;
            graphics.drawString(font, Language.getInstance().getVisualOrder(font.substrByWidth(entry.text(), GOAL_PANEL_W - 2 * PANEL_PADDING - 2)),
              x + PANEL_PADDING + 1, y + 3, textColor, true);
            final BlockPos pos = entry.pos();
            final List<Component> tooltip = font.width(entry.text()) > GOAL_PANEL_W - 2 * PANEL_PADDING - 2 ? List.of(entry.text()) : List.of();
            hitAreas.add(new HitArea(x, y, GOAL_PANEL_W, rowH, pos == null ? null : mc -> RtsController.focusOn(pos), tooltip));
            y += rowH + 2;
        }
    }

    private static void renderRaidBanner(@NotNull final GuiGraphics graphics, @NotNull final Font font, @NotNull final RtsColonySnapshot snapshot, final int width)
    {
        if (!snapshot.underAttack())
        {
            return;
        }
        final Component text = Component.translatable("minecolonies.rts.hud.raid");
        final int w = font.width(text) + 16;
        final int x = (width - w) / 2;
        final int y = BAR_HEIGHT + 6;
        final float pulse = 0.55F + 0.45F * Mth.sin((System.currentTimeMillis() % 1000L) / 1000.0F * Mth.TWO_PI);
        graphics.fill(x, y, x + w, y + 14, ((int) (pulse * 200.0F) << 24) | 0xB01818);
        graphics.drawString(font, text, x + 8, y + 3, COLOR_ACTIVE, true);
    }

    private static void renderNoColonyHint(@NotNull final GuiGraphics graphics, @NotNull final Font font, final int width)
    {
        final Component line1 = Component.translatable("minecolonies.rts.hud.no_colony.title");
        final Component line2 = Component.translatable("minecolonies.rts.hud.no_colony.desc");
        final int w = Math.max(font.width(line1), font.width(line2)) + 2 * PANEL_PADDING;
        final int x = (width - w) / 2;
        final int y = BAR_HEIGHT + 8;
        graphics.fill(x, y, x + w, y + 26, COLOR_PANEL);
        graphics.drawCenteredString(font, line1, width / 2, y + 4, COLOR_GOLD);
        graphics.drawCenteredString(font, line2, width / 2, y + 15, COLOR_TEXT);
    }

    /**
     * Draws the tool bar along the bottom; returns its top edge.
     */
    private static int renderToolbar(@NotNull final GuiGraphics graphics, @NotNull final Font font, final int width, final int height)
    {
        final RtsToolState tools = RtsController.tools();
        final RtsZoneCategory[] categories = RtsZoneCategory.values();
        final RtsZoneCategory openCategory = tools.zoneType().category();
        final int count = categories.length + 4;
        final int buttonW = Math.max(24, Math.min(MAX_BUTTON_W, (width - 2 * PANEL_PADDING) / count - BUTTON_GAP));
        int labelW = 0;
        for (final RtsZoneCategory category : categories)
        {
            labelW = Math.max(labelW, font.width(category.displayName()));
        }
        final int sectionGap = 8;
        final int controlsW = 4 * (buttonW + BUTTON_GAP) - BUTTON_GAP;
        final int categoryW = Math.max(buttonW, Math.min(labelW + 8, (width - 2 * PANEL_PADDING - controlsW - sectionGap) / categories.length - BUTTON_GAP));
        final int totalW = categories.length * (categoryW + BUTTON_GAP) + sectionGap + controlsW;
        int x = (width - totalW) / 2;
        final int y = height - BUTTON_HEIGHT - BOTTOM_MARGIN;

        graphics.fill(x - 3, y - 3, x + totalW + 3, height, COLOR_PANEL);
        hitAreas.add(new HitArea(x - 3, y - 3, totalW + 6, height - y + 3, null, List.of()));

        for (int i = 0; i < categories.length; i++)
        {
            final RtsZoneCategory category = categories[i];
            final boolean open = !tools.deleteMode() && openCategory == category;
            button(graphics, font, x, y, categoryW, category.displayName(), String.valueOf(i + 1), 0xFF000000 | category.rgb(), open ? COLOR_ACTIVE : 0,
              mc -> RtsController.selectCategory(mc, category),
              List.of(category.displayName().copy().withStyle(s -> s.withColor(category.rgb())),
                Component.translatable(category.translationKey() + ".desc").withStyle(ChatFormatting.GRAY),
                Component.translatable("minecolonies.rts.hud.toolbar.category_hint").withStyle(ChatFormatting.DARK_GRAY)));
            x += categoryW + BUTTON_GAP;
        }
        x += sectionGap;

        button(graphics, font, x, y, buttonW, Component.translatable("minecolonies.rts.hud.toolbar.erase"), keyHint(RtsKeyMappings.TOGGLE_DELETE_MODE.get()), COLOR_ERASE,
          tools.deleteMode() ? COLOR_ERASE : 0, RtsController::toggleDeleteMode,
          List.of(Component.translatable("minecolonies.rts.tool.erase"), Component.translatable("minecolonies.rts.hud.toolbar.erase.desc").withStyle(ChatFormatting.GRAY)));
        x += buttonW + BUTTON_GAP;

        button(graphics, font, x, y, buttonW, tools.placementMode().shortName(), keyHint(RtsKeyMappings.TOGGLE_PLACEMENT_MODE.get()), 0xFF7FA8D8, 0,
          RtsController::cyclePlacementMode,
          List.of(tools.placementMode().displayName(), Component.translatable("minecolonies.rts.hud.toolbar.placement.desc").withStyle(ChatFormatting.GRAY)));
        x += buttonW + BUTTON_GAP;

        button(graphics, font, x, y, buttonW, tools.job().shortName(), keyHint(RtsKeyMappings.CYCLE_CITIZEN_JOB.get()), 0xFF9FD87F, 0,
          RtsController::cycleJob,
          List.of(Component.translatable("minecolonies.rts.tool.job", tools.job().displayName()), Component.translatable("minecolonies.rts.hud.toolbar.job.desc").withStyle(ChatFormatting.GRAY)));
        x += buttonW + BUTTON_GAP;

        button(graphics, font, x, y, buttonW, Component.literal("?"), keyHint(RtsKeyMappings.TOGGLE_HELP.get()), 0xFFC0C0C0, RtsController.isHelpVisible() ? COLOR_ACTIVE : 0,
          mc -> RtsController.toggleHelp(), List.of(Component.translatable("minecolonies.rts.help.title")));

        return tools.deleteMode() ? y - 3 : renderCatalog(graphics, font, width, y - 3, openCategory);
    }

    /**
     * Draws the open catalog tab's buildings in rows above the tool bar; returns the top edge.
     */
    private static int renderCatalog(@NotNull final GuiGraphics graphics, @NotNull final Font font, final int width, final int bottom, @NotNull final RtsZoneCategory category)
    {
        final RtsToolState tools = RtsController.tools();
        final List<RtsZoneType> types = category.types();
        int labelW = 0;
        for (final RtsZoneType type : types)
        {
            labelW = Math.max(labelW, font.width(type.shortName()));
        }
        final int itemW = Math.max(36, Math.min(72, labelW + 10));
        final int perRow = Math.max(1, Math.min(types.size(), (width - 2 * PANEL_PADDING) / (itemW + BUTTON_GAP)));
        final int rows = (types.size() + perRow - 1) / perRow;
        final int rowW = perRow * (itemW + BUTTON_GAP) - BUTTON_GAP;
        final int left = (width - rowW) / 2;
        final int top = bottom - 4 - rows * (BUTTON_HEIGHT + BUTTON_GAP) - 2;

        graphics.fill(left - 3, top - 3, left + rowW + 3, bottom - 4 + 1, COLOR_PANEL);
        graphics.fill(left - 3, top - 3, left + rowW + 3, top - 2, 0xFF000000 | category.rgb());
        hitAreas.add(new HitArea(left - 3, top - 3, rowW + 6, bottom - top, null, List.of()));

        for (int i = 0; i < types.size(); i++)
        {
            final RtsZoneType type = types.get(i);
            final int bx = left + (i % perRow) * (itemW + BUTTON_GAP);
            final int by = top + (i / perRow) * (BUTTON_HEIGHT + BUTTON_GAP);
            button(graphics, font, bx, by, itemW, type.shortName(), "", 0xFF000000 | type.rgb(), tools.zoneType() == type ? COLOR_ACTIVE : 0,
              mc -> RtsController.selectZone(mc, type),
              List.of(type.displayName().copy().withStyle(s -> s.withColor(type.rgb())),
                Component.translatable(type.translationKey() + ".desc").withStyle(ChatFormatting.GRAY),
                Component.translatable("minecolonies.rts.hud.toolbar.zone_hint").withStyle(ChatFormatting.DARK_GRAY)));
        }
        return top - 3;
    }

    private static void button(
      @NotNull final GuiGraphics graphics,
      @NotNull final Font font,
      final int x,
      final int y,
      final int w,
      @NotNull final Component label,
      @NotNull final String hint,
      final int accent,
      final int outline,
      @NotNull final Consumer<Minecraft> action,
      @NotNull final List<Component> tooltip)
    {
        final Minecraft mc = Minecraft.getInstance();
        final double mx = RtsController.toGuiX(mc, mc.mouseHandler.xpos());
        final double my = RtsController.toGuiY(mc, mc.mouseHandler.ypos());
        final boolean hot = mx >= x && my >= y && mx < x + w && my < y + BUTTON_HEIGHT;

        graphics.fill(x, y, x + w, y + BUTTON_HEIGHT, hot ? COLOR_BUTTON_HOT : COLOR_BUTTON);
        graphics.fill(x, y, x + w, y + 2, accent);
        if (outline != 0)
        {
            graphics.renderOutline(x - 1, y - 1, w + 2, BUTTON_HEIGHT + 2, outline);
        }
        final String text = font.plainSubstrByWidth(label.getString(), w - 4);
        graphics.drawString(font, text, x + (w - font.width(text)) / 2, y + 7, COLOR_TEXT, true);
        if (!hint.isEmpty())
        {
            graphics.pose().pushPose();
            graphics.pose().translate(x + 2, y + 3, 0);
            graphics.pose().scale(0.5F, 0.5F, 1.0F);
            graphics.drawString(font, hint, 0, 0, COLOR_MUTED, false);
            graphics.pose().popPose();
        }
        hitAreas.add(new HitArea(x, y, w, BUTTON_HEIGHT, action, tooltip));
    }

    /**
     * Bottom-right panel describing the selection, or what is under the cursor.
     */
    private static void renderContextPanel(@NotNull final Minecraft mc, @NotNull final GuiGraphics graphics, @NotNull final Font font, final int width, final int toolbarTop)
    {
        final List<Component> lines = contextLines(mc);
        if (lines.isEmpty())
        {
            return;
        }
        int w = 0;
        for (final Component line : lines)
        {
            w = Math.max(w, font.width(line));
        }
        w += 2 * PANEL_PADDING;
        final int h = lines.size() * (font.lineHeight + 1) + 2 * PANEL_PADDING - 1;
        // Bottom right, so it never covers the chat in the bottom left.
        final int x = width - w - PANEL_PADDING;
        final int y = toolbarTop - h - 4;
        graphics.fill(x, y, x + w, y + h, COLOR_PANEL);
        int lineY = y + PANEL_PADDING;
        for (int i = 0; i < lines.size(); i++)
        {
            graphics.drawString(font, lines.get(i), x + PANEL_PADDING, lineY, i == 0 ? COLOR_GOLD : COLOR_TEXT, true);
            lineY += font.lineHeight + 1;
        }
    }

    @NotNull
    private static List<Component> contextLines(@NotNull final Minecraft mc)
    {
        final List<Component> lines = new ArrayList<>();
        final int selected = RtsController.selectedCitizens().size();
        if (selected > 0)
        {
            lines.add(Component.translatable("minecolonies.rts.selection.count", selected));
            lines.add(Component.translatable("minecolonies.rts.selection.order", RtsController.tools().job().displayName()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("minecolonies.rts.selection.clear").withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }

        final Entity citizen = RtsController.hoveredCitizen();
        if (citizen != null)
        {
            lines.add(citizen.getDisplayName());
            lines.add(Component.translatable("minecolonies.rts.hover.citizen").withStyle(ChatFormatting.GRAY));
            return lines;
        }

        final IColonyView colony = RtsActions.managedColonyView(mc);
        if (RtsController.hoveredBuilding() != null && colony != null)
        {
            final IBuildingView building = colony.getClientBuildingManager().getBuildings().get(RtsController.hoveredBuilding());
            if (building != null)
            {
                lines.add(Component.translatable(building.getBuildingDisplayName()));
                lines.add(Component.translatable("minecolonies.rts.zone.label.level", building.getBuildingLevel(), building.getBuildingMaxLevel()).withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("minecolonies.rts.hover.building").withStyle(ChatFormatting.DARK_GRAY));
                return lines;
            }
        }

        final RtsZoneData zone = RtsClientState.zoneAt(RtsController.hoveredBlock());
        if (zone != null)
        {
            lines.add(zone.type().displayName());
            lines.add(Component.translatable("minecolonies.rts.hover.zone.size", zone.width(), zone.depth()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(RtsController.tools().deleteMode() ? "minecolonies.rts.hover.zone.erase" : "minecolonies.rts.hover.zone").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    private static void renderDragLabel(@NotNull final GuiGraphics graphics, @NotNull final Font font, final int mouseX, final int mouseY)
    {
        final BoundingBox box = RtsController.dragBox();
        if (box == null)
        {
            return;
        }
        final MutableComponent label = Component.literal(box.getXSpan() + " × " + box.getZSpan());
        if (RtsController.isBoxSelecting())
        {
            label.append(" ").append(Component.translatable("minecolonies.rts.drag.select"));
        }
        else if (RtsController.tools().deleteMode())
        {
            label.append(" ").append(Component.translatable("minecolonies.rts.tool.erase"));
        }
        else
        {
            label.append(" ").append(RtsController.tools().zoneType().displayName());
        }
        final RtsDragCheck.Verdict verdict = RtsController.dragVerdict();
        final Component problem = verdict.message();

        final int x = mouseX + 12;
        final int y = mouseY + 10;
        final int w = Math.max(font.width(label), problem == null ? 0 : font.width(problem)) + 6;
        graphics.fill(x - 3, y - 3, x - 3 + w, y + (problem == null ? 11 : 21), COLOR_PANEL);
        graphics.drawString(font, label, x, y, COLOR_TEXT, true);
        if (problem != null)
        {
            graphics.drawString(font, problem, x, y + 10, COLOR_BAD, true);
        }
    }

    private static void renderTooltip(@NotNull final GuiGraphics graphics, @NotNull final Font font, final int mouseX, final int mouseY)
    {
        if (RtsController.isDragging())
        {
            return;
        }
        for (int i = hitAreas.size() - 1; i >= 0; i--)
        {
            final HitArea area = hitAreas.get(i);
            if (area.contains(mouseX, mouseY))
            {
                if (!area.tooltip().isEmpty())
                {
                    graphics.renderComponentTooltip(font, area.tooltip(), mouseX, mouseY);
                }
                return;
            }
        }
    }

    private static void renderHelp(@NotNull final GuiGraphics graphics, @NotNull final Font font, final int width, final int height)
    {
        final List<Component> lines = List.of(
          Component.translatable("minecolonies.rts.help.camera", keyHint(RtsKeyMappings.ROTATE_LEFT.get()), keyHint(RtsKeyMappings.ROTATE_RIGHT.get())),
          Component.translatable("minecolonies.rts.help.zoom"),
          Component.translatable("minecolonies.rts.help.paint"),
          Component.translatable("minecolonies.rts.help.zones", keyHint(RtsKeyMappings.CYCLE_ZONE_TYPE.get())),
          Component.translatable("minecolonies.rts.help.erase", keyHint(RtsKeyMappings.TOGGLE_DELETE_MODE.get()), keyHint(RtsKeyMappings.UNDO.get())),
          Component.translatable("minecolonies.rts.help.placement", keyHint(RtsKeyMappings.TOGGLE_PLACEMENT_MODE.get())),
          Component.translatable("minecolonies.rts.help.buildings"),
          Component.translatable("minecolonies.rts.help.select"),
          Component.translatable("minecolonies.rts.help.order", keyHint(RtsKeyMappings.CYCLE_CITIZEN_JOB.get())),
          Component.translatable("minecolonies.rts.help.focus", keyHint(RtsKeyMappings.FOCUS_TOWN_HALL.get())),
          Component.translatable("minecolonies.rts.help.idle", keyHint(RtsKeyMappings.FIND_IDLE_CITIZEN.get())),
          Component.translatable("minecolonies.rts.help.city", keyHint(RtsKeyMappings.TOGGLE_CITY_PANEL.get())),
          Component.translatable("minecolonies.rts.help.exit", keyHint(RtsKeyMappings.TOGGLE_RTS_CAMERA.get())));

        int w = font.width(Component.translatable("minecolonies.rts.help.title"));
        for (final Component line : lines)
        {
            w = Math.max(w, font.width(line));
        }
        w += 4 * PANEL_PADDING;
        final int h = (lines.size() + 3) * (font.lineHeight + 2) + 2 * PANEL_PADDING;
        final int x = (width - w) / 2;
        final int y = Math.max(BAR_HEIGHT + 4, (height - h) / 2);

        graphics.fill(x, y, x + w, y + h, 0xE0101418);
        graphics.renderOutline(x, y, w, h, 0x80FFFFFF);
        graphics.drawCenteredString(font, Component.translatable("minecolonies.rts.help.title"), width / 2, y + PANEL_PADDING, COLOR_GOLD);
        int lineY = y + PANEL_PADDING + 2 * (font.lineHeight + 2);
        for (final Component line : lines)
        {
            graphics.drawString(font, line, x + 2 * PANEL_PADDING, lineY, COLOR_TEXT, true);
            lineY += font.lineHeight + 2;
        }
        graphics.drawCenteredString(font, Component.translatable("minecolonies.rts.help.close"), width / 2, lineY + 2, COLOR_MUTED);
    }

    // ------------------------------------------------------------------ formatting

    @NotNull
    private static String keyHint(@NotNull final KeyMapping mapping)
    {
        return mapping.isUnbound() ? "" : mapping.getTranslatedKeyMessage().getString();
    }

    /**
     * Short number: 950, 1.2k, 34k, 1.5M.
     */
    @NotNull
    public static String compact(final int value)
    {
        final int abs = Math.abs(value);
        if (abs < 1_000)
        {
            return Integer.toString(value);
        }
        if (abs < 10_000)
        {
            return String.format(Locale.ROOT, "%.1fk", value / 1_000.0D);
        }
        if (abs < 1_000_000)
        {
            return (value / 1_000) + "k";
        }
        return String.format(Locale.ROOT, "%.1fM", value / 1_000_000.0D);
    }

    @NotNull
    private static String signed(final int value)
    {
        return (value > 0 ? "+" : "") + value;
    }
}
