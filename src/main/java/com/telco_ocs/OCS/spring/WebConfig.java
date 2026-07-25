package com.telco_ocs.OCS.spring;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
//@EnableWebMvc
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
    	//registry.addMapping("/**");
		//registry.addMapping("/**").allowedMethods("GET", "POST","PUT", "DELETE");

    }
}
