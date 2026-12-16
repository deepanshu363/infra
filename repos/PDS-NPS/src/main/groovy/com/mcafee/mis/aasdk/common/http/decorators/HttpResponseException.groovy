package com.mcafee.mis.aasdk.common.http.decorators

/**
 * Wraps an error response in an exception for flow control purposes.  That is,
 * you can still inspect response headers, but in a
 * <code>catch( HttpResponseException ex ) {  }</code> block.
 *
 * @author <a href='mailto:tomstrummer+httpbuilder@gmail.com'>Tom Nichols</a>
 */
public class HttpResponseException extends org.apache.http.client.HttpResponseException {

    private static final long serialVersionUID = -34809347677236L

    HttpResponseDecorator response

    public HttpResponseException( HttpResponseDecorator resp ) {
        super( resp.getStatusLine().getStatusCode(), resp.getStatusLine().getReasonPhrase() )
        this.response = resp
    }

    public HttpResponseDecorator getResponse() {
        return response
    }
}