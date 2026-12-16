package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus
import javax.servlet.ServletException
import javax.servlet.http.*

/**
 * Add a list of machines to a POD
 * @version 1
 */
public class AddMachines extends AASDKHttpServlet {

    /**
     * POST /PodMgmt/AddMachines
     *
     *
     POST data =
     {
        machines": [
             {
                 "masterVM": "EGBCM930055",
                 "name": "ECBCM93Z4-10007",
                 "os_type": "Windows",
                 "os_version": "WIN10",
                 "role_type": "CLIENT",
                 "delayProvision": false,
                 "bitness": "X64",
                 "provisioning": "NO_OP",
                 "managed": false,
                 "domain": "ede.bea.lab",
                 "ip": "10.27.31.76"
             }
        ]
     }
     * @return Boolean True
     * @return 200 400(Bad Parameters)
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

        Core aasdk = AASDKService.getAASDK()
        OSLayer osLayer = AASDKService.getOSLayer()

        int statusOk = HttpStatus.ORDINAL_200_OK
        int statusBadRequest = HttpStatus.ORDINAL_400_Bad_Request
        resp.setContentType("application/json")

        try {
            Map params = AASDKService.getParamsAndRequestBody(req)
            ArrayList<Object> machinesData = params.get('machines')
            ArrayList<Machine> existingMachines = osLayer.getMachines()
            ArrayList<Machine> machines = new ArrayList<Machine>()

            machinesData.each {
                MachineInfo machineToAddInfo = new MachineInfo(it)
                aasdk.Log.Debug("MachineInfo : ${machineToAddInfo}")
                Machine machineToAdd = new Machine(aasdk, machineToAddInfo)
                if(!DoesMachineExist(machineToAdd, existingMachines)) {
                    aasdk.Log.Info("Machine to Add: ${machineToAdd.getName()}")
                    machines.add(machineToAdd)
                } else {
                    aasdk.Log.Warn("Machine ${machineToAdd.getName()} already added.")
                }
            }

            aasdk.Log.Info(machines)
            // Add the machines to the Config via OSLayer
            if(osLayer.addMachines(machines, true)) {
                aasdk.Log.Info("Added ${machines.size()} to the POD")
                // Create and send Response
                resp.setStatus(statusOk)
                resp.getWriter().print(true)
            } else {
                throw new Exception("Failed to add machines ${machines.toString()}")
            }

        } catch (Exception e) {
            aasdk.Log.Error("Error adding Machines : ${e.toString()}")
            // Create and send Response
            resp.setStatus(statusBadRequest)
            resp.getWriter().print(false)
        }

    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.AddMachines.DoesMachineExist
     *
     * @param machine - an instance of com.mcafee.mis.aasdk.os.Machine
     * @param machinesToCheck - an instance of ArrayList<com.mcafee.mis.aasdk.os.Machine>
     * @return Boolean
     */
    static Boolean DoesMachineExist(Machine machine, ArrayList<Machine> machinesToCheck) {
        AASDKService.getAASDK().Log.Info("Checking for ${machine.getName()}")
        Boolean toReturn = false
        for(Machine check in machinesToCheck) {
            if(check.getName().toUpperCase() == machine.getName().toUpperCase()) {
                toReturn = true
                return toReturn
            }
        }
        return toReturn
    }

}
