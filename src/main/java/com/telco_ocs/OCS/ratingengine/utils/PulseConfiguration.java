package com.telco_ocs.OCS.ratingengine.utils;

import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.model.PulseManagement;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroupMapping;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PulseConfiguration {
    private Integer pulseValue;
    private String pulseUnit;
    private String roundingMode;
    private PackageType packageType;

    public static PulseConfiguration fromMapping(RatePackageGroupMapping mapping) {
        return PulseConfiguration.builder()
                .pulseValue(mapping.getPulseValue())
                .pulseUnit(mapping.getPulseUnit())
                .roundingMode(mapping.getRoundingMode())
                .packageType(mapping.getPackageType())
                .build();
    }

    public static PulseConfiguration fromRatePackage(RatePackage ratePackage) {
        PulseManagement pulse = ratePackage.getPulse();
        return PulseConfiguration.builder()
                .pulseValue(pulse.getPulseValue().intValue())
                .pulseUnit(pulse.getPulseUnit())
                .roundingMode(ratePackage.getRoundingMode())
                .packageType(ratePackage.getPackageType())
                .build();
    }
}
