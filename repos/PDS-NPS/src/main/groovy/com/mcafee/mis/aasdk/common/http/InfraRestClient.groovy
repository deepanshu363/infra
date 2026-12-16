package com.mcafee.mis.aasdk.common.http

import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Helper
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonParserType
import groovy.json.JsonSlurper
import org.apache.http.client.ClientProtocolException
import org.apache.http.client.methods.HttpDelete
import org.apache.http.client.methods.HttpGet
import org.apache.http.client.methods.HttpHead
import org.apache.http.client.methods.HttpOptions
import org.apache.http.client.methods.HttpPatch
import org.apache.http.client.methods.HttpPost
import org.apache.http.client.methods.HttpPut

/**
 * Extension to RestClient that will use a specified proxy if a file named InfraProxySpec.json is in the automation folder of this machine
 *   If the InfraProxySpec.json file is absent, this class should behave EXACTLY like RestClient
 *   If the InfraProxySpec.json file is present, it should contain a JSON object with fields "proxy", "proxyPort", and "proxyProtocol"
 *   Here's an example of the proxyspec content:
 *   {
 *      "proxy": "4ewctrl.cda.bea.lab",
 *      "proxyPort": 1224,
 *      "proxyProtocol": "http",
 *      "portalUser": "cda\\jmsadmin",
 *      "portalToken": "Wouldnt-you-like-to-know"
 *  }
 *
 */

@SuppressWarnings('GrUnnecessaryPublicModifier')
public class InfraRestClient extends RestClient {
    private static String PROXYSPEC_FILENAME="InfraProxySpec.json"
    private static String proxySpec=null
    private static String proxy=null
    private static int proxyPort=-1
    private static String proxyProtocol=null
    private static String portalUser=null
    private static String portalToken=null

    InfraRestClient(String defaultURI, boolean ignoreSsl = false, int timeout = 600000) {
        this(defaultURI, null, -1, null, ignoreSsl, timeout)
    }

    InfraRestClient(String defaultURI, String proxy, int proxyPort, String proxyProtocol, boolean ignoreSsl = false, int timeout = 600000) {
        super(defaultURI, getProxyFromProxySpec(proxy), getProxyPortFromProxySpec(proxyPort), getProxyProtocolFromProxySpec(proxyProtocol), ignoreSsl, timeout)
    }

    public static String getProxyFromProxySpec(String proxy=null) {
        if(proxy == null && proxySpec==null) {
            setProxyParamsFromProxySpec()
        }
        return this.proxy
    }

    public static int getProxyPortFromProxySpec(int proxyPort=-1) {
        if(proxyPort == -1 && proxySpec==null) {
            setProxyParamsFromProxySpec()
        }
        return this.proxyPort
    }

    public static String getProxyProtocolFromProxySpec(String proxyProtocol=null) {
        if(proxyProtocol == null && proxySpec==null) {
            setProxyParamsFromProxySpec()
        }
        return this.proxyProtocol
    }

    public static String getPortalUserFromProxySpec() {
        if(proxySpec==null) {
            setProxyParamsFromProxySpec()
        }
        return this.portalUser
    }

    public static String getPortalTokenFromProxySpec() {
        if(proxySpec==null) {
            setProxyParamsFromProxySpec()
        }
        return this.portalToken
    }

    protected static boolean setProxyParamsFromProxySpec() {
        proxySpec = Helper.joinPathsEx(Constants.OSTYPE.WINDOWS, Config.getAutomationDirNps(Constants.OSTYPE.WINDOWS), PROXYSPEC_FILENAME)
        if(proxySpec != null) {
            File proxySpecFile = new File(proxySpec)
            if(proxySpecFile.exists()) {
                try {
                    JsonSlurper json = new JsonSlurper(type: JsonParserType.LAX)
                    def jsonObj = json.parse(proxySpecFile)
                    if(jsonObj != null) {
                        if("proxy" in jsonObj)
                            proxy = jsonObj["proxy"]
                        if("proxyPort" in jsonObj)
                            proxyPort = jsonObj["proxyPort"] as Integer
                        if("proxyProtocol" in jsonObj)
                            proxyProtocol = jsonObj["proxyProtocol"]
                        if("portalUser" in jsonObj)
                            portalUser = jsonObj["portalUser"]
                        if("portalToken" in jsonObj)
                            portalToken = jsonObj["portalToken"]
                        return true
                    }
                } catch (Exception e) {
                    //What is the best way to log when we don't have a core logger available yet?
                    //This doesn't work when we are just building our core instance (AASDKService.getAASDK() returns null):
                    // AASDKService.getAASDK().Log.Error("InfraRestClient::setProxyParamsFromProxySpec exception:  ", e)
                    printf("Error parsing proxySpec file ${proxySpec}")
                }
            } else {
                printf( "Warning: Attempting to use InfraRestClient without a proxy spec file!!")
            }
        }
        return false
    }

