package com.alienbooster.claimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCompatibilityTest {
    @Test fun autoKeepsWinYAndAllowsAnExplicitOverride() {
        assertTrue(RunPrefs.Compatibility.AUTO.usesHonor("AAP-AN00"))
        assertTrue(RunPrefs.Compatibility.AUTO.usesHonor("AAP_AN00"))
        assertFalse(RunPrefs.Compatibility.AUTO.usesHonor("another model"))
        assertFalse(RunPrefs.Compatibility.GENERIC.usesHonor("AAP-AN00"))
        assertTrue(RunPrefs.Compatibility.HONOR.usesHonor("another model"))
    }

    @Test fun genericRequestsApplyToBothScheduledAndManualRuns() {
        for (cmd in BackgroundClient.Command.entries) {
            val generic = cmd.wireName(true, honorMode = false)
            val suffix = if (cmd.mode == null) "" else "_GENERIC_NO_INSTALL_GUARD"
            assertEquals(cmd.name + suffix, generic)
            assertTrue(generic.length + 70 < 160)
        }
        assertEquals("START_GENERIC", BackgroundClient.Command.START.wireName(false, honorMode = false))
    }

    @Test fun reportsReflectConfirmedCapabilities() {
        val alternate = DeviceReport.parse("DEVICE\t2,true,false,0,true\ttrue\tfalse")
        assertTrue(alternate.dualAvailable(false))
        assertFalse(alternate.dualAvailable(true))
        assertTrue(alternate.describe(false).contains("主屏模式"))
        val unconfirmed = DeviceReport.parse("DEVICE\t2,true,false,0,false\ttrue\ttrue")
        assertFalse(unconfirmed.dualAvailable(false))
        assertTrue(unconfirmed.describe(false).contains("未确认为分身"))
        val multiple = DeviceReport.parse("DEVICE\t3,true,true,1,false\ttrue\ttrue")
        assertFalse(multiple.dualAvailable(false))
        assertTrue(multiple.dualAvailable(true))
        assertTrue(multiple.describe(false).contains("全部账号"))
        val blocked = DeviceReport.parse("DEVICE\tUNKNOWN\tfalse\tfalse")
        assertFalse(blocked.dualAvailable(false))
        assertTrue(blocked.describe(false).contains("无障碍主屏"))
        assertTrue(runCatching { DeviceReport.parse("DEVICE\tBUSY") }.isFailure)
        assertTrue(runCatching { DeviceReport.parse("DEVICE\t-1,true,true,0,true\ttrue\tfalse") }.isFailure)
    }
}
