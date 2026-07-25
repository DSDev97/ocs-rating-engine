package com.telco_ocs.OCS.ippool.service;

import com.telco_ocs.OCS.dto.PageableResponse;
import com.telco_ocs.OCS.dto.PaginationDTO;
import com.telco_ocs.OCS.ippool.domain.IPPoolAllocationDtls;
import com.telco_ocs.OCS.ippool.domain.QIPPoolAllocationDtls;
import com.telco_ocs.OCS.ippool.model.IPPoolAllocationDtlsDTO;
import com.telco_ocs.OCS.ippool.repository.IPPoolAllocationRepository;
import com.telco_ocs.OCS.repository.IPPoolMappingRepository;
import com.telco_ocs.OCS.utils.RadiusConstants;
import com.telco_ocs.OCS.utils.ValidateCrudTransactionData;
import com.querydsl.core.types.dsl.BooleanExpression;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class IPPoolAllocationServiceImpl implements IPPoolAllocationService {
    private static final Logger log = LoggerFactory.getLogger(IPPoolAllocationServiceImpl.class);
    @Autowired
    private IPPoolAllocationRepository ipPoolAllocationRepository;
    @Autowired
    private IPPoolMappingRepository ipPoolMappingRepository;

    @Override
    public IPPoolAllocationDtls findByPoolId(Long poolId, Long mvnoId) {
        try {
            if (!ValidateCrudTransactionData.validateLongTypeFieldValue(poolId))
                throw new IllegalArgumentException(RadiusConstants.BASIC_NUMERIC_MSG + "Please enter valid pool id.");
            QIPPoolAllocationDtls iPPoolAllocationDtls = QIPPoolAllocationDtls.iPPoolAllocationDtls;
            BooleanExpression boolExp = iPPoolAllocationDtls.isNotNull();

            Optional<IPPoolAllocationDtls> ipPool = ipPoolAllocationRepository.findOne(boolExp);
            if (!ipPool.isPresent()) {
                throw new IllegalArgumentException(
                        "No record found with Pool id " + poolId + " . Please enter valid pool id.");
            }

            return ipPool.get();

        } catch (RuntimeException e) {
            throw new RuntimeException(e.getMessage());
        }

    }
    @Override
    public PageableResponse<IPPoolAllocationDtlsDTO> getListByPageAndSize(PaginationDTO paginationDTO, Long poolId) {
        Page<IPPoolAllocationDtlsDTO> ipPoolPage = null;
        try {
            QIPPoolAllocationDtls qipPoolAllocationDtls = QIPPoolAllocationDtls.iPPoolAllocationDtls;

            if (paginationDTO.getPage() > 0) {
                paginationDTO.setPage(paginationDTO.getPage() - 1);
            }

            Pageable pageable = PageRequest.of(paginationDTO.getPage(), paginationDTO.getSize(), Sort.by(Sort.Direction.DESC, "lastModifiedOn"));

            ipPoolPage = ipPoolAllocationRepository.findAll(poolId, pageable);

            PageableResponse<IPPoolAllocationDtlsDTO> pageableResponse = new PageableResponse<>();
            return pageableResponse.convert(new PageImpl<>(ipPoolPage.getContent(), pageable, ipPoolPage.getTotalElements()));
        } catch (RuntimeException e) {
            throw new RuntimeException(e.getMessage());
        }
    }
    @Override
    public List<IPPoolAllocationDtls> findAll(Long poolId) {
        QIPPoolAllocationDtls qipPool = QIPPoolAllocationDtls.iPPoolAllocationDtls;
        BooleanExpression booleanExpression = qipPool.isNotNull();
        booleanExpression = booleanExpression.and(qipPool.poolId.eq(poolId));

        return (List<IPPoolAllocationDtls>) ipPoolAllocationRepository.findAll(booleanExpression);
    }

    @Override
    public IPPoolAllocationDtls findByIPAndPoolId(Long poolId, String ipAddress) {
        QIPPoolAllocationDtls qipPool = QIPPoolAllocationDtls.iPPoolAllocationDtls;
        BooleanExpression booleanExpression = qipPool.isNotNull();
        booleanExpression = booleanExpression.and(qipPool.poolId.eq(poolId)).and(qipPool.ipAddress.equalsIgnoreCase(ipAddress));

        Optional<IPPoolAllocationDtls> ipPool;
        ipPool = ipPoolAllocationRepository.findOne(booleanExpression);

        if (!ipPool.isPresent()) {
            throw new IllegalArgumentException(
                    "No record found with Pool id " + poolId + " . Please enter valid pool id.");
        }
        return ipPool.get();
    }

}
