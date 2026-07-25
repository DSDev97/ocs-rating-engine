package com.telco_ocs.OCS.CronJobs;

import com.telco_ocs.OCS.aaa.constant.AAAConstant;
import com.telco_ocs.OCS.aaa.server.RadiusUtility;
import com.telco_ocs.OCS.entity.MacAddressMapping;
import com.telco_ocs.OCS.entity.SchedularAudit;
import com.telco_ocs.OCS.kafka.message.CustMacMessage;
import com.telco_ocs.OCS.repository.ClientRepository;
import com.telco_ocs.OCS.repository.FaultyMACKRepocitory;
import com.telco_ocs.OCS.repository.LiveUserRepository;
import com.telco_ocs.OCS.repository.MacAddressMappingRepository;
import com.telco_ocs.OCS.services.LiveUserService;
import com.telco_ocs.OCS.services.SchedularAuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class MacRetentionJob {

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private LiveUserRepository liveUserRepository;

    @Autowired
    private LiveUserService liverUserService;

    @Autowired
    private MacAddressMappingRepository macAddressMappingRepository;

    @Autowired
    private FaultyMACKRepocitory faultyMACKRepocitory;

    @Autowired
    private SchedularAuditService schedularAuditService;
    private Integer counter = 0;

    private static final Logger log = LoggerFactory.getLogger(MacRetentionJob.class);

    @Scheduled(cron = "${session.mac.retention.schedule}")
    public void cronJobForMacRetention() {
        SchedularAudit schedularAudit  = new SchedularAudit();
        try {
            schedularAudit.setStartTime(LocalDateTime.now());
            schedularAudit.setSchedularName(AAAConstant.SCHEDULAR_MAC_RETENTION_NAME);
            log.info(String.format("Cron job run for Mac Retention started  at: %s no of times %s", LocalDateTime.now(), ++counter));
            List<MacAddressMapping> macAddressMappingList = macAddressMappingRepository.findMappingsNotInLiveUserWithPastRetentionDate();
            List<String> macList = macAddressMappingList.stream().map(MacAddressMapping::getMacAddress).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(macAddressMappingList)) {
                log.info("Number of Mac found for Retention: " + macAddressMappingList.size());
                try {
                    CustMacMessage message = new CustMacMessage();
                    message.setMacAddressMappings(macAddressMappingList);
                    message.setBulkDelete(true);
                    RadiusUtility radiusUtility = new RadiusUtility();
                    radiusUtility.SendCustMacInfo(message);
                } catch (Exception e) {
                    log.error("Exception to send Deleted MAC data to CMS: " + e.getMessage());
                }
                macAddressMappingRepository.deleteInBatch(macAddressMappingList);
                faultyMACKRepocitory.deleteByMacIn(macList);

            } else {
                log.debug("There is no MAC for Retention..!");
            }
            schedularAudit.setEndTime(LocalDateTime.now());
            schedularAudit.setTotalCount(macAddressMappingList.size());
            schedularAudit.setStatus(AAAConstant.SCHEDULAR_STATUS_SUCCESS);
            schedularAudit.setDescription("Mac Retention Done Successfully");
            log.debug(String.format("Cron job run for Mac Retention completed at: %s no of times %s", LocalDateTime.now(), counter));
        }
        catch (Exception e){
            schedularAudit.setEndTime(LocalDateTime.now());
            schedularAudit.setStatus(AAAConstant.SCHEDULAR_STATUS_FAILURE);
            schedularAudit.setDescription(e.getMessage());
        }
        finally {
            schedularAuditService.saveEntity(schedularAudit);
        }
    }
}
