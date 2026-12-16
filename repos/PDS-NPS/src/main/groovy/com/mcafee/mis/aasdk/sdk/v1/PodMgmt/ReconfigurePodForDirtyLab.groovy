//file:noinspection DuplicatedCode
package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.common.Logger
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Reconfigure dirtylab-migrated machines so the machines can operate properly in the new env.
 * Assumes that the controller has been migrated to dirtylab and an updated pbj has been provided via DigestDirtyLabPBJ API.
 * Update the ACTIVEDIRECTORY machine, if present, to provide backbone domain and proper DNS server function
 * Update other machines to remove proxy and rejoin domain (if AD machine is present)
 * Reboot all machines
 * Manage ePO settings and policies
 * Remove NRA from machines
 *
 * @version 1
 */
class ReconfigurePodForDirtyLab extends AASDKHttpServlet {
    protected static final String DEFAULT_PUBLIC_DNS_IPV4 = "8.8.8.8"        //Default forwarder for unresolved addresses
    //protected static final String DEFAULT_PUBLIC_DNS_IPV6 = "2001:4860:4860::8888"
    //Note that public v6 equivalent of 8.8.8.8 is 2001:4860:4860::8888, so you can use that with ipv6 work later

    protected Core aasdk =null
    protected Logger logger = null

    protected static Map<String, ?> reconfigResponse = null

