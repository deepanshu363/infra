package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.mcafee.mis.aasdk.app.epo.EPORemoteCommands
import com.mcafee.mis.aasdk.common.Constants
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
 * Provide the list of products reported by ePO for a Machine or list of Machines in the POD
 * @version 1
 */
public class GetReportedProducts extends AASDKHttpServlet {
    /**
     * GET /PodInfo/GetReportedProducts
     *
     * @param (Optional)roleType - AGENTHANDLER,CLIENT,CONTROLLER,DATABASE,DXLBROKER,EPO,MARSERVER,MWG,TIESERVER,UNKNOWN
     * @param (Optional)hostName - DE-W7x64106
     * @param NONE - If no parameters are passed in returns all machines reported products
     *
     * @return Map with hostname key containing Map with Product name key [ DE-W7x64106: [ MYPRODUCT: "1.0.0.231.1" ]]
     * @return If by hostName Map with Product name key [ MYPRODUCT: "1.0.0.231.1" ]
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // TODO: PERDP
        int status = HttpStatus.ORDINAL_200_OK
        def productProperties
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String roleType = AASDKService.getStringParam(params, "roleType", null)
        String hostName = AASDKService.getStringParam(params, "hostName", null)
        if (null != roleType) {
            productProperties = GetReportedProductsByRoleType(AASDKService.getAASDK(), Constants.ROLE_TYPE.valueOf(roleType.toUpperCase()))
        } else if (null != hostName) {
            productProperties = GetReportedProductsForMachine(AASDKService.getAASDK(), hostName)
        }
        else {
            productProperties = GetAllReportedProducts(AASDKService.getAASDK())
        }

        JsonBuilder json = new JsonBuilder(productProperties)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetReportedProductsByRoleType
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param roleType - com.mcafee.mis.aasdk.common.Constants.ROLE_TYPE
     *
     * @return Map with hostname key containing Map with Product name key [ DE-W7x64106: [ MYPRODUCT: "1.0.0.231.1" ]]
     */
    public static Map<String, Map<String, String>> GetReportedProductsByRoleType(Core aasdk, Constants.ROLE_TYPE roleType) {
        Map<String, Map<String, String>> reportedProducts = [:]
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk)
        ArrayList<Machine> machines = AASDKService.getOSLayer().getMachinesByRole(roleType)

        machines.each {
            try {

                Map<String, String> reportedProductsForMachine = [:]

                if (it.role == roleType) {
                    if(it.role == Constants.ROLE_TYPE.EPO) {
                        it.ipAddresses
                        reportedProductsForMachine["EPO"] = remoteCommands.GetEpoVersion()
                    } else {
                        def productProperties = remoteCommands.GetProductProperties(it.name)
                        productProperties.each {
                            reportedProductsForMachine[it.value.get("ProductProperties").get("ProductCode").get("PValue").toString()] = it.value.get("ProductProperties").get("productversion").get("PValue").toString()
                        }
                    }
                    reportedProducts[it.name] = reportedProductsForMachine
                }
            } catch(Exception e) {
                aasdk.Log.Debug("Exception when trying to get product properties for machine: ${it.name}")
                aasdk.Log.Debug(e)
            }
        }

        return reportedProducts
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetReportedProductsForMachine
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     * @param hostName - host name of the machine as it appears in ePO
     *
     * @return Map with Product name key [ MYPRODUCT: "1.0.0.231.1" ]
     */
    public static Map<String, String> GetReportedProductsForMachine(Core aasdk, String hostName) {
        Map<String, String> reportedProducts = [:]
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk)

        try {
            ArrayList<Machine> machines = AASDKService.getOSLayer().getMachines()
            machines.each {
                if(it.name == hostName) {
                    if(it.role == Constants.ROLE_TYPE.EPO) {
                        reportedProducts["EPO"] = remoteCommands.GetEpoVersion()
                    } else {
                        def productProperties = remoteCommands.GetProductProperties(hostName)
                        productProperties.each {
                            reportedProducts[it.value.get("ProductProperties").get("ProductCode").get("PValue").toString()] = it.value.get("ProductProperties").get("productversion").get("PValue").toString()
                        }
                    }
                }
            }
        } catch(Exception e) {
            aasdk.Log.Debug("Exception when trying to get product properties for machine: ${hostName}")
            aasdk.Log.Debug(e)
        }

        return reportedProducts
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodInfo.GetAllReportedProducts
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return Map with hostname key containing Map with Product name key [ DE-W7x64106: [ MYPRODUCT: "1.0.0.231.1" ]]
     */
    public static Map<String, Map<String, String>> GetAllReportedProducts(Core aasdk) {
        Map<String, Map<String, String>> reportedProducts = [:]
        EPORemoteCommands remoteCommands = new EPORemoteCommands(aasdk)
        ArrayList<Machine> machines = AASDKService.getOSLayer().getMachines()

        machines.each {
            try {
                Map<String, String> reportedProductsForMachine = [:]
                if (it.role == Constants.ROLE_TYPE.EPO) {
                    reportedProductsForMachine["EPO"] = remoteCommands.GetEpoVersion()
                } else {
                    def productProperties = remoteCommands.GetProductProperties(it.name)
                    productProperties.each {
                        reportedProductsForMachine[it.value.get("ProductProperties").get("ProductCode").get("PValue").toString()] = it.value.get("ProductProperties").get("productversion").get("PValue").toString()
                    }
                }
                reportedProducts[it.name] = reportedProductsForMachine
            } catch(Exception e) {
                aasdk.Log.Debug("Exception when trying to get product properties for machine: ${it.name}")
                aasdk.Log.Debug(e)
            }
        }

        return reportedProducts
    }
}
