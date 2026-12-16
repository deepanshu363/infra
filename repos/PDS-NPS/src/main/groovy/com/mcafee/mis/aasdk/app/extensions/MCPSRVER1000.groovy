package com.mcafee.mis.aasdk.app.extensions

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
//import com.intel.utils.epo.connector.util.ConfigUtil
import com.mcafee.mis.aasdk.os.OSLayer

/**
 * MCP configuration
 */
class MCPSRVER1000 extends Extension {
    MCPSRVER1000(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doConfigure() {
        ArrayList<Machine> ePOMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)
        String policyName = "My Default"
        ePOMachines.each {
            EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, it.getName())

            try {
                // call method that sets MCP policy settings
                setupPolicy(policyName, remoteCommands)
                m_aasdk.Log.Info("MCP policy \"${policyName}\" setup on ${it.getName()} with Interop WebSaaS account")
            } catch (AssertionError e) {
                // Catch assertion errors
                m_aasdk.Log.Error("AssertionError when trying to setup MCP policy \"${policyName}\": " + e.getMessage())
                getConnectorService().close();
                getConnectorService().connectToePO();
                return false
            } catch (e) {
                // Catch any exception
                m_aasdk.Log.Error("Exception when trying to setup MCP policy \"${policyName}\": " + e.getMessage())
                return false
            }
        }
        return true
    }

    boolean isBuildMoreRecent(String a, String b) {
        [a,b]*.tokenize('.')*.collect { it as int }.with { u, v ->
            Integer result = [u,v].transpose().findResult{ x,y -> x <=> y ?: null } ?: u.size() <=> v.size()
            return (result == 1)
        }
    }
    
    boolean doMVisionConfigure(){
        m_aasdk.Log.Info("MCPSRVER1000 MVision Configure: ${this.appLayerItem}")
        boolean updatePolicy = true

        //Skipping MCP COnfiguration for MVision if version =4.2.x which is a fedramp version : AUTOMATIOO-9677
        if (this.appLayerItem.version.startsWith("4.2")){
            m_aasdk.Log.Info("McAfee Client Proxy' version found to be 4.2.x which is a fedramp version. Skipping configuration for this version..")
        }
        else{
            for(int i=0; i < m_aasdk.Config.getNumberOfTenants() && updatePolicy; i++) {
                EPORemoteCommands remoteCommands = new EPORemoteCommands(m_aasdk, false, m_aasdk.Config.getMVisionTenantUserName(i+1), Config.getMVisionTenantPassword(i+1), OSLayer.getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)[0].name)

                String newPolicyName = "My Default"
                String productName = "McAfee Client Proxy"
                String defaultPolicyName = "Trellix Default"
                String policyType = "MCP Policy"

                // Fetch the version of MCP extension that is currently installed in the ePO
                String productVersionString = this.appLayerItem.version.toString()
                if(productVersionString.toLowerCase() == "production") {
                    //productVersionString = this.appLayerItem.artifactVersion
                    m_aasdk.Log.Info("Extension version is 'production'. Actual version - ${productVersionString}.")
                }

                /*
                String productVersionString = ""
                ArrayList<HashMap<String, String>> allExtsnsions = remoteCommands.getAllExtensionsFromEpo()
                allExtsnsions.each { extMap ->
                    if(extMap["extName"] == "MCPSRVER1000"){
                        productVersionString = extMap["extVersion"].toString()
                    }
                }
                if(productVersionString == "") {
                    m_aasdk.Log.Error("MCPSRVER1000 extension is not present in the ePO...")
                    return false
                }
                */

                // The version from which McAfee Client Proxy became Skyhigh Client Proxy is 4.5.0.218.1.
                // Change product name for every build above 4.5.0.218.0.
                String nameChangeVersion = "4.5.0.218.0"
                if(productVersionString.toLowerCase() == "production" || isBuildMoreRecent(productVersionString, nameChangeVersion)) {
                    productName = "Skyhigh Client Proxy"
                    defaultPolicyName = "Skyhigh Default"
                    policyType = "SCP Policy"
                }

                // duplicate Trellix Default policy to My Default policy so we can update it
                ArrayList<Map> policies = remoteCommands.policyFind(featureName: productName, typeName: policyType, objectName: defaultPolicyName, productName)
                updatePolicy = (policies.size() > 0)
                if(!updatePolicy){
                    m_aasdk.Log.Error("No matching '${defaultPolicyName}' found for '${productName}'.")
                    return updatePolicy
                }
                m_aasdk.Log.Info("Default policies found: ${policies.size()}")
                Map onePolicy = policies[0]

                if(!remoteCommands.duplicatePolicy(onePolicy, newPolicyName)) {
                    m_aasdk.Log.Error("Unable to duplicate '${productName}' : '${defaultPolicyName}'.")
                    updatePolicy &= false
                } else {
                    Boolean retry = true
                    Integer attempts = 0
                    Integer maxAttempts = 3
                    while(retry && attempts < maxAttempts ) {
                        if(!remoteCommands.assignPolicyToGroup(newPolicyName, productName, "MCPSRVER1000", policyType, "My Organization")) {
                            m_aasdk.Log.Error("Unable to assign '${productName}': '${newPolicyName}' Policy.")
                            attempts++
                            Thread.sleep(Constants.secondsToMilliseonds(10))
                        } else{
                            m_aasdk.Log.Info("Policy assignment for '${productName}' : '${newPolicyName}' Policy was successful.")
                            retry = false
                        }
                    }
                    if(attempts == maxAttempts){
                        updatePolicy &= false
                    }
                }

                if(updatePolicy) {
                    ArrayList<String> customerInfo = setMVisionCustomerInfo(newPolicyName,remoteCommands)
                    if(customerInfo != null && customerInfo.size() > 1) {
                        if(!setupPolicy(newPolicyName, remoteCommands, customerInfo)){
                            updatePolicy &= false
                            m_aasdk.Log.Info("unable to configure '${productName}' : policy ${newPolicyName} ")
                        }
                    } else{
                        updatePolicy &= false
                        m_aasdk.Log.Info("unable to setCustomerInfo")
                    }
                }
            }
        }
        return updatePolicy
    }

    ArrayList<String> setMVisionCustomerInfo(String policyName, EPORemoteCommands remoteCommands) {
        ArrayList<String> customerInfo = null
        Map params = [:]
        String response
        String mcpApiCredentialFile = "file:///${m_aasdk.Config.projectRoot}\\appLayer\\MCPSRVER1000\\MCP_API_Credentials.xml"
        def epoConnector = remoteCommands.getConnectorService()

        // MVision ePO sets Customer API Credentials in the MCP Admin page and not each profile as OnPrem so we'll do it here
        // before updating the policy
        m_aasdk.Log.Trace("mcpApiCredentialFile=${mcpApiCredentialFile}")
        try {
            params["fileUploadTagName"] = ConfigUtil.getFileParameter(mcpApiCredentialFile)
            response = epoConnector.executePostRequest("/MCPSRVER1000/ExtractCustomerID.do", params)
            m_aasdk.Log.Trace("Extract WebSaaS Customer Info got response: ${response}")
            customerInfo = response.tokenize("\\r\\n").reverse()
            m_aasdk.Log.Trace("WebSaaS Customer Info [CustomerID, password]: ${customerInfo}")
        } catch (Throwable err) {
            m_aasdk.Log.Warn("Error in setMVisionCustomerInfo: ${err.getMessage()}")
        }
        return customerInfo
    }


    boolean setupPolicy(String policyName, EPORemoteCommands remoteCommands, ArrayList<String> customerInfo=null) {
        Map params = [:]
        String response
        // TODO: Check with Daiker if this is okay or do I need to rename folder/file names
        String mcpApiCredentialFile = "file:///${m_aasdk.Config.projectRoot}\\appLayer\\MCPSRVER1000\\MCP_API_Credentials.xml"

        String productName = "McAfee Client Proxy"
        String defaultPolicyName = "Trellix Default"
        String policyType = "MCP Policy"
        String productVersionString = this.appLayerItem.version.toString()
        if(productVersionString.toLowerCase() == "production") {
            //productVersionString = this.appLayerItem.artifactVersion
            m_aasdk.Log.Info("Extension version is 'production'. Actual version - ${productVersionString}.")
        }
        /*
        String productVersionString = ""
        ArrayList<HashMap<String, String>> allExtsnsions = remoteCommands.getAllExtensionsFromEpo()
        allExtsnsions.each { extMap ->
            if(extMap["extName"] == "MCPSRVER1000"){
                productVersionString = extMap["extVersion"].toString()
            }
        }
        if(productVersionString == "") {
            m_aasdk.Log.Error("MCPSRVER1000 extension is not present in the ePO...")
            return false
        }
        */
        String nameChangeVersion = "4.5.0.218.0"
        if(productVersionString.toLowerCase() == "production" || isBuildMoreRecent(productVersionString, nameChangeVersion)) {
            productName = "Skyhigh Client Proxy"
            defaultPolicyName = "Skyhigh Default"
            policyType = "SCP Policy"
        }
        
        // Find the MCP policy - Get poID and typeID, then open this policy to allow us to edit it
        ArrayList<Map> policies = remoteCommands.policyFind(featureName: productName, typeName: policyType, objectName: policyName, productName)
        def epoConnector = remoteCommands.getConnectorService()
        try {
            policies.each {onePolicy ->
                // Open the policy so the edit calls can work
                params.put("langID", "0409") // I think harcoding lang is okay
                params.put("poID", onePolicy.get("objectId").toString())
                params.put("typeID", onePolicy.get("typeId").toString())
                params.put("prodID", onePolicy.get("productId"))
                epoConnector.executeRequest("/PolicyMgmt/PolicySettings.do", "GET", params)

                // Load the policy Pane (this is MCP specific)
                params.clear()
                params.put("OldPaneId", "proxyservers")
                params.put("OldPaneXml", "")
                params.put("NewPaneId", "proxyservers")
                params.put("IsReadOnly", "false")
                response = epoConnector.executePostRequest("/MCPSRVER1000/LoadPaneId.do", params)

                // Setup credentials
                if(customerInfo == null) {
                    params.clear()
                    m_aasdk.Log.Trace("mcpApiCredentialFile=${mcpApiCredentialFile}")
                    params["fileUploadTagName"] = ConfigUtil.getFileParameter(mcpApiCredentialFile)
                    response = epoConnector.executePostRequest("/MCPSRVER1000/ExtractCustomerID.do", params)
                    m_aasdk.Log.Trace("Extract WebSaaS Customer Info got response: ${response}")
                    customerInfo = response.tokenize("\\r\\n").reverse()
                    m_aasdk.Log.Trace("WebSaaS Customer Info [CustomerID, password]: ${customerInfo}")
                }
                // Setup proxy server details
                params.clear()
                def stringWriter = new StringWriter()
                def xml = new groovy.xml.MarkupBuilder(stringWriter)
                xml.mkp.xmlDeclaration(version: "1.0", encoding: "utf-8")
                xml.ProxyServers {
                    name(policyName)
                    description("Created by MIS AASDK pod build code")
                    ProxyServerList {
                        entries {
                            entry {
                                proxyServerAddress("c${customerInfo[0]}.saasprotection.com")
                                proxyPort("8080")
                                http_bool("true")
                                otherProtocols()
                            }
                        }
                    }
                    FastestProxy()
                    ByPassLocalAddresses("true")
                    HttpsDetection()
                    isproxyswitchover()
                    PollingInterval("10")
                }
                params["OldPaneXml"] = stringWriter.toString()
                params["OldPaneId"] = "proxyservers"
                params["NewPaneId"] = "agentconfiguration"
                params.put("IsReadOnly", "false")
                response = epoConnector.executePostRequest("/MCPSRVER1000/LoadPaneId.do", params)

                // Setup agent config
                params.clear()
                stringWriter = new StringWriter()
                xml = new groovy.xml.MarkupBuilder(stringWriter)
                xml.mkp.xmlDeclaration(version: "1.0", encoding: "utf-8")
                xml.AgentConfiguration {
                    name("My Default")
                    description("Created by MIS AASDK pod build code")
                    // Set to always redirect
                    AlwaysRedirectChecked("true")
                    CorpNetworkDetection()
                    ADFilters {
                        entries()
                    }

                    CustomerInfo {
                        CustomerID(customerInfo[0])
                        SharedPassword(customerInfo[1])
                        //verifyPassword()
                    }

                    CorpVPNDetection {
                        entries()
                    }
                    Logging("on")
                    EnableAccessProtection("on")
                    RequestReleaseKey("on")
                }
                params["PaneXml"] = stringWriter.toString()
                params["PaneId"] = "agentconfiguration"
                response = epoConnector.executePostRequest("/MCPSRVER1000/CanSavePolicy.do", params)

                // Final save of policy
                params.clear()
                response = epoConnector.executePostRequest("/MCPSRVER1000/SavePolicy.do", params)
                m_aasdk.Log.Trace("/MCPSRVER1000/SavePolicy.do got response (empty response means success!!): ${response}")
            }

            return true
        } catch (Throwable err) {
            m_aasdk.Log.Warn("Error occured in MCPSRVER1000 setupPolicy")
            m_aasdk.Log.Warn("Output from Throwable error: " + err.getMessage())
        }
        return false
    }
}
