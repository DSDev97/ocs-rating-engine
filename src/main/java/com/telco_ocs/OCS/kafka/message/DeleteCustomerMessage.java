package com.telco_ocs.OCS.kafka.message;

import lombok.Data;

@Data
public class DeleteCustomerMessage {
    private Integer custid;
    private Integer mvnoId;
    private String username;
    private String gatewayIpBind;
}
