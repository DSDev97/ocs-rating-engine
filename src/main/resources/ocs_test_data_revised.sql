-- ============================================
-- OCS Microservice - Test Data Script
-- Single Line Format for DBeaver Compatibility
-- ============================================
use telco_ocs;

-- ============================================
-- 1. CUSTOMERS
-- ============================================
INSERT INTO tblcustomers (custid, title, username, password, firstname, lastname, custname, contactperson, cafno, email, mobile, phone, voicesrvtype, didno, childdidno, intercomgrp, custcategory, cstatus, invoiceoption, failcount, accountnumber, customertype, NEXTBILLDATE, LASTBILLDATE, MVNOID, BUID, calendartype, invoice_type, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, is_deleted, outstandingbalance, partnerid, nextquotaresetdate) VALUES (11389, 'Mr', 'testuser1', 'password123', 'Test1', 'User1', 'Test User1', 'Test User1', 'CAF001', 'test1@example.com', '919876543210', '919876543210', 'VOICE', NULL, NULL, NULL, 'STANDARD', 'Active', NULL, 0, 'ACC001', 'Postpaid', CURDATE(), CURDATE(), 1, 1, 'English', 'English', 'SYSTEM', 'SYSTEM', 1, 1, 0, 0.0, 1, CURDATE()) ON DUPLICATE KEY UPDATE cstatus = 'Active', updatebyname = 'SYSTEM';

INSERT INTO tblcustomers (custid, title, username, password, firstname, lastname, custname, contactperson, cafno, email, mobile, phone, voicesrvtype, didno, childdidno, intercomgrp, custcategory, cstatus, invoiceoption, failcount, accountnumber, customertype, NEXTBILLDATE, LASTBILLDATE, MVNOID, BUID, calendartype, invoice_type, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, is_deleted, outstandingbalance, partnerid, nextquotaresetdate) VALUES (11390, 'Mr', 'testuser2', 'password123', 'Test2', 'User2', 'Test User2', 'Test User2', 'CAF002', 'test2@example.com', '918888777766', '918888777766', 'VOICE', NULL, NULL, NULL, 'STANDARD', 'Active', NULL, 0, 'ACC002', 'Postpaid', CURDATE(), CURDATE(), 1, 1, 'English', 'English', 'SYSTEM', 'SYSTEM', 1, 1, 0, 0.0, 1, CURDATE()) ON DUPLICATE KEY UPDATE cstatus = 'Active', updatebyname = 'SYSTEM';

INSERT INTO tblcustomers (custid, title, username, password, firstname, lastname, custname, contactperson, cafno, email, mobile, phone, voicesrvtype, didno, childdidno, intercomgrp, custcategory, cstatus, invoiceoption, failcount, accountnumber, customertype, NEXTBILLDATE, LASTBILLDATE, MVNOID, BUID, calendartype, invoice_type, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, is_deleted, outstandingbalance, partnerid, nextquotaresetdate) VALUES (11391, 'Mr', 'testuser3', 'password123', 'Test3', 'User3', 'Test User3', 'Test User3', 'CAF003', 'test3@example.com', '917777666655', '917777666655', 'VOICE', NULL, NULL, NULL, 'STANDARD', 'Active', NULL, 0, 'ACC003', 'Postpaid', CURDATE(), CURDATE(), 1, 1, 'English', 'English', 'SYSTEM', 'SYSTEM', 1, 1, 0, 0.0, 1, CURDATE()) ON DUPLICATE KEY UPDATE cstatus = 'Active', updatebyname = 'SYSTEM';

-- ============================================
-- 2. PLAN GROUPS
-- ============================================
ALTER TABLE tblmplangroup ADD COLUMN createdby VARCHAR(40) DEFAULT 'SYSTEM';
ALTER TABLE tblmplangroup ADD COLUMN lastmodifiedby VARCHAR(40) DEFAULT 'SYSTEM';
ALTER TABLE tblmplangroup ADD COLUMN createdate DATETIME DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tblmplangroup ADD COLUMN lastmodificationdate DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;
ALTER TABLE tblmplangroup ADD COLUMN mvno_name VARCHAR(100);

