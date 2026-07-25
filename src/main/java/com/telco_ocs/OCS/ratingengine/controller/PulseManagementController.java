package com.telco_ocs.OCS.ratingengine.controller;

import brave.Tracer;
import brave.propagation.TraceContext;
import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.SoapApi.Dto.GenericDataDTO;
import com.telco_ocs.OCS.kafka.MessageConstants;
import com.telco_ocs.OCS.ratingengine.dto.PulseManagementDTO;
import com.telco_ocs.OCS.services.impl.PulseManagementService;
import com.telco_ocs.OCS.spring.LoggedInUser;
import com.telco_ocs.OCS.utils.APIConstants;
import com.telco_ocs.OCS.utils.CustomValidationException;
import com.telco_ocs.OCS.utils.LogConstants;
import com.telco_ocs.OCS.utils.PaginationRequestDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;


@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+ "/pulsemanagement")
public class PulseManagementController {

    @Autowired
    private Tracer tracer;

    @Autowired
    private PulseManagementService pulseManagementService;

    private static final Logger LOGGER = LoggerFactory.getLogger(PulseManagementController.class);

    // CREATE
    @PostMapping("/save")
    public GenericDataDTO createPulse(@RequestBody PulseManagementDTO entityDTO, HttpServletRequest req) {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Create");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            if (entityDTO.getPulseName().length() > 250) {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage(MessageConstants.INPUT_SIZE_ERROR);
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Create Pulse Management" +
                        LogConstants.LOG_BY_NAME +
                        entityDTO.getPulseName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        APIConstants.ERROR_MESSAGE +
                        MessageConstants.INPUT_SIZE_ERROR +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_STATUS_CODE +
                        HttpStatus.NOT_ACCEPTABLE);
            } else {
                boolean flag = pulseManagementService.duplicateVerifyAtSave(entityDTO.getPulseName());
                if (!flag) {
                    PulseManagementDTO pulseManagementDTO = pulseManagementService.savePulseManagement(entityDTO, null);
                    genericDataDTO.setData(pulseManagementDTO);
                    genericDataDTO.setResponseCode(HttpStatus.OK.value());
                    genericDataDTO.setResponseMessage("Successful");
                    LOGGER.info(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Create Pulse Management" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getPulseName() +
                            LogConstants.REQUEST_BY +
                            getLoggedInUser().getUsername() +
                            LogConstants.LOG_STATUS +
                            LogConstants.LOG_SUCCESS +
                            LogConstants.LOG_STATUS_CODE +
                            APIConstants.SUCCESS);
                } else {
                    genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                    genericDataDTO.setResponseMessage(MessageConstants.PULSE_MANAGEMENT_EXIST);
                    LOGGER.error(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Create Pulse Management" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getPulseName() +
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
                    "Create Pulse Management" +
                    LogConstants.LOG_BY_NAME +
                    entityDTO.getPulseName() +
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
                    "Create Pulse Management" +
                    LogConstants.LOG_BY_NAME + entityDTO.getPulseName() +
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

    // UPDATE
    @PutMapping("/update")
    public GenericDataDTO update(@Valid @RequestParam Long id, @RequestBody PulseManagementDTO entityDTO, BindingResult result,
                                 Authentication authentication, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Update");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            if (entityDTO.getPulseName().length() > 250) {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage(MessageConstants.INPUT_SIZE_ERROR);
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Update Pulse Management" +
                        LogConstants.LOG_BY_NAME +
                        entityDTO.getPulseName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        APIConstants.ERROR_MESSAGE +
                        MessageConstants.INPUT_SIZE_ERROR +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_STATUS_CODE +
                        HttpStatus.NOT_ACCEPTABLE);
            } else {
                boolean flag = pulseManagementService.duplicateVerifyAtEdit(entityDTO.getPulseName(), id);
                if (flag) {
                    PulseManagementDTO pulseManagementDTO = pulseManagementService.updatePulseManagement(entityDTO, id);
                    genericDataDTO.setData(pulseManagementDTO);
                    genericDataDTO.setResponseCode(HttpStatus.OK.value());
                    genericDataDTO.setResponseMessage("Successful");
                    LOGGER.info(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Update Pulse Management" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getPulseName() +
                            LogConstants.REQUEST_BY +
                            getLoggedInUser().getUsername() +
                            LogConstants.LOG_STATUS +
                            LogConstants.LOG_SUCCESS +
                            LogConstants.LOG_STATUS_CODE +
                            APIConstants.SUCCESS);
                } else {
                    genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                    genericDataDTO.setResponseMessage(MessageConstants.PULSE_MANAGEMENT_EXIST);
                    LOGGER.error(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Update Pulse Management" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getPulseName() +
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
                    "Update Pulse Management" +
                    LogConstants.LOG_BY_NAME +
                    entityDTO.getPulseName() +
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
                    "Update Pulse Management" +
                    LogConstants.LOG_BY_NAME + entityDTO.getPulseName() +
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

    // DELETE
    @DeleteMapping("/delete")
    public GenericDataDTO delete(@RequestParam Long id, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Delete");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        PulseManagementDTO pulseManagementDTO = pulseManagementService.getPulseManagementById(id);
        try {
            boolean flag = pulseManagementService.deleteVerification(id);
            if (!flag) {
                pulseManagementService.deleteById(id);
                genericDataDTO.setData(null);
                genericDataDTO.setResponseCode(HttpStatus.OK.value());
                genericDataDTO.setResponseMessage("Successful");
                LOGGER.info(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Delete Pulse Management" +
                        LogConstants.LOG_BY_NAME +
                        pulseManagementDTO.getPulseName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_SUCCESS +
                        LogConstants.LOG_STATUS_CODE +
                        APIConstants.SUCCESS);
            } else {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage(MessageConstants.PULSE_MANAGEMENT_EXIST);
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Delete Pulse Management" +
                        LogConstants.LOG_BY_NAME +
                        pulseManagementDTO.getPulseName() +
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
                    "Delete Pulse Management" +
                    LogConstants.LOG_BY_NAME +
                    pulseManagementDTO.getPulseName() +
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
                    "Delete Pulse Management" +
                    LogConstants.LOG_BY_NAME +
                    pulseManagementDTO.getPulseName() +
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
            genericDataDTO = pulseManagementService.getListByPageAndSizeAndSortByAndOrderBy(requestDTO);
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch All Pulse Management" +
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
                    "Fetch All Pulse Management" +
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
                    "Fetch All Pulse Management" +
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
            genericDataDTO = pulseManagementService.getAllWithOutPagination();
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch List Pulse Management" +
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
                    "Fetch List Pulse Management" +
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
                    "Fetch List Pulse Management" +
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

    // READ ONE
    @GetMapping("/{id}")
//    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE + "\")")
    public GenericDataDTO getEntityById(@PathVariable Long id, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            PulseManagementDTO pulseManagementDTO = pulseManagementService.getPulseManagementById(id);
            genericDataDTO.setData(pulseManagementDTO);
            genericDataDTO.setResponseCode(HttpStatus.OK.value());
            genericDataDTO.setResponseMessage("Successful");
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch Pulse Management By Id" +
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
                    "Fetch Pulse Management By Id" +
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
                    "Fetch Pulse Management By Id" +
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

    @GetMapping("/getList/{type}")
    public GenericDataDTO getList(@PathVariable String type, HttpServletRequest req) {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            genericDataDTO = pulseManagementService.getAllWithOutPagination(type);
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch List Pulse Management" +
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
                    "Fetch List Pulse Management" +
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
                    "Fetch List Pulse Management" +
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
    @GetMapping("/search")
    public GenericDataDTO searchPulseManagement(
            @RequestParam(value = "searchTerm", required = false) String searchTerm,
            HttpServletRequest req) {

        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Search");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());

        GenericDataDTO genericDataDTO = new GenericDataDTO();

        try {
            genericDataDTO = pulseManagementService.searchPulseManagement(searchTerm);

            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Search Pulse Management" +
                    LogConstants.REQUEST_BY +
                    getLoggedInUser().getUsername() +
                    LogConstants.LOG_STATUS +
                    LogConstants.LOG_SUCCESS +
                    LogConstants.LOG_STATUS_CODE +
                    APIConstants.SUCCESS);

        } catch (CustomValidationException e) {
            genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error("Search error: {}", e.getMessage());
        } catch (Exception e) {
            genericDataDTO.setResponseCode(HttpStatus.EXPECTATION_FAILED.value());
            genericDataDTO.setResponseMessage(e.getMessage());
            LOGGER.error("Search error: {}", e.getMessage());
        } finally {
            MDC.remove("type");
            MDC.remove("userName");
            MDC.remove("traceId");
            MDC.remove("spanId");
        }

        return genericDataDTO;
    }
}
