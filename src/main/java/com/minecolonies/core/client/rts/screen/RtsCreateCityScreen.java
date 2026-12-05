package com.minecolonies.core.client.rts.screen;

import com.minecolonies.api.util.Log;
import com.minecolonies.core.rts.RtsGameDifficulty;
import com.minecolonies.core.rts.RtsGameMode;
import com.minecolonies.core.rts.RtsGameSettings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * New game setup: city name, game mode, difficulty, architectural style and an optional map seed.
 */
public class RtsCreateCityScreen extends Screen
{
    private static final int PANEL_WIDTH = 480;
    private static final int PAD         = 14;
    private static final int FIELD_H     = 18;
    private static final int MODE_CARD_H = 58;
    private static final int BUTTON_H    = 20;

    @Nullable
    private final Screen parent;

    private RtsGameMode       mode       = RtsGameMode.TUTORIAL;
    private RtsGameDifficulty difficulty = RtsGameDifficulty.EASY;
    private final List<String> styles    = new ArrayList<>();
    private int                styleIndex;

    private String nameText = "";
    private String seedText = "";
    @Nullable
    private Component error;

    private EditBox nameBox;
    private EditBox seedBox;
    private final List<RtsButton> modeButtons       = new ArrayList<>();
    private final List<RtsButton> difficultyButtons = new ArrayList<>();

    private int rowName;
    private int rowMode;
    private int rowDifficulty;
    private int rowStyle;
    private int rowActions;

    public RtsCreateCityScreen(@Nullable final Screen parent)
    {
        super(Component.translatable("minecolonies.rts.newgame.title"));
        this.parent = parent;
    }

    @Override
    protected void init()
    {
        if (styles.isEmpty())
        {
            styles.addAll(RtsCitySaves.stylePacks());
        }
        modeButtons.clear();
        difficultyButtons.clear();

        final int left = panelLeft() + PAD;
        final int inner = PANEL_WIDTH - 2 * PAD;
        int y = panelTop() + 34;

        rowName = y;
        nameBox = new EditBox(this.font, left + 6, y + 14, inner - 12, FIELD_H - 4, Component.translatable("minecolonies.rts.newgame.name"));
        nameBox.setBordered(false);
        nameBox.setMaxLength(32);
        nameBox.setValue(nameText);
        nameBox.setHint(Component.literal(RtsGameSettings.DEFAULT_CITY_NAME));
        nameBox.setResponder(value -> nameText = value);
        addRenderableWidget(nameBox);
        y += 14 + FIELD_H + 10;

        rowMode = y;
        y += 12;
        final int modeCount = RtsGameMode.values().length;
        final int modeW = (inner - (modeCount - 1) * 6) / modeCount;
        int x = left;
        for (final RtsGameMode option : RtsGameMode.values())
        {
            final RtsButton card = new RtsButton(x, y, modeW, MODE_CARD_H, option.displayName(), RtsButton.Style.SECONDARY, b -> {
                mode = option;
                if (option == RtsGameMode.TUTORIAL && difficulty == RtsGameDifficulty.HARD)
                {
                    difficulty = RtsGameDifficulty.EASY;
                }
                refreshSelection();
            }).withSubtitle(option.description());
            modeButtons.add(addRenderableWidget(card));
            x += modeW + 6;
        }
        y += MODE_CARD_H + 10;

        rowDifficulty = y;
        y += 12;
        final int diffW = (inner - 2 * 6) / 3;
        x = left;
        for (final RtsGameDifficulty option : RtsGameDifficulty.values())
        {
            difficultyButtons.add(addRenderableWidget(new RtsButton(x, y, diffW, BUTTON_H, option.displayName(), RtsButton.Style.SECONDARY, b -> {
                difficulty = option;
                refreshSelection();
            })));
            x += diffW + 6;
        }
        y += BUTTON_H + 22;

        rowStyle = y;
        final int half = (inner - 6) / 2;
        addRenderableWidget(new RtsButton(left, y + 12, half, BUTTON_H, styleLabel(), RtsButton.Style.SECONDARY, b -> {
            styleIndex = (styleIndex + 1) % styles.size();
            b.setMessage(styleLabel());
        }));
        seedBox = new EditBox(this.font, left + half + 12, y + 12 + 6, half - 12, FIELD_H - 4, Component.translatable("minecolonies.rts.newgame.seed"));
        seedBox.setBordered(false);
        seedBox.setMaxLength(32);
        seedBox.setValue(seedText);
        seedBox.setHint(Component.translatable("minecolonies.rts.newgame.seed.hint"));
        seedBox.setResponder(value -> seedText = value);
        addRenderableWidget(seedBox);
        y += 12 + BUTTON_H + 16;

        rowActions = y;
        addRenderableWidget(new RtsButton(left, y, 110, BUTTON_H + 2, Component.translatable("minecolonies.rts.common.back"), RtsButton.Style.SECONDARY, b -> onClose()));
        addRenderableWidget(new RtsButton(left + inner - 200, y, 200, BUTTON_H + 2, Component.translatable("minecolonies.rts.newgame.start"), RtsButton.Style.PRIMARY, b -> start()));

        refreshSelection();
        setInitialFocus(nameBox);
    }

