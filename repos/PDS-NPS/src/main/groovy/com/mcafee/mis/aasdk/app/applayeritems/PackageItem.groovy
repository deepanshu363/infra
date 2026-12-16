package com.mcafee.mis.aasdk.app.applayeritems

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants

/**
 * Class to contain information for deployable Packages, parsed from the BAS's in properties.json
 */
class PackageItem extends AppLayerItem {

    // Handle added Provision, Config, End Point Deployment type items where we already have the AppLayerItem parsed
    public PackageItem(ApplicationItem appLayerItem, Constants.DEPLOYMENT_TYPE deployment, Constants.ROLE_TYPE roleType) {
        super(appLayerItem, deployment, roleType)
    }

    // Handle normal items from the json
    public PackageItem(def appLayerItem, def singleElement) {
        super(Constants.DEPLOYMENT_TYPE.PACKAGE, appLayerItem, singleElement)
        if ('PackageName' in singleElement) {
            artifactId = singleElement.PackageName
        }
        if('PackageVersion' in singleElement) {
            artifactVersion = singleElement.PackageVersion
        }
        if (null != singleElement.PackageVersion && null != singleElement.BuildNumber) {
            version = singleElement.PackageVersion + "." + singleElement.BuildNumber
        }
        // This fixes an issue where we *don't* have a artifactBuildNumber in the JSON (or we have null)
        // but we *do* have a 4-tuple PackageVersion.  DLPHost 10.0.100.372 is the prefect example of this.
        if(null == artifactBuildNumber && null != singleElement.PackageVersion && singleElement.PackageVersion.tokenize(".").size() == 4) {
            artifactVersion = singleElement.PackageVersion
            artifactBuildNumber =  artifactVersion.tokenize(".").pop()
        }
    }
}
