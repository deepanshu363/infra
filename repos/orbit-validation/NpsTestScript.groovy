buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = "0.0.1"
env.EMAILONLYONFAILURE = 'true'
env.ORBIT_TEST_JOB = 'true'
env.skipECM = true
properties([

        parameters([
                string(
                        defaultValue: 'orbit_image_builder',
                        description: 'Helper Node Label',
                        name: 'helperNodeLabel'
                ),
                string(
                        defaultValue: '4',
                        description: 'Debug Level',
                        name: 'debuglevel'
                ),
                booleanParam(
                        defaultValue: true,
                        description: "Trigger build on Windows",
                        name: "windowsBuild"
                ),
                booleanParam(
                        defaultValue: true,
                        description: "Trigger build on Linux",
                        name: "linuxBuild"
                ),
                booleanParam(
                        defaultValue: true,
                        description: "Trigger build on OSX",
                        name: "osxBuild"
                )

        ])
])
env.DEBUGLEVEL = params.debuglevel

buildnode(params.helperNodeLabel) {

    prebuild() {
        log.info("INFO: Testing from inside of prebuild().")
    }

    compile() {
        log.info("Executing closure inside of compile().")

        // This will kick off the build.
        String jobPath = env.JOB_NAME
        List jobNameList = jobPath.split("/")
        String jobName = jobNameList[jobNameList.size() - 1]
        String basePath = jobPath.minus(jobName)
        String w2k8_latest_job = basePath + 'w2k8_latest_job'
        String w2k8_stable_job = basePath + 'w2k8_stable_job'
        String w10_latest_job = basePath + 'w10_latest_job'
        String w10_stable_job = basePath + 'w10_stable_job'
        String w10_echelon_latest_job = basePath + 'w10_echelon_latest_job'
        String w2k12_latest_job = basePath + 'w2k12_latest_job'
        String w2k16_latest_job = basePath + 'w2k16_latest_job'
        String w2k16_stable_job = basePath + 'w2k16_stable_job'
        String w2k16_latest_bfa_job = basePath + 'w2k16_latest_bfa_job'
        String w2k8_orst1026_job = basePath + 'w2k8_orst1026_job'
        String w2k8_mar_stable_job = basePath + 'w2k8_mar_stable_job'
        String w2k8_stable_movemp_job = basePath + 'w2k8_stable_movemp_job'
        String mlos2_latest_job = basePath + 'mlos2_latest_job'
        String mlos2_dxl_latest_job = basePath + 'mlos2_dxl_latest_job'
        String mlos2_perinola_latest_job = basePath + 'mlos2_perinola_latest_job'
        String mlos3_latest_job = basePath + 'mlos3_latest_job'
        String debian7_latest_job = basePath + 'debian7_latest_job'
        String debian8_latest_job = basePath + 'debian8_latest_job'
        String debian9_latest_job = basePath + 'debian9_latest_job'
        String centos6_latest_job = basePath + 'centos6_latest_job'
        String centos68_interop_latest_job = basePath + 'centos68_interop_latest_job'
        String centos7_latest_job = basePath + 'centos7_latest_job'
        String ubuntu12_ens_latest_job = basePath + 'ubuntu12_ens_latest_job'
        String ubuntu1204_latest_job = basePath + 'ubuntu1204_latest_job'
        String ubuntu1304_latest_job = basePath + 'ubuntu1304_latest_job'
        String ubuntu1404_latest_job = basePath + 'ubuntu1404_latest_job'
        String ubuntu1604_latest_job = basePath + 'ubuntu1604_latest_job'
        String ubuntu1804_latest_job = basePath + 'ubuntu1804_latest_job'
        String rhel72_latest_job = basePath + 'rhel72_latest_job'
        String rhel76_latest_job = basePath + 'rhel76_latest_job'
        String rhel80_latest_job = basePath + 'rhel80_latest_job'
        String rhel81_latest_job = basePath + 'rhel81_latest_job'
        String orbit_cm_latest_job = basePath + 'orbit_cm_latest_job'
        String orbit_image_builder_job = basePath + 'orbit_image_builder_job'
        String osx10p11_mar_latest_job = basePath + 'osx10p11_mar_latest_job'
        String osx10p12_x8_latest_job = basePath + 'osx10p12_x8_latest_job'
        String osx10p12_x9_latest_job = basePath + 'osx10p12_x9_latest_job'
        String osx10p13_x10_latest_job = basePath + 'osx10p13_x10_latest_job'
        String osx10p14_x10_infra_job = basePath + 'osx10p14_x10_infra_job'
        String osx10p14_x10_latest_job = basePath + 'osx10p14_x10_latest_job'
        String osx10p9_ma_latest_job = basePath + 'osx10p9_ma_latest_job'
        String osx10p14_x10_ens_latest_job = basePath + 'osx10p14_x10_ens_latest_job'
        String osx10p145_ma_latest_job = basePath + 'osx10p145_ma_latest_job'
        String osx10p15_x10_latest_job = basePath + 'osx10p15_x10_latest_job'

        String w2k8_latest_job_status = ""
        String w2k8_stable_job_status = ""
        String w10_latest_job_status = ""
        String w10_stable_job_status = ""
        String w10_echelon_latest_job_status = ""
        String w2k12_latest_job_status = ""
        String w2k16_latest_job_status = ""
        String w2k16_stable_job_status = ""
        String w2k16_latest_bfa_job_status = ""
        String w2k8_orst1026_job_status = ""
        String w2k8_mar_stable_job_status = ""
        String w2k8_stable_movemp_job_status = ""
        String mlos2_latest_job_status = ""
        String mlos2_dxl_latest_job_status = ""
        String mlos2_perinola_latest_job_status = ""
        String mlos3_latest_job_status = ""
        String debian7_latest_job_status = ""
        String debian8_latest_job_status = ""
        String debian9_latest_job_status = ""
        String centos6_latest_job_status = ""
        String centos68_interop_latest_job_status = ""
        String centos7_latest_job_status = ""
        String ubuntu12_ens_latest_job_status = ""
        String ubuntu1204_latest_job_status = ""
        String ubuntu1304_latest_job_status = ""
        String ubuntu1404_latest_job_status = ""
        String ubuntu1604_latest_job_status = ""
        String ubuntu1804_latest_job_status = ""
        String rhel72_latest_job_status = ""
        String rhel76_latest_job_status = ""
        String rhel80_latest_job_status = ""
        String rhel81_latest_job_status = ""
        String orbit_cm_latest_job_status = ""
        String orbit_image_builder_job_status = ""
        String osx10p11_mar_latest_job_status = ""
        String osx10p12_x8_latest_job_status = ""
        String osx10p12_x9_latest_job_status = ""
        String osx10p13_x10_latest_job_status = ""
        String osx10p14_x10_infra_job_status = ""
        String osx10p14_x10_latest_job_status = ""
        String osx10p9_ma_latest_job_status = ""
        String osx10p14_x10_ens_latest_job_status = ""
        String osx10p145_ma_latest_job_status = ""
        String osx10p15_x10_latest_job_status = ""

        try {            
                parallel(
                        'W2K8_LATEST': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w2k8_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w2k8_latest")
                                        ]
                                w2k8_latest_job_status = buildDetails.displayName
                            }
                        },
                        'W2K8_STABLE': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w2k8_stable_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w2k8_stable")
                                        ]
                                w2k8_stable_job_status = buildDetails.displayName
                            }
                        },
                        'W10_LATEST': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w10_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w10_latest")
                                        ]
                                w10_latest_job_status = buildDetails.displayName
                            }
                        },
                        'W10_STABLE': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w10_stable_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w10_stable")
                                        ]
                                w10_stable_job_status = buildDetails.displayName
                            }
                        },
                        'W10_ECHELON_LATEST': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w10_echelon_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w10_echelon_latest")
                                        ]
                                w10_echelon_latest_job_status = buildDetails.displayName
                            }
                        },
                        'W2K12_LATEST': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w2k12_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w2k12_latest")
                                        ]
                                w2k12_latest_job_status = buildDetails.displayName
                            }
                        },
                        'W2K16_LATEST': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w2k16_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w2k16_latest")
                                        ]
                                w2k16_latest_job_status = buildDetails.displayName
                            }
                        },
                        'W2K16_STABLE': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w2k16_stable_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w2k16_stable")
                                        ]
                                w2k16_stable_job_status = buildDetails.displayName
                            }
                        },
                        'W2K16_LATEST_BFA': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w2k16_latest_bfa_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w2k16_latest_bfa")
                                        ]
                                w2k16_latest_bfa_job_status = buildDetails.displayName
                            }
                        },
                        'W2K8_ORST1026': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w2k8_orst1026_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w2k8_orst1026")
                                        ]
                                w2k8_orst1026_job_status = buildDetails.displayName
                            }
                        },
                        'W2K8_MAR_STABLE': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w2k8_mar_stable_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w2k8_mar_stable")
                                        ]
                                w2k8_mar_stable_job_status = buildDetails.displayName
                            }
                        },
                        'W2K8_STABLE_MOVEMP': {
                            if (params.windowsBuild) {
                                def buildDetails = build job: w2k8_stable_movemp_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "w2k8_stable_movemp")
                                        ]
                                w2k8_stable_movemp_job_status = buildDetails.displayName
                            }
                        },
                        'mlos2_latest': {
                            if (params.linuxBuild) {
                                def buildDetails = build job: mlos2_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "mlos2_latest")
                                        ]
                                mlos2_latest_job_status = buildDetails.displayName
                            }
                        },
                        'mlos3_latest': {
                            if (params.linuxBuild) {
                                def buildDetails = build job: mlos3_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "mlos3_latest")
                                        ]
                                mlos3_latest_job_status = buildDetails.displayName
                            }
                        },
                        'debian9_latest': {
                            if (params.linuxBuild) {
                                def buildDetails = build job: debian9_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "debian9_latest")
                                        ]
                                debian9_latest_job_status = buildDetails.displayName
                            }
                        },
                        'centos7_latest': {
                            if (params.linuxBuild) {
                                def buildDetails = build job: centos7_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "centos7_latest")
                                        ]
                                centos7_latest_job_status = buildDetails.displayName
                            }
                        },
                        'ubuntu1804_latest': {
                            if (params.linuxBuild) {
                                def buildDetails = build job: ubuntu1804_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "ubuntu1804_latest")
                                        ]
                                ubuntu1804_latest_job_status = buildDetails.displayName
                            }
                        },
                        'rhel81_latest': {
                            if (params.linuxBuild) {
                                def buildDetails = build job: rhel81_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "macc_rhel81_latest")
                                        ]
                                rhel81_latest_job_status = buildDetails.displayName
                            }
                        },
                        'orbit_cm_latest': {
                            if (params.linuxBuild) {
                                def buildDetails = build job: orbit_cm_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "orbit_cm_latest")
                                        ]
                                orbit_cm_latest_job_status = buildDetails.displayName
                            }
                        },
                        'orbit_image_builder': {
                            if (params.linuxBuild) {
                                def buildDetails = build job: orbit_image_builder_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "orbit_image_builder")
                                        ]
                                orbit_image_builder_job_status = buildDetails.displayName
                            }
                        },
                        'osx10p11_mar_latest': {
                            if (params.osxBuild) {
                                def buildDetails = build job: osx10p11_mar_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "osx10p11_mar_latest")
                                        ]
                                osx10p11_mar_latest_job_status = buildDetails.displayName
                            }
                        },
                        
                        'osx10p13_x10_latest': {
                            if (params.osxBuild) {
                                def buildDetails = build job: osx10p13_x10_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "osx10p13_x10_latest")
                                        ]
                                osx10p13_x10_latest_job_status = buildDetails.displayName
                            }
                        },
                        'osx10p14_x10_infra': {
                            if (params.osxBuild) {
                                def buildDetails = build job: osx10p14_x10_infra_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "osx10p14_x10_infra")
                                        ]
                                osx10p14_x10_infra_job_status = buildDetails.displayName
                            }
                        },
                        'osx10p14_x10_latest': {
                            if (params.osxBuild) {
                                def buildDetails = build job: osx10p14_x10_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "osx10p14_x10_latest")
                                        ]
                                osx10p14_x10_latest_job_status = buildDetails.displayName
                            }
                        },
                        'osx10p9_ma_latest': {
                            if (params.osxBuild) {
                                def buildDetails = build job: osx10p9_ma_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "osx10p9_ma_latest")
                                        ]
                                osx10p9_ma_latest_job_status = buildDetails.displayName
                            }
                        },
                        'osx10p14_x10_ens_latest': {
                            if (params.osxBuild) {
                                def buildDetails = build job: osx10p14_x10_ens_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "osx10p14_x10_ens_latest")
                                        ]
                                osx10p14_x10_ens_latest_job_status = buildDetails.displayName
                            }
                        },
                        'osx10p145_ma_latest': {
                            if (params.osxBuild) {
                                def buildDetails = build job: osx10p145_ma_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "osx10p145_ma_latest")
                                        ]
                                osx10p145_ma_latest_job_status = buildDetails.displayName
                            }
                        },
                        'osx10p15_x10_latest': {
                            if (params.osxBuild) {
                                def buildDetails = build job: osx10p15_x10_latest_job,
                                        wait: true,
                                        parameters: [string(name: 'buildNodeLabel', value: "osx10p15_x10_latest")
                                        ]
                                osx10p15_x10_latest_job_status = buildDetails.displayName
                            }
                        },                                                                       
                        failFast: false)
				
				if (params.windowsBuild) {
					if (utils.isNullOrEmptyString(w2k8_latest_job_status)) {
						error "ERROR : w2k8_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(w2k8_stable_job_status)) {
						error "ERROR : w2k8_stable failed to compile."
					}
					if (utils.isNullOrEmptyString(w10_latest_job_status)) {
						error "ERROR : w10_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(w10_stable_job_status)) {
						error "ERROR : w10_stable failed to compile."
					}
					if (utils.isNullOrEmptyString(w10_echelon_latest_job_status)) {
						error "ERROR : w10_echelon_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(w2k12_latest_job_status)) {
						error "ERROR : w2k12_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(w2k16_latest_job_status)) {
						error "ERROR : w2k16_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(w2k16_stable_job_status)) {
						error "ERROR : w2k16_stable failed to compile."
					}
					if (utils.isNullOrEmptyString(w2k16_latest_bfa_job_status)) {
						error "ERROR : w2k16_latest_bfa failed to compile."
					}
					if (utils.isNullOrEmptyString(w2k8_orst1026_job_status)) {
						error "ERROR : w2k8_orst1026 failed to compile."
					}
					if (utils.isNullOrEmptyString(w2k8_mar_stable_job_status)) {
						error "ERROR : w2k8_mar_stable failed to compile."
					}
					if (utils.isNullOrEmptyString(w2k8_stable_movemp_job_status)) {
						error "ERROR : w2k8_stable_movemp failed to compile."
					}
				}
				
				if (params.linuxBuild) {
					if (utils.isNullOrEmptyString(mlos2_latest_job_status)) {
						error "ERROR : mlos2_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(mlos3_latest_job_status)) {
						error "ERROR : mlos3_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(debian9_latest_job_status)) {
						error "ERROR : debian9_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(centos7_latest_job_status)) {
						error "ERROR : centos7_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(ubuntu1804_latest_job_status)) {
						error "ERROR : ubuntu1804_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(rhel81_latest_job_status)) {
						error "ERROR : rhel81_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(orbit_cm_latest_job_status)) {
						error "ERROR : orbit_cm_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(orbit_image_builder_job_status)) {
						error "ERROR : orbit_image_builder failed to compile."
					}					
					
				}
				
				if (params.osxBuild) {
					if (utils.isNullOrEmptyString(osx10p11_mar_latest_job_status)) {
						error "ERROR : osx10p11_mar_latest failed to compile."
					}
					
					if (utils.isNullOrEmptyString(osx10p13_x10_latest_job_status)) {
						error "ERROR : osx10p13_x10_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(osx10p14_x10_infra_job_status)) {
						error "ERROR : osx10p14_x10_infra failed to compile."
					}
					if (utils.isNullOrEmptyString(osx10p14_x10_latest_job_status)) {
						error "ERROR : osx10p14_x10_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(osx10p9_ma_latest_job_status)) {
						error "ERROR : osx10p9_ma_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(osx10p14_x10_ens_latest_job_status)) {
						error "ERROR : osx10p14_x10_ens_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(osx10p145_ma_latest_job_status)) {
						error "ERROR : osx10p145_ma_latest failed to compile."
					}
					if (utils.isNullOrEmptyString(osx10p15_x10_latest_job_status)) {
						error "ERROR : osx10p15_x10_latest failed to compile."
					}
				}
                

            
        } catch (err) {
            error("Load Testing Failed : " + err.properties)
        }

    }

    delivery() {
        // Archive and upload artifacts into Artifactory
        log.info("Executing closure inside of delivery().")
        buildProfile.uploadToArtifactory()
        buildProfile.publishBuildInfo()
    }
}
