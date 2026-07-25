package com.telco_ocs.OCS.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.telco_ocs.OCS.entity.IBaseDto;
import lombok.Data;

import java.util.List;

@Data
public class CommonListDTO implements IBaseDto {
    private Long id;
    private String text;
    private String value;
    private String type;
    private String status;
    private List<CommonListDTO> subTypeList;
    private Integer displayId;
    private String displayName;

    private Integer mvnoId;

    @JsonIgnore
    @Override
    public Long getIdentityKey() {
        return id;
    }

    @Override
    public Integer getMvnoId() {
        return mvnoId;
    }

    @Override
    public Long getBuId() {
        return 0L;
    }
}
