package com.telco_ocs.OCS.ippool.service;

import com.telco_ocs.OCS.dto.PageableResponse;
import com.telco_ocs.OCS.dto.PaginationDTO;
import com.telco_ocs.OCS.ippool.domain.IPPoolAllocationDtls;
import com.telco_ocs.OCS.ippool.model.IPPoolAllocationDtlsDTO;

import java.util.List;

public interface IPPoolAllocationService {
    IPPoolAllocationDtls findByPoolId(Long poolId, Long mvnoId);
    PageableResponse<IPPoolAllocationDtlsDTO> getListByPageAndSize(PaginationDTO paginationDTO, Long poolId) ;
    List<IPPoolAllocationDtls> findAll(Long mvnoId);

    IPPoolAllocationDtls findByIPAndPoolId(Long poolId, String ipAddress);
}
