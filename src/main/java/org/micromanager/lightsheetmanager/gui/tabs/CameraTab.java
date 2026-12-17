package org.micromanager.lightsheetmanager.gui.tabs;

import org.micromanager.lightsheetmanager.LightSheetManager;
import org.micromanager.lightsheetmanager.api.data.ROIPreset;
import org.micromanager.lightsheetmanager.gui.components.Button;
import org.micromanager.lightsheetmanager.gui.components.CheckBox;
import org.micromanager.lightsheetmanager.gui.components.ComboBox;
import org.micromanager.lightsheetmanager.gui.components.ListeningPanel;
import org.micromanager.lightsheetmanager.gui.components.Panel;
import org.micromanager.lightsheetmanager.gui.components.Spinner;
import org.micromanager.lightsheetmanager.model.PluginSettings.CameraROI;
import org.micromanager.lightsheetmanager.model.devices.cameras.CameraBase;

import javax.swing.JLabel;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

public class CameraTab extends Panel implements ListeningPanel {

    private ComboBox<String> cmbBinning_;
    private JLabel lblBinningState_;
    private int[] binningFactors_ = new int[0];
    private boolean refreshingBinning_;

    private CheckBox cbxRestoreROI_;
    private Button btnFullROI_;
    private Button btnHalfROI_;
    private Button btnQuarterROI_;
    private Button btnEigthROI_;
    private Button btnCustomROI_;
    private Button btnCurrentROI_;

    private Spinner spnOffsetX_;
    private Spinner spnOffsetY_;
    private Spinner spnWidth_;
    private Spinner spnHeight_;

    private final LightSheetManager model_;

    public CameraTab(final LightSheetManager model) {
        model_ = Objects.requireNonNull(model);
        createUserInterface();
        createEventHandlers();
        refreshBinning();
        restoreROI();
        updateCustomROI();
    }

