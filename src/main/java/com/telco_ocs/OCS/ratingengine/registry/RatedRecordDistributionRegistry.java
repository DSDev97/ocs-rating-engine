package com.telco_ocs.OCS.ratingengine.registry;


import com.telco_ocs.OCS.ratingengine.model.RatedRecordDistribution;
import com.telco_ocs.OCS.ratingengine.repos.RatedRecordDistribuitionRepo;
import com.telco_ocs.OCS.ratingengine.services.Registry;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RatedRecordDistributionRegistry implements Registry {

    private final RatedRecordDistribuitionRepo repo;
    private final ConcurrentHashMap<Long, RatedRecordDistribution> map = new ConcurrentHashMap<>();
    @Getter
    List<RatedRecordDistribution> all = null;

    public RatedRecordDistributionRegistry(RatedRecordDistribuitionRepo repo) {
        this.repo = repo;
    }


    public void addValuesToRegistry() {
        all = repo.findByIsDeletedFalse();
//        all.forEach(ratePackage -> {
//            if(!ratePackage.getIsDeleted()) {
//                map.put(ratePackage.getId(), ratePackage);
//            }
//        });
    }

    // Granular update - update single RatedRecordDistribution record
    @Override
    public void updateItem(Object item) {
        if (item instanceof RatedRecordDistribution) {
            RatedRecordDistribution ratedRecordDistribution = (RatedRecordDistribution) item;
            map.put(ratedRecordDistribution.getId(), ratedRecordDistribution);
        }
    }

    // Granular remove - remove by RatedRecordDistributionId
    @Override
    public void removeItem(Object key) {
        if (key instanceof Long) {
            map.remove((Long) key);
        }
    }

    @Override
    public void clear() {
        this.map.clear();
    }

}
