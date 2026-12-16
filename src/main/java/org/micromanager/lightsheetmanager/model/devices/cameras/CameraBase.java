package org.micromanager.lightsheetmanager.model.devices.cameras;

import org.micromanager.Studio;
import org.micromanager.lightsheetmanager.api.LightSheetCamera;
import org.micromanager.lightsheetmanager.api.data.CameraMode;
import org.micromanager.lightsheetmanager.model.devices.DeviceBase;

import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;

/**
 * This is the base camera class.
 *
 * <p>Methods that need per-vendor knowledge are abstract on purpose: a camera class that
 * forgets one fails to compile.
 *
 * <p>Trigger mode is the exception: implement {@link #applyTriggerMode}, which only has to write
 * the mode to the device. {@link #setTriggerMode} is final and records it here for
 * {@link #getTriggerMode}, so no vendor has to maintain it.
 *
 * <p>Binning is implemented here, because every adapter uses Micro-Manager's standard property.
 *
 * <p>Cameras whose device library resolves to {@code CameraLibrary.UNKNOWN} use
 * {@link UnknownCamera}.
 */
public abstract class CameraBase extends DeviceBase implements LightSheetCamera {

    // Micro-Manager's standard binning property, used by every supported adapter
    private static final String BINNING_PROPERTY = "Binning";

    protected CameraMode mode_;

    public CameraBase(final Studio studio, final String deviceName) {
        super(studio, deviceName);
        mode_ = CameraMode.EDGE;
    }

    public void setExposure(final double milliseconds) {
        try {
            core_.setExposure(deviceName_, milliseconds);
        } catch (Exception e) {
            studio_.logs().logError("could not set the exposure of camera " + deviceName_ + " to "
                    + milliseconds + " ms: " + e.getMessage());
        }
    }

    /**
     * Returns this camera's exposure in milliseconds.
     */
    public double getExposure() {
        double exposure = 0.0;
        try {
            exposure = core_.getExposure(deviceName_);
        } catch (Exception e) {
            studio_.logs().logError("could not get the exposure of camera " + deviceName_ + ": "
                    + e.getMessage());
        }
        return exposure;
    }

    /**
     * Returns this camera's ROI in binned pixels, the unit {@code core.setROI()} uses.
     *
     * <p>This is the right unit for talking to the Core and for describing the images the camera
     * actually delivers. Anything that scales with the rows the sensor physically clocks out wants
     * {@link #getUnbinnedROI()} instead.
     */
    public Rectangle getROI() {
        Rectangle roi = new Rectangle();
        try {
            roi = core_.getROI(deviceName_);
        } catch (Exception e) {
            studio_.logs().showError("could not get the ROI of camera " + deviceName_ + ": "
                    + e.getMessage());
        }
        return roi;
    }

    /**
     * Returns this camera's ROI in unbinned pixels, the physical rows the sensor reads out.
     *
     * <p>Use this for every value derived from how much of the sensor is read: readout time, reset
     * time, and the auto sheet width. Binning does not change how many rows are clocked out, only
     * how they are combined on the way off the chip, so a 2304-row sensor takes the same time to
     * read at 2x2 as at 1x1. {@code core.getROI()} reports 1152 rows there, so using it directly
     * halves every derived time and the slice ends up shorter than the camera can service.
     *
     * <p>A camera that cannot report its binning falls back to a factor of 1 and logs it. That
     * reproduces the behaviour from before binning was handled at all rather than failing the run
     * outright, which matters because this feeds timing on paths that otherwise work.
     *
     * @return the ROI in unbinned pixels
     */
    public Rectangle getUnbinnedROI() {
        final Rectangle roi = getROI();
        final int binning = binningOrOne();
        if (binning <= 1) {
            return roi;
        }
        // some cameras report a negative offset, so clamp before scaling it up
        return new Rectangle(
                Math.max(0, roi.x) * binning,
                Math.max(0, roi.y) * binning,
                roi.width * binning,
                roi.height * binning);
    }

