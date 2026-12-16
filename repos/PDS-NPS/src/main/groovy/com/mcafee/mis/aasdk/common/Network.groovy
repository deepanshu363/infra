package com.mcafee.mis.aasdk.common


import org.apache.commons.lang.StringUtils

public class Network {
    public int Id
    public String Name
    public boolean Automation
    public Constants.NETWORK_TYPE Type
    public String DefaultGateway = ""
    public String SubnetMask = ""
    public String Zone = ""
    public String SubnetName = ""
    public ArrayList<Integer> ConnectedTo = new ArrayList<Integer>()

    public Network(){ }

    public Network(Object obj){

        if(obj.containsKey('Id') && obj.Id instanceof Integer) {
            Id = obj.Id
        }

        if(obj.containsKey('Name')) {
            Name = obj.Name
        }

        if(obj.containsKey('Automation') && obj.Automation instanceof Boolean) {
            Automation = obj.Automation
        }

        if(obj.containsKey('DefaultGateway')) {
            DefaultGateway = obj.DefaultGateway
        }

        if(obj.containsKey('SubnetMask')) {
            SubnetMask = obj.SubnetMask
        }

        if(obj.containsKey('Zone')) {
            Zone = obj.Zone
        }

        if(obj.containsKey('SubnetName')) {
            SubnetName = obj.SubnetName
        }

        if(StringUtils.isEmpty(obj.Type)) {
            Type = Constants.NETWORK_TYPE.CDA_IPv4
        } else {
            Type = Constants.NETWORK_TYPE.getOSTypeEnum(obj.Type.toString().toLowerCase())
        }

        if(obj.ConnectedTo != null) {
            obj.ConnectedTo.each {
                ConnectedTo.add(it)
            }
        }
    }

    //needed for saving the object in json
    public Map<String, Object> GetLazyMap(){
        Map<String, Object> exportMap = new HashMap<>()
        exportMap.put("Automation", Automation)
        exportMap.put("ConnectedTo", "")
        exportMap.put("DefaultGateway", DefaultGateway)
        exportMap.put("Id", Id)
        exportMap.put("Name", Name)
        exportMap.put("SubnetMask", SubnetMask)
        exportMap.put("Type", Type)
        exportMap.put("Zone", Zone)
        exportMap.put("SubnetName", SubnetName)
        return exportMap
    }
}