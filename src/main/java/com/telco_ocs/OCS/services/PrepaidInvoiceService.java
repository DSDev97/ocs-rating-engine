package com.telco_ocs.OCS.services;
import com.telco_ocs.OCS.entity.Customers;
import com.telco_ocs.OCS.kafka.message.CaftoCustomerMessage;
import com.telco_ocs.OCS.repository.CustomersRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
@Service
public class PrepaidInvoiceService {
    @Autowired
    private CustomersRepository customersRepository;
    public void cafToCustomer(CaftoCustomerMessage message) {
        try {
            Customers customersCaf = customersRepository.findById(message.getCustomerId()).orElse(null);
            customersCaf.setCafApproveStatus(message.getCafApproveStatus() != null ? message.getCafApproveStatus() : null);
            customersCaf.setStatus(message.getStatus() != null ? message.getStatus() : null);
            customersCaf.setFirstActivationDate(LocalDateTime.now());
            customersRepository.save(customersCaf);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
