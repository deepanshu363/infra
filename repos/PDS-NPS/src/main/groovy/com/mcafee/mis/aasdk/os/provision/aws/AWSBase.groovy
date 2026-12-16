package com.mcafee.mis.aasdk.os.provision.aws

import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineInfo
import com.amazonaws.util.StringUtils
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.core.SdkRequest
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration
import software.amazon.awssdk.core.retry.RetryPolicy
import software.amazon.awssdk.core.waiters.WaiterOverrideConfiguration
import software.amazon.awssdk.http.SdkHttpClient
import software.amazon.awssdk.http.apache.ApacheHttpClient
import software.amazon.awssdk.http.apache.ProxyConfiguration
import software.amazon.awssdk.http.async.SdkAsyncHttpClient
import software.amazon.awssdk.http.nio.netty.NettyNioAsyncHttpClient
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.ec2.Ec2AsyncClient
import software.amazon.awssdk.services.ec2.Ec2Client
import software.amazon.awssdk.services.ec2.model.*
import software.amazon.awssdk.services.ec2.waiters.Ec2Waiter

import java.text.SimpleDateFormat
import java.time.Duration
import java.util.concurrent.CompletableFuture

class AWSBase {
    protected static Ec2Client ec2
    protected static Ec2AsyncClient ec2Async
    protected static Core m_aasdk = null
    protected static WaiterOverrideConfiguration waiterConfig = null
    protected MachineInfo m_machineInfo = null
    protected String accessKey = null
    protected String secretAccessKey = null
    protected String subnetId = null
    protected String securityGroup = null

    private String instanceId


