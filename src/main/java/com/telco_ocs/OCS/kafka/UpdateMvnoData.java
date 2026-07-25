package com.telco_ocs.OCS.kafka;


import lombok.Data;

@Data
public class UpdateMvnoData {
    private Integer oldmvnoId;
    private Integer newmvnoId;
}
