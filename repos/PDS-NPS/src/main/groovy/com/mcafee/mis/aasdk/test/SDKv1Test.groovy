package com.mcafee.mis.aasdk.test

import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.sdk.v1.Job.GetWrapperParameters
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
import static org.junit.jupiter.api.Assertions.assertTrue

class SDKv1Test extends TestBase {
    SDKv1Test(Core aasdk) {
        super(aasdk)
        loadPropsFile(Config.joinPaths("configs", "mocks", "unitmock1.json"))
    }

    @Test
    public void getWrapperParametersTest() {

        // With userParameters
        GetWrapperParameters up = new GetWrapperParameters()
        AASDK.Config.userParams."a"="b"
        assertEquals(['a':'b'], up.GetWrapperParams(AASDK))

        // Special character userParameters
        AASDK.Config.userParams.remove('a')
        AASDK.Config.userParams."a@"="b@"
        assertEquals(['a@':'b@'], up.GetWrapperParams(AASDK))

        // blank userParameters
        AASDK.Config.userParams.remove('a@')
        AASDK.Config.userParams.'a'=''
        assertEquals(['a':''] , up.GetWrapperParams(AASDK))

        // numeric userParameters
        AASDK.Config.userParams.remove('a')
        AASDK.Config.userParams.'1'='2'
        assertEquals(['1':'2'], up.GetWrapperParams(AASDK))

        //boolean userParameters
        AASDK.Config.userParams.'1' = false
        assertEquals(['1' : false], up.GetWrapperParams(AASDK))

        // unc path userParameters
        AASDK.Config.userParams.remove('1')
        AASDK.Config.userParams.'path'='\\\\filemaster\\b'
        assertEquals(['path':'\\\\filemaster\\b'], up.GetWrapperParams(AASDK))

        // Tab userParameters
        AASDK.Config.userParams.remove('path')
        AASDK.Config.userParams.'a    '='b    '
        assertEquals(['a    ':'b    '], up.GetWrapperParams(AASDK))

        // Empty userParameters
        AASDK.Config.userParams.remove('a    ')
        assertEquals(0, up.GetWrapperParams(AASDK).size())

        //Reloading original "unitmock1.json" file
        loadPropsFile(Config.joinPaths("configs", "mocks", "unitmock1.json"))
    }
}