    /**
     * Reads this camera's binning for scaling an ROI, or returns 1 and logs if it cannot.
     */
    private int binningOrOne() {
        final int binning = binningOrUnknown(this);
        if (binning == UNKNOWN_BINNING) {
            studio_.logs().logError("could not read binning for camera " + deviceName_
                    + "; treating its ROI as unbinned, which underestimates readout and reset "
                    + "time whenever binning is actually in use");
            return 1;
        }
        return binning;
    }

    /**
     * Applies an ROI to this camera, in binned pixels.
     *
     * <p>Reports the outcome rather than showing it: callers apply ROIs to several cameras and must
     * be able to tell a partial apply from a clean one, because a partial apply leaves the cameras
     * disagreeing on frame size; see {@link #describeFrameSizeMismatch(Map)}. Showing a
     * dialog here also blocked the EDT once per camera.
     *
     * @param roi the ROI in binned pixels
     * @return true if the camera accepted the ROI
     */
    public boolean setROI(final Rectangle roi) {
        return withLiveModeOff(studio_, () -> {
            try {
                core_.setROI(deviceName_, roi.x, roi.y, roi.width, roi.height);
                return true;
            } catch (Exception e) {
                studio_.logs().logError("could not set roi " + roi.width + "x" + roi.height
                        + " at (" + roi.x + ", " + roi.y + ") on camera " + deviceName_ + ": "
                        + e.getMessage());
                return false;
            }
        });
    }

    /**
     * Returns true if the change succeeds. Live mode is off while it runs, then restored.
     *
     * <p>To write to several cameras, wrap all the calls in one {@code withLiveModeOff} so live
     * mode restarts once:
     * <pre>{@code
     * CameraBase.withLiveModeOff(studio, () ->
     *         camera1.setBinning(2) && camera2.setBinning(2));
     * }</pre>
     */
    public static boolean withLiveModeOff(final Studio studio, final BooleanSupplier change) {
        final boolean isLiveModeOn = studio.live().isLiveModeOn();
        if (isLiveModeOn) {
            studio.live().setLiveModeOn(false);
            // close the live mode window if it exists
            if (studio.live().getDisplay() != null) {
                studio.live().getDisplay().close();
            }
        }
        try {
            return change.getAsBoolean();
        } finally {
            if (isLiveModeOn) {
                studio.live().setLiveModeOn(true);
            }
        }
    }

    /**
     * Describes how the given cameras disagree on frame size, or returns null when they agree.
     *
     * <p>Every camera's {@code StartSequenceAcquisition} re-initializes the <em>shared</em> Core
     * circular buffer to its own frame size, while the JNI image pop sizes its copy from the
     * Core-active camera's dimensions with no bounds check. Two cameras with different frame sizes
     * therefore read past the end of a buffer slot and kill the JVM outright with an
     * {@code EXCEPTION_ACCESS_VIOLATION}, not a Java exception, so nothing downstream can catch or
     * recover from it.
     *
     * <p>Compares dimensions only: MMCore exposes no per-device bytes-per-pixel accessor, so a
     * bit-depth mismatch between two cameras is not detected here.
     *
     * <p>A zero-area frame counts as a disagreement even if every camera reports one, because
     * {@link #getROI()} returns an empty rectangle when the read itself fails. Two unreadable
     * cameras would otherwise look like two matching ones and pass.
     *
     * <p>Each camera's binning is reported alongside its frame size, and unequal binning is called
     * out explicitly, because it is the usual cause and the one the ROI buttons cannot fix: the
     * presets give every camera the largest ROI valid for its own binning, which is the same
     * physical field of view but a different pixel count. No ROI makes two cameras match while
     * their binning differs, so a user who just pressed a preset needs to be told to look at
     * binning instead of pressing another one.
     *
     * @param cameras the cameras that will image together, by logical name
     * @return a description of the disagreement with no trailing punctuation, so callers can embed
     *     it in a sentence, or null if every camera reports the same frame size
     */
    public static String describeFrameSizeMismatch(final Map<String, CameraBase> cameras) {
        if (cameras == null || cameras.size() < 2) {
            return null; // a single camera cannot disagree with itself
        }
        final CameraBase firstCamera = cameras.values().iterator().next();
        final Rectangle first = firstCamera.getROI();
        final int firstBinning = binningOrUnknown(firstCamera);
        boolean disagree = false;
        boolean binningDiffers = false;
        final StringBuilder sizes = new StringBuilder();
        for (final Map.Entry<String, CameraBase> entry : cameras.entrySet()) {
            final CameraBase camera = entry.getValue();
            final Rectangle roi = camera.getROI();
            final int binning = binningOrUnknown(camera);
            if (roi.width <= 0 || roi.height <= 0
                    || roi.width != first.width || roi.height != first.height) {
                disagree = true;
            }
            if (binning != UNKNOWN_BINNING && firstBinning != UNKNOWN_BINNING
                    && binning != firstBinning) {
                binningDiffers = true;
            }
            if (sizes.length() > 0) {
                sizes.append(", ");
            }
            sizes.append(entry.getKey())
                    .append(" = ").append(roi.width).append("x").append(roi.height);
            if (binning != UNKNOWN_BINNING) {
                sizes.append(" at binning ").append(binning);
            }
        }
        if (!disagree) {
            return null;
        }
        if (binningDiffers) {
            sizes.append(" (the binning differs, which is the usual cause; no ROI will make them "
                    + "match until every camera uses the same binning)");
        }
        return sizes.toString();
    }

