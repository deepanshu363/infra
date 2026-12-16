package com.mcafee.mis.aasdk.os.provision.gcp

import com.google.api.client.http.HttpTransport
import com.google.api.gax.core.FixedCredentialsProvider
import com.google.api.gax.rpc.InternalException
import com.google.api.gax.rpc.InvalidArgumentException
import com.google.api.gax.rpc.NotFoundException
import com.google.api.gax.rpc.PermissionDeniedException
import com.google.api.gax.rpc.UnavailableException
import com.google.auth.http.HttpTransportFactory
import com.google.cloud.compute.v1.AggregatedListInstancesRequest
import com.google.cloud.compute.v1.DeleteDiskRequest
import com.google.cloud.compute.v1.GlobalSetLabelsRequest
import com.google.cloud.compute.v1.Image
import com.google.cloud.compute.v1.ImagesClient
import com.google.cloud.compute.v1.InstancesScopedList
import com.google.cloud.compute.v1.InstancesSetNameRequest
import com.google.cloud.compute.v1.ListDisksRequest
import com.google.cloud.compute.v1.ListImagesRequest
import com.google.cloud.compute.v1.MachineImage
import com.google.cloud.compute.v1.MachineImagesClient
import com.google.cloud.compute.v1.ListMachineImagesRequest
import com.google.cloud.compute.v1.InsertDiskRequest
import com.google.cloud.compute.v1.InstanceParams
import com.google.cloud.compute.v1.InstancesSettings
import com.google.cloud.compute.v1.SetLabelsSnapshotRequest
import com.google.cloud.compute.v1.Region
import com.google.cloud.compute.v1.RegionsClient
import com.google.cloud.compute.v1.SetNameInstanceRequest
import com.google.protobuf.Message
import com.google.protobuf.ProtocolStringList
import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.common.Constants

import com.google.auth.oauth2.GoogleCredentials
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonSlurper
import org.apache.commons.lang.StringUtils
import org.apache.http.impl.client.ProxyAuthenticationStrategy
import org.apache.http.impl.conn.DefaultProxyRoutePlanner
import com.google.api.gax.longrunning.OperationFuture
import com.google.cloud.compute.v1.AttachedDisk
import com.google.cloud.compute.v1.AttachedDisk.Type
import com.google.cloud.compute.v1.AttachedDiskInitializeParams
import com.google.cloud.compute.v1.AdvancedMachineFeatures
import com.google.cloud.compute.v1.ShieldedInstanceConfig
import com.google.cloud.compute.v1.InsertInstanceRequest
import com.google.cloud.compute.v1.Instance
import com.google.cloud.compute.v1.InstancesClient
import com.google.cloud.compute.v1.ResetInstanceRequest
import com.google.cloud.compute.v1.StartInstanceRequest
import com.google.cloud.compute.v1.StopInstanceRequest
import com.google.cloud.compute.v1.DeleteInstanceRequest
import com.google.cloud.compute.v1.ZoneOperationsClient
import com.google.cloud.compute.v1.GetInstanceRequest
import com.google.cloud.compute.v1.DeleteSnapshotRequest
import com.google.cloud.compute.v1.DisksClient
import com.google.cloud.compute.v1.Disk
import com.google.cloud.compute.v1.Snapshot
import com.google.cloud.compute.v1.SnapshotsClient
import com.google.cloud.compute.v1.InsertSnapshotRequest
import com.google.cloud.compute.v1.ListSnapshotsRequest
import com.google.cloud.compute.v1.ZoneSetLabelsRequest
import com.google.cloud.compute.v1.GetDiskRequest
import com.google.cloud.compute.v1.NetworkInterface
import com.google.cloud.compute.v1.Operation
import com.google.cloud.compute.v1.Scheduling
import com.google.cloud.compute.v1.SchedulingNodeAffinity
import com.google.cloud.compute.v1.ServiceAccount
import com.google.cloud.compute.v1.InstantSnapshot
import com.google.cloud.compute.v1.InsertInstantSnapshotRequest
import com.google.cloud.compute.v1.InstantSnapshotsClient
import com.google.cloud.compute.v1.DisplayDevice
import com.google.cloud.compute.v1.Metadata
import com.google.cloud.compute.v1.Items

import com.google.api.client.http.apache.v2.ApacheHttpTransport

import java.time.Instant
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.stream.Collectors
import java.util.logging.*

import org.apache.http.HttpHost
import org.apache.http.auth.AuthScope
import org.apache.http.auth.UsernamePasswordCredentials
import org.apache.http.client.CredentialsProvider
import org.apache.http.client.HttpClient
import org.apache.http.conn.routing.HttpRoutePlanner

class GCPBase {
    protected static Core m_aasdk = null
    protected MachineInfo m_machineInfo = null
    private debugLogs = false
    // Toggle this variable for use machine image and gcp images

    String gcpCloudPlatform = 'https://www.googleapis.com/auth/cloud-platform'
    String zone
    String region
    String projectId
    String subnet

    String instanceName
    private static InstancesClient instancesClient
    private static DisksClient disksClient
    private static SnapshotsClient snapshotsClient

    private static Map<String, String> diskTypeMap = null
    private static Map<String, String> MachineTypePriorityMap = null

    GCPBase(Core aasdk, MachineInfo machineInfo) {
        m_aasdk = aasdk
        m_machineInfo = machineInfo
        this.instanceName = m_machineInfo.getName().toLowerCase()
        this.projectId = m_aasdk.Config.getGcpProject()
        this.region = m_aasdk.Config.getGcpRegion()
        this.zone = m_aasdk.Config.getGcpZone()
        if(!StringUtils.isEmpty(m_machineInfo.gcpZone)) {
            zone = m_machineInfo.gcpZone
        }

        if (isSoleTenant()) {
            this.zone = m_aasdk.Config.getGcpSoleTenantZone()
        }
        if (!this.projectId?.trim() || !this.region?.trim() || !this.zone?.trim()) {
            throw new IllegalStateException("GCP config is null/empty for instance ${instanceName}. project=${this.projectId}, region=${this.region}, zone=${this.zone}")
        }
        if(m_machineInfo.networks.size() > 0) {
            this.subnet = m_aasdk.config.getGcpSubnetworkNameById(m_machineInfo.networks[0])
        }
        else
        {
            m_aasdk.Log.Warn("No networks found for machine: ${machineInfo.getName()}. Setting subnet to null...")
        }
        try {
            if(false == true) {
                Logger root = Logger.getLogger("");
                root.setLevel(Level.ALL);

                for(Handler h : root.getHandlers()) {
                    h.setLevel(Level.ALL);
                }

                // GCP / GAX
                Logger.getLogger("com.google").setLevel(Level.ALL);
                Logger.getLogger("com.google.api").setLevel(Level.ALL);
                Logger.getLogger("com.google.auth").setLevel(Level.ALL);
                Logger.getLogger("com.google.api.gax").setLevel(Level.ALL);

                // HTTP transport logs
                Logger.getLogger("sun.net.www.protocol.http.HttpURLConnection").setLevel(Level.ALL);
                Logger.getLogger("sun.net.www.protocol.https.HttpsURLConnection").setLevel(Level.ALL);

                // REST / JSON HTTP client logs
                Logger.getLogger("com.google.api.client").setLevel(Level.ALL);

                // gRPC logs (Compute GAPIC still uses some gRPC internals)
                Logger.getLogger("io.grpc").setLevel(Level.FINE);
            }
        }
        catch(Exception ex) {
            m_aasdk.Log.Info(ex.cause)
        }
    }

    boolean isSoleTenant(){
        def affinitiesList = m_machineInfo.getFinalnodeAffinities()
        def machineTags = m_machineInfo.getMachineTags() ?: []
        if (machineTags.contains("winDesktop")) {
            if(affinitiesList && !affinitiesList.isEmpty()) {
                return true
            }
        }

        return false
    }

    void setZone(String zone) {
        this.zone = zone
        m_machineInfo.gcpZone = zone
    }

    static InstancesClient getInstancesClient() {
        if(instancesClient == null) {
            GoogleCredentials creds = getCredentials()
            InstancesSettings settings = InstancesSettings.newBuilder()
                    .setCredentialsProvider(FixedCredentialsProvider.create(creds))
                    .build()
            instancesClient = InstancesClient.create(settings)
        }
        return instancesClient
    }

    static DisksClient getDisksClient() {
        if(disksClient == null) {
            disksClient = DisksClient.create()
        }
        return disksClient
    }

    static SnapshotsClient getSnapshotsClient() {
        if(snapshotsClient == null) {
            snapshotsClient = SnapshotsClient.create()
        }
        return snapshotsClient
    }

    private static String getInfraEportalHostIfCDAOnCDA() {
        if (m_aasdk.Config.getPodType() == Constants.POD_TYPE.CDA_ON_CDA) {
            return m_aasdk.Config.calculateJmsHostForInfrastructure()
        }
        return null
    }

    private static final Object diskTypeMapLock = new Object()
    private static Map<String, String> getDiskTypeMap() {
        if (diskTypeMap == null) {
            synchronized (diskTypeMapLock) {
                if (diskTypeMap == null) {
                    CDA cda = new CDA(m_aasdk)
                    Map<String, String> parsedMap = new JsonSlurper().parseText(cda.downloadCDADefault("GCP_DEFAULT_DISKTYPE_FOR_MACHINE_SERIES", false, getInfraEportalHostIfCDAOnCDA())) as Map<String, String>
                    diskTypeMap = Collections.unmodifiableMap(parsedMap)
                }
            }
        }

        return diskTypeMap
    }

    private static final Object machineTypeMapLock = new Object()
    private static Map<String, String> getMachineTypePriorityMap() {
        if (MachineTypePriorityMap == null) {
            synchronized (machineTypeMapLock) {
                if (MachineTypePriorityMap == null) {
                    CDA cda = new CDA(m_aasdk)
                    String machineTypeList = cda.downloadCDADefault("GCP_PRIORITIZED_MACHINE_SERIES", false, getInfraEportalHostIfCDAOnCDA())
                    MachineTypePriorityMap = new JsonSlurper().parseText(machineTypeList) as Map<String, String>
                }
            }
        }

        return MachineTypePriorityMap
    }

    /**
     * Sanitizes a string for GCP labels with specific mapping rules:
     * - "." -> "-"
     * - "@" -> "_at_"
     * - " " -> "_"
     * - General cleanup for lowercase and character limits
     */
    private static String sanitizeGcpLabel(String input) {
        if (!input) return ""

        String sanitized = input.toLowerCase()

        // 1. Specific character mappings
        sanitized = sanitized.replace(".", "-")
        sanitized = sanitized.replace("@", "_at_")
        sanitized = sanitized.replace(" ", "_")

        // 2. Remove any remaining invalid characters
        // (Only lowercase letters, numbers, hyphens, and underscores allowed)
        sanitized = sanitized.replaceAll(/[^a-z0-9_-]/, '')

        // 3. Ensure it starts with a letter
        if (!sanitized.isEmpty() && !sanitized.substring(0, 1).matches(/[a-z]/)) {
            sanitized = "l-" + sanitized
        }

        // 4. Truncate to 63 characters
        return sanitized.take(63)
    }

