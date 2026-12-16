package com.mcafee.mis.aasdk.sdk.v2.Remoting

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
 * Reboot a machine or all the machines in the POD. Version 2 uses Provision.shutdown and Provision.powerOn instead of NRA commands.
 * @version 2
 */
public class Reboot extends AASDKHttpServlet {
    /**
     * POST /Remoting/Reboot
     *
     * @example http://localhost:7071/v2/Remoting/Reboot?hostName=MYHOST&timeout=600
     *
     * @param hostName - The host name of the system to reboot - Optional(all but Controller if not provided)
     * @param timeout - Number of seconds to wait for the system to reboot - Optional(600)
     *
     * @return boolean
     * @return 200 400(Bad Parameters)
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json")
        resp.setStatus(HttpStatus.ORDINAL_200_OK)

        boolean result

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        int timeout = AASDKService.getIntegerParam(params, "timeout", 600)

        String hostName = AASDKService.getStringParam(params, "hostName", null)
        if (null != hostName) {
            result = RebootHost(AASDKService.AASDK, hostName.toUpperCase(), timeout)
        } else {
            result = RebootHost(AASDKService.AASDK, null, timeout)
        }

        JsonBuilder json = new JsonBuilder(result)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v2.Remoting.RebootHost
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param hostName - The host name of the system to reboot - (all but Controller if null)
     * @param timeout - Number of seconds to wait for the host to reboot
     *
     * @return boolean
     */
    public static boolean RebootHost(Core aasdk, String hostName, int timeout) {
        OSLayer osLayer = AASDKService.getOSLayer()

        if (null != hostName) {
            Machine targetMachine = osLayer.getMachine(hostName)

            if(null == targetMachine) {
                return false
            }

            aasdk.Log.Info("Rebooting Host: ${targetMachine.name}")
            if(!targetMachine.shutdown(true)){
                return false
            }
            return targetMachine.powerOnAsync()
        } else {
            boolean result = true
            osLayer.getMachines(false).each {
                aasdk.Log.Info("Rebooting Host: ${it.name}")
                result &= it.shutdown(true)
                result &= it.powerOnAsync()
            }
            return result
        }
    }
}