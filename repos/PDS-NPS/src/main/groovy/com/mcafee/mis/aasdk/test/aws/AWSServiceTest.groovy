package com.mcafee.mis.aasdk.test.aws

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.service.aws.AWSService
import com.mcafee.mis.aasdk.service.aws.AWSServiceConfig

import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertTrue

class AWSServiceTest {

    AppLayer appLayer = null
    Core core = null

    AWSServiceTest(){
        this.core = new Core(true, Constants.LOG_FILENAMES.DESTROY, Config.joinPaths("configs", "mocks", "unitmock5.json") )
        this.appLayer = new AppLayer(this.core)
    }

    @Disabled
    void testGetEC2InstancesForPod(){
        AWSServiceConfig config = new AWSServiceConfig("<>","<>","us-west-2","us-lvs-essmwg1.${this.core.Config.getCorpzoneDomain()}",9090)
        AWSService service = new AWSService(this.core, config)
        assertTrue(service.getEC2InstancesForPod("aa3wt", "running", false).isEmpty())
        assertTrue(service.getEC2InstancesForPod("aa3wt", "running", true).size() == 14)
        assertTrue(service.getEC2InstancesForPod("aa3wt", "stopped", false).size() == 14)
        assertTrue(service.getEC2InstancesForPod("aa08g", "terminated", true).size() == 2)
        assertTrue(service.getEC2InstancesForPod("aa08g", "running", true).size() == 14)
        assertTrue(service.getEC2InstancesForPod("aa08g", "stopped", false).size() == 16)
    }

    @Disabled
    void testDisableCloudWatchDetailedMonitoring(){
        AWSServiceConfig config = new AWSServiceConfig("<>","<>","us-west-2","us-lvs-essmwg1.${this.core.Config.getCorpzoneDomain()}",9090)
        AWSService service = new AWSService(this.core, config)
        service.disableCloudWatchDetailedMonitoring("aa4b2")
    }

    @Disabled
    void testEnableCloudWatchDetailedMonitoring(){
        AWSServiceConfig config = new AWSServiceConfig("<>","<>","us-lvs-essmwg1.${this.core.Config.getCorpzoneDomain()}",9090)
        AWSService service = new AWSService(this.core, config)
        service.enableCloudWatchDetailedMonitoring("aa4b2")
    }
}
