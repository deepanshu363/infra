package com.mcafee.mis.aasdk.app.appservers

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.http.RestClient
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator
import static com.mcafee.mis.aasdk.common.http.ContentType.JSON
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonOutput
import org.apache.http.conn.ConnectTimeoutException

class SIEMServer extends AppServer {

    private Machine m_ePOMachine = null
    private String m_xsrfToken = ""
    private String m_jwtToken = ""
    private String m_ipsid = ""
    //private boolean m_loggedIn = false
    private HashMap<String,Boolean> m_loggedIn = new HashMap<String, Boolean>() // default is false
    private HashMap<String,Boolean> m_firstLogin = new HashMap<String, Boolean>() // default is true, set to false for debugging/dev after first time login creds have changed
    private String m_userName = "NGCP"
    private String m_firstLoginAuth = "security.4u"
    private String m_newLoginAuth = "Welcome2mcafee!"
    private String[] standalone_types = ["SDSM","SAPM","SERC","SELM","SELS","SELMERC","SACE","SETM","SVMETM","SENMELM","SENMELS","SERU","SKID"]

    SIEMServer(Core aasdk, AppLayer appLayer, ArrayList<Machine> theMachine, AppLayerItem ali, boolean bps) {
        super(aasdk, appLayer, theMachine, ali, bps)
        role = Constants.ROLE_TYPE.SIEM
    }

    boolean Install() {
        boolean overallSuccess = true
        String siemType = "SIEM"

        if(m_aasdk.Config.isOnPrem()) {
            String originalIsoPath = appLayerItem.path
            if(appLayerItem.name.toUpperCase() == "SIEM") {
                m_aasdk.Log.Info("Running SIEM Appliance Install() in ${m_aasdk.Config.getPodType()}")

                // Machines to Deploy SIEM server on
                this.machineList.each {
                    m_aasdk.Log.Info("SIEM: Machine name: ${it.name}")
                }

                // Deploy the SIEM Server
                this.machineList.each {oneMachine ->

                    m_aasdk.Log.Info("SIEM: Beginning installation on ${oneMachine.name}")
                    standalone_types.each{
                        if(oneMachine.name.toLowerCase().contains(it.toString().toLowerCase())) {
                            siemType = it.drop(1).toString()
                        }
                    }

                    // Modify SIEM ISO file
                    if(!modifySIEMIso(oneMachine,siemType)) {
                        m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYERDEPLOY, "SIEM: Unable to modify ISO")
                        overallSuccess &= false
                    } else {
                        m_aasdk.Log.Info("SIEM: Beginning to modify ISO for ${oneMachine.name} of type ${siemType}")

                        oneMachine.machineInfo.cpuAllocationLimit = 6000
                        oneMachine.machineInfo.memAllocationLimit = 16000

                        // add a serial port device to vm. This device may not be used but is needed
                        // to avoid a frequent 's1' error on the console which also affects performance
                        //oneMachine.machineInfo.serialPortDevice = Constants.SERIAL_PORT_TYPE.PIPE

                        m_aasdk.Log.Info("SIEM: Beginning to install from ISO")
                        //overallSuccess &= doCommonOnPremAppServerProvision(2)
                        overallSuccess &= doCommonOnPremAppServerProvision(oneMachine)

                        if (overallSuccess) {
                            if(!oneMachine.getProvision().waitForGuestOperationsReady(300)) {
                                m_aasdk.Log.Error("SIEM: failed waiting for guest operation to be ready")
                                overallSuccess &= false
                            }
                        } else {
                            m_aasdk.Log.Error("SIEM: failed to provision and install server software")
                        }

                        // Set ISO path back to normal and delete modified ISO
                        String modifiedISOPath = appLayerItem.path
                        appLayerItem.path = originalIsoPath
                        Machine controllerMach = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER).get(0)
                        if(controllerMach.deleteFile(modifiedISOPath)) {
                            m_aasdk.Log.Info("SIEM: Modified ISO file deleted... "+modifiedISOPath)
                        } else {
                            m_aasdk.Log.Warn("SIEM: Modified ISO file deletion failed. You could run out of space on the controller machine if there are too many of these files... "+modifiedISOPath)
                        }
                    }
                }
            }

