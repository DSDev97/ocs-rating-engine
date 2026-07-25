package com.telco_ocs.OCS.balanceService.constants;

import lombok.Getter;

@Getter
public enum BalanceType {
    NON_MONETARY("NON_MONETARY"),
    MONETARY("MONETARY");

    private final String value;

    BalanceType(String value) {
        this.value = value;
    }

    public static BalanceType fromString(String value) {
        for (BalanceType type : BalanceType.values()) {
            if (type.value.equalsIgnoreCase(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown balance type: " + value);
    }
}
