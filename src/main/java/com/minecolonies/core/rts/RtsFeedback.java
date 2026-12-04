package com.minecolonies.core.rts;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.NotNull;

/**
 * Consistent action-bar text and sound cues for RTS commands, so every action gives immediate, readable feedback.
 */
public final class RtsFeedback
{
    private RtsFeedback()
    {
    }

    public static void success(@NotNull final ServerPlayer player, @NotNull final Component message)
    {
        send(player, message.copy().withStyle(ChatFormatting.GREEN), SoundEvents.NOTE_BLOCK_PLING.value(), 1.6F);
    }

    public static void info(@NotNull final ServerPlayer player, @NotNull final Component message)
    {
        send(player, message.copy().withStyle(ChatFormatting.AQUA), SoundEvents.UI_BUTTON_CLICK.value(), 1.2F);
    }

    public static void warning(@NotNull final ServerPlayer player, @NotNull final Component message)
    {
        send(player, message.copy().withStyle(ChatFormatting.GOLD), SoundEvents.NOTE_BLOCK_BASS.value(), 1.0F);
    }

    public static void error(@NotNull final ServerPlayer player, @NotNull final Component message)
    {
        send(player, message.copy().withStyle(ChatFormatting.RED), SoundEvents.VILLAGER_NO, 1.0F);
    }

    private static void send(@NotNull final ServerPlayer player, @NotNull final Component message, @NotNull final SoundEvent sound, final float pitch)
    {
        player.displayClientMessage(message, true);
        player.playNotifySound(sound, SoundSource.MASTER, 0.45F, pitch);
    }
}
