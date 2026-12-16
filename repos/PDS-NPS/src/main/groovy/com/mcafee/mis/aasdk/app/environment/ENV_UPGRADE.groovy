package com.mcafee.mis.aasdk.app.environment

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.app.applications.AASDKbld
import com.mcafee.mis.aasdk.app.applications.BStar
import com.mcafee.mis.aasdk.app.applications.CDABase
import com.mcafee.mis.aasdk.app.applications.JobQueueManager
import com.mcafee.mis.aasdk.app.applications.NodeProv
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.CDA
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.XUnitLogger
import com.mcafee.mis.aasdk.common.XUnitResult
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.os.OSLayer

import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean

class ENV_UPGRADE extends Environment {
    ENV_UPGRADE(Core aasdk, AppLayer appLayer) {
        super(aasdk, appLayer)
        podType = Constants.POD_TYPE.UNKNOWN
        env = m_aasdk.Helper.getEnvironmentString(m_aasdk)
        upgradeType = m_aasdk.Helper.getEnvUpgradeType(m_aasdk)
        xul = new XUnitLogger(aasdk.Config.getLogDirectory(), "${env}.${upgradeType}")
    }

    boolean Validate(ArrayList<CDABase> validateList){
        m_aasdk.Log.Debug("Inside ENV_UPGRADE.Validate()")

        boolean toRet = true
        validateList.each { comp ->
            xul.startTest("Validate.${comp.appLayerItem.name}")
            if(!comp.doValidate()){
                m_aasdk.Log.Error("Failed to validate ${comp.appLayerItem.name}")
                xul.failTest("Validate.${comp.appLayerItem.name}", "Failed to validate ${comp.appLayerItem.name}")
                toRet &= false
            } else {
                xul.passTest("Validate.${comp.appLayerItem.name}", "Successfully validated ${comp.appLayerItem.name}")
                m_aasdk.Log.Info("Successfully validated ${comp.appLayerItem.name}")
            }
        }
        return toRet
    }

