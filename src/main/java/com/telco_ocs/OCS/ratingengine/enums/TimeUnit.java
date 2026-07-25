package com.telco_ocs.OCS.ratingengine.enums;

public enum TimeUnit {
    SECOND(1, "Second"),
    MINUTE(60, "Minute"),
    HOUR(3600, "Hour"),
    DAY(86400, "Day"),
    MONTH(2592000, "Month"); // 30 days

    private final int secondsMultiplier;
    private final String displayName;

    TimeUnit(int secondsMultiplier, String displayName) {
        this.secondsMultiplier = secondsMultiplier;
        this.displayName = displayName;
    }

    public int getSecondsMultiplier() {
        return secondsMultiplier;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int toSeconds(int value) {
        return value * secondsMultiplier;
    }

    public double fromSeconds(int seconds) {
        return (double) seconds / secondsMultiplier;
    }
}
