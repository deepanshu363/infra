package com.mcafee.mis.aasdk.sdk.v1.Remoting

import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Power on a machine or all the machines in the POD
 * @version 1
 */
public class PowerOn extends AASDKHttpServlet {
    /**
     * POST /Remoting/PowerOn
     *
     * @example http://localhost:7071/v1/Remoting/PowerOn?hostName=MYHOST
     *
     * @param hostName - The host name of the system to reboot - Optional(all but Controller if not provided)
     *
     * @return boolean
     * @return 200
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)

        boolean result

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String hostName = AASDKService.getStringParam(params, "hostName", null)
        if (null != hostName) {
            result = PowerOnHost(AASDKService.AASDK, hostName.toUpperCase())
        } else {
            result = PowerOnHost(AASDKService.AASDK, null)
        }

        JsonBuilder json = new JsonBuilder(result)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Remoting.PowerOnHost
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param hostName - The host name of the system to reboot - (all but Controller if null)
     *
     * @return boolean
     */
    public static boolean PowerOnHost(Core aasdk, String hostName) {
        OSLayer osLayer = AASDKService.getOSLayer()

        if (null != hostName) {
            Machine targetMachine = osLayer.getMachine(hostName)

            if(null == targetMachine) {
                return false
            }

            aasdk.Log.Info("Powering on Host: ${targetMachine.name}")
            return targetMachine.powerOn()
        } else {
            boolean result = true
            osLayer.getMachines().each {
                aasdk.Log.Info("Powering on Host: ${it.name}")
                result &= it.powerOn()
            }
            return result
        }
    }
}