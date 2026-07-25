package com.telco_ocs.OCS.services;

import com.telco_ocs.OCS.entity.CustomerServiceMapping;
import com.telco_ocs.OCS.repository.CustomerServiceMappingRepository;
import com.telco_ocs.OCS.repository.CustomersRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerValidationService {

    private final CustomersRepository customerRepository;
    private final CustomerServiceMappingRepository customerServiceMappingRepository;

    public boolean isValidCustomer(String subscriberId) {
        return resolveCustomerId(subscriberId) == null;
    }

    public String resolveCustomerId(String subscriberId) {
        try {
            Integer customerId = Integer.parseInt(resolveCustId(subscriberId));
            Optional<String> customerStatus = customerRepository.findStatusByCustomerId(customerId);
            
            if (!customerStatus.isPresent()) {
                log.warn("Customer not found: {}", subscriberId);
                return null;
            }
            
            if (!"Active".equalsIgnoreCase(customerStatus.get())) {
                log.warn("Customer is not active: {}, status: {}", subscriberId, customerStatus.get());
                return null;
            }
            
            return String.valueOf(customerId);
        } catch (NumberFormatException e) {
            log.error("Invalid subscriber ID format: {}", subscriberId);
            return null;
        }
    }

    private String resolveCustId(String subscriberId) {
        if (subscriberId == null || subscriberId.trim().isEmpty()) {
            throw new NumberFormatException("Subscriber ID is blank");
        }

        Optional<CustomerServiceMapping> mapping =
                customerServiceMappingRepository.findFirstByImsiAndIsDeleted(subscriberId.trim(), false);

            return mapping.map(customerServiceMapping -> String.valueOf(customerServiceMapping.getCustId()))
                .orElse(subscriberId.trim());
    }
}
