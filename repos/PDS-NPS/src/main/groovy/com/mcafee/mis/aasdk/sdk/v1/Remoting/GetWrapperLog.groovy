package com.mcafee.mis.aasdk.sdk.v1.Remoting

import com.hierynomus.smbj.share.Directory
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.MachineData
import com.mcafee.mis.aasdk.common.MachineInfo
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
import java.text.SimpleDateFormat

/**
 * Get the wrapper logs, if there are multiple, the most recent will be the first element
 * @version 1
 */
public class GetWrapperLog extends AASDKHttpServlet {
    /**
     * GET /Remoting/GetWrapperLog
     *
     * @example http://localhost:7071/v1/Remoting/GetWrapperLog
     *
     * @return ArrayList of Strings as JSON of fully qualified filenames
     * @return 200 404(Not Found)
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setStatus(HttpStatus.ORDINAL_200_OK)
        ArrayList<String> wrapperLogs = new ArrayList<String>()

        String wrapperLogLocation = AASDKService.getAASDK().Config.getWrapperLogDirectory()
        File wrapperDir = new File(wrapperLogLocation)
        if(wrapperDir.exists()) {
            def allFiles = wrapperDir.listFiles()?.sort{a, b ->
                -(a.lastModified() <=> b.lastModified())
            }
            allFiles.each{
                wrapperLogs.add(it.toString())
            }
            if(wrapperLogs.size() == 0) {
                resp.setStatus(HttpStatus.ORDINAL_404_Not_Found)
            }
        } else {
            resp.setStatus(HttpStatus.ORDINAL_404_Not_Found)
        }

        JsonBuilder json = new JsonBuilder(wrapperLogs)

        resp.setContentType("application/json")
        resp.getWriter().print(json.toPrettyString())
    }
}