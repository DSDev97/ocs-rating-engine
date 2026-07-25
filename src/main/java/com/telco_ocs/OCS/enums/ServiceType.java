package com.telco_ocs.OCS.enums;

import lombok.Getter;

@Getter
public enum ServiceType {
    VOICE("VOICE"),
    DATA("DATA"),
    TIME("TIME"),
    SMS("SMS Service"),
    VIDEO("Video Call Service"),
    BUNDLE("Bundle Service"),
    MMS("MMS Service"),
    ROAMING_VOICE("Roaming Voice"),
    ROAMING_DATA("Roaming Data"),
    INTERNATIONAL("International Service");

    private final String description;

    ServiceType(String description) {
        this.description = description;
    }

}
