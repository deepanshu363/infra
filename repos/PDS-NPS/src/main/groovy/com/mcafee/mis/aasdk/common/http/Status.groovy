package com.mcafee.mis.aasdk.common.http

/**
 * Mapping of HTTP response codes to a constant 'success' or 'failure' value.
 * @author <a href='mailto:tomstrummer+httpbuilder@gmail.com'>Tom Nichols</a>
 */
public enum Status {
    /** Any status code >= 100 and < 400 */
    SUCCESS ( 100, 399 ),
    /** Any status code >= 400 and < 1000 */
    FAILURE ( 400, 999 )

    private final int min, max

    @Override public String toString() {
        return super.toString().toLowerCase()
    }

    /**
     * Returns true if the numeric code matches the represented status (either
     * <code>success</code> or <code>failure</code>).  i.e.
     * <pre>
     * assert Status.SUCCESS.matches(200)
     * assert Status.FAILURE.matches(404)
     * </pre>
     * @param code numeric HTTP code
     * @return true if the numeric code represents this enums success or failure
     *   condition
     */
    public boolean matches( int code ) {
        return min <= code && code <= max
    }

    /**
     * Find the Status value that matches the given status code.
     * @param code HTTP response code
     * @return a 'success' or 'failure' Status value
     * @throws IllegalArgumentException if the given code is not a valid HTTP
     *   status code.
     */
    public static Status find( int code ) {
        for ( Status s : Status.values() )
            if ( s.matches( code ) ) return s
        throw new IllegalArgumentException( "Unknown status: " + code )
    }

    private Status( int min, int max ) {
        this.min = min 
        this.max = max
    }
}
