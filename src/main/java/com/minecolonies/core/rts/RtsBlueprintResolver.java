package com.minecolonies.core.rts;

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.blueprints.v1.BlueprintTagUtils;
import com.ldtteam.structurize.storage.StructurePackMeta;
import com.ldtteam.structurize.storage.StructurePacks;
import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.compatibility.newstruct.BlueprintMapping;
import com.minecolonies.api.util.Log;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Predicate;

/**
 * Finds the level-1 blueprint that should be used when a zone automatically places its hut.
 */
public final class RtsBlueprintResolver
{
    public static final String DEFAULT_STYLE_PACK = "Caledonia";

    private static final String BLUEPRINT_EXTENSION = ".blueprint";

    private RtsBlueprintResolver()
    {
    }

    /**
     * Resolves the canonical level-1 blueprint of {@code hutBlock} in {@code stylePack}.
     * Search order: exact canonical name ({@code farmer1}), any level-1 variant, any blueprint of the hut.
     *
     * @return the blueprint or null if the pack is unknown or holds no matching blueprint.
     */
    @Nullable
    public static Blueprint findLevelOneBlueprint(@NotNull final String stylePack, @NotNull final Block hutBlock, @NotNull final String schematicName)
    {
        final String pack = resolvePackName(stylePack);
        if (pack == null)
        {
            return null;
        }

        final Predicate<Blueprint> isHut = bp -> !BlueprintTagUtils.isInvisible(bp) && bp.getBlockState(bp.getPrimaryBlockOffset()).getBlock() == hutBlock;

        Blueprint match = StructurePacks.findBlueprint(pack, isHut.and(bp -> isCanonicalLevelOneName(bp.getFileName(), schematicName)));
        if (match == null)
        {
            match = StructurePacks.findBlueprint(pack, isHut.and(bp -> isLevelOneFileName(bp.getFileName())));
        }
        if (match == null)
        {
            match = StructurePacks.findBlueprint(pack, isHut);
        }
        return match;
    }

    /**
     * Resolves the pack-relative blueprint path of the level-1 hut of the zone, falling back to MineColonies'
     * legacy path mapping when the structure pack cannot be queried (e.g. on a server without client packs loaded).
     */
    @NotNull
    public static String resolveBlueprintPath(@NotNull final String stylePack, @NotNull final RtsZoneType zoneType)
    {
        final AbstractBlockHut<?> hutBlock = zoneType.hutBlock();
        if (hutBlock != null)
        {
            try
            {
                final String path = pathOf(findLevelOneBlueprint(stylePack, hutBlock, zoneType.schematicName()), stylePack);
                if (path != null)
                {
                    return path;
                }
            }
            catch (final RuntimeException e)
            {
                Log.getLogger().debug("RTS: could not query structure pack {} for {}", stylePack, zoneType.getSerializedName(), e);
            }
        }
        return resolveFallbackBlueprintPath(stylePack, zoneType.schematicName());
    }

    @NotNull
    public static String resolveFallbackBlueprintPath(@NotNull final String stylePack, @NotNull final String schematic)
    {
        final String mappedPath = BlueprintMapping.getPathMapping(normalizeStyleName(stylePack), schematic);
        if (mappedPath != null)
        {
            return normalizeBlueprintSubPath(mappedPath);
        }
        final String genericPath = BlueprintMapping.getPathMapping("", schematic);
        return normalizeBlueprintSubPath(genericPath != null ? genericPath : "fundamentals/" + schematic);
    }

    /**
     * Normalizes a pack-relative path to forward slashes, no leading slash and an explicit level-1 {@code .blueprint} file.
     */
    @NotNull
    public static String normalizeBlueprintSubPath(@NotNull final String rawPath)
    {
        String clean = rawPath.replace('\\', '/').trim();
        while (clean.startsWith("/"))
        {
            clean = clean.substring(1);
        }
        if (clean.endsWith(BLUEPRINT_EXTENSION))
        {
            return clean;
        }
        if (clean.matches(".*[^0-9][1-5]$"))
        {
            return clean + BLUEPRINT_EXTENSION;
        }
        return clean + "1" + BLUEPRINT_EXTENSION;
    }

    static boolean isCanonicalLevelOneName(@Nullable final String fileName, @NotNull final String schematicName)
    {
        if (fileName == null || fileName.isEmpty() || schematicName.isEmpty())
        {
            return false;
        }
        final String base = stripExtension(fileName);
        return base.equalsIgnoreCase(schematicName + "1") || base.equalsIgnoreCase(schematicName);
    }

    static boolean isLevelOneFileName(@Nullable final String fileName)
    {
        if (fileName == null || fileName.isEmpty())
        {
            return false;
        }
        final String base = stripExtension(fileName);
        return base.endsWith("1") && (base.length() < 2 || !Character.isDigit(base.charAt(base.length() - 2)));
    }

    @Nullable
    private static String resolvePackName(@NotNull final String stylePack)
    {
        if (StructurePacks.hasPack(stylePack))
        {
            return stylePack;
        }
        final String mapped = BlueprintMapping.getStyleMapping(normalizeStyleName(stylePack));
        return mapped != null && StructurePacks.hasPack(mapped) ? mapped : null;
    }

    @Nullable
    private static String pathOf(@Nullable final Blueprint blueprint, @NotNull final String stylePack)
    {
        if (blueprint == null || blueprint.getFilePath() == null || blueprint.getFileName() == null)
        {
            return null;
        }
        final String packName = blueprint.getPackName() != null && !blueprint.getPackName().isEmpty() ? blueprint.getPackName() : stylePack;
        final StructurePackMeta meta = StructurePacks.getStructurePack(packName);
        if (meta == null)
        {
            return null;
        }
        final String fileName = blueprint.getFileName().endsWith(BLUEPRINT_EXTENSION) ? blueprint.getFileName() : blueprint.getFileName() + BLUEPRINT_EXTENSION;
        final String subPath = meta.getSubPath(blueprint.getFilePath().resolve(fileName));
        return subPath == null || subPath.isEmpty() ? null : normalizeBlueprintSubPath(subPath);
    }

    @NotNull
    private static String normalizeStyleName(@NotNull final String stylePack)
    {
        return stylePack.toLowerCase(Locale.ROOT).replace(" ", "").trim();
    }

    @NotNull
    private static String stripExtension(@NotNull final String fileName)
    {
        return fileName.endsWith(BLUEPRINT_EXTENSION) ? fileName.substring(0, fileName.length() - BLUEPRINT_EXTENSION.length()) : fileName;
    }
}
