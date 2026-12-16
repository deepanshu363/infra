package com.mcafee.mis.aasdk.test.aws

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.AASDKService
import com.mcafee.mis.aasdk.sdk.v1.Remoting.AWSResourceStateManager
import com.mcafee.mis.aasdk.service.aws.AWSStateService
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertTrue

class AWSStateServiceTest {

    AppLayer appLayer = null
    Core core = null

    AWSStateServiceTest(){
        this.core = new Core(true, Constants.LOG_FILENAMES.DESTROY, Config.joinPaths("configs", "mocks", "unitmock5.json") )
        this.appLayer = new AppLayer(this.core)
    }
    @Disabled
    void testWaitForProcessToFinish(){
        AResult result = new AResult()
        result.setPID(6120)
        result.setStartTime(1580170628)
        AWSStateService awsStateService = new AWSStateService(result, this.core, this.appLayer, false)
        assertTrue(awsStateService.waitForProcessToFinish())
    }
    @Disabled
    void testwaitForAWSResourcesToArriveAtAskState(){
        AWSStateService awsStateService = new AWSStateService(this.core, this.appLayer)
        assertTrue(awsStateService.waitForAWSResourcesToArriveAtAskState(true))
    }
    @Disabled
    void testRun(){
        AWSStateService awsStateService = new AWSStateService(this.core, this.appLayer)
        awsStateService.run()
    }
    @Disabled
    void testWaitForEPOCoreReadyStatus(){
        assertTrue(this.appLayer.appLayerHelper.waitForEPOCoreReadyStatus(10))
    }
    @Disabled
    void testRemote(){
        AASDKService.start(this.core)
    }
}
