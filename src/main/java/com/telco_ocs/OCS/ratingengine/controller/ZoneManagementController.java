package com.telco_ocs.OCS.ratingengine.controller;

import brave.Tracer;
import brave.propagation.TraceContext;
import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.SoapApi.Dto.GenericDataDTO;
import com.telco_ocs.OCS.kafka.MessageConstants;
import com.telco_ocs.OCS.ratingengine.dto.ZoneDTO;
import com.telco_ocs.OCS.ratingengine.model.Zone;
import com.telco_ocs.OCS.ratingengine.repos.ZoneRepository;
import com.telco_ocs.OCS.ratingengine.services.ZoneLookupService;
import com.telco_ocs.OCS.ratingengine.utils.datastructure.ZonePrefixTrie;
import com.telco_ocs.OCS.services.impl.ZoneManagementService;
import com.telco_ocs.OCS.spring.LoggedInUser;
import com.telco_ocs.OCS.utils.APIConstants;
import com.telco_ocs.OCS.utils.CustomValidationException;
import com.telco_ocs.OCS.utils.LogConstants;
import com.telco_ocs.OCS.utils.PaginationRequestDTO;
import lombok.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.List;

/**
 * REST API for zone management with Trie cache invalidation
 */
@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+ "/api/zones")
@RequiredArgsConstructor
public class ZoneManagementController {

    private static final Logger LOGGER = LoggerFactory.getLogger(ZoneManagementController.class);

    @Autowired
    private Tracer tracer;

    @Autowired
    ZoneManagementService zoneManagementService;

    public String getModuleNameForLog() {
        return "[ZoneManagementController]";
    }

