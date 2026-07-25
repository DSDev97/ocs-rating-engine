package com.telco_ocs.OCS.ratingengine.utils;

import com.telco_ocs.OCS.ratingengine.config.RefreshRegistry;
import com.telco_ocs.OCS.ratingengine.config.RemoveFromRegistry;
import com.telco_ocs.OCS.ratingengine.config.UpdateRegistryItem;
import com.telco_ocs.OCS.ratingengine.services.Registry;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Slf4j
public class RegistryRefreshAspect {

    @Autowired
    private ApplicationContext applicationContext;

    // Full refresh - clears and reloads everything
    @Around("@annotation(refreshRegistry)")
    public Object fullRefresh(ProceedingJoinPoint joinPoint, RefreshRegistry refreshRegistry) throws Throwable {
        Class<? extends Registry> registryClass = refreshRegistry.value();
        Registry registry = applicationContext.getBean(registryClass);

        log.info("Full refresh for registry: {}", registryClass.getSimpleName());
        registry.clear();

        Object result = joinPoint.proceed();

        registry.addValuesToRegistry();
        log.info("Registry {} fully refreshed", registryClass.getSimpleName());

        return result;
    }

    // Granular update - only updates specific item
    @AfterReturning(pointcut = "@annotation(updateRegistryItem)", returning = "result")
    public void updateItem(JoinPoint joinPoint, UpdateRegistryItem updateRegistryItem, Object result) {
        Class<? extends Registry> registryClass = updateRegistryItem.value();

        try {
            Registry registry = applicationContext.getBean(registryClass);

            // Extract the entity from method parameters or return value
            Object item = extractEntity(joinPoint, result);

            if (item != null) {
                log.info("Updating single item in registry: {}", registryClass.getSimpleName());
                registry.updateItem(item);
                log.info("Item updated in registry {}", registryClass.getSimpleName());
            }
        } catch (Exception e) {
            log.error("Failed to update item in registry: {}", registryClass.getSimpleName(), e);
        }
    }

    // Granular remove - only removes specific item
    @AfterReturning(pointcut = "@annotation(removeFromRegistry)")
    public void removeItem(JoinPoint joinPoint, RemoveFromRegistry removeFromRegistry) {
        Class<? extends Registry> registryClass = removeFromRegistry.value();

        try {
            Registry registry = applicationContext.getBean(registryClass);

            // Extract the key from method parameters
            Object key = extractKey(joinPoint);

            if (key != null) {
                log.info("Removing item from registry: {}", registryClass.getSimpleName());
                registry.removeItem(key);
                log.info("Item removed from registry {}", registryClass.getSimpleName());
            }
        } catch (Exception e) {
            log.error("Failed to remove item from registry: {}", registryClass.getSimpleName(), e);
        }
    }

    private Object extractEntity(JoinPoint joinPoint, Object result) {
        // Return value if present
        if (result != null) {
            return result;
        }

        // Otherwise check method parameters
        Object[] args = joinPoint.getArgs();
        if (args.length > 0) {
            return args[0];
        }

        return null;
    }

    private Object extractKey(JoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        return args.length > 0 ? args[0] : null;
    }
}
