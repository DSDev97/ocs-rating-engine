package com.telco_ocs.OCS.ratingengine.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.persistence.*;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "tblm_zone")
@Builder
public class Zone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "zone_id")
    private Long zoneId;

    @Column(name="zone_name", nullable = false)
    private String zoneName; // A-Circle, B-Circle, Metro

    @Column(name="prefix_pattern", nullable = false)
    private String prefixPattern; // Phone prefix patterns

    @Column(name = "zone_desc")
    private String description;

    @Column(name = "min_length")
    private Integer minLength;      // 10

    @Column(name = "max_length")
    private Integer maxLength;

    @Column(name = "is_deleted", columnDefinition = "Boolean default false", nullable = false)
    private Boolean isDeleted = false;

    /**
     * Validate if a phone number meets length requirements
     */
    public boolean isValidNumberLength(String number) {
        if (number == null) {
            return false;
        }

        int len = number.length();
        boolean valid = true;

        if (minLength != null && len < minLength) {
            valid = false;
        }
        if (maxLength != null && len > maxLength) {
            valid = false;
        }

        return valid;
    }
}