    boolean Upgrade(ArrayList<CDABase> upgradeList, ArrayList<Machine> allInfrastructureMachines) {
        ArrayList<Thread> myThreads = new ArrayList<Thread>()
        Thread aThread
        ArrayList<AppLayerItem> nraItemLinux = m_aasdk.Config.getAppLayerItemsByArtifactId("NRALinux64Exe")
        ArrayList<AppLayerItem> nraItemWindows = m_aasdk.Config.getAppLayerItemsByArtifactId("NRAWin64DbgExe")
        final AtomicBoolean overallResult = new AtomicBoolean(true)

        CDABase ePortalApp = upgradeList.find {
            it.appLayerItem.name.contains("CDA_Portal")
        }
        if(ePortalApp == null) {
            xul.startTest("Upgrade.CDA_Portal")
            xul.skipTest("Upgrade.CDA_Portal")
        }

        ArrayList<CDABase> jqmAndRmApp = upgradeList.findAll {
            it.appLayerItem.name.contains("JobQueueManager") || it.appLayerItem.name.contains("ResourceManager")
        }
        // Mark JQM upgrade as skipped if it's not on the upgrade list, the status of JQM upgrade will be used later when enabling workers after AASDK/NPS upgrade on the JMA/RPR's
        if(jqmAndRmApp.isEmpty()) {
            xul.startTest("Upgrade.JobQueueManager")
            xul.skipTest("Upgrade.JobQueueManager")
            xul.startTest("Upgrade.ResourceManager")
            xul.skipTest("Upgrade.ResourceManager")
        } else if(jqmAndRmApp.size() == 1) {
            CDABase thisComponent = jqmAndRmApp.get(0)
            if(thisComponent.appLayerItem.name == "ResourceManager") {
                xul.startTest("Upgrade.JobQueueManager")
                xul.skipTest("Upgrade.JobQueueManager")
            }
            if(thisComponent.appLayerItem.name == "JobQueueManager") {
                xul.startTest("Upgrade.ResourceManager")
                xul.skipTest("Upgrade.ResourceManager")
            }
        }

        //If aasdkApp or npsApp is null, we start and skip test inside the thread that upgrades these components. This is because we need to update the status to skipped for each JMA and RPR machine. For ex: Result of Upgrade.AASDK.CDAJMASTAGE001 will have status Skipped.
        CDABase aasdkApp = upgradeList.find {
            it.appLayerItem.name.contains("AASDKbld")
        }
        CDABase npsApp = upgradeList.find {
            it.appLayerItem.name.contains("PDS-NPS")
        }
        CDABase caasApp = upgradeList.find {
            it.appLayerItem.name.contains("CAAS")
        }
        if(caasApp == null) {
            xul.startTest("Upgrade.CAAS")
            xul.skipTest("Upgrade.CAAS")
        }

        CDABase pdsWorker = upgradeList.find {
            it.appLayerItem.name.contains("PDS-Prov")
        }
        if(pdsWorker == null) {
            xul.startTest("Upgrade.PDSProv")
            xul.skipTest("Upgrade.PDSProv")
        }

        m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Starting ${upgradeType} upgrade in ${env} environment.")

        allInfrastructureMachines.each {theMachine ->
            if(theMachine.role == Constants.ROLE_TYPE.INTEROPBSTAR) {
                BStar bstarApp = upgradeList.find {it.serviceName == "BStar"} as BStar
                if(bstarApp == null) {
                    xul.startTest("Upgrade.BStar")
                    xul.skipTest("Upgrade.BStar")
                } else {
                    aThread = Thread.start("Thread-BStar-Upgrade", {
                        try {
                            xul.startTest("Upgrade.BStar")
                            if(bstarApp.doUpgrade()) {
                                HashMap<String, String> newVersions = bstarApp.getBStarVersions()
                                m_aasdk.Log.Info("Successfully upgraded ${bstarApp.serviceName} at ${bstarApp.bstarFdqn} to the following versions ${newVersions}")
                                m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Successfully upgraded ${bstarApp.serviceName} at ${bstarApp.bstarFdqn} to the following versions ${newVersions}")
                                xul.passTest("Upgrade.BStar", "\"Successfully upgraded ${bstarApp.serviceName} at ${bstarApp.bstarFdqn} to the following versions ${newVersions}")
                            } else {
                                HashMap<String, String> failedUpgradePlan = bstarApp.getBStarComponentsToUpgrade()
                                m_aasdk.Log.Error("Failed to upgrade ${bstarApp.serviceName} at ${bstarApp.bstarFdqn} to the following versions ${failedUpgradePlan}")
                                m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Failed to upgrade ${bstarApp.serviceName} at ${bstarApp.bstarFdqn} to the following versions ${failedUpgradePlan}")
                                xul.failTest("Upgrade.BStar", "Failed to upgrade ${bstarApp.serviceName} at ${bstarApp.bstarFdqn} to the following versions ${failedUpgradePlan}")
                                overallResult.compareAndSet(true, false)
                            }
                            // Stop the BASR service (which stops BAX too), clear the contents in the C:\BASR\cache folder and start the BAX service (that also starts BASR). Run commands with NRA
                            xul.startTest("Clear.BStar.Cache")
                            boolean clearCacheRestartServices = theMachine.stopService("CDA-BASR-Service", 90, "/Y")
                            //Clear out the contents in C:\BASR\cache directory
                            clearCacheRestartServices &= theMachine.deleteDirectory("C:\\BASR\\cache\\ROOT")
                            clearCacheRestartServices &= theMachine.startService("CDA-BAX-Service", 90, "/Y")
                            if(clearCacheRestartServices){
                                m_aasdk.Log.Info("Deleted C:\\BASR\\cache\\ROOT and restarted the BASR and BAX services")
                                xul.passTest("Clear.BStar.Cache", "Deleted C:\\BASR\\cache\\ROOT and restarted the BASR and BAX services")
                            } else {
                                m_aasdk.Log.Error("Failed to delete C:\\BASR\\cache\\ROOT and/or restart  the BASR and BAX services")
                                xul.failTest("Clear.BStar.Cache", "Failed to delete C:\\BASR\\cache\\ROOT and/or restart the BASR and BAX services")
                                overallResult.compareAndSet(true, false)
                            }
                            //Upgrade NRA
                            if(!deployNRA(theMachine, nraItemWindows.get(0))) {
                                overallResult.compareAndSet(true, false)
                            }
                        } catch(Exception ex) {
                            throw ex
                        } finally {
                            m_aasdk.Log.Info("Exiting thread: Thread-BStar-Upgrade")
                            m_aasdk.Log.syncLog()
                        }
                    })
                    myThreads.add(aThread)
                }
            }

            if(theMachine.role == Constants.ROLE_TYPE.INTEROPJMS) {
                aThread = Thread.start("Thread-CDA_Portal-Upgrade", {
                    try {
                        if(!deployNRA(theMachine, nraItemWindows.get(0))) {
                            overallResult.compareAndSet(true, false)
                        }
                        CDA_ON_CDA cda_on_cda = new CDA_ON_CDA(m_aasdk, appLayer)
                        //Enter ePortal MM
                        xul.startTest("EnterMaintenanceMode.CDA_Portal")
                        if(cda_on_cda.enterMaintenanceMode()) {
                            xul.passTest("EnterMaintenanceMode.CDA_Portal")
                            boolean ePortalUpgrade = true
                            //Upgrade ePortal if it needs to be upgraded
                            if(ePortalApp != null) {
                                xul.startTest("Upgrade.${ePortalApp.appLayerItem.name}")
                                m_aasdk.Log.Trace("Starting ${ePortalApp.appLayerItem.name} deployment on ${theMachine.getName()}")
                                if(ePortalApp.doUpgrade(theMachine) && ePortalApp.getDeployedVersion() == ePortalApp.appLayerItem.getArtifactVB()) {
                                    m_aasdk.Log.Info("Successfully upgraded ${ePortalApp.appLayerItem.name} to version ${ePortalApp.appLayerItem.getArtifactVB()}")
                                    xul.passTest("Upgrade.${ePortalApp.appLayerItem.name}", "Successfully upgraded ${ePortalApp.appLayerItem.name} to version ${ePortalApp.appLayerItem.getArtifactVB()}", ePortalApp.appLayerItem)
                                } else {
                                    m_aasdk.Log.Error("Failed to upgrade ${ePortalApp.appLayerItem.name} on ${theMachine.getName()}")
                                    xul.failTest("Upgrade.${ePortalApp.appLayerItem.name}", "Failed to upgrade ${ePortalApp.appLayerItem.name} on ${theMachine.getName()}", ePortalApp.appLayerItem)
                                    overallResult.compareAndSet(true, false)
                                    ePortalUpgrade = false
                                }
                                // Call ePortal's doConfigure() method
                                if(ePortalUpgrade) {
                                    xul.startTest("Configure.${ePortalApp.appLayerItem.name}")
                                    if(!ePortalApp.doConfigure()) {
                                        m_aasdk.Log.Error("Failed to configure ${ePortalApp.appLayerItem.name} on ${theMachine.getName()} after upgrade")
                                        xul.failTest("Configure.${ePortalApp.appLayerItem.name}", "Failed to configure ${ePortalApp.appLayerItem.name} on ${theMachine.getName()} after upgrade", ePortalApp.appLayerItem)
                                        overallResult.compareAndSet(true, false)
                                    } else {
                                        m_aasdk.Log.Info("Successfully configured ${ePortalApp.appLayerItem.name} on ${theMachine.getName()} after upgrade")
                                        xul.passTest("Configure.${ePortalApp.appLayerItem.name}", "Successfully configured ${ePortalApp.appLayerItem.name} on ${theMachine.getName()} after upgrade", ePortalApp.appLayerItem)
                                    }
                                } else {
                                    m_aasdk.Log.Info("Skip configuring ${ePortalApp.appLayerItem.name} on ${theMachine.getName()} cuz upgrade failed")
                                    xul.skipTest("Configure.${ePortalApp.appLayerItem.name}", "Skip configuring ${ePortalApp.appLayerItem.name} on ${theMachine.getName()} cuz upgrade failed", ePortalApp.appLayerItem)
                                }
                            } else {
                                xul.skipTest("Upgrade.CDA_Portal")
                            }
                            //Exit ePortal MM once JQM is upgraded/skipped
                            xul.startTest("ExitMaintenanceMode.CDA_Portal")
                            boolean readyStatus = false
                            long startTime = System.currentTimeMillis()
                            long currentTime = startTime
                            long waitTime = 900 * 1000 //15 mins
                            while(currentTime - startTime < waitTime && !readyStatus) {
                                //Check if JQM deployment has either succeeded or been skipped before proceeding with exiting ePortal MM
                                XUnitResult jqmUpgradeResult = xul.getResult("Upgrade.JobQueueManager")
                                if(jqmUpgradeResult != null) {
                                    readyStatus = jqmUpgradeResult.resultType == XUnitResult.XRESULT_TYPE.SKIPPED
                                }
                                XUnitResult jqmServiceStartupResult = xul.getResult("ServiceStartup.JobQueueManager")
                                if(jqmServiceStartupResult != null) {
                                    readyStatus = jqmServiceStartupResult.resultType == XUnitResult.XRESULT_TYPE.PASSED
                                }
                                if(readyStatus && ePortalUpgrade) {
                                    if(cda_on_cda.exitMaintenanceMode()) {
                                        xul.passTest("ExitMaintenanceMode.CDA_Portal")
                                    } else {
                                        xul.failTest("ExitMaintenanceMode.CDA_Portal")
                                        overallResult.compareAndSet(true, false)
                                    }
                                } else {
                                    Thread.sleep(5000)
                                    m_aasdk.Log.Trace("Sleeping for 5 more secs before checking if JQM deployment has completed.")
                                }
                                currentTime = System.currentTimeMillis()
                            }
                        } else {
                            xul.failTest("EnterMaintenanceMode.CDA_Portal")
                            overallResult.compareAndSet(true, false)
                        }
                    } catch(Exception ex) {
                        throw ex
                    } finally {
                        m_aasdk.Log.Info("Exiting thread: Thread-CDA_Portal-Upgrade")
                        m_aasdk.Log.syncLog()
                    }
                })
                aThread.setPriority(8)
                myThreads.add(aThread)

                aThread = Thread.start("Thread-JQM-RM-Upgrade", {
                    try {
                        if(!jqmAndRmApp.isEmpty()) {
                            jqmAndRmApp.each {component ->
                                // First put both components in maintenance mode
                                m_aasdk.Log.Trace("Putting ${component.appLayerItem.name} into maintenance mode on ${theMachine.getName()}")
                                xul.startTest("EnterMaintenanceMode.${component.appLayerItem.name}")
                                if(component.enterMaintenanceMode()) {
                                    xul.passTest("EnterMaintenanceMode.${component.appLayerItem.name}")
                                } else {
                                    xul.failTest("EnterMaintenanceMode.${component.appLayerItem.name}")
                                }
                            }
                            //Wait for NRA deploy to finish on the JMS machine before proceeding with JQM/RM upgrade
                            long startTime = System.currentTimeMillis()
                            long currentTime = startTime
                            long waitTime = 300 * 1000 //5 mins
                            boolean readyStatus = false
                            while(currentTime - startTime < waitTime && !readyStatus) {
                                XUnitResult nraUpgradeResult = xul.getResult("Upgrade.NRA.${theMachine.getName()}")
                                if(nraUpgradeResult != null) {
                                    readyStatus = nraUpgradeResult.resultType == XUnitResult.XRESULT_TYPE.PASSED || nraUpgradeResult.resultType == XUnitResult.XRESULT_TYPE.SKIPPED
                                }
                                if(readyStatus) {
                                    jqmAndRmApp.each {component ->
                                        xul.startTest("Upgrade.${component.appLayerItem.name}")
                                        m_aasdk.Log.Trace("Starting ${component.appLayerItem.name} deployment on ${theMachine.getName()}")
                                        if(component.doUpgrade(theMachine)) {
                                            m_aasdk.Log.Info("Successfully upgraded ${component.appLayerItem.name} on ${theMachine.getName()}")
                                            xul.passTest("Upgrade.${component.appLayerItem.name}", "Successfully upgraded ${component.appLayerItem.name} on ${theMachine.getName()}", component.appLayerItem)
                                        } else {
                                            m_aasdk.Log.Error("Failed to upgrade ${component.appLayerItem.name} on ${theMachine.getName()}")
                                            xul.failTest("Upgrade.${component.appLayerItem.name}", "Failed to upgrade ${component.appLayerItem.name} on ${theMachine.getName()}", component.appLayerItem)
                                            overallResult.compareAndSet(true, false)
                                        }
                                    }
                                } else {
                                    Thread.sleep(5000)
                                    m_aasdk.Log.Trace("Sleeping for 5 more secs before checking if NRA deployment on ${theMachine.getName()} has completed.")
                                }
                            }

                            //Check if ePortal deployment has either succeeded or been skipped to proceed with JQM and RM service startup
                            startTime = System.currentTimeMillis()
                            currentTime = startTime
                            waitTime = 600 * 1000 //10 mins
                            readyStatus = false
                            while(currentTime - startTime < waitTime && !readyStatus) {
                                XUnitResult ePortalUpgradeResult = xul.getResult("Upgrade.CDA_Portal")
                                if(ePortalUpgradeResult != null) {
                                    readyStatus = ePortalUpgradeResult.resultType == XUnitResult.XRESULT_TYPE.PASSED || ePortalUpgradeResult.resultType == XUnitResult.XRESULT_TYPE.SKIPPED
                                }
                                if(readyStatus) {
                                    jqmAndRmApp.each {component ->
                                        // Restart service only if the upgrade before was successful
                                        xul.startTest("ServiceStartup.${component.appLayerItem.name}")
                                        XUnitResult componentUpgradeResult = xul.getResult("Upgrade.${component.appLayerItem.name}")
                                        if(componentUpgradeResult != null && componentUpgradeResult.resultType == XUnitResult.XRESULT_TYPE.PASSED) {
                                            m_aasdk.Log.Info("Proceeding with service restart for ${component.appLayerItem.name} cuz ePortal deployment is complete and ${component.appLayerItem.name} upgrade was successful")
                                            if(theMachine.startService(component.serviceName) && component.getDeployedVersion() == component.appLayerItem.getArtifactVB()) {
                                                m_aasdk.Log.Info("Successfully restarted service ${component.serviceName} on ${theMachine.getName()} for ${component.appLayerItem.name}, upgraded to version ${component.appLayerItem.getArtifactVB()}")
                                                if(component instanceof JobQueueManager && component.doQViewStartupAfterUpgrade) {
                                                    if(theMachine.startService(component.serviceNameQView)) {
                                                        m_aasdk.Log.Info("Successfully started service ${component.serviceNameQView} on ${theMachine.getName()} for ${component.appLayerItem.name}, upgraded to version ${component.appLayerItem.getArtifactVB()}")
                                                    } else {
                                                        m_aasdk.Log.Warn("Unable to start ${component.serviceNameQView} on ${theMachine.getName()}. Not a deal breaker.")
                                                    }
                                                }
                                                xul.passTest("ServiceStartup.${component.appLayerItem.name}", "Successfully upgraded ${component.appLayerItem.name} on ${theMachine.getName()} to version ${component.appLayerItem.getArtifactVB()}", component.appLayerItem)
                                                //Exit maintenance mode
                                                xul.startTest("ExitMaintenanceMode.${component.appLayerItem.name}")
                                                if(component.exitMaintenanceMode()) {
                                                    xul.passTest("ExitMaintenanceMode.${component.appLayerItem.name}")
                                                } else {
                                                    xul.failTest("ExitMaintenanceMode.${component.appLayerItem.name}")
                                                }
                                            } else {
                                                m_aasdk.Log.Error("Failed to restart service ${component.serviceName} on ${theMachine.getName()}")
                                                xul.failTest("ServiceStartup.${component.appLayerItem.name}", "Failed to restart service ${component.serviceName} on ${theMachine.getName()}", component.appLayerItem)
                                                overallResult.compareAndSet(true, false)
                                            }
                                        } else {
                                            m_aasdk.Log.Error("Skipping ${component.serviceName} service restart for ${component.appLayerItem.name} cuz the upgrade failed on ${theMachine.getName()}. componentUpgradeResult.")
                                            xul.skipTest("ServiceStartup.${component.appLayerItem.name}")
                                        }
                                    }
                                } else {
                                    Thread.sleep(5000)
                                    m_aasdk.Log.Trace("Sleeping for 5 more secs before checking if ePortal deployment has completed.")
                                }
                                currentTime = System.currentTimeMillis()
                            }
                        }
                    } catch(Exception ex) {
                        throw ex
                    } finally {
                        m_aasdk.Log.Info("Exiting thread: Thread-JQM-RM-Upgrade")
                        m_aasdk.Log.syncLog()
                    }
                })
                myThreads.add(aThread)
            }

            // Start a thread for CAAS machine updates
            if(theMachine.role == Constants.ROLE_TYPE.INTEROPCAAS) {
                aThread = Thread.start("Thread-CAAS-Upgrade", {
                    try {
                        //Deploy NRA to the CAAS machine
                        if(!deployNRA(theMachine, nraItemLinux.get(0))) {
                            overallResult.compareAndSet(true, false)
                        }

                        if(caasApp != null) {
                            boolean caasResult = true
                            // First put CAAS in maintenance mode
                            xul.startTest("EnterMaintenanceMode.${caasApp.appLayerItem.name}")
                            if(caasApp.enterMaintenanceMode()) {
                                xul.passTest("EnterMaintenanceMode.${caasApp.appLayerItem.name}")
                            } else {
                                xul.failTest("EnterMaintenanceMode.${caasApp.appLayerItem.name}")
                            }

                            // Upgrade CAAS
                            if(caasResult) {
                                m_aasdk.Log.Trace("Starting ${caasApp.appLayerItem.name} deployment on ${theMachine.getName()}")
                                xul.startTest("Upgrade.${caasApp.appLayerItem.name}")
                                if(caasApp.doUpgrade(theMachine) && caasApp.getDeployedVersion() == caasApp.appLayerItem.getArtifactVB()) {
                                    m_aasdk.Log.Info("Successfully upgraded ${caasApp.appLayerItem.name} on ${theMachine.getName()} to version ${caasApp.appLayerItem.getArtifactVB()}")
                                    xul.passTest("Upgrade.${caasApp.appLayerItem.name}", "Successfully upgraded ${caasApp.appLayerItem.name} on ${theMachine.getName()}", caasApp.appLayerItem)
                                    m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Successfully upgraded ${caasApp.appLayerItem.name} on ${theMachine.getName()} to version ${caasApp.appLayerItem.getArtifactVB()}")
                                } else {
                                    m_aasdk.Log.Error("Failed to upgrade ${caasApp.appLayerItem.name} on ${theMachine.getName()} to version ${caasApp.appLayerItem.getArtifactVB()}")
                                    xul.failTest("Upgrade.${caasApp.appLayerItem.name}", "Failed to upgrade ${caasApp.appLayerItem.name} on ${theMachine.getName()}", caasApp.appLayerItem)
                                    m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Failed to upgrade ${caasApp.appLayerItem.name} on ${theMachine.getName()} to version ${caasApp.appLayerItem.getArtifactVB()}")
                                    caasResult &= false
                                    overallResult.compareAndSet(true, false)
                                }
                            }
                            // Don't exit maintenance mode if jobs are still in progress or upgrade failed
                            if(caasResult) {
                                //Exit maintenance mode
                                xul.startTest("ExitMaintenanceMode.${caasApp.appLayerItem.name}")
                                if(caasApp.exitMaintenanceMode()) {
                                    xul.passTest("ExitMaintenanceMode.${caasApp.appLayerItem.name}")
                                } else {
                                    xul.failTest("ExitMaintenanceMode.${caasApp.appLayerItem.name}")
                                }
                            }
                        }
                    } catch(Exception ex) {
                        throw ex
                    } finally {
                        m_aasdk.Log.Info("Exiting thread: Thread-CAAS-Upgrade")
                        m_aasdk.Log.syncLog()
                    }
                })
                myThreads.add(aThread)
            }

            // Start a thread to deploy NRA to the SQL machine
            if(theMachine.role == Constants.ROLE_TYPE.DATABASE) {
                aThread = Thread.start("Thread-NRA-Upgrade-SQLMachine", {
                    try {
                        if(!deployNRA(theMachine, nraItemWindows.get(0))) {
                            overallResult.compareAndSet(true, false)
                        }
                    } catch(Exception ex) {
                        throw ex
                    } finally {
                        m_aasdk.Log.Info("Exiting thread: Thread-NRA-Upgrade-SQLMachine")
                        m_aasdk.Log.syncLog()
                    }
                })
                myThreads.add(aThread)
            }

            //Start a thread to deploy AASDK, NPS and NRA for each JMA and RPR machine
            if(theMachine.role == Constants.ROLE_TYPE.INTEROPJMA || theMachine.role == Constants.ROLE_TYPE.INTEROPREAPER) {
                if(theMachine.OSType == Constants.OSTYPE.WINDOWS){
                    aThread = Thread.start("Thread-AASDK-NPS-Upgrade-${theMachine.getName()}", {
                        try {
                            // Loop until AASDK and NPS upgrade has passed, failed or skipped
                            xul.startTest("Upgrade.AASDKbld.${theMachine.getName()}")
                            xul.startTest("Upgrade.PDS-NPS.${theMachine.getName()}")
                            boolean aasdkUpgradeResult, npsUpgradeResult, upgradeComplete = false
                            if(aasdkApp == null || aasdkApp.getVersion(theMachine) == aasdkApp.appLayerItem.getArtifactVB()) {
                                xul.skipTest("Upgrade.AASDKbld.${theMachine.getName()}")
                            }
                            if(npsApp == null || npsApp.getVersion(theMachine) == npsApp.appLayerItem.getArtifactVB()) {
                                xul.skipTest("Upgrade.PDS-NPS.${theMachine.getName()}")
                            }

                            CDA cda = new CDA(m_aasdk)
                            boolean activeStatusBeforeUpgrade = true
                            // Disable worker
                            xul.startTest("DisableWorker.${theMachine.getName()}")
                            // Store worker status, and revert to that state at the end
                            Object worker = cda.getWorker(theMachine.getName().toLowerCase())
                            if(worker != null) {
                                activeStatusBeforeUpgrade = worker.get("active")
                            }
                            if(cda.toggleWorkerActiveStatus(theMachine.getName().toLowerCase(), false)) {
                                xul.passTest("DisableWorker.${theMachine.getName()}", "Disabled worker on ${theMachine.getName()}")
                            } else {
                                xul.failTest("DisableWorker.${theMachine.getName()}", "Disabled worker on ${theMachine.getName()}")
                            }

                            long startTime = System.currentTimeMillis()
                            long currentTime = startTime
                            long waitTime = 9000 * 1000 //150 mins, 2.5 hours
                            while(currentTime - startTime < waitTime && !upgradeComplete) {
                                XUnitResult aasdkUpgrade = xul.getResult("Upgrade.AASDKbld.${theMachine.getName()}")
                                XUnitResult npsUpgrade = xul.getResult("Upgrade.PDS-NPS.${theMachine.getName()}")
                                if(AASDKbld.getJobCountForMachine(theMachine) == 0 && aasdkUpgrade.resultType != XUnitResult.XRESULT_TYPE.PASSED) {
                                    if(!aasdkUpgradeResult && aasdkUpgrade.resultType != XUnitResult.XRESULT_TYPE.SKIPPED) {
                                        // Upgrade if there are no jobs in flight
                                        if(aasdkApp.doUpgrade(theMachine) && AASDKbld.getVersion(theMachine) == aasdkApp.appLayerItem.getArtifactVB()) {
                                            m_aasdk.Log.Info("Successfully upgraded ${aasdkApp.appLayerItem.name} on ${theMachine.getName()} to version ${aasdkApp.appLayerItem.getArtifactVB()}")
                                            xul.passTest("Upgrade.${aasdkApp.appLayerItem.name}.${theMachine.name}", "Successfully upgraded ${aasdkApp.appLayerItem.name} on ${theMachine.getName()} to version ${aasdkApp.appLayerItem.getArtifactVB()}", aasdkApp.appLayerItem)
                                            aasdkUpgradeResult = true
                                        } else {
                                            m_aasdk.Log.Error("Failed to upgrade ${aasdkApp.appLayerItem.name} on ${theMachine.getName()} to version ${aasdkApp.appLayerItem.getArtifactVB()}. We will rety upgrade and validating the version after upgrade.")
                                            xul.failTest("Upgrade.${aasdkApp.appLayerItem.name}.${theMachine.name}", "Failed to upgrade ${aasdkApp.appLayerItem.name} on ${theMachine.getName()} to version ${aasdkApp.appLayerItem.getArtifactVB()}", aasdkApp.appLayerItem)
                                        }
                                    } else {
                                        // Skipping AASDK upgrade
                                        aasdkUpgradeResult = true
                                    }
                                }

                                if(NodeProv.getJobCountForMachine(theMachine) == 0 && npsUpgrade.resultType != XUnitResult.XRESULT_TYPE.PASSED) {
                                    if(!npsUpgradeResult && npsUpgrade.resultType != XUnitResult.XRESULT_TYPE.SKIPPED) {
                                        // Upgrade if there are no jobs in flight
                                        if(npsApp.doUpgrade(theMachine) && NodeProv.getVersion(theMachine) == npsApp.appLayerItem.getArtifactVB()) {
                                            m_aasdk.Log.Info("Successfully upgraded ${npsApp.appLayerItem.name} on ${theMachine.getName()} to version ${npsApp.appLayerItem.getArtifactVB()}")
                                            xul.passTest("Upgrade.${npsApp.appLayerItem.name}.${theMachine.name}", "Successfully upgraded ${npsApp.appLayerItem.name} on ${theMachine.getName()} to version ${npsApp.appLayerItem.getArtifactVB()}", npsApp.appLayerItem)
                                            npsUpgradeResult = true
                                        } else {
                                            m_aasdk.Log.Error("Failed to upgrade ${npsApp.appLayerItem.name} on ${theMachine.getName()} to version ${npsApp.appLayerItem.getArtifactVB()}. We will rety upgrade and validating the version after upgrade.")
                                            xul.failTest("Upgrade.${npsApp.appLayerItem.name}.${theMachine.name}", "Failed to upgrade ${npsApp.appLayerItem.name} on ${theMachine.getName()} to version ${npsApp.appLayerItem.getArtifactVB()}", npsApp.appLayerItem)
                                        }
                                    } else {
                                        // Skipping NPS upgrade
                                        npsUpgradeResult = true
                                    }
                                }
                                upgradeComplete = aasdkUpgradeResult && npsUpgradeResult
                                m_aasdk.Log.Debug("Results on ${theMachine.getName()}- aasdkUpgradeResult: ${aasdkUpgradeResult}, npsUpgradeResult: ${npsUpgradeResult}, upgradeComplete: ${upgradeComplete}")
                                if(!upgradeComplete) {
                                    Thread.sleep(30000)
                                    m_aasdk.Log.Trace("Pending upgrade on ${theMachine.getName()}. Sleeping for 30 secs before checking if jobs have completed and attempting upgrade.")
                                }
                                currentTime = System.currentTimeMillis()
                            }
                            if(!upgradeComplete) {
                                m_aasdk.Log.Error("Either AASDK and NPS upgrade failed on ${theMachine.getName()}. Scroll up for details.")
                                overallResult.compareAndSet(true, false)
                            } else {
                                m_aasdk.Log.Info("Successfully upgraded AASDK and NPS on ${theMachine.getName()}")
                            }

                            // Deploy NRA before turning the workers back on
                            if(!deployNRA(theMachine, nraItemWindows.get(0))) {
                                overallResult.compareAndSet(true, false)
                            }

                            // Ensure JQM has finished upgrade before enabling workers again
                            boolean readyStatus = false
                            startTime = System.currentTimeMillis()
                            currentTime = startTime
                            waitTime = 1200 * 1000 //20 mins
                            while(currentTime - startTime < waitTime && !readyStatus) {
                                XUnitResult jqmUpgradeResult = xul.getResult("Upgrade.JobQueueManager")
                                XUnitResult jqmServiceRestartResult = xul.getResult("ServiceStartup.JobQueueManager")
                                if(jqmUpgradeResult != null) {
                                    readyStatus = jqmUpgradeResult.resultType == XUnitResult.XRESULT_TYPE.SKIPPED
                                }
                                if(jqmServiceRestartResult != null) {
                                    readyStatus = jqmServiceRestartResult.resultType == XUnitResult.XRESULT_TYPE.PASSED
                                }
                                if(readyStatus) {
                                    // Enable the worker
                                    xul.startTest("EnableWorker.${theMachine.getName()}")
                                    if(cda.toggleWorkerActiveStatus(theMachine.getName().toLowerCase(), activeStatusBeforeUpgrade)) {
                                        m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Enabled worker on ${theMachine.getName()} after upgrade")
                                        xul.passTest("EnableWorker.${theMachine.getName()}", "Enabled worker on ${theMachine.getName()}")
                                    } else {
                                        xul.failTest("EnableWorker.${theMachine.getName()}", "Enabled worker on ${theMachine.getName()}")
                                        overallResult.compareAndSet(true, false)
                                    }

                                } else {
                                    Thread.sleep(5000)
                                    m_aasdk.Log.Trace("Sleeping for 5 more secs before checking if JQM deployment has completed.")
                                }
                                currentTime = System.currentTimeMillis()
                            }
                        } catch(Exception ex) {
                            m_aasdk.Log.Error("Caught exception on ${theMachine.getName()}.", ex)
                            throw ex
                        } finally {
                            m_aasdk.Log.Info("Exiting thread: Thread-AASDK-NPS-Upgrade-${theMachine.getName()}")
                            m_aasdk.Log.syncLog()
                        }
                    })
                    myThreads.add(aThread)
                }
                else if (theMachine.OSType == Constants.OSTYPE.LINUX) {
                    //this code assumes that PDS-Prov will only (and always) be installed on JMA machines that are linux
                    aThread = Thread.start("Thread-PDSProv-Upgrade-${theMachine.getName()}", {
                        try {
                            xul.startTest("Upgrade.PDSProv.${theMachine.getName()}")
                            if(pdsWorker != null) {
                                CDA cda = new CDA(m_aasdk)
                                boolean upgradeComplete = false
                                boolean activeStatusBeforeUpgrade = true

                                // Disable worker
                                xul.startTest("DisableWorker.${theMachine.getName()}")
                                // Store worker status, and revert to that state at the end
                                Object worker = cda.getWorker(theMachine.getName().toLowerCase())
                                if(worker != null) {
                                    activeStatusBeforeUpgrade = worker.get("active")
                                }
                                if(cda.toggleWorkerActiveStatus(theMachine.getName().toLowerCase(), false)) {
                                    xul.passTest("DisableWorker.${theMachine.getName()}", "Disabled worker on ${theMachine.getName()}")
                                } else {
                                    xul.failTest("DisableWorker.${theMachine.getName()}", "Disabled worker on ${theMachine.getName()}")
                                }

                                long startTime = System.currentTimeMillis()
                                long currentTime = startTime
                                long waitTime = 9000 * 1000 //150 mins, 2.5 hours
                                while(currentTime - startTime < waitTime && !upgradeComplete) {
                                    worker = cda.getWorker(theMachine.getName().toLowerCase())
                                    if(worker != null && worker.get("currentWorkCount") == 0) {
                                        m_aasdk.Log.Trace("Starting ${pdsWorker.appLayerItem.name} deployment on ${theMachine.getName()}")
                                        if(pdsWorker.doUpgrade(theMachine as Machine)) {
                                            m_aasdk.Log.Info("Successfully upgraded ${pdsWorker.appLayerItem.name} on ${theMachine.getName()} to version ${pdsWorker.appLayerItem.getArtifactVB()}")
                                            xul.passTest("Upgrade.PDSProv.${theMachine.getName()}", "Successfully upgraded ${pdsWorker.appLayerItem.name} on ${theMachine.getName()}", pdsWorker.appLayerItem)
                                            upgradeComplete = true
                                        } else {
                                            m_aasdk.Log.Error("Failed to upgrade PDSProv on ${theMachine.getName()} to version ${pdsWorker.appLayerItem.getArtifactVB()}")
                                            xul.failTest("Upgrade.PDSProv.${theMachine.getName()}", "Failed to upgrade ${pdsWorker.appLayerItem.name} on ${theMachine.getName()}", pdsWorker.appLayerItem)
                                            overallResult.compareAndSet(true, false)
                                        }
                                    }

                                    m_aasdk.Log.Debug("Results on ${theMachine.getName()}- is PDS-Prov upgrade done: ${upgradeComplete}")
                                    if(!upgradeComplete) {
                                        Thread.sleep(30000)
                                        if(worker != null){
                                            m_aasdk.Log.Trace("Pending upgrade on ${theMachine.getName()}. Worker currently has ${worker.get("currentWorkCount")} jobs in progress. Sleeping for 30 secs before checking if jobs have completed and attempting upgrade. ")
                                        } else {
                                            m_aasdk.Log.Trace("Pending upgrade on ${theMachine.getName()}. Received null worker for machine, unable to determine current work count. Sleeping for 30 secs before trying again.")
                                        }
                                    }
                                    currentTime = System.currentTimeMillis()
                                }

                                if(!upgradeComplete) {
                                    m_aasdk.Log.Error("PDS-Prov upgrade failed on ${theMachine.getName()}. Scroll up for details.")
                                    overallResult.compareAndSet(true, false)
                                } else {
                                    m_aasdk.Log.Info("Successfully upgraded PDS-Prov on ${theMachine.getName()}")
                                }

                                // Deploy NRA before turning the workers back on
                                if(!deployNRA(theMachine, nraItemWindows.get(0))) {
                                    overallResult.compareAndSet(true, false)
                                }

                                //now that upgrade is done, enable the worker machine
                                xul.startTest("EnableWorker.${theMachine.getName()}")
                                if(cda.toggleWorkerActiveStatus(theMachine.getName().toLowerCase(), activeStatusBeforeUpgrade)) {
                                    m_aasdk.Helper.postUpdateStatusToTeams(m_aasdk, "Enabled worker on ${theMachine.getName()} after upgrade")
                                    xul.passTest("EnableWorker.${theMachine.getName()}", "Enabled worker on ${theMachine.getName()}")
                                } else {
                                    xul.failTest("EnableWorker.${theMachine.getName()}", "Enabled worker on ${theMachine.getName()}")
                                    overallResult.compareAndSet(true, false)
                                }

                            } else {
                                m_aasdk.Log.Info("No upgrade needed for PDSProv.")
                                xul.skipTest("Upgrade.PDSProv.${theMachine.getName()}")
                            }
                        } catch(Exception ex) {
                            throw ex
                        } finally {
                            m_aasdk.Log.Info("Exiting thread: Thread-PDSProv-Upgrade")
                            m_aasdk.Log.syncLog()
                        }
                    })
                    myThreads.add(aThread)
                }
            }
        }
        try {
            m_aasdk.Log.Info("Joining (${myThreads.size()}) upgrade threads.")
            myThreads.each {
                it.join()
            }
        } catch(InterruptedException ie) {
            m_aasdk.Log.Error("InterruptedException: ${ie}")
        }
        m_aasdk.Log.Info("Done with all (${myThreads.size()}) upgrade threads. Overall result: ${overallResult.get()}")
        return overallResult.get()
    }

