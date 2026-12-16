package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.common.Constants.ROLE_TYPE

/**
 * Class to send data about epo machines back from AASDK REST API
 */
public class EpoData {
    String url
    String password
    String username
    String externalUrl
    ArrayList<Credential> tenants
    boolean isCloud
    ROLE_TYPE roleType
    String version
    String installParams

    public EpoData(String loginUrl, String user, String pass, boolean cloud, ROLE_TYPE epoRoleType, String ver = null, String epoInstallParams = null) {
        password = pass
        username = user
        url = loginUrl
        isCloud = cloud
        roleType = epoRoleType
        version = ver
        installParams = epoInstallParams
    }

    public EpoData(String loginUrl, String user, String pass, String extUrl, ArrayList<Credential> tenantCreds, boolean cloud, ROLE_TYPE epoRoleType, String ver = null, String epoInstallParams = null) {
        password = pass
        username = user
        url = loginUrl
        externalUrl = extUrl
        tenants = tenantCreds
        isCloud = cloud
        roleType = epoRoleType
        version = ver
        installParams = epoInstallParams
    }

}
