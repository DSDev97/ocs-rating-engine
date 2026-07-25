package com.telco_ocs.OCS.services.impl;

import com.telco_ocs.OCS.SoapApi.Dto.GenericDataDTO;
import com.telco_ocs.OCS.dto.CommonListDTO;
import com.telco_ocs.OCS.kafka.KafkaConstant;
import com.telco_ocs.OCS.kafka.KafkaMessageData;
import com.telco_ocs.OCS.kafka.KafkaMessageSender;
import com.telco_ocs.OCS.kafka.message.PulseManagementDTOMessage;
import com.telco_ocs.OCS.ratingengine.constants.TypeConstants;
import com.telco_ocs.OCS.ratingengine.dto.PulseManagementDTO;
import com.telco_ocs.OCS.ratingengine.mapper.PulseManagementMapper;
import com.telco_ocs.OCS.ratingengine.model.PulseManagement;
import com.telco_ocs.OCS.ratingengine.repos.PulsRepository;
import com.telco_ocs.OCS.utils.CustomValidationException;
import com.telco_ocs.OCS.utils.PaginationRequestDTO;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class PulseManagementService {

    @Autowired
    PulsRepository pulseManagementRepository;

    @Autowired
    PulseManagementMapper pulseManagementMapper;

    @Autowired
    private KafkaMessageSender kafkaMessageSender;


    @Autowired
    private CommonListService commonListService;

    public String getModuleNameForLog() {
        return "[PulseManagementService]";
    }

    private static final Logger logger = LoggerFactory.getLogger(PulseManagementService.class);

    public boolean duplicateVerifyAtSave(String pulseName) {
        String SUB_MODULE = getModuleNameForLog() + "[duplicateVerifyAtSave()]";
        logger.info("Module: {} - Started duplicate verification for rate package name: {}", SUB_MODULE, pulseName);
        try {
            if (pulseName == null || pulseName.trim().isEmpty()) {
                logger.debug("Module: {} - Provided rate package name is null or empty:{}", SUB_MODULE, pulseName);
                return false;
            }
            pulseName = pulseName.trim();
            int count = pulseManagementRepository.duplicateVerifyAtSave(pulseName);
            if (count != 0) {
                logger.debug("Module: {} - Duplicate check completed for rate package name: {}", SUB_MODULE, pulseName);
                return true;
            } else {
                return false;
            }
        } catch (Exception e) {
            logger.error("Module: {} - An occurred during duplicate verification for rate package name: {}, error: {}", SUB_MODULE, pulseName, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public boolean duplicateVerifyAtEdit(String pulseName, Long pulseId) throws Exception {
        String SUB_MODULE = getModuleNameForLog() + "[duplicateVerifyAtEdit()]";
        logger.info("Module: {} - Started duplicate check for RatePackage with name: {} and ID: {}", SUB_MODULE, pulseName, pulseId);
        try {
            boolean flag = false;
            if (pulseName != null) {
                pulseName = pulseName.trim();
                Integer count = pulseManagementRepository.duplicateVerifyAtSave(pulseName);
                logger.debug("Module: {} - Found records with name during initial duplicate check:{}", SUB_MODULE, pulseName);
                if (count >= 1) {
                    Integer countEdit = pulseManagementRepository.duplicateVerifyAtEdit(pulseName, pulseId);
                    logger.debug("Module: {} - Found matching records during edit duplicate check for name: {} and ID: {}", SUB_MODULE, pulseName, pulseId);
                    if (countEdit == 1) {
                        flag = true;
                    }
                } else {
                    flag = true;
                }
            }
            logger.info("Module: {} - Completed duplicate verification for RatePackage with name: {}, result: {}", SUB_MODULE, pulseName);
            return flag;
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Module: {} - An Error occurred during verifying duplicate for RatePackage with name: {}, ID: {}, error: {}", SUB_MODULE, pulseName, pulseId, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public boolean deleteVerification(Long id) throws Exception {
        String SUB_MODULE = getModuleNameForLog() + "[deleteVerification()]";
        logger.info("Module: {} - Started delete verification process for RatePackage ID: {}", SUB_MODULE, id);
        try {
            boolean flag = false;
            Integer count = pulseManagementRepository.deleteVerify(id);
            if (count == 0) {
                flag = true;
                logger.debug("Module: {} - No references found for RatePackage ID: {}", SUB_MODULE, id);
            } else {
                logger.debug("Module: {} - References found for RatePackage ID: {}", SUB_MODULE, id);
            }
            return flag;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred during delete verification for RatePackage ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public PulseManagementDTO
    savePulseManagement(PulseManagementDTO entityDTO, Long ratePackageId) {
        String SUB_MODULE = getModuleNameForLog() +  "[savePulseManagement()]";
        logger.info("Module: {} - Started processing save Pulse Management with name: {}", SUB_MODULE, entityDTO.getPulseName());
        try {
            entityDTO.setRatePackageId(ratePackageId);
            entityDTO.setCreatedDate(LocalDateTime.now());
            entityDTO.setModifiedDate(LocalDateTime.now());
            PulseManagement pulseManagement = pulseManagementMapper.convertDtoToEntity(entityDTO);
            logger.debug("Module: {} - Converted DTO to entity for package: {}", SUB_MODULE, pulseManagement.getPulseName());
            PulseManagement savePulseManagement = pulseManagementRepository.save(pulseManagement);
            PulseManagementDTO pulseManagementDTO = pulseManagementMapper.convertEntityToDto(savePulseManagement);
            PulseManagementDTOMessage message = new PulseManagementDTOMessage();
            message.setPulseId(savePulseManagement.getId());
            message.setPulseName(savePulseManagement.getPulseName());
            message.setPulseUnit(savePulseManagement.getPulseUnit());
            message.setPulseValue(savePulseManagement.getPulseValue());
            message.setCreatedBy(savePulseManagement.getCreatedBy());
            message.setCreatedDate(savePulseManagement.getCreatedDate());
            message.setModifiedBy(savePulseManagement.getModifiedBy());
            message.setModifiedDate(savePulseManagement.getModifiedDate());
            message.setIsDeleted(savePulseManagement.getIsDeleted());
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.PULSE_SAVE));


            logger.info("Module: {} - Successfully completed saving Pulse Management with name: {}", SUB_MODULE, pulseManagementDTO.getPulseName());
            return pulseManagementDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred while saving Pulse Management with name: {}, error: {}", SUB_MODULE, entityDTO.getPulseName(), e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public PulseManagementDTO updatePulseManagement(PulseManagementDTO entityDTO, Long ratePackageId) {
        String SUB_MODULE = getModuleNameForLog() +  "[savePulseManagement()]";
        logger.info("Module: {} - Started processing save Pulse Management with name: {}", SUB_MODULE, entityDTO.getPulseName());
        try {
            PulseManagementDTO getPulseManagementDTO = getPulseManagementById(ratePackageId);
            getPulseManagementDTO.setRatePackageId(ratePackageId);
            getPulseManagementDTO.setModifiedDate(LocalDateTime.now());
            getPulseManagementDTO.setPulseName(entityDTO.getPulseName());
            getPulseManagementDTO.setPulseUnit(entityDTO.getPulseUnit());
            getPulseManagementDTO.setPulseValue(entityDTO.getPulseValue());
//            getPulseManagementDTO.setRatePerPulse(entityDTO.getRatePerPulse());
//            getPulseManagementDTO.setRoundingMode(entityDTO.getRoundingMode());
            PulseManagement pulseManagement = pulseManagementMapper.convertDtoToEntity(getPulseManagementDTO);
            logger.debug("Module: {} - Converted DTO to entity for package: {}", SUB_MODULE, pulseManagement.getPulseName());
            PulseManagement savePulseManagement = pulseManagementRepository.save(pulseManagement);
            PulseManagementDTO pulseManagementDTO = pulseManagementMapper.convertEntityToDto(savePulseManagement);
            PulseManagementDTOMessage message = new PulseManagementDTOMessage();
            message.setPulseId(savePulseManagement.getId());
            message.setPulseName(savePulseManagement.getPulseName());
            message.setPulseUnit(savePulseManagement.getPulseUnit());
            message.setPulseValue(savePulseManagement.getPulseValue());
            message.setCreatedBy(savePulseManagement.getCreatedBy());
            message.setCreatedDate(savePulseManagement.getCreatedDate());
            message.setModifiedBy(savePulseManagement.getModifiedBy());
            message.setModifiedDate(savePulseManagement.getModifiedDate());
            message.setIsDeleted(savePulseManagement.getIsDeleted());
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.PULSE_UPDATE));

            logger.info("Module: {} - Successfully completed saving Pulse Management with name: {}", SUB_MODULE, pulseManagementDTO.getPulseName());
            return pulseManagementDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred while saving Pulse Management with name: {}, error: {}", SUB_MODULE, entityDTO.getPulseName(), e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public PulseManagementDTO getPulseManagementById(Long id) {
        String SUB_MODULE = getModuleNameForLog() + "[getPulseManagementByRateId()]";
        logger.info("Module: {} - Started fetching RatePackage with ID: {}", SUB_MODULE, id);
        try {
            Optional<PulseManagement> pulseManagementOptional = pulseManagementRepository.findById(id);
            if (pulseManagementOptional.isPresent()) {
                logger.debug("Module: {} - Successfully fetched RatePackage with ID: {}", SUB_MODULE, id);
                return pulseManagementMapper.convertEntityToDto(pulseManagementOptional.get());
            } else {
                logger.warn("Module: {} - RatePackage not found for ID: {}", SUB_MODULE, id);
                throw new CustomValidationException(HttpStatus.NOT_FOUND.value(), "Rate package not found by id", null);
            }
        } catch (CustomValidationException e) {
            logger.error("Module: {} - Unexpected error while fetching RatePackage ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    @Transactional
    public boolean deleteById(Long id) {
        String SUB_MODULE = getModuleNameForLog() + "[deleteByRatePackageId()]";
        logger.info("Module: {} - Started processing delete rate package with ID: {}", SUB_MODULE, id);
        try {
            PulseManagement byRatePackageId = pulseManagementRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Pulsemanagement not found with ID: " + id));
            byRatePackageId.setIsDeleted(true);
            pulseManagementRepository.save(byRatePackageId);
            logger.debug("Module: {} - Successfully deleted rate package with ID: {}", SUB_MODULE, id);
            PulseManagementDTO pulseManagementDTO = pulseManagementMapper.convertEntityToDto(byRatePackageId);
            PulseManagementDTOMessage message = new PulseManagementDTOMessage();
            message.setPulseId(pulseManagementDTO.getId());
            message.setIsDeleted(Boolean.valueOf("True"));
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.PULSE_DELETE));

            return true;
        } catch (CustomValidationException e) {
            logger.error("Module: {} - An unexpected error occurred while deleting rate package with ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public GenericDataDTO getListByPageAndSizeAndSortByAndOrderBy(PaginationRequestDTO requestDTO) {
        String SUB_MODULE = getModuleNameForLog() + "[getListByPageAndSizeAndSortByAndOrderBy()]";
        logger.info("Module: {} - Started fetching rate package list with pagination request: {}", SUB_MODULE, requestDTO);
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            String sortField = (requestDTO.getSortBy() != null && !requestDTO.getSortBy().isEmpty()) ? requestDTO.getSortBy() : "id";
            Sort.Direction direction = (requestDTO.getSortOrder() != null && requestDTO.getSortOrder() == 0) ? Sort.Direction.ASC : Sort.Direction.DESC;
            logger.debug("Module: {} - Sorting by in order:{} ", SUB_MODULE, sortField, direction);
            PageRequest pageRequest = PageRequest.of(requestDTO.getPage()-1, requestDTO.getPageSize(), Sort.by(direction, sortField));
            Page<PulseManagement> pulseManagements = pulseManagementRepository.findAllByIsDeletedFalse(pageRequest);
            List<PulseManagementDTO> pulseManagementDTOList = pulseManagements.hasContent()
                    ? pulseManagementMapper.convertEntityToDtoList(pulseManagements.getContent())
                    : Collections.emptyList();
            genericDataDTO.setDataList(pulseManagementDTOList);
            genericDataDTO.setResponseCode(pulseManagements.hasContent() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(pulseManagements.hasContent() ? "Successfully" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(pulseManagements.getTotalElements());
            genericDataDTO.setPageRecords(pulseManagements.getNumberOfElements());
            genericDataDTO.setCurrentPageNumber(pulseManagements.getNumber() + 1);
            genericDataDTO.setTotalPages(pulseManagements.getTotalPages());
            logger.info("Module: {} - Successfully fetched rate package list with Page: {}, Page Size: {}", SUB_MODULE, requestDTO.getPage(), requestDTO.getPageSize());
            return genericDataDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An occurred during fetching rate package list: {}, error:{}", SUB_MODULE, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public GenericDataDTO getAllWithOutPagination() {
        String SUB_MODULE = getModuleNameForLog() + "[getAllWithOutPagination()]";
        logger.info("Module: {} - Started processing get all rate packages without pagination:{}", SUB_MODULE);
        try {
            GenericDataDTO genericDataDTO = new GenericDataDTO();
            List<PulseManagement> pulseManagementList = pulseManagementRepository.findAll();
            List<PulseManagementDTO> pulseManagementDTOS = new ArrayList<>();
            if (!pulseManagementList.isEmpty()) {
                pulseManagementDTOS = pulseManagementMapper.convertEntityToDtoList(pulseManagementList);
                logger.debug("Module: {} - Found rate package:{}", SUB_MODULE, pulseManagementList.size());
            } else {
                logger.warn("Module: {} - No rate packages found:{}", SUB_MODULE);
            }
            genericDataDTO.setDataList(pulseManagementDTOS);
            genericDataDTO.setResponseCode(!pulseManagementList.isEmpty() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(!pulseManagementList.isEmpty() ? "Successfully" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(pulseManagementList.size());
            logger.info("Module: {} - Completed processing get all rate packages without pagination:{}", SUB_MODULE);
            return genericDataDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred during retrieving rate packages: {}, error:{}", SUB_MODULE, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public GenericDataDTO getAllWithOutPagination(String type) {
        String SUB_MODULE = getModuleNameForLog() + "[getAllWithOutPagination()]";
        logger.info("Module: {} - Started processing get all rate packages without pagination:{}", SUB_MODULE);
        try {
            GenericDataDTO genericDataDTO = new GenericDataDTO();
            List<PulseManagement> pulseManagementList = pulseManagementRepository.findAll();

            List<PulseManagement> filteredPulses = null;
            if(type.equalsIgnoreCase("DATA")){
                List<CommonListDTO> quotaTypeData = commonListService.getCommonListByType(TypeConstants.QUOTA_TYPE_DATA);

                // Extract the values into a Set for efficient lookup and case-insensitive comparison
                Set<String> validUnits = quotaTypeData.stream()
                        .map(dto -> dto.getValue().toUpperCase()) // normalize to uppercase
                        .collect(Collectors.toSet());

                // Filter pulseManagementList based on whether the pulse unit matches any of the valid units
                filteredPulses = pulseManagementList.stream()
                        .filter(en -> validUnits.contains(en.getPulseUnit().toUpperCase()))
                        .collect(Collectors.toList());
            } else if(type.equalsIgnoreCase("TIME")){
                List<CommonListDTO> quotaTypeData = commonListService.getCommonListByType(TypeConstants.QUOTA_TYPE_TIME);

                // Extract the values into a Set for efficient lookup and case-insensitive comparison
                Set<String> validUnits = quotaTypeData.stream()
                        .map(dto -> dto.getValue().toUpperCase()) // normalize to uppercase
                        .collect(Collectors.toSet());

                // Filter pulseManagementList based on whether the pulse unit matches any of the valid units
                filteredPulses = pulseManagementList.stream()
                        .filter(en -> validUnits.contains(en.getPulseUnit().toUpperCase()))
                        .collect(Collectors.toList());
            } else if(type.equalsIgnoreCase("VOICE")){
                List<CommonListDTO> quotaTypeData = commonListService.getCommonListByType(TypeConstants.QUOTA_TYPE_TIME);

                // Extract the values into a Set for efficient lookup and case-insensitive comparison
                Set<String> validUnits = quotaTypeData.stream()
                        .map(dto -> dto.getValue().toUpperCase()) // normalize to uppercase
                        .collect(Collectors.toSet());

                // Filter pulseManagementList based on whether the pulse unit matches any of the valid units
                filteredPulses = pulseManagementList.stream()
                        .filter(en -> validUnits.contains(en.getPulseUnit().toUpperCase()))
                        .collect(Collectors.toList());
            } else if(type.equalsIgnoreCase("SMS")){
                List<CommonListDTO> quotaTypeData = commonListService.getCommonListByType(TypeConstants.QUOTA_TYPE_SMS);

                // Extract the values into a Set for efficient lookup and case-insensitive comparison
                Set<String> validUnits = quotaTypeData.stream()
                        .map(dto -> dto.getValue().toUpperCase()) // normalize to uppercase
                        .collect(Collectors.toSet());

                // Filter pulseManagementList based on whether the pulse unit matches any of the valid units
                filteredPulses = pulseManagementList.stream()
                        .filter(en -> validUnits.contains(en.getPulseUnit().toUpperCase()))
                        .collect(Collectors.toList());
            }

            List<PulseManagementDTO> pulseManagementDTOS = new ArrayList<>();
            if (filteredPulses != null && !filteredPulses.isEmpty()) {
                pulseManagementDTOS = pulseManagementMapper.convertEntityToDtoList(filteredPulses);
                logger.debug("Module: {} - Found Pulses:{}", SUB_MODULE, filteredPulses.size());
            } else {
                logger.warn("Module: {} - No Pulse found.", SUB_MODULE);
            }
            genericDataDTO.setDataList(pulseManagementDTOS);
            genericDataDTO.setResponseCode(!pulseManagementList.isEmpty() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(!pulseManagementList.isEmpty() ? "Successfully" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(pulseManagementList.size());
            logger.info("Module: {} - Completed processing get all rate packages without pagination:{}", SUB_MODULE);
            return genericDataDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred during retrieving rate packages: {}, error:{}", SUB_MODULE, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public Optional<PulseManagement> getPulseById(Long pulseId){
        return pulseManagementRepository.findById(pulseId);
    }

    public GenericDataDTO searchPulseManagement(String searchTerm) {
        GenericDataDTO genericDataDTO = new GenericDataDTO();

        try {
            List<PulseManagement> allPulses = pulseManagementRepository.findAll();
            List<PulseManagement> searchResults = new ArrayList<>();

            if (searchTerm != null && !searchTerm.trim().isEmpty()) {
                String lowerSearchTerm = searchTerm.toLowerCase();

                searchResults = allPulses.stream()
                        .filter(pulse -> {

                            boolean pulseNameMatch =
                                    pulse.getPulseName() != null &&
                                            pulse.getPulseName().toLowerCase().contains(lowerSearchTerm);

                            boolean pulseUnitMatch =
                                    pulse.getPulseUnit() != null &&
                                            pulse.getPulseUnit().toLowerCase().contains(lowerSearchTerm);

                            boolean pulseValueMatch =
                                    pulse.getPulseValue() != null &&
                                            pulse.getPulseValue().toString().contains(searchTerm);

                            return pulseNameMatch || pulseUnitMatch || pulseValueMatch;
                        })
                        .collect(Collectors.toList());
            } else {
                searchResults = allPulses;
            }

            List<PulseManagementDTO> resultDTOs = new ArrayList<>();
            if (!searchResults.isEmpty()) {
                resultDTOs = pulseManagementMapper.convertEntityToDtoList(searchResults);
            }

            genericDataDTO.setDataList(resultDTOs);
            genericDataDTO.setResponseCode(!searchResults.isEmpty() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(!searchResults.isEmpty() ? "Successfully" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(searchResults.size());

            return genericDataDTO;

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

}
