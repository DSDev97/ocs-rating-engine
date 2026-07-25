package com.telco_ocs.OCS.services;


import com.telco_ocs.OCS.dto.CDRSearchDTO;
import com.telco_ocs.OCS.helper.AcctCdrSearchDTO;
import com.telco_ocs.OCS.helper.AcctShowDTO;
import org.springframework.data.domain.Page;

import com.telco_ocs.OCS.dto.PaginationDTO;
import com.telco_ocs.OCS.entity.AcctCdr;

import javax.servlet.http.HttpServletRequest;

public interface AcctCdrService {

	Page<AcctCdr> findAllAcctCdr(Integer mvnoId, PaginationDTO paginationDTO, HttpServletRequest request);
	void deleteAcctCdrById(Long id, Integer mvnoId);
	Page<AcctCdr> findAcctCrdUsingFilter(CDRSearchDTO paginationDTO, Integer mvnoId);
	AcctCdr findAcctCdrById(Long cdrId, Integer mvnoId);

   Page<AcctShowDTO> findAcctCdrByRequest(AcctCdrSearchDTO acctCdrSearchDTO , Integer mvnoId);
}
