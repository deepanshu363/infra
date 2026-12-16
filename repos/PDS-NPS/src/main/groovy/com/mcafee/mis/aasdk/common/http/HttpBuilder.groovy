package com.mcafee.mis.aasdk.common.http

import com.mcafee.mis.aasdk.os.provision.TrustAllTrustManager

import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseDecorator
import com.mcafee.mis.aasdk.common.http.decorators.HttpResponseException
import com.mcafee.mis.aasdk.common.http.decorators.ResponseParseException

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.http.Header
import org.apache.http.HttpEntity
import org.apache.http.HttpEntityEnclosingRequest
import org.apache.http.HttpHost
import org.apache.http.HttpResponse
import org.apache.http.NameValuePair
import org.apache.http.client.ClientProtocolException
import org.apache.http.client.HttpClient
import org.apache.http.client.ResponseHandler
import org.apache.http.client.config.RequestConfig
import org.apache.http.client.methods.HttpRequestBase
import org.apache.http.client.protocol.HttpClientContext
import org.apache.http.client.utils.URIBuilder
import org.apache.http.config.SocketConfig
import org.apache.http.impl.client.CloseableHttpClient
import org.apache.http.impl.client.HttpClientBuilder
import org.apache.http.impl.client.HttpClients
import org.apache.http.message.BasicNameValuePair
import org.apache.http.protocol.HttpContext
import org.apache.http.util.EntityUtils
import org.codehaus.groovy.runtime.IOGroovyMethods
import org.codehaus.groovy.runtime.MethodClosure

import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSession

/** <p>
 * Groovy DSL for easily making HTTP requests, and handling request and response
 * data.  This class adds a number of convenience mechanisms built on top of
 * Apache HTTPClient for things like URL-encoded POSTs and REST requests that
 * require building and parsing JSON or XML.  Convenient access to a few common
 * authentication methods is also available.</p>
 *
 *
 * <h3>Conventions</h3>
 * <p>HTTPBuilder has properties for default headers, URI, contentType, etc.
 * All of these values are also assignable (and in many cases, in much finer
 * detail) from the {@link com.mcafee.mis.aasdk.common.http.HttpBuilder.RequestConfigDelegate} as well.  In any cases where the value
 * is not set on the delegate (from within a request closure,) the builder's
 * default value is used.  </p>
 *
 * <p>For instance, any methods that do not take a <code>uri</code> parameter
 * assume you will set the <code>uri</code> property in the request closure or
 * use HTTPBuilder's assigned {@link #defaultURI}.</p>
 *
 *
 * <h3>Response Parsing</h3>
 * <p>By default, HTTPBuilder uses {@link ContentType#ANY} as the default
 * content-type.  This means the value of the request's <code>Accept</code>
 * header is <code>&#42;/*</code>, and the response parser is determined
 * based on the response <code>content-type</code> header. </p>
 *
 * <p><strong>If</strong> any contentType is given (either in
 * the Http.Builder.Development.MyHttpBuilder.HttpBuilder.RequestConfigDelegate or as a request method parameter), the
 * builder will attempt to parse the response using that content-type,
 * regardless of what the server actually responds with.  </p>
 *
 *
 * <h3>Examples:</h3>
 * Perform an HTTP GET and print the response:
 * <pre>
 *   def http = new HTTPBuilder('http://www.google.com')
 *
 *   http.get( path : '/search',
 *             contentType : TEXT,
 *             query : [q:'Groovy'] ) { resp, reader ->
 *     println "response status: ${resp.statusLine}"
 *     println 'Response data: -----'
 *     System.out << reader
 *     println '\n--------------------'
 *   }
 * </pre>
 *
 * Long form for other HTTP methods, and response-code-specific handlers.
 * This is roughly equivalent to the above example.
 *
 * <pre>
 *   def http = new HTTPBuilder('http://www.google.com/search?q=groovy')
 *
 *   http.request( GET, TEXT ) { req ->
 *
 *     // executed for all successful responses:
 *     response.success = { resp, reader ->
 *       println 'my response handler!'
 *       assert resp.statusLine.statusCode == 200
 *       println resp.statusLine
 *       System.out << reader // print response stream
 *     }
 *
 *     // executed only if the response status code is 401:
 *     response.'404' = { resp ->
 *       println 'not found!'
 *     }
 *   }
 * </pre>
 *
 * You can also set a default response handler called for any status
 * code > 399 that is not matched to a specific handler. Setting the value
 * outside a request closure means it will apply to all future requests with
 * this HTTPBuilder instance:
 * <pre>
 *   http.handler.failure = { resp ->
 *     println "Unexpected failure: ${resp.statusLine}"
 *   }
 * </pre>
 *
 *
 * And...  Automatic response parsing for registered content types!
 *
 * <pre>
 *   http.request( 'http://ajax.googleapis.com', GET, JSON ) {
 *     uri.path = '/ajax/services/search/web'
 *     uri.query = [ v:'1.0', q: 'Calvin and Hobbes' ]
 *
 *     response.success = { resp, json ->
 *       assert json.size() == 3
 *       println "Query response: "
 *       json.responseData.results.each {
 *         println "  ${it.titleNoFormatting} : ${it.visibleUrl}"
 *       }
 *     }
 *   }
 * </pre>
 *
 *
 * This class is based off of the original Http-Builder library made by Tom Nichols
 */

