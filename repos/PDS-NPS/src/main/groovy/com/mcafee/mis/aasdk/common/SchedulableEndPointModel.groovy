package com.mcafee.mis.aasdk.common

import groovy.transform.ToString
import org.apache.commons.lang.StringUtils

@ToString
class SchedulableEndPointModel {
    String name
    String uri
    String method
    String body
    String contentType = "application/json"

    def isValid(){
        boolean valid = true
        valid &= !StringUtils.isEmpty(name)
        valid &= !StringUtils.isEmpty(uri)
        valid &= !StringUtils.isEmpty(method)
        return valid
    }
}
