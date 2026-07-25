package com.telco_ocs.OCS.balanceService.controller;

import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.balanceService.dto.ReservationDTO;
import com.telco_ocs.OCS.balanceService.service.ReservationService;
import com.telco_ocs.OCS.enums.PackageType;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+"/api/reservation")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping("/create")
    public ResponseEntity<ReservationDTO> createReservation(@RequestParam String sessionId,
                                                            @RequestParam String customerId,
                                                            @RequestParam BigDecimal amount,
                                                            @RequestParam Integer grantedUnits, @RequestParam String packageType) {
        return ResponseEntity.ok(reservationService.createReservation(sessionId, customerId, amount, grantedUnits, PackageType.valueOf(packageType)));
    }

    @PostMapping("/{sessionId}/settle")
    public ResponseEntity<ReservationDTO> settleReservation(@PathVariable String sessionId,
                                                            @RequestParam BigDecimal consumedAmount,
                                                            @RequestParam Integer consumedUnits, @RequestParam String packageType) {
        return ResponseEntity.ok(reservationService.settleReservation(sessionId, consumedAmount, consumedUnits, PackageType.valueOf(packageType)));
    }

    @PostMapping("/{sessionId}/release")
    public ResponseEntity<ReservationDTO> releaseReservation(@PathVariable String sessionId) {
        return ResponseEntity.ok(reservationService.releaseReservation(sessionId));
    }

    @GetMapping("/active/{customerId}")
    public ResponseEntity<List<ReservationDTO>> getActiveReservations(@PathVariable String customerId) {
        return ResponseEntity.ok(reservationService.getActiveReservations(customerId));
    }
}
