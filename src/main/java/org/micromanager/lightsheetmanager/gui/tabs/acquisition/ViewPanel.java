package org.micromanager.lightsheetmanager.gui.tabs.acquisition;

import org.micromanager.lightsheetmanager.LightSheetManager;
import org.micromanager.lightsheetmanager.gui.components.ComboBox;
import org.micromanager.lightsheetmanager.gui.components.Panel;

import javax.swing.JLabel;
import java.util.Objects;

public class ViewPanel extends Panel {

    private ComboBox<Integer> cmbNumViews_;
    private ComboBox<Integer> cmbFirstView_;

    private final LightSheetManager model_;

    public ViewPanel(final LightSheetManager model) {
        super("View Settings");
        model_ = Objects.requireNonNull(model);
        createUserInterface();
        createEventHandlers();
    }

    private void createUserInterface() {
        setMigLayout(
                "insets 10 10 10 10, fillx",
                "[grow, left] 10 [right]",
                "[]5[]"
        );

        // one entry for each imaging path
        final int numImagingPaths = model_.devices().adapter().numImagingPaths();
        final Integer[] viewOptions = new Integer[numImagingPaths];
        for (int i = 0; i < numImagingPaths; i++) {
            viewOptions[i] = i + 1;
        }

        cmbNumViews_ = new ComboBox<>(viewOptions, 1, 60, 20);
        cmbFirstView_ = new ComboBox<>(viewOptions, 1, 60, 20);

        cmbNumViews_.setToolTipText("Number of views in each volume.");
        cmbFirstView_.setToolTipText("First view to image in each volume.");

        add(new JLabel("Number of views:"), "");
        add(cmbNumViews_, "wrap");
        add(new JLabel("First view:"), "");
        add(cmbFirstView_, "");
    }

    private void createEventHandlers() {
        cmbNumViews_.registerListener(() -> {
            // TODO: set numViews in the settings
            model_.acquisitions().updateDurationLabels();
        });

        cmbFirstView_.registerListener(() -> {
            // TODO: set firstView in the settings
            model_.acquisitions().updateDurationLabels();
        });
    }
}
