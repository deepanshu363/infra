package com.mcafee.mis.aasdk.common.http

import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseException
import com.mcafee.mis.aasdk.common.http.decorators.ResponseParseException
import org.apache.http.client.ClientProtocolException
import org.apache.http.client.methods.HttpDelete
import org.apache.http.client.methods.HttpGet
import org.apache.http.client.methods.HttpHead
import org.apache.http.client.methods.HttpOptions
import org.apache.http.client.methods.HttpPatch
import org.apache.http.client.methods.HttpPost
import org.apache.http.client.methods.HttpPut

/**
 * Extension to HttpBuilder that basically attempts to provide a slightly more
 * REST-ful face on top of HttpBuilder.  The differences between this class
 * and HttpBuilder are such:
 *
 * <ul>
 *   <li>Access to response headers.  All "request" methods on this class by
 *   default return an instance of {@link HttpResponseDecorator}, which allows for simple
 *   evaluation of the response.</li>
 *   <li>No streaming responses.  Responses are expected to either not carry data
 * (in the case of HEAD or DELETE) or be parse-able into some sort of object.
 *   That object is accessible via {@link HttpResponseDecorator#getData()}.</li>
 * </ul>
 *
 * <p>By default, all request method methods will return a {@link HttpResponseDecorator}
 * instance, which provides convenient access to response headers and the parsed
 * response body.  The response body is parsed based on content-type, identical
 * to how HttpBuilder's {@link HttpBuilder#defaultSuccessHandler default response handler} functions.</p>
 *
 * <p>Failed requests (i.e. responses which return a status code &gt 399) will
 * by default throw a {@link HttpResponseException}.  This exception may be used
 * to retrieve additional information regarding the response as well.</p>
 *
 * This class is based off of the original RestClient class from Http-Builder made by Tom Nichols
 */

public class RestClient extends HttpBuilder {

    RestClient(String defaultURI, Boolean ignoreSsl = false, int timeout = 600000) {
        this(defaultURI, null, -1, null, ignoreSsl, timeout)
    }
    RestClient(String defaultURI, String proxy, int proxyPort, String proxyProtocol, boolean ignoreSsl = false, int timeout = 600000) {
        super(defaultURI, proxy, proxyPort, proxyProtocol, ignoreSsl, timeout)
    }

    /**
     * <p>Convenience method to perform an HTTP GET request.  It will use the HttpBuilder's
     * {@link #getHandler() registered response handlers} to handle success or
     * failure status codes.  By default, the
     * {@link #defaultSuccessHandler(HttpResponseDecorator, Object)}
     * <code>success</code> response handler will return a decorated response
     * object that can be used to read response headers and data.</p>
     *
     * <p>A 'failed' response (i.e. any HTTP status code > 399) will be handled
     * by the registered 'failure' handler.
     * The {@link #defaultFailureHandler(HttpResponseDecorator, Object)
     * default failure handler} throws a {@link HttpResponseException}.</p>
     *
     * @see #defaultSuccessHandler(HttpResponseDecorator, Object)
     * @see #defaultFailureHandler(HttpResponseDecorator, Object)
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws URISyntaxException
     * @throws IOException
     * @throws org.apache.http.client.ClientProtocolException
     */
    public Object get( Map<String, ?> args, Closure responseClosure = null ) throws ClientProtocolException,
            IOException, URISyntaxException {
        return doRequest( new RequestConfigDelegate(this, args, auth, new HttpGet(), responseClosure ) )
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
     * @return a {@link HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object post( Map<String,?> args, Closure responseClosure = null )
            throws URISyntaxException, ClientProtocolException, IOException {
        return doRequest( new RequestConfigDelegate( this, args, auth, new HttpPost(), responseClosure ) )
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
     * @return a {@link HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object put( Map<String,?> args, Closure responseClosure = null ) throws URISyntaxException,
            ClientProtocolException, IOException {
        return doRequest( new RequestConfigDelegate(this, args, auth, new HttpPut(), responseClosure ) )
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
     * @return a {@link HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object patch( Map<String,?> args, Closure responseClosure = null ) throws URISyntaxException,
            ClientProtocolException, IOException {
        return doRequest( new RequestConfigDelegate(this, args, auth, new HttpPatch(), responseClosure ) )
    }

    /**
     * <p>Perform a HEAD request, often used to check preconditions before
     * sending a large PUT or POST request.</p>
     *
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object head( Map<String,?> args, Closure responseClosure = null ) throws URISyntaxException,
            ClientProtocolException, IOException {
        return doRequest( new RequestConfigDelegate(this, args, auth, new HttpHead(), responseClosure ) )
    }

    /**
     * <p>Perform a DELETE request.  This method does not accept a
     * <code>body</code> argument.</p>
     *
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object delete( Map<String,?> args, Closure responseClosure = null ) throws URISyntaxException,
            ClientProtocolException, IOException {
        return doRequest( new RequestConfigDelegate(this, args, auth, new HttpDelete(), responseClosure ) )
    }

    /**
     * <p>Perform an OPTIONS request.</p>
     *
     * @param args named parameters - see
     *  {@link HttpBuilder.RequestConfigDelegate#setPropertiesFromMap(Map)}
     * @return a {@link HttpResponseDecorator}, unless the default success
     *      handler is overridden.
     * @throws ClientProtocolException
     * @throws IOException
     * @throws URISyntaxException
     */
    public Object options( Map<String,?> args, Closure responseClosure = null ) throws ClientProtocolException,
            IOException, URISyntaxException {
        return doRequest( new RequestConfigDelegate(this, args, auth, new HttpOptions(), responseClosure ) )
    }

    /**
     * Returns an {@link HttpResponseDecorator}, which provides simplified
     * access to headers, response code, and parsed response body, as well as
     * the underlying {@link org.apache.http.HttpResponse} instance.
     */
    @Override
    protected HttpResponseDecorator defaultSuccessHandler( HttpResponseDecorator resp, Object data )
            throws ResponseParseException {
        resp.setData( super.defaultSuccessHandler( resp, data ) )
        return resp
    }

    /**
     * Throws an exception for non-successful HTTP response codes.  The
     * exception instance will have a reference to the response object, in
     * order to inspect status code and headers within the <code>catch</code>
     * block.
     * @param resp response object
     * @param data parsed response data
     * @throws HttpResponseException exception which can access the response
     *   object.
     */
    protected void defaultFailureHandler( HttpResponseDecorator resp, Object data )
            throws HttpResponseException {
        resp.setData( super.defaultSuccessHandler( resp, data ) )
        throw new HttpResponseException( resp )
    }
}
