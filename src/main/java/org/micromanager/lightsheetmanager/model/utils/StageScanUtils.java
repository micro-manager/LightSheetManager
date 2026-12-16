package org.micromanager.lightsheetmanager.model.utils;

import org.micromanager.lightsheetmanager.api.AcquisitionSettings;
import org.micromanager.lightsheetmanager.api.data.AcquisitionMode;
import org.micromanager.lightsheetmanager.api.data.ChannelMode;

public final class StageScanUtils {

    /** This class should not be instantiated. */
    private StageScanUtils() {
        throw new AssertionError("Utility class; do not instantiate.");
    }

    /**
     * Returns the stage speed for a stage scan.
     *
     * <p>The speed is halved when the views are interleaved. When the channel switches every
     * slice, the speed is divided by the number of channels, because each slice is imaged in
     * every channel.
     *
     * @param settings the acquisition settings
     * @param isFirstView true to use the first view's angle, false to use the second's
     * @return the scan speed in mm/s
     */
    public static double computeScanSpeed(
            final AcquisitionSettings settings, final boolean isFirstView) {
        double sliceDurationMs = settings.timing().sliceDurationMs();
        if (settings.acquisitionMode() == AcquisitionMode.STAGE_SCAN_INTERLEAVED) {
            // pretend like our slice takes twice as long so that we move the correct speed
            // this has the effect of halving the motor speed, but keeping the scan distance the same
            sliceDurationMs *= 2;
        }
        final int channelsPerPass = computeScanChannelsPerPass(settings);
        final double speedFactor = GeometryUtils.getStageGeometricSpeedFactor(
                settings.stageScan().firstViewAngle(), isFirstView);
        return settings.volume().sliceStepSize() * speedFactor / sliceDurationMs / channelsPerPass;
    }

    /**
     * Returns how many channels are imaged in each one-way scan.
     *
     * <p>That is all of them when the channel switches every slice, and 1 when each channel gets
     * its own scan.
     *
     * @param settings the acquisition settings
     * @return the number of channels in each scan, at least 1
     */
    public static int computeScanChannelsPerPass(final AcquisitionSettings settings) {
        return settings.channels().mode() == ChannelMode.SLICE_HW
                ? Math.max(1, settings.channels().count()) : 1;
    }

    /**
     * Returns the acceleration time for a stage scan at the given speed.
     *
     * <p>That is 10 ms, plus up to 100 ms in proportion to how close the speed is to the stage's
     * maximum, all scaled by the acceleration factor.
     *
     * @param motorSpeed the scan speed in mm/s
     * @param maxMotorSpeed the maximum speed of the stage in mm/s
     * @param stageScanAccelFactor the acceleration factor
     * @return the acceleration time in ms
     */
    public static double computeScanAcceleration(final double motorSpeed, final double maxMotorSpeed, final double stageScanAccelFactor) {
        return (10 + 100 * (motorSpeed / maxMotorSpeed)) * stageScanAccelFactor;
    }

}
