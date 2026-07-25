package com.telco_ocs.OCS.services;

import com.telco_ocs.OCS.dto.PageableResponse;
import com.telco_ocs.OCS.dto.PaginationDTO;
import com.telco_ocs.OCS.entity.VLANManagement;
import com.telco_ocs.OCS.helper.BulkVlanResponseDto;
import com.telco_ocs.OCS.helper.VlanManagementDto;
import com.telco_ocs.OCS.helper.VlanSearch;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface VlanManagementService {
    VLANManagement save(VlanManagementDto vlanManagementDto, Integer mvnoId);

    List<VLANManagement> findAllVlans(Integer mvnoId);

    VLANManagement findVlanById(Long vlanId, Integer mvnoId);

    VLANManagement updateVlanManagement(VlanManagementDto vlanManagementDto, Integer mvnoId);

    void deleteByVlanId(Long vlanId, Integer mvnoId);

    PageableResponse<VLANManagement> findVlansList(Integer mvnoId, PaginationDTO paginationDTO);

    PageableResponse<VLANManagement> findAllVlansBySearch(Integer mvnoId, VlanSearch vlanSearch, PaginationDTO paginationDTO);

    Integer addBulkVlan(MultipartFile file, Integer mvnoId,Integer staffId,String username);

    int delete(List<Long> ids, Integer mvnoId);

//    Integer updateBulkVlan(MultipartFile file, Integer mvnoId);
    Integer updateBulkVlan(MultipartFile file, Integer mvnoId,Integer staffId,String userName);
    int delete(List<Long> ids, Integer mvnoId,Integer staffId,String userName);

    List<BulkVlanResponseDto> exportVlan(Integer mvnoId);
}
