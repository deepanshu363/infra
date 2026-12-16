package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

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
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Changes VM Boot Firmware to UEFI
 * @version 1
 */
class SetEFIBoot extends AASDKHttpServlet {
    /**
     * Request Type:  POST  <br />
     * URL:  /PodMgmt/SetEFIBoot <br />
     *
     * Example POST body: {"hostnames": ["0A8W10RS5X64", "0A8W10RS5X86"], secureboot: "false"} <br />
     * hostnames - array of hostname(s) to change to EFI  (this is optional, if none provided, then all clients of Win10 RS2 and above will be set to EFI <br />
     * secureboot - [true | false] - defaults to true if not provided <br />
     *
     * @return string
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        String result = ""
        ArrayList<String> invalidMachines = new ArrayList<String>()
        Map params = AASDKService.getParamsAndRequestBody(req)
        ArrayList<String> machStrList  = AASDKService.getStringListParam(params, "hostnames", null)
        Boolean secureBoot = AASDKService.getBooleanParam(params, "secureboot",true)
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



        result = ChangeBootOptionToEFI(aasdk, machines, secureBoot, invalidMachines)

        resp.setContentType("text/plain")
        resp.setStatus(status)
        resp.getWriter().print(result)
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.SetEFIBoot
     *
     * @param aasdk - Core instance
     * @param machines - array of Machines
     * @return string
     */
    private String ChangeBootOptionToEFI(Core aasdk, ArrayList<Machine> machines, boolean secureBoot,  ArrayList<String> invalidMachines) {
        aasdk.Log.Info("ChangeBootOptionToEFI() starting")
        String retMsg = ""
        ArrayList<String> successMachines = new ArrayList<String>()
        ArrayList<String> failedMachines = new ArrayList<String>()

        if(!Machine.installPowerCliOnCtrl()) {
            retMsg = "Failed to install PowerCli on the controller"
            aasdk.Log.Error(retMsg)
            return retMsg
        }

        ArrayList<Thread> myThreads = new ArrayList<Thread>()
        machines.each {mach ->
            Thread oneThread = Thread.start(mach.name, {
                try {
                    aasdk.Log.Debug("working on boot option change for ${mach.name}")
                    if(mach.isMachineNewerThan(Constants.OSVERSION.WIN10RS2, Constants.OSTYPE.WINDOWS)) {
                        if(!mach.setEfiBootOption(secureBoot)) {
                            aasdk.Log.Debug("Failed to set boot option to EFI for ${mach.name}")
                            failedMachines.add(mach.name)
                            return
                        } else {
                            aasdk.Log.Debug("Successfully set EFI boot option for ${mach.name}")
                            successMachines.add(mach.name)
                        }
                    } else {
                        aasdk.Log.Debug("host machine ${mach.name} version of ${mach.OSVersion} can not be converted to a GPT disk or host was not found")
                        invalidMachines.add(mach.name)
                    }
                } catch(Exception ex) {
                    aasdk.Log.Error("ex: ${ex}")
                    //ensure we did not throw an exception with the machine powered off
                    if(!mach.isMachineRunning()) {
                        mach.powerOnAsync()
                        mach.waitForNra()
                    }
                    failedMachines.add(mach.name)
                } finally {
                    aasdk.Log.syncLog()
                }
            })
            myThreads.add(oneThread)
        }
        myThreads.each {
            it.join()
        }

        retMsg = FormatReturnMessage(successMachines, failedMachines, invalidMachines)
        aasdk.Log.Debug(retMsg)
        return retMsg
    }

    private String FormatReturnMessage( ArrayList<String> successMachines,  ArrayList<String> failedMachines,  ArrayList<String> invalidMachines){
        String retMsg = ""
        if(successMachines.size() > 0) {
            successMachines.sort()
            retMsg += "Successfully changed boot option to EFI for machines: {"
            successMachines.each {
                retMsg += "${it}, "
            }
            if(retMsg.length() > 0) {
                retMsg = retMsg.substring(0, retMsg.length() - 2)
                retMsg += "}"
            }
        }
        if(failedMachines.size() > 0) {
            failedMachines.sort()
            retMsg += "\nFailed to change boot option to EFI or enable/disable Secure Boot for machines: {"
            failedMachines.each {
                retMsg += "${it}, "
            }
            if(retMsg.length() > 0) {
                retMsg = retMsg.substring(0, retMsg.length() - 2)
                retMsg += "}"
            }
        }
        if(invalidMachines.size() > 0) {
            invalidMachines.sort()
            retMsg += "\nHosts that can not be changed to EFI boot option due to OS Version or host was not found: {"
            invalidMachines.each {
                retMsg += "${it}, "
            }
            if(retMsg.length() > 0) {
                retMsg = retMsg.substring(0, retMsg.length() - 2)
                retMsg += "}"
            }
        }

        return retMsg
    }
}
