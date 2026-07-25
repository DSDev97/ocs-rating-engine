package com.telco_ocs.OCS.services;

import org.springframework.security.core.userdetails.UserDetailsService;

import com.telco_ocs.OCS.helper.LoginDto;

public interface LoginService extends UserDetailsService{

    String login(LoginDto loginData);
    
}
