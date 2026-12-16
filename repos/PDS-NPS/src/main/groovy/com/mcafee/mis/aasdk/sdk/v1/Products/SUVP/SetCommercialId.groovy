package com.mcafee.mis.aasdk.sdk.v1.Products.SUVP

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Set CommercialId and send Telemetry data
 * @version 1
 */
class SetCommercialId extends AASDKHttpServlet {
    /**
     * Request Type:  POST  <br />
     * URL:  /Products/SUVP/SetCommercialId <br />
     *
     * hostnames - array of hostname(s) to Set CommercialId and send Telemetry data (this is optional, if none provided, then all clients will be set with commercialId <br />
     *
     * @return boolean
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        String result = ""
        ArrayList<String> invalidMachines = new ArrayList<String>()
        Map params = AASDKService.getParamsAndRequestBody(req)
        ArrayList<String> machStrList  = AASDKService.getStringListParam(params, "hostnames", null)
        Core aasdk = AASDKService.getAASDK()
        ArrayList<Machine> machines = new ArrayList<Machine>()

        if(machStrList == null || machStrList.size() == 0 ) {
            OSLayer oslayer = AASDKService.getOSLayer()
             machines = oslayer.getMachinesByRoleandOSType(Constants.ROLE_TYPE.CLIENT, Constants.OSTYPE.WINDOWS)
        } else {
            AppLayer appLayer = new AppLayer(aasdk)
            machStrList.each {
                Machine m = appLayer.OSLayer.getMachine(it)
                if(m != null)
                    machines.add(m)
                else
                    invalidMachines.add(it)
            }
        }

        result = setCommercialID(aasdk, machines)

        resp.setContentType("text/plain")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.setCommercialID
     *
     * @param aasdk - Core instance
     * @param machines - array of Machines
     * @return boolean
     */
    public static Boolean setCommercialID(Core aasdk, ArrayList<Machine> machines) {
        aasdk.Log.Info("setCommercialID() ")
        boolean  overallResult = true

        ArrayList<Thread> myThreads = new ArrayList<Thread>()
        machines.each {mach ->
            Thread oneThread = Thread.start(mach.name, {
                try {
                    aasdk.Log.Debug("Set commercial ID  for ${mach.name}")
                    String commercial_Id = "901D1505-BEE9-4720-92F2-6D962A56E163"
                    String setRegCmd = "REG ADD \"HKLM\\SOFTWARE\\MICROSOFT\\Windows\\CurrentVersion\\Policies\\DataCollection\" /v CommercialId /t REG_SZ /d ${commercial_Id} /f"
                    AResult setReg = mach.execute(setRegCmd, 100, true)
                    if(setReg.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                        aasdk.Log.Error("There was an error while executing ${setRegCmd} on ${mach.getName()}")
                        overallResult &= false
                        return
                    }
                    aasdk.Log.Debug("Send Telemetry data on ${mach.name}")
                    String telemtryCmd = "%systemroot%\\\\system32\\\\compattelrunner.exe -m:appraiser.dll -f:DoScheduledTelemetryRun"
                    AResult runTelemetryCmd = mach.execute(telemtryCmd, 300, true)
                    if(runTelemetryCmd.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                        aasdk.Log.Error("There was an error while executing ${runTelemetryCmd} on ${mach.getName()}")
                        overallResult &= false
                        return
                    }


                } catch(Exception ex) {
                    aasdk.Log.Error("ex: ${ex}")
                    overallResult &= false
                    //ensure we did not throw an exception with the machine powered off
                    if(!mach.isMachineRunning()) {
                        mach.powerOnAsync()
                        mach.waitForNra()
                    }

                } finally {
                    aasdk.Log.syncLog()
                }
            })
            myThreads.add(oneThread)
        }
        myThreads.each {
            it.join()
        }
        return overallResult
    }

    }