INSERT INTO tblmplangroup (plangroupid, plangroupname, status, plantype, planmode, plangrouptype, PLANCATEGORY, is_deleted, dbr, BUID, allowdiscount, offerprice, plan_currency_balance, MVNOID, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, createdby, lastmodifiedby, createdate, lastmodificationdate, mvno_name) VALUES (1, 'Premium Plan Group', 'Active', 'POSTPAID', 'NORMAL', 'STANDARD', 'VOICE', 0, 100.00, 1, 1, 800.00, 15000.00, 1, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 'SYSTEM', 'SYSTEM', NOW(), NOW(), 'Default MVNO') ON DUPLICATE KEY UPDATE status = 'Active', is_deleted = 0, LASTMODIFIEDDATE = NOW(), lastmodificationdate = NOW();

INSERT INTO tblmplangroup (plangroupid, plangroupname, status, plantype, planmode, plangrouptype, PLANCATEGORY, is_deleted, dbr, BUID, allowdiscount, offerprice, plan_currency_balance, MVNOID, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, createdby, lastmodifiedby, createdate, lastmodificationdate, mvno_name) VALUES (2, 'Standard Plan Group', 'Active', 'POSTPAID', 'NORMAL', 'STANDARD', 'VOICE', 0, 50.00, 1, 1, 500.00, 10000.00, 1, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 'SYSTEM', 'SYSTEM', NOW(), NOW(), 'Default MVNO') ON DUPLICATE KEY UPDATE status = 'Active', is_deleted = 0, LASTMODIFIEDDATE = NOW(), lastmodificationdate = NOW();

-- ============================================
-- 3. RATE PACKAGE GROUPS (Before Plans)
-- ============================================
INSERT INTO tblm_rate_package_group (group_id, group_name, description, is_deleted, created_date, modified_date) VALUES (999, 'Voice Rating Group', 'Rate package group for voice plans', 0, NOW(), NOW()) ON DUPLICATE KEY UPDATE is_deleted = 0, modified_date = NOW();

INSERT INTO tblm_rate_package_group (group_id, group_name, description, is_deleted, created_date, modified_date) VALUES (1000, 'Data Rating Group', 'Rate package group for data plans', 0, NOW(), NOW()) ON DUPLICATE KEY UPDATE is_deleted = 0, modified_date = NOW();

-- ============================================
-- 4. POSTPAID PLANS (with package_group_id)
-- ============================================
INSERT INTO TBLMPOSTPAIDPLAN (POSTPAIDPLANID, NAME, DISPLAYNAME, PLANCODE, DESCRIPTION, PLANCATEGORY, STARTDATE, ENDDATE, QUOTA, QUOTAUNIT, UPLOADQOS, DOWNLOADQOS, STATUS, PLANSTATUS, SLICE, SLICEUNIT, MVNOID, plantype, dbr, plangroup, validity, maxconcurrentsession, quotatype, offerprice, quotarestinterval, unitsofvalidity, use_quota, chunk, usage_quota_type, package_group_id, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, is_delete) VALUES (50, 'Premium Voice Plan', 'Premium Voice Plan', 'PVP001', 'Premium voice plan', 'VOICE', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 1 YEAR), 15000, 'SECONDS', '1024', '2048', 'Active', 'Active', 60, 'SECONDS', 1, 'POSTPAID', 100.00, 'Premium Plan Group', 365, '5', 'VOICE', 500.00, 'MONTHLY', 'Days', 1, 60.00, 'TOTAL', 999, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE STATUS = 'Active', is_delete = 0, LASTMODIFIEDDATE = NOW();

INSERT INTO TBLMPOSTPAIDPLAN (POSTPAIDPLANID, NAME, DISPLAYNAME, PLANCODE, DESCRIPTION, PLANCATEGORY, STARTDATE, ENDDATE, QUOTA, QUOTAUNIT, UPLOADQOS, DOWNLOADQOS, STATUS, PLANSTATUS, SLICE, SLICEUNIT, MVNOID, plantype, dbr, plangroup, validity, maxconcurrentsession, quotatype, offerprice, quotarestinterval, unitsofvalidity, use_quota, chunk, usage_quota_type, package_group_id, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, is_delete) VALUES (51, 'Premium Data Plan', 'Premium Data Plan', 'PDP001', 'Premium data plan', 'DATA', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 1 YEAR), 50000, 'MB', '2048', '4096', 'Active', 'Active', 100, 'MB', 1, 'POSTPAID', 150.00, 'Premium Plan Group', 365, '3', 'DATA', 300.00, 'MONTHLY', 'Days', 1, 100.00, 'TOTAL', 1000, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE STATUS = 'Active', is_delete = 0, LASTMODIFIEDDATE = NOW();

