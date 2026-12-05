package com.minecolonies.core.client.rts;

import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.MineColonies;
import com.minecolonies.core.rts.RtsZoneBounds;
import com.minecolonies.core.rts.RtsZoneData;
import com.minecolonies.core.rts.RtsZoneType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * Draws the RTS overlay into the world: terrain-hugging zone tiles with labels, the drag preview, hover and selection
 * boxes and order markers.
 * <p>
 * Surface heights and the resulting meshes are cached and rebuilt once a second, so a frame only replays vertices
 * instead of querying thousands of heightmap columns.
 */
public final class RtsWorldRenderer
{
    private static final float ZONE_FILL_ALPHA         = 0.16F;
    private static final float ZONE_FILL_ALPHA_HOVERED = 0.30F;
    private static final float DRAG_FILL_ALPHA         = 0.32F;
    private static final float SURFACE_OFFSET          = 0.02F;

    /**
     * Zones farther than this from the camera are skipped entirely.
     */
    private static final double MAX_ZONE_RENDER_DISTANCE = 288.0D;

    /**
     * How often, in render ticks, the column height cache is rebuilt.
     */
    private static final int HEIGHT_CACHE_LIFETIME_TICKS = 20;

    /**
     * How long an order marker stays visible.
     */
    private static final long ORDER_MARKER_MS = 1_500L;

    private static final int NO_HEIGHT = Integer.MIN_VALUE;

    private static final Long2IntOpenHashMap COLUMN_HEIGHTS = new Long2IntOpenHashMap();
    private static final Map<BoxKey, SurfaceMesh> MESHES = new HashMap<>();
    private static int heightCacheTick = Integer.MIN_VALUE;

    @Nullable
    private static BlockPos orderTarget;
    private static long     orderTargetTime;

    private RtsWorldRenderer()
    {
    }

    /**
     * Shows a short-lived marker where citizens were ordered to go.
     */
    public static void markOrderTarget(@NotNull final BlockPos target)
    {
        orderTarget = target.immutable();
        orderTargetTime = System.currentTimeMillis();
    }

    public static void onRenderStage(@NotNull final RenderLevelStageEvent event)
    {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || !RtsController.isActive())
        {
            return;
        }
        final Minecraft mc = Minecraft.getInstance();
        final ClientLevel level = mc.level;
        if (level == null)
        {
            return;
        }

        if (event.getRenderTick() - heightCacheTick > HEIGHT_CACHE_LIFETIME_TICKS || event.getRenderTick() < heightCacheTick)
        {
            COLUMN_HEIGHTS.clear();
            MESHES.clear();
            heightCacheTick = event.getRenderTick();
        }

