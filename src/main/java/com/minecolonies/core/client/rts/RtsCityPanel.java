package com.minecolonies.core.client.rts;

import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.ModBuildings;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.workorders.IWorkOrderView;
import com.minecolonies.api.research.IGlobalResearch;
import com.minecolonies.api.research.IGlobalResearchTree;
import com.minecolonies.api.research.ILocalResearch;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import static com.minecolonies.api.util.constant.TranslationConstants.PARTIAL_HAPPINESS_MODIFIER_NAME;

/**
 * City overview window of the RTS HUD: citizens' well-being, open requests, the construction queue and research,
 * read from the colony view the client already has.
 */
public final class RtsCityPanel
{
    public enum Tab
    {
        CITIZENS("citizens"),
        REQUESTS("requests"),
        CONSTRUCTION("construction"),
        RESEARCH("research");

        private final String name;

        Tab(final String name)
        {
            this.name = name;
        }

        @NotNull
        public Component title()
        {
            return Component.translatable("minecolonies.rts.city." + name);
        }
    }

    /**
     * One line of the panel; clicking it runs the action, if any.
     */
    public record Row(@NotNull Component text, int color, @Nullable Consumer<Minecraft> action)
    {
    }

    public static final int MAX_ROWS = 12;

    private static final int COLOR_TEXT  = 0xFFE8E8E8;
    private static final int COLOR_MUTED = 0xFF9AA4AE;
    private static final int COLOR_GOOD  = 0xFF6CE07A;
    private static final int COLOR_WARN  = 0xFFF2C744;
    private static final int COLOR_BAD   = 0xFFE06060;

    private static boolean open;
    private static Tab     tab = Tab.CITIZENS;

    private RtsCityPanel()
    {
    }

    public static boolean isOpen()
    {
        return open;
    }

    public static void toggle()
    {
        open = !open;
        RtsActions.playUiSound();
    }

    public static void close()
    {
        open = false;
    }

    @NotNull
    public static Tab tab()
    {
        return tab;
    }

    public static void selectTab(@NotNull final Tab selected)
    {
        tab = selected;
        open = true;
        RtsActions.playUiSound();
    }

    /**
     * Lines of the open tab, at most {@link #MAX_ROWS} plus an overflow note.
     */
    @NotNull
    public static List<Row> rows(@NotNull final Minecraft mc)
    {
        final IColonyView colony = RtsActions.managedColonyView(mc);
        if (colony == null)
        {
            return List.of(new Row(Component.translatable("minecolonies.rts.city.no_data"), COLOR_MUTED, null));
        }
        return switch (tab)
        {
            case CITIZENS -> citizenRows(colony);
            case REQUESTS -> requestRows(colony);
            case CONSTRUCTION -> constructionRows(colony);
            case RESEARCH -> researchRows(colony);
        };
    }

    // ------------------------------------------------------------------ citizens