public class HttpBuilder {
    protected final Log log = LogFactory.getLog( getClass() ); //due to the nature of the way aasdk logs, currentlly this will only ever print warnings and errors

    private HttpClient client
    protected String defaultURI
    protected AuthConfig auth = new AuthConfig(this);
    protected boolean autoAcceptHeader = true
    protected Object defaultContentType = ContentType.ANY
    protected Object defaultRequestContentType = null
    protected final Map<Object,Object> defaultRequestHeaders = new StringHashMap<Object>()
    protected final Map<Object,Closure> defaultResponseHandlers = new StringHashMap<Closure>( buildDefaultResponseHandlers() )

    protected EncoderRegistry encoders = new EncoderRegistry()
    protected ParserRegistry parsers = new ParserRegistry()

    protected static String jsonPatchContent = "application/json-patch+json"

    public HttpBuilder(String defaultURI, Boolean ignoreSsl = false, int timeout = 600000) {
        this(defaultURI,null,-1,null, ignoreSsl, timeout)
    }
    public HttpBuilder(String defaultURI, String proxy, int proxyPort, String proxyProtocol, boolean ignoreSsl = false, int timeout = 600000) {
        this.defaultURI = defaultURI
        HttpClientBuilder hc = HttpClients.custom()
        SocketConfig sc = SocketConfig.custom().setSoTimeout(timeout).build()
        RequestConfig rc;
        if(proxy != null){
            rc = RequestConfig.custom().setConnectTimeout(timeout).setSocketTimeout(timeout).setProxy(new HttpHost(proxy, proxyPort, proxyProtocol)).build()
        } else {
            rc = RequestConfig.custom().setConnectTimeout(timeout).setSocketTimeout(timeout).build()
        }

        hc = hc.setDefaultSocketConfig(sc).setDefaultRequestConfig(rc)
        if(ignoreSsl) {
            // Create all-trusting host name verifier
            HostnameVerifier allHostsValid = new HostnameVerifier() {
                public boolean verify(String hostname, SSLSession session) { return true; }
            };
            SSLContext sslCon = TrustAllTrustManager.trustAllHttpsCertificates()
            hc.setSSLContext(sslCon)
            hc.setSSLHostnameVerifier(allHostsValid)
        }

        encoders.addEncoder(jsonPatchContent, new MethodClosure(encoders, "encodeJSON"))
        parsers.addParser(jsonPatchContent, new MethodClosure(parsers, 'parseJSON'))

        client = hc.build()
    }

    public Object request(Method method, Object contentType, Closure configClosure)
            throws ClientProtocolException, IOException {
        return this.doRequest(this.defaultURI, method, contentType, configClosure)
    }

