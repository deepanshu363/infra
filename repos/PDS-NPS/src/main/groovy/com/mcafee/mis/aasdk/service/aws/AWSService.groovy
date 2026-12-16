package com.mcafee.mis.aasdk.service.aws


import com.amazonaws.ClientConfiguration
import com.amazonaws.auth.AWSCredentials
import com.amazonaws.auth.AWSCredentialsProvider
import com.amazonaws.auth.BasicAWSCredentials
import com.amazonaws.services.ec2.AmazonEC2
import com.amazonaws.services.ec2.AmazonEC2Client
import com.amazonaws.services.ec2.model.*
import com.mcafee.mis.aasdk.common.Core

class AWSService {

    final private AWSGCredentialProvider awsgCredentialProvider
    final private ClientConfiguration clientConfig
    private AWSServiceConfig config

    private Core m_aasdk

    /**
     * @param aasdk
     * @param config - Be sure to fill in the required fields, as service relies on U
     */
    AWSService(Core aasdk, AWSServiceConfig config){

        this.m_aasdk = aasdk
        // Though I have only region left here to be taken in, I think it is good to hold on to this object as in future we might have more configs :?
        this.config = config
        // set credential host
        awsgCredentialProvider = new AWSGCredentialProvider(config.getAwsAccessKey(), config.getAwsSecretKey())

        // Set config
        clientConfig = new ClientConfiguration()
        clientConfig.setProxyHost(config.getProxyHost() != null ? config.getProxyHost() : aasdk.Config.getInternalProxy())
        clientConfig.setProxyPort(config.getProxyPort() > 0 ? config.getProxyPort() : aasdk.Config.getInternalProxyPort())
        m_aasdk.Log.Debug("AWSService -> constructed...")
    }

    /**This method will overwrite instances if there are multiple of them in different state, Like running, terminated etc. This isn't a regular case, but caller should be aware of this
     *
     * @param instances
     * @return [instanceName(or instanceId) and state. Note that if there are duplicate instances, one will have instanceId suffixed
     */
    static Map<String, String> getInstanceNameStateMapping(List<Instance> instances) {
        Map<String, String> output = new HashMap<>()
        // base case
        if(instances == null || instances.isEmpty())
            return output

        for(Instance instance : instances) {
            String instanceName = getInstanceName(instance, instance.getInstanceId())
            if(output.containsKey(instanceName))
                instanceName += "_" +instance.getInstanceId()
            output.put(instanceName, instance.getState().getName())
        }

        return output
    }

    static String getInstanceName(Instance instance, String defaultVal){
        List<Tag> tags = instance.getTags()
        String name = defaultVal
        if(tags != null && !tags.isEmpty())
        {
            for(Tag tag : tags){
                if("Name".equalsIgnoreCase(tag.getKey())){
                    name = tag.getValue()
                    break
                }
            }
        }
         return name
    }
/**
     * Overloaded method to reduce learning curve for the main API
     * @param instanceKeyPrefix -- Valid CDA Pod prefix 'aa1C2' 'aaQQQ' etc
     * @return
     */
    List<Instance> getEC2InstancesForPod(String instanceKeyPrefix){
        return getEC2InstancesForPod(instanceKeyPrefix, null, false)
    }
    /*
        Note that this method will throw an exception if the instances isn't in 'Running' state
        Ex: com.amazonaws.services.ec2.model.AmazonEC2Exception: Instance i-<ID> not in a monitorable state. (Service: AmazonEC2; Status Code: 400; Error
     */
    UnmonitorInstancesResult disableCloudWatchDetailedMonitoring(String instanceKeyPrefix){
        m_aasdk.Log.Debug("disableCloudWatchDetailedMonitoring -> instanceKeyPrefix=${instanceKeyPrefix}")
        List<Instance> instances = getEC2InstancesForPod(instanceKeyPrefix, "running", true)
        if(!instances.isEmpty()){
            List<String> instanceIds = instances.collect {it.getInstanceId()}
            return disableCloudWatchDetailedMonitoring(instanceIds)
        }
        throw new RuntimeException("No ec2 instances found for instanceKeyPrefix:${instanceKeyPrefix}")
    }
    UnmonitorInstancesResult disableCloudWatchDetailedMonitoring(List<String> ec2Instances){
        m_aasdk.Log.Debug("disableCloudWatchDetailedMonitoring -> ec2Instances=${ec2Instances}")

        AmazonEC2 ec2 = AmazonEC2Client.builder().withCredentials(awsgCredentialProvider).withClientConfiguration(clientConfig).withRegion(config.getAwsRegion()).build()

        m_aasdk.Log.Debug("AWSService -> Created EC2 client...")
        UnmonitorInstancesRequest request = new UnmonitorInstancesRequest(ec2Instances)
        UnmonitorInstancesResult result =  ec2.unmonitorInstances(request)
        m_aasdk.Log.Info("AWSService -> UnmonitorInstancesResult: ${result}")

        return result
    }

