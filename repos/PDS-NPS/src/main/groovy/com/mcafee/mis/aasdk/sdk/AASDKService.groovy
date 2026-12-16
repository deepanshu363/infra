package com.mcafee.mis.aasdk.sdk

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.sdk.v1.AASDKv1
import com.mcafee.mis.aasdk.sdk.v2.AASDKv2
import groovy.json.JsonBuilder
import groovy.json.JsonSlurper
import org.mortbay.jetty.HttpStatus
import org.mortbay.jetty.Server
import org.mortbay.jetty.handler.AbstractHandler
import org.mortbay.jetty.handler.ResourceHandler
import org.mortbay.jetty.Handler
import org.mortbay.jetty.handler.ContextHandlerCollection
import org.mortbay.jetty.servlet.Context

import javax.servlet.ServletException
import javax.servlet.ServletInputStream
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Created by jnorman on 11/9/2016.
 *
 * REST Service for serving the AASDK API
 * Using Embedded Jetty
 * Expects --propsFile MyFile.json to determine what properties file to use
 *
 */
public class AASDKService {
    private static boolean m_isDev = false
    private static String m_propsFile = null

    private static Core m_aasdk
    private static OSLayer m_osLayer
    private static ServiceThreadHelper m_threads
    private static boolean run = false

    static void main(String[] args) {
        try {
            m_propsFile = System.getProperty("propsFile")
        } catch (Exception e) {
            throw new Exception("Unable to load jsonProps file: ${m_propsFile}: Exception: ${e}")
        }

        try {
            m_isDev = Boolean.parseBoolean(System.getProperty("isDev"))
        } catch (Exception e) {
            m_isDev = false
        }
        start(getCoreForStartup())
    }

    private static Core getCoreForStartup() {
        return new Core(false, m_isDev, m_propsFile, true, null, Constants.LOG_FILENAMES.AASDKSERVICE)
    }

    static resetService() {
        if(null != m_threads) {
            m_threads.finalize()
        }
        if(null != m_osLayer) {
            m_osLayer.finalize()
        }
        if(null != m_aasdk) {
            m_aasdk.finalize()
        }
        m_aasdk = getCoreForStartup()
        m_osLayer = new OSLayer(m_aasdk)
        m_threads = new ServiceThreadHelper(m_aasdk)
    }

    static Core getAASDK() {
        return m_aasdk
    }

    static OSLayer getOSLayer() {
        return m_osLayer
    }

    static ServiceThreadHelper getThreadHelper() {
        return m_threads
    }

    public static String getRequestBody(ServletInputStream inputStream) {
        StringBuilder stringBuilder = new StringBuilder()
        BufferedReader bufferedReader = null

        try {
            if (inputStream != null) {
                bufferedReader = new BufferedReader(new InputStreamReader(inputStream))
                char[] charBuffer = new char[128]
                int bytesRead
                while ((bytesRead = bufferedReader.read(charBuffer)) > 0) {
                    stringBuilder.append(charBuffer, 0, bytesRead)
                }
            } else {
                stringBuilder.append("")
            }
        } catch (IOException ex) {
            throw ex;
        } finally {
            if (bufferedReader != null) {
                try {
                    bufferedReader.close()
                } catch (IOException ex) {
                    throw ex;
                }
            }
        }

        return stringBuilder.toString()
    }

    static Map<String, Object> getParamsAndRequestBody(HttpServletRequest req, boolean readRequestBody = true) {
        Map<String, Object> allParams = new HashMap<>()
        if(readRequestBody) {
            JsonSlurper jsonSlurper = new JsonSlurper()
            String requestBody = AASDKService.getRequestBody(req.getInputStream())
            if(!requestBody.isEmpty()) {
                Map paramsFromReqBody = jsonSlurper.parseText(requestBody)
                allParams.putAll(paramsFromReqBody)
            }
        }
        Map paramsFromQueryStr = req.getParameterMap()
        for(String param : paramsFromQueryStr.keySet()) {
            if(paramsFromQueryStr.get(param).length == 1) {
                allParams.put(param, paramsFromQueryStr.get(param)[0])
            } else {
                allParams.put(param, paramsFromQueryStr.get(param))
            }
        }
        return allParams
    }

    static boolean getBooleanParam(Map req, String paramName, boolean defaultValue) {
        boolean toRet = defaultValue
        try {
            if(null != req && null != paramName && req.containsKey(paramName)) {
                toRet = Boolean.parseBoolean(req.get(paramName))
            }
        } catch (ignore) {

        }
        return toRet
    }

    static String getStringParam(Map req, String paramName, String defaultValue) {
        String toRet = defaultValue
        try {
            if(null != req && null != paramName && req.containsKey(paramName)) {
                toRet = req.get(paramName).toString()
            }
        } catch (ignore) {

        }
        return toRet
    }