    private void getAWSStuff() {
        //first check if keys were passed in the PBJ
        accessKey = m_aasdk.Config.getUserParamItem("aws_access_key")
        secretAccessKey = m_aasdk.Config.getUserParamItem("aws_secret_access_key")
        subnetId = m_aasdk.Config.getUserParamItem("aws_subnet_id")
        securityGroup = m_aasdk.Config.getUserParamItem("aws_security_group_id")
        if(accessKey == null || secretAccessKey == null){
            //now check CDA Defaults
            CDA cda = new CDA (m_aasdk)
            if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
                if(m_aasdk.Config.getOrbitEnv() == "PROD") {
                    accessKey = cda.downloadCDADefault("orbit_aws_access_key_prod", true)
                    secretAccessKey =  cda.downloadCDADefault("orbit_aws_secret_access_key_prod", true)
                } else {
                    accessKey = cda.downloadCDADefault("orbit_aws_access_key_stage", true)
                    secretAccessKey =  cda.downloadCDADefault("orbit_aws_secret_access_key_stage", true)
                }
            } else {
                accessKey = cda.downloadCDADefault("cda_aws_access_key", true)
                secretAccessKey =  cda.downloadCDADefault("cda_aws_secret_access_key", true)
            }
        }
        if(subnetId == null){
            CDA cda = new CDA (m_aasdk)
            if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
                if(m_aasdk.Config.getOrbitEnv() == "PROD") {
                    subnetId = cda.downloadCDADefault("orbit_aws_subnetId_prod", false)
                } else {
                    subnetId = cda.downloadCDADefault("orbit_aws_subnetId_stage", false)
                }
            } else {
                subnetId = cda.downloadCDADefault("cda_aws_subnetId", false)
            }
        }

        if(securityGroup == null){
            CDA cda = new CDA (m_aasdk)
            if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
                if(m_aasdk.Config.getOrbitEnv() == "PROD") {
                    securityGroup = cda.downloadCDADefault("orbit_aws_security_group_id_prod", false)
                } else {
                    securityGroup = cda.downloadCDADefault("orbit_aws_security_group_id_stage", false)
                }
            } else {
                securityGroup = cda.downloadCDADefault("cda_aws_security_group_id", false)
            }
        }

        if(accessKey == null || secretAccessKey == null) {
            String error = "AWSBase::getAWSStuff AWS Credentials were not found anywhere!"
            m_aasdk.Log.Error(error)
            throw new Exception(error)
        }
        if(subnetId == null) {
            m_aasdk.Log.Warn("AWSBase::getAWSStuff Could not find a subnet to build in!")
        }
        if(securityGroup == null) {
            m_aasdk.Log.Warn("AWSBase::getAWSStuff Could not find a security group to build in!")
        }
    }

    private static List<Tag> getCommonTags(){
        ArrayList<Tag> tags = new ArrayList<Tag>()
        tags.add(Tag.builder().key("PDS_User_CostCenter").value(String.valueOf(m_aasdk.Config.getPortalUserCostCenter())).build())
        tags.add(Tag.builder().key("PDS_User_BusinessGroup").value(m_aasdk.Config.getPortalUserBusinessGroup()).build())
        tags.add(Tag.builder().key("PDS_User_BusinessUnit").value(m_aasdk.Config.getPortalUserBusinessUnit()).build())
        tags.add(Tag.builder().key("PDS_User_Email").value(m_aasdk.Config.getPortalUserEmail()).build())

        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            tags.add(Tag.builder().key("PDS_Environment").value(m_aasdk.Config.getOrbitEnv()).build())
        } else {
            tags.add(Tag.builder().key("PDS_Environment").value(m_aasdk.Config.getEnvironment().name()).build())
        }
        tags.add(Tag.builder().key("PDS_JobId").value(m_aasdk.Config.getJobGuid()).build())
        tags.add(Tag.builder().key("PDS_Service").value("cda-nps").build())
        return tags
    }

    public AWSBase(Core aasdk, MachineInfo machineInfo, String region = "") {
        m_aasdk = aasdk
        m_machineInfo = machineInfo

        if (region == "") {
            region = m_aasdk.Config.getUserParamItem("aws_default_region")
            if(region == null){
                region = "us-west-2"
            }
        }
        getAWSStuff()

        if(ec2 == null) {
            String proxy = "http://" + m_aasdk.Config.getInternalProxy() + ":" + m_aasdk.Config.getInternalProxyPort()

            AwsBasicCredentials credentials = AwsBasicCredentials.create(accessKey, secretAccessKey)
            StaticCredentialsProvider credentialsProvider = StaticCredentialsProvider.create(credentials)

            ClientOverrideConfiguration clientOverrideConfiguration =
                    ClientOverrideConfiguration.builder()
                            .apiCallAttemptTimeout(Duration.ofSeconds(25))
                            .retryPolicy(RetryPolicy.builder().numRetries(3).build())
                            .build();

            SdkHttpClient apacheHttpClient = ApacheHttpClient.builder()
                    .proxyConfiguration(ProxyConfiguration.builder()
                            .endpoint(URI.create(proxy))
                            .build())
                    .build();

            ec2 = Ec2Client.builder()
                    .overrideConfiguration(clientOverrideConfiguration)
                    .credentialsProvider(credentialsProvider)
                    .region(Region.of(region))
                    .httpClient(apacheHttpClient)
                    .build()

            SdkAsyncHttpClient apacheAsyncHttpClient = NettyNioAsyncHttpClient.builder()
                    .proxyConfiguration(software.amazon.awssdk.http.nio.netty.ProxyConfiguration.builder()
                            .host(m_aasdk.Config.getInternalProxy())
                            .port(m_aasdk.Config.getInternalProxyPort())
                            .build())
                    .build();


            ec2Async = Ec2AsyncClient.builder()
                    .overrideConfiguration(clientOverrideConfiguration)
                    .credentialsProvider(credentialsProvider)
                    .region(Region.of(region))
                    .httpClient(apacheAsyncHttpClient)
                    .build()

            //TODO:: When to call ec2.close()?
        }

        if(waiterConfig == null){
            waiterConfig = WaiterOverrideConfiguration.builder()
                    .waitTimeout(Duration.ofMinutes(5))
                    .maxAttempts(20) //check every 15 seconds for 5 minutes
                    .build()
        }
    }

    public boolean createEc2(int retries = 3) {
        //check if an ec2 instance already exists with the machine name
        Instance instance = lookupInstance(m_machineInfo.getName(),m_aasdk.Config.getJobGuid())
        if(instance != null){
            m_aasdk.Log.Info("AWSBase::createEc2 already found an instance of machine tags name: ${m_machineInfo.getName()}, JobId:${m_aasdk.Config.getJobGuid()}. Skipping provisioning...")
            return true
        }
        ArrayList<Tag> tags = new ArrayList<Tag>()
        tags.add(Tag.builder().key("Name").value(m_machineInfo.getName()).build())
        tags.add(Tag.builder().key("PDS_Name").value(m_machineInfo.getName()).build())

        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            tags.add(Tag.builder().key("PDS_ProductName").value(m_aasdk.Config.getOrbitProductName()).build())
        }
        //Tags for billing
        tags.addAll(getCommonTags())
        TagSpecification tagSpec = TagSpecification.builder().tags(tags).resourceType(ResourceType.INSTANCE).build()

        ArrayList<Tag> volumeTags = new ArrayList<Tag>()
        volumeTags.add(Tag.builder().key("Name").value(m_machineInfo.getName()).build())
        volumeTags.add(Tag.builder().key("PDS_Machine").value(m_machineInfo.getName()).build())
        volumeTags.addAll(getCommonTags())
        TagSpecification volumeTagSpec = TagSpecification.builder().tags(volumeTags).resourceType(ResourceType.VOLUME).build()

        String ami = m_machineInfo.getAmi()
        String instanceType = m_machineInfo.getInstanceType()

        if(ami == null || instanceType == null){
            m_aasdk.Log.Error("AWSBase::createEc2 No ami or instanceType found for: ${m_machineInfo.getName()}, JobId:${m_aasdk.Config.getJobGuid()}")
            return false
        }

        if(subnetId == null){
            m_aasdk.Log.Warn("AWSBase::createEc2 No subnetId was provided for building EC2 instances, trying with default VPC...")
        }

        ArrayList<String> securityGroups = new ArrayList<String>()
        securityGroups.add(securityGroup)

        RunInstancesRequest.Builder runRequestBuilder = RunInstancesRequest.builder()
                .imageId(ami)
                .instanceType(instanceType)
                .maxCount(1)
                .minCount(1)
                .subnetId(subnetId)
                .securityGroupIds(securityGroups)
                .tagSpecifications(tagSpec, volumeTagSpec)

        //don't modify the hard drive size on orbit machines
        if(m_aasdk.Config.getPodType() != Constants.POD_TYPE.ORBIT_NODE) {
            try {
                // Get the default root device name for the AMI
                DescribeImagesRequest describeImagesRequest = DescribeImagesRequest.builder()
                        .imageIds(ami)
                        .build()
                DescribeImagesResponse describeImagesResponse = ec2.describeImages(describeImagesRequest)
                String rootDeviceName = describeImagesResponse.images().get(0).rootDeviceName()

                EbsBlockDevice ebs = EbsBlockDevice.builder()
                        .volumeSize(m_machineInfo.diskSizeGB)  // Size in Gb
                        .volumeType("gp2") // Type of volume (e.g., gp2 for general purpose SSD)
                        .deleteOnTermination(true)
                        .build()

                // Define the block device mapping
                BlockDeviceMapping blockDevice = BlockDeviceMapping.builder()
                        .deviceName(rootDeviceName) // Root device name, should map to C drive on windows privisioning too
                        .ebs(ebs)
                        .build()

                runRequestBuilder.blockDeviceMappings(blockDevice)
            } catch (Ec2Exception e) {
                m_aasdk.Log.Info("AWSBase::createEc2 failed to set hard drive size with AWS exception: ${e.awsErrorDetails().errorMessage()}")
            } catch (Exception e) {
                m_aasdk.Log.Info("AWSBase::createEc2 failed to set hard drive size with exception: ${e.message}")
            }
        }

        RunInstancesRequest runRequest = runRequestBuilder.build()

        boolean success = false
        while(retries >= 0 && !success) {
            try{
                m_aasdk.Log.Info("AWSBase::createEc2 with ${retries} retries remaining")
                RunInstancesResponse response = ec2.runInstances(runRequest);
                if(response.instances() != null && response.instances().size() > 0 ){
                    instanceId = response.instances()[0].instanceId()
                    m_machineInfo.setIpAddress(response.instances()[0].privateIpAddress())
                    success = true
                }
            } catch (Ec2Exception e) {
                m_aasdk.Log.Info("AWSBase::createEc2 failed with exception: ${e.awsErrorDetails().errorMessage()}. ${retries} retries remaining")
            }
            retries--
        }

        if(success) {
            success = waitAndCheckInstanceState(m_machineInfo.getName(), m_aasdk.Config.getJobGuid(), InstanceStateName.RUNNING)
            if(success) {
                m_aasdk.Log.Info("AWSBase::createEc2 Successfully created ec2 for machine ${m_machineInfo.getName()}. InstanceId: ${instanceId}")
            } else {
                m_aasdk.Log.Error("AWSBase::createEc2 Created ec2 for machine ${m_machineInfo.getName()}, but machine is not in running state after waiting. InstanceId: ${instanceId}")
            }
        }
        return success
    }

    public static Instance lookupInstance(String name, String jobGuid) {
        Instance toRet = null
        String nextToken = null;
        Filter nameFilter = Filter.builder().name("tag:PDS_Name").values(name).build()
        Filter guidFilter = Filter.builder().name("tag:PDS_JobId").values(jobGuid).build()

        boolean loop = true //this is necessary because groovy doesn't have do while :/
        while(loop) {
            DescribeInstancesRequest request = DescribeInstancesRequest.builder().filters(nameFilter, guidFilter).nextToken(nextToken).maxResults(5).build()
            DescribeInstancesResponse response = ec2.describeInstances(request)
            if(response != null) {
                for (Reservation reservation : response.reservations()) {
                    for (Instance instance : reservation.instances()) {
                        if(instance.state().name() != InstanceStateName.TERMINATED){
                            toRet = instance
                        }
                    }
                }
            }
            nextToken = response.nextToken()
            if(nextToken == null) {
                loop = false
            }
        }

        return toRet
    }

    public String getInstanceId() {
        if(instanceId == null) {
            Instance instance = lookupInstance(m_machineInfo.getName(), m_aasdk.Config.getJobGuid())
            if(instance != null){
                instanceId = instance.instanceId()
            } else {
                m_aasdk.Log.Error("AWSBase::getInstanceId no instance of machine with tags: PDS_Name: ${m_machineInfo.getName()}, PDS_JobId:${m_aasdk.Config.getJobGuid()} was found.")
            }
        }
        return instanceId
    }

    public static boolean checkInstanceState(String name, String jobGuid, InstanceStateName desiredState) {
        boolean toRet = false
        Instance instance = lookupInstance(name, jobGuid)
        if(instance != null) {
            if(instance.state().name() == desiredState){
                toRet = true
            }
        } else {
            m_aasdk.Log.Error("AWSBase::checkInstanceState no instance of machine with tags: PDS_Name: ${name}, PDS_JobId:${jobGuid} was found.")
        }

        return toRet
    }

    public boolean checkInstanceState(InstanceStateName desiredState) {
        return checkInstanceState(m_machineInfo.getName(), m_aasdk.Config.getJobGuid(), desiredState)
    }

    public static boolean waitAndCheckInstanceState(String name, String jobGuid, InstanceStateName desiredState, long timeoutSeconds = 600) {
        long timeoutMS = Constants.secondsToMilliseonds(timeoutSeconds)
        long sleepLengthMS = Constants.secondsToMilliseonds(15)
        long elapsedMS = 0

        m_aasdk.Log.Info("AWSBase::waitAndCheckInstanceState Waiting for Instance with tags: name: ${name}, JobId:${jobGuid} to reach state:${desiredState.name()}... (${timeoutSeconds} seconds)")
        boolean isInstanceReady = checkInstanceState(name, jobGuid, desiredState)
        while(!isInstanceReady && elapsedMS < timeoutMS) {
            m_aasdk.Log.Info("AWSBase::waitAndCheckInstanceState Instance ${name} not in state:${desiredState.name()} yet. Waiting ${Constants.millisecondsToSeconds(sleepLengthMS)} seconds... (${Constants.millisecondsToSeconds(elapsedMS)})")
            Thread.sleep(sleepLengthMS)
            elapsedMS += sleepLengthMS
            isInstanceReady = checkInstanceState(name, jobGuid, desiredState)
        }
        if(!isInstanceReady) {
            m_aasdk.Log.Warn("AWSBase::waitAndCheckInstanceState Exceeded timeout waiting for Instance ${name}")
            return isInstanceReady
        }

        m_aasdk.Log.Info("AWSBase::waitAndCheckInstanceState Instance ${name} should be in desired state now (${desiredState.name()}).")
        return isInstanceReady
    }

    public boolean waitAndCheckInstanceState(InstanceStateName desiredState) {
        return waitAndCheckInstanceState(m_machineInfo.getName(), m_aasdk.Config.getJobGuid(), desiredState)
    }

    public boolean startInstance(boolean waitForMachineToBeUp, retries = 3) {
        if(instanceId == null){
            if(!getInstanceId()){
                m_aasdk.Log.Error("AWSBase::startInstance cannot find InstanceId for " + m_machineInfo.getName())
                return false
            }
        }
        StartInstancesRequest request = StartInstancesRequest.builder()
                .instanceIds(instanceId)
                .build();

        boolean success = false
        while(retries >= 0 && !success) {
            try{
                m_aasdk.Log.Info("AWSBase::startInstance with ${retries} retries remaining")
                StartInstancesResponse res = ec2.startInstances(request);
                success = true
            } catch (Ec2Exception e)  {
                m_aasdk.Log.Error("AWSBase::startInstance failed with exception: ${e.awsErrorDetails().errorMessage()}. ${retries} retries remaining")
            }
            retries--
        }
        if(waitForMachineToBeUp){
            success = waitAndCheckInstanceState(InstanceStateName.RUNNING)
            if(!success) {
                m_aasdk.Log.Error("AWSBase::startInstance Machine not in RUNNING state after waiting...")
            }
        }

        if(success) {
            m_aasdk.Log.Info("AWSBase::startInstance Successfully started ec2 instance " + m_machineInfo.getName())
        }
        return success
    }

    public boolean startInstanceAsync(int retries = 3) {
        if(instanceId == null){
            if(!getInstanceId()){
                m_aasdk.Log.Error("AWSBase::startInstanceAsync cannot find InstanceId for " + m_machineInfo.getName())
                return false
            }
        }

        StartInstancesRequest request = StartInstancesRequest.builder()
                .instanceIds(instanceId)
                .build();

        boolean success = false
        while(retries >= 0 && !success) {
            try{
                m_aasdk.Log.Info("AWSBase::startInstanceAsync with ${retries} retries remaining")
                CompletableFuture<StartInstancesResponse> response = ec2Async.startInstances(request)
                response.whenComplete {res, err ->
                    if (err != null) {
                        m_aasdk.Log.Error("AWSBase::startInstanceAsync failed to start instance for machine ${m_machineInfo.getName()}, ex: ${err.message}")
                    } else {
                        success = true
                    }
                }
                response.join()
            } catch (Ec2Exception e)  {
                m_aasdk.Log.Error("AWSBase::startInstanceAsync failed with exception: ${e.awsErrorDetails().errorMessage()}. ${retries} retries remaining")
            }
            retries--
        }
        m_aasdk.Log.Info("AWSBase::startInstanceAsync Successfully started ec2 instance " + m_machineInfo.getName())
        return success
    }

    public boolean stopInstance(boolean waitForMachineToStop, int retries = 3) {
        if(instanceId == null){
            if(!getInstanceId()){
                m_aasdk.Log.Error("AWSBase::stopInstance cannot find InstanceId for " + m_machineInfo.getName())
                return false
            }
        }
        StopInstancesRequest request = StopInstancesRequest.builder()
                .instanceIds(instanceId)
                .build();

        boolean success = false
        while(retries >= 0 && !success) {
            try{
                m_aasdk.Log.Info("AWSBase::stopInstance with ${retries} retries remaining")
                ec2.stopInstances(request);
                success = true
            } catch (Ec2Exception e)  {
                m_aasdk.Log.Error("AWSBase::stopInstance failed with exception: ${e.awsErrorDetails().errorMessage()}. ${retries} retries remaining")
            }
            retries--
        }
        if(waitForMachineToStop){
            success = waitAndCheckInstanceState(InstanceStateName.STOPPED)
            if(!success) {
                m_aasdk.Log.Error("AWSBase::stopInstance Machine not in STOPPED state after waiting...")
            }
        }
        if(success) {
            m_aasdk.Log.Info("AWSBase::stopInstance Successfully stopped ec2 instance " + m_machineInfo.getName())
        }
        return success
    }

    public boolean stopInstanceAsync(int retries = 3) {
        if(instanceId == null){
            if(!getInstanceId()){
                m_aasdk.Log.Error("AWSBase::stopInstanceAsync cannot find InstanceId for " + m_machineInfo.getName())
                return false
            }
        }
        StopInstancesRequest request = StopInstancesRequest.builder()
                .instanceIds(instanceId)
                .build();

        boolean success = false
        while(retries >= 0 && !success) {
            try{
                m_aasdk.Log.Info("AWSBase::stopInstanceAsync with ${retries} retries remaining")
                CompletableFuture<StopInstancesRequest> response = ec2Async.stopInstances(request)
                response.whenComplete {res, err ->
                    if (err != null) {
                        m_aasdk.Log.Error("AWSBase::stopInstanceAsync failed to stop instance for machine ${m_machineInfo.getName()}, ex: ${err.message}")
                    } else {
                        success = true
                    }
                }
                response.join()
            } catch (Ec2Exception e)  {
                m_aasdk.Log.Error("AWSBase::stopInstanceAsync failed with exception: ${e.awsErrorDetails().errorMessage()}. ${retries} retries remaining")
            }
            retries--
        }
        m_aasdk.Log.Info("AWSBase::stopInstanceAsync Successfully stopped ec2 instance " + m_machineInfo.getName())
        return success
    }

    public boolean rebootInstance(boolean waitForMachineToBeUp, int retries = 3) {
            if(instanceId == null) {
                if(!getInstanceId()){
                    m_aasdk.Log.Error("AWSBase::rebootInstance cannot find InstanceId for " + m_machineInfo.getName())
                    return false
                }
            }
            RebootInstancesRequest request = RebootInstancesRequest.builder()
                    .instanceIds(instanceId)
                    .build();

        boolean success = false
        while(retries >= 0 && !success) {
            try{
                m_aasdk.Log.Info("AWSBase::rebootInstance with ${retries} retries remaining")
                ec2.rebootInstances(request)
                success = true
            } catch (Ec2Exception e)  {
                m_aasdk.Log.Error("AWSBase::rebootInstance failed with exception: ${e.awsErrorDetails().errorMessage()}. ${retries} retries remaining")
            }
            retries--
        }
        if(waitForMachineToBeUp){
            success = waitAndCheckInstanceState(InstanceStateName.RUNNING)
            if(!success) {
                m_aasdk.Log.Error("AWSBase::rebootInstance Machine not in RUNNING state after waiting...")
            }
        }

        if(success) {
            m_aasdk.Log.Info("AWSBase::rebootInstance Successfully rebooted ec2 instance " + m_machineInfo.getName())
        }

        return success
    }

    public boolean terminateInstance(int retries = 3) {
        Instance instance = lookupInstance(m_machineInfo.getName(),m_aasdk.Config.getJobGuid())
        if(instance == null){
            m_aasdk.Log.Info("AWSBase::terminateInstance could not find an instance of machine tags name: ${m_machineInfo.getName()}, JobId:${m_aasdk.Config.getJobGuid()}. Skipping termination...")
            return true
        }

        instanceId = instance.instanceId()
        TerminateInstancesRequest request = TerminateInstancesRequest.builder()
                .instanceIds(instanceId)
                .build();

        boolean success = false
        while(retries >= 0 && !success) {
            try{
                m_aasdk.Log.Trace("AWSBase::terminateInstance with ${retries} retries remaining")
                ec2.terminateInstances(request)
                success = true
            } catch (Ec2Exception e)  {
                m_aasdk.Log.Error("AWSBase::terminateInstance failed with exception: ${e.awsErrorDetails().errorMessage()}. ${retries} retries remaining")
            }
            retries--
        }
        if(success) {
            try{
                Ec2Waiter waiter = ec2.waiter()

                DescribeInstancesRequest describeSnapshotsRequest = DescribeInstancesRequest.builder()
                        .instanceIds(instanceId)
                        .build()

                waiter.waitUntilInstanceTerminated(describeSnapshotsRequest, waiterConfig)
                m_aasdk.Log.Info("AWSBase::terminateInstance Successfully terminated ec2 instance " + m_machineInfo.getName())
            } catch (Ec2Exception e)  {
                m_aasdk.Log.Error("AWSBase::terminateInstance ec2 was not terminated after waiting. ${e.awsErrorDetails().errorMessage()}.")
                success = false
            }
        }
        return success
    }

    //Volumes are hard drives in AWS
    public List<Volume> getVolumesForInstance(boolean currentlyAttached = true){
        if(currentlyAttached && instanceId == null){
            if(!getInstanceId()){
                m_aasdk.Log.Error("AWSBase::stopInstance cannot find InstanceId for " + m_machineInfo.getName())
                return false
            }
        }

        SdkRequest.Builder describeVolumesRequestBuilder = DescribeVolumesRequest.builder()
        if(currentlyAttached) {
            describeVolumesRequestBuilder.filters(Filter.builder().name("attachment.instance-id").values(instanceId).build())
        } else {
            describeVolumesRequestBuilder.filters(
                    Filter.builder().name("tag:PDS_Machine").values(m_machineInfo.name).build(),
                    Filter.builder().name("tag:PDS_JobId").values(m_aasdk.Config.getJobGuid()).build()
            )
        }
        DescribeVolumesRequest describeVolumesRequest = describeVolumesRequestBuilder.build()
        try {
            DescribeVolumesResponse response = ec2.describeVolumes(describeVolumesRequest)

            if(!response.volumes().isEmpty()) {
                return response.volumes()
            } else {
                m_aasdk.Log.Error("AWSBase::getVolumesForEC2 cannot find volumes for instanceId " + instanceId)
            }
        } catch (Ec2Exception e) {
            m_aasdk.Log.Error("AWSBase::getVolumesForEC2 failed with exception: ${e.awsErrorDetails().errorMessage()}.")
        }
        return null
    }

    public boolean createSnapshotForInstance(String snapshotName) {
        List<Snapshot> existingSnapshots = getSnapshotsForInstance(snapshotName)
        if(existingSnapshots != null && !existingSnapshots.isEmpty()){
            throw new Exception("AWSBase::createSnapshotForInstance: A snaphot with the name \"${snapshotName}\" already exists for machine ${m_machineInfo.name}.")
        }

        ArrayList<Volume> hardDrives = getVolumesForInstance(true)
        if(hardDrives != null) {
            if(instanceId == null){
                if(!getInstanceId()){
                    m_aasdk.Log.Error("AWSBase::createSnapshot cannot find InstanceId for " + m_machineInfo.getName())
                    return false
                }
            }

            boolean success = true
            String timeStamp = new SimpleDateFormat(Constants.LogDateFormat.toString()).format(new Date())
            int diskNumber = 1
            hardDrives.each { volume ->
                try {
                    String snapshotFullName = snapshotName// + "-" + m_machineInfo.name + "-" + "disk" + diskNumber
                    String attachmentName = volume.attachments().find { it.volumeId() == volume.volumeId() }.device()
                    m_aasdk.Log.Info("AWSBase::createSnapshot creating snapshot for " + m_machineInfo.getName() + ", volumeId:" + volume.volumeId() + ", name:" + snapshotFullName)

                    ArrayList<Tag> snapshotTags = new ArrayList<Tag>()
                    snapshotTags.add(Tag.builder().key("Name").value("${m_machineInfo.getName()}-${snapshotName}").build())
                    snapshotTags.add(Tag.builder().key("PDS_Name").value(snapshotName).build())
                    snapshotTags.add(Tag.builder().key("PDS_Machine").value(m_machineInfo.getName()).build())
                    snapshotTags.add(Tag.builder().key("InstanceId").value(instanceId).build())
                    snapshotTags.add(Tag.builder().key("AttachmentName").value(attachmentName).build())
                    snapshotTags.addAll(getCommonTags())
                    TagSpecification tagSpec = TagSpecification.builder().tags(snapshotTags).resourceType(ResourceType.SNAPSHOT).build()

                    CreateSnapshotRequest snapshotRequest = CreateSnapshotRequest.builder()
                            .volumeId(volume.volumeId())
                            .description("Snapshot Created at ${timeStamp} from EC2 with instanceId: ${instanceId}")
                            .tagSpecifications(tagSpec)
                            .build()

                    CreateSnapshotResponse snapshotResponse = ec2.createSnapshot(snapshotRequest)

                    Ec2Waiter waiter = ec2.waiter()

                    DescribeSnapshotsRequest describeSnapshotsRequest = DescribeSnapshotsRequest.builder()
                            .snapshotIds(snapshotResponse.snapshotId())
                            .build()

                    waiter.waitUntilSnapshotCompleted(describeSnapshotsRequest, waiterConfig)
                    m_aasdk.Log.Info("AWSBase::createSnapshot successfully created snapshot for " + m_machineInfo.getName() + ", volumeId:" + volume.volumeId())
                    diskNumber++
                } catch (Ec2Exception e) {
                    m_aasdk.Log.Error("AWSBase::createSnapshot failed to create snapshot for " + m_machineInfo.getName() + ", volumeId:" + volume.volumeId() + ". Exception: " + e.awsErrorDetails())
                    success = false
                }
            }
            return success
        } else {
            m_aasdk.Log.Error("AWSBase::createSnapshot cannot create snapshot for AWS instance with no volumes (How can a virtual machine have 0 hard drives?). Machine= " + m_machineInfo.getName())
        }
        return false
    }

    public List<Snapshot> getSnapshotsForInstance() {
        return getSnapshotsForInstance(null)
    }

    public List<Snapshot> getSnapshotsForInstance(String snapshotName) {
        SdkRequest.Builder describeSnapshotsRequestBuilder = DescribeSnapshotsRequest.builder()
        ArrayList<Filter> filters = new ArrayList<Filter>()
        filters.add(Filter.builder().name("tag:PDS_Machine").values(m_machineInfo.name).build())
        filters.add(Filter.builder().name("tag:PDS_JobId").values(m_aasdk.Config.getJobGuid()).build())

        if(snapshotName != null) {
            filters.add(Filter.builder().name("tag:PDS_Name").values(snapshotName).build())
        }

        describeSnapshotsRequestBuilder.filters(filters)
        DescribeSnapshotsRequest request = describeSnapshotsRequestBuilder.build();
        DescribeSnapshotsResponse response = ec2.describeSnapshots(request)

        if(!response.snapshots().isEmpty()){
            return response.snapshots()
        } else {
            m_aasdk.Log.Warn("AWSBase::listSnapshots No snapshots found for " + m_machineInfo.getName())
            return null
        }
    }

    public boolean deleteSnapshotForInstance(String snapshotName) {
        ArrayList<Snapshot> snapshots = getSnapshotsForInstance()
        if(snapshots != null) {
            ArrayList<Snapshot> snapshotsToDelete = snapshots.findAll { snap -> snap.tags().any{tag -> tag.key() == "PDS_Name" && snapshotName.equalsIgnoreCase(tag.value()) }}
            if(snapshotsToDelete == null || snapshotsToDelete.size() == 0){
                throw new Exception("AWSBase::deleteSnapshot no snapshot found with the name: \"${snapshotName}\" for machine ${m_machineInfo.getName()}")
            }
            boolean success = true
            snapshotsToDelete.each { snapshot ->
                if(!deleteSnapshot(snapshot)){
                    success = false
                }
            }
            return success
        } else {
            m_aasdk.Log.Error("AWSBase::deleteSnapshot cannot delete snapshot " + snapshotName + ". No snapshots found for Machine= " + m_machineInfo.getName())
        }
        return false
    }

    protected boolean deleteSnapshot(Snapshot snapshot) {
        try {
            String snapshotName = snapshot.tags().find { it.key() == 'PDS_Name' }?.value()
            m_aasdk.Log.Info("AWSBase::deleteSnapshot deleting snapshot for " + m_machineInfo.getName() + ", snapshotId:" + snapshot.snapshotId() + ", name:" + snapshotName)

            DeleteSnapshotRequest snapshotRequest = DeleteSnapshotRequest.builder()
                    .snapshotId(snapshot.snapshotId())
                    .build()

            DeleteSnapshotResponse response = ec2.deleteSnapshot(snapshotRequest)
            if(response.sdkHttpResponse().isSuccessful()){
                m_aasdk.Log.Info("AWSBase::deleteSnapshot successfully deleted snapshot for " + m_machineInfo.getName() + ", snapshotName:" + snapshotName)
                return true
            } else {
                m_aasdk.Log.Info("AWSBase::deleteSnapshot failed to deleted snapshot for " + m_machineInfo.getName() + ", snapshotName:" + snapshotName + "| STATUS: ${response.sdkHttpResponse().statusCode()} TEXT:${response.sdkHttpResponse().statusText()}")
            }
        } catch (Ec2Exception e) {
            m_aasdk.Log.Error("AWSBase::deleteSnapshot failed to deleted snapshot for " + m_machineInfo.getName() + ", snapshot:" + snapshot.snapshotId() + ". Exception: " + e.awsErrorDetails())
        }
        return false
    }

    public boolean revertSnapshotForInstance(String snapshotName) {

        boolean success = false
        try {
            ArrayList<Snapshot> snapshots = getSnapshotsForInstance(snapshotName)
            if(snapshots == null || snapshots.size() == 0){
                throw new Exception("AWSBase::revertSnapshot no snapshots found for machine ${m_machineInfo.name} with name \"${snapshotName}\"")
            }

            if(!stopInstance(true)){
                return false
            }

            //create new volume from snapshot
            ArrayList<Volume> replacementVolumes = new ArrayList<Volume>()
            snapshots.each { snapshot ->
                Volume newVolume = createVolumeFromSnapshot(snapshot)
                if(newVolume == null){
                    throw new Exception("AWSBase::revertSnapshot failed to createVolumeFromSnapshot. See logs for details.")
                }
                replacementVolumes.add(newVolume)
            }

            //detatch current volume from ec2
            ArrayList<Volume> machineVolumes = getVolumesForInstance(true)
            machineVolumes.each { volume ->
                if(!detachVolume(volume.volumeId())){
                    throw new Exception("AWSBase::revertSnapshot failed to detachVolume. See logs for details.")
                }
            }

            //attach new volume to ec2
            replacementVolumes.each { volume ->
                String attachmentName = volume.tags().find { it.key() == "PreferredAttachmentName" }?.value()
                if(StringUtils.isNullOrEmpty(attachmentName)){
                    throw new Exception("AWSBase::revertSnapshot cannot find tag \"PreferredAttachmentName\" on volume: ${volume.volumeId()}")
                }

                if(!attachVolume(volume.volumeId(), attachmentName)){
                    throw new Exception("AWSBase::revertSnapshot failed to attachVolume. See logs for details.")
                }
            }

            //profit
            if(!startInstance(true)){
                throw new Exception("AWSBase::revertSnapshot failed to startInstance after reverting to snapshot. See logs for details.")
            }
            success = true
        } catch (Exception ex) {
            m_aasdk.Log.Error(ex.message)
        } finally {
            // delete all volumes that are not currently attached
            ArrayList<Volume> replacementVolumes = getVolumesForInstance(false)
            replacementVolumes.each { volume ->
                if(volume.attachments().isEmpty()){
                    deleteVolume(volume.volumeId())
                }
            }
        }
        return success
    }

    public Volume createVolumeFromSnapshot(Snapshot snapshot) {
        try {
            Instance instance = lookupInstance(m_machineInfo.getName(),m_aasdk.Config.getJobGuid())

            String snapshotName = snapshot.tags().find { it.key() == "PDS_Name" }?.value()
            String attachmentName = snapshot.tags().find { it.key() == "AttachmentName" }?.value()

            ArrayList<Tag> volumeTags = new ArrayList<Tag>()
            volumeTags.add(Tag.builder().key("Name").value("${m_machineInfo.getName()}-${snapshotName}").build())
            volumeTags.add(Tag.builder().key("PDS_Machine").value(m_machineInfo.getName()).build())
            volumeTags.add(Tag.builder().key("SnapshotName").value(snapshotName).build())
            volumeTags.add(Tag.builder().key("InstanceId").value(instanceId).build())
            volumeTags.add(Tag.builder().key("PreferredAttachmentName").value(attachmentName).build())
            volumeTags.addAll(getCommonTags())

            TagSpecification tagSpec = TagSpecification.builder().tags(volumeTags).resourceType(ResourceType.VOLUME).build()

            CreateVolumeRequest request = CreateVolumeRequest.builder()
                    .snapshotId(snapshot.snapshotId())
                    .tagSpecifications(tagSpec)
                    .availabilityZone(instance.placement().availabilityZone())
                    .build()

            CreateVolumeResponse response = ec2.createVolume(request)

            Ec2Waiter waiter = ec2.waiter()

            DescribeVolumesRequest desribeRequest = DescribeVolumesRequest.builder()
                    .volumeIds(response.volumeId())
                    .build()

            waiter.waitUntilVolumeAvailable(desribeRequest, waiterConfig)
            m_aasdk.Log.Trace("AWSBase::createVolumeFromSnapshot successfully created new volume from snapshot for " + m_machineInfo.getName() + ", volumeId:" + response.volumeId())

            DescribeVolumesResponse finalResponse = ec2.describeVolumes(desribeRequest)
            if(!finalResponse.volumes().isEmpty()){
                return finalResponse.volumes().get(0)
            } else {
                m_aasdk.Log.Error("AWSBase::createVolumeFromSnapshot Unable to find volume we just created? What the hell?")
            }
        } catch (Ec2Exception e) {
            m_aasdk.Log.Error("AWSBase::createVolumeFromSnapshot Exception: " + e.awsErrorDetails())
        }
        return null
    }

    public boolean attachVolume(String volumeId, String deviceName) {
        if(instanceId == null){
            if(!getInstanceId()){
                m_aasdk.Log.Error("AWSBase::attachVolume cannot find InstanceId for " + m_machineInfo.getName())
                return false
            }
        }
        try {
            m_aasdk.Log.Trace("AWSBase::attachVolume attaching volume for " + m_machineInfo.getName() + ", volumeId:" + volumeId)
            AttachVolumeRequest request = AttachVolumeRequest.builder()
                    .volumeId(volumeId)
                    .instanceId(instanceId)
                    .device(deviceName)
                    .build()

            AttachVolumeResponse response = ec2.attachVolume(request)
            if(response.sdkHttpResponse().isSuccessful()){
                m_aasdk.Log.Trace("AWSBase::attachVolume succsessfully attached volume ${volumeId} to " + m_machineInfo.getName())
                return true
            } else {
                m_aasdk.Log.Error("AWSBase::attachVolume failed to attach volume ${volumeId} to " + m_machineInfo.getName() + "| STATUS: ${response.sdkHttpResponse().statusCode()} TEXT:${response.sdkHttpResponse().statusText()}")
            }
        } catch (Ec2Exception e) {
            m_aasdk.Log.Error("AWSBase::attachVolume failed to attach volume for " + m_machineInfo.getName() + ", volumeId:" + volumeId + ". Exception: " + e.awsErrorDetails())
        }
        return false
    }

    public boolean detachVolume(String volumeId) {
        if(instanceId == null){
            if(!getInstanceId()){
                m_aasdk.Log.Error("AWSBase::detachVolume cannot find InstanceId for " + m_machineInfo.getName())
                return false
            }
        }
        try {
            m_aasdk.Log.Trace("AWSBase::detachVolume detaching volume for " + m_machineInfo.getName() + ", volumeId:" + volumeId)
            DetachVolumeRequest request = DetachVolumeRequest.builder()
                    .volumeId(volumeId)
                    .instanceId(instanceId)
                    .build()

            DetachVolumeResponse response = ec2.detachVolume(request)
            if(response.sdkHttpResponse().isSuccessful()){
                m_aasdk.Log.Info("AWSBase::detachVolume succsessfully detached volume ${volumeId} for " + m_machineInfo.getName())
                Ec2Waiter waiter = ec2.waiter()

                DescribeVolumesRequest waitRequest = DescribeVolumesRequest.builder().volumeIds(volumeId).build()

                waiter.waitUntilVolumeAvailable(waitRequest, waiterConfig)
                m_aasdk.Log.Info("AWSBase::detachVolume Volume ${volumeId} is now available")
                return true
            } else {
                m_aasdk.Log.Error("AWSBase::detachVolume failed to detach volume for " + m_machineInfo.getName() + "| STATUS: ${response.sdkHttpResponse().statusCode()} TEXT:${response.sdkHttpResponse().statusText()}")
            }

        } catch (Ec2Exception e) {
            m_aasdk.Log.Error("AWSBase::deleteSnapshot failed to to detach volume for " + m_machineInfo.getName() + ", volumeId:" + volumeId + ". Exception: " + e.awsErrorDetails())
        }
        return false
    }

    public boolean deleteVolume(String volumeId) {
        try {
            m_aasdk.Log.Info("AWSBase::deleteVolume deleting volume for " + m_machineInfo.getName() + ", volumeId:" + volumeId)
            DeleteVolumeRequest request = DeleteVolumeRequest.builder()
                    .volumeId(volumeId)
                    .build()

            DeleteVolumeResponse response = ec2.deleteVolume(request)
            if(response.sdkHttpResponse().isSuccessful()) {
                Ec2Waiter waiter = ec2.waiter()
                DescribeVolumesRequest desribeRequest = DescribeVolumesRequest.builder()
                        .volumeIds(volumeId)
                        .build()

                waiter.waitUntilVolumeDeleted(desribeRequest, waiterConfig)
                m_aasdk.Log.Info("AWSBase::deleteVolume successfully deleted volume for " + m_machineInfo.getName() + ", volume:" + volumeId)
                return true
            } else {
                m_aasdk.Log.Info("AWSBase::deleteVolume failed to deleted volume for " + m_machineInfo.getName() + ", volume:" + volumeId + "| STATUS: ${response.sdkHttpResponse().statusCode()} TEXT:${response.sdkHttpResponse().statusText()}")
            }
        } catch (Ec2Exception e) {
            m_aasdk.Log.Error("AWSBase::deleteVolume failed to deleted volume for " + m_machineInfo.getName() + ", volume:" + volumeId + ". Exception: " + e.awsErrorDetails())
        }
        return false
    }
}
