package com.mcafee.mis.aasdk.sdk.v1.PodInfo

import com.hierynomus.smbj.share.File
import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.RadarItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import org.apache.tools.ant.util.PackageNameMapper
import org.mortbay.jetty.HttpStatus
import java.io.File

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

class GetPackageRadarId extends AASDKHttpServlet {

    /**
     * GET /PodMgmt/GetPackages
     *
     * param - productName
     * param - productVersion (Optional/3.0.1.186)
     * param - packageName (Optional/DXL_____1000)
     * param - packageVersion (Optional/3.0.1)
     *
    */

    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        Map params = AASDKService.getParamsAndRequestBody(req, false)
        String productName = AASDKService.getStringParam(params, "productName", null)
        String productVersion = AASDKService.getStringParam(params, "productVersion", null)
        String packageName = AASDKService.getStringParam(params, "packageName", null)
        String packageVersion = AASDKService.getStringParam(params, "packageVersion", null)
        ArrayList<AppLayerItem> extensions = null

        if(null == productName || productName == "") {
            status = HttpStatus.ORDINAL_400_Bad_Request
        } else {
            extensions = getPackageRadarId(AASDKService.getAASDK(), productName, productVersion, packageName, packageVersion)
        }
        JsonBuilder json = new JsonBuilder(extensions)

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }

    /**
     * com.mcafee.mis.aasdk.sdk.v1.PodMgmt.getPackageRadarId
     *
     * param - productName
     * param - productVersion (Optional)
     * param - packageName (Optional)
     * param - packageVersion (Optional)
     *
     * @return ArrayList<RadarItem>
     */
    static ArrayList<String> getPackageRadarId(Core aasdk, String productName, String productVersion = null, String packageName = null, String packageVersion = null) {

        AppLayer appLayer = new AppLayer(aasdk)
        String trimmedProductVersion
        if(null != productVersion) {
            ArrayList<String> productVersionTuple = productVersion.tokenize(".")

            if(productVersionTuple.size() > 4) {
                trimmedProductVersion = productVersionTuple.subList(0,4).join(".")
            } else {
                trimmedProductVersion = productVersion
            }
        } else {
            trimmedProductVersion = productVersion
        }

        String trimmedPackageVersion
        if(null != packageVersion) {
            ArrayList<String> packageVersionTuple = packageVersion.tokenize(".")

            if(packageVersionTuple.size() > 3) {
                trimmedPackageVersion = packageVersionTuple.subList(0,3).join(".")
            } else {
                trimmedPackageVersion = packageVersion
            }
        } else {
            trimmedPackageVersion = packageVersion
        }

        ArrayList<AppLayerItem> packages = aasdk.Config.getPackagesByProductNameAndVersion(productName)
        ArrayList<RadarItem> radar = new ArrayList()

        packages.each { pkg ->
            String localPath = new File(appLayer.downloadAppLayerItem( pkg)).getParentFile()
            File radarFile = new File("${localPath}\\${Constants.RadarIdFile}")

            if (radarFile.exists()) {
                radar.add( new RadarItem( pkg.getName(), pkg.getVersion(), pkg.getArtifactId(), pkg.getArtifactVBP(), radarFile.text.trim() ))
            } else {
                radar.add( new RadarItem( pkg.getName(), pkg.getVersion(), pkg.getArtifactId(), pkg.getArtifactVBP(), null ))
            }
        }

        return radar
    }
}
