package com.telco_ocs.OCS.ratingengine.controller;

import brave.Tracer;
import brave.propagation.TraceContext;
import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.SoapApi.Dto.GenericDataDTO;
import com.telco_ocs.OCS.aaa.constant.MenuConstants;
import com.telco_ocs.OCS.kafka.MessageConstants;
import com.telco_ocs.OCS.mvno.Repository.MvnoRepository;
import com.telco_ocs.OCS.ratingengine.dto.RatePackageGroupDTO;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroup;
import com.telco_ocs.OCS.services.impl.RatePackageGroupService;
import com.telco_ocs.OCS.spring.LoggedInUser;
import com.telco_ocs.OCS.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * The type Rate package group controller.
 */

@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+ "/ratepackagegroup")
@Slf4j
public class RatePackageGroupController {

    private static final Logger LOGGER = LoggerFactory.getLogger(RatePackageGroupController.class);

    @Autowired
    private Tracer tracer;

    /**
     * The Mvno repository.
     */
    @Autowired
    MvnoRepository mvnoRepository;

    /**
     * The Rate package group service.
     */
    @Autowired
    RatePackageGroupService ratePackageGroupService;

    /**
     * Gets module name for log.
     * @return the module name for log
     */
    public String getModuleNameForLog() {
        return "[RatePackageController]";
    }

