package com.telco_ocs.OCS.services.impl;

import com.telco_ocs.OCS.CronJobs.PostPaidPlanExpireryJob;
import com.telco_ocs.OCS.aaa.data.CustomerData;
import com.telco_ocs.OCS.aaa.data.CustomerPlanData;
import com.telco_ocs.OCS.aaa.db.DBAuthenticationDriver;
import com.telco_ocs.OCS.entity.*;
import com.telco_ocs.OCS.helper.changeUserData;
import com.telco_ocs.OCS.kafka.CustomMessage;
import com.telco_ocs.OCS.repository.*;
import com.telco_ocs.OCS.services.CustomerService;
import com.telco_ocs.OCS.utils.CommonConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class CustomersServiceImpl {

    @Autowired
    private CustomersRepository customersRepository;
    @Autowired
    private CustQuotaDetailsRepository custQuotaDetailsRepository;

    @Autowired
    private MacAddressMappingRepository macAddressMappingRepository;

    @Autowired
    private CustomerService customerService;

    @Autowired
    private CustomerLocationMappingRepository customerLocationMappingRepository;

    @Autowired
    private PostpaidPlanRepository postpaidPlanRepository;

    @Autowired
    private CustPlanMappingServiceImpl custPlanMappingService;
    @Autowired
    private PostPaidPlanExpireryJob postPaidPlanExpireryJob;
    @Autowired
    private CustomerServiceMappingRepository customerServiceMappingRepository;

    @Autowired
    CustIpMappingRepo custIpMappingRepo;

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Autowired
    private CustSmsDetailsRepository custSmsDetailsRepository;

    @Autowired
    private CustVoiceDetailsRepository custVoiceDetailsRepository;

    private static final Logger log = LoggerFactory.getLogger(CustomersServiceImpl.class);

    @Transactional
    public Customers saveSubscriber(CustomMessage message) {
        try {
            String parentQuotaDtls = "individual";
            Map<String, Object> data = message.getCustomerData();
            if (data != null) {
                log.info("[TRANSACTION A] saveSubscriber started for username: {}", data.get("username"));
            }
            if (message.getCustomerData() != null) {
                Customers customers = new Customers(message);
//                if (data.get("parentcustid") != null) {
//                    Customers parentCustomers = customersRepository.getOne(Integer.parseInt(data.get("parentcustid").toString()));
//                    if (parentCustomers != null)
//                        customers.setParentCustomers(parentCustomers);
//                }

                if (data.get("parentcustid") != null) {
                    Integer parentId = Integer.parseInt(data.get("parentcustid").toString());
                    Optional<Customers> parentOpt = customersRepository.findById(parentId);
                    parentOpt.ifPresent(customers::setParentCustomers);

                }
                Customers customer = customersRepository.save(customers);
                log.info("[TRANSACTION A] saveSubscriber - Customer entity successfully saved. CustID: {}, Username: {}", customer.getId(), customer.getUsername());
                List<MacAddressMapping> macAddressMappings = new ArrayList<>();
                if (customer.getMacAddressMappingList().size() > 0) {
                    for (MacAddressMapping macAddressMapping : customer.getMacAddressMappingList()) {
                        MacAddressMapping macAddressMappingValue = new MacAddressMapping();
                        macAddressMappingValue.setMacAddressId(macAddressMapping.getMacAddressId());
                        macAddressMappingValue.setMacAddress(macAddressMapping.getMacAddress());
                        macAddressMappingValue.setCustomerId(customer.getId().longValue());
                        macAddressMappingValue.setCreatedBy(customer.getCreatedByName());
                        macAddressMappingValue.setCreateDate(Timestamp.valueOf(LocalDateTime.now()));
                        macAddressMappingValue.setLastModificationDate(Timestamp.valueOf(LocalDateTime.now()));
                        macAddressMappingValue.setLastModifiedBy(customer.getCreatedByName());
                        macAddressMappingValue.setNormalizeMac(normalizeMacAddress(macAddressMapping.getMacAddress()));
                        macAddressMappings.add(macAddressMappingValue);
                    }
                }
                if (data.get("custLocationMappingList") != null) {
                    List custLocMap = (List) data.get("custLocationMappingList");
                    if (!CollectionUtils.isEmpty(custLocMap)) {
                        List<CustomerLocationMapping> newcustomerLocationMappings = customerLocationMappingRepository.findByCustId(customer.getId().longValue());
                        if (!CollectionUtils.isEmpty(newcustomerLocationMappings)) {
                            customerLocationMappingRepository.deleteInBatch(newcustomerLocationMappings);
                        }
                        List<CustomerLocationMapping> customerLocationMappings = new ArrayList<>();
                        for (int i = 0; i < custLocMap.size(); i++) {
                            CustomerLocationMapping customerLocationMapping = new CustomerLocationMapping((Map) custLocMap.get(i), customer.getId().longValue());
                            customerLocationMappings.add(customerLocationMapping);
                        }
                        if (!CollectionUtils.isEmpty(customerLocationMappings)) {
                            customerLocationMappingRepository.saveAll(customerLocationMappings);
                        }

                    } else {
                        List<CustomerLocationMapping> newcustomerLocationMappings = customerLocationMappingRepository.findByCustId(customer.getId().longValue());
                        if (!CollectionUtils.isEmpty(newcustomerLocationMappings)) {
                            customerLocationMappingRepository.deleteInBatch(newcustomerLocationMappings);
                        }
                    }
                }
                if (data.get(CommonConstants.CUST_IP_MAPPING_LIST) != null) {
                    List<Map<String, Object>> custIpMappingList = (List<Map<String, Object>>) data.get(CommonConstants.CUST_IP_MAPPING_LIST);
                    List<CustIpMapping> custIpMappings = new ArrayList<>();
                    for (Map<String, Object> custIpMappingData : custIpMappingList) {
                        CustIpMapping custIpMapping = new CustIpMapping();
                        custIpMapping.setId((Integer) custIpMappingData.get("id"));
                        custIpMapping.setIpType((String) custIpMappingData.get("ipType"));
                        custIpMapping.setIpAddress((String) custIpMappingData.get("ipAddress"));
                        custIpMapping.setCustid((Integer) custIpMappingData.get("custid"));

                        // Set other properties similarly
                        custIpMappings.add(custIpMapping);
                    }
                    for (CustIpMapping custIpMapping : custIpMappings) {
                        custIpMappingRepo.save(custIpMapping);
                    }
                }

                macAddressMappingRepository.saveAll(macAddressMappings);
                try {
                    if (data.containsKey("isCustomerCreated") && !data.get("isCustomerCreated").toString().equalsIgnoreCase("true")) {
                        DBAuthenticationDriver dbAuth = new DBAuthenticationDriver();
                        CustomerData custRetrunData = dbAuth.getDBCustomer(null, customer.getMvnoId(), customer.getId().toString(), null, false);
                        changeUserData changeUserData = new changeUserData(customer.getUsername(),
                                Long.valueOf(customer.getMvnoId()));
                        List<changeUserData> userList = new ArrayList<changeUserData>();
                        userList.add(changeUserData);
                        //SUP-1359: As Per ACT if status updated from Update customer then
//                        if (customer.getStatus().equalsIgnoreCase("Active"))
//                            customerService.CoADMSupport(userList, "COA", custRetrunData, CommonConstants.EVENTCONSTANTS.CUSTOMER_STATUS_ACTIVE);
//                        else if (customer.getStatus().equalsIgnoreCase("InActive"))
//                            customerService.CoADMSupport(userList, "COA", custRetrunData, CommonConstants.EVENTCONSTANTS.CUSTOMER_STATUS_INACTIVE);
//                        else if (customer.getStatus().equalsIgnoreCase("Suspend"))
//                            customerService.CoADMSupport(userList, "COA", custRetrunData, CommonConstants.EVENTCONSTANTS.CUSTOMER_STATUS_SUSPEND);
//                        else if (customer.getStatus().equalsIgnoreCase("Terminate"))
//                            customerService.terminatSessionAfterCustomerStatusChange(customer, customer.getUsername());
                    }
                } catch (Exception e) {
                    log.error("Exception when save customer: " + customer.getUsername() + " status: "
                            + customer.getStatus());
                }
                if (parentQuotaDtls != null)
                    customer.setParentQuotaType(parentQuotaDtls);
                //save Customer plan Data
                List<CustPlanMappping> savedPlanMappings = new ArrayList<>();
                if (message.getCustomerData() != null && message.getCustomerData().containsKey("planMappingList") && message.getCustomerData().get("planMappingList") != null) {
                    List<Map<String, Object>> planDataList = (List<Map<String, Object>>) data.get("planMappingList");
                    for (Map<String, Object> planData : planDataList) {
                        planData.put("custid", customer.getId());
                        planData.put("quotaDtls", planData.get("quotaList"));
                        message.setData(planData);
                        if (message.getOperation() == null) {
                            message.setOperation("");
                        }
                        CustPlanMappping mappping = custPlanMappingService.save(message, message.getOperation());
                        if (mappping != null) {
                            savedPlanMappings.add(mappping);
                        }
                        postPaidPlanExpireryJob.updateCustomerNextQuotaDate(customers, mappping);
                        log.info("[TRANSACTION A] saveSubscriber - Saving plan mapping (id: {}) for customer...", planData.get("id"));
                        log.info("[TRANSACTION A] saveSubscriber - Plan mapping (id: {}) successfully saved. CustPlanMapping ID: {}", planData.get("id"), mappping != null ? mappping.getId() : null);
                    }
                }

                // Save Quota details unconditionally
                List<CustQuotaDetails> allQuotaDetailsToSave = new ArrayList<>();
                if (message.getCustomerData() != null && message.getCustomerData().containsKey("planMappingList") && message.getCustomerData().get("planMappingList") != null) {
                    List<Map<String, Object>> planDataList = (List<Map<String, Object>>) data.get("planMappingList");
                    for (Map<String, Object> planData : planDataList) {
                        if (planData.get("quotaList") != null) {
                            List<Map<String, Object>> quotaListMap = (List<Map<String, Object>>) planData.get("quotaList");
                            for (Map<String, Object> quotaMap : quotaListMap) {
                                quotaMap.put("customer", customer.getId());
                                CustQuotaDetails quota = objectMapper.convertValue(quotaMap, CustQuotaDetails.class);
                                quota.setCustid(customer.getId());
                                
                                // Link to the saved CustPlanMapping
                                if (planData.get("id") != null) {
                                    Long planMappingId = Long.parseLong(planData.get("id").toString());
                                    for (CustPlanMappping mapping : savedPlanMappings) {
                                        if (mapping.getId() != null && mapping.getId().equals(planMappingId)) {
                                            quota.setCustPlanMappping(mapping);
                                            break;
                                        }
                                    }
                                }
                                allQuotaDetailsToSave.add(quota);
                            }
                        }
                    }
                }
                if (!allQuotaDetailsToSave.isEmpty()) {
                    log.info("[TRANSACTION A] saveSubscriber - Saving {} Quota details to repository...", allQuotaDetailsToSave.size());
                    custQuotaDetailsRepository.saveAll(allQuotaDetailsToSave);
                    log.info("[TRANSACTION A] saveSubscriber - Successfully saved Quota details.");
                }

                // Deserialize and Save CustomerServiceMapping
                List<CustomerServiceMapping> customerServiceMappingList = new ArrayList<>();
                if (data.get("customerServiceMappingList") != null) {
                    List<Map<String, Object>> list = (List<Map<String, Object>>) data.get("customerServiceMappingList");
                    for (Map<String, Object> map : list) {
                        CustomerServiceMapping mapping = objectMapper.convertValue(map, CustomerServiceMapping.class);
                        customerServiceMappingList.add(mapping);
                    }
                }
                if (data.get("customerServiceMapping") != null) {
                    CustomerServiceMapping mapping = objectMapper.convertValue(data.get("customerServiceMapping"), CustomerServiceMapping.class);
                    customerServiceMappingList.add(mapping);
                }

                log.info("[TRANSACTION A] saveSubscriber - Starting CustomerServiceMapping mapping for customer: {}", customer.getUsername());
                List<CustomerServiceMapping> serviceMappingsToSave = addCustServiceMapping(customerServiceMappingList, customer);
                log.info("[TRANSACTION A] saveSubscriber - Mapped {} customer service mapping(s) to save.", serviceMappingsToSave.size());

                if (!serviceMappingsToSave.isEmpty()) {
                    log.info("[TRANSACTION A] saveSubscriber - Saving {} customer service mapping(s) to repository...", serviceMappingsToSave.size());
                    customerServiceMappingRepository.saveAll(serviceMappingsToSave);
                    log.info("[TRANSACTION A] saveSubscriber - Successfully saved customer service mapping(s).");
                } else {
                    log.warn("[TRANSACTION A] saveSubscriber - No customer service mapping records to save.");
                }

                // Deserialize SMS Details
                List<CustSmsDetails> smsDetailsList = new ArrayList<>();
                if (data.get("custSmsDetailsList") != null) {
                    List<Map<String, Object>> list = (List<Map<String, Object>>) data.get("custSmsDetailsList");
                    for (Map<String, Object> map : list) {
                        CustSmsDetails sms = objectMapper.convertValue(map, CustSmsDetails.class);
                        smsDetailsList.add(sms);
                    }
                }
                if (data.get("custSmsDetails") != null) {
                    CustSmsDetails sms = objectMapper.convertValue(data.get("custSmsDetails"), CustSmsDetails.class);
                    smsDetailsList.add(sms);
                }

                // Deserialize Voice Details
                List<CustVoiceDetails> voiceDetailsList = new ArrayList<>();
                if (data.get("custVoiceDetailsList") != null) {
                    List<Map<String, Object>> list = (List<Map<String, Object>>) data.get("custVoiceDetailsList");
                    for (Map<String, Object> map : list) {
                        CustVoiceDetails voice = objectMapper.convertValue(map, CustVoiceDetails.class);
                        voiceDetailsList.add(voice);
                    }
                }
                if (data.get("custVoiceDetails") != null) {
                    CustVoiceDetails voice = objectMapper.convertValue(data.get("custVoiceDetails"), CustVoiceDetails.class);
                    voiceDetailsList.add(voice);
                }

                // Resolve postpaid plans and package groups for SMS & Voice
                java.util.Map<Long, Long> smsRateByPlanId   = new java.util.HashMap<>();
                java.util.Map<Long, Long> voiceRateByPlanId = new java.util.HashMap<>();

                for (CustPlanMappping planMapping : savedPlanMappings) {
                    if (planMapping == null || planMapping.getPlanId() == null) continue;

                    PostpaidPlan plan = postpaidPlanRepository.findById(planMapping.getPlanId()).orElse(null);

                    if (plan != null) {
                        if (plan.getSmsRatePackageGroup() != null)
                            smsRateByPlanId.put(Long.valueOf(planMapping.getPlanId()), plan.getSmsRatePackageGroup());

                        if (plan.getVoiceRatePackageGroup() != null)
                            voiceRateByPlanId.put(Long.valueOf(planMapping.getPlanId()), plan.getVoiceRatePackageGroup());
                    }
                }

                // Process and save SMS Details
                for (CustSmsDetails smsDetails : smsDetailsList) {
                    smsDetails.setCustomer(customer);
                    Integer planIdVal = null;
                    if (smsDetails.getPostpaidPlan() != null) {
                        planIdVal = smsDetails.getPostpaidPlan().getId();
                    }
                    if (planIdVal == null && !savedPlanMappings.isEmpty()) {
                        planIdVal = savedPlanMappings.get(0).getPlanId();
                    }
                    
                    if (planIdVal != null) {
                        if (smsDetails.getPostpaidPlan() == null || smsDetails.getPostpaidPlan().getId() == null) {
                            PostpaidPlan plan = postpaidPlanRepository.findById(planIdVal).orElse(null);
                            smsDetails.setPostpaidPlan(plan);
                        }
                        
                        // Link CustPlanMapping
                        for (CustPlanMappping mapping : savedPlanMappings) {
                            if (mapping.getPlanId() != null && mapping.getPlanId().equals(planIdVal)) {
                                smsDetails.setCustPlanMappping(mapping);
                                break;
                            }
                        }
                        
                        smsDetails.setRatePackageGroupId(smsRateByPlanId.getOrDefault(Long.valueOf(planIdVal), 0L));
                    }
                }
                if (!smsDetailsList.isEmpty()) {
                    log.info("[TRANSACTION A] saveSubscriber - Saving {} SMS details to repository...", smsDetailsList.size());
                    custSmsDetailsRepository.saveAll(smsDetailsList);
                    log.info("[TRANSACTION A] saveSubscriber - Successfully saved SMS details.");
                }

                // Process and save Voice Details
                for (CustVoiceDetails voiceDetails : voiceDetailsList) {
                    voiceDetails.setCustomer(customer);
                    Integer planIdVal = null;
                    if (voiceDetails.getPostpaidPlan() != null) {
                        planIdVal = voiceDetails.getPostpaidPlan().getId();
                    }
                    if (planIdVal == null && !savedPlanMappings.isEmpty()) {
                        planIdVal = savedPlanMappings.get(0).getPlanId();
                    }
                    
                    if (planIdVal != null) {
                        if (voiceDetails.getPostpaidPlan() == null || voiceDetails.getPostpaidPlan().getId() == null) {
                            PostpaidPlan plan = postpaidPlanRepository.findById(planIdVal).orElse(null);
                            voiceDetails.setPostpaidPlan(plan);
                        }
                        
                        // Link CustPlanMapping
                        for (CustPlanMappping mapping : savedPlanMappings) {
                            if (mapping.getPlanId() != null && mapping.getPlanId().equals(planIdVal)) {
                                voiceDetails.setCustPlanMappping(mapping);
                                break;
                            }
                        }
                        
                        voiceDetails.setRatePackageGroupId(voiceRateByPlanId.getOrDefault(Long.valueOf(planIdVal), 0L));
                    }
                }
                if (!voiceDetailsList.isEmpty()) {
                    log.info("[TRANSACTION A] saveSubscriber - Saving {} Voice details to repository...", voiceDetailsList.size());
                    custVoiceDetailsRepository.saveAll(voiceDetailsList);
                    log.info("[TRANSACTION A] saveSubscriber - Successfully saved Voice details.");
                }

                log.info("[TRANSACTION A]  saveSubscriber completed successfully.");
                return customer;
            } else {
                throw new RuntimeException("INVALID_CUSTOMER_DATA");

            }
        } catch (RuntimeException e) {
            log.error("[TRANSACTION A] saveSubscriber FAILED. Reason: {}", e.getMessage(), e);
            e.printStackTrace();
            throw new RuntimeException(e.getMessage());
        }
    }

    @Transactional
    public void CustomerCOADMApigw(CustPlanMappping custPlanMappping, String operation, Long cprId) {
        try {
            log.debug("In CustomerCOADMApigw :" + custPlanMappping);
            if (custPlanMappping != null) {
                DBAuthenticationDriver dbAuth = new DBAuthenticationDriver();
                Customers customers = customersRepository.findByCustomerId(custPlanMappping.getCustid());
                CustomerData custRetrunData = dbAuth.getDBCustomer(null, customers.getMvnoId(), custPlanMappping.getCustid().toString(), null, false);
                try {
                    if (custRetrunData != null) {
                        // Issue resolved for JIRA ANG-10451
                        if (operation.equalsIgnoreCase(CommonConstants.EVENTCONSTANTS.NEW_VOLUME_BOOSTER)) {
                            List<CustomerPlanData> customerVolumeBooster = custRetrunData.getCustomerVolueBooster();
                            if (!CollectionUtils.isEmpty(customerVolumeBooster)) {
                                if (customerVolumeBooster.size() > 1) {
                                    return;
                                }
                            }
                        }
                        changeUserData changeuserData = new changeUserData(custRetrunData.getUsername(),
                                Long.valueOf(custRetrunData.getMvnoId()), cprId);
                        List<changeUserData> userList = new ArrayList<changeUserData>();
                        userList.add(changeuserData);
                        //Operation check here
                        log.debug("Performing CoA/DM :Operation:" + operation + ":Status:" + custPlanMappping.getCustPlanStatus());
                        if ((custRetrunData.getCustomerBasePlan() == null || CollectionUtils.isEmpty(custRetrunData.getCustomerBasePlan())) && operation.equalsIgnoreCase(CommonConstants.EVENTCONSTANTS.CHANGE_PLAN))
                            custRetrunData.setCustomerBasePlan(custRetrunData.getCustomerAllPlan());

                        if (custPlanMappping.getCustPlanStatus().equalsIgnoreCase("stop") && !(operation.equalsIgnoreCase(CommonConstants.EVENTCONSTANTS.CHANGE_PLAN)
                                || operation.equalsIgnoreCase(CommonConstants.EVENTCONSTANTS.QUOTA_BOOSTER_EXPIRE) || operation.equalsIgnoreCase(CommonConstants.EVENTCONSTANTS.VOLUME_BOOSTER_EXPIRE))) {
//                            customerService.CoADMSupport(userList, "Remove", custRetrunData, operation);
//                            radaysn.coaDMProcess(userList, "Remove", custRetrunData, operation);
                        } else {
//                            customerService.CoADMSupport(userList, "CoA", custRetrunData, operation);
//                            radaysn.coaDMProcess(userList, "COA", custRetrunData, operation);
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    log.error("Exception when coa/dm customer: " + e.getMessage());
                }
            } else {
                log.error("CoA DM Failed Returning Null");
            }
        } catch (Exception e) {
            e.printStackTrace();
            log.info("CoA DM Failed :" + e.getMessage());
        }
    }


    public void customMessage(CustomMessage customMessage) {
        setUserProperties(customMessage);
        Customers customers = saveSubscriber(customMessage);
        String parentQuotaDtls = customers.getParentQuotaType();
        if (parentQuotaDtls != null) {
            List<CustQuotaDetails> custQuotaDetails = custQuotaDetailsRepository.findAllByCustid(customers.getId());
            if (!CollectionUtils.isEmpty(custQuotaDetails)) {
                String finalParentQuotaDtls = parentQuotaDtls;
                custQuotaDetails = custQuotaDetails.stream().peek(custQuotaDets -> custQuotaDets.setParentQuotaType(finalParentQuotaDtls)).collect(Collectors.toList());
                log.debug("quota :" + custQuotaDetails);
                custQuotaDetailsRepository.saveAll(custQuotaDetails);
            }
        }
    }


    public void setUserProperties(CustomMessage message) {
        if (message.getCurrentUser() != null) MDC.put("userName", message.getCurrentUser());
        if (message.getTraceId() != null) MDC.put("traceId", message.getTraceId());
        if (message.getSpanId() != null) MDC.put("spanId", message.getSpanId());
    }

    public LocalDate findNearestQuotaResetDateUsingCprId(Long cprId) {
        CustQuotaDetails custQuotaDetailsList = custQuotaDetailsRepository.findByCustPlanMapppingId(cprId);
        return calculateNextQuotaReset(custQuotaDetailsList, LocalDateTime.now());

    }

    public LocalDate calculateNextQuotaReset(CustQuotaDetails custQuotaDetails, LocalDateTime todayDate) {
        Optional<PostpaidPlan> plan = postpaidPlanRepository.findById(custQuotaDetails.getPlanId().intValue());
        if (plan.isPresent()) {
            String quotaResetInterval = plan.get().getQuotaResetInterval();
            LocalDateTime lastQuotaReset = custQuotaDetails.getLastQuotaReset();

            // Default to today if no last reset date is available
            if (lastQuotaReset == null) {
                lastQuotaReset = todayDate;
            }

            switch (quotaResetInterval) {
                case "Daily":
                    return LocalDate.from(lastQuotaReset.plus(1, ChronoUnit.DAYS));
                case "Weekly":
                    return LocalDate.from(lastQuotaReset.plus(7, ChronoUnit.DAYS));
                case "Monthly":
                    return LocalDate.from(lastQuotaReset.plus(1, ChronoUnit.MONTHS));
                default:
                    log.error("Invalid quota reset interval:" + quotaResetInterval);
//                    throw new IllegalArgumentException("Invalid quota reset interval: " + quotaResetInterval);
            }
        }
        return null;
    }

    public String normalizeMacAddress(String macAddress) {
        if (macAddress != null)
            return macAddress.replace(":", "").replace("-", "").replace(".", "");
        return macAddress;
    }

    public List<CustomerServiceMapping> addCustServiceMapping(List<CustomerServiceMapping> customerServiceMappings, Customers savedCustomer) {
        List<CustomerServiceMapping> customerServiceMappingList = new ArrayList<>();
        if (customerServiceMappings == null) {
            log.warn("[TRANSACTION A] CustomerServiceMappings list is null for customer username: {}", (savedCustomer != null ? savedCustomer.getUsername() : "null"));
            return customerServiceMappingList;
        }
        log.info("[TRANSACTION A] Starting processing of {} CustomerServiceMapping records for customer: id={}, username={}", 
                 customerServiceMappings.size(),
                 (savedCustomer != null ? savedCustomer.getId() : "null"),
                 (savedCustomer != null ? savedCustomer.getUsername() : "null"));
        for (CustomerServiceMapping serviceMapping : customerServiceMappings) {
            CustomerServiceMapping localCustomerServiceMapping = new CustomerServiceMapping();
            localCustomerServiceMapping.setId(serviceMapping.getId());
            localCustomerServiceMapping.setServiceId(serviceMapping.getServiceId());
            localCustomerServiceMapping.setLeaseCircuitId(serviceMapping.getLeaseCircuitId());
            localCustomerServiceMapping.setConnectionNo(serviceMapping.getConnectionNo());
            localCustomerServiceMapping.setNickName(serviceMapping.getNickName());
            localCustomerServiceMapping.setInvoiceFormat(serviceMapping.getInvoiceFormat());
            localCustomerServiceMapping.setInvoiceType(serviceMapping.getInvoiceType());
            localCustomerServiceMapping.setLeaseCircuitName(serviceMapping.getLeaseCircuitName());
            localCustomerServiceMapping.setCircuitStatus(serviceMapping.getCircuitStatus());
            localCustomerServiceMapping.setCafNo(serviceMapping.getCafNo());
            localCustomerServiceMapping.setUploadCAF(serviceMapping.getUploadCAF());
            localCustomerServiceMapping.setCustomerName(serviceMapping.getCustomerName());
            localCustomerServiceMapping.setAccountNumber(serviceMapping.getAccountNumber());
            localCustomerServiceMapping.setTypeOfLink(serviceMapping.getTypeOfLink());
            localCustomerServiceMapping.setLinkInstallationDate(serviceMapping.getLinkInstallationDate());
            localCustomerServiceMapping.setLinkAcceptanceDate(serviceMapping.getLinkAcceptanceDate());
            localCustomerServiceMapping.setPurchaseOrderDate(serviceMapping.getPurchaseOrderDate());
            localCustomerServiceMapping.setPartnerId(serviceMapping.getPartnerId());
            localCustomerServiceMapping.setExpiryDate(serviceMapping.getExpiryDate());
            localCustomerServiceMapping.setDistance(serviceMapping.getDistance());
            localCustomerServiceMapping.setDistanceUnit(serviceMapping.getDistanceUnit());
            localCustomerServiceMapping.setBandwidth(serviceMapping.getBandwidth());
            localCustomerServiceMapping.setUploadQos(serviceMapping.getUploadQos());
            localCustomerServiceMapping.setDownloadQos(serviceMapping.getDownloadQos());
            localCustomerServiceMapping.setLinkRouterLocation(serviceMapping.getLinkRouterLocation());
            localCustomerServiceMapping.setLinkPortType(serviceMapping.getLinkPortType());
            localCustomerServiceMapping.setLinkRouterIp(serviceMapping.getLinkRouterIp());
            localCustomerServiceMapping.setLinkPortOnRouter(serviceMapping.getLinkPortOnRouter());
            localCustomerServiceMapping.setVlanId(serviceMapping.getVlanId());
            localCustomerServiceMapping.setBandwidthType(serviceMapping.getBandwidthType());
            localCustomerServiceMapping.setLinkRouterName(serviceMapping.getLinkRouterName());
            localCustomerServiceMapping.setCircuitBillingId(serviceMapping.getCircuitBillingId());
            localCustomerServiceMapping.setPop(serviceMapping.getPop());
            localCustomerServiceMapping.setAssociatedLevel(serviceMapping.getAssociatedLevel());
            localCustomerServiceMapping.setLocationLevel1(serviceMapping.getLocationLevel1());
            localCustomerServiceMapping.setLocationLevel2(serviceMapping.getLocationLevel2());
            localCustomerServiceMapping.setLocationLevel3(serviceMapping.getLocationLevel3());
            localCustomerServiceMapping.setLocationLevel4(serviceMapping.getLocationLevel4());
            localCustomerServiceMapping.setBaseStationId1(serviceMapping.getBaseStationId1());
            localCustomerServiceMapping.setBaseStationId2(serviceMapping.getBaseStationId2());
            localCustomerServiceMapping.setTerminationAddress(serviceMapping.getTerminationAddress());
            localCustomerServiceMapping.setNote(serviceMapping.getNote());
            localCustomerServiceMapping.setBillingCycle(serviceMapping.getBillingCycle());
            localCustomerServiceMapping.setBillingType(serviceMapping.getBillingType());
            localCustomerServiceMapping.setBillable(serviceMapping.getBillable());
            localCustomerServiceMapping.setBillingGroup(serviceMapping.getBillingGroup());
            localCustomerServiceMapping.setPayable(serviceMapping.getPayable());
            localCustomerServiceMapping.setStatus(serviceMapping.getStatus());
            localCustomerServiceMapping.setDiscountType(serviceMapping.getDiscountType());
            localCustomerServiceMapping.setDiscount(serviceMapping.getDiscount());
            localCustomerServiceMapping.setDiscountExpiryDate(serviceMapping.getDiscountExpiryDate());
            localCustomerServiceMapping.setNewDiscountType(serviceMapping.getNewDiscountType());
            localCustomerServiceMapping.setNewDiscount(serviceMapping.getNewDiscount());
            localCustomerServiceMapping.setNewDiscountExpiryDate(serviceMapping.getNewDiscountExpiryDate());
            localCustomerServiceMapping.setRemarks(serviceMapping.getRemarks());
            localCustomerServiceMapping.setServiceHoldDate(serviceMapping.getServiceHoldDate());
            localCustomerServiceMapping.setServiceResumeDate(serviceMapping.getServiceResumeDate());
            localCustomerServiceMapping.setIsDeleted(serviceMapping.getIsDeleted());
            localCustomerServiceMapping.setMvnoId(serviceMapping.getMvnoId());
            localCustomerServiceMapping.setBuId(serviceMapping.getBuId());
            localCustomerServiceMapping.setImsi(serviceMapping.getImsi());
            localCustomerServiceMapping.setMsisdn(serviceMapping.getMsisdn());
            
            // Align the custId to savedCustomer ID if mismatch or null
            if (serviceMapping.getCustId() == null && savedCustomer != null) {
                log.info("[TRANSACTION A] CustomerServiceMapping custId is null, setting to savedCustomer.id: {}", savedCustomer.getId());
                localCustomerServiceMapping.setCustId(savedCustomer.getId());
            } else if (savedCustomer != null && !serviceMapping.getCustId().equals(savedCustomer.getId())) {
                log.warn("[TRANSACTION A] CustomerServiceMapping custId ({}) mismatch with savedCustomer.id ({}), overriding to savedCustomer.id", 
                         serviceMapping.getCustId(), savedCustomer.getId());
                localCustomerServiceMapping.setCustId(savedCustomer.getId());
            } else {
                localCustomerServiceMapping.setCustId(serviceMapping.getCustId());
            }

            if(serviceMapping.getCreatedBy() != null)
            {
                localCustomerServiceMapping.setCreatedBy(serviceMapping.getCreatedBy());
            }else if (savedCustomer != null) {
                localCustomerServiceMapping.setCreatedBy(savedCustomer.getCreatedByName());
            }else {
                localCustomerServiceMapping.setCreatedBy("System");
            }
            if(serviceMapping.getLastModifiedBy() != null)
            {
                localCustomerServiceMapping.setLastModifiedBy(serviceMapping.getLastModifiedBy());
            }else if (savedCustomer != null) {
                localCustomerServiceMapping.setLastModifiedBy(savedCustomer.getLastModifiedByName());
            }else {
                localCustomerServiceMapping.setLastModifiedBy("System");
            }

            customerServiceMappingList.add(localCustomerServiceMapping);
            log.info("[TRANSACTION A] Mapped CustomerServiceMapping details: id={}, serviceId={}, connectionNo={}, custId={}, status={}, msisdn={}, imsi={}",
                     localCustomerServiceMapping.getId(), 
                     localCustomerServiceMapping.getServiceId(), 
                     localCustomerServiceMapping.getConnectionNo(), 
                     localCustomerServiceMapping.getCustId(), 
                     localCustomerServiceMapping.getStatus(), 
                     localCustomerServiceMapping.getMsisdn(), 
                     localCustomerServiceMapping.getImsi());
        }
        return customerServiceMappingList;
    }
}
