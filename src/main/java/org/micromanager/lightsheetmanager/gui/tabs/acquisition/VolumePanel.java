package org.micromanager.lightsheetmanager.gui.tabs.acquisition;

import org.micromanager.lightsheetmanager.LightSheetManager;
import org.micromanager.lightsheetmanager.api.AcquisitionSettings;
import org.micromanager.lightsheetmanager.api.VolumeSettings;
import org.micromanager.lightsheetmanager.api.data.GeometryType;
import org.micromanager.lightsheetmanager.api.internal.DispimAcquisitionSettings;
import org.micromanager.lightsheetmanager.api.internal.ScapeAcquisitionSettings;
import org.micromanager.lightsheetmanager.gui.components.Panel;
import org.micromanager.lightsheetmanager.gui.components.SettingsListener;
import org.micromanager.lightsheetmanager.gui.components.Spinner;

import javax.swing.JLabel;
import java.util.Objects;

public class VolumePanel extends Panel implements SettingsListener {

    private GeometryType geometryType_;

    private Spinner spnViewDelay_;
    private Spinner spnSliceStepSize_;
    private Spinner spnNumSlices_;

    private final LightSheetManager model_;

    public VolumePanel(final LightSheetManager model) {
        super("Volume Settings");
        model_ = Objects.requireNonNull(model);
        createUserInterface();
        createEventHandlers();
        model.userSettings().addChangeListener(this);
    }

    private void createUserInterface() {
        setMigLayout(
                "insets 10 10 10 10, fillx",
                "[grow, left] 10 [right]",
                "[]5[]"
        );

        setAbsoluteSize(275, 115);

        geometryType_ = model_.devices().adapter().geometry();

        final JLabel lblViewDelay = new JLabel("Delay before view [ms]:");
        final JLabel lblSlicesPerView = new JLabel("Slices per view:");
        final JLabel lblSliceStepSize = new JLabel("Slice step size [µm]:");

        final VolumeSettings volumeSettings = model_.acquisitions().settings().volume();

        spnViewDelay_ = Spinner.createDoubleSpinner(
                volumeSettings.delayBeforeView(),
                0.0, Double.MAX_VALUE, 0.25);
        // bounded to match 1.4; unbounded entry here is what turns a typo into a galvo command
        // far outside the scanner's travel
        spnSliceStepSize_ = Spinner.createDoubleSpinner(
                volumeSettings.sliceStepSize(),
                0.0, 100.0, 0.1);
        spnNumSlices_ = Spinner.createIntegerSpinner(
                volumeSettings.slicesPerView(),
                1, 65000, 1);
        spnSliceStepSize_.setToolTipText("Distance between slices.");

        switch (geometryType_) {
            case DISPIM:
                spnViewDelay_.setToolTipText("Time to wait before the first slice of each view.");
                spnNumSlices_.setToolTipText("Number of slices in each view.");
                add(lblViewDelay, "");
                add(spnViewDelay_, "wrap");
                add(lblSlicesPerView, "");
                add(spnNumSlices_, "wrap");
                add(lblSliceStepSize, "");
                add(spnSliceStepSize_, "");
                break;
            case SCAPE:
                spnViewDelay_.setToolTipText("Time to wait before the first slice of each volume.");
                spnNumSlices_.setToolTipText("Number of slices in each volume.");
                add(new JLabel("Delay before volume [ms]:"), "");
                add(spnViewDelay_, "wrap");
                add(new JLabel("Number of slices:"), "");
                add(spnNumSlices_, "wrap");
                add(lblSliceStepSize, "");
                add(spnSliceStepSize_, "");
                break;
            default:
                break;
        }
    }

    private void createEventHandlers() {

        spnViewDelay_.registerListener(() -> {
            model_.acquisitions().settingsBuilder().volumeBuilder()
                    .delayBeforeView(spnViewDelay_.getDouble());
            model_.acquisitions().updateDurationLabels();
        });

        spnNumSlices_.registerListener(() -> {
            model_.acquisitions().settingsBuilder().volumeBuilder()
                    .slicesPerView(spnNumSlices_.getInt());
            model_.acquisitions().updateDurationLabels();
        });

        spnSliceStepSize_.registerListener(() -> {
            model_.acquisitions().settingsBuilder().volumeBuilder()
                    .sliceStepSize(spnSliceStepSize_.getDouble());
            // needed only for stage scanning b/c acceleration time related to speed
            model_.acquisitions().updateDurationLabels();
        });
    }

    @Override
    public void onSettingsChanged(final AcquisitionSettings settings) {
        if (settings instanceof ScapeAcquisitionSettings) {
            var settingsScape = (ScapeAcquisitionSettings) settings;
            spnViewDelay_.setValue(settingsScape.volume().delayBeforeView());
            spnNumSlices_.setValue(settingsScape.volume().slicesPerView());
            spnSliceStepSize_.setValue(settingsScape.volume().sliceStepSize());
        } else if (settings instanceof DispimAcquisitionSettings) {
            var settingsDispim = (DispimAcquisitionSettings) settings;
            spnViewDelay_.setValue(settingsDispim.volume().delayBeforeView());
            spnNumSlices_.setValue(settingsDispim.volume().slicesPerView());
            spnSliceStepSize_.setValue(settingsDispim.volume().sliceStepSize());
        }
    }
}
