package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Test

class OfKaroTest {
    @Test
    fun ofMatlabOff() {
        assertEquals(DrivingCommand.OFF, DrivingLogic.parse("Driving mode of karo"))
        assertEquals(DrivingCommand.OFF, DrivingLogic.parse("ड्राइविंग मोड बंद करो"))
        assertEquals(DrivingCommand.ON, DrivingLogic.parse("ड्राइविंग मोड चालू करो"))
        assertEquals(false, QuietLogic.command("quiet mode of karo"))
    }
}
