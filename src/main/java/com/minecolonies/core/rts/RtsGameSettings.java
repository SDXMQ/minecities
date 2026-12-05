package com.minecolonies.core.rts;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What the player chose on the new game screen.
 */
public record RtsGameSettings(@NotNull String cityName, @NotNull String stylePack, @NotNull RtsGameMode mode, @NotNull RtsGameDifficulty difficulty)
{
    public static final String DEFAULT_CITY_NAME  = "새 도시";
    public static final String DEFAULT_STYLE_PACK = RtsBlueprintResolver.DEFAULT_STYLE_PACK;

    private static final int MAX_NAME_CHARS  = 32;
    private static final int MAX_STYLE_CHARS = 64;

    private static final String TAG_NAME       = "cityName";
    private static final String TAG_STYLE      = "stylePack";
    private static final String TAG_MODE       = "mode";
    private static final String TAG_DIFFICULTY = "difficulty";

    public RtsGameSettings
    {
        cityName = sanitize(cityName, DEFAULT_CITY_NAME, MAX_NAME_CHARS);
        stylePack = sanitize(stylePack, DEFAULT_STYLE_PACK, MAX_STYLE_CHARS);
    }

    @NotNull
    public CompoundTag write(@NotNull final CompoundTag tag)
    {
        tag.putString(TAG_NAME, cityName);
        tag.putString(TAG_STYLE, stylePack);
        tag.putInt(TAG_MODE, mode.id());
        tag.putInt(TAG_DIFFICULTY, difficulty.id());
        return tag;
    }

    @NotNull
    public static RtsGameSettings read(@NotNull final CompoundTag tag)
    {
        return new RtsGameSettings(
          tag.getString(TAG_NAME),
          tag.getString(TAG_STYLE),
          RtsGameMode.byId(tag.getInt(TAG_MODE)),
          RtsGameDifficulty.byId(tag.getInt(TAG_DIFFICULTY)));
    }

    public void toBytes(@NotNull final FriendlyByteBuf buf)
    {
        buf.writeUtf(cityName, MAX_NAME_CHARS * 4);
        buf.writeUtf(stylePack, MAX_STYLE_CHARS * 4);
        buf.writeVarInt(mode.id());
        buf.writeVarInt(difficulty.id());
    }

    @NotNull
    public static RtsGameSettings fromBytes(@NotNull final FriendlyByteBuf buf)
    {
        return new RtsGameSettings(
          buf.readUtf(MAX_NAME_CHARS * 4),
          buf.readUtf(MAX_STYLE_CHARS * 4),
          RtsGameMode.byId(buf.readVarInt()),
          RtsGameDifficulty.byId(buf.readVarInt()));
    }

    @NotNull
    private static String sanitize(@Nullable final String raw, @NotNull final String fallback, final int maxChars)
    {
        if (raw == null)
        {
            return fallback;
        }
        final String trimmed = raw.replace('\r', ' ').replace('\n', ' ').trim();
        if (trimmed.isEmpty())
        {
            return fallback;
        }
        return trimmed.length() <= maxChars ? trimmed : trimmed.substring(0, maxChars);
    }
}
