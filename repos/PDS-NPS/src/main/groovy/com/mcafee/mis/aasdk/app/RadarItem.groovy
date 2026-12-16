package com.mcafee.mis.aasdk.app

class RadarItem {
    String Name
    String Version
    String PackageName = null
    String PackageVersion = null
    String RadarId = null

    public RadarItem( String name, String version, String packageName, String packageVersion, String radarId) {
        Name = name
        Version = version
        PackageName = packageName
        PackageVersion = packageVersion
        RadarId = radarId
    }
}
