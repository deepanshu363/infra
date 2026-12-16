package com.mcafee.mis.aasdk.test.aws

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.applications.MVisionEPOSetupExe
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core

import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertTrue

class AWSCostControlServiceTest {

    AppLayer appLayer = null
    Core core = null

    AWSCostControlServiceTest(){
        this.core = new Core(true, Constants.LOG_FILENAMES.DESTROY, Config.joinPaths("configs", "mocks", "unitmock5.json") )
        this.appLayer = new AppLayer(this.core)
    }

    @Disabled
    void testDisableAppDReporting(){
        MVisionEPOSetupExe exe  = new MVisionEPOSetupExe(core, appLayer, null, null,false)
        core.Config.userParams.put("aws_enable_appd_reporting","False")
        assertTrue(exe.handlePreDeployAWSCostControlActions())
    }

    @Disabled
    void testPreDeployActions(){
        MVisionEPOSetupExe exe  = new MVisionEPOSetupExe(core, appLayer, null, null,false)
        core.Config.userParams.put("aws_enable_appd_reporting","False")
        assertTrue(exe.handlePreDeployActions())
    }
}
