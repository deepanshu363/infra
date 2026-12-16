package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.os.Machine
import com.splunk.Args
import com.splunk.Receiver
import com.splunk.SSLSecurityProtocol
import com.splunk.Service
import com.splunk.HttpService
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper

import java.time.Duration
import java.time.Instant

class SplunkConnector {
    Logger log
    Config config
    String splunkHost = null
    String username = null
    String password = null
    String scheme = null
    int port = -1
    int connectTimeoutMs = 5000
    int readTimeoutMs = 5000
    String cdaIndex = null
    Service splunkService = null
    Instant splunkServiceTS = Instant.now()
    Map<String,String> commonData = [:]
    Args logArgs = [:]

    SplunkConnector(Logger log, Config config) {
        this.log = log
        this.config = config

        try {
            log.Info("Getting Splunk data from CDA Defaults..")
            // Get Splunk server details
            this.splunkHost = Credentials.decodeStuff(config.nullOrValue(config.getAASDKInput('splunk_host'))).toString()
            this.username = Credentials.decodeStuff(config.nullOrValue(config.getAASDKInput('splunk_username'))).toString()
            this.password = Credentials.decodeStuff(config.nullOrValue(config.getAASDKInput('splunk_password'))).toString()
            this.scheme = Credentials.decodeStuff(config.nullOrValue(config.getAASDKInput('splunk_scheme'))).toString()
            this.port = Credentials.decodeStuff(config.nullOrValue(config.getAASDKInput('splunk_port'))).toInteger()
            if(config.getJmsHost().toUpperCase().contains("CDAAPPSTAGE")) {
                this.cdaIndex = Credentials.decodeStuff(config.nullOrValue(config.getAASDKInput('splunk_deploy_index_stage'))).toString()
            } else {
                this.cdaIndex = Credentials.decodeStuff(config.nullOrValue(config.getAASDKInput('splunk_deploy_index'))).toString()
            }
            this.setCommonData()

            // Create Splunk instance
            this.splunkService = this.getSplunkInstance()
        } catch(Exception ex) {
            log.Warn("Did not connect to Splunk server.")
            log.Warn(ex.toString())
        }
    }

    Service getSplunkInstance() {
        /*
            Life of a Splunk token is 60 minutes - so I can either validate the token with every request like ePOConnector does
            TODO: service.getServiceInfo().getServerName(); // throws SplunkException if session invalid
            Or just create a new one if Splunk is called by our code and over 60 minutes have passed
            I chose the later option...
         */
        if(this.splunkService == null || Duration.between(this.splunkServiceTS,Instant.now()) > Duration.ofHours(1)) {
            log.Info("Connecting to Splunk server: "+this.splunkHost)
            try {
                Map<String, Object> connectionArgs = [:]
                connectionArgs.put("host",this.splunkHost)
                connectionArgs.put("port",this.port)
                connectionArgs.put("username",this.username)
                connectionArgs.put("password",this.password)
                connectionArgs.put("scheme",this.scheme)
                connectionArgs.put("connectTimeout",this.connectTimeoutMs)
                connectionArgs.put("readTimeout",this.readTimeoutMs)
                HttpService.setSslSecurityProtocol( SSLSecurityProtocol.TLSv1_2 )
                this.splunkServiceTS = Instant.now()
                this.splunkService = Service.connect(connectionArgs)
            } catch(Exception ex) {
                log.Warn("Exception occured while connecting to Splunk: "+this.splunkHost)
                log.Warn(ex.toString())
                return null
            }
        }
        return this.splunkService
    }

    void setCommonData() {
        // Ser logArgs
        this.logArgs.put("sourcetype","json")
        this.logArgs.put("source",this.config.getController().getName())

        // Set common event data
        this.commonData.put("podType",config.isOnPrem()?"OnPrem":"MVisionEPO")
        this.commonData.put("guid",config.getJobGuid())
        this.commonData.put("podNumber",config.getPodNumber())
        int configNumber = config.getConfigNumber()? config.getConfigNumber().toInteger() : 0
        this.commonData.put("configNumber", configNumber)
    }

    void sendData(Map eventData, String splunkIndex = this.cdaIndex) {
        try {
            Receiver rc = this.getSplunkInstance().getReceiver()
            eventData.putAll(this.commonData)
            this.log.Info("Sending to Splunk: "+eventData.toMapString())
            rc.log(splunkIndex, this.logArgs, new JsonBuilder(eventData).toString())
        } catch(Exception ex) {
            log.Warn("Exception occured while sending deploy-data to Splunk: "+this.splunkHost)
            log.Warn(ex.toString())
        }
    }

