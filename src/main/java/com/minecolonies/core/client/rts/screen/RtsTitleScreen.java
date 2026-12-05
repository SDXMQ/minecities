package com.minecolonies.core.client.rts.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Custom RTS title screen replacing vanilla Minecraft's TitleScreen.
 */
public class RtsTitleScreen extends Screen
{
    private static final int BUTTON_WIDTH = 228;
    private static final int BUTTON_HEIGHT = 22;
    private static final int BUTTON_GAP = 6;
    private static final long NOTICE_TTL_MS = 5000L;

    @Nullable
    private String statusNotice = null;
    private long statusNoticeUntilMs = 0L;

    public RtsTitleScreen()
    {
        super(Component.literal("MineCities RTS"));
    }

    @Override
    protected void init()
    {
        super.init();
        RtsWorldPipeline.clearPendingAutoCreate();

        final int centerX = this.width / 2;
        final int cardTop = Math.max(24, (this.height - 230) / 2);
        final int btnX = centerX - (BUTTON_WIDTH / 2);
        int btnY = cardTop + 66;

        this.addRenderableWidget(Button.builder(
            Component.literal("새 도시 건설 (New City)"),
            btn -> {
                if (this.minecraft != null)
                {
                    this.minecraft.setScreen(new RtsCreateCityScreen(this));
                }
            }
        ).bounds(btnX, btnY, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        btnY += BUTTON_HEIGHT + BUTTON_GAP;

        this.addRenderableWidget(Button.builder(
            Component.literal("도시 불러오기 (Load City)"),
            btn -> {
                if (this.minecraft != null)
                {
                    this.minecraft.setScreen(new RtsCityManagerScreen(this));
                }
            }
        ).bounds(btnX, btnY, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        btnY += BUTTON_HEIGHT + BUTTON_GAP;

        this.addRenderableWidget(Button.builder(
            Component.literal("멀티플레이 (준비중)"),
            btn -> showNotice("멀티플레이 기능은 추후 업데이트를 위해 예약되어 있습니다. 현재는 싱글플레이 도시 경영을 이용해 주세요.")
        ).bounds(btnX, btnY, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        btnY += BUTTON_HEIGHT + BUTTON_GAP;

        this.addRenderableWidget(Button.builder(
            Component.literal("환경 설정 (Options)"),
            btn -> {
                if (this.minecraft != null)
                {
                    this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options));
                }
            }
        ).bounds(btnX, btnY, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        btnY += BUTTON_HEIGHT + BUTTON_GAP;

        this.addRenderableWidget(Button.builder(
            Component.literal("게임 종료 (Quit Game)"),
            btn -> {
                if (this.minecraft != null)
                {
                    this.minecraft.stop();
                }
            }
        ).bounds(btnX, btnY, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    @Override
    public boolean shouldCloseOnEsc()
    {
        return false;
    }

    private void showNotice(@NotNull final String message)
    {
        this.statusNotice = message;
        this.statusNoticeUntilMs = System.currentTimeMillis() + NOTICE_TTL_MS;
    }

    @Override
    public void render(@NotNull final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick)
    {
        RtsScreenTheme.renderBackdrop(graphics, this.width, this.height);

        final int centerX = this.width / 2;
        final int cardWidth = 310;
        final int cardHeight = 230;
        final int cardX = centerX - (cardWidth / 2);
        final int cardY = Math.max(24, (this.height - cardHeight) / 2);

        RtsScreenTheme.renderCard(graphics, cardX, cardY, cardWidth, cardHeight, RtsScreenTheme.ACCENT_GOLD);

        graphics.drawCenteredString(
            this.font,
            "MINECITIES RTS",
            centerX,
            cardY + 18,
            RtsScreenTheme.ACCENT_GOLD
        );
        graphics.drawCenteredString(
            this.font,
            "도시 건설 · 시민 지휘 · 정착지 성장 시뮬레이션",
            centerX,
            cardY + 34,
            RtsScreenTheme.TEXT_SECONDARY
        );
        graphics.hLine(cardX + 20, cardX + cardWidth - 20, cardY + 52, 0x55E6B84C);

        super.render(graphics, mouseX, mouseY, partialTick);

        if (this.statusNotice != null && System.currentTimeMillis() <= this.statusNoticeUntilMs)
        {
            graphics.drawCenteredString(
                this.font,
                this.statusNotice,
                centerX,
                cardY + cardHeight + 12,
                RtsScreenTheme.STATUS_WARN
            );
        }

        graphics.drawCenteredString(
            this.font,
            "상시 3인칭 전략 시점 | 첫 클릭 정착지 설립 | F4: 긴급 1인칭 전환",
            centerX,
            this.height - 20,
            RtsScreenTheme.ACCENT_MUTED
        );
    }
}
