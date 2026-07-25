package com.telco_ocs.OCS.kafka.message;

import lombok.Data;

@Data
public class UpdateMvnoSharedDataMessage {
    private Long id;
    private String name;
    private String username;
    private String password;
    private String fullName;
    private String suffix;
    private String description;
    private String email;
    private String phone;
    private String status;
    private String logfile;
    private String mvnoHeader;
    private String mvnoFooter;
    private Boolean isDelete = false;
    private Integer createdById;
    private Integer lastModifiedById;
    private byte[] profileImage;
    private String logo_file_name;
    private Integer mvnoPaymentDueDays;
    private String address;
    private Integer ispBillDay;
    private Double ispCommissionPercentage;
}
