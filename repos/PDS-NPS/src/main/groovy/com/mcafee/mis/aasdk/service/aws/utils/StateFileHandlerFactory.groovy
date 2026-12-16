package com.mcafee.mis.aasdk.service.aws.utils

import com.mcafee.mis.aasdk.common.Core

import java.util.concurrent.locks.Lock
import java.util.concurrent.locks.ReentrantLock

class StateFileHandlerFactory {
    private static Map<String, StateFileHandler> fileHandlerMap = new HashMap<>()
    static Lock masterLock = new ReentrantLock()

    static StateFileHandler getInstance(String fileName, Core m_aasdk){

        if(!fileHandlerMap.containsKey(fileName)){
            try {
                masterLock.lock()
                // 4 eye check
                if(!fileHandlerMap.containsKey(fileName)) {
                    fileHandlerMap.put(fileName, new StateFileHandler(fileName, m_aasdk))
                }

            }finally{
                masterLock.unlock()
            }
        }
        return fileHandlerMap.get(fileName)
    }
}