package com.telco_ocs.OCS.balanceService.repository;

import com.telco_ocs.OCS.balanceService.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    Optional<Reservation> findBySessionId(String sessionId);

    List<Reservation> findByCustomerId(String customerId);

    @Query("SELECT r FROM Reservation r WHERE r.customerId = :customerId AND r.status = :status")
    List<Reservation> findByCustomerIdAndStatus(@Param("customerId") String customerId, 
                                                   @Param("status") Reservation.ReservationStatus status);

    @Query("SELECT r FROM Reservation r WHERE r.status = 'ACTIVE'")
    List<Reservation> findAllActiveReservations();
}
