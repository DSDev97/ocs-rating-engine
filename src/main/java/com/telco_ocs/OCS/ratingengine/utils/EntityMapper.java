package com.telco_ocs.OCS.ratingengine.utils;

import com.telco_ocs.OCS.entity.PostpaidPlan;
import com.telco_ocs.OCS.ratingengine.constants.RatingConstants;
import com.telco_ocs.OCS.ratingengine.dto.AAARecordMessage;
import com.telco_ocs.OCS.ratingengine.model.*;
import com.telco_ocs.OCS.ratingengine.repos.ErrorRatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.services.ErrorConfigurationCheckService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class EntityMapper {

    @Autowired
    private ErrorConfigurationCheckService errorConfigurationCheckService;

    @Autowired
    private ErrorRatedRecordRepository errorRatedRecordRepository;

    public static AAARecord convertAAARecordMessageToAAARecord(AAARecordMessage message) {
        AAARecord aaaRecord = new AAARecord();
        aaaRecord.setMessageId(message.getMessageId());
        aaaRecord.setSessionId(message.getSessionId());
        aaaRecord.setCustomerId(message.getCustomerId());
        aaaRecord.setUsername(message.getUsername());
        aaaRecord.setNasIp(message.getNasIp());
        aaaRecord.setNasPort(message.getNasPort());
        aaaRecord.setFramedIpAddress(message.getFramedIpAddress());
        aaaRecord.setMacAddress(message.getMacAddress());
        aaaRecord.setCalledStationId(message.getCalledStationId());
        aaaRecord.setCallingStationId(message.getCallingStationId());
        aaaRecord.setAcctSessionId(message.getAcctSessionId());
        aaaRecord.setAcctMultiSessionId(message.getAcctMultiSessionId());
        aaaRecord.setAcctLinkCount(message.getAcctLinkCount());
        aaaRecord.setInputOctets(message.getInputOctets());
        aaaRecord.setOutputOctets(message.getOutputOctets());
        aaaRecord.setTotalDataUsageBytes(message.getTotalDataUsageBytes());
        aaaRecord.setTotalDataUsageMB(message.getTotalDataUsageMB());
        aaaRecord.setTotalDataUsageGB(message.getTotalDataUsageGB());
        aaaRecord.setSessionStartTime(message.getSessionStartTime());
        aaaRecord.setSessionEndTime(message.getSessionEndTime());
        aaaRecord.setSessionDurationSeconds(message.getSessionDurationSeconds());
        aaaRecord.setAcctStatusType(message.getAcctStatusType());
        aaaRecord.setServiceType(message.getServiceType());
        aaaRecord.setFramedProtocol(message.getFramedProtocol());
        aaaRecord.setUserServiceType(message.getUserServiceType());
        aaaRecord.setAcctAuthentic(message.getAcctAuthentic());
        aaaRecord.setAcctTerminateCause(message.getAcctTerminateCause());
        aaaRecord.setRealm(message.getRealm());
        aaaRecord.setNasIdentifier(message.getNasIdentifier());
        aaaRecord.setNasPortType(message.getNasPortType());
        aaaRecord.setConnectInfo(message.getConnectInfo());
        aaaRecord.setAcctDelayTime(message.getAcctDelayTime());
        aaaRecord.setAcctInputOctets(message.getAcctInputOctets());
        aaaRecord.setAcctOutputOctets(message.getAcctOutputOctets());
        aaaRecord.setAcctSessionTime(message.getAcctSessionTime());
        aaaRecord.setAcctInputPackets(message.getAcctInputPackets());
        aaaRecord.setAcctOutputPackets(message.getAcctOutputPackets());
        aaaRecord.setAcctLinkCountValue(message.getAcctLinkCountValue());
        aaaRecord.setAcctMultiSessionIdValue(message.getAcctMultiSessionIdValue());
        aaaRecord.setAcctInputGigawords(message.getAcctInputGigawords());
        aaaRecord.setAcctOutputGigawords(message.getAcctOutputGigawords());
        aaaRecord.setRawAaaData(message.getRawAaaData());
        aaaRecord.setMessageTimestamp(message.getMessageTimestamp());
        aaaRecord.setSourceSystem(message.getSourceSystem());
        aaaRecord.setMessageVersion(message.getMessageVersion());
        aaaRecord.setProcessingStatus("PROCESSING");
        aaaRecord.setCprId(String.valueOf(message.getCprId()));
        return aaaRecord;
    }


    public static RatedRecord createRateRecord(AAARecord aaaRecord, PostpaidPlan postpaidPlan, RatePackage ratePackage, RatingResult ratingResult){
        RatedRecord ratedRecord = new RatedRecord();
        ratedRecord.setAaaRecordId(aaaRecord.getAaaRecordId());
        ratedRecord.setSessionId(aaaRecord.getSessionId());
        ratedRecord.setCustomerId(aaaRecord.getCustomerId());
        ratedRecord.setUsername(aaaRecord.getUsername());
        ratedRecord.setNasIp(aaaRecord.getNasIp());

//        ratedRecord.setTotalDataUsageMB(aaaRecord.getTotalDataUsageMB());
//        ratedRecord.setTotalDataUsageGB(aaaRecord.getTotalDataUsageGB());
        ratedRecord.setSessionStartTime(aaaRecord.getSessionStartTime());
        ratedRecord.setSessionEndTime(aaaRecord.getSessionEndTime());
        ratedRecord.setSessionDurationSeconds(aaaRecord.getSessionDurationSeconds());
        ratedRecord.setServiceType(aaaRecord.getServiceType());

        // Plan information
        ratedRecord.setPostpaidPlanId(postpaidPlan.getId());
        ratedRecord.setPostpaidPlanName(postpaidPlan.getName());
        ratedRecord.setPlanGroup(postpaidPlan.getPlanGroup());
        ratedRecord.setPlanType(postpaidPlan.getPlantype());

        // Rate package information
        ratedRecord.setRatePackageId(ratePackage.getId());
        ratedRecord.setRatePackageName(ratePackage.getPackageName());
//        ratedRecord.setRatePackageGroupId(mapping.getRatePackageGroup().getGroupId());
//        ratedRecord.setRatePackageGroupName(mapping.getRatePackageGroup().getGroupName());
        ratedRecord.setRatePerUnit(ratingResult.getRatePerUnit());
        ratedRecord.setRateUnit(ratePackage.getPulse().getPulseUnit());
        ratedRecord.setRoundingMode(ratePackage.getRoundingMode());

        // Charging information
//        ratedRecord.setBaseCharge(ratingResult.getBaseCharge());
        ratedRecord.setOverageCharge(ratingResult.getOverageCharge());
        ratedRecord.setTotalCharge(ratingResult.getTotalCharge());
        ratedRecord.setTaxAmount(ratingResult.getTaxAmount());
//        ratedRecord.setFinalAmount(ratingResult.getFinalAmount());

        // Usage information
        ratedRecord.setIncludedQuotaMB(ratingResult.getIncludedQuotaMB());
        ratedRecord.setIncludedQuotaGB(ratingResult.getIncludedQuotaGB());

        if(postpaidPlan.getQuotatype().equalsIgnoreCase("DATA")){
            ratedRecord.setTotalDataUsageBytes(UnitConverter.convertMbToBytes(ratingResult.getOverageUsageMB()));
        }else if(postpaidPlan.getQuotatype().equalsIgnoreCase("TIME")){
            ratedRecord.setOverageUsageTimeInSeconds(ratingResult.getOverageUsageTimeInSeconds());
        }


        ratedRecord.setUsagePercentage(ratingResult.getUsagePercentage());
        ratedRecord.setChargeblePulses(ratePackage.getConsumedPulses());

        // Status
        ratedRecord.setRatingStatus("RATED");
        ratedRecord.setRatingDate(LocalDateTime.now());
        return ratedRecord;
    }

    public static RatedRecord createReRateRecord(RatedRecord ratedRecord, PostpaidPlan postpaidPlan, RatePackage ratePackage, RatingResult ratingResult){

        // Plan information
        ratedRecord.setPostpaidPlanId(postpaidPlan.getId());
        ratedRecord.setPostpaidPlanName(postpaidPlan.getName());
        ratedRecord.setPlanGroup(postpaidPlan.getPlanGroup());
        ratedRecord.setPlanType(postpaidPlan.getPlantype());

        // Rate package information
        ratedRecord.setRatePackageId(ratePackage.getId());
        ratedRecord.setRatePackageName(ratePackage.getPackageName());
//        ratedRecord.setRatePackageGroupId(mapping.getRatePackageGroup().getGroupId());
//        ratedRecord.setRatePackageGroupName(mapping.getRatePackageGroup().getGroupName());
        ratedRecord.setRatePerUnit(ratingResult.getRatePerUnit());
        ratedRecord.setRateUnit(ratePackage.getPulse().getPulseUnit());
        ratedRecord.setRoundingMode(ratePackage.getRoundingMode());

        // Charging information
//        ratedRecord.setBaseCharge(ratingResult.getBaseCharge());
        ratedRecord.setOverageCharge(ratingResult.getOverageCharge());
        ratedRecord.setTotalCharge(ratingResult.getTotalCharge());
        ratedRecord.setTaxAmount(ratingResult.getTaxAmount());
        ratedRecord.setChargeblePulses(ratePackage.getConsumedPulses());
//        ratedRecord.setFinalAmount(ratingResult.getFinalAmount());

        // Usage information
        ratedRecord.setIncludedQuotaMB(ratingResult.getIncludedQuotaMB());
        ratedRecord.setIncludedQuotaGB(ratingResult.getIncludedQuotaGB());

        if(postpaidPlan.getQuotatype().equalsIgnoreCase("DATA")){
            ratedRecord.setTotalDataUsageBytes(UnitConverter.convertMbToBytes(ratingResult.getOverageUsageMB()));
        }else if(postpaidPlan.getQuotatype().equalsIgnoreCase("TIME")){
            ratedRecord.setOverageUsageTimeInSeconds(ratingResult.getOverageUsageTimeInSeconds());
        }


        ratedRecord.setUsagePercentage(ratingResult.getUsagePercentage());

        if(!ratedRecord.getReRateStatus().equalsIgnoreCase(RatingConstants.RE_RATED)) ratedRecord.setReRateStatus(RatingConstants.RE_RATED);
        ratedRecord.setModifiedDate(LocalDateTime.now());
        return ratedRecord;
    }


    /**
     * Create error rated record
     */
    public void createErrorRatedRecord(AAARecord aaaRecord, String checkpoint, String errorMessage) {
        ErrorRatedRecord errorRatedRecord = new ErrorRatedRecord();
        errorRatedRecord.setAaaRecordId(aaaRecord.getAaaRecordId());
        errorRatedRecord.setCprId(aaaRecord.getCprId());
        errorRatedRecord.setSessionId(aaaRecord.getSessionId());
        errorRatedRecord.setCustomerId(aaaRecord.getCustomerId());
        errorRatedRecord.setUsername(aaaRecord.getUsername());
        errorRatedRecord.setNasIp(aaaRecord.getNasIp());
        errorRatedRecord.setTotalDataUsageBytes(aaaRecord.getTotalDataUsageBytes());
        errorRatedRecord.setSessionStartTime(aaaRecord.getSessionStartTime());
        errorRatedRecord.setSessionEndTime(aaaRecord.getSessionEndTime());
        errorRatedRecord.setOverageUsageTimeInSeconds(aaaRecord.getAcctSessionTime());
        errorRatedRecord.setSessionDurationSeconds(aaaRecord.getSessionDurationSeconds());
        errorRatedRecord.setServiceType(aaaRecord.getServiceType());
        errorRatedRecord.setStatus(RatingConstants.ERROR);
        errorRatedRecord.setErrorMessage(errorMessage);
        errorRatedRecord.setErrorRatedDate(LocalDateTime.now());
        errorRatedRecord = errorRatedRecordRepository.save(errorRatedRecord);

        //Saving Error Config Result based on Saved Error Rated Record...
        //ErrorConfigurationCheckService.ConfigCheckResult result = errorConfigurationCheckService.checkConfiguration(errorRatedRecord);
        ErrorConfigurationCheckService.ConfigCheckResult result = new ErrorConfigurationCheckService.ConfigCheckResult();
        result.setErrorRatedRecord(errorRatedRecord);
        result.setOriginalError(errorMessage);
        result.addFailure(checkpoint, errorMessage);
        result.setReady(false);
        errorConfigurationCheckService.createOrUpdateErrorConfigCheckResult(result, null);
    }

}