INSERT INTO TBLMPOSTPAIDPLAN (POSTPAIDPLANID, NAME, DISPLAYNAME, PLANCODE, DESCRIPTION, PLANCATEGORY, STARTDATE, ENDDATE, QUOTA, QUOTAUNIT, UPLOADQOS, DOWNLOADQOS, STATUS, PLANSTATUS, SLICE, SLICEUNIT, MVNOID, plantype, dbr, plangroup, validity, maxconcurrentsession, quotatype, offerprice, quotarestinterval, unitsofvalidity, use_quota, chunk, usage_quota_type, package_group_id, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, is_delete) VALUES (52, 'Standard Voice Plan', 'Standard Voice Plan', 'SVP001', 'Standard voice plan', 'VOICE', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 1 YEAR), 10000, 'SECONDS', '512', '1024', 'Active', 'Active', 60, 'SECONDS', 1, 'POSTPAID', 50.00, 'Standard Plan Group', 365, '5', 'VOICE', 300.00, 'MONTHLY', 'Days', 1, 60.00, 'TOTAL', 999, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE STATUS = 'Active', is_delete = 0, LASTMODIFIEDDATE = NOW();

INSERT INTO TBLMPOSTPAIDPLAN (POSTPAIDPLANID, NAME, DISPLAYNAME, PLANCODE, DESCRIPTION, PLANCATEGORY, STARTDATE, ENDDATE, QUOTA, QUOTAUNIT, UPLOADQOS, DOWNLOADQOS, STATUS, PLANSTATUS, SLICE, SLICEUNIT, MVNOID, plantype, dbr, plangroup, validity, maxconcurrentsession, quotatype, offerprice, quotarestinterval, unitsofvalidity, use_quota, chunk, usage_quota_type, package_group_id, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, is_delete) VALUES (53, 'Standard Data Plan', 'Standard Data Plan', 'SDP001', 'Standard data plan', 'DATA', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 1 YEAR), 30000, 'MB', '1024', '2048', 'Active', 'Active', 100, 'MB', 1, 'POSTPAID', 75.00, 'Standard Plan Group', 365, '3', 'DATA', 200.00, 'MONTHLY', 'Days', 1, 100.00, 'TOTAL', 1000, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE STATUS = 'Active', is_delete = 0, LASTMODIFIEDDATE = NOW();

INSERT INTO TBLMPOSTPAIDPLAN (POSTPAIDPLANID, NAME, DISPLAYNAME, PLANCODE, DESCRIPTION, PLANCATEGORY, STARTDATE, ENDDATE, QUOTA, QUOTAUNIT, UPLOADQOS, DOWNLOADQOS, STATUS, PLANSTATUS, SLICE, SLICEUNIT, MVNOID, plantype, dbr, plangroup, validity, maxconcurrentsession, quotatype, offerprice, quotarestinterval, unitsofvalidity, use_quota, chunk, usage_quota_type, package_group_id, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, is_delete) VALUES (54, 'Individual Voice Plan', 'Individual Voice Plan', 'IVP001', 'Individual voice only plan', 'VOICE', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 1 YEAR), 8000, 'SECONDS', '512', '1024', 'Active', 'Active', 60, 'SECONDS', 1, 'POSTPAID', 40.00, 'Individual', 365, '5', 'VOICE', 250.00, 'MONTHLY', 'Days', 1, 60.00, 'TOTAL', 999, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE STATUS = 'Active', is_delete = 0, LASTMODIFIEDDATE = NOW();

