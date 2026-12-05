package com.minecolonies.core.rts;

import com.minecolonies.core.client.rts.RtsCamera;
import com.minecolonies.core.client.rts.RtsDragCheck;
import com.minecolonies.core.client.rts.RtsHud;
import com.minecolonies.core.client.rts.RtsMousePicker;
import com.minecolonies.core.client.rts.RtsToolState;
import com.mojang.math.Axis;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Tests of the side-effect free parts of RTS mode: zone geometry, serialization, drag validation, camera math and
 * mouse unprojection.
 */
public class RtsLogicTest
{
    private static final int MIN_Y = -64;
    private static final int MAX_Y = 320;

    // ------------------------------------------------------------------ zone bounds

    @Test
    public void dragBoxIsOrderIndependentAndInclusive()
    {
        final BoundingBox a = RtsZoneBounds.fromDrag(new BlockPos(10, 64, 10), new BlockPos(4, 64, 20), MIN_Y, MAX_Y);
        final BoundingBox b = RtsZoneBounds.fromDrag(new BlockPos(4, 64, 20), new BlockPos(10, 64, 10), MIN_Y, MAX_Y);
        assertEquals(a, b);
        assertEquals(7, a.getXSpan());
        assertEquals(11, a.getZSpan());
        assertEquals(64 - RtsZoneBounds.DEPTH_BELOW, a.minY());
        assertEquals(64 + RtsZoneBounds.HEIGHT_ABOVE, a.maxY());
    }

    @Test
    public void dragBoxIsClampedToMaximumEdge()
    {
        final BoundingBox box = RtsZoneBounds.fromDrag(BlockPos.ZERO, new BlockPos(500, 0, -500), MIN_Y, MAX_Y);
        assertEquals(RtsZoneBounds.MAX_EDGE, box.getXSpan());
        assertEquals(RtsZoneBounds.MAX_EDGE, box.getZSpan());
        assertEquals(0, box.minX());
        assertEquals(0, box.maxZ());
    }

    @Test
    public void dragBoxHeightIsBoundedForCliffs()
    {
        final BoundingBox box = RtsZoneBounds.fromDrag(new BlockPos(0, 0, 0), new BlockPos(5, 300, 5), MIN_Y, MAX_Y);
        assertTrue(box.getYSpan() <= RtsZoneBounds.DEPTH_BELOW + RtsZoneBounds.MAX_CORNER_HEIGHT_DIFFERENCE + RtsZoneBounds.HEIGHT_ABOVE + 1);
    }

    @Test
    public void dragBoxStaysInsideBuildHeight()
    {
        final BoundingBox box = RtsZoneBounds.fromDrag(new BlockPos(0, MIN_Y, 0), new BlockPos(5, MAX_Y - 1, 5), MIN_Y, MAX_Y);
        assertTrue(box.minY() >= MIN_Y);
        assertTrue(box.maxY() < MAX_Y);
    }

    @Test
    public void smallBoxesAreRejected()
    {
        assertFalse(RtsZoneBounds.isLargeEnough(new BoundingBox(0, 0, 0, 1, 5, 10)));
        assertTrue(RtsZoneBounds.isLargeEnough(new BoundingBox(0, 0, 0, RtsZoneBounds.MIN_EDGE - 1, 5, RtsZoneBounds.MIN_EDGE - 1)));
    }

    @Test
    public void horizontalOverlapIgnoresHeight()
    {
        final BoundingBox ground = new BoundingBox(0, 60, 0, 9, 70, 9);
        assertTrue(RtsZoneBounds.overlapsHorizontally(ground, new BoundingBox(9, 200, 9, 12, 210, 12)));
        assertFalse(RtsZoneBounds.overlapsHorizontally(ground, new BoundingBox(10, 60, 0, 12, 70, 9)));
        assertEquals(100, RtsZoneBounds.area(ground));
    }

    // ------------------------------------------------------------------ zone data