    /* param value is a string containing a list of values separated by splitToken, return an ArrayList of strings */
    static ArrayList<String> getStringListParam(Map req, String paramName, ArrayList<String> defaultValue, String splitToken, boolean convertToUpperCase = true) {

        ArrayList<String> toRet = defaultValue
        try {
            if(null != req && null != paramName && req.containsKey(paramName)) {
                if(convertToUpperCase) {
                    toRet = new ArrayList<String>(Arrays.asList(req.get(paramName).toString().toUpperCase().split(splitToken)))
                } else {
                    toRet = new ArrayList<String>(Arrays.asList(req.get(paramName).toString().split(splitToken)))
                }
            }
        } catch (ignore) {

        }
        return toRet
    }

    /* param value contains a list of some type, return an arraylist of strings. */
    static ArrayList<String> getStringListParam(Map req, String paramName, ArrayList<String> defaultValue, boolean convertToUpperCase = true) {
        ArrayList<String> toRet = defaultValue
        try {
            if(null != req && null != paramName && req.containsKey(paramName)) {
                toRet = new ArrayList<String>()
                req.get(paramName).each {
                    if(convertToUpperCase) {
                        toRet.add(it.toString().toUpperCase())
                    } else {
                        toRet.add(it.toString())
                    }
                }
            }
        } catch (ignore) {

        }
        return toRet
    }

    static int getIntegerParam(Map req, String paramName, int defaultValue) {
        int toRet = defaultValue
        try {
            if(null != req && null != paramName && req.containsKey(paramName)) {

                toRet = Integer.parseInt(req.get(paramName))
            }
        } catch (ignore) {

        }
        return toRet
    }

    public static void writeJsonResponse(HttpServletResponse resp, Object jsonResponse, int httpStatus = HttpStatus.ORDINAL_200_OK) {
        try {
            m_aasdk.Log.Info("writeJsonResponse: ${jsonResponse}")
            JsonBuilder json = new JsonBuilder(jsonResponse)

            resp.setContentType("application/json")
            resp.setStatus(httpStatus)
            resp.getWriter().print(json.toPrettyString())
        } catch (Exception ex) {
            m_aasdk.Log.Error("Exception in writeJsonResponse", ex)
            resp.setStatus(HttpStatus.ORDINAL_500_Internal_Server_Error)
            resp.getWriter().print([message: ex.message])
        }
    }

    public static void start(Core aasdk) {
        m_aasdk = aasdk
        m_osLayer = new OSLayer(aasdk)
        m_threads = new ServiceThreadHelper(aasdk)
        // start the Jetty server, add each API path here
        run = true
        Server server = new Server(m_aasdk.Config.aasdkPort)

        Handler myLogHandle = new AASDKLoggerHandler()
        myLogHandle.setServer(server)
        server.addHandler(myLogHandle)

        // add context, copy AASDK v1 to add a new version
        Context contextv1 = AASDKv1.GetContext(server)
        Context contextv2 = AASDKv2.GetContext(server)
        //Context remoteContext = AASDKRemoteConnector.GetRemoteProxyContext(m_aasdk.Config.getAASDKInstallerDir())
        //Context ePORemoteContext = AASDKRemoteConnector.GetEpoRemoteContext()

        // register Schedulable tasks with aasdkv1 context
        AASDKv1.registerSchedulableTasks(contextv1)

        // set context handlers
        ContextHandlerCollection contexts = new ContextHandlerCollection()
        //Handler[] handList = [contextv1, contextv2, remoteContext, ePORemoteContext]
        Handler[] handList = [contextv1, contextv2]
        contexts.setHandlers(handList)
        // Add each handler individually. If we use server.setHandlers() it will nuke our AASDKLoggerHandler that we added above
        contexts.handlers.each {
            server.addHandler(it)
        }

        // serve the REST API documentation
        ResourceHandler resource_handler = new ResourceHandler()
        String[] welcomeFiles = ["index.html"]
        resource_handler.setWelcomeFiles(welcomeFiles)
        resource_handler.setResourceBase("./docs")
        server.addHandler(resource_handler)

        // Copy PodManager.bat to the root automation folder.
        // This is assumed to be a relative path from the automation root
        String batFile = "PodManager.bat"
        File root = new File( m_aasdk.Config.getAutomationDir())
        File source = new File( root, "automation\\wrappers\\${batFile}")
        File target = new File( root, batFile)
        if( root.exists() && source.exists() ) {
            Files.copy( source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } else {
            m_aasdk.Log.Warn("Unable to copy ${source.toString()} to ${target.toString()}")
        }


        // start server
        server.start()
        m_aasdk.Log.Info("Ready to rock.  Entering infinite sleep loop")
        // hang out until we are stopped
        while (run) {
            Thread.sleep(1000)
        }

        server.stop()
    }

    // TODO: this is not thread safe
    // Should probably do this in a better way... but it works for now
    @SuppressWarnings("GroovyUnusedDeclaration")
    public static void stop(String[] args) {
        run = false
    }
}

class AASDKLoggerHandler extends AbstractHandler {
    @Override
    void handle(String target, HttpServletRequest request, HttpServletResponse response, int dispatch) throws IOException, ServletException {
        if (request.getMethod() == "GET") {
            AASDKService.AASDK.Log.Trace("Handling Request: ${request.getMethod()} ${target} with params: ${request.getParameterMap()}")
        } else {
            AASDKService.AASDK.Log.Trace("Handling Request: ${request.getMethod()} ${target}")
        }
    }
}