    @NotNull
    private Component styleLabel()
    {
        return Component.translatable("minecolonies.rts.newgame.style", styles.isEmpty() ? RtsGameSettings.DEFAULT_STYLE_PACK : styles.get(styleIndex));
    }

    private void refreshSelection()
    {
        final RtsGameMode[] modes = RtsGameMode.values();
        for (int i = 0; i < modeButtons.size(); i++)
        {
            modeButtons.get(i).setSelected(modes[i] == mode);
        }
        final RtsGameDifficulty[] difficulties = RtsGameDifficulty.values();
        for (int i = 0; i < difficultyButtons.size(); i++)
        {
            difficultyButtons.get(i).setSelected(difficulties[i] == difficulty);
        }
    }

    private void start()
    {
        final String style = styles.isEmpty() ? RtsGameSettings.DEFAULT_STYLE_PACK : styles.get(styleIndex);
        final RtsGameSettings settings = new RtsGameSettings(nameText, style, mode, difficulty);
        try
        {
            RtsCitySaves.createAndStart(this.minecraft, settings, seedText.trim());
        }
        catch (final Exception e)
        {
            Log.getLogger().error("Could not create city world", e);
            error = Component.translatable("minecolonies.rts.newgame.error");
        }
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
        return 34 + (14 + FIELD_H + 10) + (12 + MODE_CARD_H + 10) + (12 + BUTTON_H + 22) + (12 + BUTTON_H + 16) + BUTTON_H + 2 + PAD;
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
        final int left = x + PAD;
        final int inner = PANEL_WIDTH - 2 * PAD;
        RtsScreenTheme.renderCard(graphics, x, top, PANEL_WIDTH, panelHeight(), RtsScreenTheme.ACCENT_GOLD);
        RtsScreenTheme.drawScaled(graphics, this.font, this.title, left, top + 12, 1.5F, RtsScreenTheme.ACCENT_GOLD);

        label(graphics, "minecolonies.rts.newgame.name", left, rowName);
        field(graphics, left, rowName + 10, inner);

        label(graphics, "minecolonies.rts.newgame.mode", left, rowMode);

        label(graphics, "minecolonies.rts.newgame.difficulty", left, rowDifficulty);
        graphics.drawString(this.font, difficulty.description(), left, rowDifficulty + 12 + BUTTON_H + 6, RtsScreenTheme.TEXT_SECONDARY, false);

        final int half = (inner - 6) / 2;
        label(graphics, "minecolonies.rts.newgame.style.label", left, rowStyle);
        label(graphics, "minecolonies.rts.newgame.seed", left + half + 6, rowStyle);
        field(graphics, left + half + 6, rowStyle + 12, half);

        super.render(graphics, mouseX, mouseY, partialTick);

        if (error != null)
        {
            graphics.drawCenteredString(this.font, error, this.width / 2, rowActions + BUTTON_H + 8, RtsScreenTheme.STATUS_ERROR);
        }
    }

    private void label(@NotNull final GuiGraphics graphics, @NotNull final String key, final int x, final int y)
    {
        graphics.drawString(this.font, Component.translatable(key), x, y, RtsScreenTheme.ACCENT_MUTED, false);
    }

    private void field(@NotNull final GuiGraphics graphics, final int x, final int y, final int width)
    {
        graphics.fill(x, y, x + width, y + FIELD_H + 2, 0xFF0B1220);
        graphics.renderOutline(x, y, width, FIELD_H + 2, 0x50FFFFFF);
    }
}
