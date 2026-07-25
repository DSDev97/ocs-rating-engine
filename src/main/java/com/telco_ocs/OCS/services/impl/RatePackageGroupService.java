package com.telco_ocs.OCS.services.impl;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.telco_ocs.OCS.SoapApi.Dto.GenericDataDTO;
import com.telco_ocs.OCS.kafka.KafkaConstant;
import com.telco_ocs.OCS.kafka.KafkaMessageData;
import com.telco_ocs.OCS.kafka.KafkaMessageSender;
import com.telco_ocs.OCS.kafka.message.RatePackageGroupDTOMessage;
import com.telco_ocs.OCS.kafka.message.RatePackageGroupMappingDTOMessage;
import com.telco_ocs.OCS.ratingengine.enums.ServiceType;
import com.telco_ocs.OCS.ratingengine.dto.OcsConstants;
import com.telco_ocs.OCS.ratingengine.dto.RatePackageGroupDTO;
import com.telco_ocs.OCS.ratingengine.dto.RatePackageGroupMappingDTO;
import com.telco_ocs.OCS.ratingengine.mapper.RatePackageGroupMapper;
import com.telco_ocs.OCS.ratingengine.mapper.RatePackageGroupMappingMapper;
import com.telco_ocs.OCS.ratingengine.model.QRatePackageGroup;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroup;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroupMapping;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupMappingRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageRepo;
import com.telco_ocs.OCS.repository.PostpaidPlanRepository;
import com.telco_ocs.OCS.utils.CustomValidationException;
import com.telco_ocs.OCS.utils.GenericSearchModel;
import com.telco_ocs.OCS.utils.PaginationRequestDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.transaction.Transactional;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The type Rate package group service.
 */
@Service
public class RatePackageGroupService {

    /**
     * The Rate package group repository.
     */
    @Autowired
    RatePackageGroupRepo ratePackageGroupRepository;

    /**
     * The Rate package group mapper.
     */
    @Autowired
    RatePackageGroupMapper ratePackageGroupMapper;

    /**
     * The Rate package group mapping mapper.
     */
    @Autowired
    RatePackageGroupMappingMapper ratePackageGroupMappingMapper;

    /**
     * The Rate package group mapping repository.
     */
    @Autowired
    RatePackageGroupMappingRepo ratePackageGroupMappingRepository;

    /**
     * The Postpaid plan mapping repository.
     */
    @Autowired
    PostpaidPlanRepository postpaidPlanRepo;
    @Autowired
    private KafkaMessageSender kafkaMessageSender;

    @Autowired
    private RatePackageRepo ratePackageRepository;

    public String getModuleNameForLog() {
        return "[RatePackageGroupService]";
    }

    private static final Logger logger = LoggerFactory.getLogger(RatePackageGroupService.class);

