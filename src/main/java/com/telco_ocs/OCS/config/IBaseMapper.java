package com.telco_ocs.OCS.config;

import org.mapstruct.Context;
import org.mapstruct.MappingTarget;

import java.util.List;

public interface IBaseMapper<DTO, DATA> {
    DTO domainToDTO(DATA data, @Context CycleAvoidingMappingContext context);
    DATA dtoToDomain(DTO dtoData, @Context CycleAvoidingMappingContext context);
    List<DTO> domainToDTO(List<DATA> data, @Context CycleAvoidingMappingContext context);

    List<DATA> dtoToDomain(List<DTO> data, @Context CycleAvoidingMappingContext context);

    DATA updateDTOToDomain(DTO dto, @MappingTarget DATA data, @Context CycleAvoidingMappingContext context);
}