    private static final int UNKNOWN_BINNING = -1;

    /**
     * Reads a camera's binning for reporting, or returns {@link #UNKNOWN_BINNING} if it cannot.
     *
     * <p>Binning is diagnostic here, so a camera that cannot report it must not be able to break the
     * frame-size check that protects against a JVM kill.
     */
    private static int binningOrUnknown(final CameraBase camera) {
        try {
            return camera.getBinning();
        } catch (Exception e) {
            return UNKNOWN_BINNING;
        }
    }

    /**
     * Returns the binning factors every given camera offers, ascending.
     */
    public static int[] commonAllowedBinnings(final CameraBase[] cameras) {
        Set<Integer> common = null;
        for (final CameraBase camera : cameras) {
            final Set<Integer> offered = new TreeSet<>();
            for (final int factor : camera.getAllowedBinnings()) {
                offered.add(factor);
            }
            if (common == null) {
                common = offered;
            } else {
                common.retainAll(offered);
            }
        }
        if (common == null) {
            return new int[0];
        }
        return common.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * Parses an adapter's binning value, such as "2" or "2x2", into a factor.
     *
     * @return the factor, or -1 if the value is not a square binning
     */
    static int parseBinningFactor(final String value) {
        if (value == null) {
            return -1;
        }
        final String text = value.trim().toLowerCase(Locale.ROOT);
        final int separator = text.indexOf('x');
        final String columns = (separator < 0) ? text : text.substring(0, separator);
        final String rows = (separator < 0) ? columns : text.substring(separator + 1);
        if (!columns.equals(rows)) {
            return -1;
        }
        try {
            final int factor = Integer.parseInt(columns);
            return (factor >= 1) ? factor : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public void setROI() {
        // TODO: set custom roi from camera tab :: store in model
    }

    public int roiVerticalOffset(Rectangle roi, Rectangle sensor) {
        return (roi.y + roi.height / 2) - (sensor.height / 2);
    }

    public int roiReadoutRowsSplitReadout(Rectangle roi, Rectangle sensor) {
        return Math.min(
                Math.abs(roiVerticalOffset(roi, sensor)) + roi.height / 2,  // if ROI overlaps sensor mid-line
                roi.height);                                                // if ROI does not overlap mid-line
    }

    // needed for subclasses

    /**
     * Sets the camera trigger mode and records it.
     *
     * <p>Final because the recorded mode is base state, which a vendor override would have to
     * remember to maintain. Vendors implement {@link #applyTriggerMode} instead.
     */
    @Override
    public final void setTriggerMode(final CameraMode cameraMode) {
        applyTriggerMode(cameraMode);
        mode_ = cameraMode;
    }

    /**
     * Writes the trigger mode to the device.
     */
    protected abstract void applyTriggerMode(final CameraMode cameraMode);

    /**
     * Returns the last mode requested through {@link #setTriggerMode}.
     *
     * <p>This is not a device readback because the vendor mapping from camera mode to device
     * properties is not always reversible, so the requested mode is the only answer every camera
     * can give.
     */
    @Override
    public final CameraMode getTriggerMode() {
        return mode_;
    }

    /**
     * Sets the binning factor, written the way the adapter spells it, such as "2" or "2x2".
     *
     * <p>Live mode is stopped around the write, and a running acquisition is refused. The value is
     * read back, because an adapter can accept a value and not apply it.
     *
     * @param factor the binning factor, such as 2 for 2x2
     * @return true if the camera reports the factor afterwards
     */
    @Override
    public boolean setBinning(final int factor) {
        // already set, so skip the write and the live mode restart
        if (binningOrUnknown(this) == factor) {
            return true;
        }
        final String value = allowedBinningValue(factor);
        if (value == null) {
            studio_.logs().logError("camera " + deviceName_ + " does not offer binning " + factor
                    + "; it offers " + Arrays.toString(getAllowedBinnings()));
            return false;
        }
        if (isAcquiring()) {
            studio_.logs().logError("camera " + deviceName_
                    + " is acquiring, so its binning was not changed");
            return false;
        }
        return withLiveModeOff(studio_, () -> {
            try {
                core_.setProperty(deviceName_, BINNING_PROPERTY, value);
            } catch (Exception e) {
                studio_.logs().logError("could not set binning " + value + " on camera "
                        + deviceName_ + ": " + e.getMessage());
                return false;
            }
            final int actual = binningOrUnknown(this);
            if (actual != factor) {
                studio_.logs().logError("camera " + deviceName_ + " reports binning "
                        + (actual == UNKNOWN_BINNING ? "unknown" : String.valueOf(actual))
                        + " after a request for " + factor);
                return false;
            }
            return true;
        });
    }

    /**
     * Returns the binning factor the camera reports.
     *
     * @throws IllegalStateException if the value cannot be read or is not a square binning
     */
    @Override
    public int getBinning() {
        final String value = getProperty(BINNING_PROPERTY);
        final int factor = parseBinningFactor(value);
        if (factor < 1) {
            throw new IllegalStateException("camera " + deviceName_
                    + " reports an unusable binning value \"" + value + "\"");
        }
        return factor;
    }

    /**
     * Returns the binning factors the camera offers, ascending, leaving out asymmetric values.
     * A camera that lists no values offers only its current one.
     */
    @Override
    public int[] getAllowedBinnings() {
        final TreeSet<Integer> factors = new TreeSet<>();
        for (final String value : getAllowedPropertyValues(BINNING_PROPERTY)) {
            final int factor = parseBinningFactor(value);
            if (factor >= 1) {
                factors.add(factor);
            }
        }
        if (factors.isEmpty()) {
            final int current = binningOrUnknown(this);
            if (current != UNKNOWN_BINNING) {
                factors.add(current);
            }
        }
        return factors.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * Returns the adapter's own spelling of the given factor, or null if it does not offer it.
     */
    private String allowedBinningValue(final int factor) {
        for (final String value : getAllowedPropertyValues(BINNING_PROPERTY)) {
            if (parseBinningFactor(value) == factor) {
                return value;
            }
        }
        return null;
    }

    /**
     * Returns true when a sequence runs on this camera outside live mode, so an acquisition
     * owns it and its frame size must not change.
     */
    public boolean isAcquiring() {
        return !studio_.live().isLiveModeOn() && isSequenceRunning();
    }

    private boolean isSequenceRunning() {
        try {
            return core_.isSequenceRunning(deviceName_);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Returns the physical sensor size in unbinned pixels.
     *
     * <p>Binning is not applied here because readout and reset times depend on the number of
     * physical rows read, which does not change with binning.
     */
    @Override
    public abstract Rectangle getResolution();

    @Override
    public abstract double getRowReadoutTime();

    @Override
    public abstract double getReadoutTime(CameraMode cameraMode);

    @Override
    public abstract double getResetTime(CameraMode cameraMode);
}
