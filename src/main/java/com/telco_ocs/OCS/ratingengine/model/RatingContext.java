package com.telco_ocs.OCS.ratingengine.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RatingContext implements Serializable {
    
    private Long packageGroupId;
    private Long ratePackageId;
    private String destinationZone;
    private BigDecimal ratePerMinute;
    private String timeOfDay;
    private LocalDateTime lastRatingTimestamp;
    private String packageType;
    private BigDecimal totalCharge;
    private Integer ratedUnits;
    private String zoneName;

    public boolean needsRerating(LocalDateTime currentTime) {
        if (lastRatingTimestamp == null) return true;
        
        int lastHour = lastRatingTimestamp.getHour();
        int currentHour = currentTime.getHour();
        
        boolean crossedPeakBoundary = 
            (lastHour < 9 && currentHour >= 9) ||
            (lastHour < 18 && currentHour >= 18) ||
            (lastHour >= 18 && currentHour < 9);
        
        return crossedPeakBoundary;
    }
    
    public String toJson() {
        return String.format("{\"ratePackageId\":%d,\"destinationZone\":\"%s\",\"ratePerMinute\":%s,\"timeOfDay\":\"%s\",\"lastRatingTimestamp\":\"%s\",\"packageType\":\"%s\"}",
                packageGroupId, destinationZone, ratePerMinute, timeOfDay, lastRatingTimestamp, packageType);
    }
    
    public static RatingContext fromJson(String json) {
        if (json == null || json.isEmpty()) return null;
        
        try {
            json = json.replace("{", "").replace("}", "").replace("\"", "");
            String[] pairs = json.split(",");
            
            RatingContext context = new RatingContext();
            for (String pair : pairs) {
                String[] kv = pair.split(":");
                String key = kv[0].trim();
                String value = kv[1].trim();
                
                switch (key) {
                    case "packageGroupId":
                        context.setPackageGroupId(Long.parseLong(value));
                        break;
                    case "destinationZone":
                        context.setDestinationZone(value);
                        break;
                    case "ratePerMinute":
                        context.setRatePerMinute(new BigDecimal(value));
                        break;
                    case "timeOfDay":
                        context.setTimeOfDay(value);
                        break;
                    case "lastRatingTimestamp":
                        context.setLastRatingTimestamp(LocalDateTime.parse(value));
                        break;
                    case "packageType":
                        context.setPackageType(value);
                        break;
                }
            }
            return context;
        } catch (Exception e) {
            return null;
        }
    }
}