    private void createUserInterface() {
        final JLabel lblTitle = new JLabel("Camera Settings");
        lblTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));

        final Panel pnlBinning = new Panel("Binning");

        cmbBinning_ = new ComboBox<>(new String[0], null, 80, 20);
        cmbBinning_.setToolTipText("Set the binning of every imaging camera.");
        lblBinningState_ = new JLabel(" ");

        pnlBinning.add(new JLabel("Imaging cameras:"), "wrap");
        pnlBinning.add(cmbBinning_, "wrap");
        pnlBinning.add(lblBinningState_, "");

        final Panel pnlROI = new Panel("Imaging ROI");

        final JLabel lblOffsetX = new JLabel("Offset X:");
        final JLabel lblOffsetY = new JLabel("Offset Y:");
        final JLabel lblWidth = new JLabel("Width:");
        final JLabel lblHeight = new JLabel("Height:");

        cbxRestoreROI_ = new CheckBox("Restore ROI",
                model_.pluginSettings().cameraROI().restoreAtOpen());
        btnFullROI_ = new Button("Full", 70, 30);
        btnHalfROI_ = new Button("1/2", 70, 30);
        btnQuarterROI_ = new Button("1/4", 70, 30);
        btnEigthROI_ = new Button("1/8", 70, 30);
        btnCustomROI_ = new Button("Custom", 140, 30);
        btnCurrentROI_ = new Button("Get Current ROI", 140, 30);

        spnOffsetX_ = Spinner.createIntegerSpinner(0, 0, Integer.MAX_VALUE, 1, 6);
        spnOffsetY_ = Spinner.createIntegerSpinner(0, 0, Integer.MAX_VALUE, 1, 6);
        spnWidth_ = Spinner.createIntegerSpinner(0, 0, Integer.MAX_VALUE, 1, 6);
        spnHeight_ = Spinner.createIntegerSpinner(0, 0, Integer.MAX_VALUE, 1, 6);

        cbxRestoreROI_.setToolTipText("Restore the last ROI when the plugin opens.");
        btnFullROI_.setToolTipText("Set every imaging camera to its full sensor.");
        btnHalfROI_.setToolTipText("Set every imaging camera to a centered ROI of half the "
                + "sensor width and height.");
        btnQuarterROI_.setToolTipText("Set every imaging camera to a centered ROI of a quarter "
                + "of the sensor width and height.");
        btnEigthROI_.setToolTipText("Set every imaging camera to a centered ROI of an eighth "
                + "of the sensor width and height.");
        btnCustomROI_.setToolTipText("Set every imaging camera to the offset and size below.");
        btnCurrentROI_.setToolTipText(
                "Fill in the fields above from the first imaging camera's current ROI.");
        spnOffsetX_.setToolTipText("Left edge of the Custom ROI, in binned pixels.");
        spnOffsetY_.setToolTipText("Top edge of the Custom ROI, in binned pixels.");
        spnWidth_.setToolTipText("Width of the Custom ROI, in binned pixels.");
        spnHeight_.setToolTipText("Height of the Custom ROI, in binned pixels.");

        pnlROI.add(cbxRestoreROI_, "span 2, wrap");
        pnlROI.add(btnFullROI_, "");
        pnlROI.add(btnHalfROI_, "wrap");
        pnlROI.add(btnQuarterROI_, "");
        pnlROI.add(btnEigthROI_, "wrap");
        pnlROI.add(btnCustomROI_, "span 2, wrap");
        pnlROI.add(lblOffsetX, "");
        pnlROI.add(spnOffsetX_, "wrap");
        pnlROI.add(lblOffsetY, "");
        pnlROI.add(spnOffsetY_, "wrap");
        pnlROI.add(lblWidth, "");
        pnlROI.add(spnWidth_, "wrap");
        pnlROI.add(lblHeight, "");
        pnlROI.add(spnHeight_, "wrap");
        pnlROI.add(btnCurrentROI_, "span 2");

        add(lblTitle, "wrap");
        add(pnlBinning, "wrap");
        add(pnlROI, "wrap");
    }

    private void createEventHandlers() {
        cbxRestoreROI_.registerListener(() -> model_.pluginSettings().cameraROI()
                .restoreAtOpen(cbxRestoreROI_.isSelected()));

        // set the binning on every imaging camera
        cmbBinning_.registerListener(() -> {
            // the combo box also fires while it is refilled
            if (refreshingBinning_) {
                return;
            }
            final int index = cmbBinning_.getSelectedIndex();
            if (index >= 0 && index < binningFactors_.length) {
                applyBinning(binningFactors_[index]);
            }
        });

        btnFullROI_.registerListener(() -> applyPreset(ROIPreset.FULL));
        btnHalfROI_.registerListener(() -> applyPreset(ROIPreset.HALF));
        btnQuarterROI_.registerListener(() -> applyPreset(ROIPreset.QUARTER));
        btnEigthROI_.registerListener(() -> applyPreset(ROIPreset.EIGHTH));

        // set custom roi
        btnCustomROI_.registerListener(() -> {
            final Rectangle roi = customROI();
            if (roi.width < 1 || roi.height < 1) {
                model_.studio().logs().showError("The Custom ROI is " + describe(roi)
                        + ". Enter a Width and a Height of at least 1, or press "
                        + "\"Get Current ROI\" to start from the camera's ROI.");
                return; // early exit => do not update roi
            }
            if (applyROI(camera -> roi)) {
                model_.pluginSettings().cameraROI().rememberCustom(roi, sharedBinning());
            }
        });

        // populate spinner with current roi
        btnCurrentROI_.registerListener(() -> {
            if (model_.devices().firstImagingCamera() == null) {
                model_.studio().logs().showError(
                        "No imaging camera available; check that a camera is assigned in the hardware "
                        + "configuration and set as Active on the Acquisition tab.");
                return;
            }
            updateCustomROI();
        });
    }

    /**
     * Updates the Custom ROI fields from the first imaging camera's ROI.
     */
    private void updateCustomROI() {
        final CameraBase camera = model_.devices().firstImagingCamera();
        if (camera == null) {
            return;
        }
        final Rectangle roi = camera.getROI();
        // the ROI is empty when it could not be read
        if (roi.isEmpty()) {
            return;
        }
        spnOffsetX_.setValue(roi.x);
        spnOffsetY_.setValue(roi.y);
        spnWidth_.setValue(roi.width);
        spnHeight_.setValue(roi.height);
    }

    /**
     * Returns the rectangle as its size and offset, such as "1200 x 600 at (0, 300)".
     */
    private static String describe(final Rectangle roi) {
        return roi.width + " x " + roi.height + " at (" + roi.x + ", " + roi.y + ")";
    }

    /**
     * Sets the binning on every imaging camera, then checks that they still agree.
     */
    private void applyBinning(final int factor) {
        final Map<String, CameraBase> cameras = model_.devices().allImagingCameras();
        if (cameras.isEmpty()) {
            model_.studio().logs().showError("No imaging camera available; check that a camera is "
                    + "assigned in the hardware configuration.");
            return;
        }
        if (sharedBinning() == factor) {
            model_.acquisitions().updateDurationLabels();
            refreshBinning();
            return; // early exit => every camera already has this binning
        }
        final List<String> rejected = new ArrayList<>();
        final boolean changed = CameraBase.withLiveModeOff(model_.studio(), () -> {
            final String acquiring = model_.devices().firstAcquiringCameraName();
            if (acquiring != null) {
                model_.studio().logs().showError("The binning cannot be changed while "
                        + acquiring + " is acquiring.");
                return false;
            }
            for (final Map.Entry<String, CameraBase> entry : cameras.entrySet()) {
                if (!entry.getValue().setBinning(factor)) {
                    rejected.add(entry.getKey());
                }
            }
            return true;
        });
        if (!changed) {
            refreshBinning();
            return;
        }

        final String mismatch = CameraBase.describeFrameSizeMismatch(cameras);
        // the slice timing depends on the camera ROI, which a binning change can reset
        model_.acquisitions().updateDurationLabels();
        refreshBinning();
        if (rejected.isEmpty() && mismatch == null) {
            return;
        }

        final StringBuilder message = new StringBuilder();
        if (!rejected.isEmpty()) {
            message.append("Binning ").append(factor).append("x").append(factor)
                    .append(" was not set on: ").append(String.join(", ", rejected))
                    .append(".\n\n");
        }
        if (mismatch != null) {
            message.append("The imaging cameras have different frame sizes: ")
                    .append(mismatch)
                    .append(".\n\nAcquisitions that use these cameras together are blocked "
                            + "until they match.\n\n");
        }
        if (!rejected.isEmpty()) {
            message.append("See the CoreLog for details.");
        }
        model_.studio().logs().showError(message.toString().trim());
    }

    /**
     * Fills the binning control with the factors every imaging camera offers, and selects the
     * one they all report, or nothing when they differ.
     */
    private void refreshBinning() {
        refreshingBinning_ = true;
        try {
            cmbBinning_.removeAllItems();
            final Map<String, CameraBase> imagingCameras = model_.devices().allImagingCameras();
            final CameraBase[] cameras = imagingCameras.values().toArray(new CameraBase[0]);
            binningFactors_ = CameraBase.commonAllowedBinnings(cameras);
            for (final int factor : binningFactors_) {
                cmbBinning_.addItem(factor + "x" + factor);
            }
            // adding the first item selects it
            cmbBinning_.setSelectedIndex(-1);
            if (cameras.length == 0) {
                updateBinningState("No imaging camera is assigned.", false);
            } else {
                final List<String> lines = new ArrayList<>();
                boolean allKnown = true;
                for (final Map.Entry<String, CameraBase> entry : imagingCameras.entrySet()) {
                    final int binning = CameraBase.binningOrUnknown(entry.getValue());
                    if (binning == CameraBase.UNKNOWN_BINNING) {
                        allKnown = false;
                        lines.add(entry.getKey() + " = unknown");
                    } else {
                        lines.add(entry.getKey() + " = " + binning + "x" + binning);
                    }
                }
                if (binningFactors_.length == 0) {
                    lines.add("(no binning every camera offers)");
                }
                final int shared = sharedBinning();
                updateBinningState(String.join("<br>", lines), allKnown && shared == 0);
                for (int i = 0; i < binningFactors_.length; i++) {
                    if (binningFactors_[i] == shared) {
                        cmbBinning_.setSelectedIndex(i);
                    }
                }
            }
            cmbBinning_.setEnabled(binningFactors_.length > 0);
        } catch (Exception e) {
            updateBinningState("The camera binning could not be read; see the CoreLog.", false);
            cmbBinning_.setEnabled(false);
            model_.studio().logs().logError("could not read the camera binning: " + e.getMessage());
        } finally {
            refreshingBinning_ = false;
        }
    }

    /**
     * Updates the binning state, one line per camera, in red when the cameras differ.
     */
    private void updateBinningState(final String text, final boolean differ) {
        lblBinningState_.setText("<html>" + text + "</html>");
        lblBinningState_.setForeground(differ ? Color.RED : UIManager.getColor("Label.foreground"));
    }

    /**
     * Applies the remembered ROI to every imaging camera if the Restore ROI box is ticked.
     */
    private void restoreROI() {
        final CameraROI saved = model_.pluginSettings().cameraROI();
        if (saved.restoreAtOpen() && saved.preset() != ROIPreset.NONE) {
            applyROI(camera -> savedROI(camera, saved));
        }
    }

    /**
     * Returns the remembered ROI for this camera, in binned pixels.
     */
    private Rectangle savedROI(final CameraBase camera, final CameraROI saved) {
        if (saved.preset() != ROIPreset.CUSTOM) {
            return presetROI(camera, saved.preset());
        }
        if (saved.binning() != camera.getBinning()) {
            throw new IllegalStateException("the custom roi was set at another binning");
        }
        return saved.rectangle();
    }

    /**
     * Applies a preset ROI to every imaging camera, and remembers it if every camera took it.
     */
    private void applyPreset(final ROIPreset preset) {
        if (applyROI(camera -> presetROI(camera, preset))) {
            model_.pluginSettings().cameraROI().remember(preset);
        }
    }

    /**
     * Returns the preset's ROI for this camera, in binned pixels.
     */
    private Rectangle presetROI(final CameraBase camera, final ROIPreset preset) {
        final Rectangle sensor = binnedSensor(camera);
        switch (preset) {
            case HALF:
                return computeCenterRectangle(sensor, 2);
            case QUARTER:
                return computeCenterRectangle(sensor, 4);
            case EIGHTH:
                return computeCenterRectangle(sensor, 8);
            default:
                return sensor;
        }
    }

    /**
     * Returns the binning of the imaging cameras, or 0 if they differ.
     */
    private int sharedBinning() {
        int shared = 0;
        for (final CameraBase camera : model_.devices().allImagingCameras().values()) {
            final int binning = CameraBase.binningOrUnknown(camera);
            if (binning == CameraBase.UNKNOWN_BINNING || (shared != 0 && binning != shared)) {
                return 0;
            }
            shared = binning;
        }
        return shared;
    }

    /**
     * Applies a per-camera ROI to every imaging camera, then checks that they still agree.
     *
     * <p>Tries every camera, then shows any failures in one message. Cameras with different frame
     * sizes can't image together.
     *
     * @param target computes the ROI to apply to a given camera, in binned pixels
     * @return true if every imaging camera took its ROI
     */
    private boolean applyROI(final Function<CameraBase, Rectangle> target) {
        final Map<String, CameraBase> cameras = model_.devices().allImagingCameras();
        if (cameras.isEmpty()) {
            model_.studio().logs().showError("No imaging camera available; check that a camera is "
                    + "assigned in the hardware configuration.");
            return false;
        }

        // compute every roi first, so one camera that can't be read doesn't stop the rest
        final Map<String, Rectangle> targets = new LinkedHashMap<>();
        final List<String> unanswered = new ArrayList<>();
        for (final Map.Entry<String, CameraBase> entry : cameras.entrySet()) {
            try {
                targets.put(entry.getKey(), target.apply(entry.getValue()));
            } catch (RuntimeException e) {
                unanswered.add(entry.getKey());
                model_.studio().logs().logError("could not compute the roi of "
                        + entry.getKey() + ": " + e.getMessage());
            }
        }
        if (cameras.entrySet().stream().allMatch(entry ->
                entry.getValue().getROI().equals(targets.get(entry.getKey())))) {
            model_.acquisitions().updateDurationLabels();
            return true; // early exit => every camera already has its ROI
        }

        final List<String> rejected = new ArrayList<>();
        // the rectangle each rejecting camera was given
        final List<String> requestedROIs = new ArrayList<>();
        final boolean changed = CameraBase.withLiveModeOff(model_.studio(), () -> {
            // any roi change clears the core's image buffer, so refuse if any camera is acquiring
            final String acquiring = model_.devices().firstAcquiringCameraName();
            if (acquiring != null) {
                model_.studio().logs().showError("The ROI cannot be changed while "
                        + acquiring + " is acquiring.");
                return false;
            }
            for (final Map.Entry<String, Rectangle> entry : targets.entrySet()) {
                if (!cameras.get(entry.getKey()).setROI(entry.getValue())) {
                    rejected.add(entry.getKey());
                    requestedROIs.add(entry.getKey() + " = " + describe(entry.getValue()));
                }
            }
            return true;
        });
        if (!changed) {
            return false;
        }

        final boolean applied = rejected.isEmpty() && unanswered.isEmpty();
        final String mismatch = CameraBase.describeFrameSizeMismatch(cameras);
        // the slice timing depends on the camera ROI
        model_.acquisitions().updateDurationLabels();
        if (applied && mismatch == null) {
            return true; // early exit => all ROIs equal
        }

        final StringBuilder message = new StringBuilder();
        if (!unanswered.isEmpty()) {
            message.append("No ROI could be computed for: ")
                    .append(String.join(", ", unanswered))
                    .append(".\n\n");
        }
        if (!rejected.isEmpty()) {
            message.append("The requested ROI was rejected by: ")
                    .append(String.join(", ", rejected))
                    .append(".\n\nRequested: ").append(String.join(", ", requestedROIs))
                    .append(".\n\nThe size can't be 0, and the offset plus the size must fit the "
                            + "sensor at the current binning.\n\n");
        }
        if (mismatch != null) {
            message.append("The imaging cameras have different frame sizes: ")
                    .append(mismatch)
                    .append(".\n\nAcquisitions that use these cameras together are blocked "
                            + "until they match.\n\n");
        }
        if (!rejected.isEmpty() || !unanswered.isEmpty()) {
            message.append("See the CoreLog for details.");
        }
        model_.studio().logs().showError(message.toString().trim());
        return applied;
    }

    /**
     * Returns this camera's sensor size in binned pixels, i.e. the largest ROI it can be given.
     *
     * <p>{@code core.setROI()} takes binned coordinates while
     * {@link CameraBase#getResolution()} deliberately reports unbinned pixels, so the sensor has to
     * be scaled down before it is used as an ROI. Skipping this made every preset out of range at
     * binning above 1: a 2400 px sensor at 2x2 binning only addresses 1200.
     */
    private Rectangle binnedSensor(final CameraBase camera) {
        final Rectangle sensor = camera.getResolution();
        final int binning = Math.max(1, camera.getBinning());
        return new Rectangle(0, 0, sensor.width / binning, sensor.height / binning);
    }

    // Returns the custom ROI set by the spinners.
    private Rectangle customROI() {
        return new Rectangle(
                spnOffsetX_.getInt(), spnOffsetY_.getInt(),
                spnWidth_.getInt(), spnHeight_.getInt()
        );
    }

    // Computes the ROI based on a scaling factor.
    private Rectangle computeCenterRectangle(final Rectangle rect, final int scale) {
        final int width = rect.width / scale;
        final int height = rect.height / scale;
        final int x = (rect.width - width) / 2;
        final int y = (rect.height - height) / 2;
        return new Rectangle(x, y, width, height);
    }

    @Override
    public void selected() {
        // the main window and the Device Property Browser can change the binning
        refreshBinning();
    }

    @Override
    public void unselected() {

    }
}
