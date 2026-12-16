package com.mcafee.mis.aasdk.test

import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.common.MachineInfo
import com.mcafee.mis.aasdk.os.provision.Parallels
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.*

class ParallelsTest extends TestBase {

    private static String IPV6_IFCONFIG_OUTPUT =
            """
            en0: flags=88e3<UP,BROADCAST,SMART,RUNNING,NOARP,SIMPLEX,MULTICAST> mtu 1500
                  options=463<RXCSUM,TXCSUM,TSO4,TSO6,CHANNEL_IO>
                  ether 00:1c:42:c2:a6:93 
                  inet6 fe80::410:1d9d:6257:ef2%en0 prefixlen 64 secured scopeid 0x5 
                  inet6 2607:8d40:42:3606:c5d5:c743:4b:3da7 prefixlen 64 deprecated autoconf temporary 
                  inet 192.0.0.2 netmask 0xffffffff broadcast 192.0.0.2
                  inet6 2607:8d40:42:3606:837:3da3:e8f3:5f56 prefixlen 64 autoconf secured 
                  inet6 2607:8d40:42:3606:ffff:ffff:ffff:af39 prefixlen 64 dynamic 
                  inet6 2607:8d40:42:3606:11a3:e6f7:2c9e:faa0 prefixlen 64 deprecated autoconf temporary 
                  inet6 2607:8d40:42:3606:f0bb:99bc:4b5d:a56 prefixlen 64 autoconf temporary 
                  inet6 2607:8d40:42:3606:cb7:a8e6:8107:f80b prefixlen 64 clat46
                  nat64 prefix 2607:8d40:42:64:: prefixlen 96
                  nd6 options=201<PERFORMNUD,DAD>
                  media: autoselect <full-duplex,flow-control>
                  status: active
            """

    private static String IPV4_IPV6_IFCONFIG_OUTPUT =
            """
            en0: flags=8863<UP,BROADCAST,SMART,RUNNING,SIMPLEX,MULTICAST> mtu 1500
                  options=463<RXCSUM,TXCSUM,TSO4,TSO6,CHANNEL_IO>
                  ether 00:1c:42:03:4d:41
                  inet6 fe80::ce1:99f8:4621:bc28%en0 prefixlen 64 secured scopeid 0x5 
                  inet6 2607:8d40:42:3600:7930:b3e6:a350:63d3 prefixlen 64 autoconf temporary 
                  inet 10.35.192.211 netmask 0xffff8000 broadcast 10.35.192.255
                  inet6 2607:8d40:42:3600:ffff:ffff:ffff:86f3 prefixlen 64 dynamic 
                  inet6 2607:8d40:42:3600:18b7:7f:7ff3:7150 prefixlen 64 duplicated autoconf secured 
                  nat64 prefix 2607:8d40:42:64:: prefixlen 96
                  nd6 options=201<PERFORMNUD,DAD>
                  media: autoselect <full-duplex,flow-control>
                  status: active
            """

    ParallelsTest(Core aasdk) {
        super(aasdk)
        loadPropsFile(Config.joinPaths("configs", "mocks", "unitmock1.json"))
        new Parallels(aasdk, buildMachineInfo())
    }

    private static MachineInfo buildMachineInfo() {
        Map m = [
          name          : "MAC1302ARM",
          provisioning  : Constants.PROVISION_TYPE.PARALLELS,
          bitness       : "64",
          os_type       : "mac",
          role          : "client",
          os_version    : "MAC13X",
          masterVM      : "MACOS13",
          ip            : "ip",
          ipAddress     : null,
          bootOrder     : 0,
          delayProvision: false,
          managed       : false,
          memory        : "6000",
          cpus          : 4,
          diskSizeGB    : 75,
        ]
        return new MachineInfo(m)
    }