    void sendMADataSingleMachine(Map deployData, Machine machineObj, String status="success", String deploymentMessage="No details available", int deploymentTime=0) {
        this.log.Debug("Creating MA data to send to Splunk")
        Map dataToSend = [:]
        boolean toPush = true

        // Populating general data
        dataToSend.put("_time", new Date().format("yyyy-MM-dd HH:mm:ss.SSS"))
        dataToSend.put("_value", 1)
        dataToSend.put("enumName", "APPLAYERDEPLOY")
        dataToSend.put("deployMessage", deploymentMessage)
        dataToSend.put("deployTimeSeconds", deploymentTime.toFloat())

        // Fetching and populating machine information
        String hostname = "unknown"
        String masterVM = "unknown"
        String machineOS = "unknown"
        String bitness = "unknown"
        String machineLanguage = "unknown"
        try {
            hostname = machineObj.name
            masterVM = machineObj.getMachineInfo().masterVM
            machineOS = machineObj.getOSVersion().desc
            bitness = machineObj.getOSBitness()
            machineLanguage = machineObj.getOSLanguage().id
        } catch(Exception ex) {
            log.Warn("Exception occured while pulling data from machine object.")
            log.Warn(ex.toString())
        }
        dataToSend.put("machineName", hostname)
        dataToSend.put("masterVM",masterVM)
        dataToSend.put("machineOS",machineOS)
        dataToSend.put("bitness",bitness)
        dataToSend.put("machineLanguage",machineLanguage)

        // Populating deployment related information
        if(deployData && !deployData.isEmpty()) {
            dataToSend.put("productName", deployData.get("productName"))
            dataToSend.put("productVersion", deployData.get("productVersion"))
            dataToSend.put("packageName", deployData.get("packageName"))
            dataToSend.put("packageVersion", deployData.get("packageVersion"))
            dataToSend.put("metric_name", "aasdk.APPLAYERDEPLOY."+deployData.get("productName")+"."+deployData.get("packageName"))
        } else {
            this.log.Warn("deployData has not been provided.")
            toPush = false
        }

        // Checking result
        if(status=="success" || status=="fail" || status=="timeout") {
            dataToSend.put("result", status)
        } else{
            this.log.Warn("Invalid result provided.")
            toPush = false
        }

        // Pushing data to Splunk
        if(toPush) {
            this.sendData(dataToSend)
        } else {
            this.log.Warn("Install event was not pushed to Splunk due to insufficient data.")
        }
    }

    void sendDeployData(Map deployData, Map deployTimes, String deployMessage, ArrayList<Machine> machineList) {
        this.log.Debug("Creating deploy data to send to Splunk")
        Map dataToSend = [:]
        dataToSend.put("deployMessage", deployMessage)
        dataToSend.put("enumName", "APPLAYERDEPLOY")
        if(deployData && !deployData.isEmpty()) {
            dataToSend.put("productName", deployData.get("productName"))
            dataToSend.put("productVersion", deployData.get("productVersion"))
            dataToSend.put("packageName", deployData.get("packageName"))
            dataToSend.put("packageVersion", deployData.get("packageVersion"))
            deployData.get("systemsAll").each { hostname ->
                dataToSend.put("machineName", hostname)
                String machineOS = "unknown"
                String bitness = "unknown"
                String machineLanguage = "unknown"
                String masterVM = "unknown"
                Machine machineObj
                try{
                    machineObj = machineList.find{machine -> machine.getName().toUpperCase() == hostname.toString().toUpperCase()}
                    masterVM = machineObj.getMachineInfo().masterVM
                    machineOS = machineObj.getOSVersion().desc
                    bitness = machineObj.getOSBitness()
                    machineLanguage = machineObj.getOSLanguage().id
                } catch(Exception ex) {
                    log.Warn("Exception occured while pulling data from machine object.")
                    log.Warn(ex.toString())
                }
                dataToSend.put("machineOS",machineOS)
                dataToSend.put("bitness",bitness)
                dataToSend.put("machineLanguage",machineLanguage)
                dataToSend.put("masterVM",masterVM)
                if(deployData.get("systemsSuccess").contains(hostname)) {
                    dataToSend.put("result", "success")
                } else if(deployData.get("systemsFailed").contains(hostname)) {
                    dataToSend.put("result", "fail")
                } else {
                    dataToSend.put("result", "timeout")
                }
                dataToSend.put("deployTimeSeconds",deployTimes.get(hostname,"0").toFloat())
                dataToSend.put("_time", new Date().format("yyyy-MM-dd HH:mm:ss.SSS"))
                dataToSend.put("_value", 1)
                dataToSend.put("metric_name", "aasdk.APPLAYERDEPLOY."+deployData.get("productName")+"."+deployData.get("packageName"))

                // Push data to Splunk
                this.sendData(dataToSend)
                // output machine level package deployment data
                AppLayerItem ali = config.getAppLayerItemsByArtifactId(dataToSend.get("packageName").toString()).get(0)
                Boolean status = false
                if(dataToSend.get("result") == "success")
                    status = true
                config.addMachineActivity("Package Deploy", deployData.get("timingName") as String, status, machineObj.machineInfo, ali,hostname.toString())
            }
        } else {
            this.log.Warn("Deploy data not available.")
        }
    }


