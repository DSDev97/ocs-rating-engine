package com.telco_ocs.OCS.ippool.service;


import com.telco_ocs.OCS.ippool.domain.IPPoolAllocationDtls;
import com.telco_ocs.OCS.ippool.repository.IPPoolAllocationRepository;

import java.util.List;

public class IpPoolThread implements Runnable{

    private List<IPPoolAllocationDtls> ipPoolDtlsList;
    private IPPoolAllocationRepository ipPoolDtlsRepository;

    public IpPoolThread(List<IPPoolAllocationDtls> ipPoolDtlsList, IPPoolAllocationRepository ipPoolDtlsRepository)
    {
        this.ipPoolDtlsList =ipPoolDtlsList;
        this.ipPoolDtlsRepository=ipPoolDtlsRepository;
    }

    @Override
    public void run() {
        ipPoolDtlsRepository.saveAll(ipPoolDtlsList);
    }
}
