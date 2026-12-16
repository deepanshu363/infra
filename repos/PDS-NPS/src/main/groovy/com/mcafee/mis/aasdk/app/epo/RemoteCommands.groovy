package com.mcafee.mis.aasdk.app.epo

import com.mcafee.mis.aasdk.common.AResult

/**
 * Created by jnorman on 8/15/2016.
 */

interface RemoteCommands {
    public AResult Run(Map args)
    public AResult InstallTEF(String tefPath)
}