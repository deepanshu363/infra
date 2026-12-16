package com.mcafee.mis.aasdk.common

import groovy.json.JsonParserType
import groovy.json.JsonSlurper
import groovyx.net.http.HTTPBuilder

import static groovyx.net.http.ContentType.TEXT

class Credentials {
    static String getMasterKey(String things, String domain, String fqdn, String stuff) {
        String masterKey = null
        String response = null
        String requestUrl = "${fqdn}/Services/Provisioning/CDAAPI/getCDADefaults"
        Map requestBody = [ itemKey: "CDA_MASTER_SECRET_KEY", itemType: "MASTER_PASSWORD" ]

        HTTPBuilder client2 = new HTTPBuilder(requestUrl)
        client2.ignoreSSLIssues()
        client2.auth.ntlm decryptSuperSecretStuffs(things), decryptSuperSecretStuffs(stuff), fqdn, domain
        client2.setHeaders(Accept: 'application/json')

        client2.post(contentType: TEXT, body: requestBody) {resp, reader ->
            response = reader.text
            if(resp.statusLine.statusCode != 200) {
                return null
            }
        }

        HashMap slurpedResponse = slurpJson(response)
        if (slurpedResponse.containsKey("Content")) {
            masterKey = (slurpedResponse.get("Content") as ArrayList<HashMap>)[0].itemValue
        }

        return masterKey
    }

    static String getCredentialBlob(String things, String domain, String fqdn, String stuff) {
        String requestUrl = "${fqdn}/Services/Provisioning/CDAAPI/getCDADefaults"
        Map requestBody = [ itemKey: "aasdk_configs", itemType: "Encrypted" ]
        String encryptedBlob = null
        String response = ""

        HTTPBuilder client2 = new HTTPBuilder(requestUrl)
        client2.ignoreSSLIssues()
        client2.auth.ntlm decryptSuperSecretStuffs(things), decryptSuperSecretStuffs(stuff), fqdn, domain
        client2.setHeaders(Accept: 'application/json')

        client2.post(contentType: TEXT, body: requestBody) {resp, reader ->
            response = reader.text
            if(resp.statusLine.statusCode != 200) {
                return null
            }
        }

        HashMap slurpedResponse = slurpJson(response)
        if (slurpedResponse.containsKey("Content")) {
            encryptedBlob = (slurpedResponse.get("Content") as ArrayList<HashMap>)[0].itemValue
        }

        return encryptedBlob
    }

    static String getJobSecretToken(String things, String domain, String fqdn, String jobGuid, String stuff) {
        String requestUrl = "${fqdn}/Services/Provisioning/CDAAPI/getCDAJobUserParamToken"
        Map requestBody = [ jobGuid: jobGuid ]
        String jobSecretToken = null
        String response = ""

        HTTPBuilder client2 = new HTTPBuilder(requestUrl)
        client2.ignoreSSLIssues()
        client2.auth.ntlm decryptSuperSecretStuffs(things), decryptSuperSecretStuffs(stuff), fqdn, domain
        client2.setHeaders(Accept: 'application/json')

        client2.post(contentType: TEXT, body: requestBody) {resp, reader ->
            response = reader.text
            if(resp.statusLine.statusCode != 200) {
                return null
            }
        }

        HashMap slurpedResponse = slurpJson(response)
        if (slurpedResponse.containsKey("Content")) {
            jobSecretToken = (slurpedResponse.get("Content") as HashMap).get("secret")
        }
        return jobSecretToken
    }

    static Credential getDecryptedDomainCredential(String credential, String masterKey, String encryptedBlob) {
        HashMap creds = getDecryptedBlob(masterKey, encryptedBlob)

        if (null != creds && creds.containsKey("credentials") && creds.credentials.containsKey("domain")) {
            def cred = creds.credentials.get("domain").find {
                return it.get("domain") == credential
            }
            if (null != cred) {
                return new Credential(cred as HashMap)
            }
        }

        return null
    }

    static Credential getDecryptedCredential(String credential, String masterKey, String encryptedBlob) {
        HashMap creds = getDecryptedBlob(masterKey, encryptedBlob)

        if (null != creds && creds.containsKey("credentials") && creds.credentials.containsKey(credential)) {
            return new Credential(creds.credentials.get(credential) as HashMap)
        } else {
            return null
        }
    }

    static HashMap getDecryptedItem(String itemKey, String masterKey, String encryptedBlob) {
        HashMap creds = getDecryptedBlob(masterKey, encryptedBlob)

        if (null != creds && creds.containsKey("credentials") && creds.credentials.containsKey(itemKey)) {
            return creds.credentials.get(itemKey)
        } else {
            return null
        }
    }

    static String getConnectionString(String connectionString, String masterKey, String encryptedBlob) {
        HashMap creds = getDecryptedBlob(masterKey, encryptedBlob)

        if (null != creds && creds.containsKey("credentials") && creds.credentials.containsKey("cdaPortal_connectionStrings") && creds.credentials.cdaPortal_connectionStrings.containsKey(connectionString)) {
            return creds.credentials.cdaPortal_connectionStrings.get(connectionString)
        } else {
            return null
        }
    }

    static String getConnectionStringForJqm(String connectionString, String masterKey, String encryptedBlob) {
        HashMap creds = getDecryptedBlob(masterKey, encryptedBlob)

        if (null != creds && creds.containsKey("credentials") && creds.credentials.containsKey("jobqueuemanager_connectionStrings") && creds.credentials.jobqueuemanager_connectionStrings.containsKey(connectionString)) {
            return creds.credentials.jobqueuemanager_connectionStrings.get(connectionString)
        } else {
            return null
        }
    }

    static HashMap slurpJson(String things) {
        if (null == things) {
            return new HashMap()
        }
        JsonParserType parserType = JsonParserType.CHAR_BUFFER
        JsonSlurper json = new JsonSlurper(type: parserType)
        return json.parseText(things) as HashMap
    }

    static HashMap getDecryptedBlob(String masterKey, String encryptedBlob) {
        String decryptedBlob
        decryptedBlob = Decryptor.decrypt(decodeStuff(masterKey), encryptedBlob)
        return slurpJson(decryptedBlob)
    }

    static String decodeStuff(String stuff) {
        byte[] decodedBytes = Base64.getDecoder().decode(stuff)
        return new String(decodedBytes)
    }

    static String recryptThings(String things) {
        byte[] recodedBytes = Base64.getEncoder().encode(things.bytes)
        return new String(recodedBytes)
    }

    private static String decryptSuperSecretStuffs(String stuff) {
        return decodeStuff(stuff)
    }
}
