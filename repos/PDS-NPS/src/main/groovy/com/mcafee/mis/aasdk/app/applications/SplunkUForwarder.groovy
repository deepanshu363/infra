package com.mcafee.mis.aasdk.app.applications

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine
import groovy.json.JsonSlurper

/**
 * Created by gdeshpa1 on 8/28/2017.
 */
class SplunkUForwarder extends Application {

    private static final INPUTS_PATH_64 = "C:\\Program Files\\SplunkUniversalForwarder\\etc\\system\\local"
    private static final INPUTS_PATH_32 = "C:\\Program Files (x86)\\SplunkUniversalForwarder\\etc\\system\\local"
    private static final INPUTS_CONFIG = "inputs.conf"

    SplunkUForwarder(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    public boolean doConfigure(){
        // Keeping to try/catch to make sure the Config will not break aasdk code flow
        try {
            // Obtain CDA solutionID from JMS
            String jqm_getJobStatus_url = "http://" + m_aasdk.getConfig().getJmsHost() + ":9090/api/v1/JobQueue/findByJobID?jobID=" + m_aasdk.getConfig().getJobGuid()
            m_aasdk.Log.Trace("JQM Req URL : ${jqm_getJobStatus_url}")
            URL jobStatusURL = new URL(jqm_getJobStatus_url)
            def res = new JsonSlurper().parseText(jobStatusURL.text)
            // Assuming the response is always Success, safe bet
            String cdaSolutionId = res.solutionId

            String area = m_aasdk.getConfig().getJmsHost();
            if(m_aasdk.getConfig().getJmsHost().toLowerCase().contains("prod"))
                area = "Prod";

            // Build meta data
            String metaData = "_meta = jobGUID::" + m_aasdk.getConfig().getJobGuid() + " configId::" + cdaSolutionId+ " area::" + area
            m_aasdk.Log.Trace("Splunk Fwrd metadata : ${metaData}")

            // Update config for all machines
            machineList.each { machine ->
                m_aasdk.Log.Info("SplunkForwarder Configuration for machine : ${machine.getName()}")
                // Currently supporting only WIN (until we have requirement for installation on other OS types)
                if(machine.getOSType() != Constants.OSTYPE.WINDOWS)
                    return

                String actual_file_path = INPUTS_PATH_64
                if(machine.getOSBitness() == Constants.BITNESS.X32)
                    actual_file_path = INPUTS_PATH_32

                // Update the input.conf to add _meta
                // Example : C:\>cd C:/>Here & echo _meta = jobGUID::03530ed9-26a6-4502-b5a7-a94976c1468a configId::340 >> inputs.conf
                m_aasdk.Log.Trace("Executing command : cd ${actual_file_path} & echo ${metaData} >> ${INPUTS_CONFIG}")
                AResult result = machine.execute("cd ${actual_file_path} & echo ${metaData} >> ${INPUTS_CONFIG}" , 2, true);
                if(result.getResultType() == Constants.RESULT_TYPE.ERROR) {
                    m_aasdk.Log.Error("Error executing command PID: ${result.getPID()} message: ${result.getMessage()} ; ${result.getStdOut()}")
                    return
                }

                // TODO Not sure how long it needs to wait, but is around 4 sec to restart
                // Restart the service to start sending _meta data in the events
                m_aasdk.Log.Trace("Executing command : sc stop Splunkforwarder & sc start Splunkforwarder")
                result = machine.executeAsync("sc stop Splunkforwarder & sc start Splunkforwarder", 10, true)
                if(result.getResultType() == Constants.RESULT_TYPE.ERROR) {
                    m_aasdk.Log.Error("Error executing command PID: ${result.getPID()} message: ${result.getMessage()}")
                    return
                }
                m_aasdk.Log.Info("SplunkForwarder Configuration is complete for machine : ${machine.getName()}")
            }
        } catch(RuntimeException e) {
            m_aasdk.Log.Error("Failed to configure SplunkForwarder for machineList : ${machineList}. Error: ${e.getMessage()}")
            return false
        }

        return true
    }
}
