package com.mcafee.mis.aasdk.os.remoting

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.ConnectionException
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.sftp.SFTPClient
import net.schmizz.sshj.sftp.SFTPFileTransfer
import net.schmizz.sshj.transport.verification.PromiscuousVerifier
import net.schmizz.sshj.xfer.scp.SCPFileTransfer
import net.schmizz.sshj.sftp.RemoteResourceInfo
import org.bouncycastle.jce.provider.BouncyCastleProvider

import java.security.Security
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * SSH implementation of Files interface
 */
class SshJ implements Files {
    SSHClient m_ssh
    private String m_ip
    private Integer m_port
    private String m_username
    private String m_password
    private Core m_aasdk = null
    private int m_connectTimeout = 60000
    private SshJProlog m_prologHandler = null

    SshJ(String ip, String username, String password, Core aasdk, Integer port = 22, int connectTimeout = 60000) {

        m_aasdk = aasdk
        // connect to ssh on the target Machine
        m_ip = ip
        m_port = port
        m_username = username
        m_password = password
        if (!Security.getProvider(BouncyCastleProvider.PROVIDER_NAME)) {
            m_aasdk.Log.Info("Adding new BouncyCastleProvider()")
            Security.addProvider(new BouncyCastleProvider())
        }
        if(connectTimeout >= 0) {
            m_connectTimeout = connectTimeout
        }
    }

    public void finalize() throws Throwable {
        try {
            destroyClient()
        } catch (Exception e) {
            m_aasdk.Log.Trace("SshJ.finalize() caught Exception", e)
        } finally {
            super.finalize()
        }
    }

    public void destroyClient() {
        try {
            if(m_ssh != null) {
                m_ssh.close()
            }
            m_ssh = null
        } catch (Exception e) {
            m_aasdk.Log.Trace("SshJ.destroyClient() caught Exception", e)
        }
    }

    boolean tryConnect(int retries = 1) {
        boolean toRet = false
        Session session = null
        try {
            session = getSshClient(retries).startSession()
            toRet = true
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Exception in SshJ.tryConnect()", ex)
        } finally {
            if(null != session) {
                session.close()
            }
            this.finalize()
        }
        return toRet
    }

    Session startSession() {
        return m_ssh.startSession()
    }

    SSHClient getSshClient(int retries = 20) {
        int attempts = 0
        while(attempts < retries) {
            try {
                if(m_ssh == null) {
                    m_ssh = new SSHClient()
                    m_ssh.addHostKeyVerifier(new PromiscuousVerifier()) // ignore known hosts
                    m_ssh.setConnectTimeout(m_connectTimeout)
                }
                if(!m_ssh.isConnected()) {
                    m_ssh.connect(m_ip, m_port)
                }
                if(!m_ssh.isAuthenticated()) {
                    m_ssh.authPassword(m_username, m_password)
                }

                break
            } catch(Exception ex) {
                m_aasdk.Log.Warn("Unable to connect to: ${m_ip} (attempt ${attempts+1} " +
                        "of ${retries} in getSshClient)")
                if(attempts%5==0) {
                    m_aasdk.Log.Warn("Exception in getSshClient()", ex)
                }
                if(null != m_ssh) {
                    m_ssh.close()
                }
                m_ssh = null
                sleep(10000)
                attempts++
            }
        }
        return m_ssh
    }

    void setConnectTimeout(int timeoutMs) {
        if(timeoutMs >= 0) {
            m_connectTimeout = timeoutMs
            if(null != m_ssh) {
                m_ssh.setConnectTimeout(m_connectTimeout)
            }
        }
    }

    int getConnectTimeout() {
        return m_connectTimeout
    }

    public SshJProlog getPrologHandler() {
        return m_prologHandler
    }

    public void setPrologHandler(SshJProlog prologHandler) {
        m_prologHandler = prologHandler
    }

