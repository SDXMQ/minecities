package com.minecolonies.core.rts;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import org.jetbrains.annotations.NotNull;

/**
 * How a city game is played. Chosen once when the city is created and stored with the world.
 */
public enum RtsGameMode
{
    /**
     * Step-by-step lessons on the controls first, then the guided goals.
     */
    TUTORIAL(0, "tutorial", GameType.SURVIVAL, true),
    /**
     * The guided goal campaign with a hint for every goal.
     */
    GUIDED(1, "guided", GameType.SURVIVAL, true),
    /**
     * Sandbox: no goals, unlimited materials.
     */
    FREE(2, "free", GameType.CREATIVE, false);

    private final int      id;
    private final String   key;
    private final GameType gameType;
    private final boolean  goals;

    RtsGameMode(final int id, final String key, final GameType gameType, final boolean goals)
    {
        this.id = id;
        this.key = key;
        this.gameType = gameType;
        this.goals = goals;
    }

    /**
     * Stable id for NBT and network. Never reorder.
     */
    public int id()
    {
        return id;
    }

    /**
     * Vanilla game type of the (hidden) player avatar.
     */
    @NotNull
    public GameType gameType()
    {
        return gameType;
    }

    /**
     * Whether the goal campaign is shown and rewarded.
     */
    public boolean hasGoals()
    {
        return goals;
    }

    @NotNull
    public Component displayName()
    {
        return Component.translatable("minecolonies.rts.game.mode." + key);
    }

    @NotNull
    public Component description()
    {
        return Component.translatable("minecolonies.rts.game.mode." + key + ".desc");
    }

    @NotNull
    public static RtsGameMode byId(final int id)
    {
        for (final RtsGameMode mode : values())
        {
            if (mode.id == id)
            {
                return mode;
            }
        }
        return GUIDED;
    }
}
