package com.mcafee.mis.aasdk.os.remoting

import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core

class SshJProlog {
    protected Object m_context = null

    SshJProlog(Object context = null) {
        m_context=context
    }

    AResult prologHandler(Core core, BufferedWriter stdout, BufferedReader stdin) {
        return new AResult(Constants.RESULT_TYPE.SUCCESS, "No Prolog used", null)
    }
}
