package com.minecolonies.core.client.rts;

import com.minecolonies.core.Network;
import com.minecolonies.core.network.messages.server.RtsTutorialProgressMessage;
import com.minecolonies.core.rts.RtsZoneData;
import com.minecolonies.core.rts.RtsZoneType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The tutorial of tutorial-mode city games: one lesson at a time, each finished by actually doing it.
 * Progress is stored with the world, so a reloaded game continues where it stopped.
 */
public final class RtsTutorial
{
    /**
     * Lessons in order. Never reorder: progress is stored as an index.
     */
    public enum Step
    {
        CAMERA_PAN("camera_pan"),
        CAMERA_ZOOM("camera_zoom"),
        CAMERA_ROTATE("camera_rotate"),
        FIND_TOWN_HALL("find_town_hall"),
        BUILDER_ZONE("builder_zone"),
        RESIDENTIAL_ZONE("residential_zone"),
        OPEN_BUILDING("open_building"),
        SELECT_CITIZEN("select_citizen"),
        CLAIM_GOAL("claim_goal");

        private final String key;

        Step(final String key)
        {
            this.key = key;
        }

        @NotNull
        public Component title()
        {
            return Component.translatable("minecolonies.rts.tutorial." + key);
        }

        @NotNull
        public Component description()
        {
            return Component.translatable("minecolonies.rts.tutorial." + key + ".desc");
        }
    }

    private static final double PAN_DISTANCE    = 10.0D;
    private static final double ZOOM_DISTANCE   = 4.0D;
    private static final float  ROTATE_DEGREES  = 45.0F;

    private static boolean active;
    private static int     stepIndex;

    @Nullable
    private static Vec3  basePivot;
    private static double baseAltitude;
    private static float  baseYaw;

    private static boolean townHallFocused;
    private static boolean buildingOpened;

    private RtsTutorial()
    {
    }

    /**
     * Starts or resumes the tutorial at the stored lesson.
     */
    public static void start(final int storedStep)
    {
        stepIndex = Mth.clamp(storedStep, 0, Step.values().length);
        active = stepIndex < Step.values().length;
        resetLesson();
    }

    public static void reset()
    {
        active = false;
        stepIndex = 0;
        resetLesson();
    }

    public static boolean isActive()
    {
        return active;
    }

    @Nullable
    public static Step currentStep()
    {
        return active && stepIndex < Step.values().length ? Step.values()[stepIndex] : null;
    }

    public static int stepNumber()
    {
        return stepIndex + 1;
    }

    public static int stepCount()
    {
        return Step.values().length;
    }

    public static void onTownHallFocused()
    {
        townHallFocused = true;
    }

    public static void onBuildingOpened()
    {
        buildingOpened = true;
    }

    /**
     * Ends the tutorial early; the guided goals carry on.
     */
    public static void skip()
    {
        if (!active)
        {
            return;
        }
        stepIndex = Step.values().length;
        active = false;
        Network.getNetwork().sendToServer(new RtsTutorialProgressMessage(stepIndex));
    }

    /**
     * Checks the current lesson once per client tick.
     */
    public static void tick(@NotNull final Minecraft mc)
    {
        final Step step = currentStep();
        if (step == null || mc.player == null || !RtsController.isActive())
        {
            return;
        }
        final RtsCamera camera = RtsController.camera();
        if (basePivot == null)
        {
            captureBaseline(camera);
        }
        if (isDone(step, camera))
        {
            advance(mc, step);
        }
    }

    private static boolean isDone(@NotNull final Step step, @NotNull final RtsCamera camera)
    {
        return switch (step)
        {
            case CAMERA_PAN -> basePivot != null && horizontalDistance(camera.pivot(), basePivot) > PAN_DISTANCE;
            case CAMERA_ZOOM -> Math.abs(camera.altitude() - baseAltitude) > ZOOM_DISTANCE;
            case CAMERA_ROTATE -> Math.abs(Mth.wrapDegrees(camera.yaw() - baseYaw)) > ROTATE_DEGREES;
            case FIND_TOWN_HALL -> townHallFocused;
            case BUILDER_ZONE -> hasZone(RtsZoneType.BUILDER);
            case RESIDENTIAL_ZONE -> hasZone(RtsZoneType.RESIDENTIAL);
            case OPEN_BUILDING -> buildingOpened;
            case SELECT_CITIZEN -> !RtsController.selectedCitizens().isEmpty();
            case CLAIM_GOAL -> RtsClientState.snapshot().milestone().index() >= 1;
        };
    }

    private static boolean hasZone(@NotNull final RtsZoneType type)
    {
        for (final RtsZoneData zone : RtsClientState.snapshot().zones())
        {
            if (zone.type() == type)
            {
                return true;
            }
        }
        return false;
    }

    private static void advance(@NotNull final Minecraft mc, @NotNull final Step finished)
    {
        stepIndex++;
        resetLesson();
        Network.getNetwork().sendToServer(new RtsTutorialProgressMessage(stepIndex));
        if (mc.player != null)
        {
            mc.player.playSound(SoundEvents.PLAYER_LEVELUP, 0.4F, 1.6F);
        }
        if (stepIndex >= Step.values().length)
        {
            active = false;
            SystemToast.add(mc.getToasts(), SystemToast.SystemToastIds.TUTORIAL_HINT,
              Component.translatable("minecolonies.rts.tutorial.complete"), Component.translatable("minecolonies.rts.tutorial.complete.desc"));
        }
        else
        {
            SystemToast.add(mc.getToasts(), SystemToast.SystemToastIds.TUTORIAL_HINT,
              Component.translatable("minecolonies.rts.tutorial.step_done", finished.title()), Step.values()[stepIndex].title());
        }
    }

    private static void resetLesson()
    {
        basePivot = null;
        townHallFocused = false;
        buildingOpened = false;
    }

    private static void captureBaseline(@NotNull final RtsCamera camera)
    {
        basePivot = camera.pivot();
        baseAltitude = camera.altitude();
        baseYaw = camera.yaw();
    }

    private static double horizontalDistance(@NotNull final Vec3 a, @NotNull final Vec3 b)
    {
        final double dx = a.x - b.x;
        final double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
