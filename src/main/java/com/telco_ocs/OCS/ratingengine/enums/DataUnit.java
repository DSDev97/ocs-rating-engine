package com.telco_ocs.OCS.ratingengine.enums;

public enum DataUnit {
    BYTE(1L, "Byte"),
    KB(1024L, "Kilobyte"),
    MB(1024L * 1024L, "Megabyte"),
    GB(1024L * 1024L * 1024L, "Gigabyte"),
    TB(1024L * 1024L * 1024L * 1024L, "Terabyte");

    private final long bytesMultiplier;
    private final String displayName;

    DataUnit(long bytesMultiplier, String displayName) {
        this.bytesMultiplier = bytesMultiplier;
        this.displayName = displayName;
    }

    public long getBytesMultiplier() {
        return bytesMultiplier;
    }

    public String getDisplayName() {
        return displayName;
    }

    public long toBytes(long value) {
        return value * bytesMultiplier;
    }

    public double fromBytes(long bytes) {
        return (double) bytes / bytesMultiplier;
    }
}
