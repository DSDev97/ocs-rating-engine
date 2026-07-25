package com.telco_ocs.OCS.ratingengine.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;

public abstract class AbstractRate {

    public static Logger log = LoggerFactory.getLogger(AbstractRate.class);

    public abstract String getAcctInputGigawords();
    public abstract BigDecimal getTotalDataUsageBytes();
    public abstract void setTotalDataUsageBytes(BigDecimal totalDataUsageBytes);
    public abstract String getAcctSessionTime();
    public abstract String getAcctOutputGigawords();
}
