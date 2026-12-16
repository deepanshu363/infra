package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus
import javax.servlet.ServletException
import javax.servlet.http.*

/**
 * Provide the list of machines for the POD
 * @version 1
 * @deprecated  Replaced by {@link com.mcafee.mis.aasdk.sdk.v2.PodInfo.GetMachines}
 */
public class GetMachines extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetMachines
     *
     * @param (Optional)roleType - AGENTHANDLER,CLIENT,CONTROLLER,DATABASE,DXLBROKER,EPO,MARSERVER,MWG,TIESERVER,UNKNOWN
     * @param (Optional)osType - Windows, Linux, MAC
     * @param NONE - If no parameters are passed in returns all machines
     *
     * @return List of MachineData in json form { hostName: "", ipAddress: "", domain: "", password: "", username: "", fqdn: "" }
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        ArrayList<MachineData> machines
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String roleType = AASDKService.getStringParam(params, "roleType", null)
        String osType = AASDKService.getStringParam(params, "osType", null)

        if (null != roleType && null != osType) {
            machines = GetMachinesByRoleTypeandOsType(AASDKService.getAASDK(), Constants.ROLE_TYPE.valueOf(roleType.toUpperCase()), Constants.OSTYPE.valueOf(osType.toUpperCase()))
        } else if (null != roleType) {
            machines = GetMachinesByRoleType(AASDKService.getAASDK(), Constants.ROLE_TYPE.valueOf(roleType.toUpperCase()))
        } else if (null != osType) {
            machines = GetMachinesByOsType(AASDKService.getAASDK(), Constants.OSTYPE.valueOf(osType.toUpperCase()))
        } else {
            machines = GetAllMachines(AASDKService.getAASDK())
        }

        JsonBuilder json = new JsonBuilder(machines)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.getMachinesByRoleTypeandOsType
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param roleType - com.mcafee.mis.aasdk.common.Constants.ROLE_TYPE
     * @param osType - com.mcafee.mis.aasdk.common.Constants.OSTYPE
     *
     * @return ArrayList<com.mcafee.mis.aasdk.commonMachineData> containing machines listed in the json
     */
    public static ArrayList<MachineData> GetMachinesByRoleTypeandOsType(Core aasdk, Constants.ROLE_TYPE roleType, Constants.OSTYPE osType) {
        ArrayList<MachineData> machines = AASDKService.getOSLayer().getMachineDatasByRoleTypeAndOsType(roleType, osType)
        return machines
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetMachinesByRoleType
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param roleType - com.mcafee.mis.aasdk.common.Constants.ROLE_TYPE
     *
     * @return ArrayList<com.mcafee.mis.aasdk.commonMachineData> containing machines listed in the json
     */
    public static ArrayList<MachineData> GetMachinesByRoleType(Core aasdk, Constants.ROLE_TYPE roleType) {
        ArrayList<MachineData> machines = AASDKService.getOSLayer().getMachineDatasByRole(roleType)
        return machines
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetMachinesByOsType
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param osType - com.mcafee.mis.aasdk.common.Constants.OSTYPE
     *
     * @return ArrayList<com.mcafee.mis.aasdk.commonMachineData> containing machines listed in the json
     */
    public static ArrayList<MachineData> GetMachinesByOsType(Core aasdk, Constants.OSTYPE osType) {
        ArrayList<MachineData> machines = AASDKService.getOSLayer().getMachineDatasByOsType(osType)
        return machines
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetAllMachines
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return ArrayList<com.mcafee.mis.aasdk.commonMachineData> containing machines listed in the json
     */
    public static ArrayList<MachineData> GetAllMachines(Core aasdk) {
        ArrayList<MachineData> machines = AASDKService.getOSLayer().getMachineDatas()
        return machines
    }
}
