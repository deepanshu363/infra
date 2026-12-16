package com.mcafee.mis.aasdk.sdk.v1.Products.MDE

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

import com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetReportedProducts
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands

/**
 * AllowOnlyUsedSectorsForEncryption
 * @version 1
 */
class AllowOnlyUsedSectorsForEncryption extends AASDKHttpServlet {
    /**
     * GET /Products/MDE/AllowOnlyUsedSectorsForEncryption
     *
     * @param policyName (optional - defaults to "My Default") - String - the name of the policy to modify
     * @return Task details {"Status":boolean,"Details":""}
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        def retValue = null

        Map params = AASDKService.getParamsAndRequestBody(req)
        String policyName = AASDKService.getStringParam(params, "policyName", "My Default")

        retValue = allowEncryptUsedSectors(AASDKService.AASDK, policyName)
        if(!retValue) {
            // We should only get here when retValue is empty or null - which is NEVER.
            retValue = ["status": false, "message": "allowEncryptUsedSectors() - unexpected error."]
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(new JsonBuilder(retValue).toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.Products.MDE.updatePolicyToAllowOnlyUsedSectorsForEncryption
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return Booleam true/false
     */
    public static Map allowEncryptUsedSectors(Core aasdk, String policyName = "My Default") {

        ArrayList<MachineData> epoMachines =  AASDKService.getOSLayer().getMachineDatasByRole(Constants.ROLE_TYPE.EPO)
        aasdk.Log.Info("AllowOnlyUsedSectorsForEncryption | updatePolicyToAllowOnlyUsedSectorsForEncryption : Target ePO :"+epoMachines.toString())
        if(epoMachines.isEmpty()) {
            aasdk.Log.Error("AllowOnlyUsedSectorsForEncryption | updatePolicyToAllowOnlyUsedSectorsForEncryption : No ePO machines found")
            return ["status":false, "message":"No ePO machines found"]
        }

        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk, epoMachines[0].hostName)
        if(!remoteCommands.mdeUseOnlyUsedSectorsForEncryption(policyName)) {
            aasdk.Log.Error("AllowOnlyUsedSectorsForEncryption | updatePolicyToAllowOnlyUsedSectorsForEncryption : Encrypt used sectors only : Failed")
            return ["status":false, "message":"Failed to update policy - "+policyName]
        } else {
            aasdk.Log.Info("AllowOnlyUsedSectorsForEncryption | updatePolicyToAllowOnlyUsedSectorsForEncryption : Encrypt used sectors only : Success")
            return ["status":true, "message":"Policy - "+policyName+" - updated successfully"]
        }
    }
}
