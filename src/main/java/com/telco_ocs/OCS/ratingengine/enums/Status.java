package com.telco_ocs.OCS.ratingengine.enums;

public enum Status {
    ACTIVE("Active"),
    INACTIVE("Inactive"),
    SUSPENDED("Suspended"),
    DEPRECATED("Deprecated"),
    PENDING("Pending");

    private final String description;

    Status(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
