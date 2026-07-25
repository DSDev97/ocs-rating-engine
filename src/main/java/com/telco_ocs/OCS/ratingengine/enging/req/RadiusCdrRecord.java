package com.telco_ocs.OCS.ratingengine.enging.req;

import com.google.gson.annotations.SerializedName;
import lombok.Data;

@Data
public class RadiusCdrRecord {

    @SerializedName("Digest-Response")
    private String digestResponse;

    @SerializedName("ARAP-Challenge-Response")
    private String arapChallengeResponse;

    @SerializedName("Callback-Number")
    private String callbackNumber;

    @SerializedName("Mikrotik-Rate-Limit")
    private String mikrotikRateLimit;

    @SerializedName("Framed-IPv6-Prefix")
    private String framedIPv6Prefix;

    @SerializedName("createdate")
    private long createdate;

    @SerializedName("Login-LAT-Group")
    private String loginLATGroup;

    @SerializedName("Port-Limit")
    private String portLimit;

    @SerializedName("User-Name")
    private String userName;

    @SerializedName("Vendor-Specific")
    private String vendorSpecific;

    @SerializedName("Acct-Output-Octets")
    private String acctOutputOctetsStr;

    @SerializedName("Acct-Input-Packets")
    private String acctInputPackets;

    @SerializedName("NAS-Port")
    private String nasPort;

    @SerializedName("Framed-AppleTalk-Zone")
    private String framedAppleTalkZone;

    @SerializedName("lastmodificationdate")
    private long lastmodificationdate;

    @SerializedName("Idle-Timeout")
    private String idleTimeout;

    @SerializedName("Acct-Status-Type")
    private String acctStatusType;

    @SerializedName("Acct-Output-Gigawords")
    private String acctOutputGigawords;

    @SerializedName("cprid")
    private String cprid;

    @SerializedName("ARAP-Zone-Access")
    private String arapZoneAccess;

    @SerializedName("EAP-Message")
    private String eapMessage;

    @SerializedName("AcctInputOctets")
    private Double acctInputOctets;

    @SerializedName("Framed-MTU")
    private String framedMTU;

    @SerializedName("Acct-Link-Count")
    private String acctLinkCount;

    @SerializedName("State")
    private String state;

    @SerializedName("Framed-Pool")
    private String framedPool;

    @SerializedName("Acct-Input-Octets")
    private String acctInputOctetsStr;

    @SerializedName("custid")
    private Integer custid;

    @SerializedName("Login-IPv6-Host")
    private String loginIPv6Host;

    @SerializedName("Framed-Route")
    private String framedRoute;

    @SerializedName("Class")
    private String className;

    @SerializedName("Acct-Tunnel-Connection")
    private String acctTunnelConnection;

    @SerializedName("Message-Authenticator")
    private String messageAuthenticator;

    @SerializedName("Session-Timeout")
    private String sessionTimeout;

    @SerializedName("Framed-IPX-Network")
    private String framedIPXNetwork;

    @SerializedName("Acct-Session-Time")
    private String acctSessionTime;

    @SerializedName("Login-LAT-Service")
    private String loginLATService;

    @SerializedName("Acct-Delay-Time")
    private String acctDelayTime;

    @SerializedName("NAS-IP-Address")
    private String nasIPAddress;

    @SerializedName("Digest-Realm")
    private String digestRealm;

    @SerializedName("NAS-Identifier")
    private String nasIdentifier;

    @SerializedName("Event-Timestamp")
    private String eventTimestamp;

    @SerializedName("ARAP-Security")
    private String arapSecurity;

    @SerializedName("Digest-Attributes")
    private String digestAttributes;

    @SerializedName("Framed-IPv6-Pool")
    private String framedIPv6Pool;

    @SerializedName("NAS-Port-Type")
    private String nasPortType;

    @SerializedName("Termination-Action")
    private String terminationAction;

    @SerializedName("Reply-Message")
    private String replyMessage;

    @SerializedName("Acct-Multi-Session-Id")
    private String acctMultiSessionId;

    @SerializedName("Calling-Station-Id")
    private String callingStationId;

    @SerializedName("Framed-IPv6-Address")
    private String framedIPv6Address;

    @SerializedName("ARAP-Features")
    private String arapFeatures;

    @SerializedName("Framed-Routing")
    private String framedRouting;

    @SerializedName("Framed-Compression")
    private String framedCompression;

    @SerializedName("Acct-Output-Packets")
    private String acctOutputPackets;

    @SerializedName("Framed-IP-Netmask")
    private String framedIPNetmask;

    @SerializedName("Framed-AppleTalk-Link")
    private String framedAppleTalkLink;

    @SerializedName("Framed-Interface-Id")
    private String framedInterfaceId;

    @SerializedName("Called-Station-Id")
    private String calledStationId;

    @SerializedName("Service-Type")
    private String serviceType;

    @SerializedName("sourceipaddress")
    private String sourceIPAddress;

    @SerializedName("CHAP-Challenge")
    private String chapChallenge;

    @SerializedName("Delegated-IPv6-Prefix")
    private String delegatedIPv6Prefix;

    @SerializedName("Digest-Nonce")
    private String digestNonce;

    @SerializedName("Acct-Interim-Interval")
    private String acctInterimInterval;

    @SerializedName("NAS-Port-Id")
    private String nasPortId;

    @SerializedName("Framed-Protocol")
    private String framedProtocol;

    @SerializedName("Framed-IPv6-Route")
    private String framedIPv6Route;

    @SerializedName("Acct-Terminate-Cause")
    private String acctTerminateCause;

    @SerializedName("ARAP-Security-Data")
    private String arapSecurityData;

    @SerializedName("Acct-Authentic")
    private String acctAuthentic;

    @SerializedName("AcctOutputOctets")
    private Double acctOutputOctetsDecimal;

    @SerializedName("issuccess")
    private Boolean issuccess;

    @SerializedName("Password-Retry")
    private String passwordRetry;

    @SerializedName("Framed-AppleTalk-Network")
    private String framedAppleTalkNetwork;

    @SerializedName("mvnoid")
    private Integer mvnoid;

    @SerializedName("Filter-Id")
    private String filterId;

    @SerializedName("Framed-IP-Address")
    private String framedIPAddress;

    @SerializedName("Login-IP-Host")
    private String loginIPHost;

    @SerializedName("Login-LAT-Port")
    private String loginLATPort;

    @SerializedName("Configuration-Token")
    private String configurationToken;

    @SerializedName("Callback-Id")
    private String callbackId;

    @SerializedName("Prompt")
    private String prompt;

    @SerializedName("Proxy-State")
    private String proxyState;

    @SerializedName("Acct-Session-Id")
    private String acctSessionId;

    @SerializedName("Acct-Input-Gigawords")
    private String acctInputGigawords;

    @SerializedName("Login-TCP-Port")
    private String loginTCPPort;

    @SerializedName("Login-LAT-Node")
    private String loginLATNode;

    @SerializedName("NAS-IPv6-Address")
    private String nasIPv6Address;

    @SerializedName("Connect-Info")
    private String connectInfo;
}

