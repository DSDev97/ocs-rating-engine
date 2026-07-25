package com.telco_ocs.OCS.ratingengine.controller;

import brave.Tracer;
import brave.propagation.TraceContext;
import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.SoapApi.Dto.GenericDataDTO;
import com.telco_ocs.OCS.kafka.MessageConstants;
import com.telco_ocs.OCS.mvno.Repository.MvnoRepository;
import com.telco_ocs.OCS.ratingengine.dto.RatePackageDTO;
import com.telco_ocs.OCS.services.impl.RatePackageService;
import com.telco_ocs.OCS.spring.LoggedInUser;
import com.telco_ocs.OCS.utils.*;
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
@CrossOrigin(origins = "*")
@RequestMapping(path= UrlConstants.BASE_API_URL+ "/ratepackage")
public class RatePackageController {

    private static final Logger LOGGER = LoggerFactory.getLogger(RatePackageController.class);

    @Autowired
    private Tracer tracer;

    /**
     * The Mvno repository.
     */
    @Autowired
    MvnoRepository mvnoRepository;

    /**
     * The Rate package service.
     */
    @Autowired
    RatePackageService ratePackageService;

    /**
     * Gets module name for log.
     *
     * @return the module name for log
     */
    public String getModuleNameForLog() {
        return "[RatePackageController]";
    }

