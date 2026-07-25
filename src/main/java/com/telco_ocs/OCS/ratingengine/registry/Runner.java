package com.telco_ocs.OCS.ratingengine.registry;

import org.springframework.stereotype.Component;

@Component
public class Runner {

    public Runner(RatePackageGroupMappingRegistry mappingRegistry,
                  RatePackageGroupRegistry groupRegistry,
                  RatePackageRegistry packageRegistry, PulsRegistry pulsRegistry, RatedRecordDistributionRegistry ratedRecordDistributionRegistry) {
        mappingRegistry.addValuesToRegistry();
        groupRegistry.addValuesToRegistry();
        packageRegistry.addValuesToRegistry();
        pulsRegistry.addValuesToRegistry();
        ratedRecordDistributionRegistry.addValuesToRegistry();
    }
}
