package com.telco_ocs.OCS.services;

import com.telco_ocs.OCS.entity.RoleScreens;

import java.util.List;

public interface RoleScreenService {
    List<RoleScreens> getScreensByRole(Long id, Integer mvnoId);
    List<RoleScreens> getScreensByRoles(List<Long> ids, Long mvnoId);
}