-- ============================================
-- 5. PLAN GROUP MAPPINGS
-- ============================================
ALTER TABLE tblmplangroupmapping ADD COLUMN createdby VARCHAR(40) DEFAULT 'SYSTEM';
ALTER TABLE tblmplangroupmapping ADD COLUMN lastmodifiedby VARCHAR(40) DEFAULT 'SYSTEM';
ALTER TABLE tblmplangroupmapping ADD COLUMN createdate DATETIME DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE tblmplangroupmapping ADD COLUMN lastmodificationdate DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;

INSERT INTO tblmplangroupmapping (plangroupmappingid, plangroupid, POSTPAIDPLANID, service, is_deleted, MVNOID, newofferprice, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, createdby, lastmodifiedby, createdate, lastmodificationdate) VALUES (1, 1, 50, 'VOICE', 0, 1, 500.00, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 'SYSTEM', 'SYSTEM', NOW(), NOW()) ON DUPLICATE KEY UPDATE is_deleted = 0, LASTMODIFIEDDATE = NOW(), lastmodificationdate = NOW();

INSERT INTO tblmplangroupmapping (plangroupmappingid, plangroupid, POSTPAIDPLANID, service, is_deleted, MVNOID, newofferprice, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, createdby, lastmodifiedby, createdate, lastmodificationdate) VALUES (2, 1, 51, 'DATA', 0, 1, 300.00, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 'SYSTEM', 'SYSTEM', NOW(), NOW()) ON DUPLICATE KEY UPDATE is_deleted = 0, LASTMODIFIEDDATE = NOW(), lastmodificationdate = NOW();

INSERT INTO tblmplangroupmapping (plangroupmappingid, plangroupid, POSTPAIDPLANID, service, is_deleted, MVNOID, newofferprice, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, createdby, lastmodifiedby, createdate, lastmodificationdate) VALUES (3, 2, 52, 'VOICE', 0, 1, 300.00, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 'SYSTEM', 'SYSTEM', NOW(), NOW()) ON DUPLICATE KEY UPDATE is_deleted = 0, LASTMODIFIEDDATE = NOW(), lastmodificationdate = NOW();

INSERT INTO tblmplangroupmapping (plangroupmappingid, plangroupid, POSTPAIDPLANID, service, is_deleted, MVNOID, newofferprice, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE, createdby, lastmodifiedby, createdate, lastmodificationdate) VALUES (4, 2, 53, 'DATA', 0, 1, 200.00, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW(), 'SYSTEM', 'SYSTEM', NOW(), NOW()) ON DUPLICATE KEY UPDATE is_deleted = 0, LASTMODIFIEDDATE = NOW(), lastmodificationdate = NOW();

-- ============================================
-- 6. CUSTOMER PLAN MAPPINGS (TBLCUSTPACKAGEREL)
-- ============================================
INSERT INTO TBLCUSTPACKAGEREL (custpackageid, custid, planid, plangroupid, service, startdate, enddate, expirydate, status, qospolicyid, uploadqos, downloadqos, uploadts, downloadts, offerPrice, taxAmount, walletBalUsed, purchaseType, is_delete, cust_plan_status, istriggercoadm, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE) VALUES (1, 11389, 50, 1, 'VOICE', NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR), DATE_ADD(NOW(), INTERVAL 1 YEAR), 'Active', NULL, '1024', '2048', '512', '1024', 500.00, 50.00, 0.0, 'MANUAL', 0, 'Active', 1, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW()) ON DUPLICATE KEY UPDATE status = 'Active', is_delete = 0, LASTMODIFIEDDATE = NOW();

INSERT INTO TBLCUSTPACKAGEREL (custpackageid, custid, planid, plangroupid, service, startdate, enddate, expirydate, status, qospolicyid, uploadqos, downloadqos, uploadts, downloadts, offerPrice, taxAmount, walletBalUsed, purchaseType, is_delete, cust_plan_status, istriggercoadm, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE) VALUES (2, 11390, 52, 2, 'VOICE', NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR), DATE_ADD(NOW(), INTERVAL 1 YEAR), 'Active', NULL, '512', '1024', '256', '512', 300.00, 30.00, 0.0, 'MANUAL', 0, 'Active', 1, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW()) ON DUPLICATE KEY UPDATE status = 'Active', is_delete = 0, LASTMODIFIEDDATE = NOW();

