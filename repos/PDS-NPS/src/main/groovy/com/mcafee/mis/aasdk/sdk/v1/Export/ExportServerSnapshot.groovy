package com.mcafee.mis.aasdk.sdk.v1.Export

import com.mcafee.mis.aasdk.app.applications.EPO
import com.mcafee.mis.aasdk.app.appservers.HXServerBase
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Credential
import com.mcafee.mis.aasdk.os.Machine
import com.mcafee.mis.aasdk.sdk.AASDKHttpServlet
import com.mcafee.mis.aasdk.sdk.AASDKService
import groovy.json.JsonBuilder
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.apache.commons.io.FilenameUtils
import org.mortbay.jetty.HttpStatus

import javax.servlet.ServletException
import javax.servlet.http.HttpServletRequest
import javax.servlet.http.HttpServletResponse

public class ExportServerSnapshot extends AASDKHttpServlet {
    static ArrayList<Thread> machineThreads = new ArrayList<Thread>()

    public class SnapshotProgress {
        SnapshotProgress(String serverName, String statusString, String ipAddress) {
            server = serverName
            status = statusString
            storageMachine = ipAddress
            startTime = new Date()
        }
        String server
        String status
        String storageMachine
        String storagePath
        Date startTime
        Date endTime
    }
    /**
     * Returns the contents of all ServerSnapshotProgress files on the controller machine
     *
     * GET /Export/ExportEpoSnapshot
     */
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        Map returnResult = [:]