    public Object request(String uri, Method method, Object contentType, Closure configClosure)
            throws ClientProtocolException, IOException, URISyntaxException {
        return this.doRequest(uri, method, contentType, configClosure)
    }

    protected Object doRequest(String uri, Method method, Object contentType, Closure configClosure)
            throws ClientProtocolException, IOException {
        CloseableHttpClient httpclient = HttpClients.createDefault()

        HttpRequestBase reqMethod
        try { reqMethod = method.getRequestType().newInstance()
            // this exception should reasonably never occur:
        } catch ( Exception e ) { throw new RuntimeException( e ) }

        reqMethod.setURI(URI.create(uri))

        RequestConfigDelegate delegate = new RequestConfigDelegate(reqMethod, auth, contentType)
        configClosure.setDelegate( delegate )
        configClosure.setResolveStrategy( Closure.DELEGATE_FIRST )
        configClosure.call( reqMethod )

        return this.doRequest( delegate )
    }

    /**
     * All <code>request</code> methods delegate to this method.
     */
    protected Object doRequest(final RequestConfigDelegate delegate)
            throws ClientProtocolException, IOException {
        delegate.encodeBody()
        final HttpRequestBase reqMethod = delegate.request

        final Object contentType = delegate.contentType

        if ( this.autoAcceptHeader ) {
            String acceptContentTypes = contentType.toString()
            if ( contentType instanceof ContentType )
                acceptContentTypes = ((ContentType)contentType).getAcceptHeader()
            reqMethod.setHeader( "Accept", acceptContentTypes )
        }

        reqMethod.setURI( delegate.getUri().build() )
        if (reqMethod.getURI() == null)
            throw new IllegalStateException( "Request URI cannot be null" )

        log.debug( reqMethod.getMethod() + " " + reqMethod.getURI() )

        // set any request headers from the delegate
        Map<?,?> headers = delegate.headers

        for ( Object key : headers.keySet() ) {
            Object val = headers.get( key)
            if ( key== null ) continue
            if ( val== null ) reqMethod.removeHeaders( key.toString() )
            else reqMethod.setHeader( key.toString(), val.toString() )
        }
        ResponseHandler<Object> responseHandler = new ResponseHandler<Object>() {
            public Object handleResponse(HttpResponse response)
                    throws ClientProtocolException, IOException {
                HttpResponseDecorator resp = new HttpResponseDecorator(response, delegate.getContext(), null )
                try {
                    int status = resp.getStatusLine().getStatusCode()
                    Closure responseClosure = delegate.findResponseHandler( status )
                    log.debug( "Response code: " + status + " found handler: " + responseClosure )

                    def closureArgs = null
                    switch ( responseClosure.getMaximumNumberOfParameters() ) {
                        case 1 :
                            closureArgs = resp
                            break
                        case 2 : // parse the response entity if the response handler expects it:
                            HttpEntity entity = resp.getEntity()
                            try {
                                if ( entity == null || entity.getContentLength() == 0 )
                                    closureArgs = [ resp, null ]
                                else closureArgs = [ resp, parseResponse( resp, contentType ) ]
                            }
                            catch ( Exception ex ) {
                                Header h = entity.getContentType()
                                String respContentType = h != null ? h.getValue() : null
                                log.error( "Error parsing '" + respContentType + "' response: " + ex.message )
                                throw new ResponseParseException( resp, ex )
                            }
                            break
                        default:
                            throw new IllegalArgumentException( "Response closure must accept one or two parameters" )
                    }

                    Object returnVal = responseClosure.call( closureArgs ) //call the correct response closure, and return whatever the user returned from their closures.
                    log.trace( "response handler result: " + returnVal )

                    return returnVal
                }
                catch (Exception exd) {
                    log.error("HttpBuilder: Exception caught during request: " + exd.message)
                }
                finally {
                    HttpEntity entity = resp.getEntity()
                    if ( entity != null ) EntityUtils.consume(entity)
                }
            }
        }

        return getClient().execute(reqMethod, responseHandler, delegate.getContext())
    }

