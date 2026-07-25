package com.telco_ocs.OCS.balanceService.service;

import com.telco_ocs.OCS.balanceService.dto.ReservationDTO;
import com.telco_ocs.OCS.balanceService.model.Reservation;
import com.telco_ocs.OCS.balanceService.repository.ReservationRepository;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.sessionManager.model.CallSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReservationService {

    private final ReservationRepository reservationRepository;

    @Transactional
    public ReservationDTO createReservation(String sessionId, String customerId,
                                           BigDecimal amount, Integer grantedUnits, PackageType packageType) {
        Reservation reservation = new Reservation();
        reservation.setSessionId(sessionId);
        reservation.setCustomerId(customerId);
        reservation.setGrantedUnits(grantedUnits);
        
        if (PackageType.MONETARY == packageType) {
            reservation.setReservedAmount(amount);
        } else {
            reservation.setReservedAmount(BigDecimal.ZERO);
        }
        
        reservation.setStatus(Reservation.ReservationStatus.ACTIVE);
        reservation = reservationRepository.save(reservation);
        log.info("Created reservation: session={}, type={}, amount={}, units={}", 
                sessionId, packageType, amount, grantedUnits);
        
        return toDTO(reservation);
    }

    @Transactional
    public void addReservation(CallSession session, BigDecimal amount, Integer grantedUnits, PackageType packageType) {
        Reservation reservation = reservationRepository.findBySessionId(session.getSessionId())
                .orElseThrow(() -> new RuntimeException("Reservation not found for session: " + session.getSessionId()));

        reservation.setGrantedUnits(reservation.getGrantedUnits() + grantedUnits);
        
        if (PackageType.MONETARY == packageType) {
            reservation.setReservedAmount(reservation.getReservedAmount().add(amount));
        }
        
        reservationRepository.save(reservation);
        log.info("Added reservation: session={}, type={}, amount={}, units={}", 
                session.getSessionId(), packageType, amount, grantedUnits);
    }

    @Transactional
    public ReservationDTO settleReservation(String sessionId, BigDecimal consumedAmount, Integer consumedUnits, PackageType packageType) {
        Reservation reservation = reservationRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new RuntimeException("Reservation not found for session: " + sessionId));

        if (PackageType.MONETARY == packageType) {
            BigDecimal refundAmount = reservation.getReservedAmount().subtract(consumedAmount);
            reservation.setConsumedAmount(consumedAmount);
            reservation.setRefundAmount(refundAmount);
            log.info("Settled MONETARY: session={}, consumed={}, refunded={}", 
                    sessionId, consumedAmount, refundAmount);
        } else {
            int refundUnits = reservation.getGrantedUnits() - consumedUnits;
            reservation.setRefundAmount(BigDecimal.valueOf(refundUnits));
            log.info("Settled NON_MONETARY: session={}, consumedUnits={}, refundedUnits={}", 
                    sessionId, consumedUnits, refundUnits);
        }
        
        reservation.setConsumedUnits(consumedUnits);
        reservation.setStatus(Reservation.ReservationStatus.SETTLED);
        reservation.setSettledAt(LocalDateTime.now());
        
        reservation = reservationRepository.save(reservation);
        
        return toDTO(reservation);
    }

    @Transactional
    public ReservationDTO releaseReservation(String sessionId) {
        Reservation reservation = reservationRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new RuntimeException("Reservation not found for session: " + sessionId));

        reservation.setStatus(Reservation.ReservationStatus.RELEASED);
        reservation.setSettledAt(LocalDateTime.now());
        
        reservation = reservationRepository.save(reservation);
        log.info("Released reservation for session: {}", sessionId);
        
        return toDTO(reservation);
    }

    @Transactional(readOnly = true)
    public List<ReservationDTO> getActiveReservations(String customerId) {
        return reservationRepository.findByCustomerIdAndStatus(customerId, Reservation.ReservationStatus.ACTIVE)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    private ReservationDTO toDTO(Reservation reservation) {
        return ReservationDTO.builder()
                .sessionId(reservation.getSessionId())
                .customerId(reservation.getCustomerId())
                .reservedAmount(reservation.getReservedAmount())
                .consumedAmount(reservation.getConsumedAmount())
                .grantedUnits(reservation.getGrantedUnits())
                .consumedUnits(reservation.getConsumedUnits())
                .status(reservation.getStatus())
                .build();
    }
}
