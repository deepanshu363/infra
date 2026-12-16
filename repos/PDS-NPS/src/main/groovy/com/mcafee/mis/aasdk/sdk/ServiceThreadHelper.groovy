package com.mcafee.mis.aasdk.sdk

import com.mcafee.mis.aasdk.common.Core

import java.util.concurrent.ConcurrentLinkedQueue

class ServiceThreadHelper {
    private static Core m_aasdk
    static ArrayList<String> blockingThreadNames = ["PodStart", "PodStop", "PowerOn", "PowerOff", "CreateSnapshot", "DeleteSnapshot", "RevertSnapshot"]

    static final Object threadLock = new Object()
    private static ConcurrentLinkedQueue<Thread> simpleThreads = new ConcurrentLinkedQueue<Thread>()

    ServiceThreadHelper(Core aasdk) {
        m_aasdk = aasdk
    }

    static ArrayList<String> getRunningThreadNames() {
        ArrayList<String> toRet = new ArrayList<String>()
        synchronized(threadLock) {
            Iterator<Thread> iter = simpleThreads.iterator();
            while(iter.hasNext()) {
                Thread oneThread = iter.next()
                if(isAlive(oneThread)) {
                    toRet.add(oneThread.name)
                }
            }
        }
        return toRet
    }

    static String anyBlockingOperations() {
        String toRet = null
        synchronized(threadLock) {
            blockingThreadNames.each { tName ->
                Iterator<Thread> iter = simpleThreads.iterator();
                while(iter.hasNext()) {
                    Thread oneThread = iter.next()
                    if(oneThread.name == tName) {
                        if(isAlive(oneThread)) {
                            toRet = oneThread.name
                        }
                    }
                }
            }
        }
        return toRet
    }

    private static boolean isAlive(Thread oneThread) {
        boolean toRet = false
        synchronized(threadLock) {
            toRet = oneThread?.isAlive()
            if(!toRet) {
                oneThread.join()
                simpleThreads.remove(oneThread)
            }
        }
        return toRet
    }

    static boolean addThread(Thread theThread) {
        boolean toRet = false
        // A NULL thread will bail out with 'false' here.  That'll trickle back to ePortal eventually
        if(null != theThread) {
            synchronized(threadLock) {
                simpleThreads.add(theThread)
                toRet = true
                m_aasdk.Log.Info("Added thread ${theThread.name} to simpleThreads: ${toRet}")
            }
        }
        return toRet
    }

    static boolean terminateThread(String threadName) {
        boolean toRet = false
        synchronized(threadLock) {
            simpleThreads.each { oneThread ->
                if(oneThread.name == threadName) {
                    oneThread.interrupt()
                    toRet = true
                }
            }
        }
        return toRet
    }
}
