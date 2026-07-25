package com.telco_ocs.OCS.kafka.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PlanGroupMsg {
    
    private Integer planGroupId;
    private String planGroupName;
    private String status;
    private Integer mvnoId;
    private String plantype;
    private String planMode;
    private Boolean isDelete;
    private Double dbr;
    private Long buId;
    private String planGroupType;
    private String category;
    private Boolean allowdiscount;
    private Double offerprice;
    private String accessibility;
    private String mvnoName;
    private Boolean invoiceToOrg;
    private Boolean requiredApproval;
    private Double planCurrencyBalance;
}