    boolean deployNRA(Machine machine, AppLayerItem nraAli) {
        OSLayer os = new OSLayer(m_aasdk)
        if(needNRAUpgrade(machine, nraAli)) {
            xul.startTest("Upgrade.NRA.${machine.getName()}")
            if(os.deployNRA(machine)) {
                xul.passTest("Upgrade.NRA.${machine.getName()}", "Upgraded NRA on ${machine.getName()} successfully", nraAli)
            } else {
                m_aasdk.Log.Error("Failed to upgrade NRA on ${machine.getName()}")
                xul.failTest("Upgrade.NRA.${machine.getName()}", "Failed to upgrade NRA on ${machine.getName()}", nraAli)
                return false
            }
        }

        // Clean NRA Logs
        xul.startTest("CleanNRA.${machine.getName()}")
        if(cleanNRALogs(machine)) {
            xul.passTest("CleanNRA.${machine.getName()}", "Cleaned NRA logs on ${machine.getName()}")
        } else {
            xul.failTest("CleanNRA.${machine.getName()}", "Cleaned NRA logs on ${machine.getName()}")
            return false
        }
        return true
    }

    boolean needNRAUpgrade(Machine machine, AppLayerItem nraAli) {
        if(machine.getNra().getRunningNraVersion() == nraAli.getArtifactVB()) {
            m_aasdk.Log.Debug("No need to deploy NRA to machine ${machine.getName()}. NRA is already at version ${nraAli.getArtifactVB()}")
            xul.startTest("Upgrade.NRA.${machine.getName()}")
            xul.skipTest("Upgrade.NRA.${machine.getName()}", "NRA is already at version ${nraAli.getArtifactVB()}", nraAli)
            return false
        }
        return true
    }