    @Test
    public void zoneSurvivesNbtAndNetworkRoundTrip()
    {
        final RtsZoneData zone = RtsZoneData.create(7, RtsZoneType.FARMING, new BoundingBox(1, 2, 3, 10, 20, 30), new BlockPos(5, 6, 7));
        assertEquals(zone, RtsZoneData.fromNbt(zone.toNbt()));

        final FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        zone.toBytes(buf);
        assertEquals(zone, RtsZoneData.fromBytes(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    public void zoneWithoutBuildingRoundTrips()
    {
        final RtsZoneData zone = RtsZoneData.create(1, RtsZoneType.DEFENSE, new BoundingBox(0, 0, 0, 4, 4, 4), null);
        assertNull(RtsZoneData.fromNbt(zone.toNbt()).linkedBuildingPos());
    }

    @Test
    public void columnContainmentIgnoresHeight()
    {
        final RtsZoneData zone = RtsZoneData.create(1, RtsZoneType.MINING, new BoundingBox(0, 60, 0, 4, 70, 4), null);
        assertTrue(zone.containsColumn(new BlockPos(4, 300, 0)));
        assertFalse(zone.contains(new BlockPos(4, 300, 0)));
        assertFalse(zone.containsColumn(new BlockPos(5, 65, 0)));
        assertFalse(zone.containsColumn(null));
    }

    @Test
    public void zoneTypesHaveStableIdsAndCycle()
    {
        for (final RtsZoneType type : RtsZoneType.values())
        {
            assertEquals(type, RtsZoneType.byId(type.id()));
        }
        assertEquals(RtsZoneType.RESIDENTIAL, RtsZoneType.byId(-1));
        RtsZoneType type = RtsZoneType.RESIDENTIAL;
        for (int i = 0; i < RtsZoneType.values().length; i++)
        {
            type = type.next();
        }
        assertEquals(RtsZoneType.RESIDENTIAL, type);
    }

    @Test
    public void snapshotSurvivesNetworkRoundTrip()
    {
        final RtsColonySnapshot snapshot = new RtsColonySnapshot(
          3, "Testville", new RtsColonySnapshot.Resources(10, 20, 30, 40), 5, 8, 1, 7.5D, 2, true,
          new RtsMilestones.Progress(2, 1, 1),
          List.of(RtsZoneData.create(3, RtsZoneType.STORAGE, new BoundingBox(0, 0, 0, 5, 5, 5), null)));

        final FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        snapshot.toBytes(buf);
        assertEquals(snapshot, RtsColonySnapshot.fromBytes(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    public void milestoneProgressReportsCompletion()
    {
        assertFalse(RtsMilestones.Progress.NONE.isComplete());
        assertNull(RtsMilestones.Progress.NONE.milestone());
        assertTrue(new RtsMilestones.Progress(0, 3, 3).isComplete());
        assertFalse(new RtsMilestones.Progress(0, 2, 3).isComplete());
        assertTrue(new RtsMilestones.Progress(RtsMilestones.Milestone.values().length, 0, 0).allDone());
    }

    // ------------------------------------------------------------------ drag check

    @Test
    public void dragCheckMirrorsServerRules()
    {
        final List<RtsZoneData> zones = List.of(RtsZoneData.create(1, RtsZoneType.MINING, new BoundingBox(0, 0, 0, 9, 9, 9), null));
        final BoundingBox free = new BoundingBox(20, 0, 20, 29, 9, 29);

        assertEquals(RtsDragCheck.Verdict.VALID, RtsDragCheck.check(free, zones, pos -> true));
        assertEquals(RtsDragCheck.Verdict.OUTSIDE_COLONY, RtsDragCheck.check(free, zones, pos -> false));
        assertEquals(RtsDragCheck.Verdict.OVERLAP, RtsDragCheck.check(new BoundingBox(5, 0, 5, 14, 9, 14), zones, pos -> true));
        assertEquals(RtsDragCheck.Verdict.TOO_SMALL, RtsDragCheck.check(new BoundingBox(20, 0, 20, 20, 9, 20), zones, pos -> true));
        assertNull(RtsDragCheck.Verdict.VALID.message());
    }

    // ------------------------------------------------------------------ tools

    @Test
    public void pickingAZoneLeavesEraseMode()
    {
        final RtsToolState tools = new RtsToolState();
        assertTrue(tools.toggleDeleteMode());
        tools.selectZone(RtsZoneType.MINING);
        assertFalse(tools.deleteMode());
        assertEquals(RtsZoneType.MINING, tools.zoneType());
    }

    @Test
    public void jobChoiceCyclesBackToZoneDefault()
    {
        final RtsToolState tools = new RtsToolState();
        for (int i = 0; i < RtsToolState.JobChoice.values().length; i++)
        {
            tools.cycleJob();
        }
        assertEquals(RtsToolState.JobChoice.ZONE_DEFAULT, tools.job());
        assertNull(tools.job().jobId());
    }

    // ------------------------------------------------------------------ camera

    @Test
    public void cameraSitsBehindAndAboveItsFocus()
    {
        final Vec3 focus = new Vec3(100, 64, 100);
        final Vec3 position = RtsCamera.orbitPosition(focus, 0.0F, 45.0F, 20.0D);
        assertEquals(84.0D, position.y, 1.0E-6D);
        // Yaw 0 looks towards +Z, so the camera is on the -Z side.
        assertEquals(80.0D, position.z, 1.0E-6D);
        assertEquals(100.0D, position.x, 1.0E-6D);
    }

    @Test
    public void panMovesAlongTheViewDirection()
    {
        final Vec3 forward = RtsCamera.panDelta(0.0F, RtsCamera.DEFAULT_ALTITUDE, 1.0D, 0.0D, 1.0D);
        assertEquals(RtsCamera.PAN_SPEED, forward.z, 1.0E-6D);
        assertEquals(0.0D, forward.x, 1.0E-6D);

        final Vec3 left = RtsCamera.panDelta(0.0F, RtsCamera.DEFAULT_ALTITUDE, 0.0D, 1.0D, 1.0D);
        assertEquals(RtsCamera.PAN_SPEED, left.x, 1.0E-6D);

        final Vec3 high = RtsCamera.panDelta(0.0F, RtsCamera.DEFAULT_ALTITUDE * 2.0D, 1.0D, 0.0D, 1.0D);
        assertEquals(2.0D * forward.z, high.z, 1.0E-6D);
    }

    @Test
    public void zoomAndTiltAreClamped()
    {
        final RtsCamera camera = new RtsCamera();
        camera.zoom(1000);
        camera.tilt(1000);
        camera.update(10.0D);
        assertEquals(RtsCamera.MIN_ALTITUDE, camera.altitude(), 1.0E-3D);
        assertEquals(RtsCamera.MAX_PITCH, camera.pitch(), 1.0E-3F);

        camera.zoom(-1000);
        camera.update(10.0D);
        assertEquals(RtsCamera.MAX_ALTITUDE, camera.altitude(), 1.0E-3D);
    }

    @Test
    public void pivotIsKeptNearTheCenter()
    {
        final RtsCamera camera = new RtsCamera();
        camera.snapTo(0.0D, 64.0D, 0.0D, 0.0F);
        camera.focusOn(1000.0D, 0.0D);
        camera.constrainPivot(0.0D, 0.0D, 100.0D);
        assertEquals(100.0D, camera.targetPivotX(), 1.0E-6D);
        assertEquals(0.0D, camera.targetPivotZ(), 1.0E-6D);
    }

    @Test
    public void cameraEasesTowardsItsTarget()
    {
        final RtsCamera camera = new RtsCamera();
        camera.snapTo(0.0D, 64.0D, 0.0D, 0.0F);
        camera.focusOn(10.0D, 0.0D);
        camera.update(1.0D / 60.0D);
        assertTrue(camera.pivot().x > 0.0D && camera.pivot().x < 10.0D);
        camera.update(5.0D);
        assertEquals(10.0D, camera.pivot().x, 1.0E-3D);
    }

    // ------------------------------------------------------------------ mouse

    @Test
    public void screenCenterUnprojectsToTheViewDirection()
    {
        final float yaw = 30.0F;
        final float pitch = 50.0F;
        final Matrix4f view = new Matrix4f().rotation(Axis.XP.rotationDegrees(pitch)).rotate(Axis.YP.rotationDegrees(yaw + 180.0F));
        final Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(70.0D), 16.0F / 9.0F, 0.05F, 1000.0F);

        final RtsMousePicker.Ray ray = RtsMousePicker.unproject(960, 540, 1920, 1080, Vec3.ZERO, view, projection);
        final Vec3 expected = Vec3.directionFromRotation(pitch, yaw);
        assertEquals(expected.x, ray.direction().x, 1.0E-3D);
        assertEquals(expected.y, ray.direction().y, 1.0E-3D);
        assertEquals(expected.z, ray.direction().z, 1.0E-3D);
    }

    @Test
    public void cursorLeftOfCenterPointsLeftOfView()
    {
        final Matrix4f view = new Matrix4f().rotation(Axis.XP.rotationDegrees(45.0F)).rotate(Axis.YP.rotationDegrees(180.0F));
        final Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(70.0D), 1.0F, 0.05F, 1000.0F);
        // Looking towards +Z, the left of the screen is +X.
        final RtsMousePicker.Ray ray = RtsMousePicker.unproject(0, 500, 1000, 1000, Vec3.ZERO, view, projection);
        assertTrue(ray.direction().x > 0.1D);
    }

    // ------------------------------------------------------------------ formatting

    @Test
    public void compactNumbers()
    {
        assertEquals("950", RtsHud.compact(950));
        assertEquals("1.2k", RtsHud.compact(1_234));
        assertEquals("34k", RtsHud.compact(34_999));
        assertEquals("1.5M", RtsHud.compact(1_500_000));
        assertEquals("-2.0k", RtsHud.compact(-2_000));
    }
}
