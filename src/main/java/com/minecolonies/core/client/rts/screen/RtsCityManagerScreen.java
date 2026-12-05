package com.minecolonies.core.client.rts.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * RTS city save/load/delete manager replacing vanilla SelectWorldScreen.
 */
public class RtsCityManagerScreen extends Screen
{
    private static final int PAGE_SIZE = 4;
    private static final int ROW_HEIGHT = 42;
    private static final int ROW_GAP = 6;
    private static final DateTimeFormatter LAST_PLAYED_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final Screen parent;
    private final List<LevelSummary> cities = new ArrayList<>();
    private int currentPage = 0;
    private boolean loading = false;
    private boolean loadedOnce = false;
    @Nullable
    private String pendingDeleteLevelId = null;
    @Nullable
    private String statusMessage = null;
    private int statusColor = RtsScreenTheme.TEXT_SECONDARY;

    public RtsCityManagerScreen(@NotNull final Screen parent)
    {
        super(Component.literal("도시 불러오기 및 관리"));
        this.parent = parent;
    }

    @Override
    protected void init()
    {
        super.init();

        if (!this.loadedOnce)
        {
            this.loadedOnce = true;
            reloadCities();
            return;
        }

        final int panelWidth = Math.min(480, this.width - 28);
        final int panelX = (this.width - panelWidth) / 2;
        final int listTop = 64;

        final int totalPages = getTotalPages();
        this.currentPage = Math.max(0, Math.min(this.currentPage, totalPages - 1));
        final int startIndex = this.currentPage * PAGE_SIZE;
        final int endIndex = Math.min(this.cities.size(), startIndex + PAGE_SIZE);

        for (int i = startIndex; i < endIndex; i++)
        {
            final LevelSummary summary = this.cities.get(i);
            final int rowIndex = i - startIndex;
            final int rowY = listTop + rowIndex * (ROW_HEIGHT + ROW_GAP);
            final int btnY = rowY + 11;

            final boolean confirmDelete = summary.getLevelId().equals(this.pendingDeleteLevelId);
            final int deleteWidth = confirmDelete ? 76 : 52;
            final int playWidth = 54;
            final int deleteX = panelX + panelWidth - deleteWidth - 10;
            final int playX = deleteX - playWidth - 6;

            final Button playButton = this.addRenderableWidget(Button.builder(
                Component.literal("접속"),
                btn -> {
                    if (this.minecraft != null)
                    {
                        this.pendingDeleteLevelId = null;
                        this.minecraft.createWorldOpenFlows().loadLevel(this, summary.getLevelId());
                    }
                }
            ).bounds(playX, btnY, playWidth, 20).build());
            playButton.active = !summary.isDisabled() && !summary.isLocked();

            final Button deleteButton = this.addRenderableWidget(Button.builder(
                Component.literal(confirmDelete ? "정말 삭제?" : "삭제"),
                btn -> onDeleteClicked(summary)
            ).bounds(deleteX, btnY, deleteWidth, 20).build());
            deleteButton.active = !summary.isLocked();
        }

        final int bottomY = this.height - 36;
        final int newCityW = 94;
        final int navW = 62;
        final int refreshW = 68;
        final int backW = 74;
        final int gap = 6;
        final int totalBottomW = newCityW + navW + navW + refreshW + backW + (gap * 4);
        int x = Math.max(12, (this.width - totalBottomW) / 2);

        this.addRenderableWidget(Button.builder(
            Component.literal("새 도시 건설"),
            btn -> {
                if (this.minecraft != null)
                {
                    this.minecraft.setScreen(new RtsCreateCityScreen(this));
                }
            }
        ).bounds(x, bottomY, newCityW, 20).build());
        x += newCityW + gap;

        final Button prevButton = this.addRenderableWidget(Button.builder(
            Component.literal("◀ 이전"),
            btn -> {
                if (this.currentPage > 0)
                {
                    this.currentPage--;
                    this.pendingDeleteLevelId = null;
                    this.rebuildWidgets();
                }
            }
        ).bounds(x, bottomY, navW, 20).build());
        prevButton.active = this.currentPage > 0;
        x += navW + gap;

        final Button nextButton = this.addRenderableWidget(Button.builder(
            Component.literal("다음 ▶"),
            btn -> {
                if (this.currentPage + 1 < getTotalPages())
                {
                    this.currentPage++;
                    this.pendingDeleteLevelId = null;
                    this.rebuildWidgets();
                }
            }
        ).bounds(x, bottomY, navW, 20).build());
        nextButton.active = this.currentPage + 1 < totalPages;
        x += navW + gap;

        this.addRenderableWidget(Button.builder(
            Component.literal("새로고침"),
            btn -> reloadCities()
        ).bounds(x, bottomY, refreshW, 20).build());
        x += refreshW + gap;

        this.addRenderableWidget(Button.builder(
            Component.literal("뒤로 가기"),
            btn -> onClose()
        ).bounds(x, bottomY, backW, 20).build());
    }

