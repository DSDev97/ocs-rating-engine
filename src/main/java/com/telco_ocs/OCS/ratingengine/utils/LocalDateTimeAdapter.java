package com.telco_ocs.OCS.ratingengine.utils;

import com.google.gson.*;

import java.lang.reflect.Type;
import java.time.LocalDateTime;

public class LocalDateTimeAdapter implements JsonDeserializer<LocalDateTime>, JsonSerializer<LocalDateTime> {

    @Override
    public JsonElement serialize(LocalDateTime date, Type typeOfSrc, JsonSerializationContext context) {
        return new JsonPrimitive(date.toString()); // ISO format
    }

    @Override
    public LocalDateTime deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
            throws JsonParseException {

        if (json.isJsonArray()) {
            JsonArray arr = json.getAsJsonArray();
            int year = arr.get(0).getAsInt();
            int month = arr.get(1).getAsInt();
            int day = arr.get(2).getAsInt();
            int hour = arr.get(3).getAsInt();
            int minute = arr.get(4).getAsInt();
            int second = arr.size() > 5 ? arr.get(5).getAsInt() : 0;
            int nano = arr.size() > 6 ? arr.get(6).getAsInt() : 0;
            return LocalDateTime.of(year, month, day, hour, minute, second, nano);
        } else if (json.isJsonPrimitive()) {
            return LocalDateTime.parse(json.getAsString());
        }
        return null;
    }
}