    protected boolean cleanNRALogs(Machine theMachine) {
        final AtomicBoolean overallResult = new AtomicBoolean(true)

        try {
            //copy current log file, then call the NRA api resetLogs
            String nraLogFolder = m_aasdk.Helper.joinPathsEx(theMachine.getOSType(),theMachine.getNra().getNRARoot(theMachine.getOSType()), "Logs")
            if(theMachine.getOSType() == Constants.OSTYPE.LINUX) {
                nraLogFolder = "/" + m_aasdk.Helper.joinPathsEx(theMachine.getOSType(),"tmp", "NRA")
            }
            String nraLogFile = m_aasdk.Helper.joinPathsEx(theMachine.getOSType(), nraLogFolder, "NRA.log")
            String newNraLogFile = m_aasdk.Helper.joinPathsEx(theMachine.getOSType(), nraLogFolder, "NRA-${LocalDate.now()}-${Instant.now().toEpochMilli()}.log")

            if(theMachine.getNra().fileExists(nraLogFile)) {
                String copyCmd = "copy ${nraLogFile} ${newNraLogFile}"
                if(theMachine.getOSType() == Constants.OSTYPE.LINUX) {
                    copyCmd = "cp ${nraLogFile} ${newNraLogFile}"
                }
                AResult res = theMachine.getNra().execute(copyCmd, 30, true)
                if(res.getResultType() == Constants.RESULT_TYPE.SUCCESS) {
                    int attempts = 0
                    int retries = 3
                    boolean wasSuccessful = false
                    while(!wasSuccessful && attempts < retries) {
                        wasSuccessful = theMachine.getNra().resetLog()
                        attempts++
                        if(!wasSuccessful) {
                            sleep(10000) //10 second sleep
                        }
                    }
                    if(!wasSuccessful){
                        m_aasdk.Log.Error("Failed to reset logs on ${theMachine.getName()}")
//                        overallResult.compareAndSet(true, false) #AUTOMATIOO-16160 Commented out becuase NRA Reset is currently flaky, Re-enable once the issue is fixed..
                    }

                    //delete all files older than 60 days
                    //This long cmd is necessary to suppress the error "No files found", it will still return an error to NRA if any other error is thrown by the command. Source: https://stackoverflow.com/questions/16820681/suppress-forfiles-no-files-found-error
                    String deleteOldLogsCmd = "forfiles /p \"${nraLogFolder}\" /s /m *.* /D -60 /C \"cmd /c del @path\" 2>&1 |  findstr /V /O /C:\"ERROR: No files found with the specified search criteria.\"2>&1 | findstr ERROR&&EXIT /B 1||EXIT /B 0"

                    if(theMachine.getOSType() == Constants.OSTYPE.LINUX) {
                        deleteOldLogsCmd = "find ${nraLogFolder} -type f -mtime +60 -delete"
                    }
                    res = theMachine.getNra().execute(deleteOldLogsCmd, 60 * 10, true)
                    if(res.getResultType() != Constants.RESULT_TYPE.SUCCESS) {
                        m_aasdk.Log.Error("Failed to delete old logs on ${theMachine.getName()}: ${res.message}")
                        overallResult.compareAndSet(true, false)
                    }
                }
                else
                {
                    m_aasdk.Log.Error("Failed to execute copy on ${theMachine.getName()}")
                    overallResult.compareAndSet(true, false)
                }
            }
            else {
                m_aasdk.Log.Error("Could not find NRA log file on ${theMachine.getName()}")
                overallResult.compareAndSet(true, false)
            }

            //just to make sure NRA is still working
            if(theMachine.getNra().waitForNraToBeUp(300)) {

                m_aasdk.Log.Info("Successfully cleaned NRA logs on ${theMachine.getName()}")
            }
            else {
                m_aasdk.Log.Error("Unable to clean NRA logs to ${theMachine.getName()}. NRA is now unreachable")
            }
        } catch(Exception ex) {
            throw ex
        } finally {
            m_aasdk.Log.Info("Clean NRA Logs for ${theMachine.getName()} finished")
        }
        return overallResult.get()
    }
}
