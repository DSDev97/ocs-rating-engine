package com.telco_ocs.OCS.ratingengine.model;

import com.telco_ocs.OCS.ratingengine.utils.AbstractRate;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "tblt_aaa_record")
@Getter
@Setter
@Data
public class AAARecord extends AbstractRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "aaa_record_id")
    private Long aaaRecordId;

    @Column(name = "message_id", length = 100)
    private String messageId;

    @Column(name = "session_id", nullable = false, length = 100)
    private String sessionId;

    @Column(name = "customer_id", nullable = false)
    private Integer customerId;

    @Column(name = "username", nullable = false, length = 100)
    private String username;

    @Column(name = "nas_ip", nullable = false, length = 45)
    private String nasIp;

    @Column(name = "nas_port", length = 20)
    private String nasPort;

    @Column(name = "framed_ip_address", length = 45)
    private String framedIpAddress;

    @Column(name = "mac_address", length = 17)
    private String macAddress;

    @Column(name = "called_station_id", length = 100)
    private String calledStationId;

    @Column(name = "calling_station_id", length = 100)
    private String callingStationId;

    @Column(name = "acct_session_id", length = 100)
    private String acctSessionId;

    @Column(name = "acct_multi_session_id", length = 100)
    private String acctMultiSessionId;

    @Column(name = "acct_link_count", length = 20)
    private String acctLinkCount;

    // Data usage information
    @Column(name = "input_octets", precision = 20, scale = 2)
    private BigDecimal inputOctets;

    @Column(name = "output_octets", precision = 20, scale = 2)
    private BigDecimal outputOctets;

    @Column(name = "input_gigawords", precision = 10, scale = 2)
    private BigDecimal inputGigawords;

    @Column(name = "output_gigawords", precision = 10, scale = 2)
    private BigDecimal outputGigawords;

    @Column(name = "total_data_usage_bytes", nullable = false, precision = 20, scale = 2)
    private BigDecimal totalDataUsageBytes;

    @Column(name = "total_data_usage_mb", nullable = false, precision = 10, scale = 4)
    private BigDecimal totalDataUsageMB;

    @Column(name = "total_data_usage_gb", nullable = false, precision = 10, scale = 4)
    private BigDecimal totalDataUsageGB;

    // Session timing
    @Column(name = "session_start_time", nullable = false)
    private LocalDateTime sessionStartTime;

    @Column(name = "session_end_time", nullable = false)
    private LocalDateTime sessionEndTime;

    @Column(name = "session_duration_seconds")
    private Long sessionDurationSeconds;

    @Column(name = "acct_status_type", length = 50)
    private String acctStatusType;

    // Service information
    @Column(name = "service_type", length = 50)
    private String serviceType;

    @Column(name = "framed_protocol", length = 50)
    private String framedProtocol;

    @Column(name = "user_service_type", length = 50)
    private String userServiceType;

    @Column(name = "acct_authentic", length = 50)
    private String acctAuthentic;

    @Column(name = "acct_terminate_cause", length = 50)
    private String acctTerminateCause;

    // Additional fields
    @Column(name = "realm", length = 100)
    private String realm;

    @Column(name = "nas_identifier", length = 100)
    private String nasIdentifier;

    @Column(name = "nas_port_type", length = 50)
    private String nasPortType;

    @Column(name = "connect_info", length = 200)
    private String connectInfo;

    @Column(name = "acct_delay_time", length = 20)
    private String acctDelayTime;

    @Column(name = "acct_input_octets", length = 20)
    private String acctInputOctets;

    @Column(name = "acct_output_octets", length = 20)
    private String acctOutputOctets;

    @Column(name = "acct_session_time", length = 20)
    private String acctSessionTime;

    @Column(name = "acct_input_packets", length = 20)
    private String acctInputPackets;

    @Column(name = "acct_output_packets", length = 20)
    private String acctOutputPackets;

    @Column(name = "acct_link_count_value", length = 20)
    private String acctLinkCountValue;

    @Column(name = "acct_multi_session_id_value", length = 100)
    private String acctMultiSessionIdValue;

    @Column(name = "acct_input_gigawords", length = 20)
    private String acctInputGigawords;

    @Column(name = "acct_output_gigawords", length = 20)
    private String acctOutputGigawords;

    // Processing status
    @Column(name = "processing_status", nullable = false, length = 20)
    private String processingStatus = "PENDING"; // PENDING, PROCESSING, RATED, ERROR

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "raw_aaa_data", columnDefinition = "TEXT")
    private String rawAaaData;

    @Column(name = "message_timestamp")
    private LocalDateTime messageTimestamp;

    @Column(name = "source_system", length = 20)
    private String sourceSystem = "AAA";

    @Column(name = "message_version", length = 10)
    private String messageVersion = "1.0";

    @Column(name = "created_date", nullable = false)
    private LocalDateTime createdDate = LocalDateTime.now();

    @Column(name = "modified_date")
    private LocalDateTime modifiedDate = LocalDateTime.now();

    @Column(name = "cpr_id", nullable = false)
    private String cprId;

    @PreUpdate
    public void preUpdate() {
        this.modifiedDate = LocalDateTime.now();
    }

}
