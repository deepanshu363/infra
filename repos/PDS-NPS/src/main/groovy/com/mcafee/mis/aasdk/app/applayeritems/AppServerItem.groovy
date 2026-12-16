package com.mcafee.mis.aasdk.app.applayeritems

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants

/**
 * Class to contain information for deployable AppServers(.iso based services), parsed from the BAS's in properties.json
 */
class AppServerItem extends AppLayerItem {
    // Handle added Provision, Config, End Point Deployment type items where we already have the AppLayerItem parsed
    public AppServerItem(ApplicationItem appLayerItem, Constants.DEPLOYMENT_TYPE deployment, Constants.ROLE_TYPE roleType) {
        super(appLayerItem, deployment, roleType)
    }

    // Handle normal items from the json
    public AppServerItem(def appLayerItem, def singleElement) {
        super(Constants.DEPLOYMENT_TYPE.APPSERVER, appLayerItem, singleElement)
        if ('ApplicationName' in singleElement) {
            artifactId = singleElement.ApplicationName
        }
    }
}
