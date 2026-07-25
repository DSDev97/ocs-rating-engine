package com.telco_ocs.OCS.ratingengine.config;

import com.telco_ocs.OCS.ratingengine.services.Registry;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RemoveFromRegistry {
    Class<? extends Registry> value();
}