            if(!overallSuccess) {
                m_aasdk.Log.Error("SIEM: failed to install server")
                addMachineListToFailedMachines()
            }
        } else {
            m_aasdk.Log.Warn("SIEM: Skipping Server Install, not needed in this environment ${m_aasdk.Config.getPodType()}")
        }
        m_aasdk.Log.Info("SIEM Install: ${overallSuccess}")
        return overallSuccess
    }

    boolean doConfigure() {
        boolean overallSuccess = true

        // Set login values
        this.machineList.each {oneMachine ->
            m_loggedIn.put(oneMachine.getName(),false)
            m_firstLogin.put(oneMachine.getName(),true)
        }

        m_aasdk.Log.Info("SIEM: Starting server configurations")

        if(m_aasdk.Config.isOnPrem()) {
            if(appLayerItem.name.toUpperCase() == "SIEM") {
                this.machineList.each {oneMachine ->

                    String siemType = "SIEM"
                    standalone_types.each{
                        if(oneMachine.name.toLowerCase().contains(it.toString().toLowerCase())) {
                            siemType = it.drop(1).toString()
                        }
                    }
                    m_aasdk.Log.Info("SIEM Type: "+siemType)

                    // TODO: ENMELM, ENMELS and ETM should also be UI Configurable...
                    // String[] uiConfigurable = ["SIEM","ETM","ENMELS","ENMELM"]
                    String[] uiConfigurable = ["SIEM"]
                    if(!uiConfigurable.contains(siemType)) {
                        m_aasdk.Log.Info("Skipping doConfigure() for machine: "+oneMachine.name.toString())
                    } else {
                        String timingName = "ConfigureAppServer ${appLayerItem.name} ${oneMachine.machineInfo.masterVM} ${oneMachine.machineInfo.osLanguage.getId()} ${appLayerItem.artifactId} ${appLayerItem.artifactVBP}"
                        try {
                            m_aasdk.Log.StartTiming(timingName)
                            overallSuccess &= configureSIEMServer(oneMachine)
                            if(!overallSuccess) {
                                m_aasdk.Log.Error("SIEM: failed to configure server on ${oneMachine.name}")
                                addMachineListToFailedMachines()
                            }
                        } catch(Exception e){
                            m_aasdk.Log.Error("Exception occured in SIEMServer configuration. Message: ${e.message}", e)
                            overallSuccess = false
                        } finally {
                            m_aasdk.Log.StopTiming(timingName)
                            m_aasdk.Config.addMachineActivity("ConfigureAppServer", timingName, overallSuccess, oneMachine.machineInfo, appLayerItem)
                        }
                    }
                }
            }
        } else {
            m_aasdk.Log.Warn("SIEM: Only OnPrem installation is supported. Skipping SIEM configuration on ${oneMachine.name}.")
        }

        m_aasdk.Log.Info("SIEM: Finished server configurations")

        return overallSuccess
    }

    boolean Validate() {

        m_aasdk.Log.Info("SIEM: Starting server validations")

        this.machineList.each {
            appLayer.getAppLayerItemsForMachine(it).each {
                if(it.artifactId != "AllInOneIso") {
                    addMachineListToFailedMachines()
                    return false
                }
            }
        }

        m_aasdk.Log.Info("SIEM: Succesfully validatied server deployment")

        return true
    }

    private boolean configureSIEMServer(Machine targetMachine){
        boolean overallSuccess = false
        boolean epoIntegration = false

        // Set ePOIntegration to true only when POD has an ePO
        if(!appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).isEmpty()) {
            epoIntegration = true
            m_ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO).get(0)
        }
        // the key search is case-insensitive
        String userParam = m_aasdk.Config.getUserParamItem("SKIP-SIEM-EPO-Integration").toString()
        if ( userParam != null && userParam.toUpperCase().equals("TRUE")) {
            epoIntegration = false
        }

        m_aasdk.Log.Info("SIEM: configureSIEMServer() Starting server configuration for host: ${targetMachine}")

        Credential siemCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.SIEM)
        m_userName = siemCreds.getUsername()
        m_firstLoginAuth = siemCreds.getRootPassword()
        m_newLoginAuth = siemCreds.getPassword()

        String ipAddr = targetMachine.getIPAddress(true)

        try {
            if (isAppServerReady(targetMachine, ipAddr)) {
                loginAPI(targetMachine, ipAddr)

                if(m_loggedIn.get(targetMachine.getName())) {
                    if(changeLoginCredsAPI(targetMachine, ipAddr)) {
                        if(disableFipsAPI(targetMachine, ipAddr)) {
                            if(configureTimeZoneAPI(targetMachine, ipAddr)) {
                                if (epoIntegration) {
                                    if(integrateWithEPOAPI(targetMachine, ipAddr)) {
                                        if(updateThirdPartyConfigsAPI(targetMachine, ipAddr)) {
                                            if(updateGlobalConfigsAPI(targetMachine, ipAddr)) {
                                                if(plcyRollPolicyAPI(targetMachine, ipAddr)) {
                                                    overallSuccess = true
                                                } else {
                                                    m_aasdk.Log.Error("SIEM: configureSIEMServer(): plcyRollPolicyAPI() returned false")
                                                }
                                            } else {
                                                m_aasdk.Log.Error("SIEM: configureSIEMServer(): updateGlobalConfigsAPI() returned false")
                                            }
                                        } else {
                                            m_aasdk.Log.Error("SIEM: configureSIEMServer(): updateThirdPartyConfigsAPI() returned false")
                                        }
                                    } else {
                                        m_aasdk.Log.Error("SIEM: configureSIEMServer(): integrateWithEPOAPI() returned false")
                                    }
                                } else {
                                    overallSuccess = true
                                }
                            } else {
                                m_aasdk.Log.Error("SIEM: configureSIEMServer(): configureTimeZoneAPI() returned false")
                            }
                        } else {
                            m_aasdk.Log.Error("SIEM: configureSIEMServer(): disableFipsAPI() returned false")
                        }
                    } else {
                        m_aasdk.Log.Error("SIEM: configureSIEMServer(): changeLoginCredsAPI() returned false")
                    }
                } else {
                    m_aasdk.Log.Error("SIEM: configureSIEMServer(): m_loggedIn is false")
                }
            } else {
                m_aasdk.Log.Error("SIEM: configureSIEMServer(): isAppServerReady() returned false")
            }
        } catch (ex) {
            m_aasdk.Log.Error("SIEM: configureSIEMServer() Failed! Exception: ${ex}")
            throw ex
        } finally {
            m_aasdk.Log.Info("SIEM: configureSIEMServer() Finally! Wrapping up...")
            logoutAPI(targetMachine, ipAddr)
        }

        return overallSuccess
    }

    private String percentEncodeString(def stringToEncode){

        // Reserved char:         sp     !     *     "     '     (     )     ;     :     @     &     =     +     $     .     /     ?     %     [     ]     #     ,
        def reservedCaracters = [32:1, 33:1, 42:1, 34:1, 39:1, 40:1, 41:1, 59:1, 58:1, 64:1, 38:1, 61:1, 43:1, 36:1, 46:1, 47:1, 63:1, 37:1, 91:1, 93:1, 35:1, 44:1]

        def encoded =  stringToEncode.collect { letter ->
            reservedCaracters[(int)letter] ? "%" +Integer.toHexString((int)letter).toString().toUpperCase() : letter
        }
        return encoded.join("").toString()
    }

    private Map percentDecodeToMapRequest(String aUrlEncodedStr) {
        def result = [:]
        def decode = {URLDecoder.decode(it,"UTF-8")}
        def ampSplit = aUrlEncodedStr.split("%13%14")
        ampSplit.each {
            def eqSplit = it.split("%13")
            if (eqSplit.size() > 1) {
//                result[decode(eqSplit[0])] = decode(eqSplit[1])
                result[decode(eqSplit[0])] = eqSplit[1]
            } else {
                result[decode(eqSplit[0])] = null
            }
        }
        return result
    }

    private Map percentDecodeToMapResponse(String aUrlEncodedStr) {
        def result = [:]
        def decode = {URLDecoder.decode(it,"UTF-8")}
        def ampSplit = aUrlEncodedStr.split("\u0013\u0014")
        ampSplit.each {
            def eqSplit = it.split("\u0013")
            if (eqSplit.size() > 1) {
//                result[decode(eqSplit[0])] = decode(eqSplit[1])
                result[decode(eqSplit[0])] = eqSplit[1]
            } else {
                result[decode(eqSplit[0])] = null
            }
        }
        return result
    }

    private boolean isAppServerReady(Machine targetMachine, String ipAddr) {
        boolean overallSuccess = false
        boolean ready = false
        m_aasdk.Log.Info("SIEM: isAppServerReady() starting for host: ${targetMachine}")

        String siemType = "SIEM"
        standalone_types.each{
            if(targetMachine.name.toLowerCase().contains(it.toString().toLowerCase())) {
                siemType = it.drop(1).toString()
            }
        }

        // This method checks if app server is ready for API calls after vm startup.
        // It tries to login with an invalid user. The server will respond with exceptions until it's ready at which time
        // it responds as user is unauthorized. This indicates that it's ready for API calls. Weird but that how it works!

        String cmd = "/esm/login"
        String path = "/rs" + cmd

        Map query = [:]
        Map payload = ["username": "foobar".bytes.encodeBase64().toString(),
                       "password": "baz".bytes.encodeBase64().toString(),
                       "locale": "en_US"
        ]

        HttpResponseDecorator response

        int sleepTime = 30 //in seconds
        long currTime = new Date().getTime()
        long endTime = currTime + (30*60*1000) // converted to ms

        while( !ready && (currTime < endTime)) {
            try {
                RestClient restClient = new RestClient('https://' + ipAddr, true)

                restClient.handler.failure = {resp, reader ->
                    m_aasdk.Log.Warn("SIEM: isAppServerReady() Got http status=${resp.statusLine}, content=${reader.text}")

                    if ( resp.getStatus() == 401) {
                        ready = true
                        m_aasdk.Log.Info("SIEM: isAppServerReady() Success! request with invalid user generated failure as expected, signaling app server is ready for API calls!")
                    }
                }

                m_aasdk.Log.Info("SIEM: isAppServerReady() post request: ${payload} to ${restClient.getUri()}${path}")

                response = restClient.post(contentType: JSON, path: path, query: query, body: JsonOutput.toJson(payload))
                if(response != null)  {
                    m_aasdk.Log.Trace("SIEM: isAppServerReady() Got response! httpStatus=${response.statusLine}, content=${response.getData()}")
                }
            } catch(ex) {
                m_aasdk.Log.Warn("SIEM: isAppServerReady): ex.msg:${ex.getMessage()}")

                if(ex instanceof ConnectTimeoutException) {
                    m_aasdk.Log.Warn("SIEM: isAppServerReady): ConnectTimeoutException")
                } else if(ex instanceof ConnectException) {
                    m_aasdk.Log.Warn("SIEM: isAppServerReady): ConnectException")
                    if(ex.getMessage().toUpperCase().contains("CONNECTION REFUSED")) {
                        m_aasdk.Log.Warn("SIEM: isAppServerReady): Exception! Connection Refused!")
                    }
                } else {
                    m_aasdk.Log.Error("SIEM: isAppServerReady() - Exception logging into https at path=${path}, ex.msg:${ex.getMessage()}")
                    m_aasdk.Log.Error(ex.getStackTrace())
                }
            } finally {
                if(!ready) {
                    m_aasdk.Log.Warn("SIEM: isAppServerReady() try again!")
                    Thread.sleep(sleepTime * 1000)
                    currTime = new Date().getTime()
                }
            }
        }

        if(!ready) {
            m_aasdk.Log.Error("SIEM: isAppServerReady() Failed!, timed out!")
        }

        return(ready)
    }

    private boolean loginAPI(Machine targetMachine, String ipAddr){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: loginAPI() starting for host: ${targetMachine}")

        String siemType = "SIEM"
        standalone_types.each{
            if(targetMachine.name.toLowerCase().contains(it.toString().toLowerCase())) {
                siemType = it.drop(1).toString()
            }
        }

        String cmd = "/esm/login"
        String path = "/rs" + cmd

        String pass = "${m_firstLoginAuth}"
        if (!m_firstLogin.get(targetMachine.getName())) {
            pass = "${m_newLoginAuth}"
        }
        m_aasdk.Log.Info("SIEM: loginAPI() Pass: ${pass}...")

        Map query = [:]
        Map payload = ["username": m_userName.bytes.encodeBase64().toString(),
                       "password": "${pass}".bytes.encodeBase64().toString(),
                       "locale": "en_US"
        ]

        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: loginAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: loginAPI() post request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.post(contentType: JSON, path: path, query: query, body: JsonOutput.toJson(payload))
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: loginAPI() Success! got httpStatus=${response.statusLine}, content=${response.getData()}")

                if (response.getStatus() == 201) {
                    m_xsrfToken = response.getHeaders().getAt("Xsrf-Token").value
                    String cookie = response.getHeaders().getAt("Set-Cookie").value
                    m_jwtToken = cookie.split(';').first()
                    m_loggedIn.replace(targetMachine.getName(), true)
                    overallSuccess = true
                }
            } else {
                m_aasdk.Log.Error("SIEM: loginAPI() Failed! got no response!")
            }
        } catch (ex) {
            if(ex instanceof NullPointerException) {
                m_aasdk.Log.Error("SIEM: loginAPI(): NullPointerException, Most likely missing headers from response.")
            }
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("SIEM: loginAPI(): ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: logingAPI() - getRestResponse() Exception logging into https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }
        m_aasdk.Log.Info("SIEM Login: ${overallSuccess}")
        return overallSuccess
    }

    private boolean keepAliveAPI(Machine targetMachine, String ipAddr){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: keepAliveAPI() starting for host: ${targetMachine}")

        String cmd = "/users/session/keep-alive"
        String path = "/rs/v1" + cmd

        Map headers = ["content-type" : "application/json",
                       "accept" : "application/json",
                       "cache_control" : "no-cache",
                       "pragma" : "no-cache",
                       "accept_encoding" : "gzip, deflate, sdch, br",
                       "accept_language" : "en-US,en;q=0.8",
                       "X-Xsrf-Token": "${m_xsrfToken}",
                       "cookie" : "${m_jwtToken}"
        ]

        Map query = [:]
        Map payload = [:]

        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)
            restClient.setHeaders(headers)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: sendKeppAliveAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: keepAliveAPI() put request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.put(contentType: JSON, path: path, query: query, body: JsonOutput.toJson(payload), headers: headers)
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: keepAliveAPI() Success! got httpStatus=${response.statusLine}, content=${response.getData()}")

                if (response.getStatus() == 204) {
                    m_xsrfToken = response.getHeaders().getAt("Xsrf-Token").value
                    m_aasdk.Log.Info("SIEM: keepAliveAPI() Success! sent keep-alive")
                    overallSuccess = true
                } else {
                    m_aasdk.Log.Warn("SIEM: keepAliveAPI() Unexpected result - sent keep-alive")
                }
            } else {
                m_aasdk.Log.Error("SIEM: keepAliveAPI() Failed! got no response!")
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("keppAliveAPI() ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: keepAliveAPI() Exception setting fips mode, https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }

        return overallSuccess
    }

    private boolean changeLoginCredsAPI(Machine targetMachine, String ipAddr){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: changeLoginCreds() starting for host: ${targetMachine}")

        String path = "/ess"

        Map headers = ["content-type"   : "application/x-www-form-urlencoded",
                       "accept"         : "*/*",
                       "accept_encoding": "gzip, deflate, br",
                       "accept_language": "en-US,en;q=0.8",
                       "connection"     : "keep-alive",
                       "X-Xsrf-Token"   : m_xsrfToken,
                       "cookie" : m_jwtToken
        ]

        Map query = [:]
        String payload = "Request=API%13USER%5FMODIFYUSER%13%14SPWD%13OLDPASS%13%14USERID%131%13%14USERNAME%13APIUSER%13%14ALIAS%13%13%14PASSWORD%13NEWPASS%13%14"
        payload = payload.replace("APIUSER", m_userName)
        payload = payload.replace("OLDPASS", percentEncodeString(m_firstLoginAuth))
        payload = payload.replace("NEWPASS", percentEncodeString(m_newLoginAuth))

        String contentType = "application/x-www-form-urlencoded"

        String reqEncoded = URLEncoder.encode("${payload.toString()}", "UTF-8")
        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)
            restClient.setHeaders(headers)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: changeLoginCredsAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: changeLoginCredsAPI() post request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.post(contentType: "${contentType}", path: path, query: query, body: payload)
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: changeLoginCredsAPI() Success! got httpStatus=${response.statusLine}, content=${response.getData()}")

                String encodedRes = response.getData().getAt("Response")

                if (response.getStatus() == 200) {
                    // reponse example: Response=EC%130%13%14DCHNG%13F%13%14
                    Map mRes = percentDecodeToMapResponse(encodedRes)
                    if (mRes.getAt("EC")?.equals("0")) {
                        m_aasdk.Log.Info("SIEM: changeLoginCredsAPI() Success! Changing creds - Response = ${encodedRes}")
                        m_firstLogin.replace(targetMachine.getName(), false)
                        overallSuccess = true
                    }
                } else {
                    m_aasdk.Log.Warn("SIEM: changeLoginCredsAPI() Unexpected result - Changing creds - Response = ${encodedRes}")
                }
            } else {
                m_aasdk.Log.Error("SIEM: changeLoginCredsAPI() Failed! got no response!")
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("SIEM: changeLoginCredsAPI() getRestResponse() ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: changeLoginCredsAPI(), getRestResponse() Exception! https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }

        return overallSuccess
    }

    private boolean disableFipsAPI(Machine targetMachine, String ipAddr){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: disableFipsAPI() starting for host: ${targetMachine}")

        String jobId
        String path = "/ess"

        Map headers = ["content-type"   : "application/x-www-form-urlencoded",
                       "accept"         : "*/*",
                       "accept_encoding": "gzip, deflate, br",
                       "accept_language": "en-US,en;q=0.8",
                       "connection"     : "keep-alive",
                       "X-Xsrf-Token"   : m_xsrfToken,
                       "cookie" : m_jwtToken
        ]

        Map query = [:]
        String payload = "Request=API%13SYS%5FSETFIPSMODE%13%14FIPS%130%13%14"

        String contentType = "application/x-www-form-urlencoded"

        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)
            restClient.setHeaders(headers)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: disableFipsAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: disableFipsAPI() post request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.post(contentType: "${contentType}", path: path, query: query, body: payload)
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: disableFipsAPI() setting fips mode, got httpStatus=${response.statusLine}, content=${response.getData()}")

                String encodedRes = response.getData().getAt("Response")

                if (response.getStatus() == 200) {
                    m_aasdk.Log.Info("SIEM: disableFipsAPI() Success in sending request! Response = ${encodedRes}")

                    // response example expected: Response=EC%130%13%14JID%13569%13%14DCHNG%13F%13%14
                    // response example actual:Response=EC\u00130\u0013\u0014DCHNG\u0013F

                    Map mRes = percentDecodeToMapResponse(encodedRes)

                    // fips api call in v11.3.0 returns result right away without a job id, but newer versions
                    // return a job id that we need to wait for it to finish
                    if ( getVersionNum() < 1132) {
                        if (mRes.getAt("EC")?.equals("0") &&
                                !mRes.getAt("CID")?.equals(null)) {
                            overallSuccess = true
                            m_aasdk.Log.Info("SIEM: disableFipsAPI() Job finished successfully")
                        } else {
                            m_aasdk.Log.Error("SIEM: disableFipsAPI() Failed! response not expected!")
                        }
                    } else {
                        if(mRes.getAt("EC")?.equals("0")) {
                            jobId = mRes.getAt("JID")
                        }

                        m_aasdk.Log.Info("SIEM: disableFipsAPI() Waiting for job to complete")

                        boolean done = false
                        boolean ret = false
                        String resStatus = null

                        int sleepTime = 30 //in seconds
                        long currTime = new Date().getTime()
                        long endTime = currTime + (60 * 60 * 1000) // 30 minutes, converted to ms

                        while(!done && (currTime < endTime)) {

                            (ret, resStatus) = getJobStatusAPI(targetMachine, ipAddr, jobId)
                            if(ret && resStatus) {
                                // while processing: Response=EC%130%13%14JEC%130%13%14JS%130%13%14RESP%13Processing%13%14ACTION%13104%13%14
                                // on completion: Response=EC%130%13%14JEC%130%13%14JS%131%13%14RESP%13CID=E98EEAA5-60B1-46F4-B781-A50412CEDCA5%13%14ACTION%13403%13%14
                                Map mResponse = percentDecodeToMapResponse(resStatus)
                                // ideally we would want to check all of these but v11.3.0 only returns EC and RESP=CID and some v11.4 builds
                                // return JEC!=0. Checking EC and RESP only doesn't mean fips command was fully exectued but the even if not, it won't
                                // prevent the node from being functional
                                if(mResponse.getAt("EC")?.equals("0") &&
//                                 mResponse.getAt("JEC")?.equals("0") &&
//                                !mResponse.getAt("JS")?.equals("0") &&
                                        mResponse.getAt("RESP")?.toString()?.contains("CID=")) {

                                    done = true
                                    overallSuccess = true
                                    m_aasdk.Log.Info("SIEM: disableFipsAPI() Job finished successfully")
                                }
                            }
                            if(!done) {
                                m_aasdk.Log.Warn("SIEM: disableFipsAPI() Job is still processing, Response = ${resStatus}")

                                keepAliveAPI(targetMachine, ipAddr)

                                Thread.sleep(sleepTime * 1000)
                                currTime = new Date().getTime()
                            }
                        }

                        if(!done) {
                            m_aasdk.Log.Warn("SIEM: disableFipsAPI() Failed! timed out!")
                        }
                    }
                } else {
                    m_aasdk.Log.Warn("SIEM: disableFipsAPI() Unexpected result - Response = ${encodedRes}")
                }
            } else {
                m_aasdk.Log.Error("SIEM: disableFipsAPI() Failed! got no response!")
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("Helper.disableFipsAPI() ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: getRestResponse() Exception setting fips mode, https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }

        return overallSuccess
    }

    private boolean integrateWithEPOAPI(Machine targetMachine, String ipAddr){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: integrateWithEPOAPI() starting for host: ${targetMachine}")

        String jobId
        String path = "/ess"

        Map headers = ["content-type"   : "application/x-www-form-urlencoded",
                       "accept"         : "*/*",
                       "accept_encoding": "gzip, deflate, br",
                       "accept_language": "en-US,en;q=0.8",
                       "connection"     : "keep-alive",
                       "X-Xsrf-Token"   : m_xsrfToken,
                       "cookie" : m_jwtToken
        ]

        Map query = [:]

        String payload = "Request=API%13DEP%5FADDEDITDEPENDENTDEVICE%13%14FID%131%13%14IPSID%130%13%14NAME%13EPONAME%13%14DTYPE%1319%13%14RECID%13144116287587483648%13%14UNAME%13DBUSER%13%14PWD%13DBPASS%13%14IPADDR%13DBIPADDR%13%14PORT%131433%13%14NS%139%13%14ITEMS%13dbname%11epo%5FEPONAME%11%12api%5Fipaddress%11EPOIPADDR%11%12api%5Fport%118443%11%12api%5Fuserid%11MFSUSER%11%12api%5Fpassword%11MFSPASS%11%12api%5Fauthtype%110%11%12wake%5Fup%5Fport%118081%11%12dxl%111%11%12assetPriority%111%11%12%13%14"
        Map tmp = percentDecodeToMapRequest(payload.minus("Request="))

        Machine ePOMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.EPO)[0]
        String epoIpAddr = percentEncodeString(ePOMachine.getIPAddress(true))
        Machine dbMachine = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DATABASE)[0]
        String dbIpAddr = percentEncodeString(dbMachine.getIPAddress(true))
        Credential databaseCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
        Credential mfsCreds = m_aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.MFS)

        payload = payload.replace("EPONAME", ePOMachine.name)
        payload = payload.replace("EPOIPADDR", epoIpAddr)
        payload = payload.replace("DBUSER", databaseCreds.username)
        payload = payload.replace("DBPASS", percentEncodeString(databaseCreds.password))
        payload = payload.replace("DBIPADDR", dbIpAddr)
        payload = payload.replace("MFSUSER", mfsCreds.username)
        payload = payload.replace("MFSPASS", percentEncodeString(mfsCreds.password))
        tmp = percentDecodeToMapRequest(payload.minus("Request="))

        String contentType = "application/x-www-form-urlencoded"

