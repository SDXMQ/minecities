package com.minecolonies.core.client.rts.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/**
 * Single-form RTS city creation screen that skips vanilla world-creation tabs.
 */
public class RtsCreateCityScreen extends Screen
{
    private static final int CARD_WIDTH = 340;
    private static final int CARD_HEIGHT = 236;
    private static final int FIELD_WIDTH = 280;

    private final Screen parent;
    private EditBox cityNameBox;
    private EditBox seedBox;
    private Button styleButton;
    private int styleIndex = 0;

    public RtsCreateCityScreen(@NotNull final Screen parent)
    {
        super(Component.literal("새 도시 건설"));
        this.parent = parent;
    }

    @Override
    protected void init()
    {
        super.init();

        final int centerX = this.width / 2;
        final int cardX = centerX - (CARD_WIDTH / 2);
        final int cardY = Math.max(20, (this.height - CARD_HEIGHT) / 2);
        final int fieldX = centerX - (FIELD_WIDTH / 2);

        final String previousName = this.cityNameBox != null
            ? this.cityNameBox.getValue()
            : RtsWorldPipeline.DEFAULT_CITY_NAME;
        final String previousSeed = this.seedBox != null
            ? this.seedBox.getValue()
            : "";

        this.cityNameBox = new EditBox(
            this.font,
            fieldX,
            cardY + 62,
            FIELD_WIDTH,
            20,
            Component.literal("도시 이름")
        );
        this.cityNameBox.setMaxLength(48);
        this.cityNameBox.setValue(previousName);
        this.cityNameBox.setHint(Component.literal("예: 뉴 서울, 아발론"));
        this.addRenderableWidget(this.cityNameBox);
        this.setInitialFocus(this.cityNameBox);

        this.styleButton = this.addRenderableWidget(Button.builder(
            styleLabel(),
            btn -> {
                this.styleIndex = (this.styleIndex + 1) % RtsWorldPipeline.AVAILABLE_STYLES.size();
                btn.setMessage(styleLabel());
            }
        ).bounds(fieldX, cardY + 104, FIELD_WIDTH, 22).build());

        this.seedBox = new EditBox(
            this.font,
            fieldX,
            cardY + 148,
            FIELD_WIDTH,
            20,
            Component.literal("지형 시드")
        );
        this.seedBox.setMaxLength(64);
        this.seedBox.setValue(previousSeed);
        this.seedBox.setHint(Component.literal("비워두면 무작위 지형 생성"));
        this.addRenderableWidget(this.seedBox);

        final int halfBtnW = (FIELD_WIDTH - 8) / 2;
        this.addRenderableWidget(Button.builder(
            Component.literal("도시 생성 및 시작"),
            btn -> createAndStartCity()
        ).bounds(fieldX, cardY + 188, halfBtnW, 22).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("뒤로 가기"),
            btn -> onClose()
        ).bounds(fieldX + halfBtnW + 8, cardY + 188, halfBtnW, 22).build());
    }

    @NotNull
    private Component styleLabel()
    {
        return Component.literal("건축 스타일: " + RtsWorldPipeline.AVAILABLE_STYLES.get(this.styleIndex));
    }

    private void createAndStartCity()
    {
        if (this.minecraft == null)
        {
            return;
        }

        final String cityName = this.cityNameBox != null ? this.cityNameBox.getValue() : RtsWorldPipeline.DEFAULT_CITY_NAME;
        final String stylePack = RtsWorldPipeline.AVAILABLE_STYLES.get(this.styleIndex);
        final String seed = this.seedBox != null ? this.seedBox.getValue() : "";

        RtsWorldPipeline.prepareNewCityRequest(cityName, stylePack, seed);
        this.minecraft.setScreen(new GenericDirtMessageScreen(Component.literal("새 도시 지형을 생성하고 있습니다...")));
        CreateWorldScreen.openFresh(this.minecraft, this);
    }

    @Override
    public void onClose()
    {
        RtsWorldPipeline.clearPendingAutoCreate();
        if (this.minecraft != null)
        {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public void render(@NotNull final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick)
    {
        RtsScreenTheme.renderBackdrop(graphics, this.width, this.height);

        final int centerX = this.width / 2;
        final int cardX = centerX - (CARD_WIDTH / 2);
        final int cardY = Math.max(20, (this.height - CARD_HEIGHT) / 2);
        final int fieldX = centerX - (FIELD_WIDTH / 2);

        RtsScreenTheme.renderCard(graphics, cardX, cardY, CARD_WIDTH, CARD_HEIGHT, RtsScreenTheme.ACCENT_CYAN);

        graphics.drawCenteredString(this.font, "새 도시 건설", centerX, cardY + 16, RtsScreenTheme.ACCENT_GOLD);
        graphics.drawCenteredString(
            this.font,
            "월드 생성 후 지면 첫 클릭 시 시청이 설립됩니다",
            centerX,
            cardY + 30,
            RtsScreenTheme.TEXT_SECONDARY
        );

        graphics.drawString(this.font, "도시 이름", fieldX, cardY + 50, RtsScreenTheme.TEXT_PRIMARY);
        graphics.drawString(this.font, "기본 건축 양식", fieldX, cardY + 92, RtsScreenTheme.TEXT_PRIMARY);
        graphics.drawString(this.font, "지형 시드 (선택)", fieldX, cardY + 136, RtsScreenTheme.TEXT_PRIMARY);

        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