INSERT INTO TBLCUSTPACKAGEREL (custpackageid, custid, planid, plangroupid, service, startdate, enddate, expirydate, status, qospolicyid, uploadqos, downloadqos, uploadts, downloadts, offerPrice, taxAmount, walletBalUsed, purchaseType, is_delete, cust_plan_status, istriggercoadm, createbyname, updatebyname, CREATEDBYSTAFFID, LASTMODIFIEDBYSTAFFID, CREATEDATE, LASTMODIFIEDDATE) VALUES (3, 11391, 54, NULL, 'VOICE', NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR), DATE_ADD(NOW(), INTERVAL 1 YEAR), 'Active', NULL, '512', '1024', '256', '512', 250.00, 25.00, 0.0, 'MANUAL', 0, 'Active', 1, 'SYSTEM', 'SYSTEM', 1, 1, NOW(), NOW()) ON DUPLICATE KEY UPDATE status = 'Active', is_delete = 0, LASTMODIFIEDDATE = NOW();

-- ============================================
-- 7. PULSE MANAGEMENT
-- ============================================
INSERT INTO tblm_pulse_management (pulse_id, pulse_name, pulse_unit, pulse_value, created_by, created_date, modified_date, is_deleted) VALUES (1, 'Voice 60 Second Pulse', 'SECONDS', 60.00, 'SYSTEM', NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE is_deleted = 0, modified_date = NOW();

-- ============================================
-- 8. ZONES
-- ============================================
INSERT INTO tblm_zone (zone_id, zone_name, prefix_pattern, zone_desc) VALUES (1, 'LOCAL', '022,011,080,040,033', 'Local calls - Same city landline') ON DUPLICATE KEY UPDATE zone_desc = VALUES(zone_desc);

INSERT INTO tblm_zone (zone_id, zone_name, prefix_pattern, zone_desc) VALUES (2, 'STD', '0', 'STD calls - Domestic long distance') ON DUPLICATE KEY UPDATE zone_desc = VALUES(zone_desc);

INSERT INTO tblm_zone (zone_id, zone_name, prefix_pattern, zone_desc) VALUES (3, 'MOBILE_ONNET', '6,7,8,9', 'Mobile to Mobile - Same operator') ON DUPLICATE KEY UPDATE zone_desc = VALUES(zone_desc);

INSERT INTO tblm_zone (zone_id, zone_name, prefix_pattern, zone_desc) VALUES (4, 'MOBILE_OFFNET', '6,7,8,9', 'Mobile to Mobile - Other operators') ON DUPLICATE KEY UPDATE zone_desc = VALUES(zone_desc);

INSERT INTO tblm_zone (zone_id, zone_name, prefix_pattern, zone_desc) VALUES (5, 'ISD_USA', '001,1', 'International - USA/Canada') ON DUPLICATE KEY UPDATE zone_desc = VALUES(zone_desc);

INSERT INTO tblm_zone (zone_id, zone_name, prefix_pattern, zone_desc) VALUES (6, 'ISD_UK', '0044,44', 'International - UK/Europe') ON DUPLICATE KEY UPDATE zone_desc = VALUES(zone_desc);

INSERT INTO tblm_zone (zone_id, zone_name, prefix_pattern, zone_desc) VALUES (7, 'ISD_ASIA', '0065,0060,0066', 'International - Singapore/Malaysia/Thailand') ON DUPLICATE KEY UPDATE zone_desc = VALUES(zone_desc);

-- ============================================
-- 9. RATE PACKAGES
-- ============================================
INSERT INTO tblm_rate_package (rate_package_id, package_name, service_type, package_type, pulse_id, rate_per_pulse, rounding_mode, is_pulse_applied, created_by, created_date, modified_date, is_deleted) VALUES (1, 'Local Calls', 'Voice Call Service', 'NON_MONETARY', 1, 1.00, 'UPPER', 1, 'SYSTEM', NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE is_deleted = 0, modified_date = NOW();

INSERT INTO tblm_rate_package (rate_package_id, package_name, service_type, package_type, pulse_id, rate_per_pulse, rounding_mode, is_pulse_applied, created_by, created_date, modified_date, is_deleted) VALUES (2, 'STD Calls', 'Voice Call Service', 'MONETARY', 1, 1.50, 'UPPER', 1, 'SYSTEM', NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE is_deleted = 0, modified_date = NOW();

INSERT INTO tblm_rate_package (rate_package_id, package_name, service_type, package_type, pulse_id, rate_per_pulse, rounding_mode, is_pulse_applied, created_by, created_date, modified_date, is_deleted) VALUES (3, 'Mobile OnNet', 'Voice Call Service', 'NON_MONETARY', 1, 1.00, 'UPPER', 1, 'SYSTEM', NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE is_deleted = 0, modified_date = NOW();

INSERT INTO tblm_rate_package (rate_package_id, package_name, service_type, package_type, pulse_id, rate_per_pulse, rounding_mode, is_pulse_applied, created_by, created_date, modified_date, is_deleted) VALUES (4, 'Mobile OffNet', 'Voice Call Service', 'MONETARY', 1, 1.20, 'UPPER', 1, 'SYSTEM', NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE is_deleted = 0, modified_date = NOW();

INSERT INTO tblm_rate_package (rate_package_id, package_name, service_type, package_type, pulse_id, rate_per_pulse, rounding_mode, is_pulse_applied, created_by, created_date, modified_date, is_deleted) VALUES (5, 'ISD USA', 'Voice Call Service', 'NON_MONETARY', 1, 5.00, 'UPPER', 1, 'SYSTEM', NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE is_deleted = 0, modified_date = NOW();

INSERT INTO tblm_rate_package (rate_package_id, package_name, service_type, package_type, pulse_id, rate_per_pulse, rounding_mode, is_pulse_applied, created_by, created_date, modified_date, is_deleted) VALUES (6, 'ISD UK', 'Voice Call Service', 'MONETARY', 1, 6.00, 'UPPER', 1, 'SYSTEM', NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE is_deleted = 0, modified_date = NOW();

INSERT INTO tblm_rate_package (rate_package_id, package_name, service_type, package_type, pulse_id, rate_per_pulse, rounding_mode, is_pulse_applied, created_by, created_date, modified_date, is_deleted) VALUES (7, 'ISD Asia', 'Voice Call Service', 'MONETARY', 1, 4.00, 'UPPER', 1, 'SYSTEM', NOW(), NOW(), 0) ON DUPLICATE KEY UPDATE is_deleted = 0, modified_date = NOW();
-- ============================================
-- 10. RATE PACKAGE GROUP MAPPING
-- ============================================
INSERT INTO tblt_rate_package_group_mapping (mapping_id, group_id, rate_package_id, zone_mapping_id, checked_item, effective_date, expiry_date) VALUES (1, 999, 1, 1, '^(022|011|080|040|033)', NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR)) ON DUPLICATE KEY UPDATE effective_date = NOW(), expiry_date = DATE_ADD(NOW(), INTERVAL 1 YEAR);

INSERT INTO tblt_rate_package_group_mapping (mapping_id, group_id, rate_package_id, zone_mapping_id, checked_item, effective_date, expiry_date) VALUES (2, 999, 2, 2, '^0[0-9]{9,10}$', NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR)) ON DUPLICATE KEY UPDATE effective_date = NOW(), expiry_date = DATE_ADD(NOW(), INTERVAL 1 YEAR);

INSERT INTO tblt_rate_package_group_mapping (mapping_id, group_id, rate_package_id, zone_mapping_id, checked_item, effective_date, expiry_date) VALUES (3, 999, 3, 3, '^(91)?[6-9][0-9]{9}$', NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR)) ON DUPLICATE KEY UPDATE effective_date = NOW(), expiry_date = DATE_ADD(NOW(), INTERVAL 1 YEAR);

INSERT INTO tblt_rate_package_group_mapping (mapping_id, group_id, rate_package_id, zone_mapping_id, checked_item, effective_date, expiry_date) VALUES (4, 999, 4, 4, '^(91)?[6-9][0-9]{9}$', NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR)) ON DUPLICATE KEY UPDATE effective_date = NOW(), expiry_date = DATE_ADD(NOW(), INTERVAL 1 YEAR);

INSERT INTO tblt_rate_package_group_mapping (mapping_id, group_id, rate_package_id, zone_mapping_id, checked_item, effective_date, expiry_date) VALUES (5, 999, 5, 5, '^(001|1)[0-9]{10}$', NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR)) ON DUPLICATE KEY UPDATE effective_date = NOW(), expiry_date = DATE_ADD(NOW(), INTERVAL 1 YEAR);

INSERT INTO tblt_rate_package_group_mapping (mapping_id, group_id, rate_package_id, zone_mapping_id, checked_item, effective_date, expiry_date) VALUES (6, 999, 6, 6, '^(0044|44)[0-9]{10}$', NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR)) ON DUPLICATE KEY UPDATE effective_date = NOW(), expiry_date = DATE_ADD(NOW(), INTERVAL 1 YEAR);

INSERT INTO tblt_rate_package_group_mapping (mapping_id, group_id, rate_package_id, zone_mapping_id, checked_item, effective_date, expiry_date) VALUES (7, 999, 7, 7, '^(0065|0060|0066)', NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR)) ON DUPLICATE KEY UPDATE effective_date = NOW(), expiry_date = DATE_ADD(NOW(), INTERVAL 1 YEAR);

