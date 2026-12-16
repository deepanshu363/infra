package com.mcafee.mis.aasdk.service.aws.utils


import com.mcafee.mis.aasdk.common.Core

import java.util.concurrent.locks.Lock
import java.util.concurrent.locks.ReentrantReadWriteLock

/*
    Lets make it singleton
 */
class StateFileHandler {

    private Core m_aasdk
    private final monitorFile
    private ReentrantReadWriteLock lock

    StateFileHandler(String monitorFile, Core m_aasdk){
        this.monitorFile = monitorFile
        this.m_aasdk = m_aasdk
        lock = new ReentrantReadWriteLock()
    }

    boolean writeToFile(String data, boolean append = true){
        m_aasdk.Log.Debug("StateFileHandler -> appendToFile()")

        Lock writeLock = lock.writeLock()
        writeLock.lock()
        FileWriter fileWriter = null
        try{
            File file = new File(monitorFile)
            if(!file.exists())
                file.createNewFile()
            fileWriter = new FileWriter(file, append)
            fileWriter.write(data)
            fileWriter.flush()

        }catch(Exception e){ // IOException?
            m_aasdk.Log.Error("StateFileHandler -> appendToFile() | Failed to write data to file: ${monitorFile}", e)
            return false
        }
        finally{
            if(null != fileWriter)
                fileWriter.close()
            writeLock.unlock()
        }
        return true
    }

    // TODO This may not be required. But lets keep it here if ever get use-case to delete state files. Or I can take of if people don't like it
    /*boolean deleteFile(){
        m_aasdk.Log.Debug("StateFileHandler -> deleteFile()")

        Lock writeLock = lock.writeLock()
        writeLock.lock()
        FileWriter fileWriter = null
        try{
            File file = new File(monitorFile)
            if(!file.exists())
                return false
            file.delete()
        }catch(Exception e){ // IOException?
            m_aasdk.Log.Error("StateFileHandler -> deleteFile() | Failed to delete file: ${monitorFile}", e)
            return false
        }
        finally{
            if(null != fileWriter)
                fileWriter.close()
            writeLock.unlock()
        }
        return true
    }*/

    String readAsText(){
        m_aasdk.Log.Debug("StateFileHandler -> readAsText()")

        Lock readLock = lock.readLock()
        readLock.lock()
        BufferedReader fileReader = null
        try
        {
            File file = new File(monitorFile)
            if(!file.exists())
                return null // Throw??
            fileReader = new BufferedReader(new FileReader(file))
            StringBuilder bld = new StringBuilder()

            String line = null
            while((line = fileReader.readLine()) != null)
                bld.append(line)
            return bld.toString()

        }catch(Exception e){ // IOException?
             m_aasdk.Log.Error("StateFileHandler -> appendToFile() | Failed to write data to file: ${monitorFile}", e)
        }finally{
            if(null != fileReader)
                fileReader.close()
            readLock.unlock()
        }

        return null
    }
}