package com.telco_ocs.OCS.ippool.service;

import com.telco_ocs.OCS.dto.PageableResponse;
import com.telco_ocs.OCS.dto.PaginationDTO;
import com.telco_ocs.OCS.ippool.domain.IPPool;
import com.telco_ocs.OCS.ippool.model.IPPoolDTO;

import java.util.*;

public interface IPPoolService {
    boolean duplicateVerifyAtSave(String name, List<Long> mvnoId)throws Exception;
    IPPoolDTO saveIPPool(IPPoolDTO ipPoolDTO, Long mvnoId) throws Exception;
    List<IPPoolDTO> getAllDefaultPool();
    IPPool findByPoolId(Long vlanId, Long mvnoId, boolean isDelete);
    void deleteById(Long i, Long mvnoId) throws Exception;
    PageableResponse<IPPool> getListByPageAndSize(Long mvnoId, PaginationDTO paginationDTO) ;
    List<IPPool> findAll(Long mvnoId);
    List<IPPool> findAvailableIPPools(Long mvnoId);

}
