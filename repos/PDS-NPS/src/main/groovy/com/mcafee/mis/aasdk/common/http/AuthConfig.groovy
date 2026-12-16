package com.mcafee.mis.aasdk.common.http

import org.apache.http.auth.AuthScope
import org.apache.http.auth.NTCredentials
import org.apache.http.impl.client.BasicCredentialsProvider
import org.apache.http.auth.UsernamePasswordCredentials

/**
 * Encapsulates all configuration related to HTTP authentication methods.
 * Supported Auth types are:
 * - Basic
 * - NTLM
 * @see HttpBuilder#getAuth()
 */
public class AuthConfig {
    protected HttpBuilder builder
    protected BasicCredentialsProvider credentialsProvider

    public AuthConfig(HttpBuilder builder) {
        this.builder = builder
        this.credentialsProvider = new BasicCredentialsProvider()
    }

    public BasicCredentialsProvider getCredentialsProvider(){
        return credentialsProvider
    }
    /**
     * Set authentication credentials to be used for the current
     * {@link HttpBuilder#getUri() default host}.  This method name is a bit of
     * a misnomer, since these credentials will actually work for "digest"
     * authentication as well.
     * @param user
     * @param pass
     */
    public void basic( String user, String pass ) {
        URI uri = builder.getUri().toURI()
        if ( uri == null ) throw new IllegalStateException( "a default URI must be set" )
        this.basic( uri.getHost(), uri.getPort(), user, pass )
    }

    /**
     * Set authentication credentials to be used for the given host and port.
     * @param host
     * @param port
     * @param user
     * @param pass
     */
    public void basic( String host, int port, String user, String pass ) {
        credentialsProvider.setCredentials(
                new AuthScope( host, port ),
                new UsernamePasswordCredentials( user, pass )
        )
    }

    /**
     * Set NTLM authentication credentials to be used for the current
     * {@link HttpBuilder#getUri() default host}.
     * @param user
     * @param pass
     * @param workstation
     * @param domain
     */
    public void ntlm( String user, String pass, String workstation, String domain ) {
        URI uri = URI.create(builder.getUri())
        if ( uri == null ) throw new IllegalStateException( "a default URI must be set" )
        this.ntlm( uri.getHost(), uri.getPort(), user, pass, workstation, domain )
    }

    /**
     * Set NTLM authentication credentials to be used for the given host and port.
     * @param host
     * @param port
     * @param user
     * @param pass
     * @param workstation
     * @param domain
     */
    public void ntlm( String host, int port, String user, String pass, String workstation, String domain ) {
        credentialsProvider.setCredentials(
                new AuthScope( host, port ),
                new NTCredentials( user, pass, workstation, domain )
        )
    }
}