    public static Map<String, ?> getTokenHeaders() {
        String puser = getPortalUserFromProxySpec()
        String ptoken = getPortalTokenFromProxySpec()
        if (puser!=null && ptoken!=null) {
            return [apiUsername: puser,
                    apiToken   : ptoken]
        }
        return null
    }

    protected static Map<String, ?> addTokenHeaders(Map<String, ?>args) {
        Map<String, ?> additionalHeaders = getTokenHeaders()
        if (additionalHeaders!=null && additionalHeaders.size()>0) {
            if ("headers" in args) {
                Map<String, ?> newhdr = args["headers"] as Map<String, ?>
                newhdr.putAll(additionalHeaders)
            } else {
                args.put("headers", additionalHeaders)
            }
        }
        return args
    }

    /**
     * <p>Convenience method to perform an HTTP GET request.  It will use the HttpBuilder's
     * {@link #getHandler() registered response handlers} to handle success or
     * failure status codes.  By default, the
     * {@link #defaultSuccessHandler(com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator, Object)}
     * <code>success</code> response handler will return a decorated response
     * object that can be used to read response headers and data.</p>
     *
     * <p>A 'failed' response (i.e. any HTTP status code > 399) will be handled
     * by the registered 'failure' handler.
     * The {@link #defaultFailureHandler(com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator, Object)
     * default failure handler} throws a {@link com.mcafee.mis.aasdk.common.http.decorators.HttpResponseException}.</p>
     *
     * @see #defaultSuccessHandler(com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator, Object)
     * @see #defaultFailureHandler(com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator, Object)
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws URISyntaxException
     * @throws IOException
     * @throws org.apache.http.client.ClientProtocolException
     */
    public Object get( Map<String, ?> args, Closure responseClosure = null ) throws ClientProtocolException,
            IOException, URISyntaxException {
        args=addTokenHeaders(args)
        return super.get(args, responseClosure)
    }

    /**
     * <p>Convenience method to perform a POST request.</p>
     *
     * <p>The request body (specified by a <code>body</code> named parameter)
     * will be encoded based on the <code>requestContentType</code> named
     * parameter, or if none is given, the default
     * {@link HttpBuilder#defaultContentType content-type} for this instance.
     * </p>
     *
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object post( Map<String,?> args, Closure responseClosure = null )
            throws URISyntaxException, ClientProtocolException, IOException {
        args=addTokenHeaders(args)
        return super.post(args, responseClosure)
    }

    /**
     * <p> Convenience method to perform a PUT request.</p>
     *
     * <p>The request body (specified by a <code>body</code> named parameter)
     * will be encoded based on the <code>requestContentType</code> named
     * parameter, or if none is given, the default
     * {@link HttpBuilder#defaultContentType content-type} for this instance.
     * </p>
     *
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object put( Map<String,?> args, Closure responseClosure = null ) throws URISyntaxException,
            ClientProtocolException, IOException {
        args=addTokenHeaders(args)
        return super.put(args, responseClosure)
    }

    /**
     * <p> Convenience method to perform a PATCH request.</p>
     *
     * <p>The request body (specified by a <code>body</code> named parameter)
     * will be encoded based on the <code>requestContentType</code> named
     * parameter, or if none is given, the default
     * {@link HttpBuilder#defaultContentType content-type} for this instance.
     * </p>
     *
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object patch( Map<String,?> args, Closure responseClosure = null ) throws URISyntaxException,
            ClientProtocolException, IOException {
        args=addTokenHeaders(args)
        return super.patch(args, responseClosure)
    }

    /**
     * <p>Perform a HEAD request, often used to check preconditions before
     * sending a large PUT or POST request.</p>
     *
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object head( Map<String,?> args, Closure responseClosure = null ) throws URISyntaxException,
            ClientProtocolException, IOException {
        args=addTokenHeaders(args)
        return super.head(args, responseClosure)
    }

    /**
     * <p>Perform a DELETE request.  This method does not accept a
     * <code>body</code> argument.</p>
     *
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object delete( Map<String,?> args, Closure responseClosure = null ) throws URISyntaxException,
            ClientProtocolException, IOException {
        args=addTokenHeaders(args)
        return super.delete(args, responseClosure)
    }

    /**
     * <p>Perform an OPTIONS request.</p>
     *
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object options( Map<String,?> args, Closure responseClosure = null ) throws ClientProtocolException,
            IOException, URISyntaxException {
        args=addTokenHeaders(args)
        return super.options(args, responseClosure)
    }


}
