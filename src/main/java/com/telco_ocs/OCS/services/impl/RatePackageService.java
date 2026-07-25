package com.telco_ocs.OCS.services.impl;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.telco_ocs.OCS.SoapApi.Dto.GenericDataDTO;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.kafka.KafkaConstant;
import com.telco_ocs.OCS.kafka.KafkaMessageData;
import com.telco_ocs.OCS.kafka.KafkaMessageSender;
import com.telco_ocs.OCS.kafka.message.RatePackageDTOMessage;
import com.telco_ocs.OCS.ratingengine.dto.PulseManagementDTO;
import com.telco_ocs.OCS.ratingengine.dto.RatePackageDTO;
import com.telco_ocs.OCS.ratingengine.enums.ServiceType;
import com.telco_ocs.OCS.ratingengine.mapper.RatePackageMapper;
import com.telco_ocs.OCS.ratingengine.model.PulseManagement;
import com.telco_ocs.OCS.ratingengine.model.QRatePackage;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupMappingRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageRepo;
import com.telco_ocs.OCS.utils.CustomValidationException;
import com.telco_ocs.OCS.utils.GenericSearchModel;
import com.telco_ocs.OCS.utils.PaginationRequestDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityNotFoundException;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.*;

/**
 * The type Rate package service.
 */
@Service
public class RatePackageService {

    /**
     * Gets module name for log.
     * @return the module name for log
     */
    public String getModuleNameForLog() {
        return "[RatePackageService]";
    }


    @Autowired
    private RatePackageRepo ratePackageRepository;

    @Autowired
    PulseManagementService pulseManagementService;

    @Autowired
    private RatePackageMapper ratePackageMapper;
    
    @Autowired
    private KafkaMessageSender kafkaMessageSender;


    @Autowired
    RatePackageGroupMappingRepo ratePackageGroupMappingRepository;

    private static final Logger logger = LoggerFactory.getLogger(RatePackageService.class);

