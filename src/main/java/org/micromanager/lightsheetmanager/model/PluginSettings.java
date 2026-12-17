package org.micromanager.lightsheetmanager.model;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.micromanager.lightsheetmanager.api.data.ROIPreset;

import java.awt.Rectangle;

/**
 * Plugin settings that are not a part of the acquisition settings.
 */
public class PluginSettings {

    private boolean isPollingPositions = true;

    // volatile: written from the EDT (Settings tab) and read from the acquisition thread
    private volatile boolean acquireFailQuietly = false;

    private final JoystickData joystick = new JoystickData();

    private final XYZGrid xyzGrid = new XYZGrid();

    private final CameraROI cameraROI = new CameraROI();

    public JoystickData joystickPanel() {
        return joystick;
    }

    public XYZGrid xyzGrid() {
        return xyzGrid;
    }

    /**
     * Returns the camera ROI that was set last.
     */
    public CameraROI cameraROI() {
        return cameraROI;
    }

    public void setPollingPositions(final boolean state) {
        isPollingPositions = state;
    }

    public boolean isPollingPositions() {
        return isPollingPositions;
    }

    public void setAcquireFailQuietly(final boolean state) {
        acquireFailQuietly = state;
    }

    public boolean isAcquireFailQuietly() {
        return acquireFailQuietly;
    }

    public String toJson() {
        return new Gson().toJson(this);
    }

    public String toPrettyJson() {
        final Gson gson = new GsonBuilder().setPrettyPrinting().create();
        return gson.toJson(this);
    }

    public static PluginSettings fromJson(final String json) {
        return new Gson().fromJson(json, PluginSettings.class);
    }

    public static class CameraROI {

        private boolean restoreAtOpen = false;
        private ROIPreset preset = ROIPreset.NONE;

        // the custom ROI in binned pixels, and the binning of the cameras when it was set
        private int x;
        private int y;
        private int width;
        private int height;
        private int binning;

        /**
         * Returns true if the ROI is restored when the plugin opens.
         */
        public boolean restoreAtOpen() {
            return restoreAtOpen;
        }

        public void restoreAtOpen(final boolean state) {
            restoreAtOpen = state;
        }

        /**
         * Returns the ROI preset that was set last.
         */
        public ROIPreset preset() {
            return preset;
        }

        /**
         * Returns the custom ROI in binned pixels.
         */
        public Rectangle rectangle() {
            return new Rectangle(x, y, width, height);
        }

        /**
         * Returns the binning of the cameras when the custom ROI was set, or 0 if they differed.
         */
        public int binning() {
            return binning;
        }

        /**
         * Remembers a preset.
         */
        public void remember(final ROIPreset preset) {
            set(preset, new Rectangle(), 0);
        }

        /**
         * Remembers a custom ROI.
         *
         * @param roi the ROI in binned pixels
         * @param binning the binning of the cameras, or 0 if they differ
         */
        public void rememberCustom(final Rectangle roi, final int binning) {
            set(ROIPreset.CUSTOM, roi, binning);
        }

        private void set(final ROIPreset preset, final Rectangle roi, final int binning) {
            this.preset = preset;
            x = roi.x;
            y = roi.y;
            width = roi.width;
            height = roi.height;
            this.binning = binning;
        }
    }

    public static class JoystickData {

        private String joystick;
        private String leftWheel;
        private String rightWheel;

        JoystickData() {
            joystick = "None";
            leftWheel = "None";
            rightWheel = "None";
        }

        public String joystick() {
            return joystick;
        }

        public String leftWheel() {
            return leftWheel;
        }

        public String rightWheel() {
            return rightWheel;
        }

        public void joystick(final String joystick) {
            this.joystick = joystick;
        }

        public void leftWheel(final String leftWheel) {
            this.leftWheel = leftWheel;
        }

        public void rightWheel(final String rightWheel) {
            this.rightWheel = rightWheel;
        }
    }
}
