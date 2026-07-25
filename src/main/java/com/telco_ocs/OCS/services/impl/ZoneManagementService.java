package com.telco_ocs.OCS.services.impl;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.telco_ocs.OCS.SoapApi.Dto.GenericDataDTO;
import com.telco_ocs.OCS.kafka.KafkaConstant;
import com.telco_ocs.OCS.kafka.KafkaMessageData;
import com.telco_ocs.OCS.ratingengine.dto.ZoneDTO;
import com.telco_ocs.OCS.ratingengine.mapper.ZoneMapper;
import com.telco_ocs.OCS.kafka.KafkaMessageSender;
import com.telco_ocs.OCS.ratingengine.model.QZone;
import com.telco_ocs.OCS.ratingengine.model.Zone;
import com.telco_ocs.OCS.ratingengine.repos.ZoneRepository;
import com.telco_ocs.OCS.utils.CustomValidationException;
import com.telco_ocs.OCS.utils.GenericSearchModel;
import com.telco_ocs.OCS.utils.PaginationRequestDTO;
import com.telco_ocs.OCS.kafka.message.ZoneDTOMessage;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityNotFoundException;
import javax.validation.Valid;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ZoneManagementService {

    @Autowired
    private KafkaMessageSender kafkaMessageSender;

    private final ZoneRepository zoneRepository;
    private final ZoneMapper zoneMapper;

    public String getModuleNameForLog() {
        return "[ZoneManagementService]";
    }

    private static final Logger logger = LoggerFactory.getLogger(ZoneManagementService.class);

    public GenericDataDTO getListByPageAndSizeAndSortByAndOrderBy(PaginationRequestDTO requestDTO) {
        String SUB_MODULE = getModuleNameForLog() + "[getListByPageAndSizeAndSortByAndOrderBy()]";
        logger.info("Module: {} - Started fetching zone list with pagination request: {}", SUB_MODULE, requestDTO);
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            String sortField = (requestDTO.getSortBy() != null  && !requestDTO.getSortBy().isEmpty()) ? requestDTO.getSortBy() : "id";
            Sort.Direction direction = (requestDTO.getSortOrder() != null && requestDTO.getSortOrder() == 0) ? Sort.Direction.ASC : Sort.Direction.DESC;
            logger.debug("Module: {} - sorting based on {} field and followed by {} order.", SUB_MODULE, sortField, direction);
            PageRequest pageRequest = PageRequest.of(requestDTO.getPage()-1, requestDTO.getPageSize(), Sort.by(direction, sortField));
            Page<Zone> zonePage = zoneRepository.findAllByIsDeletedFalse(pageRequest);
            List<ZoneDTO> zoneDTOList = zonePage.hasContent()
                    ? zoneMapper.convertEntityToDtoList(zonePage.getContent())
                    : Collections.emptyList();
            genericDataDTO.setDataList(zoneDTOList);
            genericDataDTO.setResponseCode(zonePage.hasContent() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(zonePage.hasContent() ? "Successfully" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(zonePage.getTotalElements());
            genericDataDTO.setPageRecords(zonePage.getNumberOfElements());
            genericDataDTO.setCurrentPageNumber(zonePage.getNumber() + 1);
            genericDataDTO.setTotalPages(zonePage.getTotalPages());
            logger.info("Module: {} - Successfully fetched zone list with Page: {}, Page Size: {}", SUB_MODULE, requestDTO.getPage(), requestDTO.getPageSize());
            return genericDataDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An occurred during fetching zone list: {}, error.", SUB_MODULE, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public boolean duplicateVerifyAtSave(String zoneName) {
        String SUB_MODULE = getModuleNameForLog() + "[duplicateVerifyAtSave()]";
        logger.info("Module: {} - Started duplicate verification for zone name: {}", SUB_MODULE, zoneName);
        try {
            if (zoneName == null || zoneName.trim().isEmpty()) {
                logger.debug("Module: {} - Provided zone name is null or empty:{}", SUB_MODULE, zoneName);
                return false;
            }
            zoneName = zoneName.trim();
            long count = zoneRepository.count(QZone.zone.zoneName.eq(zoneName));
            if (count != 0) {
                logger.debug("Module: {} - Duplicate check completed for zone name: {}", SUB_MODULE, zoneName);
                return true;
            } else {
                return false;
            }
        } catch (Exception e) {
            logger.error("Module: {} - An occurred during duplicate verification for zone name: {}, error: {}", SUB_MODULE, zoneName, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public GenericDataDTO searchZone(Integer page, Integer pageSize, Integer sortOrder, String sortBy, GenericSearchModel searchModel) {
        String SUB_MODULE = getModuleNameForLog() + " [search()] ";
        logger.info("Module: {} - Started processing search for zones with filter.", SUB_MODULE);
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            QZone qZone = QZone.zone;
            Pageable pageable = createPageRequest(page, pageSize);
            BooleanExpression predicate = qZone.isNotNull();
            if (searchModel != null) {
                if (searchModel.getFilterValue() != null && !searchModel.getFilterValue().trim().isEmpty()) {
                    predicate = predicate.and(qZone.zoneName.containsIgnoreCase(searchModel.getFilterValue().trim()));
                    logger.debug("Module: {} - Filter applied on zone name with value: {}", SUB_MODULE, searchModel.getFilterValue().trim());
                }
            }
            Page<Zone> zonePage = zoneRepository.findAll(predicate, pageable);
            List<ZoneDTO> zoneDTOList = zonePage.hasContent()
                    ? zoneMapper.convertEntityToDtoList(zonePage.getContent())
                    : Collections.emptyList();
            genericDataDTO.setDataList(zoneDTOList);
            genericDataDTO.setResponseCode(zonePage.hasContent() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(zonePage.hasContent() ? "Successful" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(zonePage.getTotalElements());
            genericDataDTO.setPageRecords(zonePage.getNumberOfElements());
            genericDataDTO.setCurrentPageNumber(zonePage.getNumber() + 1);
            genericDataDTO.setTotalPages(zonePage.getTotalPages());
            logger.info("Module: {} - Search zone completed with filter.", SUB_MODULE);
            return genericDataDTO;
        } catch (Exception ex) {
            logger.error("Module: {} - An error occurred during zone search:{} ,error.", SUB_MODULE, ex.getMessage(), ex);
        }
        return null;
    }

    public static PageRequest createPageRequest(int page, int size) {
        return PageRequest.of(page, size, Sort.by("id").descending());
    }

    public boolean duplicateVerifyAtEdit(String zoneName, Long zoneId) throws Exception {
        String SUB_MODULE = getModuleNameForLog() + "[duplicateVerifyAtEdit()]";
        logger.info("Module: {} - Started duplicate check for Zone with name: {} and ID: {}", SUB_MODULE, zoneName, zoneId);
        try {
            boolean flag = false;
            if (zoneName != null) {
                zoneName = zoneName.trim();
                long count = zoneRepository.count(QZone.zone.zoneName.eq(zoneName));
                logger.debug("Module: {} - Found records with name during initial duplicate check:{}", SUB_MODULE, zoneName);
                if (count >= 1) {
                    long countEdit = zoneRepository.count(QZone.zone.zoneName.eq(zoneName).and(QZone.zone.zoneId.eq(zoneId)));
                    logger.debug("Module: {} - Found matching records during edit duplicate check for name: {} and ID: {}", SUB_MODULE, zoneName, zoneId);
                    if (countEdit == 1) {
                        flag = true;
                    }
                } else {
                    flag = true;
                }
            }
            logger.info("Module: {} - Completed duplicate verification for Zone with name: {}, result.", SUB_MODULE, zoneName);
            return flag;
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Module: {} - An Error occurred during verifying duplicate for Zone with name: {}, ID: {}, error: {}", SUB_MODULE, zoneName, zoneId, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public String getid(Long id) {
        String SUB_MODULE = getModuleNameForLog() + "[gerid()]";
        logger.info("ZoneManagementService: getid() | Module: {} - Started fetching Zone with ID: {}", SUB_MODULE, id);
        try {
            Optional<Zone> zoneOpt = zoneRepository.findById(id);
            if (zoneOpt.isPresent()) {
                return zoneOpt.get().getZoneName();
            } else {
                throw new EntityNotFoundException("Zone not found with id: " + id);
            }
        } catch (EntityNotFoundException e) {
            logger.error("Module: {} - Entity not found while retrieving Zone with ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public boolean deleteVerification(Long id) throws Exception {
        String SUB_MODULE = getModuleNameForLog() + "[deleteVerification()]";
        logger.info("Module: {} - Started delete verification process for Zone ID: {}", SUB_MODULE, id);
        try {
            boolean flag = true;
            logger.debug("Module: {} - No references found for Zone ID: {}", SUB_MODULE, id);
            return flag;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred during delete verification for Zone ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    @Transactional
    public ZoneDTO saveZone(@Valid ZoneDTO entityDTO) {
        String SUB_MODULE = getModuleNameForLog() + "[saveZone()]";
        logger.info("Module: {} - Started processing save Zone with name: {}", SUB_MODULE, entityDTO.getZoneName());
        try {
            Zone zone = zoneMapper.convertDtoToEntity(entityDTO);
            logger.debug("Module: {} - Converted DTO to entity for zone: {}", SUB_MODULE, zone.getZoneName());
            Zone saveZone = zoneRepository.save(zone);
            ZoneDTOMessage message = new ZoneDTOMessage();
            message.setZoneId(saveZone.getZoneId());
            message.setZoneName(saveZone.getZoneName());
            message.setPrefixPattern(saveZone.getPrefixPattern());
            message.setDescription(saveZone.getDescription());
            message.setMinLength(saveZone.getMinLength());
            message.setMaxLength(saveZone.getMaxLength());
            ZoneDTO zoneDTO = zoneMapper.convertEntityToDto(saveZone);
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.ZONE_SAVE));
            logger.info("Module: {} - Successfully completed saving Zone with name: {}", SUB_MODULE, zoneDTO.getZoneName());
            return zoneDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred while saving Zone with name: {}, error: {}", SUB_MODULE, entityDTO.getZoneName(), e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public ZoneDTO getZoneById(Long zoneId) {
        String SUB_MODULE = getModuleNameForLog() + "[getZoneById()]";
        logger.info("ZoneManagementService: getZoneById() | Module: {} - Started fetching Zone with ID: {}", SUB_MODULE, zoneId);
        try {
            Optional<Zone> zoneOptional = zoneRepository.findById(zoneId);
            if (zoneOptional.isPresent()) {
                logger.debug("Module: {} - Successfully fetched Zone with ID: {}", SUB_MODULE, zoneId);
                return zoneMapper.convertEntityToDto(zoneOptional.get());
            } else {
                logger.warn("Module: {} - Zone not found for ID: {}", SUB_MODULE, zoneId);
                throw new CustomValidationException(HttpStatus.NOT_FOUND.value(), "Zone not found by id", null);
            }
        } catch (CustomValidationException e) {
            logger.error("Module: {} - Unexpected error while fetching Zone ID: {}, error: {}", SUB_MODULE, zoneId, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public ZoneDTO updateZone(ZoneDTO dto, Long id) {
        String SUB_MODULE = getModuleNameForLog() + "[updateZone()]";
        logger.info("Module: {} - Starting update process for Zone with ID: {}", SUB_MODULE, id);
        try {
            Optional<Zone> optionalZone = zoneRepository.findById(id);
            if (!optionalZone.isPresent()) {
                logger.debug("Module: {} - Zone not found with ID: {}", SUB_MODULE, id);
                throw new CustomValidationException(HttpStatus.NOT_ACCEPTABLE.value(), "Zone is not found by id: " + id, null);
            }
            Zone existing = optionalZone.get();
            updateEntityFields(existing, dto);
            logger.debug("Module: {} - Updated entity fields for Zone ID: {}", SUB_MODULE, id);
            Zone saved = zoneRepository.save(existing);
            ZoneDTO updatedDTO = zoneMapper.convertEntityToDto(saved);
            ZoneDTOMessage message = new ZoneDTOMessage();
            message.setZoneId(saved.getZoneId());
            message.setZoneName(saved.getZoneName());
            message.setPrefixPattern(saved.getPrefixPattern());
            message.setDescription(saved.getDescription());
            message.setMinLength(saved.getMinLength());
            message.setMaxLength(saved.getMaxLength());
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.ZONE_UPDATE));
            logger.info("Module: {} - Successfully updated Zone with ID: {}", SUB_MODULE, id);
            return updatedDTO;
        } catch (CustomValidationException e) {
            logger.error("Module: {} - An error while updating Zone ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    private void updateEntityFields(Zone entity, ZoneDTO dto) {
        String SUB_MODULE = getModuleNameForLog() + "[updateEntityFields()]";
        logger.info("Module: {} - Started updating zone fields for zone name: {}", SUB_MODULE, dto.getZoneName());
        try {
            entity.setZoneName(dto.getZoneName());
            entity.setPrefixPattern(dto.getPrefixPattern());
            entity.setDescription(dto.getDescription());
            logger.debug("Module: {} - Successfully updated zone fields for zone name: {}", SUB_MODULE, dto.getZoneName());
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred while updating zone fields for zone name: {}, error: {}", SUB_MODULE, dto.getZoneName(), e.getMessage(), e);
            throw new RuntimeException(e);
        }
        logger.info("Module: {} - Ended updating zone fields for zone name: {}", SUB_MODULE, dto.getZoneName());
    }

    @Transactional
    public void deleteZone(Long id) {
        String SUB_MODULE = getModuleNameForLog() + "[deleteZone()]";
        logger.info("Module: {} - Started processing delete zone with ID: {}", SUB_MODULE, id);
        try {
            Zone data = zoneRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Zone not found with ID: " + id));

            data.setIsDeleted(true);
            zoneRepository.save(data);
            ZoneDTO zone = new ZoneDTO();
            zone.setId(id);
            ZoneDTOMessage message = new ZoneDTOMessage();
            message.setZoneId(zone.getId());
            kafkaMessageSender.send(new KafkaMessageData(message,message.getClass().getSimpleName(), KafkaConstant.ZONE_DELETE));
            logger.debug("Module: {} - Successfully deleted zone with ID: {}", SUB_MODULE, id);
        } catch (Exception e) {
            logger.error("Module: {} - An unexpected error occurred while deleting zone with ID: {}, error: {}", SUB_MODULE, id, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public GenericDataDTO getAllWithOutPagination() {
        String SUB_MODULE = getModuleNameForLog() + "[getAllWithOutPagination()]";
        logger.info("Module: {} - Started processing get all zones without pagination.", SUB_MODULE);
        try {
            GenericDataDTO genericDataDTO = new GenericDataDTO();
            List<Zone> zoneList = zoneRepository.findAll();
            List<ZoneDTO> zoneDTOList = new ArrayList<>();
            if (!zoneList.isEmpty()) {
                zoneDTOList = zoneMapper.convertEntityToDtoList(zoneList);
                logger.debug("Module: {} - Found zone:{}", SUB_MODULE, zoneList.size());
            } else {
                logger.warn("Module: {} - No zones found.", SUB_MODULE);
            }
            genericDataDTO.setDataList(zoneDTOList);
            genericDataDTO.setResponseCode(!zoneList.isEmpty() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
            genericDataDTO.setResponseMessage(!zoneList.isEmpty() ? "Successfully" : HttpStatus.NO_CONTENT.getReasonPhrase());
            genericDataDTO.setTotalRecords(zoneList.size());
            logger.info("Module: {} - Completed processing get all zones without pagination.", SUB_MODULE);
            return genericDataDTO;
        } catch (Exception e) {
            logger.error("Module: {} - An error occurred during retrieving zones: {}, error.", SUB_MODULE, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    public GenericDataDTO searchZone(String searchTerm) {

        GenericDataDTO genericDataDTO = new GenericDataDTO();

        try {

            List<Zone> searchResults;

            if (searchTerm != null && !searchTerm.trim().isEmpty()) {

                searchResults = zoneRepository.searchZones(searchTerm);

            } else {

                searchResults = zoneRepository.findAllActive();
            }

            List<ZoneDTO> zoneDTOList =
                    zoneMapper.convertEntityToDtoList(searchResults);

            genericDataDTO.setDataList(zoneDTOList);
            genericDataDTO.setResponseCode(HttpStatus.OK.value());
            genericDataDTO.setResponseMessage("Successfully");
            genericDataDTO.setTotalRecords(searchResults.size());

        } catch (Exception e) {

            genericDataDTO.setResponseCode(HttpStatus.EXPECTATION_FAILED.value());
            genericDataDTO.setResponseMessage(e.getMessage());
        }

        return genericDataDTO;
    }
}
