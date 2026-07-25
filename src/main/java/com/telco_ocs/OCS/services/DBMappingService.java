package com.telco_ocs.OCS.services;

import java.util.List;

import com.telco_ocs.OCS.entity.DBMapping;
import com.telco_ocs.OCS.helper.DBMappingDto;

import javax.servlet.http.HttpServletRequest;

public interface DBMappingService {

    DBMapping saveDBMapping(DBMappingDto dbMappingDto, Integer mvnoId);

	List<DBMapping> findAllDbMappings(Integer mvnoId);

	List<DBMapping> findDBMappingByDBMappingMasterId(Long dbMappingMasterId, Integer mvnoId);

	List<DBMapping> updateDBMapping(List<DBMapping> dbMappingList, Long mappingMasterId, Integer mvnoId, HttpServletRequest request);

	void deleteDBMappingByMappingId(Long dbMappingId, Integer mvnoId);
	void deleteByMappingMasterId(Long dbMappingMasterId, Integer mvnoId);
}
