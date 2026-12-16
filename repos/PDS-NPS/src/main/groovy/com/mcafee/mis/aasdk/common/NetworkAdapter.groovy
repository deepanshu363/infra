package com.mcafee.mis.aasdk.common

import com.mcafee.mis.aasdk.common.Constants.IPSTACK
import com.vmware.vim25.GuestNicInfo
import org.apache.commons.lang.StringUtils
import software.amazon.awssdk.services.ec2.model.InstanceNetworkInterface
import com.google.cloud.compute.v1.NetworkInterface

public class NetworkAdapter {
    public Network network
    public String macAddress
    public ArrayList<String> ipv4Addresses = new ArrayList<String>()
    public ArrayList<String> ipv6Addresses = new ArrayList<String>()
    public ArrayList<String> staticIpv4Addresses = new ArrayList<String>()
    public ArrayList<String> staticIpv6Addresses = new ArrayList<String>()

    public NetworkAdapter(def networkObj) {
        if(networkObj.containsKey('networkId') && null != networkObj.networkId && networkObj.networkId instanceof Integer) {
            int networkId = networkObj.networkId
            network = Config.getNetwork(networkId)
        }

        if(networkObj.containsKey('macAddress') && null != networkObj.macAddress) {
            macAddress = networkObj.macAddress
        }

        if(networkObj.ipv4Addresses != null) {
            networkObj.ipv4Addresses.each {
                ipv4Addresses.add(it)
            }
        }
        if(networkObj.ipv6Addresses != null) {
            networkObj.ipv6Addresses.each {
                ipv6Addresses.add(it)
            }
        }

        if(networkObj.staticIpv4Addresses != null) {
            networkObj.staticIpv4Addresses.each {
                staticIpv4Addresses.add(it)
            }
        }
        if(networkObj.staticIpv6Addresses != null) {
            networkObj.staticIpv6Addresses.each {
                staticIpv6Addresses.add(it)
            }
        }
    }

    public NetworkAdapter(GuestNicInfo nicInfo) {
        network = Config.getNetwork(nicInfo.network)
        if(network == null){
            throw new Exception("No network could be found for nicInfo.Network=${nicInfo.network}")
        }
        macAddress = nicInfo.macAddress

        nicInfo.ipAddress.each {
            if(Config.isValidIpv6Address(it)) {
                ipv6Addresses.add(it)
            }
            else if(Config.isValidIpv4Address(it)) {
                ipv4Addresses.add(it)
            }
        }
    }

    public NetworkAdapter(InstanceNetworkInterface nicInfo){
        network = new Network()
        network.Name = nicInfo.subnetId()
        network.Type = Constants.NETWORK_TYPE.AWS
        network.Automation = true
        network.Id = -1

        nicInfo.privateIpAddresses().each {
            if(Config.isValidIpv4Address(it.privateIpAddress())) {
                ipv4Addresses.add(it.privateIpAddress())
            }
        }

        nicInfo.ipv6Addresses().each {
            if(Config.isValidIpv6Address(it)) {
                ipv6Addresses.add(it)
            }
        }
    }

    public NetworkAdapter(NetworkInterface nicInfo, int id) {
        network = new Network()

        // In GCP, the subnet is represented by a full URL.
        // We extract the name or use the full path for the identifier.
        network.Name = nicInfo.getSubnetwork()
        network.Type = Constants.NETWORK_TYPE.GCP
        network.Automation = true
        network.Id = id

        // 1. Get Primary Internal IPv4 Address
        if (nicInfo.getNetworkIP() && Config.isValidIpv4Address(nicInfo.getNetworkIP())) {
            ipv4Addresses.add(nicInfo.getNetworkIP())
        }

        // 2. Get Alias IP Ranges (Secondary internal IPv4 addresses in GCP)
        nicInfo.getAliasIpRangesList().each { alias ->
            if (Config.isValidIpv4Address(alias.getIpCidrRange())) {
                ipv4Addresses.add(alias.getIpCidrRange())
            }
        }

        // 3. Get IPv6 Addresses
        // GCP stores IPv6 info in the ipv6AccessConfigs or the networkInterface itself
        if (nicInfo.getIpv6Address() && Config.isValidIpv6Address(nicInfo.getIpv6Address())) {
            ipv6Addresses.add(nicInfo.getIpv6Address())
        }
        // external ipv6 addresses can only be accessed from the Access Config
        nicInfo.getIpv6AccessConfigsList().each {
            String ipv6External = it.getExternalIpv6()
            if (!StringUtils.isEmpty(ipv6External) && Config.isValidIpv6Address(ipv6External)) {
                ipv6Addresses.add(ipv6External)
            }
        }
    }
    public int getNetworkId(){
        return network.Id
    }

    public String getNetworkName(){
        return network.Name
    }

    public String getMacAddress(){
        return macAddress
    }

    public boolean isAutomation(){
        return network.Automation
    }

    public int[] getConnectedNetworks(){
        return network.ConnectedTo
    }

    public Constants.NETWORK_TYPE getNetworkType(){
        return network.Type
    }

    public ArrayList<String> getIpv4Addresses(){
        return ipv4Addresses
    }

    public ArrayList<String> getIpv6Addresses(){
        return ipv6Addresses
    }

    public ArrayList<String> getStaticIpv4Addresses(){
        return staticIpv4Addresses
    }

    public ArrayList<String> getStaticIpv6Addresses(){
        return staticIpv6Addresses
    }
}