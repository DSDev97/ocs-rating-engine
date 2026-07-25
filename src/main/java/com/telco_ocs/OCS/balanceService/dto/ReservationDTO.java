package com.telco_ocs.OCS.balanceService.dto;

import com.telco_ocs.OCS.balanceService.model.Reservation;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationDTO {
    private String sessionId;
    private String customerId;
    private BigDecimal reservedAmount; // For MONETARY only
    private BigDecimal consumedAmount; // For MONETARY only
    private Integer grantedUnits; // Units for both MONETARY and NON_MONETARY
    private Integer consumedUnits;
    private Reservation.ReservationStatus status;
}
