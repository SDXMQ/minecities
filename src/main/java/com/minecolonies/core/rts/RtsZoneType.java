package com.minecolonies.core.rts;

import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.jobs.ModJobs;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Zone categories a player can paint in RTS mode. Each zone maps to the MineColonies hut that services it
 * and to the job a citizen gets when ordered to work inside the zone.
 */
public enum RtsZoneType implements StringRepresentable
{
    RESIDENTIAL(0, "residential", 0x33D940, "residence", null, () -> ModBlocks.blockHutHome),
    LOGGING(1, "logging", 0x94612E, "lumberjack", ModJobs.LUMBERJACK_ID, () -> ModBlocks.blockHutLumberjack),
    MINING(2, "mining", 0x8C949E, "miner", ModJobs.MINER_ID, () -> ModBlocks.blockHutMiner),
    FARMING(3, "farming", 0xF2D12E, "farmer", ModJobs.FARMER_ID, () -> ModBlocks.blockHutFarmer),
    STORAGE(4, "storage", 0x3885F2, "warehouse", ModJobs.DELIVERY_ID, () -> ModBlocks.blockHutWareHouse),
    DEFENSE(5, "defense", 0xEB3838, "guardtower", ModJobs.KNIGHT_ID, () -> ModBlocks.blockHutGuardTower),
    BUILDER(6, "builder", 0xF28C26, "builder", ModJobs.BUILDER_ID, () -> ModBlocks.blockHutBuilder);

    private final int                             id;
    private final String                          serializedName;
    private final int                             rgb;
    private final String                          schematicName;
    @Nullable
    private final ResourceLocation                defaultJobId;
    private final Supplier<AbstractBlockHut<?>>   hutBlock;

    RtsZoneType(
      final int id,
      final String serializedName,
      final int rgb,
      final String schematicName,
      @Nullable final ResourceLocation defaultJobId,
      final Supplier<AbstractBlockHut<?>> hutBlock)
    {
        this.id = id;
        this.serializedName = serializedName;
        this.rgb = rgb;
        this.schematicName = schematicName;
        this.defaultJobId = defaultJobId;
        this.hutBlock = hutBlock;
    }

    /**
     * Stable numeric id used for NBT and network serialization. Never reorder.
     */
    public int id()
    {
        return id;
    }

    public String translationKey()
    {
        return "minecolonies.rts.zone." + serializedName;
    }

    public String shortTranslationKey()
    {
        return translationKey() + ".short";
    }

    @NotNull
    public Component displayName()
    {
        return Component.translatable(translationKey());
    }

    @NotNull
    public Component shortName()
    {
        return Component.translatable(shortTranslationKey());
    }

    public int rgb()
    {
        return rgb;
    }

    public float red()
    {
        return ((rgb >> 16) & 0xFF) / 255.0F;
    }

    public float green()
    {
        return ((rgb >> 8) & 0xFF) / 255.0F;
    }

    public float blue()
    {
        return (rgb & 0xFF) / 255.0F;
    }

    public int argbColor(final int alpha)
    {
        return (Mth.clamp(alpha, 0, 255) << 24) | rgb;
    }

    /**
     * Base schematic name (without level suffix) of the hut that services this zone.
     */
    public String schematicName()
    {
        return schematicName;
    }

    @Nullable
    public ResourceLocation defaultJobId()
    {
        return defaultJobId;
    }

    @Nullable
    public AbstractBlockHut<?> hutBlock()
    {
        return hutBlock.get();
    }

    public RtsZoneType next()
    {
        final RtsZoneType[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public static RtsZoneType byId(final int id)
    {
        for (final RtsZoneType type : values())
        {
            if (type.id == id)
            {
                return type;
            }
        }
        return RESIDENTIAL;
    }

    @NotNull
    @Override
    public String getSerializedName()
    {
        return serializedName;
    }
}
