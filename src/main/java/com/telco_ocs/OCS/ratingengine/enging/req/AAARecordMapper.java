package com.telco_ocs.OCS.ratingengine.enging.req;

import com.telco_ocs.OCS.ratingengine.dto.AAARecordMessage;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

public class AAARecordMapper {

    public static AAARecordMessage fromRadiusCdr(RadiusCdrRecord record) {
        AAARecordMessage msg = new AAARecordMessage();

        // Required fields
        msg.setUsername(record.getUserName());
        msg.setCustomerId(record.getCustid());
        msg.setNasIp(record.getNasIPAddress());
        msg.setNasPort(record.getNasPort());
        msg.setFramedIpAddress(record.getFramedIPAddress());
        msg.setAcctSessionId(record.getAcctSessionId());
        msg.setAcctMultiSessionId(record.getAcctMultiSessionId());
        msg.setAcctLinkCount(record.getAcctLinkCount());

        msg.setAcctInputPackets(record.getAcctInputPackets());
        msg.setAcctOutputPackets(record.getAcctOutputPackets());
        msg.setAcctDelayTime(record.getAcctDelayTime());
        msg.setAcctSessionTime(record.getAcctSessionTime());
        msg.setAcctTerminateCause(record.getAcctTerminateCause());
        msg.setAcctStatusType(record.getAcctStatusType());
        msg.setAcctAuthentic(record.getAcctAuthentic());
        msg.setFramedProtocol(record.getFramedProtocol());
        msg.setServiceType(record.getServiceType());
        msg.setConnectInfo(record.getConnectInfo());
        msg.setRealm(record.getDigestRealm());
        msg.setNasIdentifier(record.getNasIdentifier());
        msg.setNasPortType(record.getNasPortType());
        msg.setCallingStationId(record.getCallingStationId());
        msg.setCalledStationId(record.getCalledStationId());
        msg.setAcctInputGigawords(record.getAcctInputGigawords());
        msg.setAcctOutputGigawords(record.getAcctOutputGigawords());
        msg.setAcctLinkCountValue(record.getAcctLinkCount());
        msg.setAcctMultiSessionIdValue(record.getAcctMultiSessionId());
        msg.setAcctInputOctets(record.getAcctInputOctetsStr());
        msg.setAcctOutputOctets(record.getAcctOutputOctetsStr());
        msg.setCprId(record.getCprid() != null ? Long.parseLong(record.getCprid()) : null);

        // Raw JSON as backup (optional, if you keep the original string)
        // msg.setRawAaaData(originalJson);

        // Epoch time to LocalDateTime
        if (record.getCreatedate() > 0) {
            msg.setSessionStartTime(LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(record.getCreatedate()), ZoneOffset.UTC));
        }
        if (record.getLastmodificationdate() > 0) {
            msg.setSessionEndTime(LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(record.getLastmodificationdate()), ZoneOffset.UTC));
        }

        // Byte/Gigaword values
        msg.setInputOctets(toBigDecimal(record.getAcctInputOctets()));
        msg.setOutputOctets(toBigDecimal(record.getAcctOutputOctetsDecimal()));

        // Session ID can be generated or reused
        msg.setSessionId(record.getAcctSessionId() + record.getAcctMultiSessionId());

        // Message timestamp (could be now or from `Event-Timestamp`)
        msg.setMessageTimestamp(LocalDateTime.now());

        // Final calculations
        msg.calculateDataUsage();
        msg.calculateSessionDuration();

        return msg;
    }

    private static BigDecimal toBigDecimal(String value) {
        if (value == null || value.isEmpty()) return null;
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal toBigDecimal(Double value) {
        return value != null ? BigDecimal.valueOf(value) : null;
    }
}
