package com.mcafee.mis.aasdk.app.applayeritems

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants

/**
 * Class to contain information for deployable Applications, parsed from the BAS's in properties.json
 */
class ApplicationItem extends AppLayerItem {

    // Handle added Provision, Config, End Point Deployment type items where we already have the AppLayerItem parsed
    public ApplicationItem(ApplicationItem appLayerItem, Constants.DEPLOYMENT_TYPE deployment, Constants.ROLE_TYPE roleType) {
        super(appLayerItem, deployment, roleType)
    }

    // Handle normal items from the json
    public ApplicationItem(def appLayerItem, def singleElement) {
        super(Constants.DEPLOYMENT_TYPE.APPLICATION, appLayerItem, singleElement)
        if ('ApplicationName' in singleElement) {
            artifactId = singleElement.ApplicationName
        }
    }
}
