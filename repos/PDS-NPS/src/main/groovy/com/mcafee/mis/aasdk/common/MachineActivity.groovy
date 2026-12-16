package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.app.AppLayerItem


class MachineActivity {
    String activityName
    boolean success
    String startTime
    String duration
    String masterVM
    String osLanguage
    String artifactName
    String artifactId
    String artifactVersion

    MachineActivity(String activityName, boolean status, String startTime, String duration, MachineInfo mi = null, AppLayerItem ali = null) {
        this.activityName = activityName
        this.success = status
        this.startTime = startTime
        this.duration = duration
        if(mi != null) {
            this.masterVM = Optional.ofNullable(mi.masterVM).orElse("")
            this.osLanguage = Optional.ofNullable(mi.osLanguage).orElse("")
        }
        if(ali != null) {
            this.artifactName = Optional.ofNullable(ali.name).orElse("")
            this.artifactId = Optional.ofNullable(ali.artifactId).orElse("")
            this.artifactVersion = Optional.ofNullable(ali.artifactVersion).orElse("")
        }
    }
}
