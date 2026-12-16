package com.mcafee.mis.aasdk.app

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Constants.ROLE_TYPE
import groovy.transform.ToString
import org.apache.commons.lang.StringUtils

import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Class to contain information for deployable items, parsed from the BAS's in properties.json
 */

@ToString(includeNames = true)
class AppLayerItem {
    public static final String SLASH = "\\"
    public static final String FORWARD_SLASH = "/"

    // Product Information
    int cDAProductId
    int blsBuildId
    String name
    String parentProjectName
    String version
    String folder
    String outerVersion
    String buildSearchInfoProductName
    List<Map<String,String>> globalResources    //ArrayList<HashMap<String,String>> was strictly incorrect and forEach would choke on closures.

    // Artifact Information
    String artifactId = null
    String artifactVersion = null
    String artifactBuildNumber = null
    String path
    Constants.DEPLOYMENT_TYPE deploymentType = Constants.DEPLOYMENT_TYPE.HOTFIX
    Constants.PROMOTION_STATE promotionState = Constants.PROMOTION_STATE.UNKOWN

    ArrayList<String> attrs = new ArrayList<String>()
    ArrayList<String> options = new ArrayList<String>()
    HashMap<String, String> extraBuildAttributes //extra information about build artifacts like epoVersion can be stored here

    String commandLineParams = null
    ROLE_TYPE roleType = null

    boolean skipPackageCheckIn = false
    boolean skipVerification = false
    boolean skipConfigure = false
    boolean skipValidate = false
    boolean skipVersionCheck = false
    boolean skipDeploy = false

    String pathInCache

    // Handle added Provision, Config, End Point Deployment type items where we already have the AppLayerItem parsed
    public AppLayerItem(AppLayerItem appLayerItem, Constants.DEPLOYMENT_TYPE deployment, ROLE_TYPE roleType) {
        // there has to be a way to loop through the properties...
        cDAProductId = appLayerItem.cDAProductId
        artifactId = appLayerItem.artifactId
        name = appLayerItem.name
        parentProjectName = appLayerItem.parentProjectName
        folder = appLayerItem.folder
        version = appLayerItem.version
        outerVersion = appLayerItem.outerVersion
        artifactVersion = appLayerItem.artifactVersion
        path = appLayerItem.path
        attrs = appLayerItem.attrs
        options = appLayerItem.options
        artifactBuildNumber = appLayerItem.artifactBuildNumber
        commandLineParams = appLayerItem.commandLineParams
        buildSearchInfoProductName = appLayerItem.buildSearchInfoProductName
        globalResources = appLayerItem.globalResources

        deploymentType = deployment
        promotionState = appLayerItem.promotionState
        this.roleType = roleType

        skipPackageCheckIn = appLayerItem.skipPackageCheckIn
        skipVerification = appLayerItem.skipVerification
        skipConfigure = appLayerItem.skipConfigure
        skipValidate = appLayerItem.skipValidate
        skipVersionCheck = appLayerItem.skipVersionCheck
        skipDeploy = appLayerItem.skipDeploy

        calcLeftmostPath()
    }

    // Handle items from the json
    public AppLayerItem(Constants.DEPLOYMENT_TYPE deployment, def appLayerItem, def singleElement) {
        deploymentType = deployment

        if ('BLSFilter' in appLayerItem.BuildSearchInfo) {
            promotionState = Constants.PROMOTION_STATE.getPromotionStateEnum(appLayerItem.BuildSearchInfo.BLSFilter.toString())
        }

        if ('cdaProductID' in appLayerItem.BuildSearchInfo) {
            cDAProductId = appLayerItem.BuildSearchInfo.cdaProductID
        }

        if ('BlsBuildId' in appLayerItem) {
            blsBuildId = appLayerItem.BlsBuildId
        }

        if ('ProductName' in appLayerItem.BuildSearchInfo) {
            buildSearchInfoProductName = appLayerItem.BuildSearchInfo.ProductName
        }

        if (null == name) {
            name = appLayerItem.Name
        }
        if (null == parentProjectName) {
            parentProjectName = appLayerItem.ParentProjectName
        }
        folder = appLayerItem.Folder
        if('path' in singleElement) {
            path = singleElement.path
        }
        if('attrs' in singleElement) {
            attrs = singleElement.attrs
            attrs.each{it.toString().trim()}
        }
        if('globalResources' in singleElement){
            globalResources = singleElement.globalResources
        }


        if('options' in singleElement) {
            options = singleElement.options
            options.each{it.toString().trim()}
        }
        if('BuildNumber' in singleElement) {
            artifactBuildNumber = singleElement.BuildNumber
        }
        if ('Version' in appLayerItem) {
            // This will sometimes be overwritten by child classes.
            version = appLayerItem.Version
            // This one won't be.
            outerVersion = appLayerItem.Version
        }
        if('Version' in appLayerItem) {
            artifactVersion = appLayerItem.Version
        }
        if('CommandLineParams' in singleElement) {
            commandLineParams = singleElement.CommandLineParams
        }
        if('skipCheckin' in singleElement || 'SKIP_PACKAGE_CHECKIN' in attrs) {
            skipPackageCheckIn = true
        }
        if('SKIP_DEPLOY' in attrs) {
            skipDeploy = true
        }

        // Workaround for the various PLATFORM packages we have.  They'll never call home, so we
        // short-circuit our package installation verification altogether.
        if('SKIP_VERIFICATION' in attrs) {
            skipVerification = true
        }

        if('SKIP_CONFIGURE' in attrs) {
            skipConfigure = true
        }
        if('SKIP_VALIDATE' in attrs) {
            skipValidate = true
        }

        // Workaround for EPSetup, HostATP and ESP.  They report different version numbers in the System Tree than
        // the versions that appear in the Master Repo.  We can't generically check these versions in the System Tree
        // when these are deployed from a Bundle.
        if('SKIP_VERSION_CHECK' in attrs) {
            skipVersionCheck = true
        }

        if('EPOVersion' in appLayerItem) {
            if(extraBuildAttributes == null)
                extraBuildAttributes = new HashMap<String, String>()

            extraBuildAttributes.put("EPOVersion", appLayerItem.EPOVersion)
        }

        calcLeftmostPath()
    }

