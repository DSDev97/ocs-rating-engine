package com.telco_ocs.OCS.ratingengine.constants;

import java.math.BigDecimal;

public class RatingConstants {
    private RatingConstants() {
        throw new IllegalStateException("Utility class");
    }

    public static final String QUATA_TYPE_DATA = "DATA";
    public static final String QUATA_TYPE_TIME = "TIME";
    public static final String QUATA_TYPE_SMS = "SMS";

    public static final String RATED = "RATED";
    public static final String RE_RATED = "RE_RATED";
    public static final String NEW = "NEW";
    public static final String ERROR = "ERROR";

    public static final String GB = "GB";
    public static final String MB = "MB";
    public static final String KB = "KB";
    public static final String BYTES = "BYTES";

    public static final String UPPER = "UPPER";
    public static final String LOWER = "LOWER";
    public static final String DEFAULT = "DEFAULT";

    public static final String SECOND = "SECOND";
    public static final String MINUTE = "MINUTE";
    public static final String HOUR = "HOUR";

    public static final String VALUE_1024_IN_STRING = "1024";
    public static final String GB1_TO_KB_IN_STRING = "1048576";
    public static final String GB1_TO_BYTES_IN_STRING = "1073741824";

    public static final BigDecimal SECONDS_IN_MINUTE = new BigDecimal("60");
    public static final BigDecimal SECONDS_IN_HOUR = new BigDecimal("3600");
    public static final BigDecimal MINUTES_IN_HOUR = new BigDecimal("60");

    public static final BigDecimal BYTES_IN_KB = new BigDecimal("1024");
    public static final BigDecimal BYTES_IN_MB = new BigDecimal("1048576");      // 1024 * 1024
    public static final BigDecimal BYTES_IN_GB = new BigDecimal("1073741824");   // 1024 * 1024 * 1024

    public static final double REAUTH_THRESHOLD = 0.20; // 20% remaining triggers reauth
    public static final double VOICE_SLICE_PERCENTAGE = 0.10; // 10% of original balance
    public static final int MIN_GRANTED_UNITS = 600; // 10 minutes
    public static final int MAX_GRANTED_UNITS = 3600; // 60 minutes

}