    /**
     * Get a list of common GCP labels for resource tagging/labeling.
     * @return Maps containing label key-value pairs.
     */
    private static Map<String, String> getCommonLabels() {
        // Initialize an empty map
        Map<String, String> labels = [:]
        labels.put("pds_user_costcenter", String.valueOf(m_aasdk.Config.getPortalUserCostCenter()))
        labels.put("pds_user_businessgroup", sanitizeGcpLabel(String.valueOf(m_aasdk.Config.getPortalUserBusinessGroup())))
        labels.put("pds_user_businessunit", sanitizeGcpLabel(String.valueOf(m_aasdk.Config.getPortalUserBusinessUnit())))
        labels.put("pds_user_email", sanitizeGcpLabel(String.valueOf(m_aasdk.Config.getPortalUserEmail())))

        if(m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            labels.put("pds_environment", sanitizeGcpLabel(m_aasdk.Config.getOrbitEnv()))
            labels.put("pds_mastervm", sanitizeGcpLabel(m_aasdk.Config.getOrbitMasterVm()))
            labels.put("pds_productname", sanitizeGcpLabel(m_aasdk.Config.getOrbitProductName()))
        } else {
            labels.put("pds_environment", sanitizeGcpLabel(m_aasdk.Config.getEnvironment().name()))
        }
        labels.put("pds_jobid", m_aasdk.Config.getJobGuid())
        labels.put("pds_service", "cda-nps")
        labels.put("pds_wwid", String.valueOf(m_aasdk.Config.getPortalUserWwid()))

        // default pds_name to na, should be overridden in the caller function
        labels.put("pds_name", "na")

        // TODO: add pds_productname
        // labels.put("pds_productname", m_aasdk.Config.getOrbitProductName())

        return labels
    }

    public static GoogleCredentials getCredentials() throws IOException {
        // 1. Robust check for GCE environment
        if (isRunningOnGCE()) {
            m_aasdk.Log.Info("GCE Environment detected. Using Metadata Server (No Proxy).");
            // Calling without arguments allows the SDK to automatically
            // find the Metadata Server at 169.254.169.254
            return GoogleCredentials.getApplicationDefault();
        }

        // 2. Fallback for Local Dev / Corp Network
        m_aasdk.Log.Info("Not on GCE: Applying corporate proxy settings.");
        HttpTransportFactory httpTransportFactory = getHttpTransportFactory("proxy.ess.gslb.entsec.com", 9090);
        return GoogleCredentials.getApplicationDefault(httpTransportFactory);
    }

