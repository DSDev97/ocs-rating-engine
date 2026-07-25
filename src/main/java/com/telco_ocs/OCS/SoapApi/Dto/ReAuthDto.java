package com.telco_ocs.OCS.SoapApi.Dto;

public class ReAuthDto {
    private String username;
    private String password;


    // Constructor
    public ReAuthDto(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
