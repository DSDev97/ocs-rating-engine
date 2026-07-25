package com.telco_ocs.OCS.helper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.apache.commons.lang.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.telco_ocs.OCS.entity.RoleScreens;
import com.telco_ocs.OCS.entity.Staff;
import com.telco_ocs.OCS.jwt.JwtAuthenticationFilter;
import com.telco_ocs.OCS.repository.RoleScreensRepository;
import com.telco_ocs.OCS.repository.StaffRepository;
import com.telco_ocs.OCS.services.impl.LoginServiceImpl;

@Component(value = "roleAccesses")
public class RoleAccesses {

    @Autowired
    StaffRepository staffRepository;
    
    @Autowired
    RoleScreensRepository roleScreenRepository;

    public boolean hasPermission(String screenName, String actionName,String requestFrom) {

	try {
	    if(requestFrom==null || StringUtils.isBlank(requestFrom))
	    {
		throw new IllegalArgumentException("You are not an authorize user.");
	    }
	    if (requestFrom.equalsIgnoreCase(JwtAuthenticationFilter.SWAGGER)) {
		boolean isAllowed = checkForValidUser(screenName, actionName);
		if (!isAllowed) {
		    throw new IllegalArgumentException("Sorry, You do not have permission to access this api.");
		}
		return isAllowed;
	    }
	    return true;

	} catch (Throwable e) {
	    throw new RuntimeException(e.getMessage());
	}
    }

    private boolean checkForValidUser(String screenName, String actionName) {
	

	String userName = SecurityContextHolder.getContext().getAuthentication().getName();
	Staff optionalStaff = staffRepository.findByUserNameAndMvnoId(userName, getMvno());
	if (optionalStaff != null) {
	    if (optionalStaff.getUserName().equalsIgnoreCase("superadmin")) {
		return true;
	    }

	    Map<String, Map<String, Object>> accessData = getAccessData(optionalStaff.getRole().getRoleId(), optionalStaff.getRole().getMvnoId());
	    if (!accessData.isEmpty()) {
		for (Entry<String, Map<String, Object>> data : accessData.entrySet()) {
		    if (data.getKey().equalsIgnoreCase(screenName)) {
			for (Entry<String, Object> childData : data.getValue().entrySet()) {
			    if (childData.getKey().equalsIgnoreCase(actionName)) {
				if ((boolean) childData.getValue()) {
				    return true;
				}
			    }
			}
		    }
		}
	    }
	} else {
	    throw new IllegalArgumentException("You are not an authorize user.");
	}
	return false;
    }

    public Map<String, Map<String, Object>> getAccessData(Long roleId, Long mvnoId)
    {
	Map<String, Map<String, Object>> accessData = new HashMap<String, Map<String, Object>>();
	List<RoleScreens> roleScreenList = roleScreenRepository.findByRoleIdAndMvnoId(roleId,mvnoId);
	for (RoleScreens roleScreen : roleScreenList) 
	{
		Map<String, Object> accessses = new HashMap<String, Object>();
		accessses.put("readAccess", roleScreen.isReadOnly());
		accessses.put("createUpdateAccess", roleScreen.isCreateUpdateOnly());
		accessses.put("deleteAccess", roleScreen.isDeleteOnly());
		accessses.put("screenId", roleScreen.getScreenId());
		accessses.put("screenName", roleScreen.getScreens().getScreenname());
		accessData.put(roleScreen.getScreens().getScreenname(), accessses);
	}
	return accessData;
    }

    public Map<String, Map<String, Object>> getAccessData() {
	Map<String, Map<String, Object>> accessData = new HashMap<String, Map<String, Object>>();
	List<RoleScreens> roleScreenList = roleScreenRepository.findAll();
	for (RoleScreens roleScreen : roleScreenList) {

	    Map<String, Object> accessses = new HashMap<String, Object>();
	    accessses.put("readAccess", true);
	    accessses.put("createUpdateAccess", true);
	    accessses.put("deleteAccess", true);
	    accessses.put("screenId", roleScreen.getScreenId());
	    accessses.put("screenName", roleScreen.getScreens().getScreenname());
	    accessData.put(roleScreen.getScreens().getScreenname(), accessses);
	}
	return accessData;
    }

    public Long getMvno() {
	Long mvno = null;
	if (LoginServiceImpl.mvno != null) {
	    mvno = LoginServiceImpl.mvno;
	}
	return mvno;
    }
}

