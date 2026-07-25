package com.telco_ocs.OCS.controller;

import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.dto.CustomerDetailsDto;
import com.telco_ocs.OCS.services.CustomerDetailsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+"/telco-ocsEngine")
public class CustomerDetailsController {

    @Autowired
    CustomerDetailsService customerDetailsService;

    @GetMapping("/GetCustomerDetails/{username}/{mvnoId}")
    public CustomerDetailsDto GetCustomerDetails(@PathVariable String username, @PathVariable("mvnoId") Integer mvnoId) {
        CustomerDetailsDto customerDetailsDto = new CustomerDetailsDto();
        try {
            customerDetailsDto = customerDetailsService.GetCustomerDetails(username , mvnoId);
            return customerDetailsDto;
        } catch (Exception e) {
            log.info("GetCustomerDetails With Response Message:{}");
            e.printStackTrace();
        }
        return customerDetailsDto;
    }

}
