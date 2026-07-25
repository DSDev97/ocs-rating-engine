package com.telco_ocs.OCS;

import com.telco_ocs.OCS.aaa.db.DataSource;
import com.telco_ocs.OCS.aaa.snmp.SNMPCounters;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.snmp4j.smi.UdpAddress;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class TelcoOCSEnginePostStartup implements ApplicationRunner {

    @Override
    public void run(ApplicationArguments args) throws Exception {
        final Logger log = LoggerFactory.getLogger(TelcoOCSEnginePostStartup.class);


        SNMPCounters snmpCounters = new SNMPCounters();
        try {
            //init.setPropertiesInNonSpringClass();

            log.warn("***** telco-ocs OcsEngine Service Starting *****");
            DataSource.setupDataSource();
//            RadiusAAAServer radiusAAAServer = new RadiusAAAServer();
//            radiusAAAServer.startServer();
            log.warn("***** telco-ocs OcsEngine Service Started *****");

            log.warn("***** telco-ocs SNMP Starting *****");
            snmpCounters.listen(new UdpAddress("0.0.0.0/1616"));
            log.warn("***** telco-ocs SNMP Started *****");
        } catch (Exception e) {
            log.error("Error to start AAA Radius: " + e.getMessage());
            e.printStackTrace();
        }
    }

}