    @NotNull
    private static List<Row> citizenRows(@NotNull final IColonyView colony)
    {
        final List<Row> rows = new ArrayList<>();
        int jobless = 0;
        int homeless = 0;
        int sick = 0;
        int hurt = 0;
        final Map<String, Double> factorSum = new HashMap<>();
        final Map<String, Integer> factorCount = new HashMap<>();
        for (final ICitizenDataView citizen : colony.getCitizens().values())
        {
            if (citizen.getWorkBuilding() == null)
            {
                jobless++;
            }
            if (citizen.getHomeBuilding() == null)
            {
                homeless++;
            }
            if (citizen.isSick())
            {
                sick++;
            }
            if (citizen.getHealth() < citizen.getMaxHealth() * 0.5D)
            {
                hurt++;
            }
            for (final String modifier : citizen.getHappinessHandler().getModifiers())
            {
                factorSum.merge(modifier, citizen.getHappinessHandler().getModifier(modifier).getFactor(null), Double::sum);
                factorCount.merge(modifier, 1, Integer::sum);
            }
        }

        final double happiness = colony.getOverallHappiness();
        rows.add(new Row(Component.translatable("minecolonies.rts.city.population", colony.getCitizenCount(), colony.getCitizenCountLimit()), COLOR_TEXT, null));
        rows.add(new Row(Component.translatable("minecolonies.rts.city.happiness", String.format(Locale.ROOT, "%.1f", happiness)),
          happiness < 5.0D ? COLOR_BAD : happiness >= 7.5D ? COLOR_GOOD : COLOR_WARN, null));
        rows.add(new Row(Component.translatable("minecolonies.rts.city.jobless", jobless), jobless > 0 ? COLOR_WARN : COLOR_MUTED,
          jobless > 0 ? RtsController::focusNextIdleCitizen : null));
        rows.add(new Row(Component.translatable("minecolonies.rts.city.homeless", homeless), homeless > 0 ? COLOR_WARN : COLOR_MUTED, null));
        rows.add(new Row(Component.translatable("minecolonies.rts.city.sick", sick, hurt), sick + hurt > 0 ? COLOR_BAD : COLOR_MUTED, null));

        final List<Map.Entry<String, Double>> complaints = new ArrayList<>();
        for (final Map.Entry<String, Double> entry : factorSum.entrySet())
        {
            final double average = entry.getValue() / factorCount.get(entry.getKey());
            if (average < 0.95D)
            {
                complaints.add(Map.entry(entry.getKey(), average));
            }
        }
        complaints.sort(Map.Entry.comparingByValue());
        rows.add(new Row(Component.translatable("minecolonies.rts.city.complaints"), COLOR_WARN, null));
        if (complaints.isEmpty())
        {
            rows.add(new Row(Component.translatable("minecolonies.rts.city.content"), COLOR_GOOD, null));
        }
        for (final Map.Entry<String, Double> complaint : complaints)
        {
            final MutableComponent text = Component.literal(" • ").append(Component.translatable(PARTIAL_HAPPINESS_MODIFIER_NAME + complaint.getKey()))
                                            .append(Component.literal(String.format(Locale.ROOT, "  %d%%", Math.round(complaint.getValue() * 100))));
            rows.add(new Row(text, complaint.getValue() < 0.75D ? COLOR_BAD : COLOR_WARN, null));
        }
        return cap(rows);
    }

    // ------------------------------------------------------------------ requests

    @NotNull
    private static List<Row> requestRows(@NotNull final IColonyView colony)
    {
        final List<Row> rows = new ArrayList<>();
        final List<Row> entries = new ArrayList<>();
        for (final IBuildingView building : colony.getClientBuildingManager().getBuildings().values())
        {
            for (final IRequest<?> request : building.getOpenRequestsOfBuilding())
            {
                final BlockPos pos = building.getPosition();
                entries.add(new Row(Component.translatable(building.getBuildingDisplayName()).withStyle(ChatFormatting.GRAY)
                                      .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                                      .append(request.getShortDisplayString().copy().withStyle(ChatFormatting.WHITE)),
                  COLOR_TEXT, mc -> RtsController.focusOn(pos)));
            }
        }
        rows.add(new Row(Component.translatable("minecolonies.rts.city.requests.count", entries.size()), entries.isEmpty() ? COLOR_GOOD : COLOR_WARN, null));
        if (entries.isEmpty())
        {
            rows.add(new Row(Component.translatable("minecolonies.rts.city.requests.none"), COLOR_MUTED, null));
        }
        rows.addAll(entries);
        return cap(rows);
    }

    // ------------------------------------------------------------------ construction

