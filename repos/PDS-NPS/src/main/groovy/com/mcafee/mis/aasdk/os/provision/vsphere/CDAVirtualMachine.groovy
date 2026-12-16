package com.mcafee.mis.aasdk.os.provision.vsphere

import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.vmware.vim25.CustomFieldDef
import com.vmware.vim25.CustomFieldStringValue
import com.vmware.vim25.CustomFieldValue
import com.vmware.vim25.ManagedObjectReference
import com.vmware.vim25.mo.ServerConnection
import com.vmware.vim25.mo.VirtualMachine

class CDAVirtualMachine extends VirtualMachine {
    private String m_name = null
    private int hits = 0

    CDAVirtualMachine(ServerConnection sc, ManagedObjectReference mor) {
        super(sc, mor)
    }

    @Override
    String getName() {
        int attempts = 0
        while(null == m_name && attempts <= 3) {
            try {
                m_name = super.getName()
            } catch (Exception ex) {
                Core.Log.Trace("Exception calling CDAVirtualMachine.getName(). Sleeping 15 seconds and trying again for the ${attempts} time")
                Core.Log.Trace("CDAVirtualMachine Exception: ${ex}")

                Thread.sleep(Constants.secondsToMilliseonds(15))
                attempts += 1
            }
            hits = 0
        }
        hits += 1
        //Core.Log.Trace("Hit getName(): ${m_name} = ${hits}")
        return m_name
    }

    String getCustomAttribute(String key) {
        String toRet = null
        try {
            CustomFieldDef[] defs = this.getAvailableField()
            CustomFieldValue[] values = this.getCustomValue()
            for (int i = 0; defs != null && i < defs.length; i++) {
                String curKey = defs[i].getName()
                if(curKey != null && key != null && curKey == key) {
                    int targetIndex = defs[i].getKey()
                    for(int j = 0; values != null && j < values.length; j++) {
                        if(targetIndex == values[j].getKey()) {
                            toRet = ((CustomFieldStringValue) values[j]).getValue()
                        }
                    }
                }
            }
        } catch (Exception ex) {
            Core.Log.Trace("Exception during getCustomAttribute():", ex)
        }
        return toRet
    }
}
