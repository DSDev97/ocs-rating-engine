package com.telco_ocs.OCS.ratingengine.model;

import com.telco_ocs.OCS.enums.ConstraintType;
import lombok.*;
import javax.persistence.*;

@Entity
@Table(name = "tblm_voice_rate_constraints")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VoiceRateConstraint {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "rate_package_id")
    private Long ratePackageId;

    @Column(name="constraint_type", nullable = false)
    @Enumerated(EnumType.STRING)
    private ConstraintType constraintType = ConstraintType.ZONE_BASED;

    @Column(name="time_of_day_start")
    private String timeOfDayStart; // HH:mm format

    @Column(name="time_of_day_end")
    private String timeOfDayEnd;

    @Column(name="day_type")
    private String dayType; // WEEKDAY, WEEKEND, HOLIDAY

    @Column(name="special_number_pattern")
    private String specialNumberPattern; // Regex for special numbers

    @Column(name="special_number_type")
    private String specialNumberType; // TOLL_FREE, IVR, PREMIUM

    @Column(name="discount_percentage")
    private Double discountPercentage;

    @Column(name = "destination_zone")
    private String destinationZone;

    // Used for smart caching - if these change, re-rate
    @Column(name="last_rating_timestamp")
    private Long lastRatingTimestamp;

    @Column(name = "last_rating_conditions")
    private String lastRatingConditions; // Hash of conditions
}