    @NotNull
    private static List<Row> constructionRows(@NotNull final IColonyView colony)
    {
        final List<Row> rows = new ArrayList<>();
        final List<IWorkOrderView> orders = new ArrayList<>(colony.getWorkOrders());
        orders.sort(Comparator.comparingInt(IWorkOrderView::getPriority).reversed());
        rows.add(new Row(Component.translatable("minecolonies.rts.city.construction.count", orders.size()), COLOR_TEXT, null));
        if (orders.isEmpty())
        {
            rows.add(new Row(Component.translatable("minecolonies.rts.city.construction.none"), COLOR_MUTED, null));
        }
        for (final IWorkOrderView order : orders)
        {
            final BlockPos pos = order.getLocation();
            final MutableComponent text = order.getDisplayName().copy().withStyle(ChatFormatting.WHITE);
            text.append(Component.literal(" — ").withStyle(ChatFormatting.DARK_GRAY))
              .append(Component.translatable(order.isClaimed() ? "minecolonies.rts.city.construction.claimed" : "minecolonies.rts.city.construction.waiting")
                        .withStyle(order.isClaimed() ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
            rows.add(new Row(text, COLOR_TEXT, mc -> RtsController.focusOn(pos)));
        }
        return cap(rows);
    }

    // ------------------------------------------------------------------ research

    @NotNull
    private static List<Row> researchRows(@NotNull final IColonyView colony)
    {
        final List<Row> rows = new ArrayList<>();
        final IBuildingView university = findUniversity(colony);
        final List<ILocalResearch> inProgress = colony.getResearchManager().getResearchTree().getResearchInProgress();
        rows.add(new Row(Component.translatable("minecolonies.rts.city.research.summary", inProgress.size(),
          colony.getResearchManager().getResearchTree().getCompletedList().size()), COLOR_TEXT, null));
        for (final ILocalResearch research : inProgress)
        {
            final IGlobalResearch global = IGlobalResearchTree.getInstance().getResearch(research.getBranch(), research.getId());
            if (global == null)
            {
                continue;
            }
            final int total = Math.max(1, IGlobalResearchTree.getInstance().getBranchData(research.getBranch()).getBaseTime(research.getDepth()));
            final int percent = Math.min(100, research.getProgress() * 100 / total);
            rows.add(new Row(Component.literal(" • ").append(MutableComponent.create(global.getName()))
                               .append(Component.literal("  " + percent + "%").withStyle(ChatFormatting.AQUA)), COLOR_TEXT, null));
        }
        if (university == null)
        {
            rows.add(new Row(Component.translatable("minecolonies.rts.city.research.no_university"), COLOR_WARN, null));
        }
        else
        {
            rows.add(new Row(Component.translatable("minecolonies.rts.city.research.open"), COLOR_GOOD, mc -> university.openGui(false)));
        }
        return cap(rows);
    }

    @Nullable
    private static IBuildingView findUniversity(@NotNull final IColonyView colony)
    {
        for (final IBuildingView building : colony.getClientBuildingManager().getBuildings().values())
        {
            if (building.getBuildingType() == ModBuildings.university.get() && building.getBuildingLevel() > 0)
            {
                return building;
            }
        }
        return null;
    }

    @NotNull
    private static List<Row> cap(@NotNull final List<Row> rows)
    {
        if (rows.size() <= MAX_ROWS)
        {
            return rows;
        }
        final List<Row> capped = new ArrayList<>(rows.subList(0, MAX_ROWS - 1));
        capped.add(new Row(Component.translatable("minecolonies.rts.city.more", rows.size() - (MAX_ROWS - 1)), COLOR_MUTED, null));
        return capped;
    }

    /**
     * Width a row needs, so the HUD can size the window.
     */
    public static int width(@NotNull final Font font, @NotNull final List<Row> rows)
    {
        int w = 0;
        for (final Row row : rows)
        {
            w = Math.max(w, font.width(row.text()));
        }
        return w;
    }

    static void drawRow(@NotNull final GuiGraphics graphics, @NotNull final Font font, @NotNull final Row row, final int x, final int y, final int maxWidth, final boolean hot)
    {
        if (hot && row.action() != null)
        {
            graphics.fill(x - 2, y - 1, x + maxWidth + 2, y + font.lineHeight, 0x40FFFFFF);
        }
        graphics.drawString(font, Language.getInstance().getVisualOrder(font.substrByWidth(row.text(), maxWidth)), x, y, row.color(), true);
    }
}
