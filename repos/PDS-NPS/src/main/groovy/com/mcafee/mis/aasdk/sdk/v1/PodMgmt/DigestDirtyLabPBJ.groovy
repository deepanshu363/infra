//file:noinspection DuplicatedCode
package com.mcafee.mis.aasdk.sdk.v1.PodMgmt

import com.mcafee.mis.aasdk.common.*
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus
import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse
import java.time.Instant

/**
 * Push a new PBJ to AASDK.  Pass the pbj json text in the POST body.
 * You must reboot (or restart AASDK service) after using this API or other API's will return bad info.
 * @version 1
 */
class DigestDirtyLabPBJ extends AASDKHttpServlet {
    /**
     * POST /PodMgmt/DigestDirtyLabPBJ
     *
     *      example POST data = <pbj json>
     *
     * @param data - Request body containing textual (json) pbj that should be ingested
     * @param restartService - optional boolean to indicate if AASDKService should be restarted after pbj ingested.  Defaults to true
     *
     * @return json { 'result': boolean, 'info': string }
     * @return 200 500(server error) 400(Bad Parameters)
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        //IMPORTANT: This API is designed to run on a controller that has been migrated to DirtyLab already.
        //PBJ passed to this method should be properly updated for dirtylab, including NW, Machine MorID's and IP addresses

        //IMPORTANT: In DirtyLab, we can not access the provisioning subsystem properly due to lack of DirtyLab
        // connectivity to VCenters.  ALWAYS SPECIFY queryProvisioning to be false if possible when making AASDK calls.

        Core aasdk = AASDKService.AASDK
        Logger logger = aasdk.Log
        logger.Info("DigestDirtyLabPBJ POST")

        int status = HttpStatus.ORDINAL_200_OK
        boolean result = false
        String resultInfo="Unknown"  //This should be always set below.  No need to initialize and create a warning.
        boolean restartService=true

        try {
            Map params = AASDKService.getParamsAndRequestBody(req, false)
            restartService=AASDKService.getBooleanParam(params, "restartService", true)
            AASDKService.AASDK.Log.Info("restartService is ${restartService.toString()}")

            String inPbj = AASDKService.getRequestBody(req.getInputStream())
            if (null != inPbj && !inPbj.isAllWhitespace()) {
                try {
                    //Load inPbj as json and ensure it's valid.  This will throw on failure
                    def inPbjObj = (new JsonSlurper()).parseText(inPbj)
                    inPbjObj["inDirtyLab"]=true //Add inDirtyLab = true field to the root of the json if it's not already there
                    inPbj = (new JsonBuilder(inPbjObj)).toPrettyString() // render the string again w the new field
                } catch(e) {
                    resultInfo="Exception parsing PBJ JSON sent in POST body: ${e.getMessage()}"
                    status=HttpStatus.ORDINAL_400_Bad_Request
                    logger.Error(resultInfo, e)
                    inPbj=null
                }

                if (null != inPbj) {
                    logger.Info("Successfully verified the sent pbj info and added inDirtyLab field")
                    //rename existing pbj to have .purple extension so we can keep a copy
                    //make a new writable props file and write our json there
                    String propFilePath = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS,
                            aasdk.Config.getProjectRoot(), aasdk.Config.getPropertiesFile())
                    String purplePropFilePath = "${propFilePath}.${Instant.now().toEpochMilli()}.purple"
                    File oldPropFile = new File(propFilePath)
                    if (oldPropFile.renameTo(purplePropFilePath)) {
                        File newPropFile = new File(propFilePath)
                        if (newPropFile.createNewFile() && newPropFile.setWritable(true)) {
                            newPropFile.write(inPbj)
                            logger.Info("New pbj written.  Reloading props file to test")
                            Config.reloadJSONProps()  //new public way to force pbj reload/sanity check.  If this faults, we're dealing with a bad pbj
                            resultInfo="Success"
                            result=true  //This should be the only path to true!
                        } else {
                            resultInfo="Can not create new properties file ${propFilePath}"
                            logger.Error(resultInfo)
                        }
                    } else {
                        resultInfo="Can not rename properties file ${propFilePath} to ${purplePropFilePath}"
                        logger.Error(resultInfo)
                    }
                }
            } else {
                resultInfo="PBJ JSON sent in POST body was null or empty"
                logger.Error(resultInfo)
            }
        } catch(Exception catchall) {
            resultInfo="Exception in DigestDirtyLabPBJ: ${catchall.getMessage()}"
            logger.Error(resultInfo, catchall)
            status = HttpStatus.ORDINAL_500_Internal_Server_Error
        }

        //Craft the result json, set status, and reply
        Map<String, ?> response = [result: result, info: resultInfo]
        resp.setContentType("application/json")
        resp.setStatus(status)
        JsonBuilder json = new JsonBuilder( response )
        resp.getWriter().print(json.toPrettyString())

        //We just responded.  But if we replaced the pbj, AASDKService needs a reset to digest the new pbj (new Core, OSLayer, SvcHelper)
        //Wait for sufficient time for the caller to get the response and then ensure AASDKService reloads critical info
        if (result && restartService) {
            Thread.sleep(Constants.secondsToMilliseonds(3))
            AASDKService.resetService()
        }
    }

}