    /**
     * Save rate package group rate package group dto.
     *
     * @param groupDTO the group dto
     * @return the rate package group dto
     */
    @Transactional
    public RatePackageGroupDTO saveRatePackageGroup(RatePackageGroupDTO groupDTO) {
        final String SUB_MODULE = "RatePackageGroupService[saveRatePackageGroup()]";
        logger.info("Module: {} - Started processing save rate package group with name: {}", SUB_MODULE, groupDTO.getGroupName());
        try {
            RatePackageGroup groupEntity = ratePackageGroupMapper.convertDtoToEntity(groupDTO);
            logger.debug("Module: {} - Converted DTO to entity for group name: {}", SUB_MODULE, groupDTO.getGroupName());
            RatePackageGroup savedGroup = ratePackageGroupRepository.save(groupEntity);
            logger.debug("Module: {} - Saved rate package group entity with ID: {} and name: {}", SUB_MODULE, savedGroup.getGroupId(), savedGroup.getGroupName());
            RatePackageGroupDTO savedGroupDTO = ratePackageGroupMapper.convertEntityToDto(savedGroup);
            logger.debug("Module: {} - Converted saved entity back to DTO for group name: {}", SUB_MODULE, savedGroup.getGroupName());
            RatePackageGroupDTOMessage message = new RatePackageGroupDTOMessage();
            message.setGroupName(savedGroup.getGroupName());
            message.setGroupId(savedGroup.getGroupId());
            message.setDescription(savedGroup.getDescription());
            message.setCreatedDate(savedGroup.getCreatedDate());
            message.setModifiedDate(savedGroup.getModifiedDate());
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.RATE_PACKAGE_GROUP_SAVE));
            logger.info("Module: {} - Successfully ended processing save rate package group with name: {}", SUB_MODULE, savedGroup.getGroupName());
            List<RatePackageGroupMappingDTO> mappingDTOs = groupDTO.getRatePackageGroupMappingDTOS();
            if (mappingDTOs != null && !mappingDTOs.isEmpty()) {
                List<RatePackageGroupMappingDTO> ratePackageGroupMappingDTOS = validateAndSaveGroupMappings(mappingDTOs, savedGroup.getGroupId(), savedGroup, OcsConstants.OPERATION_SAVE);
                savedGroupDTO.setRatePackageGroupMappingDTOS(ratePackageGroupMappingDTOS);
                RatePackageGroupMappingDTOMessage mappingMessage = new RatePackageGroupMappingDTOMessage();
                mappingMessage.setGroupId(savedGroup.getGroupId());
                mappingMessage.setMappings(ratePackageGroupMappingDTOS);
                kafkaMessageSender.send(new KafkaMessageData(mappingMessage, mappingMessage.getClass().getSimpleName(), KafkaConstant.RATE_PACKAGE_GROUP_MAPPING_SAVE));
                logger.debug("Module: {} - Group mappings saved successfully for group ID: {}", KafkaConstant.RATE_PACKAGE_GROUP_MAPPING_SAVE, savedGroup.getGroupId());
                logger.debug("Module: {} - Group mappings saved successfully for group ID: {}", SUB_MODULE, savedGroup.getGroupId());
            }
             return savedGroupDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred while saving rate package group with name: {}, error: {}", SUB_MODULE, groupDTO.getGroupName(), e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    /**
     * Update rate package group rate package group dto.
     *
     * @param groupDTO the group dto
     * @param id       the id
     * @return the rate package group dto
     */
    @Transactional
    public RatePackageGroupDTO updateRatePackageGroup(RatePackageGroupDTO groupDTO, Long id) {
        String SUB_MODULE = getModuleNameForLog() + "[updateRatePackageGroup()]";
        logger.info("Module: {} - Started processing update for Rate Package Group with ID: {}", SUB_MODULE, id);
        try {
            Optional<RatePackageGroup> optionalGroup = ratePackageGroupRepository.findById(id);
            if (!optionalGroup.isPresent()) {
                logger.debug("Module: {} - Rate Package Group not found with ID: {}", SUB_MODULE, id);
                throw new CustomValidationException(HttpStatus.NOT_ACCEPTABLE.value(), "Rate Package Group is not found by id:" + id, null);
            }
            RatePackageGroup existingGroup = optionalGroup.get();
            updateEntityFields(existingGroup, groupDTO);
            RatePackageGroup updatedGroup = ratePackageGroupRepository.save(existingGroup);
            logger.debug("Module: {} - Rate Package Group updated successfully with ID: {} and Name: {}", SUB_MODULE, updatedGroup.getGroupId(), updatedGroup.getGroupName());
//            List<RatePackageGroupMapping> allByGroupId = ratePackageGroupMappingRepository.findAllByGroupId(id);
//            ratePackageGroupMappingRepository.deleteAllByGroupId(id);
//            logger.debug("Module: {} - Deleted old Rate Package Group Mappings for Group ID: {}", SUB_MODULE, id);
            List<RatePackageGroupMappingDTO> updatedMappings = validateAndSaveGroupMappings(
                    groupDTO.getRatePackageGroupMappingDTOS(), id, updatedGroup, OcsConstants.OPERATION_UPDATE
            );
            RatePackageGroupDTO responseDto = ratePackageGroupMapper.convertEntityToDto(updatedGroup);
            responseDto.setRatePackageGroupMappingDTOS(updatedMappings);
            RatePackageGroupDTOMessage message = new RatePackageGroupDTOMessage();
            message.setGroupId(updatedGroup.getGroupId());
            message.setGroupName(updatedGroup.getGroupName());
            message.setDescription(updatedGroup.getDescription());
            message.setCreatedDate(updatedGroup.getCreatedDate());
            message.setModifiedDate(updatedGroup.getModifiedDate());
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.RATE_PACKAGE_GROUP_UPDATE));
            RatePackageGroupMappingDTOMessage mappingMessage = new RatePackageGroupMappingDTOMessage();
            mappingMessage.setGroupId(updatedGroup.getGroupId());
            mappingMessage.setMappings(updatedMappings);
            kafkaMessageSender.send(new KafkaMessageData(mappingMessage, mappingMessage.getClass().getSimpleName(), KafkaConstant.RATE_PACKAGE_GROUP_MAPPING_UPDATE));
            logger.info("Module: {} - Successfully completed update for Rate Package Group with ID: {}", SUB_MODULE, id);
            return responseDto;
        } catch (CustomValidationException e) {
            logger.error("Module: {} - Unexpected error occurred while updating Rate Package Group with ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    private void updateEntityFields(RatePackageGroup entity, RatePackageGroupDTO dto) {
        String SUB_MODULE = getModuleNameForLog() + "[updateEntityFields()]";
        logger.info("Module: {} - Started updating RatePackageGroup entity with group name: {}", SUB_MODULE, dto.getGroupName());
        try {
            entity.setGroupName(dto.getGroupName());
            entity.setDescription(dto.getDescription());
//            entity.setEffectiveDate(dto.getEffectiveDate());
//            entity.setExpiryDate(dto.getExpiryDate());
            logger.debug("Module: {} - Successfully updated fields for group name: {}", SUB_MODULE, dto.getGroupName());
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred while updating RatePackageGroup with group name: {}, error: {}", SUB_MODULE, dto.getGroupName(), e.getMessage(), e);
            throw new RuntimeException(e);
        }
        logger.info("Module: {} - Ended updating RatePackageGroup entity with group name: {}", SUB_MODULE, dto.getGroupName());
    }

    /**
     * Delete rate package.
     *
     * @param id the id
     */
    @Transactional
    public void deleteRatePackage(Long id) {
        ratePackageGroupMappingRepository.deleteAllByGroupId(id);
         RatePackageGroup data = ratePackageGroupRepository.findById(id)
                 .orElseThrow(() -> new RuntimeException("RatePackageGroup not found with ID: " + id));
         data.setIsDeleted(true);
         ratePackageGroupRepository.save(data);
        List<Long> postpaidIds = postpaidPlanRepo.findAllByGroupId(id);
        if (!postpaidIds.isEmpty()) {
            postpaidPlanRepo.nullifyGroupIdByGroupId(postpaidIds);
        }
        RatePackageGroupDTOMessage message = new RatePackageGroupDTOMessage();
        message.setGroupId(id);
        kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.RATE_PACKAGE_GROUP_DELETE));
        RatePackageGroupMappingDTOMessage mappingMessage = new RatePackageGroupMappingDTOMessage();
        mappingMessage.setGroupId(id);
        kafkaMessageSender.send(new KafkaMessageData(mappingMessage, mappingMessage.getClass().getSimpleName(), KafkaConstant.RATE_PACKAGE_GROUP_MAPPING_DELETE));
    }

    /**
     * Gets list by page and size and sort by and order by.
     *
     * @param requestDTO the request dto
     * @return the list by page and size and sort by and order by
     */
    public GenericDataDTO getListByPageAndSizeAndSortByAndOrderBy(PaginationRequestDTO requestDTO) {
        String SUB_MODULE = getModuleNameForLog() + "[getListByPageAndSizeAndSortByAndOrderBy()]";
        logger.info("Module: {} - Started processing get list with pagination - page: {}, size: {}, sortBy: {}, order: {}",
                SUB_MODULE, requestDTO.getPage(), requestDTO.getPageSize(), requestDTO.getSortBy(), requestDTO.getSortOrder());
        try {
            GenericDataDTO response = new GenericDataDTO();
            String sortField = Optional.ofNullable(requestDTO.getSortBy())
                    .filter(s -> !s.isEmpty())
                    .orElse("groupId");
            Sort.Direction direction = (requestDTO.getSortOrder() != null && requestDTO.getSortOrder() == 0)
                    ? Sort.Direction.ASC
                    : Sort.Direction.DESC;
            PageRequest pageRequest = PageRequest.of(
                    requestDTO.getPage()-1,
                    requestDTO.getPageSize(),
                    Sort.by(direction, sortField)
            );
            Page<RatePackageGroup> ratePackagePage = ratePackageGroupRepository.findAllByIsDeletedFalse(pageRequest);
            logger.debug("Module: {} - Retrieved records from repository:{}", SUB_MODULE, ratePackagePage.getNumberOfElements());
            List<RatePackageGroupDTO> groupDTOs = ratePackagePage.hasContent()
                    ? ratePackagePage.getContent().stream()
                    .map(group -> {
                        RatePackageGroupDTO dto = ratePackageGroupMapper.convertEntityToDto(group);
                        List<RatePackageGroupMapping> mappings = ratePackageGroupMappingRepository.findAllByGroupId(dto.getGroupId());
                        dto.setRatePackageGroupMappingDTOS(ratePackageGroupMappingMapper.convertEntityToDtoList(mappings));
                        return dto;
                    }).collect(Collectors.toList())
                    : Collections.emptyList();
            response.setDataList(groupDTOs);
            response.setResponseCode(ratePackagePage.hasContent() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            response.setResponseMessage(ratePackagePage.hasContent() ? "Successful" : HttpStatus.NO_CONTENT.getReasonPhrase());
            response.setTotalRecords(ratePackagePage.getTotalElements());
            response.setPageRecords(ratePackagePage.getNumberOfElements());
            response.setCurrentPageNumber(ratePackagePage.getNumber() + 1);
            response.setTotalPages(ratePackagePage.getTotalPages());
            logger.info("Module: {} - Successfully completed list fetch Page: {}", SUB_MODULE, response.getCurrentPageNumber(), response.getTotalPages());
            return response;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred while fetching paginated list: {}", SUB_MODULE, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    /**
     * Gets rate package by id.
     *
     * @param groupId the group id
     * @return the rate package by id
     */
    public RatePackageGroupDTO getRatePackageById(Long groupId) {
        String SUB_MODULE = getModuleNameForLog() + "[getRatePackageById()]";
        logger.info("Module: {} - Started processing fetch for Rate Package Group by ID: {}", SUB_MODULE, groupId);
        try {
            Optional<RatePackageGroup> ratePackageGroupOptional = ratePackageGroupRepository.findById(groupId);
            if (ratePackageGroupOptional.isPresent()) {
                logger.debug("Module: {} - Rate Package Group found for ID: {}", SUB_MODULE, groupId);
                List<RatePackageGroupMapping> allByGroupId = ratePackageGroupMappingRepository.findAllByGroupId(ratePackageGroupOptional.get().getGroupId());
                List<RatePackageGroupMappingDTO> ratePackageGroupMappingDTOS = ratePackageGroupMappingMapper.convertEntityToDtoList(allByGroupId);
                RatePackageGroupDTO ratePackageGroupDTO = ratePackageGroupMapper.convertEntityToDto(ratePackageGroupOptional.get());
                ratePackageGroupDTO.setRatePackageGroupMappingDTOS(ratePackageGroupMappingDTOS);
                logger.info("Module: {} - Successfully processed Rate Package Group by ID: {}", SUB_MODULE, groupId);
                return ratePackageGroupDTO;
            } else {
                logger.warn("Module: {} - Rate Package Group not found by ID: {}", SUB_MODULE, groupId);
                throw new CustomValidationException(HttpStatus.NOT_FOUND.value(), "Rate package group not found by id: " + groupId, null);
            }
        } catch (CustomValidationException e) {
            logger.error("Module: {} - An error occurred during fetching Rate Package Group by ID: {}, error: {}", SUB_MODULE, groupId, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public GenericDataDTO searchRatePackage(Integer page, Integer pageSize, Integer sortOrder, String sortBy, GenericSearchModel searchModel) {
        String SUB_MODULE = getModuleNameForLog() + " [search()] ";
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            QRatePackageGroup qRatePackageGroup = QRatePackageGroup.ratePackageGroup;
            Pageable pageable = createPageRequest(page, pageSize);
            BooleanExpression predicate = qRatePackageGroup.isNotNull().and(qRatePackageGroup.isDeleted.eq(false));
            if (searchModel != null) {
                if (searchModel.getFilterValue() != null && !searchModel.getFilterValue().trim().isEmpty()) {
                    predicate = predicate.and(qRatePackageGroup.groupName.containsIgnoreCase(searchModel.getFilterValue().trim()));
                    logger.debug("Module: {} - Applied filter on package name: {}", SUB_MODULE, searchModel.getFilterValue().trim());
                }
            }
            Page<RatePackageGroup> ratePackageGroups = ratePackageGroupRepository.findAll(predicate, pageable);
            List<RatePackageGroupDTO> groupDTOs = ratePackageGroups.hasContent()
                    ? ratePackageGroups.getContent().stream()
                    .map(group -> {
                        RatePackageGroupDTO dto = ratePackageGroupMapper.convertEntityToDto(group);
                        List<RatePackageGroupMapping> mappings = ratePackageGroupMappingRepository.findAllByGroupId(dto.getGroupId());
                        dto.setRatePackageGroupMappingDTOS(ratePackageGroupMappingMapper.convertEntityToDtoList(mappings));
                        return dto;
                    }).collect(Collectors.toList())
                    : Collections.emptyList();
            genericDataDTO.setDataList(groupDTOs);
            genericDataDTO.setResponseCode(ratePackageGroups.hasContent() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(ratePackageGroups.hasContent() ? "Successful" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(ratePackageGroups.getTotalElements());
            genericDataDTO.setPageRecords(ratePackageGroups.getNumberOfElements());
            genericDataDTO.setCurrentPageNumber(ratePackageGroups.getNumber() + 1);
            genericDataDTO.setTotalPages(ratePackageGroups.getTotalPages());
            logger.info("Module: {} - Completed processing search for RatePackage. Total Records: {}", SUB_MODULE, ratePackageGroups.getTotalElements());
            return genericDataDTO;
        } catch (Exception ex) {
//            ApplicationLogger.logger.error(SUB_MODULE + ex.getMessage(), ex);
            logger.error("Module: {} - An error occurred during RatePackage search: {}", SUB_MODULE, ex.getMessage(), ex);
        }
        return null;
    }

    public static PageRequest createPageRequest(int page, int size) {
        return PageRequest.of(page, size, Sort.by("id").descending());
    }

    /**
     * Delete verification boolean.
     *
     * @param id the id
     * @return the boolean
     * @throws Exception the exception
     */
    public boolean deleteVerification(Long id) throws Exception {
        String SUB_MODULE = getModuleNameForLog() + "[deleteVerification()]";
        logger.info("Module: {} - Started delete verification for rate package group with ID: {}", SUB_MODULE, id);
        try {
            boolean flag = false;
            Integer count = ratePackageGroupRepository.deleteVerify(id);
            if (count == 0) {
                flag = true;
                logger.debug("Module: {} - No dependencies found for rate package group ID: {}", SUB_MODULE, id);
            } else {
                logger.warn("Module: {} - Found dependencies for rate package group ID: {}", SUB_MODULE, count, id);
            }
            logger.info("Module: {} - Completed delete verification for rate package group with ID: {}", SUB_MODULE, id);
            return flag;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred during delete verification for rate package group ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    private List<RatePackageGroupMappingDTO> validateAndSaveGroupMappings(List<RatePackageGroupMappingDTO> mappingDTOs, Long groupId, RatePackageGroup savedGroup, String operation) {
        String SUB_MODULE = getModuleNameForLog() + "[validateAndSaveGroupMappings()]";
        logger.info("Module: {} - Started processing validation and save of group mappings for groupId: {}", SUB_MODULE, groupId);
        try {
//            Set<String> seenNasIps = new HashSet<>();
            for (RatePackageGroupMappingDTO dto : mappingDTOs) {
//                String nasIp = dto.getCheckedItem();
//                if (!seenNasIps.add(nasIp)) {
//                    logger.debug("Module: {} - Duplicate NAS IP found in request for groupId: {}, NAS IP: {}", SUB_MODULE, groupId, nasIp);
//                    throw new CustomValidationException(HttpStatus.NOT_ACCEPTABLE.value(), "Duplicate Nas Ip Found (in request): " + nasIp, null);
//                }

//                    if (ratePackageGroupMappingRepository.duplicateNasIp(nasIp) != 0) {
//                        logger.debug("Module: {} - Duplicate NAS IP found in database for groupId: {}, NAS IP: {}", SUB_MODULE, groupId, nasIp);
//                        throw new CustomValidationException(HttpStatus.NOT_ACCEPTABLE.value(), "Duplicate Nas Ip Found (in DB): " + nasIp, null);
//
//                }
                if (dto.getEffectiveDate().isAfter(dto.getExpiryDate())) {
                    logger.debug("Effective Start date is greater than Expiry date");
                    throw new CustomValidationException(HttpStatus.NOT_ACCEPTABLE.value(), "Effective Start date is greater than Expiry date", null);
                }
            }
            logger.debug("Module: {} - No duplicate NAS IPs found for groupId: {}", SUB_MODULE, groupId);

            List<RatePackageGroupMapping> savedMappings;

            if (OcsConstants.OPERATION_UPDATE.equals(operation)) {
                // UPDATE: update existing records in place, no delete+insert
                savedMappings = new ArrayList<>();
                for (RatePackageGroupMappingDTO dto : mappingDTOs) {
                    RatePackageGroupMapping existing = ratePackageGroupMappingRepository
                            .findByGroupIdAndZoneMappingIdAndPackageType(
                                    groupId, dto.getZoneMappingId(), dto.getPackageType());
                    if (existing != null) {
                        // update fields in place
                        existing.setCheckedItem(dto.getCheckedItem());
                        existing.setEffectiveDate(dto.getEffectiveDate());
                        existing.setExpiryDate(dto.getExpiryDate());
                        existing.setPulseUnit(dto.getPulseUnit());
                        existing.setPulseValue(dto.getPulseValue());
                        existing.setRoundingMode(dto.getRoundingMode());
                        existing.setRatePackageId(dto.getRatePackageId());
                        existing.setIsDeleted(false);
                        savedMappings.add(ratePackageGroupMappingRepository.save(existing));
                    } else {
                        // new mapping added during update — insert fresh
                        RatePackageGroupMapping newMapping = ratePackageGroupMappingMapper.convertDtoToEntity(dto);
                        newMapping.setGroupId(groupId);
                        savedMappings.add(ratePackageGroupMappingRepository.save(newMapping));
                    }
                }
            } else {
                // CREATE: existing logic unchanged
                List<RatePackageGroupMapping> mappings = ratePackageGroupMappingMapper.convertDtoToEntityList(mappingDTOs);
                mappings.forEach(mapping -> mapping.setGroupId(groupId));
                savedMappings = ratePackageGroupMappingRepository.saveAll(mappings);
            }

            logger.debug("Module: {} - Successfully saved group mappings for groupId: {}", SUB_MODULE, savedMappings.size(), groupId);
            logger.debug("Module: {} - Kafka message sent for operation: {} for groupId: {}", SUB_MODULE, operation, groupId);
            logger.info("Module: {} - Completed processing save of group mappings for groupId: {}", SUB_MODULE, groupId);
            return ratePackageGroupMappingMapper.convertEntityToDtoList(savedMappings);
        } catch (CustomValidationException e) {
            logger.error("Module: {} - An unexpected error occurred during saving group mappings for groupId: {}, error: {}", SUB_MODULE, groupId, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }
    /**
     * Validate duplicate group name boolean.
     *
     * @param groupName the group name
     * @return the boolean
     */
    public boolean validateDuplicateGroupName(String groupName) {
        String SUB_MODULE = getModuleNameForLog() + "[validateDuplicateGroupName()]";
        logger.info("Module: {} - Started duplicate validation for group name: {}", SUB_MODULE, groupName);
        try {
            if (groupName == null || groupName.trim().isEmpty()) {
                return false;
            }
            groupName = groupName.trim();
            int count = ratePackageGroupRepository.duplicateVerifyAtSave(groupName);
            if (count != 0) {
                logger.debug("Module: {} - Duplicate check result for group name '{}': {}", SUB_MODULE, groupName);
                return true;
            } else {
                return false;
            }
        } catch (Exception e) {
            logger.error("Module: {} - Exception occurred while validating duplicate group name:{}, error: {}", SUB_MODULE, groupName, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    /**
     * Duplicate verify at edit boolean.
     *
     * @param groupName the group name
     * @param groupId   the group id
     * @return the boolean
     * @throws Exception the exception
     */
    public boolean duplicateVerifyAtEdit(String groupName, Long groupId) throws Exception {
        String SUB_MODULE = getModuleNameForLog() + "[duplicateVerifyAtEdit()]";
        logger.info("Module: {} - Started duplicate verification at edit for group name: {}, group ID: {}", SUB_MODULE, groupName, groupId);
        try {
            boolean flag = false;
            if (groupName != null) {
                groupName = groupName.trim();
                Integer count = ratePackageGroupRepository.duplicateVerifyAtSave(groupName);
                logger.debug("Module: {} - Count found during duplicate check at save: {}", SUB_MODULE, count);
                if (count >= 1) {
                    Integer countEdit = ratePackageGroupRepository.duplicateVerifyAtEdit(groupName, groupId);
                    logger.debug("Module: {} - Count found during duplicate check at edit: {}", SUB_MODULE, countEdit);
                    if (countEdit == 1) {
                        flag = true;
                    }
                } else {
                    flag = true;
                }
            }
            logger.info("Module: {} - Completed duplicate verification at edit for group name: {}", SUB_MODULE, groupName);

            return flag;
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Module: {} - An error occurred during duplicate verification at edit for group name: {}, error: {}", SUB_MODULE, groupName, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    /**
     * Gets all with out pagination.
     *
     * @return the all with out pagination
     */
    public GenericDataDTO getAllWithOutPagination() {
        String SUB_MODULE = getModuleNameForLog() + "[getAllWithOutPagination()]";
        logger.info("Module: {} - Started processing to retrieve all rate package groups without pagination", SUB_MODULE);
        try {
            GenericDataDTO genericDataDTO = new GenericDataDTO();
            List<RatePackageGroup> ratePackageGroupList = ratePackageGroupRepository.findAll();
            logger.debug("Module: {} - Retrieved rate package group entities from the database:{}", SUB_MODULE, ratePackageGroupList.size());
            List<RatePackageGroupDTO> groupDTOs = !ratePackageGroupList.isEmpty()
                    ? ratePackageGroupList.stream()
                    .map(group -> {
                        RatePackageGroupDTO dto = ratePackageGroupMapper.convertEntityToDto(group);
                        List<RatePackageGroupMapping> mappings = ratePackageGroupMappingRepository.findAllByGroupId(dto.getGroupId());
                        dto.setRatePackageGroupMappingDTOS(ratePackageGroupMappingMapper.convertEntityToDtoList(mappings));
                        return dto;
                    }).collect(Collectors.toList())
                    : Collections.emptyList();
            logger.debug("Module: {} - Mapped rate package groups to DTOs:{}", SUB_MODULE, groupDTOs.size());
            genericDataDTO.setDataList(groupDTOs);
            genericDataDTO.setResponseCode(!groupDTOs.isEmpty() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(!groupDTOs.isEmpty() ? "Successful" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(groupDTOs.size());
            logger.info("Module: {} - Successfully completed retrieval of rate package groups without pagination", SUB_MODULE);
            return genericDataDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred while retrieving rate package groups without pagination: {},error:{}", SUB_MODULE, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

     /**
     * Gets all with out pagination.
     *
     * @return the all with out pagination
     */
    public GenericDataDTO getAllByServiceType(String serviceType) {
        String SUB_MODULE = getModuleNameForLog() + "[getAllByServiceType()]";
        logger.info("Module: {} - Started processing to retrieve rate package groups based on serviceType: {}", SUB_MODULE, serviceType);

        try {
            GenericDataDTO genericDataDTO = new GenericDataDTO();

            // Convert the input string to Enum safely
            ServiceType type;
            try {
                type = ServiceType.valueOf(serviceType.toUpperCase());
            } catch (IllegalArgumentException ex) {
                logger.warn("Module: {} - Invalid serviceType passed: {}", SUB_MODULE, serviceType);
                genericDataDTO.setResponseCode(HttpStatus.BAD_REQUEST.value());
                genericDataDTO.setResponseMessage("Invalid serviceType: " + serviceType);
                return genericDataDTO;
            }

            // Step 1: Fetch all RatePackages with the given serviceType
            List<RatePackage> ratePackages = ratePackageRepository.findByServiceType(type);
            Set<Long> validRatePackageIds = ratePackages.stream()
                    .map(RatePackage::getId)
                    .collect(Collectors.toSet());

            if (validRatePackageIds.isEmpty()) {
                logger.info("Module: {} - No rate packages found for serviceType: {}", SUB_MODULE, serviceType);
                genericDataDTO.setDataList(Collections.emptyList());
                genericDataDTO.setResponseCode(HttpStatus.NO_CONTENT.value());
                genericDataDTO.setResponseMessage(HttpStatus.NO_CONTENT.getReasonPhrase());
                genericDataDTO.setTotalRecords(0);
                return genericDataDTO;
            }

            // Step 2: Find all mappings where ratePackageId is in the set above
            List<RatePackageGroupMapping> matchingMappings = ratePackageGroupMappingRepository.findAllByRatePackageIdIn(validRatePackageIds);

            // Step 3: Extract unique group IDs from those mappings
            Set<Long> groupIds = matchingMappings.stream()
                    .map(RatePackageGroupMapping::getGroupId)
                    .collect(Collectors.toSet());

            // Step 4: Fetch the actual groups
            List<RatePackageGroup> ratePackageGroupList = ratePackageGroupRepository.findAllById(groupIds);

            // Step 5: Map to DTOs
            List<RatePackageGroupDTO> groupDTOs = ratePackageGroupList.stream()
                    .map(group -> {
                        RatePackageGroupDTO dto = ratePackageGroupMapper.convertEntityToDto(group);
                        List<RatePackageGroupMapping> groupMappings = ratePackageGroupMappingRepository.findAllByGroupId(group.getGroupId());
                        dto.setRatePackageGroupMappingDTOS(ratePackageGroupMappingMapper.convertEntityToDtoList(groupMappings));
                        return dto;
                    })
                    .collect(Collectors.toList());

            genericDataDTO.setDataList(groupDTOs);
            genericDataDTO.setResponseCode(!groupDTOs.isEmpty() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(!groupDTOs.isEmpty() ? "Successful" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(groupDTOs.size());

            logger.info("Module: {} - Successfully retrieved {} groups for serviceType {}", SUB_MODULE, groupDTOs.size(), serviceType);
            return genericDataDTO;

        } catch (Exception e) {
            logger.error("Module: {} - An error occurred: {}, error: {}", SUB_MODULE, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public GenericDataDTO searchRatePackageGroup(String searchTerm) {

        GenericDataDTO genericDataDTO = new GenericDataDTO();

        try {

            List<RatePackageGroup> searchResults;

            if (searchTerm != null && !searchTerm.trim().isEmpty()) {

                searchResults =
                        ratePackageGroupRepository.searchRatePackageGroups(searchTerm);

            } else {

                searchResults = ratePackageGroupRepository.findAll();
            }

            List<RatePackageGroupDTO> dtoList = ratePackageGroupMapper.convertEntityToDtoList(searchResults);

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

