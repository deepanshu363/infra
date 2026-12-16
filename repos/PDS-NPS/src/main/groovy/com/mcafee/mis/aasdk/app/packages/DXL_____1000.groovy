package com.mcafee.mis.aasdk.app.packages

import com.mcafee.mis.aasdk.app.AppLayer
import com.mcafee.mis.aasdk.app.AppLayerItem
import com.mcafee.mis.aasdk.common.AResult
import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.Machine


class DXL_____1000 extends Package {

    DXL_____1000(Core aasdk, AppLayer appLayer, AppLayerItem ali, ArrayList<Machine> machines, boolean bps) {
        super(aasdk, appLayer, ali, machines, bps)
    }

    boolean doDeploy(ArrayList<Machine> machinesToDeploy, String taskName, int timeout = 3660000, Map<String, String> deployPackageActions = null) {
        m_aasdk.Log.Debug("${this.appLayerItem.artifactId} doDeploy()")
        if (m_aasdk.Config.isOnPrem()) {
            if(!installStdcLibrary(machinesToDeploy)){
                m_aasdk.Log.Error("Failed to install the libstdc++ library to all machines")
                return false
            }
            return super.deployToEndpointsOnPrem(appLayerItem, machinesToDeploy, taskName, timeout, deployPackageActions)
        } else if(Config.isMvisionEPO_AWS()){
            return appLayer.deployToEndpoints(appLayerItem, machinesToDeploy, taskName)
        }
        return false
    }

    protected boolean installStdcLibrary(ArrayList<Machine> machines = null) {
        m_aasdk.Log.Debug("installStdcLibrary()")
        boolean result = true

        machines.each {oneMachine ->
            if(oneMachine.getOSType() != Constants.OSTYPE.LINUX) {
                return
            }
            m_aasdk.Log.Trace("Installing libstdc++ Linux machine: ${oneMachine.getName()}")

            String installCommand = null
            switch(oneMachine.getOSVersion()) {
                case Constants.OSVERSION.CENTOS6X:
                case Constants.OSVERSION.CENTOS7X:
                case Constants.OSVERSION.CENTOS8X:
                case Constants.OSVERSION.REDHAT6X:
                case Constants.OSVERSION.REDHAT7X:
                case Constants.OSVERSION.REDHAT8X:
                case Constants.OSVERSION.REDHAT9X:
                case Constants.OSVERSION.ROCKY8X:
                case Constants.OSVERSION.ROCKY9X:
                case Constants.OSVERSION.ALMA8X:
                case Constants.OSVERSION.ALMA9X:
                case Constants.OSVERSION.ORL6X:
                case Constants.OSVERSION.REDHAT10X:
                case Constants.OSVERSION.ALMA10X:
                case Constants.OSVERSION.ROCKY10X:
            installCommand = "yum install gcc python-devel unzip libstdc++ libstdc++.i686 -y"
                    break;
                case Constants.OSVERSION.UBUNTU1404:
                case Constants.OSVERSION.UBUNTU1604:
                case Constants.OSVERSION.UBUNTU1704:
                case Constants.OSVERSION.UBUNTU1610:
                case Constants.OSVERSION.UBUNTU1804DSK:
                case Constants.OSVERSION.UBUNTU1910DSK:
                case Constants.OSVERSION.UBUNTU2004DSK:
                case Constants.OSVERSION.UBUNTU2010DSK:
                case Constants.OSVERSION.UBUNTU2104:
                case Constants.OSVERSION.UBUNTU2110:
                case Constants.OSVERSION.MINT18X:
                case Constants.OSVERSION.MINT20X:
                case Constants.OSVERSION.DEBIAN9X:
                case Constants.OSVERSION.DEBIAN10X:
                case Constants.OSVERSION.UBUNTU2204DSK:
                case Constants.OSVERSION.DEBIAN11X:
                case Constants.OSVERSION.KALIX:
                case Constants.OSVERSION.FBSD13X:
                case Constants.OSVERSION.MINT21X:
                case Constants.OSVERSION.DEBIAN12X:
                case Constants.OSVERSION.UBUNTU2304DSK:
                case Constants.OSVERSION.UBUNTU2310DSK:
                case Constants.OSVERSION.UBUNTU2304:
                case Constants.OSVERSION.UBUNTU2310:
                case Constants.OSVERSION.UBUNTU2404DSK:
                case Constants.OSVERSION.UBUNTU2504DSK:
                case Constants.OSVERSION.UBUNTU2510DSK:
                case Constants.OSVERSION.DEBIAN13X:
                case Constants.OSVERSION.UBUNTU2604:
                case Constants.OSVERSION.FBSD10X:
                case Constants.OSVERSION.FBSD11X:
                case Constants.OSVERSION.FBSD12X:
                case Constants.OSVERSION.FBSD14X:
                    
                    installCommand = "apt-get install lib32stdc++6"
                    break;
                case Constants.OSVERSION.SUSE11SP4:
                case Constants.OSVERSION.SUSE12SP3:
                case Constants.OSVERSION.SUSE12SPX:
                case Constants.OSVERSION.SUSE15SPX:
                case Constants.OSVERSION.SUSE16SPX:
                case Constants.OSVERSION.OPSUSE15X:
                case Constants.OSVERSION.OPSUSE16X:
                    installCommand = "zypper install libstdc++6"
                    break;
                default:
                    m_aasdk.Log.Info("No libstdc++ installation performed for ${oneMachine.getName()}")
                    return
                    break;
            }

            if(installCommand != null) {
                AResult installResult = oneMachine.execute(installCommand, 100)
                if(Constants.RESULT_TYPE.SUCCESS != installResult.ResultType) {
                    m_aasdk.Log.Error("Failed to execute: ${installCommand} on machine ${oneMachine}")
                    result = false
                }
            }
        }

        if(result) {
            m_aasdk.Log.Info("Deployed libstdc++ to all requested systems")
        }
        return result
    }

}