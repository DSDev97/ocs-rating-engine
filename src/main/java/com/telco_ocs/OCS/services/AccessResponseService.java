package com.telco_ocs.OCS.services;

import com.telco_ocs.OCS.dto.AccessResponseDto;
import com.telco_ocs.OCS.entity.AccessResponse;
import com.telco_ocs.OCS.utils.PaginationRequestDTO;
import org.springframework.data.domain.Page;

public interface AccessResponseService {

    AccessResponse saveAccessResponse(AccessResponseDto accessResponseDto);

    AccessResponse updateAccessResponse(AccessResponseDto accessResponseDto);

    AccessResponse findAccessResponsebyId(Long id);
    Page<AccessResponse> findAccessResponse(PaginationRequestDTO requestDTO);

    AccessResponse deleteAccessResponsebyId(Long id);


}
