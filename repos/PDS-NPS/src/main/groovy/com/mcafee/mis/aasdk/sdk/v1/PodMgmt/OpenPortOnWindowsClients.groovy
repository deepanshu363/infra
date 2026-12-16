package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.os.provision.Provision
import com.mcafee.mis.aasdk.os.remoting.NRAgent
import com.mcafee.mis.aasdk.os.remoting.SshJ
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
//import com.sun.xml.internal.bind.v2.runtime.reflect.opt.Const
import org.mortbay.jetty.HttpStatus
import sun.awt.OSInfo

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Open the specified port on all windows clients
 * @version 1
 */
public class OpenPortOnWindowsClients extends AASDKHttpServlet {
    /**
     * GET /PodMgmt/OpenPortOnWindowsClients
     *
     * @param portNumber - Port number that you want to open
     *
     * @return boolean
     * @return 200 400(Bad Parameters)
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        boolean result = false

        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String portNumber = AASDKService.getStringParam(params, "portNumber", "")

        if(null == portNumber || portNumber == "") {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            result = _OpenPortOnWindowsClients(AASDKService.getAASDK(), portNumber)
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt/OpenPortOnClient
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param portNumber - Number of Port to open
     *
     * @return boolean
     */
    public static boolean _OpenPortOnWindowsClients(Core aasdk, String portNumber) {
        OSLayer osLayer = AASDKService.getOSLayer()
        ArrayList<MachineData> machines = AASDKService.getOSLayer().getMachineDatasByRoleTypeAndOsType(Constants.ROLE_TYPE.CLIENT, Constants.OSTYPE.WINDOWS)

        boolean success = true
        ArrayList<String> cmds = new ArrayList<>()
        boolean result = true
        String successString = ""

        if (null == machines) {
            return false
        }

        Credential defaultCreds = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DEFAULTCREDS)
        machines.each { machine ->
            String adminUser = defaultCreds.rootUsername
            String adminPass = defaultCreds.rootPassword
            Provision prov = OSLayer.getMachine(machine.getHostName()).getProvision()

            aasdk.Log.Info("Opening firewall for port ${portNumber} on ${machine.getHostName()}")
            String netShCmd = "C:\\windows\\system32\\netsh.exe"
            //String netShArgs = "firewall add portopening tcp ${m_aasdk.Config.getNRAPort()} NRA enable all"
            String netShArgs = "advfirewall firewall add rule name=\"AASDK Inbound ${portNumber}\" dir=in action=allow protocol=TCP localport=${portNumber}"
            int attempts = 0
            long pidTwo = prov.startProgramInGuest(username: adminUser, password: adminPass, programPath: netShCmd, arguments: netShArgs)
            while(-1L == pidTwo && attempts < 5) {
                aasdk.Log.Error("Unable to execute netsh.exe using startProgramInGuest. Sleep 15 seconds and try again.")
                Thread.sleep(Constants.secondsToMilliseonds(15))
                attempts++
                pidTwo = prov.startProgramInGuest(username: adminUser, password: adminPass, programPath: netShCmd, arguments: netShArgs)
            }

            if(-1L == pidTwo) {
                aasdk.Log.Fatal(Constants.FATAL_MESSAGE.PROCESSEXECUTION, "netsh.exe using startProgramInGuest", machine.getHostName())
                return false
            }

            long elapsedTimeMS = 0
            long sleepTimeMS = Constants.secondsToMilliseonds(5)
            Integer exitCode = prov.getExitCode(pidTwo, adminUser, adminPass)
            while(null == exitCode && elapsedTimeMS <= Constants.secondsToMilliseonds(30)) {
                aasdk.Log.Info("netsh is still running. Sleep 5 seconds and check again (${Constants.millisecondsToSeconds(elapsedTimeMS)})")
                Thread.sleep(sleepTimeMS)
                elapsedTimeMS += sleepTimeMS
                exitCode = prov.getExitCode(pidTwo, adminUser, adminPass)
                if(exitCode == 0) {
                    aasdk.Log.Info("Successfully added rule on ${machine.getHostName()}")
                } else {
                    aasdk.Log.Warn("Failed to create rule on ${machine.getHostName()}")
                    result = false
                }
            }
        }

        return result
    }
}