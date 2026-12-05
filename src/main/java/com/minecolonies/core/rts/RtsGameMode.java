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
    TUTORIAL(0, "tutorial", GameType.SURVIVAL, true, false),
    /**
     * The guided goal campaign with a hint for every goal.
     */
    GUIDED(1, "guided", GameType.SURVIVAL, true, false),
    /**
     * Survival without guidance: no goals, hints or lessons.
     */
    FREE(2, "free", GameType.SURVIVAL, false, false),
    /**
     * Creative with cheats: buildings go up at once, no research locks, no raids.
     */
    SANDBOX(3, "sandbox", GameType.CREATIVE, false, true);

    private final int      id;
    private final String   key;
    private final GameType gameType;
    private final boolean  goals;
    private final boolean  sandbox;

    RtsGameMode(final int id, final String key, final GameType gameType, final boolean goals, final boolean sandbox)
    {
        this.id = id;
        this.key = key;
        this.gameType = gameType;
        this.goals = goals;
        this.sandbox = sandbox;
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

    /**
     * Whether the sandbox cheats apply.
     */
    public boolean isSandbox()
    {
        return sandbox;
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
