package com.minecolonies.core.client.rts;

import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Turns the mouse cursor into a world ray from the RTS camera and resolves what it points at: terrain blocks,
 * colony buildings and citizens.
 */
public final class RtsMousePicker
{
    /**
     * Extra hit-box margin for citizens, so small, moving targets are easy to click from high above.
     */
    private static final float CITIZEN_PICK_MARGIN = 0.45F;

    /**
     * Max squared distance between a clicked block and a hut block for the click to count as the hut.
     */
    private static final double HUT_CLICK_RADIUS_SQR = 4.0D;

    public record Ray(@NotNull Vec3 origin, @NotNull Vec3 direction)
    {
        @NotNull
        public Vec3 at(final double distance)
        {
            return origin.add(direction.scale(distance));
        }
    }

    private RtsMousePicker()
    {
    }

    /**
     * Unprojects a window position into a normalized world ray. Pure math, so it can be unit-tested.
     */
    @NotNull
    public static Ray unproject(
      final double mouseX,
      final double mouseY,
      final double screenWidth,
      final double screenHeight,
      @NotNull final Vec3 cameraPos,
      @NotNull final Matrix4f viewMatrix,
      @NotNull final Matrix4f projMatrix)
    {
        final float ndcX = (float) (2.0D * mouseX / Math.max(1.0D, screenWidth) - 1.0D);
        final float ndcY = (float) (1.0D - 2.0D * mouseY / Math.max(1.0D, screenHeight));

        final Vector4f eye = new Matrix4f(projMatrix).invert().transform(new Vector4f(ndcX, ndcY, -1.0F, 1.0F));
        eye.z = -1.0F;
        eye.w = 0.0F;
        final Vector4f world = new Matrix4f(viewMatrix).invert().transform(eye);

        final Vec3 direction = new Vec3(world.x(), world.y(), world.z());
        return new Ray(cameraPos, direction.lengthSqr() < 1.0E-8D ? new Vec3(0.0D, -1.0D, 0.0D) : direction.normalize());
    }

    /**
     * The ray under the cursor, as seen from the RTS camera.
     */
    @NotNull
    public static Ray cursorRay(@NotNull final Minecraft mc)
    {
        final RtsCamera camera = RtsController.camera();
        final Matrix4f view = new Matrix4f()
                                .rotation(Axis.XP.rotationDegrees(camera.pitch()))
                                .rotate(Axis.YP.rotationDegrees(camera.yaw() + 180.0F));
        final Matrix4f projection = mc.gameRenderer.getProjectionMatrix(mc.options.fov().get().doubleValue());
        return unproject(
          mc.mouseHandler.xpos(),
          mc.mouseHandler.ypos(),
          mc.getWindow().getScreenWidth(),
          mc.getWindow().getScreenHeight(),
          camera.position(),
          view,
          projection);
    }

    @Nullable
    public static BlockHitResult pickBlock(@NotNull final Minecraft mc, final double maxDistance)
    {
        if (mc.level == null || mc.player == null)
        {
            return null;
        }
        final Ray ray = cursorRay(mc);
        return mc.level.clip(new ClipContext(ray.origin(), ray.at(maxDistance), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
    }

    /**
     * The citizen under the cursor, if it is not hidden behind terrain.
     */
    @Nullable
    public static EntityHitResult pickEntity(@NotNull final Minecraft mc, final double maxDistance)
    {
        if (mc.level == null || mc.player == null)
        {
            return null;
        }
        final Ray ray = cursorRay(mc);
        final BlockHitResult blockHit = mc.level.clip(new ClipContext(ray.origin(), ray.at(maxDistance), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        final double reach = blockHit.getType() == HitResult.Type.MISS ? maxDistance : blockHit.getLocation().distanceTo(ray.origin()) + 0.5D;
        final Vec3 end = ray.at(reach);

        return ProjectileUtil.getEntityHitResult(
          mc.level,
          mc.player,
          ray.origin(),
          end,
          new AABB(ray.origin(), end).inflate(1.0D),
          entity -> entity instanceof AbstractEntityCitizen && entity.isAlive() && !entity.isSpectator(),
          CITIZEN_PICK_MARGIN);
    }

    /**
     * The building whose hut block is at, or whose footprint encloses, the given position.
     */
    @Nullable
    public static IBuildingView pickBuildingView(@NotNull final Minecraft mc, @Nullable final BlockPos hitPos)
    {
        if (mc.level == null || hitPos == null)
        {
            return null;
        }

        final IBuildingView direct = IColonyManager.getInstance().getBuildingView(mc.level.dimension(), hitPos);
        if (direct != null)
        {
            return direct;
        }

        final IColonyView colony = IColonyManager.getInstance().getClosestColonyView(mc.level, hitPos);
        if (colony == null)
        {
            return null;
        }

        IBuildingView best = null;
        double bestDistance = Double.MAX_VALUE;
        for (final IBuildingView view : colony.getClientBuildingManager().getBuildings().values())
        {
            final BlockPos hut = view.getPosition();
            final double distance = hut.distSqr(hitPos);
            if (distance < bestDistance && (distance <= HUT_CLICK_RADIUS_SQR || footprintContains(mc, hut, hitPos)))
            {
                bestDistance = distance;
                best = view;
            }
        }
        return best;
    }

    private static boolean footprintContains(@NotNull final Minecraft mc, @NotNull final BlockPos hut, @NotNull final BlockPos pos)
    {
        final AABB footprint = footprintOf(mc, hut);
        return footprint != null && footprint.contains(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
    }

    /**
     * The world-space box a building occupies, or just its hut block if the blueprint size is unknown.
     */
    @NotNull
    public static AABB buildingFootprint(@NotNull final Minecraft mc, @NotNull final BlockPos hut)
    {
        final AABB footprint = footprintOf(mc, hut);
        return footprint != null ? footprint : new AABB(hut);
    }

    @Nullable
    private static AABB footprintOf(@NotNull final Minecraft mc, @NotNull final BlockPos hut)
    {
        if (mc.level == null || !(mc.level.getBlockEntity(hut) instanceof AbstractTileEntityColonyBuilding building))
        {
            return null;
        }
        final Tuple<BlockPos, BlockPos> corners = building.getInWorldCorners();
        if (corners == null || corners.getA() == null || corners.getB() == null || corners.getA().equals(corners.getB()))
        {
            return null;
        }
        final BlockPos a = corners.getA();
        final BlockPos b = corners.getB();
        return new AABB(
          Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
          Math.max(a.getX(), b.getX()) + 1.0D, Math.max(a.getY(), b.getY()) + 1.0D, Math.max(a.getZ(), b.getZ()) + 1.0D);
    }

    /**
     * Whether the block at the position is a hut block, e.g. a town hall that was placed but not yet founded.
     */
    public static boolean isHutBlock(@NotNull final Minecraft mc, @Nullable final BlockPos pos)
    {
        return mc.level != null && pos != null && mc.level.getBlockState(pos).getBlock() instanceof AbstractBlockHut<?>;
    }
}
