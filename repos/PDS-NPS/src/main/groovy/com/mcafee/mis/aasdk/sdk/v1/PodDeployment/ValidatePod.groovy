package com.mcafee.mis.aasdk.sdk.v1.PodDeployment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.PodValidator
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Run the POD Validator to make sure that everything was deployed properly
 * @version 1
 */
public class ValidatePod extends AASDKHttpServlet {
    /**
     * GET /PodDeployment/ValidatePod
     *
     * @return List of String in json form containing any errors found
     * @return 200
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        ArrayList<String> errors = Validate(AASDKService.AASDK)
        boolean result = false
        def results = [:]

        if (null == errors || errors.size() == 0) {
            result = true
        } else {
            AASDKService.AASDK.Log.Info("Found Errors during POD validation:")
            errors.each {
                AASDKService.AASDK.Log.Info(it)
            }
        }

        results['result'] = result
        results['errors'] = errors
        if (null == errors || errors.size() == 0) {
            results['message'] = errors
        } else {
            results['message'] = errors.pop()
        }

        JsonBuilder json = new JsonBuilder(results)

        AASDKService.AASDK.Log.Info(json.toPrettyString())

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodDeployment.Validate
     *
     * @param aasdk - an instance of com.mcafee.mis.aasdk.common.Core
     *
     * @return ArrayList<String> containing any errors found
     */
    public static ArrayList<String> Validate(Core aasdk) {
        try {
            AppLayer appLayer = new AppLayer(aasdk, false)
            PodValidator podValidator =  new PodValidator(aasdk,appLayer)
            return podValidator.validate()
        } catch(Exception ex) {
            aasdk.Log.Error(ex.message)
            ArrayList<String> exceptionList = new ArrayList<String>()
            exceptionList.add("Encountered an exception while running POD Validator")
            return exceptionList
        }
    }
}