    public String getName() {
        return name
    }

    String getParentProjectName() {
        return parentProjectName
    }

    public String getVersion() {
        return version
    }

    public String getArtifactVB() {
        String toRet = getArtifactVBP()
        List<String> tokedVBP = toRet.tokenize(".")

        if (tokedVBP.size() > 4) {
            toRet = tokedVBP.subList(0,4).join(".")
        }

        return toRet
    }

    public String getArtifactVBP() {
        String toRet = ""
        if(artifactVersion) {
            toRet = artifactVersion
            if(artifactBuildNumber) {
                toRet += ".${artifactBuildNumber}"
            }
        }
        return toRet
    }

    public String getArtifactId() {
        return artifactId
    }

    public String getArtifactIdAndVbp() {
        return artifactId + " " + getArtifactVBP()
    }

    public String generateDeployTaskName() {
        String now = new Date().format("yyyyMMdd-HHmmss", TimeZone.getTimeZone('UTC'))
        int random = new Random().nextInt(99)
        return "CDA${now}-${random.toString()}-${this.name}-${this.artifactId}-${this.version}".take(50)
    }

    public String getProductVersion() {
        if((version.contains("Production")) || (version.contains("ProductionNext"))) {
            return version
        }
        return version.tokenize(".").subList(0, 3).join(".")
    }

    public String getProductBuild() {
        if (version.tokenize(".").size() > 3) {
            return version.tokenize(".")[3]
        }
        return ""
    }

    String toString() {
        return artifactId
    }

    String relativeCacheFolder() {
        ArrayList<String> nameVer = new ArrayList<String>()
        nameVer.add(this.getParentProjectName())
        nameVer.addAll(this.getOuterVersion().tokenize("."))
        return nameVer.join("/")
    }

    String relativeCachePath() {
        return relativeCacheFolder() + '/' + this.pathInCache
    }

    String relativeArtifactPath() {
        return this.pathInCache
    }

    String relativeLocalPathToActualArtifact() {
        String toRet = sanitizeLocalPath(this.path)
        Pattern p = Pattern.compile("\\.zip", Pattern.CASE_INSENSITIVE)

        Matcher m = p.matcher(toRet)
        toRet = m.replaceAll("_zip")
        if(toRet.endsWith("_zip")) {
            toRet = toRet.substring(0, toRet.length()-4) + ".zip"
        }
        return toRet
    }

    static int countZips(String path) {
        if(StringUtils.isEmpty(path))
            return 0
        return path.toLowerCase().count(".zip")
    }

    private void calcLeftmostPath() {
        String sanitized = sanitizeLocalPath(this.path)

        String theRealLeft = ""
        ArrayList<String> split = sanitized.tokenize('/')
        for(int x = 0; x < split.size(); x++) {
            if(countZips(split[x]) == 1) {
                // We've found the first Zip!
                theRealLeft += split[x] + '/'
                // stop here
                x = split.size() + 1
            } else {
                theRealLeft += split[x] + '/'
            }
        }
        if(theRealLeft.endsWith('/')) {
            theRealLeft = theRealLeft.substring(0, theRealLeft.length()-1)
        }
        pathInCache = theRealLeft
    }

    private static String sanitizeLocalPath(String localPath) {
        localPath = escapeForwardSlashes(localPath)
        //m_aasdk.Log.Trace("LOCBefore: " + localPath)

        while(localPath.endsWith(FORWARD_SLASH)) {
            localPath = localPath.substring(0, localPath.length()-1)
        }

        localPath = escapeForwardSlashes(localPath)

        // Trim trailing slashes in finalPath... again
        while(localPath.endsWith(FORWARD_SLASH)) {
            localPath = localPath.substring(0, localPath.length()-1)
        }
        localPath = escapeForwardSlashes(localPath)

        //m_aasdk.Log.Trace("LOCAfter:  " + localPath)
        return localPath
    }

    private static String escapeForwardSlashes(String thePath) {
        while(thePath.contains('/')) {
            thePath = thePath.replace('/', SLASH)
        }
        while(thePath.contains(SLASH + SLASH)) {
            thePath = thePath.replace(SLASH + SLASH, SLASH)
        }
        while(thePath.contains(SLASH)) {
            thePath = thePath.replace(SLASH, FORWARD_SLASH)
        }

        return thePath
    }


}