    private int getTotalPages()
    {
        return Math.max(1, (this.cities.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    private void onDeleteClicked(@NotNull final LevelSummary summary)
    {
        if (this.minecraft == null)
        {
            return;
        }

        if (!summary.getLevelId().equals(this.pendingDeleteLevelId))
        {
            this.pendingDeleteLevelId = summary.getLevelId();
            this.statusMessage = "한 번 더 누르면 '" + summary.getLevelName() + "' 도시가 영구 삭제됩니다.";
            this.statusColor = RtsScreenTheme.STATUS_WARN;
            this.rebuildWidgets();
            return;
        }

        try (LevelStorageSource.LevelStorageAccess access =
                 this.minecraft.getLevelSource().createAccess(summary.getLevelId()))
        {
            access.deleteLevel();
            this.pendingDeleteLevelId = null;
            this.statusMessage = "'" + summary.getLevelName() + "' 도시를 삭제했습니다.";
            this.statusColor = RtsScreenTheme.ACCENT_CYAN;
        }
        catch (final IOException ex)
        {
            this.pendingDeleteLevelId = null;
            this.statusMessage = "도시 삭제 실패: " + ex.getMessage();
            this.statusColor = RtsScreenTheme.STATUS_ERROR;
        }

        reloadCities();
    }

    private void reloadCities()
    {
        if (this.minecraft == null)
        {
            return;
        }

        this.loading = true;
        this.pendingDeleteLevelId = null;

        try
        {
            final LevelStorageSource levelSource = this.minecraft.getLevelSource();
            final LevelStorageSource.LevelCandidates candidates = levelSource.findLevelCandidates();
            levelSource.loadLevelSummaries(candidates).whenComplete((summaries, throwable) -> {
                if (this.minecraft != null)
                {
                    this.minecraft.execute(() -> {
                        this.loading = false;
                        if (throwable != null)
                        {
                            this.cities.clear();
                            this.statusMessage = "도시 목록을 불러오지 못했습니다: " + throwable.getMessage();
                            this.statusColor = RtsScreenTheme.STATUS_ERROR;
                        }
                        else
                        {
                            this.cities.clear();
                            if (summaries != null)
                            {
                                this.cities.addAll(summaries);
                                this.cities.sort(Comparator.comparingLong(LevelSummary::getLastPlayed).reversed());
                            }
                            this.currentPage = Math.max(0, Math.min(this.currentPage, getTotalPages() - 1));
                        }
                        this.rebuildWidgets();
                    });
                }
            });
        }
        catch (final LevelStorageException ex)
        {
            this.loading = false;
            this.cities.clear();
            this.statusMessage = "저장 폴더를 읽을 수 없습니다: " + ex.getMessage();
            this.statusColor = RtsScreenTheme.STATUS_ERROR;
            this.rebuildWidgets();
        }
    }

    @Override
    public void onClose()
    {
        this.pendingDeleteLevelId = null;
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
        final int panelWidth = Math.min(480, this.width - 28);
        final int panelX = (this.width - panelWidth) / 2;

        graphics.drawCenteredString(this.font, "도시 불러오기 및 관리", centerX, 16, RtsScreenTheme.ACCENT_GOLD);
        graphics.drawCenteredString(
            this.font,
            "총 " + this.cities.size() + "개 도시 (" + (this.currentPage + 1) + " / " + getTotalPages() + " 페이지)",
            centerX,
            32,
            RtsScreenTheme.TEXT_SECONDARY
        );

        final int listTop = 64;
        if (this.loading)
        {
            graphics.drawCenteredString(this.font, "저장된 도시 목록을 불러오는 중...", centerX, listTop + 40, RtsScreenTheme.TEXT_SECONDARY);
        }
        else if (this.cities.isEmpty())
        {
            RtsScreenTheme.renderCard(graphics, panelX, listTop, panelWidth, 72, RtsScreenTheme.ACCENT_MUTED);
            graphics.drawCenteredString(
                this.font,
                "저장된 도시가 없습니다. 아래 [새 도시 건설] 버튼을 눌러 첫 도시를 시작하세요!",
                centerX,
                listTop + 30,
                RtsScreenTheme.TEXT_PRIMARY
            );
        }
        else
        {
            final int startIndex = this.currentPage * PAGE_SIZE;
            final int endIndex = Math.min(this.cities.size(), startIndex + PAGE_SIZE);
            for (int i = startIndex; i < endIndex; i++)
            {
                final LevelSummary summary = this.cities.get(i);
                final int rowY = listTop + (i - startIndex) * (ROW_HEIGHT + ROW_GAP);
                final boolean selectedDelete = summary.getLevelId().equals(this.pendingDeleteLevelId);
                final int border = selectedDelete ? RtsScreenTheme.STATUS_ERROR : RtsScreenTheme.ACCENT_CYAN;

                RtsScreenTheme.renderCard(graphics, panelX, rowY, panelWidth, ROW_HEIGHT, border);

                final String lockTag = summary.isLocked() ? " [잠김]" : "";
                graphics.drawString(
                    this.font,
                    summary.getLevelName() + lockTag,
                    panelX + 10,
                    rowY + 8,
                    RtsScreenTheme.TEXT_PRIMARY
                );

                final String playedText = summary.getLastPlayed() > 0L
                    ? LAST_PLAYED_FORMAT.format(Instant.ofEpochMilli(summary.getLastPlayed()))
                    : "플레이 기록 없음";
                graphics.drawString(
                    this.font,
                    "폴더: " + summary.getLevelId() + " | 최근: " + playedText,
                    panelX + 10,
                    rowY + 24,
                    RtsScreenTheme.TEXT_SECONDARY
                );
            }
        }

        if (this.statusMessage != null)
        {
            graphics.drawCenteredString(this.font, this.statusMessage, centerX, this.height - 54, this.statusColor);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