-- ============================================
-- VERIFICATION QUERIES
-- ============================================
SELECT '=== CUSTOMERS ===' AS Section;
SELECT custid, username, mobile, cstatus FROM tblcustomers WHERE custid IN (11389,11390,11391);

SELECT '=== PLAN GROUPS ===' AS Section;
SELECT plangroupid, plangroupname, status FROM tblmplangroup WHERE plangroupid IN (1,2);

SELECT '=== RATE PACKAGE GROUPS ===' AS Section;
SELECT group_id, group_name, description FROM tblm_rate_package_group WHERE group_id IN (999,1000);

SELECT '=== POSTPAID PLANS ===' AS Section;
SELECT POSTPAIDPLANID, NAME, quotatype, package_group_id FROM TBLMPOSTPAIDPLAN WHERE POSTPAIDPLANID IN (50,51,52,53,54);

SELECT '=== PLAN GROUP MAPPINGS ===' AS Section;
SELECT pgm.plangroupmappingid, pg.plangroupname, p.NAME as plan_name, pgm.service FROM tblmplangroupmapping pgm JOIN tblmplangroup pg ON pgm.plangroupid = pg.plangroupid JOIN TBLMPOSTPAIDPLAN p ON pgm.POSTPAIDPLANID = p.POSTPAIDPLANID WHERE pgm.plangroupid IN (1,2);