    /**
     * Gets list by page and size and sort by and order by.
     * @param requestDTO the request dto
     * @return the list by page and size and sort by and order by
     */
    public GenericDataDTO getListByPageAndSizeAndSortByAndOrderBy(PaginationRequestDTO requestDTO) {
        String SUB_MODULE = getModuleNameForLog() + "[getListByPageAndSizeAndSortByAndOrderBy()]";
        logger.info("Module: {} - Started fetching rate package list with pagination request: {}", SUB_MODULE, requestDTO);
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            String sortField = (requestDTO.getSortBy() != null && !requestDTO.getSortBy().isEmpty()) ? requestDTO.getSortBy() : "id";
            Sort.Direction direction = (requestDTO.getSortOrder() != null && requestDTO.getSortOrder() == 0) ? Sort.Direction.ASC : Sort.Direction.DESC;
            logger.debug("Module: {} - Sorting by in order:{} ", SUB_MODULE, sortField, direction);
            PageRequest pageRequest = PageRequest.of(requestDTO.getPage()-1     , requestDTO.getPageSize(), Sort.by(direction, sortField));
            Page<RatePackage> ratePackagePage = ratePackageRepository.findAllByIsDeletedFalse(pageRequest);
            List<RatePackageDTO> ratePackageDTOList = ratePackagePage.hasContent()
                    ? ratePackageMapper.convertEntityToDtoList(ratePackagePage.getContent())
                    : Collections.emptyList();
            if (!ratePackageDTOList.isEmpty()) {
                ratePackageDTOList.forEach(ratePackageDTO -> {
                    PulseManagementDTO pulseManagementByRateId = pulseManagementService.getPulseManagementById(ratePackageDTO.getPulseId());
                    ratePackageDTO.setPulseId(pulseManagementByRateId.getId());
                    ratePackageDTO.setPulseName(pulseManagementByRateId.getPulseName());
                });
            }
            genericDataDTO.setDataList(ratePackageDTOList);
            genericDataDTO.setResponseCode(ratePackagePage.hasContent() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(ratePackagePage.hasContent() ? "Successfully" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(ratePackagePage.getTotalElements());
            genericDataDTO.setPageRecords(ratePackagePage.getNumberOfElements());
            genericDataDTO.setCurrentPageNumber(ratePackagePage.getNumber() + 1);
            genericDataDTO.setTotalPages(ratePackagePage.getTotalPages());
            logger.info("Module: {} - Successfully fetched rate package list with Page: {}, Page Size: {}", SUB_MODULE, requestDTO.getPage(), requestDTO.getPageSize());
            return genericDataDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An occurred during fetching rate package list: {}, error:{}", SUB_MODULE, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }


    /**
     * Duplicate verify at save boolean.
     * @param packageName the package name
     * @return the boolean
     */
    public boolean duplicateVerifyAtSave(String packageName) {
        String SUB_MODULE = getModuleNameForLog() + "[duplicateVerifyAtSave()]";
        logger.info("Module: {} - Started duplicate verification for rate package name: {}", SUB_MODULE, packageName);
        try {
            if (packageName == null || packageName.trim().isEmpty()) {
                logger.debug("Module: {} - Provided rate package name is null or empty:{}", SUB_MODULE, packageName);
                return false;
            }
            packageName = packageName.trim();
            int count = ratePackageRepository.duplicateVerifyAtSave(packageName);
            if (count != 0) {
                logger.debug("Module: {} - Duplicate check completed for rate package name: {}", SUB_MODULE, packageName);
                return true;
            } else {
                return false;
            }
        } catch (Exception e) {
            logger.error("Module: {} - An occurred during duplicate verification for rate package name: {}, error: {}", SUB_MODULE, packageName, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }


    /**
     * Search rate package generic data dto.
     * @param page the page
     * @param pageSize the page size
     * @param sortOrder the sort order
     * @param sortBy the sort by
     * @param searchModel the search model
     * @return the generic data dto
     */
    public GenericDataDTO searchRatePackage(Integer page, Integer pageSize, Integer sortOrder, String sortBy, GenericSearchModel searchModel) {
        String SUB_MODULE = getModuleNameForLog() + " [search()] ";
        logger.info("Module: {} - Started processing search for rate packages with filter: {}", SUB_MODULE);
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            QRatePackage qRatePackage = QRatePackage.ratePackage;
            Pageable pageable = createPageRequest(page, pageSize);
            BooleanExpression predicate = qRatePackage.isNotNull().and(qRatePackage.isDeleted.eq(false));
            if (searchModel != null) {
                if (searchModel.getFilterValue() != null && !searchModel.getFilterValue().trim().isEmpty()) {
                    predicate = predicate.and(qRatePackage.packageName.containsIgnoreCase(searchModel.getFilterValue().trim()));
                    logger.debug("Module: {} - Filter applied on package name with value: {}", SUB_MODULE, searchModel.getFilterValue().trim());
                }
            }
            Page<RatePackage> ratePackagePage = ratePackageRepository.findAll(predicate, pageable);
            List<RatePackageDTO> ratePackageDTOList = ratePackagePage.hasContent()
                    ? ratePackageMapper.convertEntityToDtoList(ratePackagePage.getContent())
                    : Collections.emptyList();
            if (!ratePackageDTOList.isEmpty()) {
                ratePackageDTOList.forEach(ratePackageDTO -> {
                    PulseManagementDTO pulseManagementByRateId = pulseManagementService.getPulseManagementById(ratePackageDTO.getPulseId());
                    ratePackageDTO.setPulseId(pulseManagementByRateId.getId());
                    ratePackageDTO.setPulseName(pulseManagementByRateId.getPulseName());
                });
            }
            genericDataDTO.setDataList(ratePackageDTOList);
            genericDataDTO.setResponseCode(ratePackagePage.hasContent() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(ratePackagePage.hasContent() ? "Successful" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(ratePackagePage.getTotalElements());
            genericDataDTO.setPageRecords(ratePackagePage.getNumberOfElements());
            genericDataDTO.setCurrentPageNumber(ratePackagePage.getNumber() + 1);
            genericDataDTO.setTotalPages(ratePackagePage.getTotalPages());
            logger.info("Module: {} - Search rate packge completed with filter:{} ", SUB_MODULE);
            return genericDataDTO;
        } catch (Exception ex) {
            logger.error("Module: {} - An error occurred during rate package search:{} ,error: {}", SUB_MODULE, ex.getMessage(), ex);
        }
        return null;
    }

    /**
     * Create page request page request.
     * @param page the page
     * @param size the size
     * @return the page request
     */
    public static PageRequest createPageRequest(int page, int size) {
        return PageRequest.of(page, size, Sort.by("id").descending());
    }

    /**
     * Duplicate verify at edit boolean.
     * @param ratePackageName the rate package name
     * @param ratePackageId the rate package id
     * @return the boolean
     * @throws Exception the exception
     */
    public boolean duplicateVerifyAtEdit(String ratePackageName, Long ratePackageId) throws Exception {
        String SUB_MODULE = getModuleNameForLog() + "[duplicateVerifyAtEdit()]";
        logger.info("Module: {} - Started duplicate check for RatePackage with name: {} and ID: {}", SUB_MODULE, ratePackageName, ratePackageId);
        try {
            boolean flag = false;
            if (ratePackageName != null) {
                ratePackageName = ratePackageName.trim();
                Integer count = ratePackageRepository.duplicateVerifyAtSave(ratePackageName);
                logger.debug("Module: {} - Found records with name during initial duplicate check:{}", SUB_MODULE, ratePackageName);
                if (count >= 1) {
                    Integer countEdit = ratePackageRepository.duplicateVerifyAtEdit(ratePackageName, ratePackageId);
                    logger.debug("Module: {} - Found matching records during edit duplicate check for name: {} and ID: {}", SUB_MODULE, ratePackageName, ratePackageId);
                    if (countEdit == 1) {
                        flag = true;
                    }
                } else {
                    flag = true;
                }
            }
            logger.info("Module: {} - Completed duplicate verification for RatePackage with name: {}, result: {}", SUB_MODULE, ratePackageName);
            return flag;
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Module: {} - An Error occurred during verifying duplicate for RatePackage with name: {}, ID: {}, error: {}", SUB_MODULE, ratePackageName, ratePackageId, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }


    /**
     * Gets .
     * @param id the id
     * @return the
     */
    public String getid(Long id) {
        String SUB_MODULE = getModuleNameForLog() + "[gerid()]";
        logger.info("Module: {} - Started fetching RatePackage with ID: {}", SUB_MODULE, id);
        try {
            Optional<RatePackage> ratePackageOpt = ratePackageRepository.findById(id);
            if (ratePackageOpt.isPresent()) {
                return ratePackageOpt.get().getPackageName(); // assuming `packageName` is the name field
            } else {
                throw new EntityNotFoundException("RatePackage not found with id: " + id);
            }
        } catch (EntityNotFoundException e) {
            logger.error("Module: {} - Entity not found while retrieving RatePackage with ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    /**
     * Delete verification boolean.
     * @param id the id
     * @return the boolean
     * @throws Exception the exception
     */
    public boolean deleteVerification(Long id) throws Exception {
        String SUB_MODULE = getModuleNameForLog() + "[deleteVerification()]";
        logger.info("Module: {} - Started delete verification process for RatePackage ID: {}", SUB_MODULE, id);
        try {
            boolean flag = false;
            Integer count = ratePackageRepository.deleteVerify(id);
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


    /**
     * Save rate package rate package dto.
     * @param entityDTO the entity dto
     * @return the rate package dto
     */
    @Transactional
    public RatePackageDTO saveRatePackage(@Valid RatePackageDTO entityDTO) {
        String SUB_MODULE = getModuleNameForLog() + "[saveRatePackage()]";
        logger.info("Module: {} - Started processing save RatePackage with name: {}", SUB_MODULE, entityDTO.getPackageName());
        try {
            entityDTO.setCreatedDate(LocalDateTime.now());
            entityDTO.setModifiedDate(LocalDateTime.now());
            RatePackage ratePackage = ratePackageMapper.convertDtoToEntity(entityDTO);
            logger.debug("Module: {} - Converted DTO to entity for package: {}", SUB_MODULE, ratePackage.getPackageName());
            Optional<PulseManagement> pulse = pulseManagementService.getPulseById(entityDTO.getPulseId());
            if (!pulse.isPresent()) {
                throw new RuntimeException("pulse not found with given PulseId:  "+ entityDTO.getPulseId());
            }
            ratePackage.setPulse(pulse.get());
            RatePackage saveRatePackage = ratePackageRepository.save(ratePackage);
//            PulseManagementDTO pulseManagementDTO = pulseManagementService.savePulseManagement(entityDTO.getPulseManagementDTO(), saveRatePackage.getId());
//            pulseManagementDTO.setRatePackageId(ratePackage.getId());
            RatePackageDTO ratePackageDTO = ratePackageMapper.convertEntityToDto(saveRatePackage);

            RatePackageDTOMessage message = new RatePackageDTOMessage();
            message.setRatePackageId(saveRatePackage.getId());
            message.setPackageName(saveRatePackage.getPackageName());
            message.setPackageType(saveRatePackage.getPackageType());
            message.setServiceType(saveRatePackage.getServiceType());
            message.setCreatedDate(saveRatePackage.getCreatedDate());
            message.setModifiedBy(saveRatePackage.getModifiedBy());
            message.setModifiedDate(saveRatePackage.getModifiedDate());
            message.setIsDeleted(saveRatePackage.getIsDeleted());
            message.setIsPulseApplied(saveRatePackage.getIsPulseApplied());
            message.setPulseId(saveRatePackage.getPulse().getId());
            message.setRatePerPulse(saveRatePackage.getRatePerPulse());
            message.setRoundingMode(saveRatePackage.getRoundingMode());
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.RATE_PACKAGE_SAVE));

//            ratePackageDTO.setPulseManagementDTO(pulseManagementDTO);
            logger.info("Module: {} - Successfully completed saving RatePackage with name: {}", SUB_MODULE, ratePackageDTO.getPackageName());
            return ratePackageDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred while saving RatePackage with name: {}, error: {}", SUB_MODULE, entityDTO.getPackageName(), e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    /**
     * Gets rate package by id.
     * @param ratePackageId the rate package id
     * @return the rate package by id
     */
    public RatePackageDTO getRatePackageById(Long ratePackageId) {
        String SUB_MODULE = getModuleNameForLog() + "[getRatePackageById()]";
        logger.info("Module: {} - Started fetching RatePackage with ID: {}", SUB_MODULE, ratePackageId);
        try {
            Optional<RatePackage> ratePackageOptional = ratePackageRepository.findById(ratePackageId);
            if (ratePackageOptional.isPresent()) {
                logger.debug("Module: {} - Successfully fetched RatePackage with ID: {}", SUB_MODULE, ratePackageId);
                RatePackageDTO packageDTO = ratePackageMapper.convertEntityToDto(ratePackageOptional.get());
                PulseManagementDTO pulseManagementByRateId = pulseManagementService.getPulseManagementById(packageDTO.getPulseId());
                packageDTO.setPulseId(pulseManagementByRateId.getId());
                return packageDTO;
            } else {
                logger.warn("Module: {} - RatePackage not found for ID: {}", SUB_MODULE, ratePackageId);
                throw new CustomValidationException(HttpStatus.NOT_FOUND.value(), "Rate package not found by id", null);
            }
        } catch (CustomValidationException e) {
            logger.error("Module: {} - Unexpected error while fetching RatePackage ID: {}, error: {}", SUB_MODULE, ratePackageId, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    /**
     * Update rate package rate package dto.
     * @param dto the dto
     * @param id the id
     * @return the rate package dto
     */
    public RatePackageDTO updateRatePackage(RatePackageDTO dto, Long id) {
        String SUB_MODULE = getModuleNameForLog() + "[updateRatePackage()]";
        logger.info("Module: {} - Starting update process for Rate Package with ID: {}", SUB_MODULE, id);
        try {
            Optional<RatePackage> optionalRatePackage = ratePackageRepository.findById(id);
            if (!optionalRatePackage.isPresent()) {
                logger.debug("Module: {} - Rate Package not found with ID: {}", SUB_MODULE, id);
                throw new CustomValidationException(HttpStatus.NOT_ACCEPTABLE.value(), "Rate Package is not found by id: " + id, null);
            }
            RatePackage existing = optionalRatePackage.get();
            updateEntityFields(existing, dto);
            logger.debug("Module: {} - Updated entity fields for Rate Package ID: {}", SUB_MODULE, id);
            RatePackage saved = ratePackageRepository.save(existing);
//            PulseManagementDTO pulseManagementDTO = pulseManagementService.updatePulseManagement(dto.getPulseId(), saved.getId());
            RatePackageDTO updatedDTO = ratePackageMapper.convertEntityToDto(saved);
            updatedDTO.setPulseId(existing.getPulse().getId());
            RatePackageDTOMessage message = new RatePackageDTOMessage();
            message.setRatePackageId(saved.getId());
            message.setIsPulseApplied(saved.getIsPulseApplied());
            message.setPackageName(saved.getPackageName());
            message.setPulseId(saved.getPulse().getId());
            message.setRatePerPulse(saved.getRatePerPulse());
            message.setRoundingMode(saved.getRoundingMode());
            message.setPrice(saved.getPulse().getPulseValue());
            message.setServiceType(saved.getServiceType());
            message.setPackageType(saved.getPackageType());
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.RATE_PACKAGE_UPDATE));

            logger.info("Module: {} - Successfully updated Rate Package with ID: {}", SUB_MODULE, id);
            return updatedDTO;
        } catch (CustomValidationException e) {
            logger.error("Module: {} - An error while updating Rate Package ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    private void updateEntityFields(RatePackage entity, RatePackageDTO dto) {
        String SUB_MODULE = getModuleNameForLog() + "[updateEntityFields()]";
        logger.info("Module: {} - Started updating rate package fields for package name: {}", SUB_MODULE, dto.getPackageName());
        try {
            entity.setPackageName(dto.getPackageName());
            entity.setServiceType(ServiceType.valueOf(String.valueOf(dto.getServiceType())));
            entity.setPackageType(PackageType.valueOf(String.valueOf(dto.getPackageType())));
//            entity.setEffectiveDate(dto.getEffectiveDate());
//            entity.setExpiryDate(dto.getExpiryDate());

            entity.setIsPulseApplied(dto.getIsPulseApplied());
            pulseManagementService.getPulseById(dto.getPulseId()).ifPresent(entity::setPulse);

            entity.setRoundingMode(dto.getRoundingMode());
            entity.setRatePerPulse(dto.getRatePerPulse());


            logger.debug("Module: {} - Successfully updated rate package fields for package name: {}", SUB_MODULE, dto.getPackageName());
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred while updating rate package fields for package name: {}, error: {}", SUB_MODULE, dto.getPackageName(), e.getMessage(), e);
            throw new RuntimeException(e);
        }
        logger.info("Module: {} - Ended updating rate package fields for package name: {}", SUB_MODULE, dto.getPackageName());
    }

    /**
     * Delete rate package.
     * @param id the id
     */
    @Transactional
    public void deleteRatePackage(Long id) {
        String SUB_MODULE = getModuleNameForLog() + "[deleteRatePackage()]";
        logger.info("Module: {} - Started processing delete rate package with ID: {}", SUB_MODULE, id);
        try {
            Integer count = ratePackageGroupMappingRepository.countByRatePackageId(id);
            if (count != 0) {
                logger.warn("Module: {} - Cannot delete rate package with ID: {}", SUB_MODULE, id);
                throw new CustomValidationException(HttpStatus.NOT_ACCEPTABLE.value(), "Rate Package is Already in Used with Id: " + id, null);
            }
            RatePackageDTOMessage message = new RatePackageDTOMessage();
            message.setRatePackageId(id);
//            pulseManagementService.deleteById(id);
            RatePackage data = ratePackageRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("RatePackage not found with ID: " + id));
            data.setIsDeleted(true);
            ratePackageRepository.save(data);
            RatePackageDTO ratePackage = new RatePackageDTO();
            ratePackage.setId(id);
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.RATE_PACKAGE_DELETE));

            logger.debug("Module: {} - Successfully deleted rate package with ID: {}", SUB_MODULE, id);
        } catch (CustomValidationException e) {
            logger.error("Module: {} - An unexpected error occurred while deleting rate package with ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public GenericDataDTO getAllWithOutPagination() {
        String SUB_MODULE = getModuleNameForLog() + "[getAllWithOutPagination()]";
        logger.info("Module: {} - Started processing get all rate packages without pagination:{}", SUB_MODULE);
        try {
            GenericDataDTO genericDataDTO = new GenericDataDTO();
            List<RatePackage> ratePackageList = ratePackageRepository.findAll();
            List<RatePackageDTO> ratePackageDTOList = new ArrayList<>();
            if (!ratePackageList.isEmpty()) {
                ratePackageDTOList = ratePackageMapper.convertEntityToDtoList(ratePackageList);
                ratePackageDTOList.forEach(ratePackageDTO -> {
                    PulseManagementDTO pulseManagementByRateId = pulseManagementService.getPulseManagementById(ratePackageDTO.getPulseId());
                    ratePackageDTO.setPulseId(pulseManagementByRateId.getId());
                    ratePackageDTO.setPulseName(pulseManagementByRateId.getPulseName());
                });
                logger.debug("Module: {} - Found rate package:{}", SUB_MODULE, ratePackageList.size());
            } else {
                logger.warn("Module: {} - No rate packages found:{}", SUB_MODULE);
            }
            genericDataDTO.setDataList(ratePackageDTOList);
            genericDataDTO.setResponseCode(!ratePackageList.isEmpty() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(!ratePackageList.isEmpty() ? "Successfully" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(ratePackageList.size());
            logger.info("Module: {} - Completed processing get all rate packages without pagination:{}", SUB_MODULE);
            return genericDataDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred during retrieving rate packages: {}, error:{}", SUB_MODULE, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }


    public GenericDataDTO searchRatePackage(String searchTerm) {

        GenericDataDTO genericDataDTO = new GenericDataDTO();

        try {

            List<RatePackage> searchResults;

            if (searchTerm != null && !searchTerm.trim().isEmpty()) {

                searchResults = ratePackageRepository.searchRatePackages(searchTerm);

            } else {

                searchResults = ratePackageRepository.findAllActive();
            }

            List<RatePackageDTO> dtoList =
                    ratePackageMapper.convertEntityToDtoList(searchResults);

            genericDataDTO.setDataList(dtoList);

            genericDataDTO.setResponseCode(
                    !searchResults.isEmpty()
                            ? HttpStatus.OK.value()
                            : HttpStatus.NO_CONTENT.value());

            genericDataDTO.setResponseMessage(
                    !searchResults.isEmpty()
                            ? "Successfully"
                            : HttpStatus.NO_CONTENT.getReasonPhrase());

            genericDataDTO.setTotalRecords(searchResults.size());

        } catch (Exception e) {

            throw new RuntimeException(e);
        }

        return genericDataDTO;
    }
}
