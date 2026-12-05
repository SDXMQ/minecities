package com.minecolonies.core.client.rts.screen;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Pure client-side pipeline state shared between custom RTS startup/management screens
 * and in-world RTS initialization. Kept headless-safe for unit testing.
 */
public final class RtsWorldPipeline
{
    public static final String CMD_FOUND_COLONY_PREFIX = "__RTS_FOUND__:";
    public static final String CMD_SYNC_CAMERA_ANCHOR = "__RTS_ANCHOR__";

    public static final String DEFAULT_CITY_NAME = "새 정착지";
    public static final String DEFAULT_STYLE_PACK = "Caledonia";

    public static final List<String> AVAILABLE_STYLES = List.of(
        "Caledonia",
        "Minecolonies Original",
        "Medieval Oak",
        "Colonial",
        "Nordic",
        "Asian"
    );

    private static final int MAX_STYLE_CHARS = 32;
    private static final int MAX_CITY_CHARS = 48;

    private static volatile boolean pendingAutoCreate = false;
    private static volatile String pendingCityName = DEFAULT_CITY_NAME;
    private static volatile String pendingStylePack = DEFAULT_STYLE_PACK;
    private static volatile String pendingSeed = "";

    private static volatile String activeCityName = DEFAULT_CITY_NAME;
    private static volatile String activeStylePack = DEFAULT_STYLE_PACK;

    private RtsWorldPipeline()
    {
    }

    public static synchronized void prepareNewCityRequest(
        @Nullable final String cityName,
        @Nullable final String stylePack,
        @Nullable final String seed)
    {
        final String sanitizedName = sanitizeCityName(cityName);
        final String sanitizedStyle = sanitizeStylePack(stylePack);
        final String sanitizedSeed = seed == null ? "" : seed.trim();

        pendingCityName = sanitizedName;
        pendingStylePack = sanitizedStyle;
        pendingSeed = sanitizedSeed;
        pendingAutoCreate = true;

        activeCityName = sanitizedName;
        activeStylePack = sanitizedStyle;
    }

    public static synchronized boolean consumePendingAutoCreate()
    {
        final boolean wasPending = pendingAutoCreate;
        pendingAutoCreate = false;
        return wasPending;
    }

    public static boolean hasPendingAutoCreate()
    {
        return pendingAutoCreate;
    }

    public static synchronized void clearPendingAutoCreate()
    {
        pendingAutoCreate = false;
    }

    public static synchronized void resetAll()
    {
        pendingAutoCreate = false;
        pendingCityName = DEFAULT_CITY_NAME;
        pendingStylePack = DEFAULT_STYLE_PACK;
        pendingSeed = "";
        activeCityName = DEFAULT_CITY_NAME;
        activeStylePack = DEFAULT_STYLE_PACK;
    }

    @NotNull
    public static String getPendingCityName()
    {
        return pendingCityName;
    }

    @NotNull
    public static String getPendingStylePack()
    {
        return pendingStylePack;
    }

    @NotNull
    public static String getPendingSeed()
    {
        return pendingSeed;
    }

    @NotNull
    public static String getActiveCityName()
    {
        return activeCityName;
    }

    @NotNull
    public static String getActiveStylePack()
    {
        return activeStylePack;
    }

    public static synchronized void setActiveCityMetadata(
        @Nullable final String cityName,
        @Nullable final String stylePack)
    {
        activeCityName = sanitizeCityName(cityName);
        activeStylePack = sanitizeStylePack(stylePack);
    }

    /**
     * Encodes founding metadata into the 128-char {@code jobId} slot of {@code RtsCitizenCommandMessage}.
     */
    @NotNull
    public static String formatFoundingCommandJobId(
        @Nullable final String cityName,
        @Nullable final String stylePack)
    {
        final String safeStyle = capLength(sanitizeStylePack(stylePack).replace('|', ' '), MAX_STYLE_CHARS);
        final String safeCity = capLength(sanitizeCityName(cityName).replace('|', ' '), MAX_CITY_CHARS);
        return CMD_FOUND_COLONY_PREFIX + safeStyle + "|" + safeCity;
    }

    @NotNull
    public static String sanitizeCityName(@Nullable final String rawName)
    {
        if (rawName == null)
        {
            return DEFAULT_CITY_NAME;
        }
        final String trimmed = rawName.replace('\r', ' ').replace('\n', ' ').trim();
        return trimmed.isEmpty() ? DEFAULT_CITY_NAME : capLength(trimmed, MAX_CITY_CHARS);
    }

    @NotNull
    public static String sanitizeStylePack(@Nullable final String rawStyle)
    {
        if (rawStyle == null)
        {
            return DEFAULT_STYLE_PACK;
        }
        final String trimmed = rawStyle.replace('\r', ' ').replace('\n', ' ').trim();
        return trimmed.isEmpty() ? DEFAULT_STYLE_PACK : capLength(trimmed, MAX_STYLE_CHARS);
    }

    @NotNull
    private static String capLength(@NotNull final String value, final int maxChars)
    {
        return value.length() <= maxChars ? value : value.substring(0, maxChars);
    }
}