    /**
     * Save generic data dto.
     *
     * @param entityDTO the entity dto
     * @param req       the req
     * @return the generic data dto
     * @throws Exception the exception
     */
//    @PreAuthorize("validatePermission(\"" + AclConstants.OPERATION_RATE_PACKAGE_ALL + "\",\"" + AclConstants.OPERATION_RATE_PACKAGE_ADD + "\")")
    @PostMapping("/save")
//    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE_CREATE + "\")")
    public GenericDataDTO save(@Valid @RequestBody RatePackageDTO entityDTO, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Create");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            if (entityDTO.getPackageName().length() > 250) {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage(MessageConstants.INPUT_SIZE_ERROR);
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Create Rate Package" +
                        LogConstants.LOG_BY_NAME +
                        entityDTO.getPackageName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        APIConstants.ERROR_MESSAGE +
                        MessageConstants.INPUT_SIZE_ERROR +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_STATUS_CODE +
                        HttpStatus.NOT_ACCEPTABLE);
            } else {
                boolean flag = ratePackageService.duplicateVerifyAtSave(entityDTO.getPackageName());
                if (!flag) {
                    RatePackageDTO ratePackageDTO = ratePackageService.saveRatePackage(entityDTO);
                    genericDataDTO.setData(ratePackageDTO);
                    genericDataDTO.setResponseCode(HttpStatus.OK.value());
                    genericDataDTO.setResponseMessage("Successful");
                    LOGGER.info(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Create Rate Package" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getPackageName() +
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
                            "Create Rate Package" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getPackageName() +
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
                    "Create Rate Package" +
                    LogConstants.LOG_BY_NAME +
                    entityDTO.getPackageName() +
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
                    "Create Rate Package" +
                    LogConstants.LOG_BY_NAME + entityDTO.getPackageName() +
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
     *
     * @param id             the id
     * @param entityDTO      the entity dto
     * @param result         the result
     * @param authentication the authentication
     * @param req            the req
     * @return the generic data dto
     * @throws Exception the exception
     */
//    @PreAuthorize("validatePermission(\"" + AclConstants.OPERATION_RATE_PACKAGE_ALL + "\",\"" + AclConstants.OPERATION_RATE_PACKAGE_EDIT + "\")")
    @PutMapping("/update")
//    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE_EDIT + "\")")
    public GenericDataDTO update( @RequestParam Long id, @RequestBody RatePackageDTO entityDTO, BindingResult result,
                                 Authentication authentication, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Update");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            if (entityDTO.getPackageName().length() > 250) {
                genericDataDTO.setResponseCode(HttpStatus.NOT_ACCEPTABLE.value());
                genericDataDTO.setResponseMessage(MessageConstants.INPUT_SIZE_ERROR);
                LOGGER.error(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Update Rate Package" +
                        LogConstants.LOG_BY_NAME +
                        entityDTO.getPackageName() +
                        LogConstants.REQUEST_BY +
                        getLoggedInUser().getUsername() +
                        APIConstants.ERROR_MESSAGE +
                        MessageConstants.INPUT_SIZE_ERROR +
                        LogConstants.LOG_STATUS +
                        LogConstants.LOG_STATUS_CODE +
                        HttpStatus.NOT_ACCEPTABLE);
            } else {
                boolean flag = ratePackageService.duplicateVerifyAtEdit(entityDTO.getPackageName(), id);
                if (flag) {
                    RatePackageDTO ratePackageDTO = ratePackageService.updateRatePackage(entityDTO, id);
                    genericDataDTO.setData(ratePackageDTO);
                    genericDataDTO.setResponseCode(HttpStatus.OK.value());
                    genericDataDTO.setResponseMessage("Successful");
                    LOGGER.info(LogConstants.REQUEST_FROM +
                            req.getHeader("requestFrom") +
                            LogConstants.REQUEST_FOR +
                            "Update Rate Package" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getPackageName() +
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
                            "Update Rate Package" +
                            LogConstants.LOG_BY_NAME +
                            entityDTO.getPackageName() +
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
                    "Update Rate Package" +
                    LogConstants.LOG_BY_NAME +
                    entityDTO.getPackageName() +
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
                    "Update Rate Package" +
                    LogConstants.LOG_BY_NAME + entityDTO.getPackageName() +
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
     *
     * @param id  the id
     * @param req the req
     * @return the generic data dto
     * @throws Exception the exception
     */
    @DeleteMapping("/delete")
//    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE_DELETE + "\")")
    public GenericDataDTO delete(@RequestParam Long id, HttpServletRequest req) throws Exception {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Delete");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        RatePackageDTO ratePackageById = ratePackageService.getRatePackageById(id);
        try {
            boolean flag = ratePackageService.deleteVerification(id);
            if (!flag) {
                ratePackageService.deleteRatePackage(id);
                genericDataDTO.setData(null);
                genericDataDTO.setResponseCode(HttpStatus.OK.value());
                genericDataDTO.setResponseMessage("Successful");
                LOGGER.info(LogConstants.REQUEST_FROM +
                        req.getHeader("requestFrom") +
                        LogConstants.REQUEST_FOR +
                        "Delete Rate Package" +
                        LogConstants.LOG_BY_NAME +
                        ratePackageById.getPackageName() +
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
                        "Delete Rate Package" +
                        LogConstants.LOG_BY_NAME +
                        ratePackageById.getPackageName() +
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
                    "Delete Rate Package" +
                    LogConstants.LOG_BY_NAME +
                    ratePackageById.getPackageName() +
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
                    "Delete Rate Package" +
                    LogConstants.LOG_BY_NAME +
                    ratePackageById.getPackageName() +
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
     *
     * @param requestDTO the request dto
     * @param req        the req
     * @return the all
     */
//Get All Rate Package With Pagination
    //@PreAuthorize("validatePermission(\"" + AclConstants.OPERATION_RATE_PACKAGE_ALL + "\",\"" + AclConstants.OPERATION_RATE_PACKAGE_VIEW + "\")")
//    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE_LIST + "\")")
    @PostMapping("/getAll")
    public GenericDataDTO getAll(@RequestBody PaginationRequestDTO requestDTO, HttpServletRequest req) {
        TraceContext traceContext = tracer.currentSpan().context();
        MDC.put("type", "Fetch");
        MDC.put("userName", getLoggedInUser().getUsername());
        MDC.put(LogConstants.TRACE_ID, req.getHeader(LogConstants.TRACE_ID));
        MDC.put("spanId", traceContext.spanIdString());
        GenericDataDTO genericDataDTO = new GenericDataDTO();
        try {
            genericDataDTO = ratePackageService.getListByPageAndSizeAndSortByAndOrderBy(requestDTO);
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch All Rate Package" +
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
                    "Fetch All Rate Package" +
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
                    "Fetch All Rate Package" +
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
            genericDataDTO = ratePackageService.getAllWithOutPagination();
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch List Rate Package" +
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
                    "Fetch List Rate Package" +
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
                    "Fetch List Rate Package" +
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
     * Search generic data dto.
     *
     * @param page      the page
     * @param pageSize  the page size
     * @param sortOrder the sort order
     * @param sortBy    the sort by
     * @param filter    the filter
     * @param req       the req
     * @return the generic data dto
     */
//    @PreAuthorize("validatePermission(\"" + AclConstants.OPERATION_RATE_PACKAGE_ALL + "\",\"" + AclConstants.OPERATION_RATE_PACKAGE_VIEW + "\")")
//    @PreAuthorize("validatePermission(\"" + MenuConstants.RATE_PACKAGE + "\")")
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
            genericDataDTO = ratePackageService.searchRatePackage(page, pageSize, sortOrder, sortBy, filter);
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Search Rate Package" +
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
                    "Search Rate Package" +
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
                    "Search Rate Package" +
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
     * Gets entity by id.
     *
     * @param id  the id
     * @param req the req
     * @return the entity by id
     * @throws Exception the exception
     */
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
            RatePackageDTO ratePackageById = ratePackageService.getRatePackageById(id);
            genericDataDTO.setData(ratePackageById);
            genericDataDTO.setResponseCode(HttpStatus.OK.value());
            genericDataDTO.setResponseMessage("Successful");
            LOGGER.info(LogConstants.REQUEST_FROM +
                    req.getHeader("requestFrom") +
                    LogConstants.REQUEST_FOR +
                    "Fetch Rate Package By Id" +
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
                    "Fetch Rate Package By Id" +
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
                    "Fetch Rate Package By Id" +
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
     *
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

    @GetMapping("/search")
    public GenericDataDTO searchRatePackage(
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

            genericDataDTO =
                    ratePackageService.searchRatePackage(searchTerm);

            LOGGER.info("Search Rate Package Success");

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