        final Camera camera = event.getCamera();
        final Vec3 cam = camera.getPosition();
        final PoseStack pose = event.getPoseStack();
        final MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);

        final RtsZoneData hoveredZone = RtsClientState.zoneAt(RtsController.hoveredBlock());
        final BoundingBox drag = RtsController.dragBox();

        final VertexConsumer fill = buffers.getBuffer(OverlayRenderTypes.ZONE_FILL);
        for (final RtsZoneData zone : RtsClientState.snapshot().zones())
        {
            if (isVisible(zone.bounds(), cam, event.getFrustum()))
            {
                final float[] color = zoneColor(zone.type(), zone == hoveredZone);
                drawSurfaceFill(level, pose, fill, zone.bounds(), color[0], color[1], color[2], zone == hoveredZone ? ZONE_FILL_ALPHA_HOVERED : ZONE_FILL_ALPHA);
            }
        }
        if (drag != null)
        {
            final float[] color = dragColor();
            drawSurfaceFill(level, pose, fill, drag, color[0], color[1], color[2], DRAG_FILL_ALPHA);
        }
        buffers.endBatch(OverlayRenderTypes.ZONE_FILL);

        final VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (final RtsZoneData zone : RtsClientState.snapshot().zones())
        {
            if (isVisible(zone.bounds(), cam, event.getFrustum()))
            {
                final float[] color = zoneColor(zone.type(), zone == hoveredZone);
                drawSurfaceOutline(level, pose, lines, zone.bounds(), color[0], color[1], color[2], zone == hoveredZone ? 1.0F : 0.75F);
            }
        }
        if (drag != null)
        {
            final float[] color = dragColor();
            drawSurfaceOutline(level, pose, lines, drag, color[0], color[1], color[2], 1.0F);
        }
        drawHover(mc, pose, lines);
        drawCitizens(mc, pose, lines, event.getPartialTick());
        drawOrderMarker(pose, lines);
        buffers.endBatch(RenderType.lines());

        if (MineColonies.getConfig().getClient().rtsShowZoneLabels.get())
        {
            drawZoneLabels(mc, level, pose, buffers, camera, event.getFrustum());
        }

        pose.popPose();
    }

    // ------------------------------------------------------------------ colors

    @NotNull
    private static float[] zoneColor(@NotNull final RtsZoneType type, final boolean hovered)
    {
        if (hovered && RtsController.tools().deleteMode())
        {
            return new float[] {1.0F, 0.25F, 0.25F};
        }
        return new float[] {type.red(), type.green(), type.blue()};
    }

    @NotNull
    private static float[] dragColor()
    {
        if (RtsController.isBoxSelecting())
        {
            return new float[] {0.35F, 0.95F, 1.0F};
        }
        if (RtsController.tools().deleteMode() || !RtsController.dragVerdict().isValid())
        {
            return new float[] {1.0F, 0.2F, 0.2F};
        }
        final RtsZoneType type = RtsController.tools().zoneType();
        return new float[] {type.red(), type.green(), type.blue()};
    }

    // ------------------------------------------------------------------ surface geometry

    private static boolean isVisible(@NotNull final BoundingBox box, @NotNull final Vec3 cam, @NotNull final Frustum frustum)
    {
        final double dx = (box.minX() + box.maxX()) * 0.5D - cam.x;
        final double dz = (box.minZ() + box.maxZ()) * 0.5D - cam.z;
        if (dx * dx + dz * dz > MAX_ZONE_RENDER_DISTANCE * MAX_ZONE_RENDER_DISTANCE)
        {
            return false;
        }
        return frustum.isVisible(new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1.0D, box.maxY() + 1.0D, box.maxZ() + 1.0D));
    }

    /**
     * Top face height of the column, cached. Unloaded columns fall back to the level the zone was drawn at.
     */
    private static int surfaceY(@NotNull final ClientLevel level, final int x, final int z, final int fallback)
    {
        final long key = ChunkPos.asLong(x, z);
        int height = COLUMN_HEIGHTS.getOrDefault(key, NO_HEIGHT);
        if (height == NO_HEIGHT)
        {
            height = level.hasChunk(x >> 4, z >> 4) ? groundHeight(level, x, z) : fallback;
            COLUMN_HEIGHTS.put(key, height);
        }
        return height;
    }

    /**
     * Height above the top ground block of the column, ignoring leaves: the client-side equivalent of
     * {@link Heightmap.Types#MOTION_BLOCKING_NO_LEAVES}, which the client does not track (it always answers the world
     * bottom there).
     */
    public static int groundHeight(@NotNull final Level level, final int x, final int z)
    {
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        while (pos.getY() >= level.getMinBuildHeight())
        {
            final BlockState state = level.getBlockState(pos);
            if (!state.is(BlockTags.LEAVES) && (state.blocksMotion() || !state.getFluidState().isEmpty()))
            {
                break;
            }
            pos.move(0, -1, 0);
        }
        return pos.getY() + 1;
    }

    private static int fallbackY(@NotNull final BoundingBox box)
    {
        return box.minY() + RtsZoneBounds.DEPTH_BELOW + 1;
    }

    /**
     * Pre-computed geometry of a box laid over the terrain: fill quads (4 corners of x, y, z each) and outline segments
     * (2 ends of x, y, z each). Rebuilt together with the height cache, so a frame only replays vertices.
     */
    private record SurfaceMesh(float[] quads, float[] segments)
    {
    }

    /**
     * Value key of a box; {@link BoundingBox} itself is mutable.
     */
    private record BoxKey(int minX, int minY, int minZ, int maxX, int maxY, int maxZ)
    {
        static BoxKey of(@NotNull final BoundingBox box)
        {
            return new BoxKey(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
        }
    }

    @NotNull
    private static SurfaceMesh meshOf(@NotNull final ClientLevel level, @NotNull final BoundingBox box)
    {
        return MESHES.computeIfAbsent(BoxKey.of(box), key -> buildMesh(level, box));
    }

    @NotNull
    private static SurfaceMesh buildMesh(@NotNull final ClientLevel level, @NotNull final BoundingBox box)
    {
        final FloatArrayList quads = new FloatArrayList();
        final FloatArrayList segments = new FloatArrayList();
        final int fallback = fallbackY(box);

        // Fill: runs of equal height along Z become one quad.
        for (int x = box.minX(); x <= box.maxX(); x++)
        {
            int runStart = box.minZ();
            int runHeight = surfaceY(level, x, runStart, fallback);
            for (int z = box.minZ() + 1; z <= box.maxZ() + 1; z++)
            {
                final int height = z <= box.maxZ() ? surfaceY(level, x, z, fallback) : NO_HEIGHT;
                if (height != runHeight)
                {
                    final float y = runHeight + SURFACE_OFFSET;
                    quads.addElements(quads.size(), new float[] {x, y, runStart, x, y, z, x + 1.0F, y, z, x + 1.0F, y, runStart});
                    runStart = z;
                    runHeight = height;
                }
            }
        }

        // Outline: north and south edges run along X, west and east edges along Z.
        traceEdge(segments, box.minX(), box.maxX(), x -> surfaceY(level, x, box.minZ(), fallback), true, box.minZ());
        traceEdge(segments, box.minX(), box.maxX(), x -> surfaceY(level, x, box.maxZ(), fallback), true, box.maxZ() + 1);
        traceEdge(segments, box.minZ(), box.maxZ(), z -> surfaceY(level, box.minX(), z, fallback), false, box.minX());
        traceEdge(segments, box.minZ(), box.maxZ(), z -> surfaceY(level, box.maxX(), z, fallback), false, box.maxX() + 1);

        return new SurfaceMesh(quads.toFloatArray(), segments.toFloatArray());
    }

    /**
     * Follows one border edge column by column, adding vertical steps where the ground height changes.
     */
    private static void traceEdge(
      @NotNull final FloatArrayList out,
      final int from,
      final int to,
      @NotNull final IntUnaryOperator heightAt,
      final boolean alongX,
      final int fixed)
    {
        int previous = NO_HEIGHT;
        for (int i = from; i <= to; i++)
        {
            final int height = heightAt.applyAsInt(i);
            final float y = height + SURFACE_OFFSET;
            if (previous != NO_HEIGHT && previous != height)
            {
                addSegment(out, alongX ? i : fixed, previous + SURFACE_OFFSET, alongX ? fixed : i, alongX ? i : fixed, y, alongX ? fixed : i);
            }
            addSegment(out, alongX ? i : fixed, y, alongX ? fixed : i, alongX ? i + 1 : fixed, y, alongX ? fixed : i + 1);
            previous = height;
        }
    }

    private static void addSegment(@NotNull final FloatArrayList out, final float x1, final float y1, final float z1, final float x2, final float y2, final float z2)
    {
        out.addElements(out.size(), new float[] {x1, y1, z1, x2, y2, z2});
    }

    private static void drawSurfaceFill(
      @NotNull final ClientLevel level,
      @NotNull final PoseStack pose,
      @NotNull final VertexConsumer consumer,
      @NotNull final BoundingBox box,
      final float r, final float g, final float b, final float a)
    {
        final Matrix4f matrix = pose.last().pose();
        final float[] quads = meshOf(level, box).quads();
        for (int i = 0; i < quads.length; i += 3)
        {
            consumer.vertex(matrix, quads[i], quads[i + 1], quads[i + 2]).color(r, g, b, a).endVertex();
        }
    }

    private static void drawSurfaceOutline(
      @NotNull final ClientLevel level,
      @NotNull final PoseStack pose,
      @NotNull final VertexConsumer consumer,
      @NotNull final BoundingBox box,
      final float r, final float g, final float b, final float a)
    {
        final float[] segments = meshOf(level, box).segments();
        for (int i = 0; i < segments.length; i += 6)
        {
            line(pose, consumer, segments[i], segments[i + 1], segments[i + 2], segments[i + 3], segments[i + 4], segments[i + 5], r, g, b, a);
        }
    }

    private static void line(
      @NotNull final PoseStack pose,
      @NotNull final VertexConsumer consumer,
      final float x1, final float y1, final float z1,
      final float x2, final float y2, final float z2,
      final float r, final float g, final float b, final float a)
    {
        final float dx = x2 - x1;
        final float dy = y2 - y1;
        final float dz = z2 - z1;
        final float length = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0E-4F)
        {
            return;
        }
        final PoseStack.Pose last = pose.last();
        consumer.vertex(last.pose(), x1, y1, z1).color(r, g, b, a).normal(last.normal(), dx / length, dy / length, dz / length).endVertex();
        consumer.vertex(last.pose(), x2, y2, z2).color(r, g, b, a).normal(last.normal(), dx / length, dy / length, dz / length).endVertex();
    }

    // ------------------------------------------------------------------ boxes

    private static void drawHover(@NotNull final Minecraft mc, @NotNull final PoseStack pose, @NotNull final VertexConsumer lines)
    {
        final BlockPos building = RtsController.hoveredBuilding();
        if (building != null && !RtsController.isDragging())
        {
            LevelRenderer.renderLineBox(pose, lines, RtsMousePicker.buildingFootprint(mc, building).inflate(0.03D), 1.0F, 0.84F, 0.25F, 1.0F);
            return;
        }
        final BlockPos block = RtsController.hoveredBlock();
        if (block != null && RtsController.hoveredCitizen() == null)
        {
            LevelRenderer.renderLineBox(pose, lines, new AABB(block).inflate(0.002D), 1.0F, 1.0F, 1.0F, 0.45F);
        }
    }

    private static void drawCitizens(@NotNull final Minecraft mc, @NotNull final PoseStack pose, @NotNull final VertexConsumer lines, final float partialTick)
    {
        if (mc.level == null)
        {
            return;
        }
        for (final int id : RtsController.selectedCitizens())
        {
            final Entity entity = mc.level.getEntity(id);
            if (entity != null)
            {
                LevelRenderer.renderLineBox(pose, lines, interpolatedBox(entity, partialTick).inflate(0.08D), 0.3F, 1.0F, 0.4F, 1.0F);
            }
        }
        final Entity hovered = RtsController.hoveredCitizen();
        if (hovered != null && !RtsController.selectedCitizens().contains(hovered.getId()))
        {
            LevelRenderer.renderLineBox(pose, lines, interpolatedBox(hovered, partialTick).inflate(0.05D), 1.0F, 1.0F, 1.0F, 0.8F);
        }
    }

    @NotNull
    private static AABB interpolatedBox(@NotNull final Entity entity, final float partialTick)
    {
        final Vec3 position = entity.getPosition(partialTick);
        return entity.getBoundingBox().move(position.subtract(entity.position()));
    }

    private static void drawOrderMarker(@NotNull final PoseStack pose, @NotNull final VertexConsumer lines)
    {
        if (orderTarget == null)
        {
            return;
        }
        final long age = System.currentTimeMillis() - orderTargetTime;
        if (age > ORDER_MARKER_MS)
        {
            orderTarget = null;
            return;
        }
        final float progress = age / (float) ORDER_MARKER_MS;
        final double shrink = 0.45D * progress;
        final AABB box = new AABB(orderTarget).deflate(shrink, 0.0D, shrink).setMaxY(orderTarget.getY() + 0.1D + (1.0D - progress));
        LevelRenderer.renderLineBox(pose, lines, box, 0.3F, 1.0F, 0.4F, 1.0F - progress);
    }

    // ------------------------------------------------------------------ labels

    private static void drawZoneLabels(
      @NotNull final Minecraft mc,
      @NotNull final ClientLevel level,
      @NotNull final PoseStack pose,
      @NotNull final MultiBufferSource.BufferSource buffers,
      @NotNull final Camera camera,
      @NotNull final Frustum frustum)
    {
        final Font font = mc.font;
        final IColonyView colony = RtsActions.managedColonyView(mc);
        final Vec3 cam = camera.getPosition();
        for (final RtsZoneData zone : RtsClientState.snapshot().zones())
        {
            if (!isVisible(zone.bounds(), cam, frustum))
            {
                continue;
            }
            final BlockPos center = zone.center();
            final double x = center.getX() + 0.5D;
            final double z = center.getZ() + 0.5D;
            final double y = surfaceY(level, center.getX(), center.getZ(), fallbackY(zone.bounds())) + 1.5D;
            final double distance = Math.sqrt(cam.distanceToSqr(x, y, z));
            // Scale with distance so labels keep a constant, readable size on screen at any zoom.
            final float scale = (float) Math.max(0.025D, distance * 0.0022D);

            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(camera.rotation());
            pose.scale(-scale, -scale, scale);

            final Matrix4f matrix = pose.last().pose();
            final Component title = zone.type().displayName();
            final Component status = zoneStatus(colony, zone);
            final int background = (int) (mc.options.getBackgroundOpacity(0.35F) * 255.0F) << 24;
            font.drawInBatch(title, -font.width(title) / 2.0F, -10.0F, 0xFF000000 | zone.type().rgb(), false, matrix, buffers, Font.DisplayMode.SEE_THROUGH, background, LightTexture.FULL_BRIGHT);
            font.drawInBatch(status, -font.width(status) / 2.0F, 0.0F, 0xFFE0E0E0, false, matrix, buffers, Font.DisplayMode.SEE_THROUGH, background, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        buffers.endBatch();
    }

    @NotNull
    private static Component zoneStatus(@Nullable final IColonyView colony, @NotNull final RtsZoneData zone)
    {
        if (zone.linkedBuildingPos() == null || colony == null)
        {
            return Component.translatable("minecolonies.rts.zone.label.no_building");
        }
        final IBuildingView building = colony.getClientBuildingManager().getBuildings().get(zone.linkedBuildingPos());
        if (building == null)
        {
            return Component.translatable("minecolonies.rts.zone.label.no_building");
        }
        if (building.getBuildingLevel() == 0)
        {
            return Component.translatable("minecolonies.rts.zone.label.planned");
        }
        return Component.translatable("minecolonies.rts.zone.label.level", building.getBuildingLevel(), building.getBuildingMaxLevel());
    }

    /**
     * Translucent, double-sided, untextured quads that draw slightly in front of the terrain they cover.
     */
    private static final class OverlayRenderTypes extends RenderType
    {
        private static final RenderType ZONE_FILL = RenderType.create(
          "minecolonies:rts_zone_fill",
          DefaultVertexFormat.POSITION_COLOR,
          VertexFormat.Mode.QUADS,
          1 << 16,
          false,
          false,
          RenderType.CompositeState.builder()
            .setShaderState(POSITION_COLOR_SHADER)
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setDepthTestState(LEQUAL_DEPTH_TEST)
            .setCullState(NO_CULL)
            .setLightmapState(NO_LIGHTMAP)
            .setWriteMaskState(COLOR_WRITE)
            .setLayeringState(new RenderStateShard.LayeringStateShard("minecolonies_rts_polygon_offset", () -> {
                RenderSystem.enablePolygonOffset();
                RenderSystem.polygonOffset(-1.0F, -10.0F);
            }, () -> {
                RenderSystem.polygonOffset(0.0F, 0.0F);
                RenderSystem.disablePolygonOffset();
            }))
            .createCompositeState(false));

        private OverlayRenderTypes(
          final String name, final VertexFormat format, final VertexFormat.Mode mode, final int bufferSize,
          final boolean crumbling, final boolean sort, final Runnable setup, final Runnable clear)
        {
            super(name, format, mode, bufferSize, crumbling, sort, setup, clear);
        }
    }
}