    /**
     * POST /PodMgmt/ReconfigurePodForDirtyLab
     *
     *      example optional POST data = {"machines": [ "machinename", "machinename", ... ]}
     *      The machines list, if present, MUST include the pod ACTIVE_DIRECTORY machine and all machines must exist in the pod
     *      The machines list, if present, MUST also include the controller, but it will not show up in the response since it doesn't need reconfig
     *
     * @param destDNS - optional dirtyLab DNS address to use.
     *                  If multiple, join with comma. If not specified, DHCP supplied DNS list on controller is used
     * @param removeNRA - optional to indicate NRA should be removed from all migrated machines.  Default is true
     * @param data - optional JSON text in the form {"machines": [ "machinename", "machinename", ... ]}  Controller is implied.
     *              if POST body json is not provided, or machines list is omitted,
     *              then all pod machines (except controller) are reconfigured
     *
     * @return json { 'done': boolean, 'result': boolean, 'message': string, 'machineResults': {<machinename>: {'result': boolean, 'message': string}, ...}}
     * @return 200 500(server error) 400(Bad Parameters)
     *      POST in a loop until status error or return json contains done==true.
     *      Initial POST starts a reconfiguration thread, while subsequent POSTS return current status
     *      After a done=true response, the next call will initiate another reconfiguration thread
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        //IMPORTANT: This API is designed to run on a controller that has been migrated to DirtyLab already.
        //  In DirtyLab, we can not access the provisioning subsystem properly due to lack of DirtyLab connectivity to VCenters
        //  Therefore:  ALWAYS SPECIFY queryProvisioning to be false if possible when making AASDK calls in this scope.
        AASDKService.AASDK.Log.Info("ReconfigurePodForDirtyLab POST")

        int status
        Map<String, ?> localReconfigResponse
        if (null==reconfigResponse) {
            try {
                Map params = AASDKService.getParamsAndRequestBody(req)

                //Check for optional removeNRA parameter
                boolean removeNRA = getRemoveNRA(params)

                //Check for the optional destDNS param.
                List<String> destDNS = getDirtyLabDNS(params)

                //Get list of machines to reconfigure
                List<String> machinesToReconfig = getMachinesToReconfig(params)

                //Find the pod AD machine, if present (it better be!)
                List<Machine> adMachines = AASDKService.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)

                //Verify we have everything we need.  Set a failure reason if we don't
                if(null == destDNS) {
                    status = HttpStatus.ORDINAL_500_Internal_Server_Error
                    String resultInfo = "Failure to determine DNS server in DirtyLab"
                    localReconfigResponse = [done: true, result: false, message: resultInfo, machineResults: [] as HashMap<String, ?>]
                    AASDKService.AASDK.Log.Error(resultInfo)
                } else if(null == machinesToReconfig || machinesToReconfig.size() == 0) {
                    status = HttpStatus.ORDINAL_400_Bad_Request
                    String resultInfo = "Machine list specified is invalid"
                    localReconfigResponse = [done: true, result: false, message: resultInfo, machineResults: [] as HashMap<String, ?>]
                    AASDKService.AASDK.Log.Error(resultInfo)
                } else if(adMachines == null || adMachines.size() == 0) {
                    //In the future, we may support non-AD pods in dirtylab.  For now, though, AD is required.
                    status = HttpStatus.ORDINAL_400_Bad_Request
                    String resultInfo = "No ACTIVEDIRECTORY system in this pod.  Can not reconfigure the pod for DirtyLab"
                    localReconfigResponse = [done: true, result: false, message: resultInfo, machineResults: [] as HashMap<String, ?>]
                    AASDKService.AASDK.Log.Error(resultInfo)
                } else {
                    if (null!=ReconfigurePodForDirtyLabThreaded(machinesToReconfig, destDNS, removeNRA)) {
                        status = HttpStatus.ORDINAL_200_OK
                        String resultInfo = "Initiated reconfiguration thread successfully"
                        AASDKService.AASDK.Log.Info(resultInfo)
                        localReconfigResponse = [done: false, result: true, message: resultInfo, machineResults: [] as HashMap<String, ?>]
                    } else {
                        status = HttpStatus.ORDINAL_500_Internal_Server_Error
                        String resultInfo = "Failure initiating reconfiguration thread"
                        localReconfigResponse = [done: true, result: false, message: resultInfo, machineResults: [] as HashMap<String, ?>]
                        AASDKService.AASDK.Log.Error(resultInfo)
                    }
                }
            } catch(Exception catchall) {
                status = HttpStatus.ORDINAL_500_Internal_Server_Error
                AASDKService.AASDK.Log.Error("Exception in ReconfigurePodForDirtyLab", catchall)
                localReconfigResponse = [done: true, result: false, message: catchall.getMessage(), machineResults: [] as HashMap<String, ?>]
            }
        } else {
            status = HttpStatus.ORDINAL_200_OK
            AASDKService.AASDK.Log.Info("Retrieved ReconfigurePodForDirtyLab results")
            localReconfigResponse = reconfigResponse
            if (localReconfigResponse.keySet().contains("done") && (localReconfigResponse["done"] as boolean)) {
                AASDKService.AASDK.Log.Info("ReconfigurePodForDirtyLab query shows prior reconfig run has completed")
                reconfigResponse = null  //This will allow us to reconfigure again if there were such a need
            }
        }

        //Craft the result json, set status, and reply
        resp.setStatus(status)
        resp.setContentType("application/json")
        JsonBuilder json = new JsonBuilder( localReconfigResponse )
        String resultInfo = json.toPrettyString()
        AASDKService.AASDK.Log.Trace(resultInfo)
        resp.getWriter().print(resultInfo)
    }

    @SuppressWarnings('GrMethodMayBeStatic')
    protected List<String> getMachinesToReconfig(Map<String, Object> params) {
        Logger logger = AASDKService.AASDK.Log
        List<String> machinesToReconfig = AASDKService.getStringListParam(params, "machines", null)
        List<Machine> podMachines = AASDKService.getOSLayer().getMachines(true)

        if(null == machinesToReconfig || machinesToReconfig.size() == 0) {
            logger.Info("Machines list not supplied in POST body json.  Reconfiguring entire pod.")
            machinesToReconfig = podMachines.collect {Machine m -> return m.getName()}
        }
        //Make sure machine names aren't case sensitive
        machinesToReconfig = machinesToReconfig.collect {it.toUpperCase()}

        //Get all pod machines and filter for those listed in the machinesToReconfig.
        //Filter out the controller and any AD machine - we handle AD differently.
        //Likewise, this method will handle any local controller changes and the controller is implied
        int verified=0
        List<String> verifiedMachines = machinesToReconfig.findAll {String migMachine -> //verify all requested migrations are in the pod
            Machine found = podMachines.find {
                Machine podMachine -> return (0 == podMachine.getName().compareToIgnoreCase(migMachine))
            }
            if(null == found) {
                logger.Error("Requested machine ${migMachine} does not exist in pod")
                return false
            }
            verified+=1
            return !(found.getRole() in [Constants.ROLE_TYPE.ACTIVEDIRECTORY, Constants.ROLE_TYPE.CONTROLLER, Constants.ROLE_TYPE.APPCREATOR])
        }
        if(null==verifiedMachines || 0==verifiedMachines.size() || verified!=machinesToReconfig.size()) {
            logger.Error("One or more machines in the request do not exist in the pod")
            return null
        }
        return verifiedMachines
    }

    @SuppressWarnings('GrMethodMayBeStatic')
    protected boolean getRemoveNRA(Map<String, Object> params) {
        boolean ret=AASDKService.getBooleanParam(params, "removeNRA", true)
        AASDKService.AASDK.Log.Info("removeNRA is ${ret.toString()}")
        return ret
    }

    @SuppressWarnings('GrMethodMayBeStatic')
    protected List<String> getDirtyLabDNS(Map<String, Object> params) {
        List<String> destDNS
        String explicitDNS = AASDKService.getStringParam(params, "destDNS", "")
        if(null == explicitDNS || explicitDNS.isAllWhitespace()) {
            //getLocalDNSServerList() is not used anymore, since it returns purple hard-managed dns addresses
            //Skipping dirtylab DNS entirely and returning an empty list:
            destDNS = [] as List<String>

            //destDNS = getLocalDNSServerList()
            //if(null == destDNS || destDNS.size() == 0) {
            //    logger.Error("DirtyLab DNS is unspecified and local DNS could not be found.")
            //    destDNS=null
            //} else {
            //    logger.Info("DirtyLab DNS is unspecified.  Using local DNS [${destDNS.join(",")}]")
            //}
        } else {
            destDNS=explicitDNS.replaceAll("\\s", "").split(",").toList()
            AASDKService.AASDK.Log.Info("DirtyLab DNS specified as ${destDNS.join(",")}")
        }
        return destDNS
    }

    @SuppressWarnings(['GrMethodMayBeStatic', 'unused'])
    protected List<String> getLocalDNSServerList() {
        List<String> addrs = null
        String cmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \""
        cmd += "Get-DnsClientServerAddress | Where-Object {\$_.ServerAddresses -ne \$null -and \$_.InterfaceAlias -NotLike 'Loopback*'} | Select-Object -Property ServerAddresses | Format-Table -HideTableHeaders"
        cmd += "\""
        Process proc = cmd.execute()
        StringBuffer stdOut = new StringBuffer()
        StringBuffer stdErr = new StringBuffer()
        proc.waitForProcessOutput(stdOut, stdErr)
        int xit = proc.exitValue()
        if (xit==0) {
            String out = stdOut.toString().replaceAll("\\s", "")
            out = out.replaceAll("}\\{", ",")
            out = out.replaceAll("\\{","")
            out = out.replaceAll("}","")
            addrs = out.split(",").toList()
        }
        return addrs
    }

//--------------------------------------------------------------
    // All above this line run on the main post thread.
    // All below this line runs on a worker thread

    protected Thread ReconfigurePodForDirtyLabThreaded(List<String> machines, List<String> dns, boolean removeNRA) {
        return Thread.start("ReconfigurePodForDirtyLab", {
            reconfigResponse = [done: false, result: true, message: "Running...", machineResults: [] as HashMap<String, ?>]

            //Ensure we have local copies of our machines and dns lists.
            // There's nothing to keep them from getting garbage collected when the outer function returns
            List<String> machinesToReconfig = new ArrayList<String>()
            for (String m: machines) {
                machinesToReconfig.add(m.toUpperCase())  //Uppercase causes us to get a copy
            }

            List<String> destDNS = new ArrayList<String>()
            for (String d: dns) {
                destDNS.add(d.toUpperCase()) //Uppercase causes us to get a copy
            }

            //To reduce noise, we keep class-level vars for the duration of this thread
            aasdk = AASDKService.AASDK
            logger = aasdk.Log

            String resultInfo  //There shouldn't be paths through the code that don't set this
            boolean result = false
            Map<String, Map<String, ?>> machineResults = new HashMap<String, Map<String, ?>>()
            try {

                //We have all the params we need, and we have an AD machine.  It's go time...
                Machine ad = AASDKService.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.ACTIVEDIRECTORY)[0]
                String adName = ad.getName()
                String adAddress = ad.getIPAddress(false) //TODO:  handle ipv6, AND dual-stack properly

                //Get the machines to reconfig from the machinesToReconfig list.  Skip AD, APPCREATOR, and controller
                List<Machine> podMachines = AASDKService.getOSLayer().getMachines(false).findAll {Machine podMachine ->
                    return (machinesToReconfig.contains(podMachine.getName().toUpperCase()))
                }

                //Set up the AD machine properly, and if successful, reconfigure the remaining machines
                //THIS IS ONE OF THE CORE BLOCKS IN THIS API AND DOES A LOT FOR JUST A FEW LINES
                String adResult = reconfigureActiveDirectory(ad, destDNS)
                if(null != adResult) {  //No specified error means sucess
                    machineResults.put(adName.toUpperCase(), [result: false, message: adResult] as Map<String, ?>)
                } else {
                    //AD was successfully reconfigured.  Now handle non-AD machines
                    machineResults.put(adName.toUpperCase(), [result: true, message: "Success"] as Map<String, ?>)
                    machineResults.putAll(reconfigureNonADMachines(podMachines, adAddress, ad))
                }

                //Collect failures machine names where we did not succeed specifically.
                // Add any missing machines that might not have a machine level result
                List<String> failures = podMachines.collect({Machine m -> m.getName().toUpperCase()})
                        .findAll({String mName ->
                            return (!machineResults.containsKey(mName)
                                    || !(machineResults.get(mName)["result"] as boolean))
                        })

                //If no failure reboot all affected pod machines and report reboot issues
                if(failures.size() > 0) {
                    logger.Error("Machine(s) failed to reconfigure: [${failures.join(", ")}]")
                } else {
                    //Reboot affected machines, making sure epo is last so it gets the latest IP's
                    //This ensures that ePO has a hosts file that contains relevant other machines
                    //FUTURE:  Add another thread so reboots can all happen at the same time
                    List<Machine> lateBoot = new ArrayList<Machine>()
                    for(Machine mach : podMachines) {
                        if(mach.getRole() == Constants.ROLE_TYPE.EPO) {
                            lateBoot.add(mach)
                        } else {  //Non-epo machines reboot first
                            logger.Info("Rebooting ${mach.getName()}")
                            if(!mach.rebootAndWaitForNra()) {  //Since NRA was removed, we can't use reboot and wait
                                logger.Error("Machine ${mach.getName()} failed to reboot and wait for NRA")
                                machineResults.put(mach.getName().toUpperCase(), [result: false, message: "Failed to reboot and wait for NRA"])
                                failures.add(mach.getName().toUpperCase())
                                break  //break out of our per-machine loop cuz our goose is already cooked
                            }
                        }
                    }

                    //Reboot epo last so we are sure it has a hosts file based on all available appliance ip info
                    if (failures.size() == 0) {
                        for(Machine mach : lateBoot) {
                            logger.Info("Rebooting ${mach.getName()} late")
                            if(!mach.rebootAndWaitForNra()) {
                                logger.Error("Machine ${mach.getName()} failed to late reboot and wait for NRA")
                                machineResults.put(mach.getName().toUpperCase(), [result: false, message: "Failed to late reboot and wait for NRA"])
                                failures.add(mach.getName().toUpperCase())
                                break  //no need to fail any others.  One failure is failure overall
                            }
                        }
                        //Note:  EPO hosts file is updated on epo reboot.
                        // All EPO hosts file IP's should have been replaced with new red vlan IP's during reboots.
                        // Code was added to Machine.waitForRebootToOccur to ensure SQL is added to ePO hosts file when in red-zone

                        //If no failures yet, fix ePO settings to reflect our new reality
                        if(failures.size() == 0) {
                            for(Machine mach : podMachines) {
                                if(mach.getRole() == Constants.ROLE_TYPE.EPO) {
                                    // We need to update the ePO proxy AFTER the base machine is fixed.  So, after reboot, do that
                                    // Prior reboot leaves us in a bad state until ePO is ready, so retry for up to five minutes
                                    EPORemoteCommands remoteCommand = new EPORemoteCommands(aasdk, mach.getName())
                                    int proxyTries = 1
                                    final int EPO_PROXY_RETRIES_MAX = 5
                                    final int EPO_PROXY_RETRY_WAIT_MIN = 1
                                    boolean proxySuccess = false
                                    while(!proxySuccess && proxyTries <= EPO_PROXY_RETRIES_MAX) {
                                        logger.Info("Fixing up ePO settings post reboot: Set the epo sw proxy to NONE (try #${proxyTries})")
                                        proxySuccess = remoteCommand.updateProxySettings("/EPOCore/updateProxySettings.do", false)
                                        if(!proxySuccess) {
                                            proxyTries++
                                            if(proxyTries <= EPO_PROXY_RETRIES_MAX) {
                                                logger.Warn("updateProxySettings remote command to ${mach.getName()} returned false.  Waiting ${EPO_PROXY_RETRY_WAIT_MIN} min before retry")
                                                Thread.sleep(Constants.minutesToMilliseconds(EPO_PROXY_RETRY_WAIT_MIN))
                                            }
                                        }
                                    }
                                    if(!proxySuccess) {
                                        logger.Error("updateProxySettings remote command to ${mach.getName()} returned false for all retries")
                                        failures.add(mach.getName().toUpperCase())
                                        machineResults.put(mach.getName().toUpperCase(), [result: false, message: "Failed to do post-reboot fixup"])
                                    } else {
                                        logger.Info("Successfully fixed up ePO software proxy setting")
                                    }

                                    //TODO:  Do we need to fix up TIE, ATD, or DXL fabric settings on epo?
                                    //  Maybe SetATDServerInTIEPolicy with ATD IPaddr ?  getDxlFabricConnectionStatus? dxlBrokerConnected?
                                }
                            }

                            if(failures.size() == 0 && removeNRA) {
                                logger.Info("Removing NRA from all machines")
                                List<Machine> podIncludingAD = [ad]
                                podIncludingAD.addAll(podMachines)
                                for(Machine mach : podIncludingAD) {
                                    String failureMsg = RemoveNRAAndReboot(mach)
                                    if(null != failureMsg) {
                                        logger.Error("Failed to remove NRA on ${mach.getName().toUpperCase()}")
                                        failures.add(mach.getName().toUpperCase())
                                        machineResults.put(mach.getName().toUpperCase(), [result: false, message: "Failed to remove NRA"])
                                        //break //TODO:: break out of per-machine loop on first failure
                                    }
                                }
                            }
                        }
                    }
                }

                //Verify everything is still good.  If not, edit the failures list to indicate the problem
                if(failures.size() == 0) {
                    //Everything worked.  Sweet success...
                    result = true  //THIS SHOULD BE THE ONLY PATH TO TRUE!
                    resultInfo = "Successfuly reconfigured pod for DirtyLab"
                    logger.Info(resultInfo)
                } else {
                    resultInfo = "Machine(s) failed to reconfigure: [${failures.join(", ")}]"
                    logger.Error(resultInfo)
                }

            } catch(Exception catchall) {
                logger.Error("Exception in ReconfigurePodForDirtyLabThreaded", catchall)
                resultInfo = catchall.getMessage()
            }

            reconfigResponse = [done: true, result: result, message: resultInfo, machineResults: machineResults]
            logger = null  //allow garbage collection since we are done with the logger, oslayer, and aasdk fields for now
            aasdk =null
        })
    }

    protected String RemoveNRAAndReboot(Machine mach) {
        List<String> cmds
        if(mach.getOSType() == Constants.OSTYPE.WINDOWS) {
            cmds = [
                    "reg delete \"HKEY_LOCAL_MACHINE\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Run\" /v NativeRestAgent /f"
                    //, "c:\\windows\\system32\\netsh.exe advfirewall firewall delete rule name=\"NRA\""
                    // TODO: Should we take out the NRA firewall rule?  If we do so, won't that interfere with the subsequent reboot?
                    // TODO: How about logs that could contain secrets?  Given that real malware could share those secrets with bad actors,
                    //  We should endeavor to hide CDA breadcrumbs.
            ]
        }
        else if(mach.getOSType() == Constants.OSTYPE.LINUX) {
            cmds = [
                    "rm /etc/systemd/system/NRA.service",
                    "systemctl disable NRA",
            ]
        }
        else if(mach.getOSType() == Constants.OSTYPE.MAC) {
            // Remove the launchd plist file for NRA
            logger.Info("Removing NRA from OSTYPE of Mac - ${mach.getName()}")
            cmds = [
                    "rm -f /Library/LaunchDaemons/com.mcafee.mis.nra.plist"
            ]
        }
        else {
            throw new Exception("removeNRAFromMachine not supported for this machine at this time")
        }
        logger.Info("Removing NRA from ${mach.getName()}")
        for(String cmd : cmds) {
            AResult exeresult = mach.execute(cmd, 180, true, 6, true)
            if (exeresult==null) {
                String failmsg = "Invalid ${mach.getName()} response to executeasync \"${cmd}\""
                logger.Error(failmsg)
                return failmsg
            } else if (exeresult.ResultType!=Constants.RESULT_TYPE.SUCCESS) {
                String failmsg = "${mach.getName()} response to executeasync \"${cmd}\": ${exeresult.getMessage()}"
                logger.Error(failmsg)
                return failmsg
            } else {
                //Maybe add a log message for successful commands so we can see output in the log?
                logger.Info("Successful command executed. Command and Response:  \"${cmd}\": ${exeresult.getMessage()}")
            }
        }
        mach.reboot()   //reboot again but just using reboot so we don't depend on NRA being present afterward
        return null  //this is success
    }

    protected Map<String,Map<String,?>> reconfigureNonADMachines(List<Machine> podMachines, String adAddress, Machine adMachine) {
        Map<String,Map<String,?>> machineResults = new HashMap<String, Map<String,?>>()
        String resultInfo

        //Get the AD credentials for use in reconfiguring remaining pod machines
        Credential adCred = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.ACTIVEDIRECTORY)
        Credential domCred = aasdk.Config.getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)

        //Handle all the rest of the machines so they can use the AD for domain+DNS, as well as have no system proxy
        for(Machine mach : podMachines) {
            String machName = mach.getName()
            logger.Info("Reconfiguring machine ${machName}")
            if(mach.getOSType() == Constants.OSTYPE.WINDOWS) {
                boolean machResult = removeWinSystemProxy(mach)  //Disable the system proxy
                if(!machResult) {
                    resultInfo = "Failure to set proxy on ${machName}"
                    machineResults.put(machName, [result: false, message: resultInfo] as Map<String, ?>)
                    logger.Error(resultInfo)
                    //break  //TODO:: break out of our per-machine loop cuz our goose is already cooked
                } else {
                    //Update NW adapter DNS to use AD only, make the adapters private, and flush DNS cache
                    machResult = configureWinSystemNetAdapters(mach, [adAddress], false)
                    if(!machResult) {
                        resultInfo = "Failure to configure net adapters on ${machName}"
                        machineResults.put(machName, [result: false, message: resultInfo] as Map<String, ?>)
                        logger.Error(resultInfo)
                        //break  //TODO::break out of our per-machine loop cuz our goose is already cooked
                    } else {
                        //Re-join the local domain
                        machResult = rejoinDomain(mach, adCred.getDomain(), domCred.getRootUsername(), domCred.getRootPassword())
                        if(!machResult) {
                            resultInfo = "Failure to repair ${adCred.getDomain()} membership for ${machName}"
                            machineResults.put(machName, [result: false, message: resultInfo] as Map<String, ?>)
                            logger.Error(resultInfo)
                            //break  //TODO::break out of our per-machine loop cuz our goose is already cooked
                        } else {
                            if (mach.getRole()==Constants.ROLE_TYPE.EPO) {

                                //epo has a Windows/system32/drivers/etc/hosts file that has to be updated during reboot of other machines
                                //That file is created from a cache file in the controller's /Automation/hosts folder
                                //Clear that cache file so the migrated ePO hosts file doesn't contain purple-side IP's
                                File hosts = new File(Helper.joinPathsEx(Constants.OSTYPE.WINDOWS,
                                        aasdk.Config.getAutomationDir(), "hosts", "AppServerIPEntries.txt"))
                                if (hosts.exists()) {
                                    hosts.setText("")  //DO we need to add CDA.BEA.LAB entries for TIE+DXL since our DNS won't serve those?
                                }
                            }
                            //Ahhhh...success!
                            machineResults.put(machName, [result: true, message: "Success"] as Map<String, ?>)
                        }
                    }
                }
            }
            else {
                //regardless of machine type, we need a DNS record for any machine not in the AD domain
                logger.Info("Adding DNS record for ${machName}")
                addDNSRecord(adMachine, mach.getName(), mach.getDomain(), mach.getIPAddress(false))

                if (mach.getOSType() == Constants.OSTYPE.LINUX) {
                    //Fix /etc/resolv.conf on linux machines so it contains the folowing
                    //  nameserver <ad IP addr>\nsearch CDA.BEA.LAB
                    // Then set the immutable attribute on /etc/resolv.conf to ensure it doesn't get replaced on reboot

                    //Sometimes /etc/resolv.conf is a symlink on linux. So move the symlink so that we can copy our own file
                    logger.Info("Removing old /etc/resolv.conf on ${mach.getName()}")
                    String backupCmd = "mv /etc/resolv.conf /etc/resolv.conf.old"
                    AResult backupResult = mach.execute(backupCmd, 120, true, 2, false)
                    if (backupResult==null || backupResult.ResultType!=Constants.RESULT_TYPE.SUCCESS) {
                        resultInfo="Failure to move old resolv.conf on ${machName}"
                        logger.Error("Invalid ${machName} response to executeasync \"${backupCmd}\"")
                        machineResults.put(machName, [result: false, message: resultInfo] as Map<String, ?>)
                        continue //TODO::break out of our per-machine loop cuz our goose is already cooked
                    }

                    logger.Info("Uploading new /etc/resolv.conf on ${mach.getName()}")
                    (new File(Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, aasdk.Config.getAutomationDir(), "temp"))).mkdirs()
                    File resolv = new File(Helper.joinPathsEx(Constants.OSTYPE.WINDOWS,
                            aasdk.Config.getAutomationDir(), "temp", "resolv.conf"))
                    resolv.setText("nameserver ${adMachine.getIPAddress(false)}\nsearch ${adMachine.getDomain().toUpperCase()}")
                    if(!mach.uploadFile(resolv.getAbsolutePath(), "/etc/resolv.conf")) {
                        resultInfo = "Failure to upload /etc/resolv.conf to ${mach.getName()}"
                        logger.Error(resultInfo)
                        machineResults.put(machName, [result: false, message: resultInfo] as Map<String, ?>)
                        continue  //TODO::break out of our per-machine loop cuz our goose is already cooked
                    }
                    //Keep dhclient from updating resolv.conf with the dirtylab vlan DNS.  We have an AD for that.
                    String cmd="chattr +i /etc/resolv.conf"
                    AResult exeresult = mach.execute(cmd, 120, true, 2, false)
                    if (exeresult==null || exeresult.ResultType!=Constants.RESULT_TYPE.SUCCESS) {
                        resultInfo="Failure to make resolv.conf immutable on ${machName}"
                        logger.Error("Invalid ${machName} response to executeasync \"${cmd}\"")
                        machineResults.put(machName, [result: false, message: resultInfo] as Map<String, ?>)
                        continue  //TODO::break out of our per-machine loop cuz our goose is already cooked
                    }
                }

                if (mach.getOSType() == Constants.OSTYPE.MAC) {
                    // Fix /etc/resolv.conf on mac machines so it contains the folowing
                    // nameserver <ad IP addr>\nsearch CDA.BEA.LAB

                    // Sometimes /etc/resolv.conf is a symlink on Mac (i.e. Ventura). So
                    // move the symlink so that we can copy our own file
                    logger.Info("Removing old /etc/resolv.conf on ${mach.getName()}")
                    String backupCmd = "mv /etc/resolv.conf /etc/resolv.conf.old"
                    AResult backupResult = mach.execute(backupCmd, 120, true, 2, false)
                    if (backupResult==null || backupResult.ResultType!=Constants.RESULT_TYPE.SUCCESS) {
                        resultInfo="Failure to move old resolv.conf on ${machName}"
                        logger.Error("Invalid ${machName} response to executeasync \"${backupCmd}\"")
                        machineResults.put(machName, [result: false, message: resultInfo] as Map<String, ?>)
                        continue //TODO::break out of our per-machine loop cuz our goose is already cooked
                    }

                    logger.Info("Uploading new /etc/resolv.conf on ${mach.getName()}")
                    (new File(Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, aasdk.Config.getAutomationDir(), "temp"))).mkdirs()
                    File resolv = new File(Helper.joinPathsEx(Constants.OSTYPE.WINDOWS,
                            aasdk.Config.getAutomationDir(), "temp", "resolv.conf"))
                    resolv.setText("nameserver ${adMachine.getIPAddress(false)}\nsearch ${adMachine.getDomain().toUpperCase()}")
                    if(!mach.uploadFile(resolv.getAbsolutePath(), "/etc/resolv.conf")) {
                        resultInfo = "Failure to upload /etc/resolv.conf to ${mach.getName()}"
                        logger.Error(resultInfo)
                        machineResults.put(machName, [result: false, message: resultInfo] as Map<String, ?>)
                        continue  //TODO::break out of our per-machine loop cuz our goose is already cooked
                    }
                    //Keep dhclient from updating resolv.conf with the dirtylab vlan DNS.  We have an AD for that.
                    String cmd="chflags schg /etc/resolv.conf"
                    AResult exeresult = mach.execute(cmd, 120, true, 2, false)
                    if (exeresult==null || exeresult.ResultType!=Constants.RESULT_TYPE.SUCCESS) {
                        resultInfo="Failure to make resolv.conf immutable on ${machName}"
                        logger.Error("Invalid ${machName} response to executeasync \"${cmd}\"")
                        machineResults.put(machName, [result: false, message: resultInfo] as Map<String, ?>)
                        continue  //TODO::break out of our per-machine loop cuz our goose is already cooked
                    }
                }

                machineResults.put(machName, [result: true, message: "Success"] as Map<String, ?>)
            }
        }

        return machineResults
    }

    protected String reconfigureActiveDirectory(Machine ad, List<String> destDNS) {
        String resultInfo=null
        String adName = ad.getName()
        String adAddress = ad.getIPAddress(false)  //TODO:  Handle ipv6 and dual stack case properly
        logger.Info("Reconfiguring ActiveDirectory machine ${adName} at ${adAddress}")
        //Disable the system proxy
        boolean adResult = removeWinSystemProxy(ad)
        if(!adResult) {
            resultInfo = "Failure to disable proxy on ${adName}"
            logger.Error(resultInfo)
        } else {
            //Update DNS settings for AD NW adapters, make the adapters private, and flush DNS cache

            List<String> dnsToUse = ["127.0.0.1"] //TODO:  Handle ipv6 case where we don't use v4 for local name resolution (ipv6-only ACTIVEDIRECTORY machine)
            dnsToUse.addAll(destDNS)
            dnsToUse.add(DEFAULT_PUBLIC_DNS_IPV4) //TODO:  Handle ipv6 case where we don't use v4 for public name resolution (ipv6-only ACTIVEDIRECTORY machine)
            adResult = configureWinSystemNetAdapters(ad, dnsToUse, false)
            if(!adResult) {
                resultInfo = "Failure to set DNS on ${adName}"
                logger.Error(resultInfo)
            } else {
                //Update DNS forwarders to be destDNS, followed by the public DNS
                dnsToUse.clear()
                dnsToUse.addAll(destDNS)
                dnsToUse.add(DEFAULT_PUBLIC_DNS_IPV4) //TODO:  Handle ipv6 case where we don't use v4 for public name resolution (ipv6-only ACTIVEDIRECTORY machine)
                adResult = setDNSForwarders(ad, dnsToUse)
                if(!adResult) {
                    resultInfo = "Failure set DNS forwarders on ${adName}"
                    logger.Error(resultInfo)
                } else {
                    //reboot the AD and register success if it comes back
                    adResult = ad.rebootAndWaitForNra()
                    if(!adResult) {
                        resultInfo = "Failure reboot ${adName} and verify NRA is active"
                        logger.Error(resultInfo)
                    }
                }
            }
        }
        return resultInfo
    }

    protected boolean configureWinSystemNetAdapters(Machine mach, List<String> dnsAddresses, boolean forceNICsPrivate) {
        if (null==dnsAddresses || dnsAddresses.size()==0) {
            logger.Error("Bad DNS server list for configureWinSystemNetAdapters on ${mach.getName()}")
            return false
        }

        //Get the list of adapters on the machine using powershell "Get-NetAdapter -Name * -Physical | Select-Object -Property Name | Format-Table -HideTableHeaders"
        //Make each adapter 'private' if requested via 'forceNICsPrivate' parameter
        //Then Change the DNS setting:
        //  For the first adapter, issue 'interface ip set dns name="<adapter name>" source="static" address="<addr>"'
        //  For the subsequent adapters, issue 'interface ip add dns name="<adapter name>" source="static" address="<addr>"'
        //Finally, issue a DNS cache flush to ensure old addresses don't stick around
        String cmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Get-NetAdapter -Name * -Physical | Select-Object -Property Name | Format-Table -HideTableHeaders\""
        AResult exeresult = mach.execute(cmd,120, true, 3, true)
        if (exeresult==null) {
            logger.Error("Invalid ${mach.getName()} response to executeasync \"${cmd}\"")
            return false
        } else if (exeresult.ResultType!=Constants.RESULT_TYPE.SUCCESS) {
            logger.Error("${mach.getName()} response to executeasync \"${cmd}\": ${exeresult.getMessage()}")
            return false
        }
        //Now set the adapters to all be 'private' (if requested), set DNS servers for red, and flush the DNS cache
        List<String> adapters = (new StringReader(exeresult.getStdOut())).readLines().findAll{String adapter-> !adapter.isAllWhitespace()}
        for (String adapter: adapters) {

            //Force the NIC to be private (meaning the network is private and therefore any netbios name is advertised) if requested
            if (forceNICsPrivate) {
                cmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Set-NetConnectionProfile -InterfaceAlias '${adapter}' -NetworkCategory Private\""
                exeresult = mach.execute(cmd, 120, true, 3, true)
                if(exeresult == null) {
                    logger.Error("Invalid ${mach.getName()} response to executeasync \"${cmd}\"")
                    return false
                } else if(exeresult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                    logger.Error("${mach.getName()} response to executeasync \"${cmd}\": ${exeresult.getMessage()}")
                    return false
                }
                logger.Info("Successfully set network to private for ${mach.getName()}, adapter ${adapter}")
                logger.Trace("response:\n\r${exeresult.getStdOut()}")
            }

            //Next, Set the DNS server to be the specified set
            String addressSet = "'${dnsAddresses.join("','")}'"
            cmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Set-DnsClientServerAddress -InterfaceAlias '${adapter}' -ServerAddress (${addressSet})\""
            exeresult = mach.execute(cmd, 120, true, 3, true)
            if(exeresult == null) {
                logger.Error("Invalid ${mach.getName()} response to executeasync \"${cmd}\"")
                return false
            } else if(exeresult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                logger.Error("${mach.getName()} response to executeasync \"${cmd}\": ${exeresult.getMessage()}")
                return false
            }
            logger.Info("Successful set of DNS Server to ${addressSet} for ${mach.getName()}, adapter ${adapter}")
            logger.Trace("response:\n\r${exeresult.getStdOut()}")

            //Finally, flush the DNS cache to ensure we don't have old addresses there
            cmd = "ipconfig /flushdns"
            mach.execute(cmd, 120, true, 3, true)
            if(exeresult == null) {
                logger.Error("Invalid ${mach.getName()} response to executeasync \"${cmd}\"")
                return false
            } else if(exeresult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                logger.Error("${mach.getName()} response to executeasync \"${cmd}\": ${exeresult.getMessage()}")
                return false
            }
            logger.Info("Successfully flushed DNS cache on ${mach.getName()}")
            logger.Trace("response:\n\r${exeresult.getStdOut()}")

            logger.Info("Successfully set net adapters on ${mach.getName()} to use DNS [${dnsAddresses.join(", ")}]")
        }

        //This should be the only path to success.  All failures should short-circuit to return false, above.
        return true
    }

    protected boolean removeWinSystemProxy(Machine mach) {
        List<String> cmds = [
                "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"New-ItemProperty -path \'HKLM:Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings\' -Name ProxyEnable -PropertyType DWord -Value 0\"",
                "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Set-ItemProperty -path \'HKLM:Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings\' -Name ProxyEnable -Value 0\"",
                "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Set-ItemProperty -path \'HKCU:Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings\' -Name ProxyEnable -Value 0\"",
                //"powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Set-ItemProperty -Path \'HKCU:Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings\' -Name ProxyServer -Value \'\'\"",
                //"powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Set-ItemProperty -path \'HKCU:Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings\' -Name ProxyOverride -Value \'\'\""
            ]

        for (String cmd: cmds) {
            AResult exeresult = mach.execute(cmd, 30, true, 3, true)
            if(exeresult == null) {
                logger.Error("Invalid ${mach.getName()} response to executeasync \"${cmd}\"")
                return false
            } else if(exeresult.ResultType != Constants.RESULT_TYPE.SUCCESS) {
                logger.Error("${mach.getName()} response to executeasync \"${cmd}\": ${exeresult.getMessage()}")
                return false
            } else {
                logger.Info("Successfully executed proxy change on ${mach.getName()}: ${cmd}")
                logger.Trace("response:\n\r${exeresult.getStdOut()}")
            }
        }
        return true
    }

    protected boolean setDNSForwarders(Machine mach, List<String> forwarders) {
        String fwdList = "'${forwarders.join("','")}'"
        String cmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \"Set-DnsServerForwarder -IPAddress (${fwdList})"
        AResult exeresult = mach.execute(cmd,120, true, 3, true)
        if (exeresult==null) {
            logger.Error("Invalid ${mach.getName()} response to executeasync \"${cmd}\"")
            return false
        } else if (exeresult.ResultType!=Constants.RESULT_TYPE.SUCCESS) {
            logger.Error("${mach.getName()} response to executeasync \"${cmd}\": ${exeresult.getMessage()}")
            return false
        } else {
            logger.Info("Successfully set DNS forwarders on ${mach.getName()} DNS Server")
            logger.Trace("response:\n\r${exeresult.getStdOut()}")
        }
        return true
    }

    protected boolean rejoinDomain(Machine mach, String domain, String user, String pw) {
        //"Test-ComputerSecureChannel -Repair -Credential <local domain\addme please creds>"
        String cmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \""
        cmd += "Test-ComputerSecureChannel -Repair -Credential (New-Object System.Management.Automation.PSCredential('${domain}\\${user}', (ConvertTo-SecureString '${pw}' -AsPlainText -Force)))"
        cmd+="\""

        AResult exeresult = mach.execute(cmd,120, true, 3, true)
        if (exeresult==null) {
            logger.Error("Invalid ${mach.getName()} response to executeasync \"${cmd}\"")
            return false
        } else if (exeresult.ResultType!=Constants.RESULT_TYPE.SUCCESS) {
            logger.Error("${mach.getName()} response to executeasync \"${cmd}\": ${exeresult.getMessage()}")
            return false
        } else {
            String stdout=exeresult.getStdOut()
            if (stdout.toUpperCase().startsWith("TRUE")) {  //Test-ComputerSecureChanel returns $true or $false powershell values, which are always english 'true' or 'false' regardless of the OS language
                logger.Info("Successfully rejoined the domain from ${mach.getName()}")
                logger.Trace("response:\n\r${stdout}")
            } else {
                logger.Error("Failed to rejoin the domain from ${mach.getName()}")
                logger.Error("response:\n\r${stdout}")
                return false
            }
        }
        return true
    }

    protected boolean addDNSRecord(Machine adMachine, String name, String domain, String ipaddr) {
        //TODO:  Update for ipv6 handling.  ipaddr is presently assumed to be an ipv4 address
        String cmd = "powershell -ExecutionPolicy unrestricted -Noninteractive -Command \""
        cmd += "Add-DnsServerResourceRecordA -Name '${name}' -ZoneName '${domain}' -AllowUpdateAny -IPv4Address '${ipaddr}' -TimeToLive 01:00:00"
        cmd+="\""
        AResult exeresult = adMachine.execute(cmd, 120, true, 3, true)
        if (exeresult==null) {
            logger.Error("Invalid ${adMachine.getName()} response to executeasync \"${cmd}\"")
            return false
        } else if (exeresult.ResultType!=Constants.RESULT_TYPE.SUCCESS) {
            logger.Error("${adMachine.getName()} response to executeasync \"${cmd}\": ${exeresult.getMessage()}")
            return false
        } else {
            String stdout=exeresult.getStdOut()
            logger.Info("Successfully added ${name}.${domain} @ ${ipaddr} to DNS on ${adMachine.getName()}")
            logger.Trace("response:\n\r${stdout}")
        }
        return true
    }
}
