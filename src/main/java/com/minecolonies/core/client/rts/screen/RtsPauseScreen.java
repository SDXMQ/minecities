package com.minecolonies.core.client.rts.screen;

import com.minecolonies.core.client.rts.RtsCameraController;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/**
 * Custom RTS pause menu replacing vanilla PauseScreen.
 */
public class RtsPauseScreen extends Screen
{
    private static final int CARD_WIDTH = 280;
    private static final int CARD_HEIGHT = 188;
    private static final int BUTTON_WIDTH = 220;
    private static final int BUTTON_HEIGHT = 22;
    private static final int BUTTON_GAP = 6;

    public RtsPauseScreen()
    {
        super(Component.literal("도시 일시 정지"));
    }

    @Override
    protected void init()
    {
        super.init();

        final int centerX = this.width / 2;
        final int cardY = Math.max(24, (this.height - CARD_HEIGHT) / 2);
        final int btnX = centerX - (BUTTON_WIDTH / 2);
        int btnY = cardY + 56;

        this.addRenderableWidget(Button.builder(
            Component.literal("도시로 돌아가기 (Resume)"),
            btn -> onClose()
        ).bounds(btnX, btnY, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        btnY += BUTTON_HEIGHT + BUTTON_GAP;

        this.addRenderableWidget(Button.builder(
            Component.literal("시청 / 중심지로 카메라 이동"),
            btn -> {
                if (this.minecraft != null)
                {
                    RtsCameraController.focusOnColonyCenter(this.minecraft);
                }
                onClose();
            }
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
            Component.literal("도시 저장 후 타이틀로"),
            btn -> saveAndExitToTitle()
        ).bounds(btnX, btnY, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    @Override
    public boolean isPauseScreen()
    {
        return true;
    }

    @Override
    public void onClose()
    {
        if (this.minecraft != null)
        {
            this.minecraft.setScreen(null);
            if (RtsCameraController.isActive())
            {
                this.minecraft.mouseHandler.releaseMouse();
            }
        }
    }

    private void saveAndExitToTitle()
    {
        if (this.minecraft == null)
        {
            return;
        }

        RtsCameraController.resetWorldSessionState();
        RtsWorldPipeline.clearPendingAutoCreate();

        final boolean local = this.minecraft.isLocalServer();
        if (this.minecraft.level != null)
        {
            this.minecraft.level.disconnect();
        }
        if (local)
        {
            this.minecraft.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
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

        final int centerX = this.width / 2;
        final int cardX = centerX - (CARD_WIDTH / 2);
        final int cardY = Math.max(24, (this.height - CARD_HEIGHT) / 2);

        RtsScreenTheme.renderCard(graphics, cardX, cardY, CARD_WIDTH, CARD_HEIGHT, RtsScreenTheme.ACCENT_GOLD);

        graphics.drawCenteredString(this.font, "도시 운영 일시 정지", centerX, cardY + 18, RtsScreenTheme.ACCENT_GOLD);
        graphics.drawCenteredString(
            this.font,
            "도시 이름: " + RtsWorldPipeline.getActiveCityName(),
            centerX,
            cardY + 34,
            RtsScreenTheme.TEXT_SECONDARY
        );

        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
