package com.telco_ocs.OCS.kafka;

public class KafkaConstant {

    // KAFKA TOPICS
    public static final String KAFKA_COMMON_TOPIC = "common";

    public static final String KAFKA_CMS_TOPIC = "cms";

    public static final String KAFKA_PMS_TOPIC = "pms";

    public static final String KAFKA_INVENTORY_TOPIC = "inventory";

    public static final String KAFKA_REVENUE_TOPIC = "revenue";

    public static final String KAFKA_NOTIFICATION_TOPIC = "notification";

    public static final String KAFKA_RADIUSA_TOPIC = "radiusA";
    public static final String KAFKA_RADIUS_TOPIC = "radius";
    public static final String KAFKA_TICKET_TOPIC = "ticket";
    public static final String KAFKA_RATED_RECORD_TOPIC = "CDR_RECORD_EXCHANGE";
    public static final String KAFKA_CUSTOMER_WALLET_TOPIC = "customer-wallet-update";

    public static final String KAFKA_NETCONFIG_TOPIC = "netconfig";


    //KAFKA-GROUP-ID'S
    public static final String KAFKA_COMMON_GROUP_ID = "radius-common-group";

    public static final String KAFKA_PMS_GROUP_ID = "radius-pms-group";

    public static final String KAFKA_INVENTORY_GROUP_ID = "radius-inventory-group";

    public static final String KAFKA_REVENUE_GROUP_ID = "radius-revenue-group";

    public static final String KAFKA_NOTIFICATION_GROUP_ID = "radius-notification-group";

    public static final String KAFKA_CMS_GROUP_ID = "cms-cms-group";
    public static final String KAFKA_OCS_GROUP_ID = "ocs-ocs-group";

    public static final String KAFKA_TICKET_GROUP_ID = "radius-ticket-group";

    public static final String KAFKA_NETCONFIG_GROUP_ID = "radius-netconfig-group";


    //For Event types

    public static final String UPDATE_CONCURRENCY = "UPDATE_CONCURRENCY";

    public static final String CUSTOMER_ENDDATE = "CUSTOMER_ENDDATE";

    public static final String SEND_QUOTA = "SEND_QUOTA";
    public static final String SEND_QUOTA_RESET = "SEND_QUOTA_RESET";

    public static final String QUOTA_INTRIM = "QUOTA_INTRIM";

    public static final String CUSTOMERS_UPDATE_RESERVED_QUOTA = "CUSTOMERS_UPDATE_RESERVED_QUOTA";

    public static final String SEND_CUSTOMER_CREATE_AND_UPDATE_DATA = "SEND_CUSTOMER_CREATE_AND_UPDATE_DATA";

    public static final String ZONE_SAVE = "ZONE_SAVE";
    public static final String ZONE_UPDATE = "ZONE_UPDATE";
    public static final String ZONE_DELETE = "ZONE_DELETE";

    public static final String PULSE_SAVE = "PULSE_SAVE";
    public static final String PULSE_UPDATE = "PULSE_UPDATE";
    public static final String PULSE_DELETE = "PULSE_DELETE";

    public static final String RATE_PACKAGE_SAVE = "RATE_PACKAGE_SAVE";
    public static final String RATE_PACKAGE_UPDATE = "RATE_PACKAGE_UPDATE";
    public static final String RATE_PACKAGE_DELETE = "RATE_PACKAGE_DELETE";

    public static final String RATE_PACKAGE_GROUP_SAVE = "RATE_PACKAGE_GROUP_SAVE";
    public static final String RATE_PACKAGE_GROUP_UPDATE = "RATE_PACKAGE_GROUP_UPDATE";
    public static final String RATE_PACKAGE_GROUP_DELETE = "RATE_PACKAGE_GROUP_DELETE";

    public static final String RATE_PACKAGE_GROUP_MAPPING_SAVE = "RATE_PACKAGE_GROUP_MAPPING_SAVE";
    public static final String RATE_PACKAGE_GROUP_MAPPING_UPDATE = "RATE_PACKAGE_GROUP_MAPPING_UPDATE";
    public static final String RATE_PACKAGE_GROUP_MAPPING_DELETE = "RATE_PACKAGE_GROUP_MAPPING_DELETE";


//    CPM

    public static final String PLANGROUP_SAVE = "PLANGROUP_SAVE";
    public static final String PLANGROUP_UPDATE = "PLANGROUP_UPDATE";
    public static final String PLANGROUP_DELETE = "PLANGROUP_DELETE";

}
