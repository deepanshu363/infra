sql_query = """
DECLARE @cacheLocation varchar(256);
DECLARE @resultsURL varchar(256);
DECLARE @BAXPath varchar(256);
DECLARE @VCCluster varchar(256);
DECLARE @Datastore varchar(256);
DECLARE @DatastoreFQDN varchar(256);
SET @cacheLocation = '\\10.25.67.17\CDA-Artifacts';
SET @resultsURL = 'http://cdcdajmsv2.cda.bea.lab';
SET @BAXPath = 'https://cldlvprdapp0741.corpzone.internalzone.com:9100/BAX/v1.0/';
SET @VCCluster = 'InterOp-Cluster01'
SET @Datastore = 'LVSTintri14' 
SET @DatastoreFQDN = @Datastore + '.beaeng.mfeeng.org';
DECLARE @VCId int;
DECLARE @GeoId int;
DECLARE @VcenterId int;
DECLARE @EsxId int;
INSERT INTO cda.RM.VCInfos VALUES  ('ORBIT-VC01', 'INTEROP', '10.25.84.13,10.25.84.14', 'creds.json', 'cda.bea.lab', 'cloudDomain', '8.8.8.8', 'https://interop-vc01.beaeng.mfeeng.org')
SELECT @VCId = Id FROM cda.RM.VCInfos WHERE UniqueID = 'ORBIT-VC01'
SELECT @VCId
INSERT INTO CDA.RM.Geos VALUES ('ORB', @cacheLocation, @resultsURL, @BAXPath, 'https://interop-vc01.beaeng.mfeeng.org')
SELECT @GeoId = ID FROM cda.RM.Geos WHERE [GeoName] = 'ORB'
SELECT @GeoId
INSERT INTO CDA.RM.VCenters VALUES (10, 0, @VCId, @GeoId, 85)
SELECT @VcenterId = Id FROM CDA.RM.VCenters WHERE [VCenterInfo_Id] = @VCId AND [GeoResources_Id] = @GeoId
SELECT @VcenterId
INSERT INTO CDA.RM.ESXServers VALUES (100, 10, @VCCluster, @Datastore, 0, @VcenterId, 'Normal')
SELECT @EsxId = Id FROM CDA.RM.ESXServers WHERE [ServerName] = @VCCluster
SELECT @EsxId
INSERT INTO CDA.RM.DataStores VALUES (0, 1000, 0, 0, 0, 800, 800, @DatastoreFQDN, '2020-10-07 18:57:22.5609629', NULL, NULL, NULL, @VcenterId, 4950, 0, 0, 75, NULL, NULL, NULL, '2020-10-07 18:57:22.5609629', 0)
INSERT INTO CDA.RM.VLANs VALUES ('VLAN3700', '255.255.128.0', '10.26.127.252', @EsxId)
"""