package com.mcafee.mis.aasdk.sdk.v1.PodDeployment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServlet
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

/**
 * Get the BAT script file as text that will pull NRA from the controller.
 */
class GetNRABootstrap extends AASDKHttpServlet {
/**
 * GET /PodDeployment/GetNRABootstrap
 *
 * @return plain text
 * @return 200
 */

    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK

        AppLayer appLayer = new AppLayer(AASDKService.AASDK)
        ArrayList<Machine> controllerMachines = appLayer.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.CONTROLLER)
        String controllerFQDN = null
        if(!controllerMachines.isEmpty()){
            controllerFQDN =  controllerMachines[0].getIpAddresses()[0]
        }
        Credential domainCreds = AASDKService.AASDK.getConfig().getCredentials(Constants.CREDENTIAL_TYPE.DOMAIN)
        String domain =  domainCreds.getDomain()
        String password =  domainCreds.getPassword()
        String userName =  domainCreds.getUsername()
        String nraPort =  AASDKService.AASDK.getConfig().getNRAPort()
        ArrayList<AppLayerItem> nra64Bit = AASDKService.AASDK.getConfig().getAppLayerItemsByName("NativeRestAgent").findAll {
            it.artifactId.contains("NRAWin64RelExe")
        }
        ArrayList<AppLayerItem> nra32Bit = AASDKService.AASDK.getConfig().getAppLayerItemsByName("NativeRestAgent").findAll {
            it.artifactId.contains("NRAWin32RelExe")
        }

        AASDKService.AASDK.Log.Debug("Nra64Bit applayeritem" + nra64Bit[0].toString())
        AASDKService.AASDK.Log.Debug("Nra32Bit applayeritem" + nra32Bit[0].toString())

        String nra64Path = appLayer.downloadAppLayerItem(nra64Bit[0])
        String root64Dir =  nra64Path.tokenize("\\")[0]
        String nra64Dir =  new File(nra64Path).getParent().replace(root64Dir,"${root64Dir}\$")

        AASDKService.AASDK.Log.Debug("Nra 64 bit path is " +  nra64Dir)

        String nra32Path = appLayer.downloadAppLayerItem(nra32Bit[0])
        String root32Dir =  nra32Path.tokenize("\\")[0]
        String nra32Dir =  new File(nra32Path).getParent().replace(root32Dir,"${root32Dir}\$")
        AASDKService.AASDK.Log.Debug("Nra 32 bit path is " +  nra32Dir)

        String nraBootstrapBat =
                "@ECHO OFF\n" +

                        "tasklist /FI \"IMAGENAME eq NativeRestAgent.exe\" 2>NUL | find /I /N \"NativeRestAgent.exe\">NUL \n" +
                        "if \"%ERRORLEVEL%\"==\"0\" (\n" +
                        "    ECHO NRA is already running\n" +
                        "    exit /b 0\n" +
                        "\t)\n" +
                        "for /f %%i in ('echo %PROCESSOR_ARCHITECTURE% ') do set bitness=%%i\n" +
                        "echo %bitness%\n" +
                        "\n" +
                        "net use \\\\${controllerFQDN} ${password} /user:${domain}\\${userName}\n" +
                        "set ret=%ERRORLEVEL%\n" +
                        "IF %ret% NEQ 0 (\n" +
                        "  ECHO connection to \\\\${controllerFQDN} failed with %ret%\n" +
                        ")\n" +
                        "\n" +
                        "IF bitness == \"AMD64\" (\n" +
                        "   xcopy \\\\${controllerFQDN}\\${nra64Dir} ${AASDKService.AASDK.Config.getAutomationDir()}  /Y\n" +
                        "   set ret=%ERRORLEVEL%\n" +
                        "   IF %ret%  NEQ 0 (\n" +
                        "    ECHO Xcopy of NRA artifact failed with %ret%\n" +
                        "   )\n" +
                        ") ELSE (\n" +
                        "     xcopy \\\\${controllerFQDN}\\${nra32Dir} ${AASDKService.AASDK.Config.getAutomationDir()}  /Y\n" +
                        "     set ret=%ERRORLEVEL%\n" +
                        "     IF %ret%  NEQ 0 (\n" +
                        "     ECHO Xcopy of NRA artifact failed with %ret%\n" +
                        "   )\n" +
                        " )\n" +
                        "\n" +
                        "\n" +
                        "net use /delete \\\\${controllerFQDN}\n" +
                        "set ret=%ERRORLEVEL%\n" +
                        "IF %ret%  NEQ 0 (\n" +
                        "   ECHO deletion of package master connection failed with %ret%\n" +
                        ")\n" +
                        "\n" +
                        "C:\\\\windows\\\\system32\\\\netsh.exe firewall add portopening tcp ${nraPort} NRA enable all\n" +
                        "set ret=%ERRORLEVEL%\n" +
                        "IF %ret%  NEQ 0 (\n" +
                        "   ECHO netsh port opening failed with %ret%\n" +
                        ")\n" +
                        "${AASDKService.AASDK.Config.getAutomationDir()}\\NRA\\NativeRestAgent.exe ${nraPort} ${AASDKService.AASDK.Config.getAutomationDir()}\\NRA\\Logs\n" +
                        "set ret=%ERRORLEVEL%\n" +
                        "IF %ret%  NEQ 0 (\n" +
                        "   ECHO netsh port opening failed with %ret%\n" +
                        ")"

        resp.setContentType("application/text")
        resp.setStatus(status)
        resp.getWriter().print(nraBootstrapBat)

    }
}