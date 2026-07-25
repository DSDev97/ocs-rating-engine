package com.telco_ocs.OCS.ratingengine.registry;

import com.telco_ocs.OCS.ratingengine.model.RatePackageGroup;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupRepo;
import com.telco_ocs.OCS.ratingengine.services.Registry;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RatePackageGroupRegistry implements Registry {

    private final ConcurrentHashMap<Long, RatePackageGroup> map = new ConcurrentHashMap<>();
    private final RatePackageGroupRepo repo;

    public RatePackageGroupRegistry(RatePackageGroupRepo repo) {
        this.repo = repo;
    }


    public void addValuesToRegistry() {
        List<RatePackageGroup> all = repo.findAll();

        all.forEach(ratePackage -> {
            if(!ratePackage.getIsDeleted()) {
                map.put(ratePackage.getGroupId(), ratePackage);
            }
        });
    }

    // Granular update - update single RatePackageGroup across all groups
    @Override
    public void updateItem(Object item) {
        if (item instanceof RatePackageGroup) {
            RatePackageGroup ratePackageGroup = (RatePackageGroup) item;
            map.put(ratePackageGroup.getGroupId(), ratePackageGroup);
        }
    }

    // Granular remove - remove by RatePackageGroupId
    @Override
    public void removeItem(Object key) {
        if (key instanceof Long) {
            map.remove((Long) key);
        }
    }

    public RatePackageGroup getByRatePackageId(Long id) {
        return map.get(id);
    }

    public ConcurrentHashMap<Long, RatePackageGroup> getAll() {
        return map;
    }

    @Override
    public void clear() {
        this.map.clear();
    }
}