    /*
        Note that this method will throw an exception if the instances isn't in 'Running' state
        Ex: com.amazonaws.services.ec2.model.AmazonEC2Exception: Instance i-<ID> not in a monitorable state. (Service: AmazonEC2; Status Code: 400; Error
     */
    MonitorInstancesResult enableCloudWatchDetailedMonitoring(String instanceKeyPrefix){
        m_aasdk.Log.Debug("enableCloudWatchDetailedMonitoring -> instanceKeyPrefix=${instanceKeyPrefix}")
        List<Instance> instances = getEC2InstancesForPod(instanceKeyPrefix, "running", true)
        if(!instances.isEmpty()){
            List<String> instanceIds = instances.collect {it.getInstanceId()}
            return enableCloudWatchDetailedMonitoring(instanceIds)
        }
        throw new RuntimeException("No ec2 instances found for instanceKeyPrefix:${instanceKeyPrefix}")
    }

    MonitorInstancesResult enableCloudWatchDetailedMonitoring(List<String> ec2Instances){
        m_aasdk.Log.Debug("enableCloudWatchDetailedMonitoring -> ec2Instances=${ec2Instances}")

        AmazonEC2 ec2 = AmazonEC2Client.builder().withCredentials(awsgCredentialProvider).withClientConfiguration(clientConfig).withRegion(config.getAwsRegion()).build()

        m_aasdk.Log.Debug("AWSService -> Created EC2 client...")
        MonitorInstancesRequest request = new MonitorInstancesRequest(ec2Instances)
        MonitorInstancesResult result =  ec2.monitorInstances(request)
        m_aasdk.Log.Info("AWSService -> MonitorInstancesResult: ${result}")

        return result
    }
    /**
     * @param instanceKeyPrefix -- Valid CDA Pod prefix 'aa1C2' 'aaQQQ' etc
     * @param state pending | running | shutting-down | terminated | stopping | stopped.
     * @param stateIn true = filter for instances with given state | false = filter for instances not in given state
     * @return - List of EC2 instances, allowing caller to chose actions (log, invoke other API with their ID etc)
     * The method doesn't handle any exception as all AWS exceptions are RunTimeException type. This should allow clients to handle Exception based on category
     */
    List<Instance> getEC2InstancesForPod(String instanceKeyPrefix, String state, boolean stateIn) {
        m_aasdk.Log.Debug("getEC2InstancesForPod -> instanceKeyPrefix=${instanceKeyPrefix} state=${state} stateIn=${stateIn}")

        instanceKeyPrefix = instanceKeyPrefix != null ? instanceKeyPrefix.toLowerCase() : "" // as the instance keyName are lower case.

        AmazonEC2 ec2 = AmazonEC2Client.builder().withCredentials(awsgCredentialProvider).withClientConfiguration(clientConfig).withRegion(config.getAwsRegion()).build()

        m_aasdk.Log.Debug("AWSService -> Created EC2 client...")
        DescribeInstancesRequest request = new DescribeInstancesRequest()

        // AWS doesn't have CONTAINS/STARTS_WITH filters
        //Filter filter = new Filter().withName("").withValues("")
        //request.getFilters().add(filter)

        DescribeInstancesResult response =  ec2.describeInstances(request)
        //throwErrorIfUnsuccessful(response)

        m_aasdk.Log.Debug("DescribeInstancesResult responseStatus:${response.getSdkResponseMetadata()}")

        m_aasdk.Log.Debug("DescribeInstancesResult ReservationsCount:${response.getReservations().size()}")
        boolean done = false
        List<Instance> instances = new ArrayList<>()

        instanceKeyPrefix = instanceKeyPrefix.toLowerCase()
        m_aasdk.Log.Debug("DescribeInstancesResult -> Lets loop thru reservations...")
        while(!done){
            for(Reservation reservation : response.getReservations()){
                for(Instance instance : reservation.getInstances()){
                    String instanceName = getInstanceName(instance, instance.getKeyName() == null? "" : instance.getKeyName()).toLowerCase()
                    //if instanceKeyPrefix matches and state matches
                    if(!instanceName.startsWith(instanceKeyPrefix))
                        continue

                    if(null == state || !(instance.getState().getName().equalsIgnoreCase(state) ^ stateIn)) {
                        instances.add(instance)
                        m_aasdk.Log.Debug("DescribeInstancesResult -> Added instance to output list...")
                        m_aasdk.Log.Debug("Instance id = ${instance.getInstanceId()}" + " | Name = ${instanceName}" + " | State ${instance.getState().getName()}")
                    }
                }
            }

            // Paginated response from AWS
            request.setNextToken(response.getNextToken())
            if(response.getNextToken() == null)
                done = true
        }
        m_aasdk.Log.Debug("DescribeInstancesResult returning ${instances.size()} instances")
        return instances
    }
}

class AWSGCredentialProvider implements AWSCredentialsProvider {

    final private BasicAWSCredentials awsCreds

    AWSGCredentialProvider(String accessKey, String secret){
        awsCreds = new BasicAWSCredentials(accessKey,secret)
    }

    @Override
    AWSCredentials getCredentials() {
        return awsCreds
    }

    @Override
    void refresh() {

    }
}