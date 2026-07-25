package com.telco_ocs.OCS.ratingengine.utils;

import com.telco_ocs.OCS.ratingengine.model.AAARecord;
import com.telco_ocs.OCS.ratingengine.model.ErrorRatedRecord;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.model.RatedRecord;
import lombok.Data;

import java.util.Objects;

@Data
public class RegexRatePackageMapping {
    private final String checkedItem;
    private final RatePackage ratePackage;

    public RegexRatePackageMapping(String checkedItem, RatePackage ratePackage) {
        this.checkedItem = checkedItem;
        this.ratePackage = ratePackage;
    }

    public boolean matches(AbstractRate record) {
        return CheckedItemMatcher.matches(checkedItem, getInstance(record));
    }

    public AbstractRate getInstance(AbstractRate rate){
        return rate instanceof AAARecord?(AAARecord) rate: rate instanceof ErrorRatedRecord? (ErrorRatedRecord) rate: (RatedRecord) rate;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RegexRatePackageMapping)) return false;
        RegexRatePackageMapping that = (RegexRatePackageMapping) o;
        return Objects.equals(checkedItem, that.checkedItem) &&
                Objects.equals(ratePackage.getId(), that.ratePackage.getId()); // use ID only
    }

    @Override
    public int hashCode() {
        return Objects.hash(checkedItem, ratePackage.getId());
    }

}
