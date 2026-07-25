package com.telco_ocs.OCS.ratingengine.config;

import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Configuration class for the Rating Engine
 * Enables async processing, scheduling, and transaction management
 */
@Configuration
@EnableAsync
@EnableScheduling
@EnableTransactionManagement
@Slf4j
public class RatingEngineConfig {

    // Configuration properties for rating engine
    public static final String RATING_ENGINE_NAME = "ISP-Rating-Engine";
    public static final String RATING_ENGINE_VERSION = "1.0.0";
    
    // Processing constants
    public static final int MAX_RETRY_ATTEMPTS = 3;
    public static final long RETRY_DELAY_MS = 5000;
    public static final int BATCH_SIZE = 100;
    
    // Tax rate (5%)
    public static final double DEFAULT_TAX_RATE = 0.05;
    
    // Unit conversion constants
    public static final long BYTES_PER_MB = 1024 * 1024;
    public static final long BYTES_PER_GB = 1024 * 1024 * 1024;
    public static final long MB_PER_GB = 1024;
    
    // Status constants
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_RATED = "RATED";
    public static final String STATUS_ERROR = "ERROR";
    
    // Rounding modes
    public static final String ROUNDING_MODE_UPPER = "UPPER";
    public static final String ROUNDING_MODE_DEFAULT = "DEFAULT";
    
    // Service types
    public static final String SERVICE_TYPE_DATA = "DATA";
    public static final String SERVICE_TYPE_VOICE = "VOICE";
    public static final String SERVICE_TYPE_SMS = "SMS";
    
    // Rate units
    public static final String RATE_UNIT_MB = "MB";
    public static final String RATE_UNIT_GB = "GB";
    public static final String RATE_UNIT_KB = "KB";
    
    /**
     * Get the rating engine info
     */
    @Bean
    public ModelMapper modelMapper() {
        return new ModelMapper();
    }

    public static String getRatingEngineInfo() {
        return String.format("%s v%s", RATING_ENGINE_NAME, RATING_ENGINE_VERSION);
    }
    
    /**
     * Log rating engine startup
     */
    public static void logStartup() {
        log.info("Starting {} v{}", RATING_ENGINE_NAME, RATING_ENGINE_VERSION);
        log.info("Rating Engine Configuration:");
        log.info("  - Max Retry Attempts: {}", MAX_RETRY_ATTEMPTS);
        log.info("  - Retry Delay: {} ms", RETRY_DELAY_MS);
        log.info("  - Batch Size: {}", BATCH_SIZE);
        log.info("  - Default Tax Rate: {}%", DEFAULT_TAX_RATE * 100);
    }
} 