    private static boolean isRunningOnGCE() {
        // Method A: Check for the specific GCE Metadata environment variable
        if (System.getenv("GCE_METADATA_HOST") != null) {
            return true;
        }

        // Method B: Quick DNS/Network check for the metadata server
        try {
            // We use a very short timeout to avoid hanging local dev startup
            URL url = new URL("http://metadata.google.internal");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(500);
            connection.setReadTimeout(500);
            connection.connect();
            return connection.getResponseCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }

    //Taken from documentation sample: https://docs.cloud.google.com/java/docs/configuring-a-proxy
    public static HttpTransportFactory getHttpTransportFactory(String proxyHost, int proxyPort) {
        HttpHost proxyHostDetails = new HttpHost(proxyHost, proxyPort);
        HttpRoutePlanner httpRoutePlanner = new DefaultProxyRoutePlanner(proxyHostDetails);

        HttpClient httpClient = ApacheHttpTransport.newDefaultHttpClientBuilder()
                .setRoutePlanner(httpRoutePlanner)
                .setProxyAuthenticationStrategy(ProxyAuthenticationStrategy.INSTANCE)
                .build();


        final HttpTransport httpTransport = new ApacheHttpTransport(httpClient);
        return new HttpTransportFactory() {
            @Override
            public HttpTransport create() {
                return httpTransport;
            }
        };
    }

    /**
     * Returns the fully qualified GCP source path.
     */
    String getGcpSourceImagePath() {
        // Custom Image (Built from VM metadata)
        // Note: Using 'global/images/'
        boolean isOrbit = m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE
        String masterVm = m_machineInfo.masterVM.toLowerCase()
        String imageName = isOrbit ? masterVm :
                ["cda", masterVm, m_machineInfo.getOsEdition().shortName, m_machineInfo.getOsLanguage().lang.toLowerCase()]
                        .findAll { it }.join("-")
        String imageProjectId = getImageProjectId()
        List<Image> images =  findImagesByName(imageProjectId, imageName)
        if(images != null && images.size() > 0) {
            if(m_aasdk.Config.getUserParamItem("IMAGE_OVERRIDE_LABEL")) {
                // if this user parameter is found, try to get an image from the list of images that has this label. And return the latest one made.
                String imageOverrideLabel = m_aasdk.Config.getUserParamItem("IMAGE_OVERRIDE_LABEL").toString()
                images = GCPHelper.filterImagesByLabelKey(images, imageOverrideLabel)
                if(images.size() <= 0) {
                    throw new Exception("getGcpSourceImagePath: could not find a base image with the name \"${imageName}\" and with the IMAGE_OVERRIDE_LABEL: ${imageOverrideLabel}")
                }
            } else {
                // PRODUCTION images carry 'prod-ready=true'; all other environments use 'stage-ready=true
                String envLabel = m_aasdk.Config.getEnvironment() == Constants.CDA_ENVIRONMENT.PRODUCTION ? "prod-ready" : "stage-ready"
                images = GCPHelper.filterImagesByLabelKeyValue(images, envLabel, "true")
                if(images.size() <= 0) {
                    throw new Exception("getGcpSourceImagePath: could not find a base image with the name \"${imageName}\" and with the label for the environment: ${envLabel}")
                }
            }
            images.sort(Comparator.comparing{a -> a.getCreationTimestamp()})
            return images.last().getSelfLink()
        }
        throw new Exception("getGcpSourceImagePath: could not find a base image with the name \"${imageName}\"")
        //return "projects/${projectId}/global/images/${imageName}"
    }

    public static List<Image> findImagesByName(String projectId, String namePart) throws IOException {
        List<Image> results = new ArrayList<>()

        ImagesClient imagesClient = ImagesClient.create()
        ListImagesRequest request = ListImagesRequest.newBuilder()
                .setProject(projectId)
                .setFilter("name eq .*" + namePart + ".*")
                //.setOrderBy("creationTimestamp") //Setting a filter and an Order By at the same time is not supported :(
                .build()

        for (Image image : imagesClient.list(request).iterateAll()) {
            if (image.getName() != null) {
                results.add(image)
            }
        }

        return results
    }

    public static List<MachineImage> findMachineImagesByName(String projectId, String namePart) throws IOException {
        List<MachineImage> results = new ArrayList<>()

        MachineImagesClient machineImagesClient = MachineImagesClient.create()
        ListMachineImagesRequest request = ListMachineImagesRequest.newBuilder()
                .setProject(projectId)
                .setFilter("name eq .*" + namePart + ".*")
                .build()

        for (MachineImage machineImage : machineImagesClient.list(request).iterateAll()) {
            if (machineImage.getName() != null) {
                results.add(machineImage)
            }
        }

        return results
    }

    //Downloads the GCP image project ID
    private static String getImageProjectId() {
        CDA cda = new CDA(m_aasdk)
        String hostOverride = getInfraEportalHostIfCDAOnCDA()
        if (m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            return cda.downloadCDADefault("ORBIT_GCP_IMAGE_PROJECT_ID", false, hostOverride)
        }
        return cda.downloadCDADefault("CDA_GCP_IMAGE_PROJECT_ID", false, hostOverride)
    }

    public Instance lookupInstance(String vmName = null) throws Exception {
        Instance toRet = null
        if(StringUtils.isEmpty(vmName)) {
            vmName = instanceName
        }
        m_aasdk.Log.Info("--- Attempting to look up VM: ${vmName} in zone ${zone} ---")
        try {
            InstancesClient instancesClient = getInstancesClient()
            GetInstanceRequest request = GetInstanceRequest.newBuilder()
                    .setProject(projectId)
                    .setZone(zone)
                    .setInstance(vmName)
                    .build()

            Instance instance = instancesClient.get(request)

            if(instance != null) {
                m_aasdk.Log.Info("Instance found. Status: ${instance.getStatus()} | Machine Type: ${instance.getMachineType()}")

//                def networkInterfaces = instance.getNetworkInterfacesList()
//                if(!networkInterfaces.isEmpty()) {
//                    def accessConfigs = networkInterfaces.get(0).getAccessConfigsList()
//                    if(!accessConfigs.isEmpty()) {
//                        m_aasdk.Log.Info("External IP: ${accessConfigs.get(0).getNatIp()}")
//                    }
//                }
                toRet = instance
                return toRet
            } else {
                m_aasdk.Log.Info("Instance lookup failed: Instance object was null.")
                return toRet
            }
        }
        catch(NotFoundException e) {
            m_aasdk.Log.Info("Instance '${vmName}' not found in zone '${zone}'. Message: ${e.getMessage()}")
            return toRet
        }
        catch(PermissionDeniedException e) {
            m_aasdk.Log.Error("Failed to look up VM '${vmName}', Permission Denied: ${e.getMessage()}")
            throw new Exception("GCPBase failed to lookup VM '${vmName}', Permission Denied Error 403.")
        }
        catch(Exception e) {
            m_aasdk.Log.Info("Failed to look up VM '${vmName}': ${e.getMessage()}")
            return toRet
        }
    }

    public Instance lookupInstanceAllZones(String pdsName = null) throws Exception {
        if(StringUtils.isEmpty(pdsName)) {
            pdsName = instanceName
        }
        m_aasdk.Log.Info("--- Looking up VM with pds_name='${pdsName}' across all zones ---")

        try {
            InstancesClient instancesClient = getInstancesClient()

            String filter = "labels.pds_name=\"${pdsName}\""

            AggregatedListInstancesRequest request =
                    AggregatedListInstancesRequest.newBuilder()
                            .setProject(projectId)
                            .setFilter(filter)
                            .build()

            Instance foundInstance = null
            String foundZone = null

            instancesClient.aggregatedList(request).iterateAll().each { Map.Entry<String, InstancesScopedList> entry ->
                InstancesScopedList scopedList = entry.value

                scopedList.getInstancesList().each { Instance instance ->
                    foundInstance = instance

                    String scope = entry.key
                    if (scope?.startsWith("zones/")) {
                        foundZone = scope.substring("zones/".length())
                    }

                    return
                }

                if (foundInstance != null) {
                    return
                }
            }

            if (foundInstance != null) {
                if (foundZone != null) {
                    setZone(foundZone)
                }

                instanceName = foundInstance.getName()

                m_aasdk.Log.Info("Found instance '${instanceName}' in zone '${foundZone}' with pds_name='${pdsName}'")
            }
            else {
                m_aasdk.Log.Info("No instance found with pds_name='${pdsName}'")
            }

            return foundInstance
        }
        catch (Exception e) {
            m_aasdk.Log.Error("lookupInstance() failed: ${e.message}")
            throw e
        }
    }

    public boolean createInstance() {
        // For ORBIT PODs: if template not found in regular Images, fall back to Machine Images
        if (m_aasdk.Config.getPodType() == Constants.POD_TYPE.ORBIT_NODE) {
            String masterVm = m_machineInfo.masterVM.toLowerCase()
            String orbitImageProjectId = getImageProjectId()
            List<Image> regularImages = findImagesByName(orbitImageProjectId, masterVm)
            if (regularImages == null || regularImages.isEmpty()) {
                m_aasdk.Log.Info("ORBIT POD: No regular Images found for '${masterVm}'. Checking Machine Images...")
                List<MachineImage> machineImages = findMachineImagesByName(orbitImageProjectId, masterVm)
                if (machineImages != null && !machineImages.isEmpty()) {
                    // TODO: Filter by 'prod-ready=true' / 'stage-ready=true' once machine images carry labels (same as regular Images)
                    machineImages.sort(Comparator.comparing { a -> a.getCreationTimestamp() })
                    MachineImage latestMachineImage = machineImages.last()
                    m_aasdk.Log.Info("ORBIT POD: Found Machine Image '${latestMachineImage.getName()}'. Provisioning from Machine Image.")
                    return createInstance(latestMachineImage, orbitImageProjectId)
                }
                m_aasdk.Log.Warn("ORBIT POD: No Machine Images found for '${masterVm}' either. Proceeding with standard image flow (may fail).")
            }
        }

        Closure configureSourceLogic = { Instance.Builder builder, String zoneToUse, String diskType, Map<String, String> labels ->
            builder.clearDisks()
            String sourcePath = getGcpSourceImagePath()

            //build boot disk
            long diskSizeGb = (m_machineInfo.diskSizeGB > 0) ? m_machineInfo.diskSizeGB : 50L
            AttachedDisk bootDisk = buildAttachedDisk(sourcePath, zoneToUse, diskType, diskSizeGb, labels, true)
            builder.addDisks(bootDisk)
        }

        return createInstanceInternal("disk from image" , configureSourceLogic)
    }

    public boolean createInstance(MachineImage machineImage, String orbitImageProjectID) {
        boolean res = createInstanceInternal("machine image ${machineImage.getName()}") { Instance.Builder builder, String zoneToUse, String diskType, Map<String, String> labels ->
            String machineImageSource = "projects/${orbitImageProjectID}/global/machineImages/${machineImage.getName()}"
            builder.clearDisks()
            builder.setSourceMachineImage(machineImageSource)
        }

        // Creating from a MachineImage does not give us an opportunity to label the disks until after provisioning
        Map<String, String> gcpLabels = getCommonLabels() as Map<String, String>
        gcpLabels.put("pds_name", instanceName.toLowerCase())
        Instance createdVm = getInstance()
        createdVm.getDisksList().each { AttachedDisk disk ->
            m_aasdk.Log.Info("GCPBase::createInstance updating disk labels for attached disk: DeviceName=${disk.getDeviceName()}")
            res = addLabelsToDisk(GCPHelper.getDiskNameFromAttachedDisk(disk), gcpLabels)
        }
        return res
    }

    public boolean createInstance(Snapshot bootDiskSnapshot, Snapshot automationDiskSnapshot = null) {
        Closure configureSourceLogic =  { Instance.Builder builder, String zoneToUse, String diskType, Map<String, String> labels ->
            builder.clearDisks()

            //build boot disk
            builder.addDisks(buildAttachedDisk(bootDiskSnapshot, zoneToUse, diskType, labels, true))
            if (Constants.ROLE_TYPE.CONTROLLER == m_machineInfo.getRole() && automationDiskSnapshot != null) {
                builder.addDisks(buildAttachedDisk(automationDiskSnapshot, zoneToUse, diskType, labels, false))
            }
        }

        return createInstanceInternal("disk from snapshot", configureSourceLogic)
    }

    ///Param configureSource: How do the disks for this machine need to be created?
    //We have three different sources for creating disks:
    // 1. Source Images
    // 2. Snapshots
    // 3. MachineImages
    //So pass in the logic for how that source is created/attached to the instance builder
    private boolean createInstanceInternal(String createDescription, Closure configureSource) {
        m_aasdk.Log.Info("Entering createInstanceInternal() - Mode: ${createDescription}")

        try {
            CDA cda = new CDA(m_aasdk)
            Map<String, String> gcpLabels = getCommonLabels() as Map<String, String>
            gcpLabels.put("pds_name", instanceName.toLowerCase())

            // Sole tenant: machine type comes from PBJ (machineInfo) directly — no CDADefault lookup.
            // GCE: machine series is driven by GCP_PRIORITIZED_MACHINE_SERIES priority order.
            String machineType
            List<String> machineTypesToTry
            String diskType
            m_aasdk.Log.Info("Brad Null Finder 0")
            machineType = resolveMachineType(m_machineInfo, null, zone)
            machineTypesToTry = [m_machineInfo.gcpMachineType]
            diskType = getDiskTypeForMachineType(machineType)

/// This code is well tested, and can be uncommented out IF we move back to dynamically picking machine type based on CPU and Memory combinations
//            if (isSoleTenant()) {
//                // Affinity value is "intel" ? n2, "amd" ? n2d. Default to n2d if not found.
//                String stSeries = "n2d"
//                affinityLoop:
//                for (Map affinityMap : m_machineInfo.getFinalnodeAffinities()) {
//                    for (String v : affinityMap.values()) {
//                        if (v?.toLowerCase() == "intel") { stSeries = "n2"; break affinityLoop }
//                        if (v?.toLowerCase() == "amd")   { stSeries = "n2d"; break affinityLoop }
//                    }
//                }
//                machineType = resolveMachineType(m_machineInfo, stSeries, zone)
//                machineTypesToTry = []
//                diskType = getDiskTypeForMachineType(machineType)
//            }
//            else {
//                m_aasdk.Log.Info("Brad Null Finder 1")
//                Map<String, String> cpuMap = getMachineTypePriorityMap()
//                m_aasdk.Log.Info("Brad Null Finder 2")
//                if(m_machineInfo.gcpCpuArchitecture?.toUpperCase() != "ANY") {
//                    m_aasdk.Log.Info("Brad Null Finder 3")
//                    Map<String, String> cpuMapFiltered = new LinkedHashMap<String, String>()
//                    cpuMap.each {
//                        if(it.value.toUpperCase() == m_machineInfo.gcpCpuArchitecture?.toUpperCase()) {
//                            cpuMapFiltered[it.key] = it.value
//                        }
//                    }
//                    m_aasdk.Log.Info("Brad Null Finder 4")
//                    cpuMap = cpuMapFiltered
//                }
//                m_aasdk.Log.Info("Brad Null Finder 5")
//                machineTypesToTry = cpuMap.keySet().toList()
//                m_aasdk.Log.Info("Brad Null Finder 6")
//                String perferedMachineType = machineTypesToTry.first()
//                m_aasdk.Log.Info("Brad Null Finder 7")
//                machineType = resolveMachineType(m_machineInfo, perferedMachineType, zone)
//                m_aasdk.Log.Info("Brad Null Finder 8")
//                diskType = getDiskTypeForMachineType(perferedMachineType)
//            }
            m_aasdk.Log.Info("Brad Null Finder 9")
            NetworkInterface networkInterface = buildNetworkInterface(m_machineInfo, region, subnet, null)
            m_aasdk.Log.Info("Brad Null Finder 10")
            Instance.Builder instanceBuilder = Instance.newBuilder()
                    .setName(instanceName)
                    .putAllLabels(gcpLabels)
                    .addNetworkInterfaces(networkInterface)
            m_aasdk.Log.Info("Brad Null Finder 11")
            // Enable Virtual Display for Eligible OS Versions
            def osType = m_machineInfo.getOs_type()
            if(osType in [Constants.OSTYPE.WINDOWS, Constants.OSTYPE.LINUX]) {
                m_aasdk.Log.Info("OS version is eligible for Virtual Display. Enabling displayDevice configuration.")
                configureVirtualDisplay(instanceBuilder, osType)
            } else {
                m_aasdk.Log.Info("OS version does not require Virtual Display. Skipping displayDevice configuration.")
            }

            // --- Bind service Account if machine is CTRL
            if (Constants.ROLE_TYPE.CONTROLLER == m_machineInfo.getRole()) {
                String gcpServiceAccount = cda.downloadCDADefault("svcacct-gcp", false, getInfraEportalHostIfCDAOnCDA())

                def serviceAccount = ServiceAccount.newBuilder()
                        .setEmail(gcpServiceAccount)
                        .addScopes(gcpCloudPlatform)
                        .build()

                instanceBuilder.addServiceAccounts(serviceAccount)
            }

            // --- RESOURCE MANAGER TAGS (HIERARCHICAL TAGS) ---
            m_aasdk.Log.Info("Applying Hierarchical Tag: pds_segmentation = standard");
            InstanceParams params = InstanceParams.newBuilder()
                    .putResourceManagerTags("tagKeys/281484344845531", "tagValues/281480726804098")
                    .build()
            instanceBuilder.setParams(params)

            if (!configureSoleTenant(instanceBuilder)) {
                m_aasdk.Log.Warn("Failed to set Sole Tenant settings for vm: ${m_machineInfo.getName()}")
            }

            configureSource.call(instanceBuilder, zone, diskType, gcpLabels)
            if (m_machineInfo.getOs_version().order >= Constants.OSVERSION.WIN11.order &&
                    m_machineInfo.getOs_type() == Constants.OSTYPE.WINDOWS) {
                instanceBuilder = applyAdvancedFeatures(instanceBuilder, m_machineInfo)
            }

            boolean res = sendCreateInstanceRequest(instanceBuilder, machineType, zone)
            if (!res && !isSoleTenant()) {
                res = retryCreateAcrossZones(instanceBuilder, machineTypesToTry, gcpLabels, configureSource)
            }

            if (res) {
                m_aasdk.Log.Info("Instance created successfully: ${instanceName}")
                //addLabelsToDisk(instanceName, gcpLabels) //TODO::Do we need to put this back?
            }

            return res
        }
        catch (PermissionDeniedException e) {
            m_aasdk.Log.Error("GCPBase::createInstance() PermissionDeniedException encountered for VM '${instanceName}', Permission Denied: ${e.getMessage()}")
            return false
        }
        catch (Exception e) {
            m_aasdk.Log.Error("GCPBase::createInstance() Failed to create VM '${instanceName}': ${e.getMessage()}. GCP Error Message: ${GCPHelper.getExceptionError(e)}")
            if(e.getMessage() == null) {
                m_aasdk.Log.Error("Exception type: ${e.getClass().getName()}")
                m_aasdk.Log.Error("Cause: ${e.getStackTrace()}")
            }
            return false
        }
    }

    private boolean configureSoleTenant(Instance.Builder instanceBuilder) {
        if(isSoleTenant()) {
            def affinitiesList = m_machineInfo.getFinalnodeAffinities()
            def machineTags = m_machineInfo.getMachineTags() ?: []

            // Check 1: Affinities must not be null/empty
            // Check 2: machineTags must contain "winDesktop"
            if (machineTags.contains("winDesktop")) {
                if(affinitiesList && !affinitiesList.isEmpty()) {
                    m_aasdk.Log.Info("Configuring Sole Tenant Node Affinities for winDesktop...")
                    Scheduling.Builder schedulingBuilder = Scheduling.newBuilder()

                    // Iterate through the list of affinity maps
                    affinitiesList.each {Map affinityMap ->
                        affinityMap.each {String key, String value ->
                            m_aasdk.Log.Info("Adding Node Affinity: ${key} = ${value}")

                            SchedulingNodeAffinity affinity = SchedulingNodeAffinity.newBuilder()
                                    .setKey(key)
                                    .setOperator("IN")
                                    .addValues(value)
                                    .build()

                            schedulingBuilder.addNodeAffinities(affinity)
                        }
                    }

                    instanceBuilder.setScheduling(schedulingBuilder.build())
                    return true
                }
                else {
                    m_aasdk.Log.Info("Skipping Sole Tenant configuration: Affinities null or tag 'winDesktop' missing.")
                    return false
                }
            }
        }
        else {
            m_aasdk.Log.Info("Machine is not winDesktop: Skipping Sole Tenant configuration:")
        }
        return true
    }

    private boolean retryCreateAcrossZones(Instance.Builder instanceBuilder, List<String> machineTypesToTry, Map<String, String> gcpLabels, Closure configureSource) {
        m_aasdk.Log.Warn("Instance ${instanceName} could not be created in the requested zone. Trying other options now...")
        RegionsClient regionsClient = RegionsClient.create()
        Region region = regionsClient.get(projectId, "us-central1")
        ProtocolStringList allZones = region.getZonesList()

        // For each machine series in priority order, sweep every zone twice (ABCF ABCF).
        for (String machineSeries : machineTypesToTry) {
            String candidateDiskType = getDiskTypeForMachineType(machineSeries)
            m_aasdk.Log.Info("Retrying with machine series: ${machineSeries} (disk type: ${candidateDiskType})")
            for (int pass = 0; pass < 2; pass++) {
                for (String zoneToTry : allZones) {
                    if (zoneToTry.contains("/")) {
                        zoneToTry = zoneToTry.substring(zoneToTry.lastIndexOf('/') + 1)
                    }
                    String machineTypeUrl = resolveMachineType(m_machineInfo, machineSeries, zoneToTry)
                    instanceBuilder.clearDisks()
                    configureSource.call(instanceBuilder, zone, candidateDiskType, gcpLabels)

                    m_aasdk.Log.Info("Pass ${pass + 1}: Attempting instance ${instanceName} with series ${machineSeries} in zone ${zoneToTry}")
                    boolean res = sendCreateInstanceRequest(instanceBuilder, machineTypeUrl, zoneToTry)
                    if (res) {
                        m_aasdk.Log.Info("Instance ${instanceName} created successfully with series ${machineSeries} in zone ${zoneToTry}")
                        setZone(zoneToTry)
                        return true
                    }
                }
            }
        }
        return false
    }

    public boolean sendCreateInstanceRequest(Instance.Builder requestedInstanceBuilder, String requestedMachineType, String requestedZone) {
        try {
            Instance requestedInstance = requestedInstanceBuilder
                    .setMachineType(requestedMachineType)
                    .setZone(requestedZone)
                    .build()

            InsertInstanceRequest request = InsertInstanceRequest.newBuilder()
                    .setProject(projectId)
                    .setZone(requestedZone)
                    .setInstanceResource(requestedInstance)
                    .build()

            m_aasdk.Log.Info("Requesting ${m_machineInfo.getName()} on zone: ${requestedZone}")

            OperationFuture<Operation, Operation> operation = instancesClient.insertAsync(request)
            int timeoutMinutes = 10
            if(isSoleTenant()) {
                timeoutMinutes = 20 //timeout set to 20 minutes because when sole tenant runs out of space, it takes this long to spin up new nodes for the machine to run on.
            }
            Operation response = operation.get(timeoutMinutes, TimeUnit.MINUTES)

            if(response.hasError()) {
                m_aasdk.Log.Info("Instance creation failed: ${response}")
                return false
            }
            return true
        }
        catch(PermissionDeniedException e) {
            m_aasdk.Log.Error("GCPBase::sendCreateInstanceRequest() PermissionDeniedException encountered for VM '${instanceName}', Permission Denied: ${e.getMessage()}")
            throw e
        }
        catch(Exception e) {
            // Only return false if we get the 503 error, otherwise throw and don't try again
            if(e.getCause() instanceof UnavailableException) {
                m_aasdk.Log.Error("GCPBase::sendCreateInstanceRequest() UnavailableException encountered for VM '${instanceName}', Message: ${e.getMessage()}")
                return false
            }
            else if(e.getCause() instanceof CancellationException) {
                m_aasdk.Log.Error("GCPBase::sendCreateInstanceRequest() CancellationException encountered for VM '${instanceName}', Message: ${e.getMessage()}")
                return false
            }
            else if(e.getCause() instanceof InternalException) {
                m_aasdk.Log.Error("GCPBase::sendCreateInstanceRequest() InternalException encountered for VM '${instanceName}', Message: ${e.getMessage()}")
                return false
            }

            m_aasdk.Log.Error("GCPBase::sendCreateInstanceRequest() Failed to create VM '${instanceName}': ${e.getMessage()}. GCP Error Message: ${GCPHelper.getExceptionError(e)}")
            throw e
        }
    }

    public boolean migrateInstance() {
        boolean res = false
        try {
            m_aasdk.Log.Info("GCPBase::migrateInstance() Starting a migration for '${instanceName}'. ")

            //make a snapshot of the disk
            String snapshotName = "migration-${System.currentTimeMillis()}"
            res = createSnapshotForInstance(snapshotName, false)
            if(!res) {
                m_aasdk.Log.Error("GCPBase::migrateInstance() Failed to create snapshots to restore from for '${instanceName}'. Snapshot name is ${snapshotName}")
                return false
            }

            res = revertSnapshotForInstanceEx(snapshotName)
            if(!res) {
                m_aasdk.Log.Error("GCPBase::migrateInstance() Failed to revert to snapshot for '${instanceName}'. Snapshot name is ${snapshotName}")
                return false
            }

            res = deleteSnapshotForInstance(snapshotName)
            if(!res) {
                m_aasdk.Log.Error("GCPBase::migrateInstance() Failed to delete the restore snapshots for '${instanceName}'. Snapshot name is ${snapshotName}")
                return false
            }
        } catch(Exception e) {
            // Handle other API or client errors
            m_aasdk.Log.Error("GCPBase::migrateInstance() failure trying to migrate '${instanceName}': ${e.getMessage()}. GCP Error Message: ${GCPHelper.getExceptionError(e)}")
            return false
        }
        m_aasdk.Log.Info("GCPBase::migrateInstance() Succsessfully migrated '${instanceName}'. Current Zone: ${zone}.")
        return res
    }

    public static String getMachineTypeOfInstance(Instance instance) {
        if (instance == null || !instance.hasMachineType()) {
            return null
        }

        String machineType = instance.getMachineType()

        if (machineType.contains("/")) {
            return machineType.tokenize('/').last()
        }

        return machineType
    }

    public static String getDiskTypeForMachineType(String machineType) {
        Map<String, String> diskMap = getDiskTypeMap()
        return diskMap[machineType] ?: "pd-ssd"
    }

    public boolean addLabelsToDisk(String diskName, Map<String, String> labelsToAdd) {
        DisksClient disksClient = getDisksClient();

        try {
            Disk disk = disksClient.get(projectId, zone, diskName)
            String fingerprint = disk.getLabelFingerprint()

            ZoneSetLabelsRequest labelsRequest = ZoneSetLabelsRequest.newBuilder()
                    .setLabelFingerprint(fingerprint)
                    .putAllLabels(labelsToAdd)
                    .build()

            m_aasdk.Log.Info("Setting labels on disk ${diskName}: ${labelsToAdd}")
            OperationFuture<Operation, Operation> operation = disksClient.setLabelsAsync(
                    projectId,
                    zone,
                    diskName,
                    labelsRequest
            )
            Operation response = operation.get(1, TimeUnit.MINUTES)

            if (response.hasError()) {
                m_aasdk.Log.Error("Failed to set disk labels: " + response.getError())
                return false
            }

            m_aasdk.Log.Info("Labels applied successfully to ${diskName}")
            return true

        } catch(PermissionDeniedException e) {
            m_aasdk.Log.Error("GCPBase::createInstance() PermissionDeniedException encountered for VM '${instanceName}', Permission Denied: ${e.getMessage()}")
            return false
        }
        catch(Exception e) {
            // Handle other API or client errors
            m_aasdk.Log.Error("GCPBase::addLabelsToDisk() Error updating disk labels on '${instanceName}': ${e.getMessage()}. GCP Error Message: ${GCPHelper.getExceptionError(e)}")
            return false
        }
    }

    boolean manualRebootInstance() {
        try {
            stopVm()
            return startVm()
        }
        catch(Exception e) {
            m_aasdk.Log.Error("Failed to reboot VM '${instanceName}': ${e.getMessage()}")
            throw e
        }
    }

    boolean rebootInstance() {
        Machine theMach = new Machine(m_aasdk, m_machineInfo)
        int step1Retries = 1
        int step2Retries = 1
        int step3Retries = 1

        // Step 1: Reboot via NRA if reachable
        int attempt = 0
        while (attempt <= step1Retries) {
            if (theMach.getNra().isRunning(5, 2)) {
                m_aasdk.Log.Info("rebootInstance: NRA is reachable, attempting NRA reboot (attempt ${attempt + 1})")
                boolean nraRebooted = theMach.reboot()
                if (nraRebooted) {
                    boolean nraBack = theMach.waitForNra(60 * 5)
                    if (nraBack) {
                        m_aasdk.Log.Info("rebootInstance: NRA reboot succeeded, NRA is back up")
                        return true
                    }
                    m_aasdk.Log.Warn("rebootInstance: NRA reboot triggered but NRA did not come back (attempt ${attempt + 1})")
                } else {
                    m_aasdk.Log.Warn("rebootInstance: NRA reboot failed (attempt ${attempt + 1})")
                }
            } else {
                m_aasdk.Log.Warn("rebootInstance: NRA is not reachable, skipping NRA reboot")
                break
            }
            attempt++
        }

        // We aren't worried about losing resources on sole tenant nodes, so just do a manual reboot if NRA isn't reachable
        if(!isSoleTenant()) {
            // Step 2: GCP reset
            attempt = 0
            while (attempt <= step2Retries) {
                m_aasdk.Log.Info("rebootInstance: Attempting GCP reset (attempt ${attempt + 1})")
                boolean resetOk = resetInstance()
                if (resetOk) {
                    boolean nraBack = theMach.waitForNra(60 * 5)
                    if (nraBack) {
                        m_aasdk.Log.Info("rebootInstance: GCP reset succeeded, NRA is back up")
                        return true
                    }
                    m_aasdk.Log.Warn("rebootInstance: GCP reset done but NRA did not come back (attempt ${attempt + 1})")
                } else {
                    m_aasdk.Log.Warn("rebootInstance: GCP reset failed (attempt ${attempt + 1})")
                }
                attempt++
            }
        }

        // Step 3: Manual reboot (stop + start)
        attempt = 0
        boolean nraBack = false
        while (attempt <= step3Retries) {
            m_aasdk.Log.Info("rebootInstance: Attempting manual reboot (attempt ${attempt + 1})")
            boolean manualOk = manualRebootInstance()
            if (manualOk) {
                nraBack = theMach.waitForNra(60 * 5)
                if (nraBack) {
                    m_aasdk.Log.Info("rebootInstance: Manual reboot succeeded, NRA is back up")
                    return true
                }
                m_aasdk.Log.Warn("rebootInstance: Manual reboot done but NRA did not come back (attempt ${attempt + 1})")
            } else {
                m_aasdk.Log.Warn("rebootInstance: Manual reboot failed (attempt ${attempt + 1})")
            }
            attempt++
        }

        m_aasdk.Log.Error("rebootInstance: All reboot steps exhausted, NRA is still not reachable")
        return nraBack
    }

    //helper function
    boolean resetInstance() {
        try {
            InstancesClient instancesClient = getInstancesClient()

            OperationFuture<Operation, Operation> operation = instancesClient.resetAsync(projectId, zone, instanceName)
            m_aasdk.Log.Info("Reset triggered for instance: ${instanceName}")
            return waitForOperation(
                    operation,
                    "Reset Instance",
                    "VM Reset successfully.",
                    "Instance Reset failed"
            )
        }
        catch(TimeoutException e) {
            m_aasdk.Log.Warn("GCP reset timed out for '${instanceName}' — VM may be hung.")
            return false
        }
        catch(Exception e) {
            m_aasdk.Log.Info("Failed to reboot VM '${instanceName}': ${e.getMessage()}")
            throw e
        }
    }

    public boolean stopVm()
            throws IOException, InterruptedException, ExecutionException, TimeoutException {

        m_aasdk.Log.Info("--- Attempting to power OFF VM: ${instanceName} ---")

        if (lookupInstance() == null) {
            m_aasdk.Log.Info("Instance ${instanceName} not found. Skipping stopVm.")
            return true
        }
        try {
            InstancesClient instancesClient = getInstancesClient()
            // 1. Build the request object
            StopInstanceRequest request = StopInstanceRequest.newBuilder()
                    .setProject(projectId)
                    .setZone(zone)
                    .setInstance(instanceName)
                    .build()

            // 2. Execute the API call (returns a long-running operation)
            OperationFuture<Operation, Operation> operation = instancesClient.stopAsync(request)
            return waitForOperation(
                    operation,
                    "stopVm",
                    "VM stopped successfully.",
                    "Instance stop failed",
                    10
            )

        } catch(Exception e) {
            m_aasdk.Log.Info("Failed to power off VM '${instanceName}': ${e.getMessage()}")
            throw e
        }
    }

    public boolean startVm() throws IOException, InterruptedException, ExecutionException, TimeoutException {
        m_aasdk.Log.Info("--- Attempting to power ON VM: ${instanceName} ---")
        int retries = 20
        int retryCount = 0
        boolean disableRetries = Config.getUserParamItem("disable_retries")?.toBoolean() ?: false
        if (disableRetries) {
            m_aasdk.Log.Info("startVm::disable_retries user parameter set to true")
            retries = 1
        }
        boolean res = false
        Exception lastException = null
        while(!res && retryCount < retries) {
            try {
                try {
                    if (isInstanceRunning()) {
                        m_aasdk.Log.Info("VM '${instanceName}' is already powered ON (Status: RUNNING). Skipping power ON request.")
                        res = true
                        break
                    }
                } catch (Exception statusEx) {
                    m_aasdk.Log.Warn("Failed to check pre-status for VM '${instanceName}': ${statusEx.getMessage()}. Proceeding with power ON attempt.")
                }
                InstancesClient instancesClient = getInstancesClient()
                StartInstanceRequest request = StartInstanceRequest.newBuilder()
                        .setProject(projectId)
                        .setZone(zone)
                        .setInstance(instanceName)
                        .build()

                OperationFuture<Operation, Operation> operation = instancesClient.startAsync(request)
                res = waitForOperation(
                        operation,
                        "startVm",
                        "VM started successfully.",
                        "Instance start failed"
                )
                if(!res) {
                    Thread.sleep(10000)
                }
            } catch(Exception e) {
                if(e.getCause() instanceof UnavailableException) {
                    m_aasdk.Log.Error("GCPBase::startVm() UnavailableException encountered for VM '${instanceName}', Message: ${e.getMessage()}")
                    lastException = null
                } else {
                    m_aasdk.Log.Info("Failed to power on VM '${instanceName}': ${e.getMessage()}. GCP Error Message: ${GCPHelper.getExceptionError(e)}")
                    lastException = e
                }
            }
            retryCount++
        }

        if(lastException != null) {
            m_aasdk.Log.Error("Failed to power on VM '${instanceName}' after a bunch of retries and there is an exception: ${lastException.getMessage()}. GCP Error Message: ${GCPHelper.getExceptionError(lastException)}")
            throw lastException
        }

        if(!res && !isSoleTenant()) {
            //If machine was unable to power on, migrate to a new location with resources
            //m_aasdk.Log.Warn("startVm::unable to power on vm, migrating instance now")
            //res = migrateInstance()
        }
        return res
    }
    public boolean deleteVm(boolean deleteSnapshots = true) {
        boolean res = false

        if (deleteSnapshots) {
            List<Snapshot> instanceSnapshots = getSnapshotsForInstance()

            // Check if list is null or empty before attempting to iterate
            if (instanceSnapshots != null && !instanceSnapshots.isEmpty()) {
                m_aasdk.Log.Info("--- Attempting to DELETE ${instanceSnapshots.size()} snapshots for ${instanceName} ---")

                // Iterate through the list and call the string-based method for each
                instanceSnapshots.each { Snapshot snap ->
                    res = deleteSnapshotForInstance(snap)
                }
                if(!res) {
                    // exit fast to make error debugging easier
                    m_aasdk.Log.Error("Failed to delete for snapshots for instance ${instanceName}.")
                    return false
                }
            } else {
                m_aasdk.Log.Info("No snapshots found to delete for instance ${instanceName}.")
            }
        }

        res = deleteVm(instanceName)
        if(!res) {
            // exit without trying to delete orphaned disks if the vm deletion fails
            return false
        }

        // delete any left over disks that might exist from snapshot failures
        try {
            m_aasdk.Log.Info("Deleting any orphaned disks for instance ${instanceName}.")
            getDisksForInstance().each { Disk disk ->
                res = deleteDisk(disk)
            }

        }
        catch(Exception e) {
            m_aasdk.Log.Error("Failed to delete orphaned disks for VM ${instanceName} :${e.getMessage()}. GCP Error Message: ${GCPHelper.getExceptionError(e)}")
            throw e
        }
        return res
    }

    public boolean deleteVm(String vmName)
            throws IOException, InterruptedException, ExecutionException, TimeoutException {
        boolean res = false

        m_aasdk.Log.Info("--- Attempting to DELETE VM: ${vmName}  ---");
        try {
            Instance vmToDelete = lookupInstanceAllZones(vmName)
            if (vmToDelete != null) {
                String vmZone = vmToDelete.getZone()
                if (vmZone.contains("/")) {
                    vmZone = vmZone.substring(vmZone.lastIndexOf('/') + 1)
                }
                InstancesClient instancesClient = getInstancesClient()
                DeleteInstanceRequest request = DeleteInstanceRequest.newBuilder()
                        .setProject(projectId)
                        .setZone(vmZone)
                        .setInstance(vmName)
                        .build()

                instancesClient.deleteAsync(request).get()
                m_aasdk.Log.Info("--- VM ${vmName} deleted successfully. ---")
                res = true
            } else {
                m_aasdk.Log.Info("Instance ${vmName} not found. Skipping deletion.")
                res = true
            }
        }
        catch(Exception e) {
            m_aasdk.Log.Error("Failed to delete VM ${vmName} :${e.getMessage()}. GCP Error Message: ${GCPHelper.getExceptionError(e)}")
            throw e
        }
        return res
    }

    static String sanitizeSnapshotName(String snapshotName) {
        snapshotName = snapshotName.replace("-", "")
        snapshotName = snapshotName.replace("_", "")
        snapshotName = snapshotName.replace("@", "")
        return snapshotName.toLowerCase()
    }

    protected boolean doesSnapshotExist(String snapshotName) {
        SnapshotsClient snapshotsClient = getSnapshotsClient()
        //String filter = "name = ${snapshotFullName}"
        String filter = String.format("labels.cda_snapshot_name = \"%s\" AND labels.pds_name = \"%s\"", sanitizeSnapshotName(snapshotName), m_machineInfo.getName())
        ListSnapshotsRequest listRequest = ListSnapshotsRequest.newBuilder()
                .setProject(projectId)
                .setFilter(filter)
                .build()

        if (snapshotsClient.list(listRequest).iterateAll().iterator().hasNext()) {
            return true
        }
        return false
    }

    public List<Snapshot> getSnapshots(String snapshotName) {
        SnapshotsClient snapshotsClient = getSnapshotsClient()
        //String filter = "name = ${snapshotFullName}"
        String filter = String.format("labels.cda_snapshot_name = \"%s\" AND labels.pds_name = \"%s\"", sanitizeSnapshotName(snapshotName), m_machineInfo.getName())
        ListSnapshotsRequest listRequest = ListSnapshotsRequest.newBuilder()
                .setProject(projectId)
                .setFilter(filter)
                .build()

        return snapshotsClient.list(listRequest).iterateAll().toList()
    }

    /**
     * Creates snapshots for all disks attached to the GCP instance.
     */
    public boolean createSnapshotForInstance(String snapshotName, boolean powerOn = true)
            throws IOException, InterruptedException, ExecutionException, TimeoutException {

        snapshotName = sanitizeSnapshotName(snapshotName)
        m_aasdk.Log.Error("GCPBase::createSnapshot: Creating a snapshot for Machine: ${instanceName} with snapshot name:${snapshotName}")

        // Check if a snapshot with this name already exists (GCP names must be unique project-wide)
        if (doesSnapshotExist(snapshotName)) {
            throw new Exception("GCPBase::createSnapshotForInstance: A snapshot with the name \"${snapshotName}\" already exists in project ${projectId}.")
        }
        // Logic to determine snapshot type from User Params
        String snapshotType = m_aasdk.Config.getUserParamItem("SNAPSHOT_TYPE") ?: "STANDARD"
        boolean isInstant = false // snapshotType.toLowerCase() == "instant" // no more of this

        InstancesClient instancesClient = getInstancesClient()
        Instance instance = instancesClient.get(projectId, zone, instanceName)
        List<AttachedDisk> attachedDisks = instance.getDisksList()

        if (attachedDisks == null || attachedDisks.isEmpty()) {
            m_aasdk.Log.Error("GCPBase::createSnapshot: Cannot create snapshot for instance with no volumes. Machine: ${instanceName}")
            return false
        }

        if (isInstanceRunning()) {
            m_aasdk.Log.Info("Shutting down via NRA...")
            Machine theMach = new Machine(m_aasdk, m_machineInfo)
            theMach.shutdown()
            waitForShutdown(60*2)
        }

        boolean overallSuccess = true
        int diskCount = 1

        // Loop through each disk to create snapshots
        attachedDisks.each { attachedDisk ->
            try {
                // GCP snapshot names must be lowercase and unique.
                String diskName = attachedDisk.getSource().tokenize('/').last()
                String snapshotFullName = "${instanceName}-${snapshotName}-disk-${diskCount}"

                // Logic to truncate if it exceeds 63 characters (GCP limit)
                if (snapshotFullName.length() > 63) {
                    snapshotFullName = snapshotFullName.substring(0, 63)
                }

                m_aasdk.Log.Info("GCPBase::createSnapshot: Creating snapshot for ${instanceName}, disk: ${diskName}, as: ${snapshotFullName}")

                // Prepare Labels
                // Get Common GCP Labels
                Map<String, String> gcpLabels = getCommonLabels() as Map<String, String>
                gcpLabels.put("pds_name", instanceName.toLowerCase())
                gcpLabels.put("cda_snapshot_name", snapshotName)
                gcpLabels.put("cda_disk_name", diskName)

                if (isInstant) {
                    m_aasdk.Log.Info("GCPBase::createSnapshot: Creating INSTANT snapshot for ${instanceName}, disk: ${diskName}")

                    InstantSnapshot instantResource = InstantSnapshot.newBuilder()
                            .setName(snapshotFullName)
                            .setSourceDisk(attachedDisk.getSource())
                            .putAllLabels(gcpLabels)
                            .build()

                    InsertInstantSnapshotRequest instRequest = InsertInstantSnapshotRequest.newBuilder()
                            .setProject(projectId)
                            .setZone(zone) // Instant snapshots are zonal
                            .setInstantSnapshotResource(instantResource)
                            .build()
                    // Execute Async and wait for completion (Waiter logic)
                    InstantSnapshotsClient instantSnapshotsClient = InstantSnapshotsClient.create();
                    OperationFuture<Operation, Operation> operation = instantSnapshotsClient.insertAsync(instRequest)
                    operation.get(15, TimeUnit.MINUTES)
                }
                else {
                    m_aasdk.Log.Info("GCPBase::createSnapshot: Creating STANDARD snapshot for ${instanceName}, disk: ${diskName}")
                    Snapshot snapshotResource = Snapshot.newBuilder()
                            .setName(snapshotFullName)
                            .setSourceDisk(attachedDisk.getSource())
                            .putAllLabels(gcpLabels)
                            .addStorageLocations(region)
                            .build()

                    InsertSnapshotRequest request = InsertSnapshotRequest.newBuilder()
                            .setProject(projectId)
                            .setSnapshotResource(snapshotResource)
                            .build()

                    // Execute Async and wait for completion (Waiter logic)
                    OperationFuture<Operation, Operation> operation = snapshotsClient.insertAsync(request)
                    operation.get(15, TimeUnit.MINUTES)
                }

                m_aasdk.Log.Info("GCPBase::createSnapshot: Successfully created snapshot ${snapshotFullName}")
                diskCount++
            } catch (Exception e) {
                m_aasdk.Log.Error("GCPBase::createSnapshot: Exception during disk snapshot. ${e.message}, GCP Error Message: ${GCPHelper.getExceptionError(e)}")
                overallSuccess = false
            }
        }

        if(powerOn) {
            // Restart Instance
            m_aasdk.Log.Info("Starting instance ${instanceName} back up...")
            // Add a check for the instance state is actually ready for Power on
            int retryCount = 0
            boolean readyToStart = false
            while (retryCount < 5 && !readyToStart) {
                if (isInstanceStopped()) {
                    readyToStart = true
                } else {
                    m_aasdk.Log.Info("Instance is not running yet, waiting 5 seconds before checking again...")
                    Thread.sleep(5000) // Wait 5 seconds
                    retryCount++
                }
            }
            try {
                overallSuccess = startVm()
                if(overallSuccess) {
                    overallSuccess = waitForMachineConnectivity()
                } else {
                    m_aasdk.Log.Error("GCPBase::createSnapshot: Unable to start vm back up after taking a snapshot.")
                }
            } catch (Exception e) {
                m_aasdk.Log.Error("GCPBase::createSnapshot: Exception during startAsync. ${e.message}, GCP Error Message: ${GCPHelper.getExceptionError(e)}")
                overallSuccess = false
            }
        }

        return overallSuccess
    }

    public List<Snapshot> getSnapshotsForInstance() throws IOException {
        List<Snapshot> instanceSnapshots = []
        SnapshotsClient snapshotsClient = getSnapshotsClient()

        // 1. Prepare your labels Map
        Map<String, String> gcpLabels = getCommonLabels() as Map<String, String>
        gcpLabels.put("pds_name", instanceName.toLowerCase())

        // 2. Convert the Map into a filter string: labels.key1="val1" AND labels.key2="val2"
        String filter = gcpLabels.collect { key, value ->
            "labels.${key}=\"${value}\""
        }.join(" AND ")

        m_aasdk.Log.Info("Listing snapshots with filter: ${filter}")

        // 3. Build and execute the request
        ListSnapshotsRequest request = ListSnapshotsRequest.newBuilder()
                .setProject(projectId)
                .setFilter(filter)
                .build()

        SnapshotsClient.ListPagedResponse response = snapshotsClient.list(request)

        response.iterateAll().each { Snapshot snapshot ->
            instanceSnapshots.add(snapshot)
        }
        m_aasdk.Log.Info("Found ${instanceSnapshots.size()} snapshots for instance '${instanceName}'")
        return instanceSnapshots
    }

    public boolean deleteSnapshotForInstance(String snapshotName)
            throws IOException, InterruptedException, ExecutionException, TimeoutException {

        if (snapshotName == null) {
            m_aasdk.Log.Info("No snapshot provided for deletion.")
            return false
        }

        m_aasdk.Log.Info("--- Attempting to DELETE snapshot: ${snapshotName} ---")
        try {
            ArrayList<Snapshot> instanceSnapshots = getSnapshotsForInstance()
            instanceSnapshots = instanceSnapshots.stream()
                    .filter { snapshot ->
                        snapshot.getLabelsMap().get("cda_snapshot_name") == sanitizeSnapshotName(snapshotName) &&
                                snapshot.getLabelsMap().get("pds_name") == instanceName
                    }
                    .collect(Collectors.toList())

            instanceSnapshots.each {
                return deleteSnapshotForInstance(it)
            }
        } catch (Exception e) {
            m_aasdk.Log.Error("Exception occurred during snapshot deletion: ${e.getMessage()}")
            throw e
        }
    }

    boolean deleteSnapshotForInstance(Snapshot snapshotObject) {
        DeleteSnapshotRequest request = DeleteSnapshotRequest.newBuilder()
                .setProject(projectId)
                .setSnapshot(snapshotObject.name)
                .build()

        SnapshotsClient snapshotsClient = getSnapshotsClient()
        OperationFuture<Operation, Operation> operationFuture = snapshotsClient.deleteAsync(request)
        Operation response = operationFuture.get(5, TimeUnit.MINUTES)

        if (response.hasError()) {
            m_aasdk.Log.Error("Snapshot deletion failed for ${snapshotObject.name}: ${response.getError()}")
            return false
        }

        m_aasdk.Log.Info("Snapshot ${snapshotObject.name} deleted successfully.")
        return true
    }

    public boolean revertSnapshotForInstance(String snapshotName) {
        try {
            Machine theMach = new Machine(m_aasdk, m_machineInfo)
            snapshotName = sanitizeSnapshotName(snapshotName)

            //verify snapshot with that name exists
            if(!doesSnapshotExist(snapshotName)) {
                throw new Exception("No snapshot found with name: ${snapshotName}")
            }

            // Get Common GCP Labels
            Map<String, String> gcpLabels = getCommonLabels() as Map<String, String>
            gcpLabels.put("pds_name", instanceName.toLowerCase())

            InstancesClient instancesClient = getInstancesClient()
            Instance instance = instancesClient.get(projectId, zone, instanceName)
            DisksClient disksClient = getDisksClient()

            List<AttachedDisk> attachedDisks = instance.getDisksList()
            List<Snapshot> instanceSnapshots = getSnapshotsForInstance()
            HashMap<AttachedDisk, Snapshot> diskSnapshotHashMap = new HashMap<AttachedDisk, Snapshot>()
            HashMap<AttachedDisk, String> diskAndReplacementName = new HashMap<AttachedDisk, String>()
            attachedDisks.each {
                String diskName = it.source.tokenize('/').last()
                Snapshot snapshotForDisk = instanceSnapshots.stream()
                        .filter { snapshot ->
                            snapshot.getLabelsMap().get("cda_snapshot_name") == snapshotName &&
                            snapshot.getLabelsMap().get("cda_disk_name") == diskName
                        }
                        .findFirst()
                        .orElse(null)

                if(snapshotForDisk != null){
                    diskSnapshotHashMap[it] = snapshotForDisk

                } else {
                    throw new Exception("Could not find a snapshot labeled ${snapshotName} for disk: ${diskName}")
                }
            }
            if (isInstanceRunning()) {
                m_aasdk.Log.Info("Shutting down via NRA...")
                theMach.shutdown()
                waitForShutdown()
            }

            m_aasdk.Log.Info("[revertSnapshotForInstance] Starting restore for ${instanceName}")
            int diskCount = 0
            attachedDisks.each {
                diskCount++
                boolean isBoot = it.boot

                // Fetch instance & current boot disk
                String oldDiskName = it.source.tokenize('/').last()
                String newDiskName = "${instanceName}-${snapshotName}-disk-${diskCount}-${System.currentTimeMillis()}"
                diskAndReplacementName[it] = newDiskName

                Snapshot snapshotForDisk = diskSnapshotHashMap[it]

                m_aasdk.Log.Info("Old boot disk: ${oldDiskName}")
                m_aasdk.Log.Info("New boot disk: ${newDiskName}")
                Disk newDisk = createVolumeFromSnapshot(newDiskName, snapshotForDisk.name)

                m_aasdk.Log.Info("Detaching old boot disk")
                instancesClient.detachDiskAsync(
                        projectId,
                        zone,
                        instanceName,
                        it.deviceName
                ).get()

                m_aasdk.Log.Info("Attaching restored disk ${newDiskName}" + (isBoot ? " as boot" : ""))
                AttachedDisk restoredDisk = AttachedDisk.newBuilder()
                        .setBoot(isBoot)
                        .setAutoDelete(true) //delete disk when vm is deleted
                        .setType(AttachedDisk.Type.PERSISTENT.name())
                        .setSource(
                                "projects/${projectId}/zones/${zone}/disks/${newDiskName}"
                        )
                        .build()

                instancesClient.attachDiskAsync(
                        projectId,
                        zone,
                        instanceName,
                        restoredDisk
                ).get()

            }
            m_aasdk.Log.Info("Starting instance")
            instancesClient.startAsync(projectId, zone, instanceName).get()

            // verify that the machine boots before deleting the old disks
            m_aasdk.Log.Info("Instance started successfully, wait for NRA now...")
            boolean isNRABack = waitForMachineConnectivity()
            if(isNRABack){
                m_aasdk.Log.Info("Machine ${m_machineInfo.getName()} successfully started after reverting to old disks and a few reboots. Instance status: " + instance.getStatus())

                //find every snapshot
                //where cda_disk_name == old disk, update with new disk name
                instanceSnapshots = getSnapshotsForInstance()
                instanceSnapshots.each {
                    String diskLabel = it.getLabelsMap().get("cda_disk_name")
                    if(!StringUtils.isEmpty(diskLabel)) {
                        Map.Entry<AttachedDisk, String> replacementEntry =
                                diskAndReplacementName.entrySet().find { entry ->
                                    GCPHelper.getDiskNameFromAttachedDisk(entry.key) == diskLabel
                                }

                        if (replacementEntry) {
                            String newDiskName = replacementEntry.value
                            m_aasdk.Log.Info("Updating snapshot '${it.name}' cda_disk_name from '${diskLabel}' to '${newDiskName}'")
                            updateSnapShotLabel(it, "cda_disk_name", newDiskName)
                        } else {
                            m_aasdk.Log.Warn("Could not find snapshot '${it.name}' with cda_disk_name that matched old diskname: '${diskLabel}'. This is not necessarily a problem.'")
                        }
                    }
                }

                attachedDisks.each {
                    //delete the old disks
                    String oldDiskName = it.source.tokenize('/').last()
                    m_aasdk.Log.Info("Deleting old boot disk: ${oldDiskName}")
                    disksClient.deleteAsync(projectId, zone, oldDiskName).get()
                }
                m_aasdk.Log.Info("Restore completed successfully for ${instanceName}")
                return true
            }
            m_aasdk.Log.Error("Machine ${m_machineInfo.getName()} could not be contacted after doing the restore")
            m_aasdk.Log.Error("Machine ${m_machineInfo.getName()} did not start after restoring snapshot. Instance status: " + instance.getStatus())
            m_aasdk.Log.Error("Reverting to original disks....")

            instancesClient.stopAsync(projectId, zone, instanceName).get()
            //detach and destry new disks
            m_aasdk.Log.Info("${m_machineInfo.getName()} Detatching new boot disks")
            instance = instancesClient.get(projectId, zone, instanceName) // this is necessary
            List<AttachedDisk> newDisks = instance.getDisksList() // also needed
            newDisks.each {
                instancesClient.detachDiskAsync(
                        projectId,
                        zone,
                        instanceName,
                        it.deviceName
                ).get()
                String newDiskName = it.source.tokenize('/').last()
                disksClient.deleteAsync(projectId, zone, newDiskName).get()
            }

            m_aasdk.Log.Info("${m_machineInfo.getName()} reattatching old boot disks")
            attachedDisks.each {
                instancesClient.attachDiskAsync(
                        projectId,
                        zone,
                        instanceName,
                        it
                ).get()
            }

            m_aasdk.Log.Info("Starting instance")
            startVm()
            if (waitForMachineConnectivity()) {
                m_aasdk.Log.Info("Machine ${m_machineInfo.getName()} successfully started after reverting to old disks and a few reboots. Instance status: " + instance.getStatus())
                return true
            }
            else {
                throw new Exception("Machine ${m_machineInfo.getName()} was unable to boot after reverting to original disks after failing to boot from snapshot")
            }
        }
        catch (Exception e) {
            m_aasdk.Log.Error("[revertSnapshotForInstance] Failed to revert snapshot for ${instanceName}: ${e.message}")
            return false
        }
        return false
    }


    public boolean revertSnapshotForInstanceEx(String snapshotName) {
        try {
            m_aasdk.Log.Info("[revertSnapshotForInstanceEx] Starting restore for ${instanceName}")
            snapshotName = sanitizeSnapshotName(snapshotName)

            //verify snapshot with that name exists
            if(!doesSnapshotExist(snapshotName)) {
                throw new Exception("No snapshot found with name: ${snapshotName}")
            }

            InstancesClient instancesClient = getInstancesClient()
            List<Snapshot> instanceSnapshots = getSnapshots(snapshotName)

            if (isInstanceRunning()) {
                m_aasdk.Log.Info("Shutting original vm down via NRA...")
                Machine theMach = new Machine(m_aasdk, m_machineInfo)
                theMach.getIPAddress(true)
                theMach.shutdown()
                waitForShutdown()
            }
            
            String oldInstanceName = instanceName + "-stale-" + System.currentTimeMillis()
            Instance oldInstance = instancesClient.get(projectId, zone, instanceName)
            if(oldInstance != null) {
                renameInstance(instanceName, oldInstanceName)
            }

            m_aasdk.Log.Info("Creating new instance from snapshot...")
            boolean cloneRes = createInstance(instanceSnapshots.get(0), instanceSnapshots.size() > 1 ? instanceSnapshots[1] : null)
            if(cloneRes && waitForMachineConnectivity()) {
                m_aasdk.Log.Info("Successfully created machine from snapshot: ${snapshotName}")
                m_aasdk.Log.Info("Deleting old instance now that snapshot vm is working")
                return deleteVm(oldInstanceName)
            } else {
                m_aasdk.Log.Error("Could not connect to new snapshot vm. Deleting and returning to original VM")
                deleteVm(instanceName)
                renameInstance(oldInstanceName, instanceName)
                startVm()
                if(!waitForMachineConnectivity()) {
                    throw new Exception("Machine ${m_machineInfo.getName()} was unable to boot after reverting to original VM after failing to revert to snapshot")
                }
            }
        }
        catch (Exception e) {
            m_aasdk.Log.Error("[revertSnapshotForInstance] Failed to revert snapshot for ${instanceName}: ${e.message}")
            return false
        }
        return false
    }

    // GCP can be unreliable when rebooting machines. Sometimes it takes a few resets before the machine is reachable via NRA or RDP
    private boolean waitForMachineConnectivity() {
        Machine theMach = new Machine(m_aasdk, m_machineInfo)
        m_machineInfo.setIpAddress(null)
        boolean isNRABack = theMach.waitForNra(60*10)
        int reboots = 2
        int rebootCount = 0
        while(!isNRABack && rebootCount < reboots) {
            m_aasdk.Log.Warn("No NRA, rebooting instance and trying again")
            rebootInstance()
            //TODO::maybe add a wait here, then reset the ip?
            m_aasdk.Log.Info("Wait for NRA now... (Count: ${rebootCount})")
            this.m_machineInfo.setIpAddress(null)
            isNRABack = theMach.waitForNra(60*5)
            rebootCount++
        }
        return  isNRABack
    }

    private boolean waitForShutdown(int maxWaitTimeSeconds = 60) {
        long deadline = System.currentTimeMillis() + (maxWaitTimeSeconds * 1000L)

        while (System.currentTimeMillis() < deadline) {
            if (isInstanceStopped()) {
                return true
            }
            m_aasdk.Log.Info("Instance is not stopped, waiting for shutdown...")
            Thread.sleep(5000L)
        }

        return false
    }

    void updateSnapShotLabel(Snapshot snapshot, String labelKey, String labelValue) {
        Map<String, String> labels = new HashMap<>()

        if (snapshot.getLabelsMap() != null) {
            labels.putAll(snapshot.getLabelsMap())
        }

        // Add disk name label
        labels.put(labelKey, labelValue)

        // Build labels request
        GlobalSetLabelsRequest labelsRequest =
                GlobalSetLabelsRequest.newBuilder()
                        .putAllLabels(labels)
                        .setLabelFingerprint(snapshot.getLabelFingerprint())
                        .build();

        // Build snapshot labels request
        SetLabelsSnapshotRequest request =
                SetLabelsSnapshotRequest.newBuilder()
                        .setProject(projectId)
                        .setResource(snapshot.name)
                        .setGlobalSetLabelsRequestResource(labelsRequest)
                        .build();

        Operation operation = snapshotsClient.setLabelsAsync(request).get()
    }

    public List<Disk> getDisksForInstance() throws IOException {
        List<Disk> instanceDisks = []

        DisksClient disksClient = getDisksClient()
        String filter = "labels.pds_name=\"${instanceName}\""

        m_aasdk.Log.Info("Listing disks with filter: ${filter}")
        ListDisksRequest request = ListDisksRequest.newBuilder()
                .setProject(projectId)
                .setZone(zone)
                .setFilter(filter)
                .build()

        DisksClient.ListPagedResponse response = disksClient.list(request)

        response.iterateAll().each { Disk disk ->
            instanceDisks.add(disk)
        }

        m_aasdk.Log.Info("Found ${instanceDisks.size()} disks for instance '${instanceName}'")

        return instanceDisks
    }

    public boolean deleteDisk(Disk disk) throws IOException {
        try {
            DisksClient disksClient = getDisksClient()
            String diskName = disk.getName()
            String diskZone = disk.getZone()
            if (diskZone.contains("/")) {
                diskZone = diskZone.substring(diskZone.lastIndexOf('/') + 1)
            }

            m_aasdk.Log.Info("Deleting disk '${diskName}' in zone '${diskZone}'")
            DeleteDiskRequest request = DeleteDiskRequest.newBuilder()
                    .setProject(projectId)
                    .setZone(diskZone)
                    .setDisk(diskName)
                    .build()

            def operation = disksClient.deleteAsync(request)
            operation.get()

            m_aasdk.Log.Info("Successfully deleted disk '${diskName}'")
            return true
        }
        catch (Exception e) {
            m_aasdk.Log.Error("Failed to delete disk '${disk?.name}': ${e.message}")
            return false
        }
    }

    Disk createVolumeFromSnapshot(String diskName, String snapshotName) {
        DisksClient disksClient = getDisksClient()

        try {
            String snapshotSource = "projects/${projectId}/global/snapshots/${snapshotName}"
            Disk diskResource = Disk.newBuilder()
                    .setName(diskName)
                    .setSourceSnapshot(snapshotSource)
                    .setType("projects/${projectId}/zones/${zone}/diskTypes/${getDiskTypeForMachineType(getMachineTypeOfInstance(getInstance()))}") // Change type as needed
                    .build()

            InsertDiskRequest request = InsertDiskRequest.newBuilder()
                    .setProject(projectId)
                    .setZone(zone)
                    .setDiskResource(diskResource)
                    .build()

            m_aasdk.Log.Info("Starting disk creation: ${diskName} from snapshot: ${snapshotName}...")
            def operationFuture = disksClient.insertAsync(request).get()
            return diskResource

        } catch(Exception e) {
            return "Error creating disk: ${e.message}"
        }
    }

    def getInstanceStatus() {
        //instanceName = m_machineInfo.getName().toLowerCase()
        InstancesClient instancesClient = getInstancesClient()
        Instance instance = instancesClient.get(
                projectId,
                zone,
                instanceName
        )
        String status = instance.getStatus()
        m_aasdk.Log.Info("Instance ${instanceName} status: ${status}")

        return status
    }

    def getInstanceId() {
        m_aasdk.Log.Info("Entering getInstanceId()")
        InstancesClient instancesClient = getInstancesClient()

        Instance instance = instancesClient.get(
                projectId,
                zone,
                instanceName
        )

        // This is the unique numeric instance ID
        Long instanceId = instance.getId()
        m_aasdk.Log.Info("Instance ${instanceName} ID: ${instanceId}")
//
        return instanceId
    }

    boolean isPoweredOn() {
        return isInstanceRunning()
    }

    def getInstance() {
        InstancesClient instancesClient = getInstancesClient()
        try {
            Instance instance = instancesClient.get(
                    projectId,
                    zone,
                    instanceName
            )

            printInstanceInfo(instance)
            return instance

        } finally {

        }
    }

    static def printInstanceInfo(Instance instance) {

        if(!instance) {
            m_aasdk.Log.Info("Instance is null")
            return
        }

        m_aasdk.Log.Info("===== GCE INSTANCE INFO =====")
        m_aasdk.Log.Info("Name           : ${instance.getName()}")
        m_aasdk.Log.Info("ID             : ${instance.getId()}")
        m_aasdk.Log.Info("Status         : ${instance.getStatus()}")
        m_aasdk.Log.Info("Zone           : ${instance.getZone()?.tokenize('/')?.last()}")
        m_aasdk.Log.Info("Machine Type   : ${instance.getMachineType()?.tokenize('/')?.last()}")
        m_aasdk.Log.Info("CPU Platform   : ${instance.getCpuPlatform()}")
        m_aasdk.Log.Info("Creation Time  : ${instance.getCreationTimestamp()}")

        // Boot disk
        def bootDisk = instance.disksList.find {it.boot}
        if(bootDisk) {
            m_aasdk.Log.Info("Boot Disk      : ${bootDisk.deviceName}")
            m_aasdk.Log.Info("Boot Disk Type : ${bootDisk.type}")
            m_aasdk.Log.Info("Auto Delete    : ${bootDisk.autoDelete}")
        }

        // Network info (first NIC)
        if(instance.getNetworkInterfacesCount() > 0) {
            def nic = instance.getNetworkInterfaces(0)
            m_aasdk.Log.Info("Internal IP    : ${nic.getNetworkIP()}")

            if(nic.getAccessConfigsCount() > 0) {
                m_aasdk.Log.Info("External IP    : ${nic.getAccessConfigs(0).getNatIP()}")
            }
        }

        // Service account
        if(instance.getServiceAccountsCount() > 0) {
            m_aasdk.Log.Info("Service Acct   : ${instance.getServiceAccounts(0).getEmail()}")
        }

        m_aasdk.Log.Info("==============================")
    }

    private static String resolveMachineType(MachineInfo mi, String cpuType, String zone) {
        String cpuCores = mi.cpus
        String memory = mi.memory
        String machineType = mi.gcpMachineType
        //String machineType = "${cpuType}-custom-${cpuCores}-${memory}"
        if(StringUtils.isEmpty(machineType)) {
            throw new Exception("gcpMachineType is NULL for machine: ${mi.getName()}. Cannot provision in GCP")
        }
        return String.format("zones/%s/machineTypes/%s",zone, machineType)
    }

    AttachedDisk buildAttachedDisk(String source, String zone, String diskType, long diskSizeGb, Map<String, String> instanceLabels, boolean isBoot = false) {
        if(StringUtils.isBlank(diskType)){
            diskType = "pd-standard"
        }

        AttachedDiskInitializeParams.Builder diskBuilder = AttachedDiskInitializeParams.newBuilder()
                .setDiskSizeGb(diskSizeGb)
                .setDiskType("zones/${zone}/diskTypes/${diskType}")
                //.setProvisionedIops(5000)
                .putAllLabels(instanceLabels)

        if(source.toLowerCase().contains("snapshots")) {
            diskBuilder.setSourceSnapshot(source)
            Random random = new Random()
            int value = random.nextInt(1000000)
            diskBuilder.setDiskName(instanceName + "-snapshot-" + value)
        } else {
            diskBuilder.setSourceImage(source)
        }
        return AttachedDisk.newBuilder()
                .setBoot(isBoot)
                .setAutoDelete(true)
                //.setDeviceName("disk-1") //TODO::Is this needed?
                .setInitializeParams(diskBuilder.build())
                .build()
    }

    AttachedDisk buildAttachedDisk(Snapshot snapshot, String zone, String diskType, Map<String, String> instanceLabels, boolean isBoot = false) {
        String snapshotSource = "projects/${projectId}/global/snapshots/${snapshot.getName()}"
        return buildAttachedDisk(snapshotSource, zone, diskType, snapshot.getDiskSizeGb(), instanceLabels, isBoot)
    }

    private static NetworkInterface buildNetworkInterface(MachineInfo mi, String region, String subNetwork, String subnetProject) {

        String subnetworkPath

        if(subnetProject?.trim()) {
            // Shared VPC (host project)
            subnetworkPath = String.format(
                    "projects/%s/regions/%s/subnetworks/%s",
                    subnetProject,
                    region,
                    subNetwork
            )
        } else {
            // Same project subnet
            subnetworkPath = String.format(
                    "regions/%s/subnetworks/%s",
                    region,
                    subNetwork
            )
        }

        NetworkInterface.Builder nicBuilder = NetworkInterface.newBuilder()
                .setName("nic0")
                .setSubnetwork(subnetworkPath)
        m_aasdk.Log.Info("Brad Null Finder 9.1")
        switch(mi.ipStack) {

            case Constants.IPSTACK.IPv4:
                nicBuilder
                        .setStackType("IPV4_ONLY")
                        .clearAccessConfigs()   // no external IP
                break

            case Constants.IPSTACK.IPv6:
                nicBuilder
                        .setStackType("IPV6_ONLY")
                break

            case Constants.IPSTACK.DUAL_STACK:
                nicBuilder
                        .setStackType("IPV4_IPV6")
                break

            default:
                // Safe fallback
                nicBuilder
                        .setStackType("IPV4_ONLY")
                        .clearAccessConfigs()
        }
        m_aasdk.Log.Info("Brad Null Finder 9.2")
        return nicBuilder.build()
    }

    private static Instance.Builder applyAdvancedFeatures(Instance.Builder instanceBuilder, MachineInfo mi) {
        m_aasdk.Log.Info("Applying Shielded Instance Config: SecureBoot=" + mi.secureBoot + ", TPM=" + mi.tpm + ", UEFI=" + mi.uefi);

        // ShieldedInstanceConfig handles Secure Boot and vTPM
        ShieldedInstanceConfig.Builder shieldedConfigBuilder = ShieldedInstanceConfig.newBuilder();

        // 1. Enable/Disable Secure Boot
        shieldedConfigBuilder.setEnableSecureBoot(mi.secureBoot);

        // 2. Enable/Disable vTPM (Virtual Trusted Platform Module)
        shieldedConfigBuilder.setEnableVtpm(mi.tpm);

        // 3. Enable Integrity Monitoring (Recommended if TPM is enabled)
        // Most enterprise setups enable this whenever TPM is active to monitor boot state
        shieldedConfigBuilder.setEnableIntegrityMonitoring(mi.tpm);

        // Apply the config to the instance
        instanceBuilder.setShieldedInstanceConfig(shieldedConfigBuilder.build());

        // 4. UEFI Logic
        // In GCP API, these features require a 'UEFI_COMPATIBLE' image.
        // If your mi.uefi is false, you might want to warn that SecureBoot/TPM won't work,
        // as Shielded Config requires UEFI firmware to function.
        if (!mi.uefi && (mi.secureBoot || mi.tpm)) {
            m_aasdk.Log.Warn("Warning: SecureBoot/TPM enabled but UEFI is set to false. This may cause creation to fail.");
        }

        return instanceBuilder;
    }

    public boolean updateShieldedConfig() {
        m_aasdk.Log.Info("Beginning Shielded Config update for: ${instanceName}")
        m_aasdk.Log.Info("Target parameters: SecureBoot=${m_machineInfo.secureBoot}, TPM=${m_machineInfo.tpm}")

        try {
            // 1. Send the STOP signal and wait for the VM to safely shut down
            m_aasdk.Log.Info("Stopping VM '${instanceName}' to modify hardware settings...")
            StopInstanceRequest stopRequest = StopInstanceRequest.newBuilder()
                    .setProject(projectId)
                    .setZone(zone)
                    .setInstance(instanceName)
                    .build()

            OperationFuture<Operation, Operation> stopOp = getInstancesClient().stopAsync(stopRequest)
            boolean stopSuccess = waitForOperation(stopOp, "stopInstance", "VM stopped successfully.", "Failed to stop VM", 10)

            if (!stopSuccess) {
                m_aasdk.Log.Error("Aborting workflow: VM failed to enter TERMINATED state within the 10-minute timeout.")
                return false
            }

            // 2. Apply the Shielded VM configurations while the machine is down
            m_aasdk.Log.Info("Applying Shielded configuration changes to stopped VM '${instanceName}'...")
            ShieldedInstanceConfig shieldedConfig = ShieldedInstanceConfig.newBuilder()
                    .setEnableSecureBoot(m_machineInfo.secureBoot)
                    .setEnableVtpm(m_machineInfo.tpm)
                    .setEnableIntegrityMonitoring(m_machineInfo.tpm)
                    .build()

            OperationFuture<Operation, Operation> configOp = getInstancesClient().updateShieldedInstanceConfigAsync(projectId, zone, instanceName, shieldedConfig)
            boolean configSuccess = waitForOperation(configOp, "updateShieldedConfig", "Shielded config applied successfully.", "Failed to apply shielded config", 10)

            if (!configSuccess) {
                m_aasdk.Log.Error("Shielded configuration update failed. Proceeding to restart VM anyway to preserve machine availability.")
            }

            // 3. Send the START signal to power the instance back on
            m_aasdk.Log.Info("Restarting VM '${instanceName}' to resume operations...")
            StartInstanceRequest startRequest = StartInstanceRequest.newBuilder()
                    .setProject(projectId)
                    .setZone(zone)
                    .setInstance(instanceName)
                    .build()

            OperationFuture<Operation, Operation> startOp = getInstancesClient().startAsync(startRequest)
            boolean startSuccess = waitForOperation(startOp, "startInstance", "VM restarted successfully.", "Failed to restart VM", 10)

            // Return true only if both the configuration update AND the final restart succeeded
            return configSuccess && startSuccess

        } catch (Exception e) {
            m_aasdk.Log.Error("updateShieldedConfig() orchestration failed completely: " + e.getMessage())
            return false
        }
    }

    /**
     * Equivalent to getCustomAttribute in GCP.
     * Fetches the value for a specific key from the Instance Metadata.
     */
    String getCustomAttribute(String key) {
        String toRet = null
        try {
            // 1. Fetch the full instance object from GCP
            InstancesClient instancesClient = getInstancesClient()
            Instance instance = instancesClient.get(projectId, zone, instanceName)

            if (instance != null && instance.hasMetadata()) {
                // 2. Iterate through the metadata items to find the matching key
                def metadataItems = instance.getMetadata().getItemsList()
                def matchingItem = metadataItems.find { it.getKey() == key }

                if (matchingItem != null) {
                    toRet = matchingItem.getValue()
                }
            }
        } catch (Exception ex) {
            // Using your existing logging pattern
            m_aasdk.Log.Trace("Exception during GCP getCustomAttribute (Metadata):", ex)
        }
        return toRet
    }

    /**
     * Creates a secondary disk and attaches it to the VM with Auto-Delete enabled.
     */
    //TODO:: Delete this
    public boolean attachEDrive(int sizeGb = 50,String diskType = "pd-standard") {
        if(StringUtils.isBlank(diskType)){
            diskType = "pd-standard"
        }
        // Get Common GCP Labels
        Map<String, String> gcpLabels = getCommonLabels() as Map<String, String>;
        gcpLabels.put("pds_name", instanceName.toLowerCase())
        try {
            DisksClient disksClient = getDisksClient()
            InstancesClient instancesClient = getInstancesClient()

            String diskName = "${instanceName}-automation-disk"
            m_aasdk.Log.Info("Creating secondary GCP disk: ${diskName}")

            // 1. Create the Disk Resource
            Disk diskResource = Disk.newBuilder()
                    .setName(diskName)
                    .setSizeGb(sizeGb)
                    .setType("projects/${projectId}/zones/${zone}/diskTypes/${diskType}")
                    .putAllLabels(gcpLabels)
                    .build()

            OperationFuture<Operation, Operation> diskOp = disksClient.insertAsync(projectId, zone, diskResource)
            diskOp.get(2, TimeUnit.MINUTES)

            // 2. Attach the Disk to the Instance
            m_aasdk.Log.Info("Attaching disk ${diskName} to ${instanceName} as E: drive candidate")

            AttachedDisk attachedDisk = AttachedDisk.newBuilder()
                    .setSource("projects/${projectId}/zones/${zone}/disks/${diskName}")
                    .setDeviceName("data-disk-e") // Device name for GCP tracking
                    .setMode("READ_WRITE")
                    .setAutoDelete(true) // THIS ENSURES DISK DELETES WHEN VM DELETES
                    .build()

            OperationFuture<Operation, Operation> attachOp = instancesClient.attachDiskAsync(projectId, zone, instanceName, attachedDisk)
            attachOp.get(2, TimeUnit.MINUTES)

            m_aasdk.Log.Info("GCP Disk attached successfully.")
            return true
        } catch (Exception e) {
            m_aasdk.Log.Error("Failed to attach GCP E-Drive: ${e.getMessage()}")
            return false
        }
    }

    private static boolean waitForOperation(OperationFuture<Operation, Operation> operation, String operationName, String successMessage, String failureMessage, int timeoutMinutes = 5)
            throws ExecutionException, InterruptedException, TimeoutException {
        try {
            Operation response = operation.get(timeoutMinutes, TimeUnit.MINUTES)

            if (response.hasError()) {
                m_aasdk.Log.Error("${failureMessage}! Details: ${response.getError() != null ? response.getError() : response}")
                return false
            }

            m_aasdk.Log.Info("${operationName} Operation Status: ${response.getStatus()}")
            m_aasdk.Log.Info(successMessage)
            return true

        } catch (ExecutionException e) {
            Throwable cause = e.getCause()
            while (cause != null) {
                cause.printStackTrace()
                cause = cause.getCause()
            }
            throw e
        }
    }

    /**
     * Enables virtual display device support and, for Windows only, installs the
     * Google Display Driver via a PowerShell startup script.
     *
     * @param instanceBuilder The builder object for the GCP instance being configured.
     * @param osType          The OS type of the instance (WINDOWS or LINUX).
     */
    private static void configureVirtualDisplay(instanceBuilder, osType) {
        m_aasdk.Log.Info("Configuring virtual display device.")

        // Enable the display device configuration on the instance resource
        DisplayDevice displayDevice = DisplayDevice.newBuilder()
                .setEnableDisplay(true)
                .build()
        instanceBuilder.setDisplayDevice(displayDevice)

        if (osType == Constants.OSTYPE.WINDOWS) {
            // PowerShell startup script to install the driver silently
            String installVirtualDisplayDriverScript =
                    "# PowerShell startup script to install Google Virtual Display Driver\n" +
                            "try {\n" +
                            "    Write-Output 'Checking Google Compute Engine Driver components...'\n" +
                            "    # Launch component installer silently via windows package manager framework\n" +
                            "    googet install google-compute-engine-driver-gga -y\n" +
                            "    Write-Output 'Google Virtual Display Driver installation completed successfully.'\n" +
                            "} catch {\n" +
                            "    Write-Error \"Failed to install display driver: \$_\\\"\n" +
                            "}"

            // Extract existing metadata to safely append startup script without overwriting other items
            Metadata.Builder metadataBuilder = Metadata.newBuilder()

            if (instanceBuilder.hasMetadata()) {
                metadataBuilder.mergeFrom(instanceBuilder.getMetadata())
            }

            // Add the standard GCP key for Windows PowerShell startup execution
            metadataBuilder.addItems(
                    Items.newBuilder()
                            .setKey("windows-startup-script-ps1")
                            .setValue(installVirtualDisplayDriverScript)
                            .build()
            )

            instanceBuilder.setMetadata(metadataBuilder.build())
        }
    }

    public void renameInstance(String currentName, String newName) {
        m_aasdk.Log.Info("Renaming instance: ${currentName} to ${newName}")
        InstancesClient instancesClient = getInstancesClient()

        InstancesSetNameRequest request = InstancesSetNameRequest.newBuilder()
                .setCurrentName(currentName)
                .setName(newName)
                .build()

        instancesClient.setNameAsync(projectId, zone, currentName, request).get()
    }

    public boolean isInstanceRunning() {
        String currentStatus = getInstanceStatus()
        if (currentStatus == "RUNNING") {
            return true
        }
        return false
    }

    public boolean isInstanceStopped() {
        String currentStatus = getInstanceStatus()
        if (currentStatus == "TERMINATED" || currentStatus == "STOPPED") {
            return true
        }
        return false
    }
}