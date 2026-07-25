package com.telco_ocs.OCS.services;

import com.telco_ocs.OCS.dto.PageableResponse;
import com.telco_ocs.OCS.dto.PaginationDTO;
import com.telco_ocs.OCS.entity.VLANManagement;
import com.telco_ocs.OCS.entity.VlanAudit;
import com.telco_ocs.OCS.utils.PaginationRequestDTO;
import org.springframework.data.domain.Page;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

public interface VlanAuditService {
    public PageableResponse findVlanAuditList(Integer mvnoId, PaginationDTO paginationDTO);
    public void findVlanAuditList(VLANManagement vlanAudit,String username,String action);
    public void saveVlanAudit(VLANManagement vlanAudit, String username, String action, Integer staffId,String details, String fileName);

    public void saveVlanAuditForUpdate(Map<VLANManagement, String> vlanDifferenceMap, String username, String action, Integer staffId, String fileName);

    public PageableResponse findVlanAuditListByVlanId(Long vlanId, PaginationDTO paginationDTO);

    Page<VlanAudit> filterAudit(Integer mvnoId, PaginationRequestDTO paginationDTO, HttpServletRequest request);
}