SELECT '=== CUSTOMER PLAN MAPPINGS ===' AS Section;
SELECT cpr.custpackageid, c.username, p.NAME as plan_name, pg.plangroupname, cpr.service, cpr.status FROM TBLCUSTPACKAGEREL cpr JOIN tblcustomers c ON cpr.custid = c.custid JOIN TBLMPOSTPAIDPLAN p ON cpr.planid = p.POSTPAIDPLANID LEFT JOIN tblmplangroup pg ON cpr.plangroupid = pg.plangroupid WHERE cpr.custid IN (11389,11390,11391);

SELECT '=== ZONES ===' AS Section;
SELECT zone_id, zone_name, prefix_pattern, zone_desc FROM tblm_zone;

SELECT '=== RATE PACKAGES ===' AS Section;
SELECT rate_package_id, package_name, service_type, rate_per_pulse FROM tblm_rate_package WHERE rate_package_id >= 1;

SELECT '=== RATE PACKAGE GROUP MAPPING ===' AS Section;
SELECT m.mapping_id, m.group_id, r.package_name, z.zone_name, m.checked_item FROM tblt_rate_package_group_mapping m LEFT JOIN tblm_rate_package r ON m.rate_package_id = r.rate_package_id LEFT JOIN tblm_zone z ON m.zone_mapping_id = z.zone_id WHERE m.group_id = 999;

SELECT '=== TEST DATA SETUP COMPLETE ===' AS Status;
