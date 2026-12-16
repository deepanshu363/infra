package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.common.http.RestClient
import com.mcafee.mis.aasdk.sdk.AASDKService

import static com.mcafee.mis.aasdk.common.http.ContentType.JSON

class StaticPodInfo {

    public static String findLocalMachineIPByRole(Constants.ROLE_TYPE role, int index=0) {
        ArrayList<MachineData> machines = AASDKService.getOSLayer().getMachineDatasByRoleTypeEx(role, false, false)
        if(machines && machines.size() > 0)
            return machines[index].ipAddress
        return null
    }

    public static String findLocalMachineFQDNByRole(Constants.ROLE_TYPE role, int index=0) {
        ArrayList<MachineData> machines = AASDKService.getOSLayer().getMachineDatasByRoleTypeEx(role, false, false)
        if(machines && machines.size() > 0)
            return machines[index].hostName+"."+machines[index].domain
        return null
    }

    public static ArrayList<MachineInfo> getControllersClients(String foreignCtrl, Constants.OSTYPE osType = null) {
        Core aasdk = AASDKService.getAASDK()
        aasdk.Log.Trace("getControllersClients for controller at ${foreignCtrl}")

        ArrayList<MachineInfo> clients = new ArrayList<MachineInfo>()

        //Use AASDK API on foreignCtrl to get all client machines.
        String url = "http://${foreignCtrl}:7071/v1/PodInfo/GetMachines?roleType=${Constants.ROLE_TYPE.CLIENT.id}"
        if (osType) {
            switch(osType) {
                case Constants.OSTYPE.WINDOWS:
                    url += "&osType=Windows"
                    break
                case Constants.OSTYPE.MAC:
                    url += "&osType=MAC"
                    break
                case Constants.OSTYPE.LINUX:
                    url += "&osType=Linux"
                    break
            }
        } else
            osType=Constants.OSTYPE.UNKNOWN

        aasdk.Log.Debug("getControllersClients: GET request to ${url}")
        try {
            RestClient client = new RestClient(url)
            client.handler.failure = {resp, reader ->
                aasdk.Log.Warn("getControllersClients:  GET response error to GetMachines = ${resp.statusLine.statusCode}")
            }
            client.get(contentType: JSON) {getresp, json ->
                aasdk.Log.Trace("getControllersClients:  GET response to GetMachines = ${getresp.statusLine.statusCode}")
                aasdk.Log.Trace(json.toString())
                if(getresp.statusLine.statusCode == 200) {
                    try {
                        json.each { machine ->
                            MachineInfo mi = new MachineInfo(machine["hostName"].toString(), machine["masterVM"].toString(),
                                    Constants.ROLE_TYPE.CLIENT, osType,
                                    Constants.BITNESS.X64,  //gross assumption, but the best we can do since bitness is not reported in MachineData
                                    Constants.OSLANGUAGE.getOSLanguageEnum(machine["machineLanguage"].toString()))
                            //new MachineInfo(, , Constants.ROLE_TYPE.CLIENT, osType)
                            mi.setIpAddress(machine["ipAddress"].toString())
                            mi.setDomain(machine["domain"].toString())
                            clients.add(mi)
                            aasdk.Log.Info("getControllersClients: found ${mi.getName()}.${mi.getDomain()} at ${mi.getIpAddress()}")
                        }
                    } catch (Exception ex) {
                        aasdk.Log.Error("getControllersClients:  Exception parsing PodInfo/GetMachines response", ex)

                    } catch (Throwable th) {
                        aasdk.Log.Error("getControllersClients:  Exception parsing PodInfo/GetMachines response: ${th.getMessage()}")
                    }
                } else {
                    aasdk.Log.Error("getControllersClients:  Unexpected response to GET PodInfo/GetMachines")
                }
            }
        } catch (t) {
            aasdk.Log.Warn("getControllersClients:  Exception on POST to ${url}", t)
        }

        return clients
    }

}

