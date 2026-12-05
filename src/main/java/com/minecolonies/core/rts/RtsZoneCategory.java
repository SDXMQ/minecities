package com.minecolonies.core.rts;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Toolbar tabs of the building catalog. Each zone type belongs to exactly one category.
 */
public enum RtsZoneCategory
{
    HOUSING("housing", 0x33D940),
    RESOURCES("resources", 0x94612E),
    FOOD("food", 0xF2D12E),
    INDUSTRY("industry", 0xB07AE0),
    SERVICES("services", 0x4FD1C5),
    MILITARY("military", 0xEB3838),
    INFRASTRUCTURE("infrastructure", 0xF28C26);

    private final String name;
    private final int    rgb;

    RtsZoneCategory(final String name, final int rgb)
    {
        this.name = name;
        this.rgb = rgb;
    }

    public int rgb()
    {
        return rgb;
    }

    public String translationKey()
    {
        return "minecolonies.rts.category." + name;
    }

    @NotNull
    public Component displayName()
    {
        return Component.translatable(translationKey());
    }

    /**
     * Zone types of this category, in catalog order.
     */
    @NotNull
    public List<RtsZoneType> types()
    {
        final List<RtsZoneType> result = new ArrayList<>();
        for (final RtsZoneType type : RtsZoneType.values())
        {
            if (type.category() == this)
            {
                result.add(type);
            }
        }
        return result;
    }
}
