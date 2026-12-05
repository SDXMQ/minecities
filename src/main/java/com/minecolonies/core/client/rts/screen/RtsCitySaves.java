package com.minecolonies.core.client.rts.screen;

import com.ldtteam.structurize.storage.StructurePackMeta;
import com.ldtteam.structurize.storage.StructurePacks;
import com.minecolonies.api.util.Log;
import com.minecolonies.core.rts.RtsGameSavedData;
import com.minecolonies.core.rts.RtsGameSettings;
import com.minecolonies.core.rts.RtsPendingGame;
import net.minecraft.FileUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Creating, finding, loading and deleting city saves. A city save is a singleplayer world that carries
 * {@link RtsGameSavedData}; other worlds are not shown.
 */
public final class RtsCitySaves
{
    /**
     * A city save as listed on the load screen.
     */
    public record CitySave(@NotNull String levelId, long lastPlayed, boolean locked, @NotNull RtsGameSettings settings)
    {
    }

    private RtsCitySaves()
    {
    }

    /**
     * Lists city saves, most recently played first.
     */
    @NotNull
    public static CompletableFuture<List<CitySave>> list(@NotNull final Minecraft mc)
    {
        final LevelStorageSource source = mc.getLevelSource();
        final LevelStorageSource.LevelCandidates candidates;
        try
        {
            candidates = source.findLevelCandidates();
        }
        catch (final Exception e)
        {
            Log.getLogger().warn("Could not list city saves", e);
            return CompletableFuture.completedFuture(List.of());
        }
        return source.loadLevelSummaries(candidates).thenApply(summaries -> {
            final List<CitySave> saves = new ArrayList<>();
            for (final LevelSummary summary : summaries)
            {
                final RtsGameSettings settings = readSettings(source.getBaseDir().resolve(summary.getLevelId()));
                if (settings != null)
                {
                    saves.add(new CitySave(summary.getLevelId(), summary.getLastPlayed(), summary.isLocked(), settings));
                }
            }
            saves.sort(Comparator.comparingLong(CitySave::lastPlayed).reversed());
            return saves;
        });
    }

    @Nullable
    private static RtsGameSettings readSettings(@NotNull final Path levelDir)
    {
        final Path file = levelDir.resolve("data").resolve(RtsGameSavedData.DATA_NAME + ".dat");
        if (!Files.isRegularFile(file))
        {
            return null;
        }
        try
        {
            final CompoundTag data = NbtIo.readCompressed(file.toFile()).getCompound("data");
            return data.contains(RtsGameSavedData.TAG_SETTINGS) ? RtsGameSettings.read(data.getCompound(RtsGameSavedData.TAG_SETTINGS)) : null;
        }
        catch (final IOException e)
        {
            Log.getLogger().warn("Could not read city save {}", levelDir, e);
            return null;
        }
    }

    /**
     * Creates a new world for the city and starts it. The server picks the settings up on the first login.
     */
    public static void createAndStart(@NotNull final Minecraft mc, @NotNull final RtsGameSettings settings, @NotNull final String seedText) throws IOException
    {
        final String folder = FileUtil.findAvailableName(mc.getLevelSource().getBaseDir(), "city", "");

        final GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_KEEPINVENTORY).set(true, null);
        rules.getRule(GameRules.RULE_DOINSOMNIA).set(false, null);
        rules.getRule(GameRules.RULE_SHOWDEATHMESSAGES).set(false, null);
        rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, null);

        final LevelSettings levelSettings = new LevelSettings(
          settings.cityName(),
          settings.mode().gameType(),
          false,
          settings.difficulty().worldDifficulty(),
          true,
          rules,
          WorldDataConfiguration.DEFAULT);
        final long seed = WorldOptions.parseSeed(seedText).orElse(WorldOptions.randomSeed());

        RtsPendingGame.set(settings);
        mc.createWorldOpenFlows().createFreshLevel(folder, levelSettings, new WorldOptions(seed, true, false), WorldPresets::createNormalWorldDimensions);
    }

    public static void load(@NotNull final Minecraft mc, @NotNull final CitySave save, @NotNull final net.minecraft.client.gui.screens.Screen parent)
    {
        RtsPendingGame.clear();
        mc.createWorldOpenFlows().loadLevel(parent, save.levelId());
    }

    public static void delete(@NotNull final Minecraft mc, @NotNull final CitySave save) throws IOException
    {
        try (LevelStorageSource.LevelStorageAccess access = mc.getLevelSource().createAccess(save.levelId()))
        {
            access.deleteLevel();
        }
    }

    /**
     * Names of the installed structure packs, the default first.
     */
    @NotNull
    public static List<String> stylePacks()
    {
        final List<String> names = new ArrayList<>();
        try
        {
            for (final StructurePackMeta meta : StructurePacks.getPackMetas())
            {
                if (meta.getName() != null && !meta.getName().isEmpty() && !names.contains(meta.getName()))
                {
                    names.add(meta.getName());
                }
            }
        }
        catch (final RuntimeException e)
        {
            Log.getLogger().debug("Structure packs not available yet", e);
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        names.remove(RtsGameSettings.DEFAULT_STYLE_PACK);
        names.add(0, RtsGameSettings.DEFAULT_STYLE_PACK);
        return names;
    }
}
