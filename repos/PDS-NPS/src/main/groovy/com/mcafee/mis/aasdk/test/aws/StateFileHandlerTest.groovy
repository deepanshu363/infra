package com.mcafee.mis.aasdk.test.aws

import com.mcafee.mis.aasdk.common.Config
import com.mcafee.mis.aasdk.common.Constants
import com.mcafee.mis.aasdk.common.Core
import com.mcafee.mis.aasdk.os.OSLayer
import com.mcafee.mis.aasdk.service.aws.utils.StateFileHandler
import com.mcafee.mis.aasdk.service.aws.utils.StateFileHandlerFactory

import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
import static org.junit.jupiter.api.Assertions.assertTrue
import static org.junit.jupiter.api.Assertions.assertNotNull

class StateFileHandlerTest {
    OSLayer osLayer = null
    Core core = null

    StateFileHandlerTest(){
        this.core = new Core(true, Constants.LOG_FILENAMES.DESTROY, Config.joinPaths("configs", "mocks", "unitmock5.json") )
    }

    @Disabled
    void testStateFileCreation(){
        StateFileHandler fileHandler = StateFileHandlerFactory.getInstance("aws_state.json", this.core)
        assertNotNull(fileHandler)
        assertTrue(new File("aws_state.json").exists())
    }

    @Disabled
    void testStateFileWrite(){
        StateFileHandler fileHandler = StateFileHandlerFactory.getInstance("aws_state.json", this.core)
        assertTrue(fileHandler.writeToFile("Hello", false))
        assertTrue(fileHandler.writeToFile("World", true))

        fileHandler = StateFileHandlerFactory.getInstance("aws_state.json", this.core)
        assertEquals("HelloWorld",fileHandler.readAsText())
    }

    @Disabled
    void testStateFileRead(){
        StateFileHandler fileHandler = StateFileHandlerFactory.getInstance("aws_state.json", this.core)
        assertEquals("HelloWorld",fileHandler.readAsText())
    }
}
