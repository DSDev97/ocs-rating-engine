package com.telco_ocs.OCS.ratingengine.services;

import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.dto.RatePackageDTO;
import com.telco_ocs.OCS.ratingengine.enums.ServiceType;
import com.telco_ocs.OCS.ratingengine.model.PulseManagement;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.registry.RatePackageGroupMappingRegistry;
import com.telco_ocs.OCS.ratingengine.repos.PulsRepository;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

@Service("ratingEngineRatePackageService")
public class RatePackageService {

    @Autowired
    private RatePackageRepo rateRepo;

    @Autowired
    private RatePackageGroupMappingRegistry ratePackageGroupMappingRegistry;


    @Autowired
    private PulsRepository pulsRepository;

    public void saveRatePackage(RatePackageDTO ratePackageDto) {
        AtomicReference<RatePackage> savedPackage = new AtomicReference<>(null);
        try {
            Optional<RatePackage> optionalExisting = rateRepo.findById(ratePackageDto.getId());
            RatePackage existingPackage = null;
            if(optionalExisting.isPresent()) existingPackage = optionalExisting.get();
            RatePackage entityToSave = dtoTOEntity(existingPackage, ratePackageDto);
            entityToSave.setIsPulseApplied(true);
            savedPackage.set(rateRepo.save(entityToSave));
            ratePackageGroupMappingRegistry.updateRatePackageInRegistry(savedPackage.get());
        } catch (Exception e) {
            e.printStackTrace(); // Better for debugging
        }
    }

    private RatePackage dtoTOEntity(RatePackage ratePackage2,RatePackageDTO ratePackage) {
        RatePackage ratePackage1;
        if(ratePackage2==null){
        ratePackage1 = new RatePackage();
        }else {
            ratePackage1 = ratePackage2;
        }
        ratePackage1.setId(ratePackage.getId());
//        ratePackage1.setRate(ratePackage.getRate());
//        ratePackage1.setRateUnit(ratePackage.getRateUnit());
        ratePackage1.setPackageName(ratePackage.getPackageName());
        ratePackage1.setServiceType(ServiceType.valueOf(String.valueOf(ratePackage.getServiceType())));
//        ratePackage1.setRoundingMode(ratePackage.getRoundingMode());
        Long pulseManagement = ratePackage.getPulseManagement();
        Optional<PulseManagement> pulseManagement1 = pulsRepository.findById(pulseManagement);
        ratePackage1.setPulse(pulseManagement1.get());
//        ratePackage1.setEffectiveDate(ratePackage.getEffectiveDate());
//        ratePackage1.setExpiryDate(ratePackage.getExpiryDate());
        ratePackage1.setCreatedDate(ratePackage.getCreatedDate());
        ratePackage1.setModifiedDate(ratePackage.getModifiedDate());

        ratePackage1.setRatePerPulse(ratePackage.getRatePerPulse());
        ratePackage1.setRoundingMode(ratePackage.getRoundingMode());
        ratePackage1.setPackageType(PackageType.valueOf(String.valueOf((ratePackage.getPackageType()))));
        return ratePackage1;
    }

    public void updateRatePackage(RatePackageDTO dto) {
        saveRatePackage(dto);
    }

    public void deleteRatePackage(RatePackageDTO dto) {
        Optional<RatePackage> byId = rateRepo.findById(dto.getId());
        if(byId.isPresent()){
            RatePackage ratePackage = byId.get();
            ratePackage.setIsDeleted(true);
            rateRepo.save(ratePackage);
        }else {
            throw new RuntimeException("Rate package not found");
        }
    }
}
