package com.minecolonies.core.rts;

import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import org.jetbrains.annotations.NotNull;

/**
 * Difficulty of a city game: monsters, raids and how many materials the city starts with and earns from goals.
 */
public enum RtsGameDifficulty
{
    EASY(0, "easy", Difficulty.PEACEFUL, false, 2.0D),
    NORMAL(1, "normal", Difficulty.EASY, true, 1.0D),
    HARD(2, "hard", Difficulty.HARD, true, 0.5D);

    private final int        id;
    private final String     key;
    private final Difficulty worldDifficulty;
    private final boolean    raids;
    private final double     resourceMultiplier;

    RtsGameDifficulty(final int id, final String key, final Difficulty worldDifficulty, final boolean raids, final double resourceMultiplier)
    {
        this.id = id;
        this.key = key;
        this.worldDifficulty = worldDifficulty;
        this.raids = raids;
        this.resourceMultiplier = resourceMultiplier;
    }

    /**
     * Stable id for NBT and network. Never reorder.
     */
    public int id()
    {
        return id;
    }

    /**
     * Vanilla difficulty of the world: controls hostile mobs.
     */
    @NotNull
    public Difficulty worldDifficulty()
    {
        return worldDifficulty;
    }

    /**
     * Whether raiders can attack the city.
     */
    public boolean raids()
    {
        return raids;
    }

    /**
     * Scales starting materials and goal rewards.
     */
    public double resourceMultiplier()
    {
        return resourceMultiplier;
    }

    /**
     * Scales an item count by {@link #resourceMultiplier()}, never below one.
     */
    public int scale(final int count)
    {
        return Math.max(1, (int) Math.round(count * resourceMultiplier));
    }

    @NotNull
    public Component displayName()
    {
        return Component.translatable("minecolonies.rts.game.difficulty." + key);
    }

    @NotNull
    public Component description()
    {
        return Component.translatable("minecolonies.rts.game.difficulty." + key + ".desc");
    }

    @NotNull
    public static RtsGameDifficulty byId(final int id)
    {
        for (final RtsGameDifficulty difficulty : values())
        {
            if (difficulty.id == id)
            {
                return difficulty;
            }
        }
        return NORMAL;
    }
}
