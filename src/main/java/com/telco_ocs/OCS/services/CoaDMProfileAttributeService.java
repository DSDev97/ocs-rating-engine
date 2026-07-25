package com.telco_ocs.OCS.services;

import com.telco_ocs.OCS.entity.CoaDMProfileAttribute;
import com.telco_ocs.OCS.helper.CoaDMProfileAttributeDto;

import java.util.List;

public interface CoaDMProfileAttributeService {
    List<CoaDMProfileAttribute> findCoaDMProfileAttributeByCoaDMProfileId(Long coaDMProfileId, Integer mvnoId);
    List<CoaDMProfileAttribute> findAllCoaDMProfileAttributes(Integer mvnoId);
    void deleteCoaDMProfileAttributeById(Long id, Integer mvnoid);
    CoaDMProfileAttribute saveCoaDMProfileAttribute(CoaDMProfileAttributeDto CoaDMProfileAttributeDto, Integer mvnoId);
    List<CoaDMProfileAttribute> updateCoaDMProfileAttribute(List<CoaDMProfileAttribute> CoaDMProfileAttribute, Integer mvnoid, Long coaDMId);
	void deleteCoaDMProfileAttributeByCoaDmProfileId(Long coaDMProfileId, Integer mvnoId);
}