    @Test
    void ipv4SelectsCorrectAddressBasedOnPriority() {
        String cdaPreferred =
                """
                en0: flags=8863<UP,BROADCAST> mtu 1500
                  inet 127.0.0.1 netmask 0xff000000
                  inet 169.254.12.34 netmask 0xffff0000
                  inet 192.168.1.50 netmask 0xffffff00
                  inet 10.35.192.21 netmask 0xffffff00
                  inet 172.16.1.5 netmask 0xffffff00
                """
        assertEquals("10.35.192.21", Parallels.getIpAddressFromNRAOutput(cdaPreferred, Constants.IPSTACK.IPv4))
    }

    @Test
    void ipv6SelectsCorrectAddressBasedOnPriority() {
        assertEquals("2607:8d40:42:3606:ffff:ffff:ffff:af39", 
                     Parallels.getIpAddressFromNRAOutput(IPV6_IFCONFIG_OUTPUT, Constants.IPSTACK.IPv6))

        String cdaFallback = IPV6_IFCONFIG_OUTPUT.replaceAll(
                "inet6 2607:8d40:42:3606:ffff:ffff:ffff:af39 prefixlen 64 dynamic", "")
        assertEquals("2607:8d40:42:3606:c5d5:c743:4b:3da7", 
                     Parallels.getIpAddressFromNRAOutput(cdaFallback, Constants.IPSTACK.IPv6))
    }

    @Test
    void parseIfconfigOutputHandlesVariousFormats() {
        def parsed = Parallels.parseIfconfigOutput(IPV4_IPV6_IFCONFIG_OUTPUT)
        
        assertEquals(1, parsed.ipv4.size())
        assertTrue(parsed.ipv4.contains("10.35.192.211"))
        assertEquals(3, parsed.ipv6.size())
        assertTrue(parsed.ipv6.contains("2607:8d40:42:3600:7930:b3e6:a350:63d3"))
        assertTrue(parsed.ipv6.contains("2607:8d40:42:3600:ffff:ffff:ffff:86f3"))
        assertTrue(parsed.ipv6.contains("2607:8d40:42:3600:18b7:7f:7ff3:7150"))

        assertNotNull(Parallels.parseIfconfigOutput(""))
        assertNotNull(Parallels.parseIfconfigOutput(null))
        assertEquals(0, Parallels.parseIfconfigOutput("").ipv4.size())
    }

    @Test
    void chooseBestIpv4AppliesCorrectPriority() {
        assertEquals("10.35.192.21", Parallels.chooseBestIpv4(["169.254.59.168", "10.35.192.21"], Constants.POD_TYPE.GENERIC_ONPREM))
        assertEquals("10.35.223.9",  Parallels.chooseBestIpv4(["169.254.59.168", "10.35.223.9"],  Constants.POD_TYPE.MVISION_EPO_AWS))
        assertEquals("10.35.200.5",  Parallels.chooseBestIpv4(["10.35.224.7", "10.35.200.5"],    Constants.POD_TYPE.GENERIC_ONPREM))

        assertEquals("10.35.224.7",  Parallels.chooseBestIpv4(["10.35.192.21", "10.35.224.7"],   Constants.POD_TYPE.ORBIT_NODE))
        assertEquals("10.35.239.42", Parallels.chooseBestIpv4(["169.254.59.168", "10.35.239.42"], Constants.POD_TYPE.ORBIT_NODE))

        assertNull(Parallels.chooseBestIpv4(["169.254.59.168", "10.99.2.3"], Constants.POD_TYPE.GENERIC_ONPREM))
        assertNull(Parallels.chooseBestIpv4([], Constants.POD_TYPE.GENERIC_ONPREM))
        assertNull(Parallels.chooseBestIpv4(null, Constants.POD_TYPE.GENERIC_ONPREM))
    }