    void sendExtensionData(Map extData) {
        try {
            this.log.Debug("Creating Extension data to send to Splunk")
            Map dataToSend = [:]
            dataToSend.put("enumName", "EXTENSION_CHECKIN")
            dataToSend.put("extensionName", extData.get("extensionName"))
            dataToSend.put("extensionVersion", extData.get("extensionVersion"))
            extData.get("epoMachines").each {epoMach ->
                dataToSend.put("epoName", epoMach.get("epoName"))
                dataToSend.put("machineOS", epoMach.get("machineOS"))
                dataToSend.put("bitness", epoMach.get("bitness"))
                dataToSend.put("machineLanguage", epoMach.get("machineLanguage"))
                dataToSend.put("masterVM", epoMach.get("masterVM"))
                dataToSend.put("checkInTime", epoMach.get("checkInTime"))
                dataToSend.put("result", epoMach.get("result"))
                dataToSend.put("_time", new Date().format("yyyy-MM-dd HH:mm:ss.SSS"))
                dataToSend.put("_value", 1)
                dataToSend.put("metric_name", "aasdk.EXTENSION_CHECKIN.${extData.get("extensionName")}")
                if(config.getJmsHost().toUpperCase().contains("CDAAPPSTAGE")) {
                    this.sendData(dataToSend, "cda_extcheckin_data_stage")
                } else {
                    this.sendData(dataToSend, "cda_extcheckin_data")
                }
            }
        } catch(Exception e){
            this.log.Error("Exception occurred sendExtensionData() in the SplunkConnector class. Exception:  ${e.message}")
        }
    }

    void sendAppServerData(Map appserverData) {
        try {
            this.log.Debug("Creating AppServer data to send to Splunk")
            Map dataToSend = [:]
            dataToSend.put("enumName", "APPSERVER_INSTALL")
            dataToSend.put("appserverName", appserverData.get("appserverName"))
            dataToSend.put("appserverVersion", appserverData.get("appserverVersion"))
            appserverData.get("appserverMachines").each {server ->
                dataToSend.put("serverName", server.get("serverName"))
                dataToSend.put("machineOS", server.get("machineOS"))
                dataToSend.put("bitness", server.get("bitness"))
                dataToSend.put("machineLanguage", server.get("machineLanguage"))
                dataToSend.put("masterVM", server.get("masterVM"))
                dataToSend.put("provisionTime", server.get("provisionTime"))
                dataToSend.put("result", server.get("result"))
                dataToSend.put("_time", new Date().format("yyyy-MM-dd HH:mm:ss.SSS"))
                dataToSend.put("_value", 1)
                dataToSend.put("metric_name", "aasdk.APPSERVER_INSTALL.${appserverData.get("appserverName")}")
                if(config.getJmsHost().toUpperCase().contains("CDAAPPSTAGE")) {
                    this.sendData(dataToSend, "cda_appserver_provision_data_stage")
                } else {
                    this.sendData(dataToSend, "cda_appserver_provision_data")
                }
            }
        } catch(Exception e){
            this.log.Error("Exception occurred sendAppServerData() in the SplunkConnector class. Exception:  ${e.message}")
        }
    }

    void sendApplicationData(Map applicationData) {
        try {
            this.log.Debug("Creating applicaiton install data to send to Splunk")
            Map dataToSend = [:]
            dataToSend.put("enumName", Constants.TIMING_TYPE.APPLICATION_INSTALL.id)
            dataToSend.put("applicationName", applicationData.get("applicationName"))
            dataToSend.put("applicationVersion", applicationData.get("applicationVersion"))
            applicationData.get("applicationMachines").findAll {it != null}.each {mach ->
                dataToSend.put("machineName", mach.get("machineName"))
                dataToSend.put("machineOS", mach.get("machineOS"))
                dataToSend.put("bitness", mach.get("bitness"))
                dataToSend.put("machineLanguage", mach.get("machineLanguage"))
                dataToSend.put("masterVM", mach.get("masterVM"))
                dataToSend.put("appInstallTime", mach.get("appInstallTime"))
                dataToSend.put("result", mach.get("result"))
                dataToSend.put("_time", new Date().format("yyyy-MM-dd HH:mm:ss.SSS"))
                dataToSend.put("_value", 1)
                dataToSend.put("metric_name", "aasdk.${Constants.TIMING_TYPE.APPLICATION_INSTALL.id}.${applicationData.get("applicationName")}")
                if(config.getJmsHost().toUpperCase().contains("CDAAPPSTAGE")) {
                    this.sendData(dataToSend, "cda_application_install_data_stage")
                } else {
                    this.sendData(dataToSend, "cda_application_install_data")
                }
            }
        } catch(Exception e){
            this.log.Error("Exception occurred sendApplicationData() in the SplunkConnector class. Exception:  ${e.message}")
        }
    }
}
