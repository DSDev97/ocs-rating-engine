package com.telco_ocs.OCS.services;


import com.telco_ocs.OCS.entity.ConfigurationService;
import com.telco_ocs.OCS.kafka.message.SaveClientServMessge;

public interface ConfigurationServices {

    void addUpdateConfiguration(SaveClientServMessge message);

    ConfigurationService addConfigurationService(SaveClientServMessge message);

    ConfigurationService updateConfigurationService(SaveClientServMessge message, ConfigurationService configurationService);
}