    @Test
    void chooseBestIpv6AppliesCorrectPriority() {
        List<String> withFfff = [
            "2607:8d40:1234:5678:1111:2222:3333:4444",
            "2607:8d40:42:3600:ffff:ffff:ffff:86f3",
            "2001:db8:1234:5678:aaaa:bbbb:cccc:dddd"
        ]
        assertEquals("2607:8d40:42:3600:ffff:ffff:ffff:86f3", Parallels.chooseBestIpv6(withFfff))

        List<String> withCda = [
            "2001:db8:1234:5678:aaaa:bbbb:cccc:dddd",
            "2607:8d40:1111:2222:3333:4444:5555:6666"
        ]
        assertEquals("2607:8d40:1111:2222:3333:4444:5555:6666", Parallels.chooseBestIpv6(withCda))

        List<String> noPreferred = [
            "2001:db8:1234:5678:aaaa:bbbb:cccc:dddd",
            "2001:db8:9999:8888:1111:2222:3333:4444",
            "::1",
            "fe80::abcd:1234"
        ]
        assertEquals("2001:db8:1234:5678:aaaa:bbbb:cccc:dddd", Parallels.chooseBestIpv6(noPreferred))

        assertNull(Parallels.chooseBestIpv6([]))
        assertNull(Parallels.chooseBestIpv6(null))
    }

    @Test
    void isUsableIpValidatesCorrectly() {
        assertTrue(Parallels.isUsableIp("10.35.192.1"))
        assertTrue(Parallels.isUsableIp("10.35.200.55"))
        assertTrue(Parallels.isUsableIp("10.35.223.254"))
        assertTrue(Parallels.isUsableIp("10.35.224.1"))
        assertTrue(Parallels.isUsableIp("10.35.230.77"))
        assertTrue(Parallels.isUsableIp("10.35.239.254"))

        assertFalse(Parallels.isUsableIp("10.35.191.254"))
        assertFalse(Parallels.isUsableIp("10.35.240.1"))
        assertFalse(Parallels.isUsableIp("10.36.192.1"))

        assertFalse(Parallels.isUsableIp("127.0.0.1"))
        assertFalse(Parallels.isUsableIp("169.254.1.1"))
        assertFalse(Parallels.isUsableIp("192.168.1.1"))
        assertFalse(Parallels.isUsableIp("172.168.1.1"))
        
        assertTrue(Parallels.isUsableIp("2607:8d40:42:3600:ffff:ffff:ffff:86f3"))
        assertTrue(Parallels.isUsableIp("2607:8d40:1111:2222:3333:4444:5555:6666"))
        
        assertFalse(Parallels.isUsableIp("::1"))
        assertFalse(Parallels.isUsableIp("fe80::abcd:1234"))
        
        assertFalse(Parallels.isUsableIp(null))
        assertFalse(Parallels.isUsableIp(""))
        assertFalse(Parallels.isUsableIp("-"))
    }

    @Test
    void pollRetriesUntilSuccess() {
        int callCount = 0

        assertNull(Parallels.poll(0, 1, { -> callCount++; "value" }, { it == "value" }, "Test"))
        assertEquals(0, callCount)
        
        callCount = 0
        def firstSuccess = Parallels.poll(3, 1, { -> callCount++; "success" }, { it == "success" }, "Test")
        assertEquals("success", firstSuccess)
        assertEquals(1, callCount)

        callCount = 0
        def secondSuccess = Parallels.poll(3, 1, { -> callCount++; callCount == 2 ? "success" : "pending" }, 
                                           { it == "success" }, "Test")
        assertEquals("success", secondSuccess)
        assertEquals(2, callCount)

        callCount = 0
        def lastSuccess = Parallels.poll(3, 1, { -> callCount++; callCount == 3 ? "success" : "pending" }, 
                                         { it == "success" }, "Test")
        assertEquals("success", lastSuccess)
        assertEquals(3, callCount)

        callCount = 0
        def exhausted = Parallels.poll(3, 1, { -> callCount++; "fail" }, { it == "success" }, "Test")
        assertNull(exhausted)
        assertEquals(3, callCount)

        callCount = 0
        def recovered = Parallels.poll(3, 1, { -> callCount++; if (callCount < 3) throw new Exception(); "works now!" }, 
                                       { it == "works now!" }, "Test")
        assertEquals("works now!", recovered)
    }
}