    /**
     * Parse the response data based on the given content-type.
     * If the given content-type is {@link ContentType#ANY}, the
     * <code>content-type</code> header from the response will be used to
     * determine how to parse the response.
     * @param resp
     * @param contentType
     * @return whatever was returned from the parser retrieved for the given
     *  content-type, or <code>null</code> if no parser could be found for this
     *  content-type.  The parser will also return <code>null</code> if the
     *  response does not contain any content (e.g. in response to a HEAD request).
     * @throws com.mcafee.mis.aasdk.common.http.decorators.HttpResponseException if there is a error parsing the response
     */
    protected Object parseResponse(HttpResponse resp, Object contentType)
            throws HttpResponseException {
        // For HEAD or OPTIONS requests, there should be no response entity.
        if ( resp.getEntity() == null ) {
            log.debug( "Response contains no entity.  Parsed data is null." )
            return null
        }
        // first, start with the _given_ content-type
        String responseContentType = contentType.toString()
        // if the given content-type is ANY ("*/*") then use the response content-type
        try {
            if ( ContentType.ANY.toString().equals( responseContentType ) )
                responseContentType = ParserRegistry.getContentType( resp )
        }
        catch ( RuntimeException ex ) {
            log.warn( "Could not parse content-type: " + ex.getMessage() )
            /* if for whatever reason we can't determine the content-type, but
             * still want to attempt to parse the data, use the BINARY
             * content-type so that the response will be buffered into a
             * ByteArrayInputStream. */
            responseContentType = ContentType.BINARY.toString()
        }

        Object parsedData = null
        Closure parser = parsers.getParser( responseContentType )
        if ( parser == null ) log.warn( "No parser found for content-type: "
                + responseContentType )
        else {
            log.debug( "Parsing response as: " + responseContentType )
            parsedData = parser.call( resp )
            if ( parsedData == null ) log.warn( "Parser returned null!" )
            else log.debug( "Parsed data to instance of: " + parsedData.getClass() )
        }
        return parsedData
    }

    /**
     * Creates default response handlers for {@link Status#SUCCESS success} and
     * {@link Status#FAILURE failure} status codes.  This is used to populate
     * the handler map when a new HTTPBuilder instance is created.
     * @see #defaultSuccessHandler(HttpResponseDecorator, Object)
     * @see #defaultFailureHandler(HttpResponseDecorator)
     * @return the default response handler map.
     */
    protected Map<Object,Closure> buildDefaultResponseHandlers() {
        Map<Object,Closure> map = new StringHashMap<Closure>()
        map.put( Status.SUCCESS,
                new MethodClosure(this,"defaultSuccessHandler"))
        map.put(  Status.FAILURE,
                new MethodClosure(this,"defaultSuccessHandler"))

        return map
    }

