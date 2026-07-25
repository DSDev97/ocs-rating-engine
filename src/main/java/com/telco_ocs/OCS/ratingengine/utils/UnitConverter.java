package com.telco_ocs.OCS.ratingengine.utils;

import com.telco_ocs.OCS.ratingengine.constants.RatingConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

public class UnitConverter {

    private static final Logger log = LoggerFactory.getLogger(UnitConverter.class);

    public static BigDecimal convertMbToBytes(BigDecimal megabytes) {
        if (megabytes == null) {
            throw new IllegalArgumentException("Input value cannot be null");
        }

        // 1 MB = 1024 * 1024 bytes
        final BigDecimal BYTES_IN_MB = BigDecimal.valueOf(1024L * 1024L);
        return megabytes.multiply(BYTES_IN_MB);
    }

    /**
     * Convert usage to rate unit
     */
    public static BigDecimal convertToRateUnit(BigDecimal usage, String fromUnit, String toUnit) {
        if (fromUnit.equalsIgnoreCase(toUnit)) {
            return usage;
        }

        if (RatingConstants.GB.equalsIgnoreCase(fromUnit) && RatingConstants.MB.equalsIgnoreCase(toUnit)) {
            return usage.multiply(new BigDecimal(RatingConstants.VALUE_1024_IN_STRING));
        } else if (RatingConstants.MB.equalsIgnoreCase(fromUnit) && RatingConstants.GB.equalsIgnoreCase(toUnit)) {
            return usage.divide(new BigDecimal(RatingConstants.VALUE_1024_IN_STRING), 4, RoundingMode.HALF_UP);
        } else if (RatingConstants.GB.equalsIgnoreCase(fromUnit) && RatingConstants.KB.equalsIgnoreCase(toUnit)) {
            return usage.multiply(new BigDecimal(RatingConstants.GB1_TO_KB_IN_STRING)); // 1024 * 1024
        } else if (RatingConstants.KB.equalsIgnoreCase(fromUnit) && RatingConstants.GB.equalsIgnoreCase(toUnit)) {
            return usage.divide(new BigDecimal(RatingConstants.GB1_TO_KB_IN_STRING), 6, RoundingMode.HALF_UP);
        } else if (RatingConstants.GB.equalsIgnoreCase(fromUnit) && RatingConstants.BYTES.equalsIgnoreCase(toUnit)) {
            return usage.multiply(new BigDecimal(RatingConstants.GB1_TO_BYTES_IN_STRING));
        } else if (RatingConstants.BYTES.equalsIgnoreCase(fromUnit) && RatingConstants.GB.equalsIgnoreCase(toUnit)) {
            return usage.divide(new BigDecimal(RatingConstants.GB1_TO_BYTES_IN_STRING), MathContext.DECIMAL128);
        } else if (RatingConstants.BYTES.equalsIgnoreCase(fromUnit) && RatingConstants.MB.equalsIgnoreCase(toUnit)) {
            return usage.divide((RatingConstants.BYTES_IN_MB), MathContext.DECIMAL128);
        }

        log.warn("Unsupported unit conversion: {} to {}", fromUnit, toUnit);
        return usage; // Return original if conversion not supported
    }


    /**
     * Converts bytes to the specified unit (KB, MB, GB).
     *
     * @param bytes  The number of bytes to convert.
     * @param toUnit The target unit (KB, MB, GB).
     * @return Converted value in the target unit.
     */
    public static BigDecimal convertBytesToUnit(BigDecimal bytes, String toUnit) {
        if (bytes == null) return BigDecimal.ZERO;

        switch (toUnit.toUpperCase()) {
            case RatingConstants.KB:
                return bytes.divide(RatingConstants.BYTES_IN_KB, 6, RoundingMode.HALF_UP);
            case RatingConstants.MB:
                return bytes.divide(RatingConstants.BYTES_IN_MB, 6, RoundingMode.HALF_UP);
            case RatingConstants.GB:
                return bytes.divide(RatingConstants.BYTES_IN_GB, 6, RoundingMode.HALF_UP);
            case RatingConstants.BYTES:
                return bytes;
            default:
                log.warn("Unsupported byte conversion unit: {}", toUnit);
                return bytes;
        }
    }

