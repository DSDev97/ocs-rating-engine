package com.telco_ocs.OCS.ratingengine.utils;

import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.dto.ErrorConfigCheckStatusDTO;
import com.telco_ocs.OCS.ratingengine.dto.RequestParameters;
import com.telco_ocs.OCS.ratingengine.model.ErrorConfigCheckResult;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class RegistryUtils {

    public static LocalDateTime parseDate(String str) {
        // parse from string; e.g. ISO format, or your format
        if (str == null) return null;
        LocalDate date = LocalDate.parse(str);
        return date.atStartOfDay();
    }

    public static String toStringDate(LocalDateTime dt) {
        if (dt == null) return null;
        return dt.toLocalDate().toString();
    }

    public static String convertParameterJsonToString(List<RequestParameters> params) {
        return params.parallelStream()
                .map(p -> p.getParameterField() + "=" + p.getParameterValue())
                .collect(Collectors.joining(",", "", ",")); // joiner with comma, and also a trailing comma
    }

    public static List<RequestParameters> convertParameterStringToJson(String input) {
        List<RequestParameters> result = new ArrayList<>();

        if (input == null || input.isEmpty()) {
            return result;
        }

        // Remove a trailing comma if present
        if (input.endsWith(",")) {
            input = input.substring(0, input.length() - 1);
        }

        // Split by comma to get each pair
        String[] pairs = input.split(",");

        for (String pair : pairs) {
            // For each "field=value"
            String[] parts = pair.split("=", 2); // split into max 2 parts

            if (parts.length == 2) {
                String field = parts[0];
                String value = parts[1];
                RequestParameters param = new RequestParameters(field, value);
                result.add(param);
            } else {
                // handle malformed pair if needed
                // e.g. skip, or throw an exception
                System.out.println("Ignoring malformed pair: " + pair);
            }
        }

        return result;
    }

    public static ErrorConfigCheckStatusDTO toDto(ErrorConfigCheckResult errorConfigCheckResult) {
        return ErrorConfigCheckStatusDTO.builder()
                .id(errorConfigCheckResult.getId())
                .isConfigReady(errorConfigCheckResult.getReady())
                .errorMessage(errorConfigCheckResult.getErrorMessage())
                .errorRatedRecordId(errorConfigCheckResult.getErrorRatedRecord().getErrorRatedRecordId())
                .failureData(Collections.singletonList(errorConfigCheckResult.getFailures()))
                .successData(Collections.singletonList(errorConfigCheckResult.getSuccessfulChecks()))
                .errorRateReqId(errorConfigCheckResult.getErrorRateReqId())
                .build();
    }

    /**
     * Calculate reserve amount for MONETARY package type ONLY.
     * For NON_MONETARY, this returns ZERO as units are tracked separately.
     *
     * @param grantedUnits  - seconds granted
     * @param packageType   - MONETARY or NON_MONETARY
     * @param ratePerMinute - rate per minute for MONETARY
     * @return reserved amount in currency (ZERO for NON_MONETARY)
     */
    public static BigDecimal calculateReserveAmount(int grantedUnits, PackageType packageType,
                                                    BigDecimal ratePerMinute, Boolean isNonMonetaryReserved) {
        if (isNonMonetaryReserved != null && !isNonMonetaryReserved && PackageType.NON_MONETARY == packageType) {
            return BigDecimal.valueOf(grantedUnits);
        }
        // For MONETARY: grantedUnits (seconds) * rate per minute / 60
        BigDecimal grantedMinutes = BigDecimal.valueOf(grantedUnits).divide(BigDecimal.valueOf(60), 4, RoundingMode.HALF_UP);
        return grantedMinutes.multiply(ratePerMinute).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Generic voice slice calculation for both NON_MONETARY and MONETARY balance types.
     * Slices 10% of available balance and converts to granted units in seconds.
     *
     * @param availableBalance - available balance (units for NON_MONETARY, currency for MONETARY)
     * @param packageType      - MONETARY or NON_MONETARY
     * @param ratePerMinute    - rate per minute (required for MONETARY conversion)
     * @param minGrantedUnits  - minimum granted units threshold
     * @param maxGrantedUnits  - maximum granted units threshold
     * @return granted units in seconds
     */
    public static int calculateVoiceSliceGrantedUnits(BigDecimal availableBalance, PackageType packageType,
                                                      BigDecimal ratePerMinute, int minGrantedUnits, int maxGrantedUnits) {
        if (availableBalance == null || availableBalance.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }

        if (PackageType.NON_MONETARY == packageType) {
            // For NON_MONETARY: slice 10% of available units
            int voiceSlice = availableBalance.multiply(BigDecimal.valueOf(0.10)).intValue();
            int grantedUnits = Math.min(voiceSlice, maxGrantedUnits);
            if (grantedUnits < minGrantedUnits && voiceSlice < minGrantedUnits) {
                return voiceSlice;
            }
            return grantedUnits;
        } else {
            // For MONETARY: grant fixed MIN slice, convert full available to seconds to see what wallet can cover
            int fullAffordableSeconds = convertMonetaryToSeconds(availableBalance, ratePerMinute, minGrantedUnits, maxGrantedUnits);
            // Grant whichever is smaller: fixed slice or what wallet can actually afford
            return Math.min(minGrantedUnits, fullAffordableSeconds);
        }
    }

    /**
     * Convert monetary amount to seconds based on rate per minute.
     *
     * @param monetaryAmount  - amount in currency
     * @param ratePerMinute   - rate per minute
     * @param minGrantedUnits - minimum granted units
     * @param maxGrantedUnits - maximum granted units
     * @return granted units in seconds
     */
    private static int convertMonetaryToSeconds(BigDecimal monetaryAmount, BigDecimal ratePerMinute,
                                                int minGrantedUnits, int maxGrantedUnits) {
        if (ratePerMinute == null || ratePerMinute.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        BigDecimal totalMinutes = monetaryAmount.divide(ratePerMinute, 6, RoundingMode.HALF_UP);
        int totalSeconds = totalMinutes.multiply(BigDecimal.valueOf(60)).intValue();
        return Math.min(totalSeconds, maxGrantedUnits);
    }

    // RESERVATION: Apply pulse rounding for NON_MONETARY
    public static BigDecimal calculateNonMonetaryReservation(int grantedUnits, int pulseValue,
                                                       String pulseUnit, String roundingMode) {
        // Step 1: Convert granted seconds → pulse unit
        BigDecimal grantedInPulseUnit = UnitConverter.convertSecondsToTimeUnit(
                BigDecimal.valueOf(grantedUnits), pulseUnit);

        // Step 2: Calculate number of pulses with rounding
        long pulses = UnitConverter.calculateTimePulses(
                grantedInPulseUnit,
                BigDecimal.valueOf(pulseValue),
                roundingMode);

        // Step 3: Multiply pulses back to pulse-unit quantity
        BigDecimal reservedInPulseUnit = BigDecimal.valueOf(pulses * pulseValue);

        // Step 4: Convert pulse-unit quantity BACK to seconds ← THIS WAS MISSING
        return BigDecimal.valueOf(convertToSeconds(reservedInPulseUnit.longValue(), pulseUnit));
    }

    public static long convertToSeconds(long units, String quotaUnit) {
        if (quotaUnit == null) return units;
        String unit = quotaUnit.toUpperCase().trim();
        if (unit.startsWith("MIN")) return units * 60;
        if (unit.startsWith("HOUR") || unit.startsWith("HR")) return units * 3600;
        return units;
    }
}
