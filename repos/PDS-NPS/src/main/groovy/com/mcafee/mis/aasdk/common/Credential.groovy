package com.mcafee.mis.aasdk.common

/**
 * Created by jnorman on 8/5/2016.
 */
class Credential {
    String domain = null
    String hostname = null
    String username = null
    String password = null
    String rootUsername = null
    String rootPassword = null
    String description = null
    String url = null
    boolean includeRoot = false

    Credential(def credDomain, def credHostname, def credUsername, def credPassword, def credRootUsername, def credRootPassword, def credUrl = null, def includeRoot = null) {
        if(credDomain != null) {
            setDomain(credDomain.toString())
        }
        if(credHostname != null) {
            setHostname(credHostname.toString())
        }
        if(credUsername != null) {
            setUsername(credUsername.toString())
        }
        if(credPassword != null) {
            setPassword(credPassword.toString())
        }
        if(credRootUsername != null) {
            setRootUsername(credRootUsername.toString())
        }
        if(credRootPassword != null) {
            setRootPassword(credRootPassword.toString())
        }
        if(credUrl != null) {
            setUrl(credUrl.toString())
        }
        if(includeRoot != null) {
            setIncludeRoot(includeRoot)
        }
    }

    Credential(HashMap myMap = null) {
        //super(myMap.domain, myMap.hostname, myMap.username, myMap.password, myMap.rootUsername, myMap.rootPassword)
        if(null != myMap) {
            if(null != myMap.domain) {
                setDomain(myMap.domain.toString())
            }
            if(null != myMap.hostname) {
                setHostname(myMap.hostname.toString())
            }
            if(null != myMap.username) {
                setUsername(myMap.username.toString())
            }
            if(null != myMap.password) {
                setPassword(myMap.password.toString())
            }
            if(null != myMap.rootUsername) {
                setRootUsername(myMap.rootUsername.toString())
            }
            if(null != myMap.rootPassword) {
                setRootPassword(myMap.rootPassword.toString())
            }
            if(null != myMap.url) {
                setUrl(myMap.url.toString())
            }
            if(null != myMap.includeRoot) {
                setIncludeRoot(Boolean.parseBoolean(myMap.includeRoot.toString()))
            }
        }
    }
}