//        payload in json format looks like this:
//        Map payload = ["API": "DEP_ADDEDITDEPENDENTDEVICE",
//                       "FID": 0,
//                       "IPSID": 0,
//                       "NAME": "replace with EPO VM NAME",
//                       "DTYPE": 19,
//                       "RECID": 144116287587483648,
//                       "UNAME": "replace with db username",
//                       "PWD": "replace with db password",
//                       "IPADDR": "replace with db ipaddress",
//                       "PORT": 1433,
//                       "NS": 9,
//                       "ITEMS: "api_ipaddress#{DC1}replace with epo ipaddress#{DC1 + DC2}" +
//                               "api_port#{DC1}8443#{DC1 + DC2}" +
//                               "api_userid#{DC1}admin#{DC1 + DC2}" +
//                               "api_password#{DC1}mcst#{DC1 + DC2}" +
//                               "dbname#{DC1}EPO_1EYEPO#{DC1 + DC2}" +
//                               "wake_up_port#{DC1}8081#{DC1 + DC2}" +
//                               "api_authtype#{DC1}0#{DC1 + DC2}" +
//                               "dxl#{DC1}1#{DC1 + DC2}" +
//                               "assetPriority#{DC1}1#{DC1 + DC2}" +
//                               ""
//                      ]

        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)
            restClient.setHeaders(headers)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: integrateWithEPOAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: integrateWithEPOAPI() post request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.post(contentType: "${contentType}", path: path, query: query, body: payload)
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: integrateWithEPOAPI() integrating with EPO, got httpStatus=${response.statusLine}, content=${response.getData()}")

                String encodedRes = response.getData().getAt("Response")

                if (response.getStatus() == 200) {
                    Map mRes = percentDecodeToMapResponse(encodedRes)
                    if (mRes.getAt("EC")?.equals("0")) {
                        jobId = mRes.getAt("JID")
                        m_ipsid = mRes.getAt("IPSID")
                    }

                    m_aasdk.Log.Info("SIEM: integrateWithEPOAPI() Success in sending request! Response = ${encodedRes}")
                    m_aasdk.Log.Info("SIEM: integrateWithEPOAPI() Waiting for job to complete")

                    boolean done = false
                    boolean ret = false
                    String resStatus = null

                    int sleepTime = 5 //in seconds
                    long currTime = new Date().getTime()
                    long endTime = currTime + (40*60*1000) // 30 minutes, converted to ms

                    while( !done && (currTime < endTime)) {

                        (ret, resStatus) = getJobStatusAPI(targetMachine, ipAddr, jobId)
                        if (ret && resStatus) {
                            // Response=EC%130%13%14IPSID%13144117387099111424%13%14JID%13698%13%14
                            Map mResponse = percentDecodeToMapResponse(resStatus)
                            if ( mResponse.getAt("EC")?.equals("0") &&
                                    mResponse.getAt("JEC")?.equals("0") &&
                                    !mResponse.getAt("JS")?.equals("0")) {

                                done = true
                                overallSuccess = true
                                m_aasdk.Log.Info("SIEM: integrateWithEPOAPI() Job finished successfully")
                            }
                        }
                        if (!done) {
                            m_aasdk.Log.Warn("SIEM: integrateWithEPOAPI() Job is still processing, Response = ${resStatus}")

                            keepAliveAPI(targetMachine, ipAddr)

                            Thread.sleep(sleepTime * 1000)
                            currTime = new Date().getTime()
                        }
                    }

                    if (!done) {
                        m_aasdk.Log.Warn("SIEM: integrateWithEPOAPI() Failed! timed out!")
                    }

                } else {
                    m_aasdk.Log.Warn("SIEM: integrateWithEPOAPI() Unexpected result - Response = ${encodedRes}")
                }
            } else {
                m_aasdk.Log.Error("SIEM: integrateWithEPOAPI() Failed! got no response!")
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("SIEM: integrateWithEPOAPI() ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: integrateWithEPOAPI(), getRestResponse() Exception with EPO integration, https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }

        return overallSuccess
    }

    private boolean updateGlobalConfigsAPI(Machine targetMachine, String ipAddr){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: updateGlobalConfigsAPI() starting for host: ${targetMachine}")

        String jobId
        String path = "/ess"

        Map headers = ["content-type"   : "application/x-www-form-urlencoded",
                       "accept"         : "*/*",
                       "accept_encoding": "gzip, deflate, br",
                       "accept_language": "en-US,en;q=0.8",
                       "connection"     : "keep-alive",
                       "X-Xsrf-Token"   : m_xsrfToken,
                       "cookie" : m_jwtToken
        ]

        Map query = [:]
        String payload = "Request=API%13MISC%5FSUBMITJOB%13%14IPSID%13144116287587483648%13%14JOC%13126%13%14PARAMS%13%13%14"

        String contentType = "application/x-www-form-urlencoded"

        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)
            restClient.setHeaders(headers)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: updateGlobalConfigsAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: updateGlobalConfigsAPI() post request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.post(contentType: "${contentType}", path: path, query: query, body: payload)
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: updateGlobalConfigsAPI() integrating with EPO, got httpStatus=${response.statusLine}, content=${response.getData()}")

                String encodedRes = response.getData().getAt("Response")

                if (response.getStatus() == 200) {
                    Map mRes = percentDecodeToMapResponse(encodedRes)
                    if (mRes.getAt("EC")?.equals("0")) {
                        jobId = mRes.getAt("JID")
                    }

                    m_aasdk.Log.Info("SIEM: updateGlobalConfigsAPI() Success in sending request! Response = ${encodedRes}")
                    m_aasdk.Log.Info("SIEM: updateGlobalConfigsAPI() Waiting for job to complete")

                    boolean done = false
                    boolean ret = false
                    String resStatus = null

                    int sleepTime = 5 //in seconds
                    long currTime = new Date().getTime()
                    long endTime = currTime + (40*60*1000) // 30 minutes, converted to ms

                    while( !done && (currTime < endTime)) {

                        (ret, resStatus) = getJobStatusAPI(targetMachine, ipAddr, jobId)
                        if (ret && resStatus) {
                            // Response=EC%130%13%14IPSID%13144117387099111424%13%14JID%13698%13%14
                            Map mResponse = percentDecodeToMapResponse(resStatus)
                            if ( mResponse.getAt("EC")?.equals("0") &&
                                    mResponse.getAt("JEC")?.equals("0") &&
                                    !mResponse.getAt("JS")?.equals("0")) {

                                done = true
                                overallSuccess = true
                                m_aasdk.Log.Info("SIEM: updateGlobalConfigsAPI() Job finished successfully")
                            }
                        }
                        if (!done) {
                            m_aasdk.Log.Warn("SIEM: updateGlobalConfigsAPI() Job is still processing, Response = ${resStatus}")

                            keepAliveAPI(targetMachine, ipAddr)

                            Thread.sleep(sleepTime * 1000)
                            currTime = new Date().getTime()
                        }
                    }

                    if (!done) {
                        m_aasdk.Log.Warn("SIEM: updateGlobalConfigsAPI() Failed! timed out!")
                    }

                } else {
                    m_aasdk.Log.Warn("SIEM: updateGlobalConfigsAPI() Unexpected result - Response = ${encodedRes}")
                }
            } else {
                m_aasdk.Log.Error("SIEM: updateGlobalConfigsAPI() Failed! got no response!")
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("SIEM: updateGlobalConfigsAPI() ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: updateGlobalConfigsAPI(), getRestResponse() Exception! https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }

        return overallSuccess
    }

    private boolean updateThirdPartyConfigsAPI(Machine targetMachine, String ipAddr){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: updateThirdPartyConfigsAPI() starting for host: ${targetMachine}")

        String jobId
        String path = "/ess"

        Map headers = ["content-type"   : "application/x-www-form-urlencoded",
                       "accept"         : "*/*",
                       "accept_encoding": "gzip, deflate, br",
                       "accept_language": "en-US,en;q=0.8",
                       "connection"     : "keep-alive",
                       "X-Xsrf-Token"   : m_xsrfToken,
                       "cookie" : m_jwtToken
        ]

        Map query = [:]
        String payload = "Request=API%13MISC%5FSUBMITJOB%13%14IPSID%13144116287587483648%13%14JOC%13128%13%14PARAMS%13RunOnAllNodes%3DT%13%14"

        String contentType = "application/x-www-form-urlencoded"

        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)
            restClient.setHeaders(headers)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: updateThirdPartyConfigsAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: updateThirdPartyConfigsAPI() post request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.post(contentType: "${contentType}", path: path, query: query, body: payload)
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: updateThirdPartyConfigsAPI() integrating with EPO, got httpStatus=${response.statusLine}, content=${response.getData()}")

                String encodedRes = response.getData().getAt("Response")

                if (response.getStatus() == 200) {
                    Map mRes = percentDecodeToMapResponse(encodedRes)
                    if (mRes.getAt("EC")?.equals("0")) {
                        jobId = mRes.getAt("JID")
                    }

                    m_aasdk.Log.Info("SIEM: updateThirdPartyConfigsAPI() Success in sending request! Response = ${encodedRes}")
                    m_aasdk.Log.Info("SIEM: updateThirdPartyConfigsAPI() Waiting for job to complete")

                    boolean done = false
                    boolean ret = false
                    String resStatus = null

                    int sleepTime = 5 //in seconds
                    long currTime = new Date().getTime()
                    long endTime = currTime + (40*60*1000) // 30 minutes, converted to ms

                    while( !done && (currTime < endTime)) {

                        (ret, resStatus) = getJobStatusAPI(targetMachine, ipAddr, jobId)
                        if (ret && resStatus) {
                            // Response=EC%130%13%14IPSID%13144117387099111424%13%14JID%13698%13%14
                            Map mResponse = percentDecodeToMapResponse(resStatus)
                            if ( mResponse.getAt("EC")?.equals("0") &&
                                    mResponse.getAt("JEC")?.equals("0") &&
                                    !mResponse.getAt("JS")?.equals("0")) {

                                done = true
                                overallSuccess = true
                                m_aasdk.Log.Info("SIEM: updateThirdPartyConfigsAPI() Job finished successfully")
                            }
                        }
                        if (!done) {
                            m_aasdk.Log.Warn("SIEM: updateThirdPartyConfigsAPI() Job is still processing, Response = ${resStatus}")

                            keepAliveAPI(targetMachine, ipAddr)

                            Thread.sleep(sleepTime * 1000)
                            currTime = new Date().getTime()
                        }
                    }

                    if (!done) {
                        m_aasdk.Log.Warn("SIEM: updateThirdPartyConfigsAPI() Failed! timed out!")
                    }

                } else {
                    m_aasdk.Log.Warn("SIEM: updateThirdPartyConfigsAPI() Unexpected result - Response = ${encodedRes}")
                }
            } else {
                m_aasdk.Log.Error("SIEM: updateThirdPartyConfigsAPI() Failed! got no response!")
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("SIEM: updateThirdPartyConfigsAPI() ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: updateThirdPartyConfigsAPI(), getRestResponse() Exception! https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }

        return overallSuccess
    }

    private boolean configureTimeZoneAPI(Machine targetMachine, String ipAddr){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: configureTimeZoneAPI() starting for host: ${targetMachine}")

        String path = "/ess"

        Map headers = ["content-type"   : "application/x-www-form-urlencoded",
                       "accept"         : "*/*",
                       "accept_encoding": "gzip, deflate, br",
                       "accept_language": "en-US,en;q=0.8",
                       "connection"     : "keep-alive",
                       "X-Xsrf-Token"   : m_xsrfToken,
                       "cookie" : m_jwtToken
        ]

        Map query = [:]
        // this command changes the timezone from UTC default to Pacific
        String payload = "Request=API%13USER%5FSETUSERDATA%13%14AR%130%13%14ARRATE%1330%13%14QCHINT%130%13%14TZID%134%13%14DTFORMAT%1312%13%14LOCALE%13en%5FUS%13%14SAP%130%13%14SCP%130%13%14HD%130%13%14"

        String contentType = "application/x-www-form-urlencoded"

        String reqEncoded = URLEncoder.encode("${payload.toString()}", "UTF-8")
        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)
            restClient.setHeaders(headers)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: configureTimeZoneAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: configureTimeZoneAPI() post request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.post(contentType: "${contentType}", path: path, query: query, body: payload)
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: configureTimeZoneAPI() ,Success! got httpStatus=${response.statusLine}, content=${response.getData()}")

                String encodedRes = response.getData().getAt("Response")

                if (response.getStatus() == 200) {
                    Map mRes = percentDecodeToMapResponse(encodedRes)
                    if (mRes.getAt("EC")?.equals("0")) {
                        m_aasdk.Log.Info("SIEM: configureTimeZoneAPI() Success! Changing creds - Response = ${encodedRes}")
                        overallSuccess = true
                    }
                } else {
                    m_aasdk.Log.Warn("SIEM: configureTimeZoneAPI() Unexpected result - Changing creds - Response = ${encodedRes}")
                }
            } else {
                m_aasdk.Log.Error("SIEM: configureTimeZoneAPI() Failed! got no response!")
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("SIEM: configureTimeZoneAPI() getRestResponse() ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: configureTimeZoneAPI(), getRestResponse() Exception! https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }

        return overallSuccess
    }

    private boolean plcyRollPolicyAPI(Machine targetMachine, String ipAddr){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: plcyRollPolicyAPI() starting for host: ${targetMachine}")

        String cmd = "/esm/v2/plcyRollPolicy"
        String path = "/rs" + cmd

        Map headers = ["content-type" : "application/json",
                       "accept" : "application/json",
                       "cache_control" : "no-cache",
                       "pragma" : "no-cache",
                       "accept_encoding" : "gzip, deflate, sdch, br",
                       "accept_language" : "en-US,en;q=0.8",
                       "X-Xsrf-Token": "${m_xsrfToken}",
                       "cookie" : "${m_jwtToken}"
        ]

        Map query = [:]
        Map payload = ["ids": ["${m_ipsid}"]]
//        Map payload = ["ids": ["144117387099111424"]]

        String[] jobId

        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)
            restClient.setHeaders(headers)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: plcyRollPolicyAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: plcyRollPolicyAPI() post request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.post(contentType: JSON, path: path, query: query, body: JsonOutput.toJson(payload), headers: headers)
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: plcyRollPolicyAPI() Success! got httpStatus=${response.statusLine}, content=${response.getData()}")

                def encodedRes = response.getData()


                if (response.getStatus() == 200) {
                    jobId = encodedRes.getAt("policyJobIds").value.toList()
                }

                jobId.each{

                    m_aasdk.Log.Info("SIEM: plcyRollPolicyAPI() Success in sending request! Response = ${encodedRes}")
                    m_aasdk.Log.Info("SIEM: plcyRollPolicyAPI() Waiting for job to complete")

                    boolean done = false
                    boolean ret = false
                    String resStatus = null

                    int sleepTime = 5 //in seconds
                    long currTime = new Date().getTime()
                    long endTime = currTime + (40 * 60 * 1000) // 30 minutes, converted to ms

                    while(!done && (currTime < endTime)) {

                        (ret, resStatus) = getJobStatusAPI(targetMachine, ipAddr, it)
                        if(ret && resStatus) {
                            // Response=EC%130%13%14IPSID%13144117387099111424%13%14JID%13698%13%14
                            Map mResponse = percentDecodeToMapResponse(resStatus)

                            if ( mResponse.getAt("EC")?.equals("0") &&
                                    mResponse.getAt("JEC")?.equals("0") &&
                                    !mResponse.getAt("JS")?.equals("0")) {

                                done = true
                                overallSuccess = true
                                m_aasdk.Log.Info("SIEM: plcyRollPolicyAPI() Job finished successfully")
                            }
                        }
                        if(!done) {
                            m_aasdk.Log.Warn("SIEM: plcyRollPolicyAPI() Job is still processing, Response = ${resStatus}")

                            keepAliveAPI(targetMachine, ipAddr)

                            Thread.sleep(sleepTime * 1000)
                            currTime = new Date().getTime()
                        }
                    }

                    if(!done) {
                        m_aasdk.Log.Warn("SIEM: plcyRollPolicyAPI() Failed! timed out!")
                    }
                }

            } else {
                m_aasdk.Log.Error("SIEM: plcyRollPolicyAPI() Failed! got no response!")
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("plcyRollPolicyAPI() ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: plcyRollPolicyAPI() Exception setting fips mode, https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }

        return overallSuccess
    }

    private boolean logoutAPI(Machine targetMachine, String ipAddr){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: logoutAPI() starting for host: ${targetMachine}")

        String cmd = "/esm/logout"
        String path = "/rs" + cmd

        Map headers = ["content-type" : "application/json",
                       "accept" : "application/json",
                       "accept_language" : "en-US,en;q=0.8",
                       "X-Xsrf-Token": "${m_xsrfToken}",
                       "cookie" : "${m_jwtToken}"
        ]

        Map query = [:]
        Map payload = [:]

        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)
            restClient.setHeaders(headers)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: logoutAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: logoutAPI() send delete request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.delete(contentType: JSON, path: path, query: query)
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: logoutAPI() Success! logging out, got httpStatus=${response.statusLine}, content=${response.getData()}")

                if (response.getStatus() == 200) {
                    m_aasdk.Log.Info("SIEM: logoutAPI() Success! logged out}")
                    m_loggedIn.replace(targetMachine.getName(), false)
                    overallSuccess = true
                } else {
                    m_aasdk.Log.Warn("SIEM: logoutAPI() Unexpected result - logging out}")
                }
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("SIEM: logoutAPI() ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: logoutAPI() getRestResponse() Exception logging out, https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }

        return overallSuccess
    }

    private def getJobStatusAPI(Machine targetMachine, String ipAddr, String jobId){
        boolean overallSuccess = false
        m_aasdk.Log.Info("SIEM: getJobStatusAPI() starting for host: ${targetMachine}")
        m_aasdk.Log.Info("SIEM: getJobStatusAPI() checking status for jobID: ${jobId}")

        String path = "/ess"

        Map headers = ["content-type"   : "application/x-www-form-urlencoded",
                       "accept"         : "*/*",
                       "accept_encoding": "gzip, deflate, br",
                       "accept_language": "en-US,en;q=0.8",
                       "connection"     : "keep-alive",
                       "X-Xsrf-Token"   : m_xsrfToken,
                       "cookie" : m_jwtToken
        ]

        Map query = [:]
        String payload = "Request=API%13MISC%5FJOBSTATUS%13%14JID%13nnn%13%14"

        // update job id
        payload = payload.replace("nnn", jobId)

        String contentType = "application/x-www-form-urlencoded"

        String encodedRes = null

        HttpResponseDecorator response
        try {
            RestClient restClient = new RestClient('https://' + ipAddr, true)
            restClient.setHeaders(headers)

            restClient.handler.failure = {resp, reader ->
                m_aasdk.Log.Error("SIEM: getJobStatusAPI() Got http status=${resp.statusLine}, content=${reader.text}")
            }

            m_aasdk.Log.Info("SIEM: getJobStatusAPI() post request: ${payload} to ${restClient.getUri()}${path}")

            response = restClient.post(contentType: "${contentType}", path: path, query: query, body: payload)
            if(response != null) {
                m_aasdk.Log.Trace("SIEM: getJobStatusAPI() Success! getting status, got httpStatus=${response.statusLine}, content=${response.getData()}")

                encodedRes = response.getData().getAt("Response")

                if (response.getStatus() == 200) {
                    m_aasdk.Log.Info("SIEM: getJobStatusAPI() Success! Response = ${encodedRes}")
                    overallSuccess = true
                } else {
                    m_aasdk.Log.Warn("SIEM: getJobStatusAPI() Unexpected result - Response = ${encodedRes}")
                }
            }
        } catch (ex) {
            if(ex instanceof ConnectTimeoutException) {
                m_aasdk.Log.Error("SIEM: getJobStatusAPI() ConnectTimeoutException")
            }
            m_aasdk.Log.Error("SIEM: getJobStatusAPI() Exception getting status, https at path=${path}, ex.msg:${ex.getMessage()}")
            m_aasdk.Log.Error(ex.getStackTrace())
        }

        return [overallSuccess, encodedRes]
    }

    private boolean modifySIEMIso(Machine targetMachine, String siemType="SIEM"){

        boolean overallSuccess = false
        AResult res  = null
        Machine appCreateMach = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.APPCREATOR).get(0)
        String remoteBaseDir = "/tmp/siem"
        String remoteWorkDir = "${remoteBaseDir}/siem_new_iso"

        try {
            m_aasdk.Log.Info("SIEM (${siemType}): modifySIEMIso() modifying ISO")

            ArrayList<AppLayerItem> siemAppItems = m_aasdk.Config.getAppLayerItemsByName(appLayerItem.name)
            AppLayerItem siemIsoItem
            if(siemAppItems.size() > 0){
                siemIsoItem = siemAppItems.find { it.artifactId.toUpperCase().contains("ISO") && it.artifactVersion == this.appLayerItem.artifactVersion}
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"SIEM: modifySIEMIso() did not find ISO artifact.")
            }

            String isoPath
            if(siemIsoItem != null){
                isoPath = appLayer.downloadAppLayerItem(siemIsoItem)
                if(isoPath != null)
                    isoPath = isoPath.replace('/','\\')
            } else {
                m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_CONFIG,"SIEM: modifySIEMIso() did not find ISO artifact path.")
                return false
            }

            //upload iso to appcreate machine to unpack, set default device and DHCP, and create new iso
            m_aasdk.Log.Info("SIEM: modifySIEMIso() Uploading ISO to appcreate server to be modified")

            res = appCreateMach.execute("mkdir -p ${remoteWorkDir}",60)
            if(res.ResultType != Constants.RESULT_TYPE.SUCCESS){
                m_aasdk.Log.Error("SIEM: modifySIEMIso() unable to create ISO working folder")
                return false
            }

            String isoName= appLayerItem.path

            if(!appCreateMach.uploadFile(isoPath,"${remoteBaseDir}/${isoName}")){
                m_aasdk.Log.Error("SIEM: modifySIEMIso() unable to upload ISO to appcreate machine")
                return false
            } else {
                m_aasdk.Log.Info("SIEM: modifySIEMIso() Uploaded ISO to appcreate server to be modified")

                m_aasdk.Log.Info("SIEM: modifySIEMIso() unpack ISO and start making changes")

                ArrayList<String> cmds = new ArrayList<String>()

                if(Constants.OSVERSION.CENTOS8X == appCreateMach.getOSVersion()) {
                    cmds.add("/bin/bash -c \"sed -i 's#mirror\\.centos#vault\\.centos#g' /etc/yum.repos.d/*.repo\"")
                    cmds.add("/bin/bash -c \"sed -i 's#^proxy=.*#proxy=http:\\/\\/${m_aasdk.Config.getInternalProxy()}:${m_aasdk.Config.getInternalProxyPort()}\\/#g' /etc/yum.conf\"")
                    cmds.add("yum install mkisofs -y -q")
                }
                cmds.add("mkdir -p /mnt/iso")
                cmds.add("mount -o loop ${remoteBaseDir}/${isoName} /mnt/iso")
                cmds.add("cp -rp /mnt/iso/. ${remoteWorkDir}")

                cmds.add("mkdir -p /mnt/initrd")
                cmds.add("mount -o loop ${remoteWorkDir}/boot/isolinux/nsinitrd /mnt/initrd")

                cmds.add("/bin/bash -c \"sed -i 's#^.*Unmount the drives#echo -e ${targetMachine.name} > \\/sysroot\\/mnt\\/new\\/etc\\/NitroGuard\\/ipsname\\n&#I' /mnt/initrd/linuxrc\"")
                //String hostName = m_aasdk.Config.getPodNumber()+"SIEM*"
                //cmds.add("/bin/bash -c \"sed -i 's#^.*Unmount the drives#echo -e ${hostName} > \\/sysroot\\/mnt\\/new\\/etc\\/NitroGuard\\/ipsname\\n&#I' /mnt/initrd/linuxrc\"")

                if (isDhcpNeeded()) {
                    // insert command in linuxrc to change network config to use dhcp
                    cmds.add("/bin/bash -c \"sed -i 's#^.*Unmount the drives#cp \\/sysroot\\/mnt\\/new\\/etc\\/NitroGuard\\/network.conf \\/sysroot\\/mnt\\/new\\/etc\\/NitroGuard\\/network.conf.bak\\n&#I' /mnt/initrd/linuxrc\"")

                    // backlash is not needed before dir path
                    cmds.add("/bin/bash -c \"sed -i 's#^.*Unmount the drives#sed -i cda1s|^enabled=yes|dhcp=yes\\\\n\\&|Icda1 /sysroot/mnt/new/etc/NitroGuard/network.conf\\n&#I' /mnt/initrd/linuxrc\"")
                    cmds.add("/bin/bash -c \"sed -i \$'s|cda1|\\'|g' /mnt/initrd/linuxrc\"")
                }

                // Update the "isolinux" files to install only the siemType you want

                //append auto_reboot=1 to all lines starting with APPEND where per device config is set
                cmds.add("/bin/bash -c \"sed -i 's#^APPEND.*#& auto_reboot=1#g' ${remoteWorkDir}/boot/isolinux/isolinux.cfg\"")

                // defaults are set, now shorten user input selection timeout to 5 seconds to enable automated install
                cmds.add("/bin/bash -c \"sed -i 's#^TIMEOUT.*#TIMEOUT 50#g' ${remoteWorkDir}/boot/isolinux/isolinux.cfg\"")

                // set SIEM Type to install
                if(siemType != "SIEM") {
                    m_aasdk.Log.Info("SIEM: modifySIEMIso(): Updating default siemType to: ${siemType.toLowerCase()}")
                    cmds.add("/bin/bash -c \"sed -i 's/DEFAULT.*/DEFAULT ${siemType.toLowerCase()}/g' ${remoteWorkDir}/boot/isolinux/isolinux.cfg\"")
                }

                boolean success = true
                cmds.each {cmd ->
                    m_aasdk.Log.Info("cmd: ${cmd}")
                    res = appCreateMach.execute(cmd, 300)
                    m_aasdk.Log.Info("SIEM: modifySIEMIso() result: ${res.resultType}, exitcode: ${res.exitCode} for cmd: ${cmd}")
                    if(res.ResultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode){
                        m_aasdk.Log.Error("SIEM: modifySIEMIso() unable to execute command:  ${cmd}")
                        success &= false
                    }
                }

                if(success) {
                    m_aasdk.Log.Info("SIEM: modifySIEMIso() Finished updating files, wait a few seconds before creating new ISO")
                    Thread.sleep(30 * 1000)

                    m_aasdk.Log.Info("SIEM: modifySIEMIso() create modified ISO")

                    String newIsoName = "modified-" + isoName

                    String createIsoCmd = "mkisofs -R -J -hide-rr-moved -quiet -V \"AllInOne\" -b boot/isolinux/isolinux.bin -c boot/isolinux.cat  -no-emul-boot -boot-load-size 4 -boot-info-table -o ${remoteBaseDir}/${newIsoName} ${remoteWorkDir}"

                    res = appCreateMach.execute(createIsoCmd, 600)
                    if(res.ResultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode) {
                        m_aasdk.Log.Error("SIEM: modifySIEMIso() unable to execute command:  ${createIsoCmd}")
                    } else {

                        m_aasdk.Log.Info("SIEM: modifySIEMIso() downloading updated ISO to controller")

                        String newIsoPath = isoPath.substring(0, isoPath.lastIndexOf('\\')) + "\\" + newIsoName
                        if(!appCreateMach.downloadFile("${remoteBaseDir}/${newIsoName}", newIsoPath)) {
                            m_aasdk.Log.Error("SIEM: modifySIEMIso() unable to download new ISO /tmp/${isoName} from appcreate machine")
                        } else {
                            m_aasdk.Log.Info("SIEM: modifySIEMIso() finished downloading ISO to controller")

                            //set applayeritem to the modified ISO so we can use current AppServer provisioning code as it is.
                            //this will not be written to disk so this will not persist
                            this.appLayerItem.path = newIsoName

                            overallSuccess = true
                        }
                    }
                }
            }
        } catch(Exception ex){
            m_aasdk.Log.Fatal(Constants.FATAL_MESSAGE.APPLAYER_INSTALL,"modifySIEMIso() exception occurred:  ${ex.message}")
        } finally {
            m_aasdk.Log.Info("SIEM: modifySIEMIso() removing working files from appcreate machine")
            ArrayList<String> cmds = new ArrayList<String>()
            cmds.add("umount /mnt/initrd")
            cmds.add("umount /mnt/iso")
            cmds.add("rm -rf ${remoteBaseDir}")

            cmds.each {cmd ->
                m_aasdk.Log.Info("cmd: ${cmd}")
                res = appCreateMach.execute(cmd, 300)
                m_aasdk.Log.Info("SIEM: modifySIEMIso() result: ${res.resultType}, exitcode: ${res.exitCode} for cmd: ${cmd}")
                if(res.ResultType != Constants.RESULT_TYPE.SUCCESS || res.exitCode){
                    m_aasdk.Log.Error("SIEM: modifySIEMIso() unable to execute command:  ${cmd}")
                }
            }
        }

        m_aasdk.Log.Info("SIEM: modifySIEMIso() Finished!")
        return overallSuccess
    }

    private boolean isDhcpNeeded() {
        // SIEM versions older than 11.3.2 use static IP by default, so we need to change them to use DHCP
        int versionNum = getVersionNum()

        if (versionNum < 1140) {
            return true
        } else {
            return false
        }
    }

    private int getVersionNum() {
        String fullVersion = appLayerItem.version
        String version = fullVersion.substring(0, fullVersion.lastIndexOf('.'))
        int versionNum = version.replace(".", "").toInteger()

        return versionNum
    }
}