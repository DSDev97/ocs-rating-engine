package com.telco_ocs.OCS.services.impl;

import com.telco_ocs.OCS.entity.CustomerTimeBasePolicyDetails;
import com.telco_ocs.OCS.kafka.message.CustomerTimeBasePolicyDetailsMessage;
import com.telco_ocs.OCS.repository.CustomerTimeBasePolicyDetailsRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class CustomerTimeBasePolicyServiceImpl {
    @Autowired
    private CustomerTimeBasePolicyDetailsRepository customerTimeBasePolicyDetailsRepository;

    public CustomerTimeBasePolicyDetails save(CustomerTimeBasePolicyDetailsMessage message){
        try {
            if (message.getData() != null) {
                CustomerTimeBasePolicyDetails customerTimeBasePolicyDetails = new CustomerTimeBasePolicyDetails(message);
                CustomerTimeBasePolicyDetails customerTimeBasePolicyDetailsSave = customerTimeBasePolicyDetailsRepository.save(customerTimeBasePolicyDetails);
                return customerTimeBasePolicyDetailsSave;
            } else {
                throw new RuntimeException("INVALID_DATA");
            }
        } catch (RuntimeException e) {
            throw new RuntimeException(e.getMessage());
        }
    }
}
