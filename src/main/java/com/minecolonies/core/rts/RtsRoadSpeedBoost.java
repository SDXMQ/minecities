package com.minecolonies.core.rts;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.items.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Rewards road building: citizens walking on MineColonies path blocks ({@code #minecolonies:pathblocks}) move faster.
 */
public final class RtsRoadSpeedBoost
{
    public static final String MODIFIER_NAME = "minecolonies_rts_road_speed";
    public static final double BOOST_AMOUNT  = 0.30D;
    public static final UUID   MODIFIER_UUID = UUID.fromString("d8499b04-0e66-4726-ab29-64469d734e0d");

    public static final AttributeModifier MODIFIER = new AttributeModifier(MODIFIER_UUID, MODIFIER_NAME, BOOST_AMOUNT, AttributeModifier.Operation.MULTIPLY_TOTAL);

    private RtsRoadSpeedBoost()
    {
    }

    /**
     * Applies or removes the boost for every loaded citizen of the colony.
     *
     * @param enabled whether the feature is enabled in the server config.
     */
    public static void update(@NotNull final Level level, @NotNull final IColony colony, final boolean enabled)
    {
        for (final ICitizenData citizenData : colony.getCitizenManager().getCitizens())
        {
            citizenData.getEntity().ifPresent(citizen -> apply(citizen, enabled && isOnRoad(level, citizen.blockPosition())));
        }
    }

    public static boolean isOnRoad(@NotNull final Level level, @NotNull final BlockPos feetPos)
    {
        return isRoadBlock(level.getBlockState(feetPos)) || isRoadBlock(level.getBlockState(feetPos.below()));
    }

    public static boolean isRoadBlock(@NotNull final BlockState state)
    {
        return state.is(ModTags.pathingBlocks);
    }

    /**
     * Adds or removes the transient modifier only when its state changes, so no attribute sync is sent every tick.
     */
    private static void apply(@NotNull final AbstractEntityCitizen citizen, final boolean boosted)
    {
        final AttributeInstance speed = citizen.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null)
        {
            return;
        }

        final boolean hasBoost = speed.getModifier(MODIFIER_UUID) != null;
        if (boosted && !hasBoost)
        {
            speed.addTransientModifier(MODIFIER);
        }
        else if (!boosted && hasBoost)
        {
            speed.removeModifier(MODIFIER_UUID);
        }
    }
}