    /**
     * <p>This is the default <code>response.success</code> handler.  It will be
     * executed if the response is not handled by a status-code-specific handler
     * (i.e. <code>response.'200'= {..}</code>) and no generic 'success' handler
     * is given (i.e. <code>response.success = {..}</code>.)  This handler simply
     * returns the parsed data from the response body.  In most cases you will
     * probably want to define a <code>response.success = {...}</code> handler
     * from the request closure, which will replace the response handler defined
     * by this method.  </p>
     *
     * <h4>Note for parsers that return streaming content:</h4>
     * <p>For responses parsed as {@link ParserRegistry#parseStream(HttpResponse)
     * BINARY} or {@link ParserRegistry#parseText(HttpResponse) TEXT}, the
     * parser will return streaming content -- an <code>InputStream</code> or
     * <code>Reader</code>.  In these cases, this handler will buffer the the
     * response content before the network connection is closed.  </p>
     *
     * <p>In practice, a user-supplied response handler closure is
     * <i>designed</i> to handle streaming content so it can be read directly from
     * the response stream without buffering, which will be much more efficient.
     * Therefore, it is recommended that request method variants be used which
     * explicitly accept a response handler closure in these cases.</p>
     *
     * @param resp HTTP response
     * @param parsedData parsed data as resolved from this instance's {@link ParserRegistry}
     * @return the parsed data object (whatever the parser returns).
     * @throws ResponseParseException if there is an error buffering a streaming
     *   response.
     */
    protected Object defaultSuccessHandler(HttpResponseDecorator resp, Object parsedData)
            throws ResponseParseException {
        try {
            //If response is streaming, buffer it in a byte array:
            if ( parsedData instanceof InputStream ) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream()
                IOGroovyMethods.leftShift( buffer, (InputStream)parsedData )
                parsedData = new ByteArrayInputStream( buffer.toByteArray() )
            }
            else if ( parsedData instanceof Reader ) {
                StringWriter buffer = new StringWriter()
                IOGroovyMethods.leftShift( buffer, (Reader)parsedData )
                parsedData = new StringReader( buffer.toString() )
            }
            else if ( parsedData instanceof Closeable )
                log.warn( "Parsed data is streaming, but will be accessible after " +
                        "the network connection is closed.  Use at your own risk!" )
            return parsedData
        }
        catch ( IOException ex ) {
            throw new ResponseParseException( resp, ex )
        }
    }

    /**
     * This is the default <code>response.failure</code> handler.  It will be
     * executed if no status-code-specific handler is set (i.e.
     * <code>response.'404'= {..}</code>).  This default handler will throw a
     * {@link HttpResponseException} when executed.  In most cases you
     * will want to define your own <code>response.failure = {...}</code>
     * handler from the request closure, if you don't want an exception to be
     * thrown for 4xx and 5xx status responses.

     * @param resp
     * @throws HttpResponseException
     */
    protected void defaultFailureHandler(HttpResponseDecorator resp) throws HttpResponseException {
        throw new HttpResponseException( resp )
    }

    public String getUri() { return defaultURI }
    public HttpClient getClient() { return client }
    public AuthConfig getAuth() { return auth }
    public Map<?,Closure> getHandler() {
        return this.defaultResponseHandlers;
    }

    public void setHeaders( Map<?,?> headers ) {
        this.defaultRequestHeaders.clear();
        if ( headers == null ) return;
        for( Object key : headers.keySet() ) {
            Object val = headers.get( key );
            if ( val == null ) continue;
            this.defaultRequestHeaders.put( key.toString(), val.toString() );
        }
    }
    public Map<?,?> getHeaders() { return this.defaultRequestHeaders }

    protected class RequestConfigDelegate {
        private URIBuilder uri
        private HttpRequestBase request
        private Object contentType
        protected Object requestContentType
        private Map<Object,Object> headers = new StringHashMap<Object>()
        private Map<Object,Closure> responseHandlers = new StringHashMap<Closure>()
        private Object body
        protected HttpContext context

        public RequestConfigDelegate(HttpRequestBase request, AuthConfig authConfig, Object contentType, Map<?,?> requestHeaders = null, Map<?,Closure> responseHandlersToUse = null) {
            if ( request == null ) throw new IllegalArgumentException(
                    "Internal error - HttpRequest instance cannot be null" )
            this.request = request
            this.contentType = contentType

            context = HttpClientContext.create();
            context.setCredentialsProvider(authConfig.getCredentialsProvider());

            if(requestHeaders == null){
                this.headers = defaultRequestHeaders
            } else {
                this.headers.putAll( requestHeaders );
            }

            if(responseHandlersToUse == null){
                this.responseHandlers = defaultResponseHandlers
            } else {
                this.responseHandlers.putAll( responseHandlersToUse )
            }

            if ( defaultRequestContentType != null )
                this.requestContentType = defaultRequestContentType.toString()

            URI uri = request.getURI()
            if ( uri != null ) this.uri = new URIBuilder(uri)
        }

        public RequestConfigDelegate(Map<String,?> args, AuthConfig authConfig, HttpRequestBase request, Closure responseClosure = null)
                throws URISyntaxException {
            this( request, authConfig, ContentType.ANY )
            setPropertiesFromMap( args )
            if ( responseClosure != null ) {
                responseHandlers.put( Status.SUCCESS, responseClosure )
                responseHandlers.put( Status.FAILURE, responseClosure )
            }
        }

        /**
         * Use this object to manipulate parts of the request URI, like
         * query params and request path.  Example:
         * <pre>
         * builder.request(GET,XML) {
         *   uri.path = '../other/request.jsp'
         *   uri.query = [p1:1, p2:2]
         *   ...
         * }</pre>
         *
         * <p>This method signature returns <code>Object</code> so that the
         * complementary {@link #setUri(Object)} method can accept various
         * types. </p>
         * @return {@link URIBuilder} to manipulate the request URI
         */
        public URIBuilder getUri() { return this.uri }

        /**
         * <p>Set the entire URI to be used for this request.  Acceptable
         * parameter types are:
         * <ul>
         *   <li><code>URL</code></li>
         *   <li><code>URI</code></li>
         *   <li><code>URIBuilder</code></li>
         * </ul>
         * Any other parameter type will be assumed that its
         * <code>toString()</code> method produces a valid URI.</p>
         *
         * <p>Note that if you want to change just a portion of the request URI,
         * (e.g. the host, port, path, etc.) you can access the uri object normally.
         *
         * @throws URISyntaxException if an argument is given that is not a valid URI
         * @param uri the URI to use for this request.
         */
        public void setUri(Object uri) throws URISyntaxException {
            if ( uri instanceof URIBuilder ) this.uri = (URIBuilder)uri
            this.uri = new URIBuilder(  uri.toString()  )
        }

        /**
         * Set request headers.  These values will be <strong>merged</strong>
         * with any {@link HttpBuilder#getHeaders() default request headers.}
         * (The assumption is you'll probably want to add a bunch of headers to
         * whatever defaults you've already set).  If you <i>only</i> want to
         * use values set here, simply call headers.clear()
         * first.
         */
        public void setHeaders(Map<?,?> newHeaders) {
            this.headers.putAll( newHeaders )
        }

        /**
         * Get the {@link HttpContext} that will be used for this request.  By
         * default, a new context is created for each request.
         * @see org.apache.http.protocol.HttpContext
         * @return
         */
        public HttpContext generateContext(AuthConfig auth) {
            if(context == null){
                context = HttpClientContext.create()
            }
            return context
        }
        public Map<Object,Closure> getResponse() { return this.responseHandlers; }

        protected Object getRequestContentType() {
            if ( this.requestContentType != null ) return this.requestContentType
            else return this.contentType
        }

        /**
         * Get the proper response handler for the response code.  This is called
         * by the {@link HttpBuilder} class in order to find the proper handler
         * based on the response status code.
         *
         * @param statusCode HTTP response status code
         * @return the response handler
         */
        protected Closure findResponseHandler(int statusCode) {
            Closure handler = this.responseHandlers.get( Integer.toString( statusCode ) )
            if ( handler == null ) handler =
                    this.responseHandlers.get( Status.find( statusCode ).toString() )
            return handler
        }

        private HttpContext getContext() {
            return this.context
        }
        /**
         * Convenience method to set a request content-type at the same time
         * the request body is set.  This allows for a different content-type for the body
         * than what is expected for the response.
         *
         * <p>Example:
         * <pre>
         * http.request(POST,HTML) {
         *
         *   /* request data is interpreted as a JsonBuilder closure by
         *      HTTPBuilder's default EncoderRegistry implementation * /
         *   send( 'text/javascript' ) {
         *     a : ['one','two','three']
         *   }
         *
         *   // response content-type is what was specified in the outer request() argument:
         *   response.success = { resp, html ->
         *
         *   }
         * }
         * </pre>
         * The <code>send</code> call is equivalent to the following:
         * <pre>
         *   requestContentType = 'text/javascript'
         *   body = { a : ['one','two','three'] }
         * </pre>
         *
         * @param contentType either a {@link ContentType} or equivalent
         *   content-type string like <code>"text/xml"</code>
         * @param requestBody
         */
        public void send(Object contentType, Object requestBody) {
            this.requestContentType = contentType
            this.body = requestBody
        }

        /**
         * Valid arguments:
         * <dl>
         *   <dt>uri</dt><dd>Either a URI, URL, or object whose
         *      <code>toString()</code> method produces a valid URI string.
         *      If this parameter is not supplied, the HTTPBuilder's default
         *      URI is used.</dd>
         *   <dt>path</dt><dd>Request path that is merged with the URI</dd>
         *   <dt>query</dt><dd>Map of URL query parameters</dd>
         *   <dt>headers</dt><dd>Map of HTTP headers</dd>
         *   <dt>contentType</dt><dd>Request content type and Accept header.
         *      If not supplied, the HTTPBuilder's default content-type is used.</dd>
         *   <dt>requestContentType</dt><dd>content type for the request, if it
         *      is different from the expected response content-type</dd>
         *   <dt>body</dt><dd>Request body that will be encoded based on the given contentType</dd>
         * </dl>
         * Note that if both <code>queryString</code> and <code>query</code> are given,
         * <code>query</code> will be merged with (and potentially override)
         * the parameters given as part of <code>queryString</code>.
         * @param args named parameters to set properties on this delegate.
         * @throws URISyntaxException if the uri argument does not represent a valid URI
         */
        @SuppressWarnings("unchecked")
        protected void setPropertiesFromMap( Map<String,?> args ) throws URISyntaxException {
            if ( args == null ) return;

            Object uriProp = args.remove( "uri" );
            if ( uriProp == null ) uriProp =  defaultURI
            if ( uriProp == null ) throw new IllegalStateException(
                    "Default URI is null, and no 'uri' parameter was given" );
            this.uri = new URIBuilder(uriProp.toString())

            Object path = args.remove( "path" );
            if ( path != null ) this.uri.setPath( path.toString() );

            Map queryProp = (Map)args.remove( "query" );
            if ( queryProp != null ) {
                //Apache URI Builder does not accept a map in their setParameters function, so our queryProp Map must be converted to a List<NameValuePair>
                List<NameValuePair> nvp = new ArrayList<NameValuePair>();
                for ( Object key : queryProp.keySet() ) {
                    Object value = queryProp.get( key );
                    if ( value instanceof List ) {
                        for ( Object val : (List)value )
                            nvp.add( new BasicNameValuePair( key.toString(),
                                    ( val != null ) ? val.toString() : "" ) );
                    }
                    else nvp.add( new BasicNameValuePair( key.toString(),
                            ( value != null ) ? value.toString() : "" ) );
                }
                this.uri.setParameters( nvp );
            }

            Map headersProp = (Map)args.remove( "headers" );
            if ( headersProp != null ) this.headers.putAll( headersProp );

            Object contentTypeProp = args.remove( "contentType" );
            if ( contentTypeProp != null ) contentType = contentTypeProp

            contentTypeProp = args.remove( "requestContentType" );
            if ( contentTypeProp != null ) requestContentType = contentTypeProp

            Object bodyProp = args.remove("body");
            if ( bodyProp != null ) this.body = bodyProp

            if ( args.size() > 0 ) {
                String invalidArgs = "";
                for ( String k : args.keySet() ) invalidArgs += k + ",";
                throw new IllegalArgumentException("Unexpected keyword args: " + invalidArgs);
            }
        }

        public void encodeBody() {
            if (body == null) {
                return
            }
            if ( ! (request instanceof HttpEntityEnclosingRequest ) )
                throw new IllegalArgumentException(
                        "Cannot set a request body for a " + request.getMethod() + " method" )

            Closure encoder = encoders.getEncoder(getRequestContentType())

            // Either content type or encoder is empty.
            if ( encoder == null )
                throw new IllegalArgumentException(
                        "No encoder found for request content type " + getRequestContentType() )

            HttpEntity entity = encoder.getMaximumNumberOfParameters() == 2
                    ? (HttpEntity)encoder.call([ body, this.getRequestContentType() ] as Object[] )
                    : (HttpEntity)encoder.call( body )

            ((HttpEntityEnclosingRequest)this.request).setEntity( entity )
        }
    }
}