    public static Long calculatePulses(Long usedVolume, Long pulseSize, String roundingMode) {
        if (usedVolume == 0) return 0L;

        double exactPulses = (double) usedVolume / pulseSize;

        switch (roundingMode.toUpperCase()) {
            case RatingConstants.UPPER:
                return (long) Math.ceil(exactPulses);
            case RatingConstants.LOWER:
                return (long) Math.floor(exactPulses);
            case RatingConstants.DEFAULT:
            default:
                return Math.round(exactPulses);
        }
    }

//    public static Long calculateTimePulses(BigDecimal usedVolume, BigDecimal pulseSize, String roundingMode) {
//        if (usedVolume.equals(0)) return 0L;
//
//        BigDecimal exactPulses = usedVolume.divide(pulseSize);
//
//        switch (roundingMode.toUpperCase()) {
//            case RatingConstants.UPPER:
//                return (long) Math.ceil(exactPulses.longValue());
//            case RatingConstants.LOWER:
//                return (long) Math.floor(exactPulses.longValue());
//            case RatingConstants.DEFAULT:
//            default:
//                return Math.round(exactPulses.doubleValue());
//        }
//    }

    public static long calculateTimePulses(BigDecimal usedVolume, BigDecimal pulseSize, String roundingMode) {
        if (usedVolume == null || pulseSize == null || pulseSize.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException("Invalid input: usedVolume and pulseSize must be non-null and pulseSize must be non-zero");
        }
        if (usedVolume.compareTo(BigDecimal.ZERO) == 0) return 0L;

        BigDecimal exactPulses = usedVolume.divide(pulseSize, 10, RoundingMode.HALF_UP);

        switch (roundingMode.toUpperCase()) {
            case RatingConstants.UPPER:
                return (long) Math.ceil(exactPulses.doubleValue());
            case RatingConstants.LOWER:
                return (long) Math.floor(exactPulses.doubleValue());
            case RatingConstants.DEFAULT:
            default:
                return Math.round(exactPulses.doubleValue());
        }
    }


    public static BigDecimal convertRateTimeUnit(BigDecimal duration, String fromUnit, String toUnit) {
        if (fromUnit.equalsIgnoreCase(toUnit)) {
            return duration;
        }

        if (RatingConstants.SECOND.equalsIgnoreCase(fromUnit) && RatingConstants.MINUTE.equalsIgnoreCase(toUnit)) {
            return duration.divide(RatingConstants.SECONDS_IN_MINUTE, 4, RoundingMode.HALF_UP);
        } else if (RatingConstants.MINUTE.equalsIgnoreCase(fromUnit) && RatingConstants.SECOND.equalsIgnoreCase(toUnit)) {
            return duration.multiply(RatingConstants.SECONDS_IN_MINUTE);
        } else if (RatingConstants.SECOND.equalsIgnoreCase(fromUnit) && RatingConstants.HOUR.equalsIgnoreCase(toUnit)) {
            return duration.divide(RatingConstants.SECONDS_IN_HOUR, 6, RoundingMode.HALF_UP);
        } else if (RatingConstants.HOUR.equalsIgnoreCase(fromUnit) && RatingConstants.SECOND.equalsIgnoreCase(toUnit)) {
            return duration.multiply(RatingConstants.SECONDS_IN_HOUR);
        } else if (RatingConstants.MINUTE.equalsIgnoreCase(fromUnit) && RatingConstants.HOUR.equalsIgnoreCase(toUnit)) {
            return duration.divide(RatingConstants.MINUTES_IN_HOUR, 4, RoundingMode.HALF_UP);
        } else if (RatingConstants.HOUR.equalsIgnoreCase(fromUnit) && RatingConstants.MINUTE.equalsIgnoreCase(toUnit)) {
            return duration.multiply(RatingConstants.MINUTES_IN_HOUR);
        }

        log.warn("Unsupported time unit conversion: {} to {}", fromUnit, toUnit);
        return duration; // Return original if conversion not supported
    }

    public static BigDecimal convertSecondsToTimeUnit(BigDecimal duration, String toUnit) {
        if (duration == null) return BigDecimal.ZERO;

        switch (toUnit.toUpperCase()) {
            case RatingConstants.SECOND:
                return duration;
            case RatingConstants.MINUTE:
                return duration.divide(RatingConstants.SECONDS_IN_MINUTE, 4, RoundingMode.HALF_UP);
            case RatingConstants.HOUR:
                return duration.divide(RatingConstants.SECONDS_IN_HOUR, 6, RoundingMode.HALF_UP);
            default:
                log.warn("Unsupported byte conversion unit: {}", toUnit);
                return duration;
        }
    }

}
