package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.http.HttpBuilder
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseException
import com.mcafee.mis.aasdk.os.Machine
import org.apache.groovy.json.internal.LazyMap
import org.apache.http.conn.ConnectTimeoutException

import static com.mcafee.mis.aasdk.common.http.ContentType.JSON
import static com.mcafee.mis.aasdk.common.http.Method.GET
import static com.mcafee.mis.aasdk.common.http.Method.PUT

/**
 * This class is a bit of an abuse of the Application design pattern seen in the other Application child classes.
 * There is no software artifact named BStar, but BASR, BAX, BLS, and BASRContent cannot be updated on their own, they can currently
 * only be upgraded all at once by calling the PrepareForUpgrade and StartUpgrade api in BAX. This class is a wrapper for upgrading, and checking the current versions those artifacts.
 */
class BStar extends CDABase {
    public String bstarFdqn, baxFdqn
    public AppLayerItem BASR, BAX, BLS, BASRContent

    BStar(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
        bstarFdqn = aasdk.Config.getBStarFQDN()
        baxFdqn = bstarFdqn + ":9097/BAX/v1.0"
        serviceName = "BStar"
    }

    boolean doUpgrade(){
        m_aasdk.Log.Info("BStar->doUpgrade: beginning BStar upgrade")
        boolean upgradeResult = true
        if(!prepareBStarForUpgrade()){
            m_aasdk.Log.Error("Failed to prepare BStar for upgrade, Bstar will not be upgraded.")
            return false
        }
        if(!startBStarUpgrade()){
            m_aasdk.Log.Error("Failed to kick off BStar upgrade, Bstar will not be upgraded.")
            return false
        }

        int waitForUpgradeSeconds = 360 //6 minutes
        int maxRetries = 10
        int secondsDelay = 10
        int retryCount = 0
        boolean complete = false

        m_aasdk.Log.Info("BStar->doUpgrade: sleeping for ${waitForUpgradeSeconds} seconds to wait for upgrade to complete...")
        sleep(waitForUpgradeSeconds * 1000)

        HashMap<String,String> expectedVersions = getBStarComponentsToUpgrade()
        while(!complete){
            try {
                ArrayList<LazyMap> bstarStatus = getBStarVersionAndStatus()
                if(bstarStatus == null){
                    throw new Exception("This message doesn't matter, just need to get to catch condition")
                }

                expectedVersions.each {appName, version ->
                    LazyMap appToCheck = bstarStatus.find{app-> app["Name"].toString().contains(appName)}

                    if((appToCheck["State"].toString() == "Running" || appToCheck["Name"].toString() == "BASRContent") && appToCheck["Version"].toString() == version){
                        m_aasdk.Log.Info("BStar->doUpgrade(): ${appName} was successfully upgraded to version ${appToCheck["Version"].toString()}")
                    } else if(appToCheck["State"].toString() != "Running" && appToCheck["Name"].toString() != "BASRContent") {
                        m_aasdk.Log.Error("BStar->doUpgrade(): ${appName} encountered an error and is not running. Error Msg from Powershell.Get-Service: ${appToCheck["Error"].toString()}")
                        upgradeResult = false
                    } else {
                        m_aasdk.Log.Error("BStar->doUpgrade(): ${appName} not upgraded, current version reported as ${appToCheck["Version"].toString()}")
                        upgradeResult = false
                    }
                }
                complete = true
            } catch (Exception ex) {
                m_aasdk.Log.Warn("BStar->doUpgrade(): getBStarVersionAndStatus request failed, sleeping for ${secondsDelay} seconds before trying again. RetryCount=${retryCount}")
                if(retryCount >= maxRetries){
                    m_aasdk.Log.Error("BStar->doUpgrade(): getBStarVersionAndStatus request failed the maximum number of ${retryCount} retry times. Unable to verify that upgrade was successful")
                    return false
                }
                retryCount++
                sleep(secondsDelay * 1000)
            }
        }

        return upgradeResult
    }

