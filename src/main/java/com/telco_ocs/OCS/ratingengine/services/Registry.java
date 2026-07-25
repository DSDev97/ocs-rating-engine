package com.telco_ocs.OCS.ratingengine.services;

public interface Registry {
    void addValuesToRegistry();
    void clear();

    // Optional - only implement if registry supports granular updates
    default void updateItem(Object item) {
        throw new UnsupportedOperationException("Update not supported");
    }

    default void removeItem(Object key) {
        throw new UnsupportedOperationException("Remove not supported");
    }
}
