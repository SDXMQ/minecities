package com.minecolonies.core.client.rts;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Quarter-view camera model: a pivot on the ground, an orbit yaw, a pitch and an altitude above the pivot.
 * Every parameter has a target value set by input and a smoothed current value that eases towards it each frame,
 * which gives the camera its weight without adding input lag.
 * <p>
 * Pure state and math only: no Minecraft client access, so it can be unit tested.
 */
public final class RtsCamera
{
    public static final double MIN_ALTITUDE = 8.0D;
    public static final double MAX_ALTITUDE = 96.0D;
    public static final float  MIN_PITCH    = 35.0F;
    public static final float  MAX_PITCH    = 75.0F;

    public static final double DEFAULT_ALTITUDE = 28.0D;
    public static final float  DEFAULT_PITCH    = 52.5F;

    /**
     * Pan speed in blocks per second at the default altitude; scales linearly with altitude.
     */
    public static final double PAN_SPEED = 22.0D;

    /**
     * Rotation speed of the keyboard rotate keys, in degrees per second.
     */
    public static final float ROTATE_SPEED = 110.0F;

    /**
     * Fraction of the altitude added or removed per scroll notch.
     */
    public static final double ZOOM_STEP = 0.14D;

    /**
     * Exponential smoothing sharpness; higher is snappier.
     */
    private static final double SMOOTHING = 14.0D;

    private double targetPivotX;
    private double targetPivotZ;
    private double targetGroundY;
    private double targetAltitude = DEFAULT_ALTITUDE;
    private float  targetYaw;
    private float  targetPitch    = DEFAULT_PITCH;

    private double pivotX;
    private double pivotZ;
    private double groundY;
    private double altitude = DEFAULT_ALTITUDE;
    private float  yaw;
    private float  pitch    = DEFAULT_PITCH;

    /**
     * Places the camera instantly, without easing.
     */
    public void snapTo(final double x, final double groundLevel, final double z, final float yawDegrees)
    {
        targetPivotX = pivotX = x;
        targetPivotZ = pivotZ = z;
        targetGroundY = groundY = groundLevel;
        targetYaw = yaw = Mth.wrapDegrees(yawDegrees);
        targetAltitude = altitude = clampAltitude(targetAltitude);
        targetPitch = pitch = clampPitch(targetPitch);
    }

    /**
     * Moves the pivot target smoothly to a new focus point, e.g. "jump to town hall".
     */
    public void focusOn(final double x, final double z)
    {
        targetPivotX = x;
        targetPivotZ = z;
    }

    /**
     * Pans relative to the current view direction.
     *
     * @param forward     +1 forward, -1 backward.
     * @param strafe      +1 left, -1 right.
     * @param seconds     frame time.
     * @param speedFactor extra multiplier (e.g. for a "fast pan" modifier).
     */
    public void pan(final double forward, final double strafe, final double seconds, final double speedFactor)
    {
        final Vec3 delta = panDelta(targetYaw, targetAltitude, forward, strafe, seconds * speedFactor);
        targetPivotX += delta.x;
        targetPivotZ += delta.z;
    }

    public void rotate(final float degrees)
    {
        targetYaw += degrees;
    }

    public void tilt(final float degrees)
    {
        targetPitch = clampPitch(targetPitch + degrees);
    }

    /**
     * Zooms by scroll notches; positive zooms in.
     */
    public void zoom(final double notches)
    {
        targetAltitude = clampAltitude(targetAltitude * Math.pow(1.0D - ZOOM_STEP, notches));
    }

    public void setTargetGroundY(final double y)
    {
        targetGroundY = y;
    }

    /**
     * Keeps the pivot target within {@code radius} blocks of a center, e.g. the player's loaded chunks.
     */
    public void constrainPivot(final double centerX, final double centerZ, final double radius)
    {
        final double dx = targetPivotX - centerX;
        final double dz = targetPivotZ - centerZ;
        final double distSq = dx * dx + dz * dz;
        if (distSq > radius * radius)
        {
            final double scale = radius / Math.sqrt(distSq);
            targetPivotX = centerX + dx * scale;
            targetPivotZ = centerZ + dz * scale;
        }
    }

    /**
     * Eases current values towards targets.
     *
     * @param seconds time since the last update; large gaps snap.
     */
    public void update(final double seconds)
    {
        final double t = 1.0D - Math.exp(-SMOOTHING * Math.max(0.0D, seconds));
        pivotX += (targetPivotX - pivotX) * t;
        pivotZ += (targetPivotZ - pivotZ) * t;
        groundY += (targetGroundY - groundY) * t * 0.5D;
        altitude += (targetAltitude - altitude) * t;
        pitch += (targetPitch - pitch) * (float) t;
        yaw += Mth.wrapDegrees(targetYaw - yaw) * (float) t;
        yaw = Mth.wrapDegrees(yaw);
        targetYaw = yaw + Mth.wrapDegrees(targetYaw - yaw);
    }

    @NotNull
    public Vec3 position()
    {
        return orbitPosition(new Vec3(pivotX, groundY, pivotZ), yaw, pitch, altitude);
    }

    @NotNull
    public Vec3 pivot()
    {
        return new Vec3(pivotX, groundY, pivotZ);
    }

    public double targetPivotX()
    {
        return targetPivotX;
    }

    public double targetPivotZ()
    {
        return targetPivotZ;
    }

    public double altitude()
    {
        return altitude;
    }

    public float yaw()
    {
        return yaw;
    }

    public float pitch()
    {
        return pitch;
    }

    public static double clampAltitude(final double value)
    {
        return Mth.clamp(value, MIN_ALTITUDE, MAX_ALTITUDE);
    }

    public static float clampPitch(final float value)
    {
        return Mth.clamp(value, MIN_PITCH, MAX_PITCH);
    }

    /**
     * Camera position that looks at {@code focus} from {@code altitude} blocks above it, with the given yaw and pitch.
     */
    @NotNull
    public static Vec3 orbitPosition(@NotNull final Vec3 focus, final float yawDegrees, final float pitchDegrees, final double altitude)
    {
        final double alt = clampAltitude(altitude);
        final double pitchRad = clampPitch(pitchDegrees) * Mth.DEG_TO_RAD;
        final double yawRad = yawDegrees * Mth.DEG_TO_RAD;
        final double horizontal = alt / Math.max(0.1D, Math.tan(pitchRad));
        return new Vec3(focus.x + horizontal * Math.sin(yawRad), focus.y + alt, focus.z - horizontal * Math.cos(yawRad));
    }

    /**
     * World-space pan offset for the given view yaw. Forward follows the view direction projected on the ground.
     */
    @NotNull
    public static Vec3 panDelta(final float yawDegrees, final double altitude, final double forward, final double strafe, final double seconds)
    {
        final double yawRad = yawDegrees * Mth.DEG_TO_RAD;
        final double forwardX = -Math.sin(yawRad);
        final double forwardZ = Math.cos(yawRad);
        final double leftX = Math.cos(yawRad);
        final double leftZ = Math.sin(yawRad);
        final double distance = PAN_SPEED * (clampAltitude(altitude) / DEFAULT_ALTITUDE) * seconds;
        return new Vec3((forwardX * forward + leftX * strafe) * distance, 0.0D, (forwardZ * forward + leftZ * strafe) * distance);
    }
}