    boolean prepareBStarForUpgrade() {
        HashMap<String,String> reqBody = getBStarComponentsToUpgrade()
        m_aasdk.Log.Debug("BStar: preparing to upgrade BStar : ${reqBody}")
        Boolean result = false
        try {
            String url = "http://${baxFdqn}/PrepareForUpgrade"
            HttpBuilder http = new HttpBuilder("${url}",true)
            http.request(PUT, JSON) {
                delegate.headers."Accept" = "application/vnd.ve.v1.0+json"
                delegate.headers."Content-Type" = "application/json"
                delegate.body = reqBody
                delegate.response.success = {resp ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200) {
                        m_aasdk.Log.Info("BStar->prepareBStarForUpgrade() response: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}")
                        result = true
                    } else {
                        m_aasdk.Log.Error("BStar->prepareBStarForUpgrade() response: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}")
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("BStar->prepareBStarForUpgrade() - Unexpected response error: ${ex.statusCode}", ex)
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Error("BStar->prepareBStarForUpgrade() -ConnectTimeoutException", ex)
        } catch (Exception ex) {
            m_aasdk.Log.Error("BStar->prepareBStarForUpgrade() -Unexpected exception", ex)
        }

        return result
    }

    boolean startBStarUpgrade(){
        m_aasdk.Log.Debug("BStar: kicking off BStar upgrade")
        Boolean result = false
        try {
            String url = "http://${baxFdqn}/StartBSTARUpgrade"
            HttpBuilder http = new HttpBuilder("${url}",true)
            http.request(PUT, JSON) {
                delegate.headers."Accept" = "application/vnd.ve.v1.0+json"
                delegate.headers."Content-Type" = "application/json"
                delegate.response.success = {resp ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200) {
                        m_aasdk.Log.Info("BStar->startBStarUpgrade() response: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}")
                        result = true
                    } else {
                        m_aasdk.Log.Error("BSta->startBStarUpgrade() response: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}")
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("BStar->startBStarUpgrade() - Unexpected response error: ${ex.statusCode} ${ex}")
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Error("BStar->startBStarUpgrade() -ConnectTimeoutException", ex)
        } catch (Exception ex) {
            m_aasdk.Log.Error("BStar->startBStarUpgrade() -Unexpected exception", ex)
        }

        return result
    }

    ArrayList<LazyMap> getBStarVersionAndStatus() {
        ArrayList<LazyMap> version = null
        try {
            String url = "http://${baxFdqn}/getbstarversion"
            HttpBuilder http = new HttpBuilder("${url}",true)
            http.request(GET, JSON) {
                delegate.headers."Accept" = "application/vnd.ve.v1.0+json"
                delegate.headers."Content-Type" = "application/json"
                delegate.response.success = {resp, json ->
                    if(resp.statusLine && resp.statusLine.statusCode == 200) {
                        m_aasdk.Log.Info("BStar Bax.getBStarVersion() response: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}, deployed version: ${json}")
                        version = json
                    } else {
                        m_aasdk.Log.Error("BStar Bax.getBStarVersion() response: ${resp.statusLine}, status code: ${resp.statusLine.statusCode}")
                    }
                }
            }
        } catch(HttpResponseException ex) {
            m_aasdk.Log.Error("BStar->getDeployedVersionImpl() - Unexpected response error: ${ex.statusCode} ${ex}")
        } catch (ConnectTimeoutException ex) {
            m_aasdk.Log.Warn("BStar->getDeployedVersionImpl() -ConnectTimeoutException", ex)
        } catch (Exception ex) {
            m_aasdk.Log.Warn("BStar->getDeployedVersionImpl() -Unexpected exception", ex)
        }
        return version
    }

    HashMap<String, String> getBStarVersions() {
        HashMap<String, String> bstarVersionMap = [:]
        Integer maxAttempts = 3
        Integer attempts = 0
        def bstarStatus = getBStarVersionAndStatus()

        while((bstarStatus == null || bstarStatus.isEmpty()) && attempts < maxAttempts){
            m_aasdk.Log.Trace("attempting to get the BStar deployed version: attempt ${attempts+1} of ${maxAttempts}")
            bstarStatus = getBStarVersionAndStatus()
            attempts++
            Thread.sleep(10000)
        }
        if(bstarStatus != null){
            bstarStatus.each {
                if(it["Name"].toString() == "BASRContent"){
                    bstarVersionMap["BASRContent"] = it["Version"].toString()
                } else if(it["Name"].toString().contains("BASR")){
                    bstarVersionMap["BASR"] = it["Version"].toString()
                } else if(it["Name"].toString().contains("BAX")){
                    bstarVersionMap["BAX"] = it["Version"].toString()
                } else if(it["Name"].toString().contains("BLS")){
                    bstarVersionMap["BLS"] = it["Version"].toString()
                }
            }
            return bstarVersionMap
        }
        return bstarVersionMap
    }

    boolean getStatus(){
        boolean isReadyForUpgrade = true

        //check each bstar app, and return false if any of them aren't running. If we get a null responce then Bax must be down.
        def bstarStatus = getBStarVersionAndStatus()
        if(bstarStatus == null){
            return false
        }
        bstarStatus.each {
            if(it["Name"] != "BASRContent" && it["State"] != "Running") {
                isReadyForUpgrade = false
            }
        }

        return isReadyForUpgrade
    }

    void addBStarComponent(AppLayerItem appLayerItem){
        switch(appLayerItem.artifactId){
            case "BASR": BASR = appLayerItem; break;
            case "BAX": BAX = appLayerItem; break;
            case "BLS": BLS = appLayerItem; break;
            case "BASRContentZip": BASRContent = appLayerItem; break;
        }
    }

    HashMap<String, String> getBStarComponentsToUpgrade() {
        HashMap<String,String> bstarComponents = []
        if(BASR != null){
            bstarComponents["BASR"] = BASR.getVersion()
        }
        if(BAX != null){
            bstarComponents["BAX"] = BAX.getVersion()
        }
        if(BLS != null){
            bstarComponents["BLS"] = BLS.getVersion()
        }
        if(BASRContent != null){
            bstarComponents["BASRContent"] = BASRContent.getVersion()
        }
        return bstarComponents
    }
}

