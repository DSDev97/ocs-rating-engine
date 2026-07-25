package com.telco_ocs.OCS.services;

import java.util.List;

import com.telco_ocs.OCS.entity.Role;
import com.telco_ocs.OCS.entity.RoleScreens;

public interface RoleService {

    void saveRole(String queueStaffSuccess, Role role, List<RoleScreens> roleScreenList, boolean isUpdate, boolean isDelete,String oldName);
    Role findByName(String name, Long mvnoId);
}
