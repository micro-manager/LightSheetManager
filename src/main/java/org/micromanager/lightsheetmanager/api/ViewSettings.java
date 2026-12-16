package org.micromanager.lightsheetmanager.api;

/**
 * View settings for microscope geometries that can image a volume from more than one view.
 */
public interface ViewSettings {

    /**
     * Returns a builder initialized with the current settings.
     *
     * @return a builder to create a modified copy of these settings
     */
    Builder copyBuilder();

    /**
     * Returns the number of views to use during an acquisition.
     *
     * @return the number of views
     */
    int numViews();

    /**
     * Returns the imaging path that the acquisition starts on.
     *
     * @return the first view
     */
    int firstView();

    interface Builder {

        /**
         * Sets the number of views to use during an acquisition.
         *
         * @param numViews the number of views
         */
        Builder numViews(final int numViews);

        /**
         * Sets the imaging path to start the acquisition with.
         *
         * @param firstView the first view
         */
        Builder firstView(final int firstView);

        /**
         * Creates an immutable instance of ViewSettings
         *
         * @return Immutable version of ViewSettings
         */
        ViewSettings build();

    }

}