        try {
            JsonSlurper jsonSlurper = new JsonSlurper()
            File folder = new File(Config.joinPaths(Config.getAutomationDirEx(), "ServerSnapshots"))
            for (final File fileEntry : folder.listFiles()) {
                if(FilenameUtils.getExtension(fileEntry.getName()) == "json"){
                    returnResult.put(FilenameUtils.removeExtension(fileEntry.getName()), jsonSlurper.parseText(fileEntry.getText()))
                }
            }
        } catch (Exception e) {
            AASDKService.getAASDK().Log.Info("GET ExportServerSnapshot: error: ${e.message}")
        }

        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(JsonOutput.toJson(returnResult))
    }

    /**
     * POST /Export/ExportEpoSnapshot
     * @param machines - A list of server machine names to generate backups for. Names must be of machines in the Pod PBJ
     */
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int status = HttpStatus.ORDINAL_200_OK
        Map returnResult = [:]
        ArrayList<String> res  = new ArrayList<String>()
        returnResult.put("results", res)

        Map params = AASDKService.getParamsAndRequestBody(req)
        def machineNames = AASDKService.getStringListParam(params, "machines", null)

        if (machineNames != null) {
            machineNames.each {String machineName ->
                    Machine machine = AASDKService.getOSLayer().getMachinesByHostName(machineName)[0]
                    if(machine != null) {
                        if(machine.getRole() == Constants.ROLE_TYPE.EPO)
                        {
                            String epoThreadName = "EPO-Disaster-Recovery-Export"
                            if(runServerBackup(epoThreadName, { backUpEPO(machine) })) {
                                res.add("Successfully started a backup of EPO on ${machine.name}")
                            } else {
                                res.add("Cannot start another EPO backup on ${machine.name}, please wait for the current settings snapshot to finish running")
                            }
                        }
                        else if(machine.getRole() == Constants.ROLE_TYPE.HXSERVER)  //TODO:  Handle NX Disaster Recovery export via similar (same?) code
                        {
                            String hxThreadName = "HX-Disaster-Recovery-Export"
                            if(runServerBackup(hxThreadName, { backUpHXServer(machine) })) {
                                res.add("Successfully started a backup of HX Server on ${machine.name}")
                            } else {
                                res.add("Cannot start another HX Server backup on ${machine.name}, please wait for the current settings snapshot to finish running")
                            }
                        }
                        else {
                            res.add("Machine '${machineName}' does not have a server that can be snapshotted")
                        }
                    } else {
                        res.add("No machine named '${machineName}' could be found within the pod")
                    }
                }
        } else {
            res.add("Missing required parameter: 'machines'")
            status = HttpStatus.ORDINAL_400_Bad_Request
        }

        JsonBuilder json = new JsonBuilder(returnResult)
        resp.setContentType("application/json")
        resp.setStatus(status)
        resp.getWriter().print(json.toPrettyString())
    }
    private static boolean runServerBackup(String threadName, Closure backupFunction) {
        //check if a thread is currently running, can't allow a second thread until first one is complete
        if(!isThreadRunning(threadName)) {
            machineThreads.add(Thread.start(threadName, { backupFunction(); removeFinishedThread(threadName) }))
            return true
        } else {
            return false
        }
    }
    private static boolean isThreadRunning(String threadName) {
        boolean result = false
        machineThreads.each {
            if(it.name == threadName && it.isAlive()) {
                result = true
            }
        }
        return result
    }
    private static void removeFinishedThread(String threadName) {
        Thread thread = null
        machineThreads.each {
            if(it.name == threadName) {
                thread = it
            }
        }
        machineThreads.remove(thread)
    }
    private void updateServerSnapshotProgress(SnapshotProgress progressReport){
        try {
            File progressDir = new File(Config.joinPaths(Config.getAutomationDirEx(), "ServerSnapshots"))
            progressDir.mkdir()

            File saveFile = new File(Config.joinPaths(progressDir.getPath(), "${progressReport.server}.json"))
            saveFile.delete()
            saveFile.createNewFile()

            String json = new JsonBuilder(progressReport).toPrettyString()
            FileWriter myWriter = new FileWriter(saveFile)
            myWriter.write(json)
            myWriter.close()
            AASDKService.getAASDK().Log.Info("Successfully wrote to the file.")
        } catch (IOException e) {
            AASDKService.getAASDK().Log.Info("ExportServerSnapshot.updateServerSnapshotProgress: error: ${e.message}")
        }
    }
    private void backUpEPO(Machine epoMachine) {
        Machine dbMachine = AASDKService.getOSLayer().getMachinesByRole(Constants.ROLE_TYPE.DATABASE)[0]
        SnapshotProgress progress = new SnapshotProgress( epoMachine.getName(), "Running", dbMachine.getIPAddress(false))
        try {
            //run disaster recovery task
            updateServerSnapshotProgress(progress)
            EPO.runDisaterRecoveryTask(AASDKService.getAASDK(), epoMachine)

            String backupPath = backupDatabase(epoMachine, dbMachine)
            progress.status = "done"
            progress.storagePath = backupPath
            progress.endTime = new Date()
        } catch (Exception e) {
            AASDKService.getAASDK().Log.Error("ExportServerSnapshot.backUpEPO: " + e.message)
            progress.status = "Error: ${e.message}"
            progress.endTime = new Date()
        }
        updateServerSnapshotProgress(progress)
    }
    private static String backupDatabase(Machine epoMachine, Machine sqlMachine) {
        String fileBackupDir = Config.joinPaths(Config.getAutomationDirEx(), "EpoBackup")
        String backupWorkingDir = Config.joinPaths(Config.getAutomationDirEx(), "EpoBackupTemp")

        sqlMachine.execute("rmdir /q /s ${fileBackupDir}", 60, true, 3, false) //delete any past backup
        sqlMachine.execute("rmdir /q /s ${backupWorkingDir}", 60, true, 3, false)
        sqlMachine.execute("mkdir ${fileBackupDir}", 60, true, 3, false)
        sqlMachine.execute("mkdir ${backupWorkingDir}", 60, true, 3, false)

        Credential dbCreds = Config.getCredentials(Constants.CREDENTIAL_TYPE.DATABASE)
        String dbName = EPO.getEpoDatabaseName(epoMachine)
        String sqlCmd = "sqlcmd -S localhost -U ${dbCreds.getUsername()} -P ${dbCreds.getPassword()} -Q \"BACKUP DATABASE ${dbName} TO DISK = '${Config.joinPaths(backupWorkingDir, dbName)}.bak'\""
        AResult cmdResult = sqlMachine.execute(sqlCmd, 300, true, 3, false)
        if(cmdResult.getExitCode() != 0) {
            throw new Exception("Unable to restore EPO Database - cmdline_query=${sqlCmd} failed, stdOut=${cmdResult.stdOut}")
        }
        sqlCmd = "sqlcmd -S localhost -U ${dbCreds.getUsername()} -P ${dbCreds.getPassword()} -Q \"BACKUP DATABASE ${dbName}_Events TO DISK = '${Config.joinPaths(backupWorkingDir,dbName)}_Events.bak'\""
        cmdResult = sqlMachine.execute(sqlCmd, 300, true, 3, false)
        if(cmdResult.getExitCode() != 0) {
            throw new Exception("Unable to restore EPO Events Database - cmdline_query=${sqlCmd} failed, stdOut=${cmdResult.stdOut}")
        }

        //copy PBJ to backup folder
        String pbj = Config.joinPaths(Config.getProjectRoot(), Config.getJobGuid() + ".json")
        sqlMachine.uploadFile(pbj, Config.joinPaths(backupWorkingDir, "pbj.json"))

        AASDKService.getAASDK().Log.Info("ExportServerSnapshot.backupDatabase: Zipping files...")
        String pathTo7ZipExe = Config.joinPaths(Config.getAutomationDirEx(), "7-Zip", "7z.exe")
        String backupZip = Config.joinPaths(fileBackupDir, "EPO.7z")
        String zipCmd = "${pathTo7ZipExe} a ${backupZip} ${Config.joinPaths(backupWorkingDir, "*")} -mx=3"
        cmdResult = sqlMachine.execute(zipCmd, 300, true, 3, false)
        if(cmdResult.getExitCode() != 0) {
            throw new Exception("Unable to execute cmd: cmdline_query=${zipCmd} failed, stdOut=${cmdResult.stdOut}")
        }

        sqlMachine.execute("rmdir /q /s ${backupWorkingDir}", 60, true, 3, false) //delete the working directoy

        return backupZip
    }

    private void backUpHXServer(Machine hxServerMachine) {
        SnapshotProgress progress = new SnapshotProgress(hxServerMachine.getName(), "Running", hxServerMachine.getIPAddress(false))
        try {
            //run disaster recovery task
            updateServerSnapshotProgress(progress)
            String backupPath=HXServerBase.runBackupTask(AASDKService.getAASDK(), hxServerMachine)

            progress.status = "done"
            progress.storagePath = backupPath
            progress.endTime = new Date()
        } catch (Exception e) {
            AASDKService.getAASDK().Log.Error("ExportServerSnapshot.backUpHXServer: " + e.message)
            progress.status = "Error: ${e.message}"
            progress.endTime = new Date()
        }
        updateServerSnapshotProgress(progress)
    }
}