package com.minecolonies.api.configuration;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * How dragging a zone in RTS mode turns into a MineColonies building.
 * <ul>
 *     <li>{@link #MODE_A_AUTO_PLACE}: places the zone's level-0 hut automatically and queues its construction.</li>
 *     <li>{@link #MODE_B_BLUEPRINT_PREVIEW}: opens the Structurize build tool at the zone so the player picks style and rotation.</li>
 * </ul>
 */
public enum RtsZonePlacementMode
{
    MODE_A_AUTO_PLACE,
    MODE_B_BLUEPRINT_PREVIEW;

    @NotNull
    public Component displayName()
    {
        return Component.translatable("minecolonies.rts.placement_mode." + name().toLowerCase(Locale.ROOT));
    }

    @NotNull
    public Component shortName()
    {
        return Component.translatable("minecolonies.rts.placement_mode." + name().toLowerCase(Locale.ROOT) + ".short");
    }

    public RtsZonePlacementMode next()
    {
        final RtsZonePlacementMode[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
