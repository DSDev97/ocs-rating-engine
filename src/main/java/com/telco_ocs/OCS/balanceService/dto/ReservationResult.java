package com.telco_ocs.OCS.balanceService.dto;

import com.telco_ocs.OCS.balanceService.constants.BalanceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationResult {

    public enum Status {
        SUCCESS,
        PARTIAL_SUCCESS,
        FAILURE,
        INSUFFICIENT_BALANCE
    }

    private Status status;
    private BigDecimal reservedAmount;
    private BigDecimal reservedUnits;
    private BigDecimal availableAmount;
    private String message;
    private String fallbackReason;
    private BalanceType balanceTypeUsed;

    // Factory methods for different scenarios
    public static ReservationResult success(BigDecimal amount, BigDecimal units) {
        return ReservationResult.builder()
                .status(Status.SUCCESS)
                .reservedAmount(amount)
                .reservedUnits(units)
                .message("Reservation successful")
                .build();
    }

    public static ReservationResult success(BigDecimal amount, BalanceType type) {
        return ReservationResult.builder()
                .status(Status.SUCCESS)
                .reservedAmount(amount)
                .balanceTypeUsed(type)
                .message("Reservation successful using " + type)
                .build();
    }

    public static ReservationResult partialSuccess(BigDecimal amount, String reason) {
        return ReservationResult.builder()
                .status(Status.PARTIAL_SUCCESS)
                .reservedAmount(amount)
                .message("Partial reservation: " + reason)
                .build();
    }

    public static ReservationResult failure(String message, BigDecimal availableAmount) {
        return ReservationResult.builder()
                .status(Status.FAILURE)
                .availableAmount(availableAmount)
                .message(message)
                .build();
    }

    public static ReservationResult insufficientBalance(String message, BigDecimal availableAmount) {
        return ReservationResult.builder()
                .status(Status.INSUFFICIENT_BALANCE)
                .availableAmount(availableAmount)
                .message(message)
                .build();
    }

    // Convenience methods
    public boolean isSuccess() {
        return status == Status.SUCCESS || status == Status.PARTIAL_SUCCESS;
    }

    public boolean isCompleteFailure() {
        return status == Status.FAILURE;
    }

    public boolean hasPartialAmount() {
        return reservedAmount != null && reservedAmount.compareTo(BigDecimal.ZERO) > 0;
    }
}
