package org.micromanager.lightsheetmanager.api.internal;

import org.micromanager.lightsheetmanager.api.ViewSettings;

import java.util.Objects;

public class DefaultViewSettings implements ViewSettings {

    private final int firstView;
    private final int numViews;

    private DefaultViewSettings(Builder builder) {
        firstView = builder.firstView;
        numViews = builder.numViews;
    }

    // Note: used by GSON library for deserialization
    private DefaultViewSettings() {
        this(new Builder());
    }

    public static Builder builder() {
        return new Builder();
    }

    public static Builder builder(ViewSettings settings) {
        Objects.requireNonNull(settings, "Cannot copy from null settings");
        return new Builder(settings);
    }

    @Override
    public Builder copyBuilder() {
        return new Builder(this);
    }

    @Override
    public int firstView() {
        return firstView;
    }

    @Override
    public int numViews() {
        return numViews;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        DefaultViewSettings other = (DefaultViewSettings) obj;
        return firstView == other.firstView && numViews == other.numViews;
    }

    @Override
    public int hashCode() {
        return Objects.hash(firstView, numViews);
    }

    @Override
    public String toString() {
        return String.format("%s[firstView=%s, numViews=%s]",
                getClass().getSimpleName(), firstView, numViews);
    }

    public static class Builder implements ViewSettings.Builder {

        private int firstView = 1;
        private int numViews = 1;

        private Builder() {
        }

        private Builder(final ViewSettings settings) {
            firstView = settings.firstView();
            numViews = settings.numViews();
        }

        @Override
        public Builder numViews(final int numViews) {
            this.numViews = numViews;
            return this;
        }

        @Override
        public Builder firstView(final int firstView) {
            this.firstView = firstView;
            return this;
        }

        @Override
        public DefaultViewSettings build() {
            return new DefaultViewSettings(this);
        }

    }

}
