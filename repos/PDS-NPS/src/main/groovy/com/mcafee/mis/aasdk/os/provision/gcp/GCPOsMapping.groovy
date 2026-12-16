package com.mcafee.mis.aasdk.os.provision.gcp

enum GcpOsMapping {
    // Windows Desktop/Server
    WIN2K16("windows-2016", "windows-cloud"),
    WIN2K19("windows-2019", "windows-cloud"),
    WIN2K22("windows-2022", "windows-cloud"),
    WIN2K25("windows-2025", "windows-cloud"),

    // Windows Core
    WIN2K16CORE("windows-2016-core", "windows-cloud"),
    WIN2K19CORE("windows-2019-core", "windows-cloud"),
    WIN2K22CORE("windows-2022-core", "windows-cloud"),
    WIN2K25CORE("windows-2025-core", "windows-cloud")

    // Future: Add Linux here
    // UBUNTU_2204("ubuntu-2204-lts", "ubuntu-os-cloud")

    final String family
    final String project

    GcpOsMapping(String family, String project) {
        this.family = family
        this.project = project
    }

    /**
     * Finds the mapping based on the local OS version string.
     */
    static GcpOsMapping fromLocalVersion(String version) {
        return values().find { it.name() == version }
    }
}