    /**
     * Save generic data dto.
     * @param entityDTO the entity dto
     * @param req the req
     * @return the generic data dto
     * @throws Exception the exception
     */
//    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE_GROUP_CREATE + "\")")
    @PostMapping("/save")
    public GenericDataDTO save(@Valid @RequestBody RatePackageGroupDTO entityDTO, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Create");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            if (entityDTO.getGroupName().length() > 250) {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage(MessageConstants.INPUT_SIZE_ERROR);
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Create Rate Package Group" +
                        LogConstants.LOG_BY_NAME +
                        entityDTO.getGroupName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        APIConstants.ERROR_MESSAGE +
                        MessageConstants.INPUT_SIZE_ERROR +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_STATUS_CODE +
                        HttpStatus.NOT_ACCEPTABLE);
            } else {
                boolean flag = ratePackageGroupService.validateDuplicateGroupName(entityDTO.getGroupName());
                if (!flag) {
                    RatePackageGroupDTO ratePackageGroupDTO = ratePackageGroupService.saveRatePackageGroup(entityDTO);
                    genericDataDTO.setData(ratePackageGroupDTO);
                    genericDataDTO.setResponseCode(HttpStatus.OK.value());
                    genericDataDTO.setResponseMessage("Successful");
                    LOGGER.info(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Create Rate Package Group" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getGroupName() +
                            LogConstants.REQUEST_BY +
                            getLoggedInUser().getUsername() +
                            LogConstants.LOG_STATUS +
                            LogConstants.LOG_SUCCESS +
                            LogConstants.LOG_STATUS_CODE +
                            APIConstants.SUCCESS);
                } else {
                    genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                    genericDataDTO.setResponseMessage(MessageConstants.RATE_PACKAGE_GROUP_EXIST);
                    LOGGER.error(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Create Rate Package Group" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getGroupName() +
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
                    "Create Rate Package Group" +
                    LogConstants.LOG_BY_NAME +
                    entityDTO.getGroupName() +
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
                    "Create Rate Package Group" +
                    LogConstants.LOG_BY_NAME + entityDTO.getGroupName() +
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

    /**
     * Update generic data dto.
     * @param id the id
     * @param entityDTO the entity dto
     * @param authentication the authentication
     * @param req the req
     * @return the generic data dto
     * @throws Exception the exception
     */
    @PutMapping("/update")
//    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE_EDIT + "\")")
    public GenericDataDTO update(@Valid @RequestParam Long id, @RequestBody RatePackageGroupDTO entityDTO,
                                 Authentication authentication, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Create");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            if (entityDTO.getGroupName().length() > 250) {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage(MessageConstants.INPUT_SIZE_ERROR);
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Update Rate Package Group" +
                        LogConstants.LOG_BY_NAME +
                        entityDTO.getGroupName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        APIConstants.ERROR_MESSAGE +
                        MessageConstants.INPUT_SIZE_ERROR +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_STATUS_CODE +
                        HttpStatus.NOT_ACCEPTABLE);
            } else {
                boolean flag = ratePackageGroupService.duplicateVerifyAtEdit(entityDTO.getGroupName(), id);
                if (flag) {
                    RatePackageGroupDTO ratePackageGroupDTO = ratePackageGroupService.updateRatePackageGroup(entityDTO, id);
                    genericDataDTO.setData(ratePackageGroupDTO);
                    genericDataDTO.setResponseCode(HttpStatus.OK.value());
                    genericDataDTO.setResponseMessage("Successful");
                    LOGGER.info(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Update Rate Package Group" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getGroupName() +
                            LogConstants.REQUEST_BY +
                            getLoggedInUser().getUsername() +
                            LogConstants.LOG_STATUS +
                            LogConstants.LOG_SUCCESS +
                            LogConstants.LOG_STATUS_CODE +
                            APIConstants.SUCCESS);
                } else {
                    genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                    genericDataDTO.setResponseMessage(MessageConstants.RATE_PACKAGE_GROUP_EXIST);
                    LOGGER.error(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Update Rate Package Group" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getGroupName() +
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
                    "Update Rate Package Group" +
                    LogConstants.LOG_BY_NAME +
                    entityDTO.getGroupName() +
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
                    "Update Rate Package Group" +
                    LogConstants.LOG_BY_NAME + entityDTO.getGroupName() +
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

    /**
     * Delete generic data dto.
     * @param id the id
     * @param req the req
     * @return the generic data dto
     * @throws Exception the exception
     */
    @DeleteMapping("/delete")
//    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE_GROUP_DELETE + "\")")
    public GenericDataDTO delete(@RequestParam Long id, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Delete");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        RatePackageGroupDTO ratePackageGroupDTO = ratePackageGroupService.getRatePackageById(id);
        try {
            boolean flag = ratePackageGroupService.deleteVerification(id);
            if (!flag) {
                ratePackageGroupService.deleteRatePackage(id);
                RatePackageGroup ratePackage = new RatePackageGroup();
                ratePackage.setIsDeleted(true);
                ratePackage.setGroupId(id);
                genericDataDTO.setResponseMessage("Successful");
                genericDataDTO.setData(null);
                genericDataDTO.setResponseCode(HttpStatus.OK.value());
                LOGGER.info(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Delete Rate Package Group" +
                        LogConstants.LOG_BY_NAME +
                        ratePackageGroupDTO.getGroupName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_SUCCESS +
                        LogConstants.LOG_STATUS_CODE +
                        APIConstants.SUCCESS);
            } else {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage(MessageConstants.RATE_PACKAGE_EXIST);
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Delete Rate Package Group" +
                        LogConstants.LOG_BY_NAME +
                        ratePackageGroupDTO.getGroupName() +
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
                    "Delete Rate Package Group" +
                    LogConstants.LOG_BY_NAME +
                    ratePackageGroupDTO.getGroupName() +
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
                    "Delete Rate Package Group" +
                    LogConstants.LOG_BY_NAME +
                    ratePackageGroupDTO.getGroupName() +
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

    /**
     * Gets all.
     * @param requestDTO the request dto
     * @param req the req
     * @return the all
     */
    @PostMapping("/getAll")
    //@PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE_GROUP_LIST + "\")")
    public GenericDataDTO getAll(@RequestBody PaginationRequestDTO requestDTO, HttpServletRequest req) {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            genericDataDTO = ratePackageGroupService.getListByPageAndSizeAndSortByAndOrderBy(requestDTO);
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch All Rate Package Group" +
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
                    "Fetch All Rate Package Group" +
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
                    "Fetch All Rate Package Group" +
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

    /**
     * Gets logged in user.
     * @return the logged in user
     */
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


    /**
     * Gets all.
     * @param req the req
     * @return the all
     */
    @GetMapping("/getList")
    public GenericDataDTO getList(HttpServletRequest req) {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            genericDataDTO = ratePackageGroupService.getAllWithOutPagination();
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch List Rate Package Group" +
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
                    "Fetch List Rate Package Group" +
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
                    "Fetch List Rate Package Group" +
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
//    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE + "\")")
    public GenericDataDTO getEntityById(@PathVariable Long id, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            RatePackageGroupDTO ratePackageGroupDTO = ratePackageGroupService.getRatePackageById(id);
            genericDataDTO.setData(ratePackageGroupDTO);
            genericDataDTO.setResponseCode(HttpStatus.OK.value());
            genericDataDTO.setResponseMessage("Successful");
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch Rate Package Group By Id" +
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
                    "Fetch Rate Package Group By Id" +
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
                    "Fetch Rate Package Group By Id" +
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

    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE_GROUP_LIST + "\")")
    public GenericDataDTO search(@RequestParam(required = false, defaultValue = "${request.defaultPage}") Integer page
            , @RequestParam(required = false, defaultValue = "${request.defaultPageSize}") Integer pageSize
            , @RequestParam(required = false, defaultValue = "${request.defaultSortOrder}") Integer sortOrder
            , @RequestParam(required = false, defaultValue = "${request.defaultSortBy}") String sortBy
            , @RequestBody GenericSearchModel filter, HttpServletRequest req) {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            genericDataDTO = ratePackageGroupService.searchRatePackage(page, pageSize, sortOrder, sortBy, filter);
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Search Rate Package Group" +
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
                    "Search Rate Package Group" +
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
                    "Search Rate Package Group" +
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


    /**
     * Gets all.
     * @param req the req
     * @return the all
     */
    @GetMapping("/getList/{serviceType}")
    public GenericDataDTO getListByServiceType(@PathVariable String serviceType , HttpServletRequest req) {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            genericDataDTO = ratePackageGroupService.getAllByServiceType(serviceType);
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch List Rate Package Group" +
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
                    "Fetch List Rate Package Group" +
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
                    "Fetch List Rate Package Group" +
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
    public GenericDataDTO searchRatePackageGroup(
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

            genericDataDTO = ratePackageGroupService.searchRatePackageGroup(searchTerm);

            LOGGER.info("Search Rate Package Group Success");

        } catch (Exception e) {

            genericDataDTO.setResponseCode(
                    HttpStatus.EXPECTATION_FAILED.value());

            genericDataDTO.setResponseMessage(e.getMessage());

        } finally {

            MDC.remove("type");
            MDC.remove("userName");
            MDC.remove("traceId");
            MDC.remove("spanId");
        }

        return genericDataDTO;
    }
}
