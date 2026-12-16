package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.os.provision.Provision

/**
 * Created by Saif Ali on 2/24/2022.
 */

class MachineCapabilities {
    String name = null
    Constants.ROLE_TYPE role = null
    Constants.PROVISION_TYPE provisioning = null
    MachineInfo machineInfo = null

    // Define all machine capabilities here
    Boolean powerOn = false
    Boolean powerOff = false
    Boolean createSnapshot = false
    Boolean revertSnapshot = false
    Boolean deleteSnapshot = false

    MachineCapabilities(MachineInfo machineInformation) {
        this.machineInfo = machineInformation
        this.name = machineInformation.getName()
        this.role = machineInformation.getRole()
        this.provisioning = machineInformation.getProvisioning()
        switch(this.provisioning) {
            case Constants.PROVISION_TYPE.NO_OP:
                this.powerOff = false
                this.powerOn = false
                this.createSnapshot = false
                this.revertSnapshot = false
                this.deleteSnapshot = false
                break

            case Constants.PROVISION_TYPE.VSPHERE:
                this.powerOff = true
                this.powerOn = true
                this.createSnapshot = true
                this.revertSnapshot = true
                this.deleteSnapshot = true
                break

            case Constants.PROVISION_TYPE.AWS:
                this.powerOff = true
                this.powerOn = true
                this.createSnapshot = true
                this.revertSnapshot = true
                this.deleteSnapshot = true
                break

            case Constants.PROVISION_TYPE.GCP:
                this.powerOff = false
                this.powerOn = false
                this.createSnapshot = false
                this.revertSnapshot = false
                this.deleteSnapshot = false
                break

            case Constants.PROVISION_TYPE.AZURE:
                this.powerOff = false
                this.powerOn = false
                this.createSnapshot = false
                this.revertSnapshot = false
                this.deleteSnapshot = false
                break

            case Constants.PROVISION_TYPE.WADK:
                this.powerOff = false
                this.powerOn = false
                this.createSnapshot = false
                this.revertSnapshot = false
                this.deleteSnapshot = false
                break

            case Constants.PROVISION_TYPE.PARALLELS:
                this.powerOff = true
                this.powerOn = true
                this.createSnapshot = false
                this.revertSnapshot = false
                this.deleteSnapshot = false
                break
        }

        // CONTROLLER machines cannot have any actions taken on them
        if(this.role == Constants.ROLE_TYPE.CONTROLLER) {
            this.powerOff = false
            this.powerOn = false
            this.createSnapshot = false
            this.revertSnapshot = false
            this.deleteSnapshot = false
        }
    }

    def getMachineCapabilities() {
        return [
                "powerOn": this.powerOn,
                "powerOff": this.powerOff,
                "createSnapshot": this.createSnapshot,
                "deleteSnapshot": this.deleteSnapshot,
                "revertSnapshot": this.revertSnapshot
        ]
    }

}