    public AResult execute(String command, boolean sudo = false, long timeout = 30, boolean includeerror=false) {
        AResult toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "SshJ.execute() has not set toReturn.", "SshJ.execute() has not set toReturn.")
        Session session = null
        try {
            session = getSshClient().startSession()
        } catch (Exception ex) {
            m_aasdk.Log.Warn("Exception when starting SshJ session: ${ex}")
            toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "SSHJ session start resulted in error.", "SSHJ session start resulted in an error.")
        }
        
        if(null != session) {
            Session.Command cmd = null
            try {
                if (m_prologHandler == null){
                    if(sudo) {
                        m_aasdk.Log.Info("running: echo ${m_password} | sudo -S ${command}")
                        cmd = session.exec("echo ${m_password} | sudo -S ${command}")
                    } else {
                        cmd = session.exec(command)
                    }

                    //String commandStdOut = IOUtils.readFully(cmd.getInputStream()).toString()
                    cmd.join(timeout, TimeUnit.SECONDS)

                    String commandStdOut = readCommandOutput(cmd)
                    if(cmd.getExitStatus() == 0) {
                        toReturn = new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully ran command ${command}", commandStdOut)
                    } else {
                        if(includeerror)
                            commandStdOut += readCommandError(cmd)
                        toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "Command resulted in error ${cmd.getExitErrorMessage()}", commandStdOut)
                    }

                } else {
                    m_aasdk.Log.Info("running with prolog: ${command}")
                    session.allocateDefaultPTY()
                    session.startShell()
                    //TODO:  BD:  How do we set the timeout for our interactions with the shell?

                    OutputStream outstream = session.getOutputStream()
                    BufferedWriter stdout = new BufferedWriter(new OutputStreamWriter(outstream))
                    InputStream instream = session.getInputStream()
                    BufferedReader stdin = new BufferedReader(new InputStreamReader(instream))

                    AResult prologResult = m_prologHandler.prologHandler(m_aasdk, stdout, stdin)
                    if (prologResult != null) {
                        toReturn = prologResult
                        if(prologResult.getSuccess()) {
                            stdout.write("${command}\r\n")
                            stdout.flush()

                            String line = stdin.readLine()
                            String output = ""
                            String shortCmd = command.length() > 10 ? command.substring(0,10) : command
                            while(line != null && !line.contains(" ${shortCmd}")) {  //the space in front is important!  It means we're not just seeing the echo of the command
                                m_aasdk.Log.Debug(line)
                                //output += line + "\r\n"
                                line = stdin.readLine()
                            }
                            if(line != null) {
                                m_aasdk.Log.Trace("Command Echo: ${line}")
                                //output += line + "\r\n"
                                line = stdin.readLine()
                                while(line != null && !line.contains("# ") && !line.contains("> ")) {
                                    output += line + "\r\n"
                                    m_aasdk.Log.Trace("Command Output: ${line}")
                                    line = stdin.readLine()
                                }
                                if(line != null) {  //Exit out of all levels (en,co t,_shell)
                                    m_aasdk.Log.Debug(line)
                                    stdout.write("exit\r\n")
                                    stdout.flush()
                                    line = stdin.readLine()
                                    while(line != null && !line.contains("logout") && !line.contains("login:")) {
                                        m_aasdk.Log.Debug("Logout: ${line}")
                                        line = stdin.readLine()
                                        if(line != null && !line.contains("logout") && !line.contains("login:") &&
                                                line.contains(" # ") && !line.contains(" exit")) {
                                            m_aasdk.Log.Debug("Exit: ${line}")
                                            stdout.write("exit\r\n")
                                            line = stdin.readLine()
                                            break  //out of co t mode, guaranteed.  Time to split.
                                        }
                                    }
                                }
                            }

                            output = output.trim()  //remove cr/lf from output
                            if (line!=null) {
                                toReturn = new AResult(Constants.RESULT_TYPE.SUCCESS, "Successfully ran command ${command}", output)
                                m_aasdk.Log.Info("execute response with prolog: ${output}")
                            } else {
                                toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "Command resulted in error, command: ${command}", output)
                                m_aasdk.Log.Info("execute response error with prolog: ${output}")
                            }
                        }
                    }
                    stdin.close()
                }

            } catch(ConnectionException e) {
                m_aasdk.Log.Info("SshJ execute Connetion Exception", e)
                toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "Command resulted in an ConnectionException: ${e.getMessage()}", e.toString())
            } catch(TimeoutException e) {
                m_aasdk.Log.Info("SshJ execute Timeout Exception", e)
                toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "Command resulted in an TimeoutException: ${e.getMessage()}", e.toString())
            } catch(Exception e) {
                m_aasdk.Log.Info("SshJ execute Exception", e)
                toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "Command resulted in an Exception: ${e.getMessage()}", e.toString())
            } finally {
                try {
                if(null != cmd) {
                    cmd.close()
                }
                    if(null != session) {
                        session.close()
                    }
                    destroyClient()
                } catch (Exception ex) {
                    m_aasdk.Log.Info("SshJ.execute.finally() threw Exception", ex)
                    if(null != toReturn && Constants.RESULT_TYPE.SUCCESS != toReturn.resultType) {
                        toReturn = new AResult(Constants.RESULT_TYPE.ERROR, "Command resulted in an Exception from finally block: ${ex.getMessage()}", ex.toString())
                    }
                }
            }
        } else {
            m_aasdk.Log.Info("SshJ.execute() startSession failed")
        }
        finalize()

        return toReturn
    }

    private static String readCommandOutput(Session.Command cmd) throws IOException {
        byte[] tmp = new byte[1024]
        String cmdOutput = ""
        InputStream is = cmd.getInputStream()
        while (true) {
            while (is.available() > 0) {
                int i = is.read(tmp, 0, 1024)
                if (i < 0) {
                    break
                }
                System.out.print(new String(tmp, 0, i))
                cmdOutput = new String(tmp, 0, i)
            }
            if (!cmd.isOpen()) {
                if (is.available() > 0) {
                    continue
                }
                //printExitCode(cmd.getExitStatus());
                break
            }
            try {
                Thread.sleep(1000)
            } catch (Exception ee) {
            }
        }
        return cmdOutput
    }

    private static String readCommandError(Session.Command cmd) throws IOException {
        byte[] tmp = new byte[1024]
        String cmdOutput = ""
        InputStream is = cmd.getErrorStream()
        while (true) {
            while (is.available() > 0) {
                int i = is.read(tmp, 0, 1024)
                if (i < 0) {
                    break
                }
                System.out.print(new String(tmp, 0, i))
                cmdOutput = new String(tmp, 0, i)
            }
            if (!cmd.isOpen()) {
                if (is.available() > 0) {
                    continue
                }
                //printExitCode(cmd.getExitStatus());
                break
            }
            try {
                Thread.sleep(1000)
            } catch (Exception ee) {
            }
        }
        return cmdOutput
    }

    public boolean downloadFile(String sourceDir, String destinationDir, String fileName, int retries=6) {
        return downloadFile(sourceDir, destinationDir, fileName, fileName, retries)
    }

    public boolean downloadFile(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries=6) {
        if (m_forceSFTP) {
            return downloadFileSFTP(sourceDir, destinationDir, sourceFileName, destinationFileName, retries)
        }

        return downloadFileSCP(sourceDir, destinationDir, sourceFileName, destinationFileName, retries)
    }

    public boolean downloadFileSCP(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries=6) {
        boolean toReturn = false
        int attempts = 0
        new File(destinationDir).mkdirs()

        // TODO: Implement this. Go between destinationFileName and retries
        //File finalDestinationFile = new File(destinationDir + "/" + destinationFileName)
        //if(finalDestinationFile.exists() && !overwriteExisting) {
        //    m_aasdk.Log.Debug("Skipping download because '${finalDestinationFile}' already exists")
        //    return true
        //}

        while (attempts < retries) {
            SCPFileTransfer theTransfer = null
            try {
                theTransfer = getSshClient().newSCPFileTransfer()
                theTransfer.download("${sourceDir}/${sourceFileName}", "${destinationDir}/${destinationFileName}")
                toReturn = true
                break
            } catch (Exception ex) {
                m_aasdk.Log.Error("SshJ.downloadFileSCP()", ex)
                sleep(10000)
                attempts++
            } finally {
                if(null != theTransfer) {
                    theTransfer.finalize()
                }
                finalize()
            }
        }

        return toReturn
    }

    public boolean downloadFileSFTP(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries=6) {
        boolean toReturn = false
        int attempts = 0
        new File(destinationDir).mkdirs()

        // TODO: Implement this. Go between destinationFileName and retries
        //File finalDestinationFile = new File(destinationDir + "/" + destinationFileName)
        //if(finalDestinationFile.exists() && !overwriteExisting) {
        //    m_aasdk.Log.Debug("Skipping download because '${finalDestinationFile}' already exists")
        //    return true
        //}

        while (attempts < retries) {
            SFTPFileTransfer theTransfer = null
            try {
                SFTPClient sftpc = getSshClient().newSFTPClient()
                theTransfer = sftpc.getFileTransfer()
                theTransfer.download("${sourceDir}/${sourceFileName}", "${destinationDir}/${destinationFileName}")
                toReturn = true
                break
            } catch (Exception ex) {
                m_aasdk.Log.Error("SshJ.downloadFileSFTP()", ex)
                sleep(10000)
                attempts++
            } finally {
                if(null != theTransfer) {
                    theTransfer.finalize()
                }
                finalize()
            }
        }

        return toReturn
    }


    public boolean uploadFile(String sourceDir, String destinationDir, String fileName, int retries=6) {
        return uploadFile(sourceDir, destinationDir, fileName, fileName, retries)
    }

    private boolean m_forceSFTP = false
    public void setSFTPDefault(boolean forceSFTP=false) {
        m_forceSFTP = forceSFTP
    }

    public boolean uploadFile(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries=3) {
        if (m_forceSFTP) {
            return uploadFileSFTP(sourceDir, destinationDir, sourceFileName, destinationFileName, retries)
        }
        return uploadFileSCP(sourceDir, destinationDir, sourceFileName, destinationFileName, retries)
    }

    public boolean uploadFileSCP(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries=3) {
        boolean toReturn = false
        int attempts = 0
        // Create the destination directory up front... just in case.
        AResult mkdirRes = this.execute("mkdir -p \"${destinationDir}\"", false)
        if(Constants.RESULT_TYPE.SUCCESS != mkdirRes.ResultType) {
            m_aasdk.Log.Trace("mkdir: ${mkdirRes.result}")
        }

        while(attempts < retries) {
            SCPFileTransfer theTransfer = null
            try {
                theTransfer = getSshClient().newSCPFileTransfer()
                theTransfer.upload("${sourceDir}/${sourceFileName}", "${destinationDir}/${destinationFileName}")
                toReturn = true
                break
            } catch(Exception ex) {
                m_aasdk.Log.Error("SshJ.uploadFileSCP()", ex)
                sleep(10000)
                attempts++
            } finally {
                if(null != theTransfer) {
                    theTransfer.finalize()
                }
                finalize()
            }
        }
        return toReturn
    }

    public boolean uploadFileSFTP(String sourceDir, String destinationDir, String sourceFileName, String destinationFileName, int retries=3) {
        boolean toReturn = false
        int attempts = 0
        // Create the destination directory up front... just in case.
        AResult mkdirRes = this.execute("mkdir -p \"${destinationDir}\"", false)
        if(Constants.RESULT_TYPE.SUCCESS != mkdirRes.ResultType) {
            m_aasdk.Log.Trace("mkdir: ${mkdirRes.result}")
        }

        while(attempts < retries) {
            SFTPFileTransfer theTransfer
            try {
                SFTPClient sftpc = getSshClient().newSFTPClient()
                theTransfer = sftpc.getFileTransfer()
                theTransfer.upload("${sourceDir}/${sourceFileName}", "${destinationDir}/${destinationFileName}")
                toReturn = true
                break
            } catch(Exception ex) {
                m_aasdk.Log.Error("SFTP.uploadFileSFTP()", ex)
                sleep(10000)
                attempts++
            } finally {
                if(null != theTransfer) {
                    theTransfer.finalize()
                }
                finalize()
            }
        }
        return toReturn
    }

    public boolean downloadDirectory(String sourceDir, String destinationDir) {
        boolean theResult = true
        String sanitizedSourceURL = sourceDir.replaceAll("\\\\", "/")
        String sanitizedDestinationDir = destinationDir.replaceAll("\\\\", "/")

        SFTPClient sftp
        ArrayList<String> theList = new ArrayList< String >()
        try {
            sftp = getSshClient().newSFTPClient()
            List< RemoteResourceInfo > files = sftp.ls( sanitizedSourceURL )
            for( RemoteResourceInfo file: files )
            {
                theList.add( file.getPath() )
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error("SshJ.downloadDirectory()", ex)
        } finally {
            if(null != sftp) {
                sftp.finalize()
            }
            finalize()
        }

        theList.each {fileName->
            File file = new File(fileName)
            if(file.isDirectory()) {
                String finalDestinationDir = sanitizedDestinationDir + "/" + file.name
                theResult &= downloadDirectory(file.toString().replaceAll("\\\\", "/"), finalDestinationDir)
            } else {
                theResult &= downloadFile(file.getParent().toString().replaceAll("\\\\", "/"), sanitizedDestinationDir, file.name)
            }
        }

        return theResult
    }

    public boolean uploadDirectory(String sourceDir, String destinationDir) {
        boolean theResult = true
        String sanitizedSourcePath = sourceDir.replaceAll("\\\\", "/")
        String sanitizedDestinationURL = destinationDir.replaceAll("\\\\", "/")

        ArrayList<File> theList = new File(sanitizedSourcePath).listFiles()
        AResult result = this.execute("mkdir -p ${sanitizedDestinationURL}", false)
        if (result.ResultType != Constants.RESULT_TYPE.SUCCESS) {
            m_aasdk.Log.Error("creating directories ${sanitizedDestinationURL} failed ")
            theResult = false
        }
        theList.forEach {
            if (it.isDirectory()) {
                String finalDestinationDir = sanitizedDestinationURL + "/" + it.name
                theResult &= uploadDirectory(it.toString(), finalDestinationDir)
            } else {
                theResult &= uploadFile(it.getParent(), sanitizedDestinationURL, it.name)
            }
        }
        return theResult
    }

    public ArrayList<String> listItemsInDirectory(String sourceDir) {
        String sanitizedSourceURL = sourceDir.replaceAll("\\\\", "/")

        SFTPClient sftp
        ArrayList<String> theList = new ArrayList< String >()
        try {
            sftp = getSshClient().newSFTPClient()
            List< RemoteResourceInfo > files = sftp.ls( sanitizedSourceURL )
            for( RemoteResourceInfo file: files )
            {
                theList.add(file.getPath())
            }
        } catch(Exception ex) {
            m_aasdk.Log.Error("SshJ.listItemsInDirectory()", ex)
        } finally {
            if(null != sftp) {
                sftp.finalize()
            }
            finalize()
        }
        return theList
    }

}
