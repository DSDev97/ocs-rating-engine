package com.telco_ocs.OCS.ratingengine.registry;

import com.telco_ocs.OCS.ratingengine.model.PulseManagement;
import com.telco_ocs.OCS.ratingengine.repos.PulsRepository;
import com.telco_ocs.OCS.ratingengine.services.Registry;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class PulsRegistry implements Registry {

    private final PulsRepository repo;
    private final ConcurrentHashMap<Long, PulseManagement> map = new ConcurrentHashMap<>();

    public PulsRegistry(PulsRepository repo) {
        this.repo = repo;
    }

    public void addValuesToRegistry() {
        List<PulseManagement> all = repo.findAll();

        all.forEach(pulse -> {
            if(!pulse.getIsDeleted()) {
                map.put(pulse.getId(), pulse);
            }
        });
    }

    // Granular update - update single Pulse record
    @Override
    public void updateItem(Object item) {
        if (item instanceof PulseManagement) {
            PulseManagement pulse = (PulseManagement) item;
            map.put(pulse.getId(), pulse);
        }
    }

    // Granular remove - remove by pulseId
    @Override
    public void removeItem(Object key) {
        if (key instanceof Long) {
            removeByPulseId((Long) key);
        }
    }

    public PulseManagement getByPulseId(Long id) {
        return map.get(id);
    }

    public void removeByPulseId(Long id) {
        map.remove(id);
    }

    public ConcurrentHashMap<Long, PulseManagement> getAll() {
        return map;
    }

    @Override
    public void clear() {
        this.map.clear();
    }
}
