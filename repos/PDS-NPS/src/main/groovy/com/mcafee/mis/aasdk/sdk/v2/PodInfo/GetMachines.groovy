package com.mcafee.mis.aasdk.sdk.v2.PodInfo

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.apache.commons.lang.StringUtils
import org.mortbay.jetty.HttpStatus
import javax.servlet.ServletException
import javax.servlet.http.*

/**
 * Provide the list of machines for the POD
 * @version 2
 */
public class GetMachines extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetMachines
     *
     * @param (Optional)roleType - AGENTHANDLER,CLIENT,CONTROLLER,DATABASE,DXLBROKER,EPO,MARSERVER,MWG,TIESERVER,UNKNOWN
     * @param (Optional)osType - Windows, Linux, MAC
     * @param (Optional)returnCapabilities - True, False(Default)
     * @param (Optional)mvepo - True(Default), False
     * @param NONE - If no parameters are passed in returns all machines
     *
     * @return 200 - List of MachineData in json form { hostName: "", ipAddress: "", domain: "", password: "", username: "", fqdn: "" }
     * @return 400 - String indicating bad parameters
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String statusMessage = null
        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)

        String roleType = AASDKService.getStringParam(params, "roleType", null)
        String osType = AASDKService.getStringParam(params, "osType", null)
        Boolean returnMvisionEpo = AASDKService.getBooleanParam(params, "mvepo",true)
        Boolean returnCapabilities = AASDKService.getBooleanParam(params, "returnCapabilities", false)

        if(!StringUtils.isEmpty(roleType)) {
            try {
                Constants.ROLE_TYPE desiredRoleType = Constants.ROLE_TYPE.valueOf(roleType.toUpperCase())
            } catch (Exception ignore) {
                status = HttpStatus.ORDINAL_400_Bad_Request
                statusMessage = "Invalid Request. The roleType provided was not valid: ${roleType}"
            }
        }
        if(!StringUtils.isEmpty(osType)) {
            try {
                Constants.OSTYPE desiredOsType = Constants.OSTYPE.valueOf(osType.toUpperCase())
            } catch (Exception ignore) {
                status = HttpStatus.ORDINAL_400_Bad_Request
                statusMessage = "Invalid Request. The osType provided was not valid: ${osType}"
            }
        }


        if(!StringUtils.isEmpty(statusMessage)) {
            JsonBuilder json = new JsonBuilder(statusMessage)

            resp.setContentType("application/json")
            resp.setStatus(status)
            resp.getWriter().print(json.toPrettyString())
        } else {
            ArrayList<MachineData> machines
            if(returnCapabilities) {
                AASDKService.getAASDK().Log.Info("Fetching Machine Capabilities.")
            }
            if(null != roleType && null != osType) {
                machines = AASDKService.getOSLayer().getMachineDatasByRoleTypeAndOsTypeEx(Constants.ROLE_TYPE.valueOf(roleType.toUpperCase()), Constants.OSTYPE.valueOf(osType.toUpperCase()), false, returnCapabilities)
            } else if(null != roleType) {
                machines = AASDKService.getOSLayer().getMachineDatasByRoleTypeEx(Constants.ROLE_TYPE.valueOf(roleType.toUpperCase()), false, returnCapabilities)
            } else if(null != osType) {
                machines = AASDKService.getOSLayer().getMachineDatasByOsTypeEx(Constants.OSTYPE.valueOf(osType.toUpperCase()), false, returnCapabilities)
            } else {
                machines = AASDKService.getOSLayer().getMachineDatasEx(true, false, returnCapabilities)
            }

            if(!returnMvisionEpo){
                machines = Helper.removeMvEpoMachine(machines)
            }

            JsonBuilder json = new JsonBuilder(machines)

            resp.setContentType("application/json")
            resp.setStatus(status)
            resp.getWriter().print(json.toPrettyString())
        }
    }
}