    @PostMapping("/save")
    public GenericDataDTO save(@Valid @RequestBody ZoneDTO entityDTO, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Create");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            if (entityDTO.getZoneName().length() > 250) {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage(MessageConstants.INPUT_SIZE_ERROR);
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Create Zone" +
                        LogConstants.LOG_BY_NAME +
                        entityDTO.getZoneName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        APIConstants.ERROR_MESSAGE +
                        MessageConstants.INPUT_SIZE_ERROR +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_STATUS_CODE +
                        HttpStatus.NOT_ACCEPTABLE);
            } else {
                boolean flag = zoneManagementService.duplicateVerifyAtSave(entityDTO.getZoneName());
                if (!flag) {
                    ZoneDTO zoneDTO = zoneManagementService.saveZone(entityDTO);
                    genericDataDTO.setData(zoneDTO);
                    genericDataDTO.setResponseCode(HttpStatus.OK.value());
                    genericDataDTO.setResponseMessage("Successful");
                    LOGGER.info(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Create Zone" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getZoneName() +
                            LogConstants.REQUEST_BY +
                            getLoggedInUser().getUsername() +
                            LogConstants.LOG_STATUS +
                            LogConstants.LOG_SUCCESS +
                            LogConstants.LOG_STATUS_CODE +
                            APIConstants.SUCCESS);
                } else {
                    genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                    genericDataDTO.setResponseMessage("Zone already exists");
                    LOGGER.error(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Create Zone" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getZoneName() +
                            LogConstants.REQUEST_BY +
                            getLoggedInUser().getUsername() +
                            LogConstants.LOG_STATUS +
                            LogConstants.LOG_FAILED +
                            LogConstants.LOG_ERROR +
                            APIConstants.NOT_FOUND +
                            LogConstants.LOG_STATUS_CODE +
                            HttpStatus.NOT_ACCEPTABLE.value());
                }
            }
        } catch (CustomValidationException e) {
            genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Create Zone" +
                    LogConstants.LOG_BY_NAME +
                    entityDTO.getZoneName() +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } catch (Exception e) {
            genericDataDTO.setResponseCode(HttpStatus.EXPECTATION_FAILED.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Create Zone" +
                    LogConstants.LOG_BY_NAME + entityDTO.getZoneName() +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } finally {
            MDC.remove("type");
            MDC.remove("userName");
            MDC.remove("traceId");
            MDC.remove("spanId");
        }
        return genericDataDTO;
    }

    @PutMapping("/update")
    public GenericDataDTO update(@Valid @RequestParam Long id, @RequestBody ZoneDTO entityDTO, BindingResult result,
                                 Authentication authentication, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Update");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            if (entityDTO.getZoneName().length() > 250) {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage(MessageConstants.INPUT_SIZE_ERROR);
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Update Zone" +
                        LogConstants.LOG_BY_NAME +
                        entityDTO.getZoneName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        APIConstants.ERROR_MESSAGE +
                        MessageConstants.INPUT_SIZE_ERROR +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_STATUS_CODE +
                        HttpStatus.NOT_ACCEPTABLE);
            } else {
                boolean flag = zoneManagementService.duplicateVerifyAtEdit(entityDTO.getZoneName(), id);
                if (flag) {
                    ZoneDTO zoneDTO = zoneManagementService.updateZone(entityDTO, id);
                    genericDataDTO.setData(zoneDTO);
                    genericDataDTO.setResponseCode(HttpStatus.OK.value());
                    genericDataDTO.setResponseMessage("Successful");
                    LOGGER.info(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Update Zone" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getZoneName() +
                            LogConstants.REQUEST_BY +
                            getLoggedInUser().getUsername() +
                            LogConstants.LOG_STATUS +
                            LogConstants.LOG_SUCCESS +
                            LogConstants.LOG_STATUS_CODE +
                            APIConstants.SUCCESS);
                } else {
                    genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                    genericDataDTO.setResponseMessage("Zone already exists");
                    LOGGER.error(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Update Zone" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getZoneName() +
                            LogConstants.REQUEST_BY +
                            getLoggedInUser().getUsername() +
                            LogConstants.LOG_STATUS +
                            LogConstants.LOG_FAILED +
                            LogConstants.LOG_ERROR +
                            APIConstants.NOT_FOUND +
                            LogConstants.LOG_STATUS_CODE +
                            HttpStatus.NOT_ACCEPTABLE.value());
                }
            }
        } catch (CustomValidationException e) {
            genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Update Zone" +
                    LogConstants.LOG_BY_NAME +
                    entityDTO.getZoneName() +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } catch (Exception e) {
            genericDataDTO.setResponseCode(HttpStatus.EXPECTATION_FAILED.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Update Zone" +
                    LogConstants.LOG_BY_NAME + entityDTO.getZoneName() +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } finally {
            MDC.remove("type");
            MDC.remove("userName");
            MDC.remove("traceId");
            MDC.remove("spanId");
        }
        return genericDataDTO;
    }

    @DeleteMapping("/delete")
    public GenericDataDTO delete(@RequestParam Long id, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Delete");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        ZoneDTO zoneById = zoneManagementService.getZoneById(id);
        try {
            boolean flag = zoneManagementService.deleteVerification(id);
            if (flag) {
                zoneManagementService.deleteZone(id);
                genericDataDTO.setData(null);
                genericDataDTO.setResponseCode(HttpStatus.OK.value());
                genericDataDTO.setResponseMessage("Successful");
                LOGGER.info(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Delete Zone" +
                        LogConstants.LOG_BY_NAME +
                        zoneById.getZoneName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_SUCCESS +
                        LogConstants.LOG_STATUS_CODE +
                        APIConstants.SUCCESS);
            } else {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage("Zone is in use");
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Delete Zone" +
                        LogConstants.LOG_BY_NAME +
                        zoneById.getZoneName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_FAILED +
                        LogConstants.LOG_ERROR +
                        APIConstants.NOT_FOUND +
                        LogConstants.LOG_STATUS_CODE +
                        HttpStatus.NOT_ACCEPTABLE.value());
            }
        } catch (CustomValidationException e) {
            genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Delete Zone" +
                    LogConstants.LOG_BY_NAME +
                    zoneById.getZoneName() +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } catch (Exception e) {
            genericDataDTO.setResponseCode(HttpStatus.EXPECTATION_FAILED.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Delete Zone" +
                    LogConstants.LOG_BY_NAME +
                    zoneById.getZoneName() +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } finally {
            MDC.remove("type");
            MDC.remove("userName");
            MDC.remove("traceId");
            MDC.remove("spanId");
        }
        return genericDataDTO;
    }

    @PostMapping("/getAll")
    public GenericDataDTO getAll(@RequestBody PaginationRequestDTO requestDTO, HttpServletRequest req) {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            genericDataDTO = zoneManagementService.getListByPageAndSizeAndSortByAndOrderBy(requestDTO);
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch All Zone" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_SUCCESS +
                    LogConstants.LOG_STATUS_CODE +
                    APIConstants.SUCCESS);
        } catch (CustomValidationException e) {
            genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch All Zone" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } catch (Exception e) {
            genericDataDTO.setResponseCode(HttpStatus.EXPECTATION_FAILED.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch All Zone" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } finally {
            MDC.remove("type");
            MDC.remove("userName");
            MDC.remove("traceId");
            MDC.remove("spanId");
        }
        return genericDataDTO;
    }

    @GetMapping("/getList")
    public GenericDataDTO getList(HttpServletRequest req) {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            genericDataDTO = zoneManagementService.getAllWithOutPagination();
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch List Zone" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_SUCCESS +
                    LogConstants.LOG_STATUS_CODE +
                    APIConstants.SUCCESS);
        } catch (CustomValidationException e) {
            genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch List Zone" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } catch (Exception e) {
            genericDataDTO.setResponseCode(HttpStatus.EXPECTATION_FAILED.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch List Zone" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } finally {
            MDC.remove("type");
            MDC.remove("userName");
            MDC.remove("traceId");
            MDC.remove("spanId");
        }
        return genericDataDTO;
    }

    @GetMapping("/{id}")
    public GenericDataDTO getEntityById(@PathVariable Long id, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            ZoneDTO zoneById = zoneManagementService.getZoneById(id);
            genericDataDTO.setData(zoneById);
            genericDataDTO.setResponseCode(HttpStatus.OK.value());
            genericDataDTO.setResponseMessage("Successful");
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch Zone By Id" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_SUCCESS +
                    LogConstants.LOG_STATUS_CODE +
                    APIConstants.SUCCESS);
        } catch (CustomValidationException e) {
            genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch Zone By Id" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } catch (Exception e) {
            genericDataDTO.setResponseCode(HttpStatus.EXPECTATION_FAILED.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch Zone By Id" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());
        } finally {
            MDC.remove("type");
            MDC.remove("userName");
            MDC.remove("traceId");
            MDC.remove("spanId");
        }
        return genericDataDTO;
    }

    public LoggedInUser getLoggedInUser() {
        LoggedInUser user = null;
        try {
            SecurityContext securityContext = SecurityContextHolder.getContext();
            if (null != securityContext.getAuthentication()) {
                user = ((LoggedInUser) securityContext.getAuthentication().getPrincipal());
            }
        } catch (Exception e) {
            user = null;
        }
        return user;
    }
    @GetMapping("/search")
    public GenericDataDTO searchZone(
            @RequestParam(value = "searchTerm", required = false)
            String searchTerm,
            HttpServletRequest req) {

        TraceContext traceContext = tracer.currentSpan().context();

        MDC.put("type", "Search");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());

        GenericDataDTO genericDataDTO = new GenericDataDTO();

        try {

            genericDataDTO = zoneManagementService.searchZone(searchTerm);

            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Search Zone" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_SUCCESS +
                    LogConstants.LOG_STATUS_CODE +
                    APIConstants.SUCCESS);

        } catch (CustomValidationException e) {

            genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
            genericDataDTO.setResponseMessage(e.getMessage());

            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Search Zone" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.NOT_ACCEPTABLE.value());

        } catch (Exception e) {

            genericDataDTO.setResponseCode(HttpStatus.EXPECTATION_FAILED.value());
            genericDataDTO.setResponseMessage(e.getMessage());

            LOGGER.error(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Search Zone" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_FAILED +
                    APIConstants.ERROR_MESSAGE +
                    e.getMessage() +
                    LogConstants.LOG_STATUS_CODE +
                    HttpStatus.EXPECTATION_FAILED.value());

        } finally {

            MDC.remove("type");
            MDC.remove("userName");
            MDC.remove("traceId");
            MDC.remove("spanId");
        }

        return genericDataDTO;
    }
}
