package com.telco_ocs.OCS.services;

import com.telco_ocs.OCS.helper.RequestDto;
import org.springframework.data.domain.Page;

import com.telco_ocs.OCS.dto.PaginationDTO;
import com.telco_ocs.OCS.entity.AuthResponse;

import javax.servlet.http.HttpServletRequest;

public interface AuthResponseService {
	
	Page<AuthResponse> findAllAuthResponse(Integer mvnoId, PaginationDTO paginationDTO, RequestDto requestDto, HttpServletRequest request);
	void deleteAuthResponseById(Long id, Integer mvnoId);
	Page<AuthResponse> findAuthResponseByUserName(PaginationDTO paginationDTO ,String userName, Integer mvnoId);
}
