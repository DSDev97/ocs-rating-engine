package com.telco_ocs.OCS.ratingengine.registry;

import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageRepo;
import com.telco_ocs.OCS.ratingengine.services.Registry;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RatePackageRegistry implements Registry {

    private final ConcurrentHashMap<Long, RatePackage> map = new ConcurrentHashMap<>();
    private final RatePackageRepo repo;

    public RatePackageRegistry(RatePackageRepo repo) {
        this.repo = repo;
    }

    public void addValuesToRegistry() {
        List<RatePackage> all = repo.findAll();
        all.forEach(ratePackage -> {
            if(!ratePackage.getIsDeleted()) {
                map.put(ratePackage.getId(), ratePackage);
            }
        });
    }

    // Granular update - update single RatePackage record
    @Override
    public void updateItem(Object item) {
        if (item instanceof RatePackage) {
            RatePackage ratePackage = (RatePackage) item;
            map.put(ratePackage.getId(), ratePackage);
        }
    }

    // Granular remove - remove by RatePackageId
    @Override
    public void removeItem(Object key) {
        if (key instanceof Long) {
            map.remove((Long) key);
        }
    }

    public RatePackage getByPackageName(Long id) {
        return map.get(id);
    }

    public ConcurrentHashMap<Long, RatePackage> getAll() {
        return map;
    }

    @Override
    public void clear() {
        this.map.clear();
    }
}
