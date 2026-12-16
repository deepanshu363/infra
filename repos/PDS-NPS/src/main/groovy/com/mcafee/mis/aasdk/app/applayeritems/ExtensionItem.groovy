package com.mcafee.mis.aasdk.app.applayeritems

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants

/**
 * Class to contain information for deployable Extensions, parsed from the BAS's in properties.json
 */
class ExtensionItem extends AppLayerItem{

    // Handle added Provision, Config, End Point Deployment type items where we already have the AppLayerItem parsed
    public ExtensionItem(ApplicationItem appLayerItem, Constants.DEPLOYMENT_TYPE deployment, Constants.ROLE_TYPE roleType) {
        super(appLayerItem, deployment, roleType)
    }

    // Handle normal items from the json
    public ExtensionItem(def appLayerItem, def singleElement) {
        super(Constants.DEPLOYMENT_TYPE.EXTENSION, appLayerItem, singleElement)
        if ('ExtensionName' in singleElement) {
            artifactId = singleElement.ExtensionName
        }
        if('ExtensionVersion' in singleElement) {
            artifactVersion = singleElement.ExtensionVersion
        }
    }
}
