package com.alienbooster.claimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ClaimerPolicyTest {
    @Test
    fun textOnlyTasks_requireOrderedRowsAndExplicitClaim() {
        val page = listOf("阶段一", "已完成", "阶段二", "1.5倍增幅", "1 / 3", "加油包", "待解锁")
        assertEquals(listOf(9, 1, 0), AdPolicy.textStages(page))
        assertEquals(null, AdPolicy.textStages(page + "2/9"))
        assertEquals(null, AdPolicy.textStages(page.dropLast(1)))
        assertEquals(null, AdPolicy.textStages(page.reversed()))
        assertEquals(null, AdPolicy.stageCounts(listOf("8/9", "1/3", "待解锁")))
        assertEquals(null, AdPolicy.stageCounts(listOf("已完成", "1/3", "1/9")))
        assertTrue(AdPolicy.isRewardAction("看广告 领时长"))
        assertTrue(AdPolicy.isRewardAction("点广告领时长"))
        assertTrue(AdPolicy.isRewardAction("广告加载失败，点击重试"))
        assertFalse(AdPolicy.isRewardAction("广告加载中，请稍等"))
        assertFalse(AdPolicy.isRewardAction("下载并领取"))
    }

    @Test
    fun settings_requireAppIdentityAndUnambiguousForceStopPrompt() {
        assertTrue(AdPolicy.isAppHeader("com.android.settings:id/entity_header_title", emptyList()))
        assertTrue(AdPolicy.isAppHeader(null, listOf("应用详情")))
        assertFalse(AdPolicy.isAppHeader("android:id/summary", listOf("搜索结果")))
        assertTrue(AdPolicy.isForceStop("强行 停止"))
        assertTrue(AdPolicy.isForceStop("结束运行"))
        assertFalse(AdPolicy.isForceStop("清除数据"))
        assertFalse(AdPolicy.isForceStop("取消强制停止"))
        assertTrue(AdPolicy.isStopPrompt(listOf("如果强行停止某个应用，它可能会运行异常。", "取消", "确定")))
        assertTrue(AdPolicy.isStopPrompt(listOf("是否停止该应用？", "确认")))
        assertFalse(AdPolicy.isStopPrompt(listOf("强行停止", "确定")))
        assertFalse(AdPolicy.isStopPrompt(listOf("强制停止此应用并删除所有数据？", "确定")))
        assertFalse(AdPolicy.isStopPrompt(listOf("是否强制停止？", "卸载", "确定")))
        assertTrue(AdPolicy.isPositiveStopAction("android:id/button1", "确定"))
        assertTrue(AdPolicy.isPositiveStopAction(null, "强制停止"))
        assertFalse(AdPolicy.isPositiveStopAction("android:id/button2", "确定"))
        assertFalse(AdPolicy.isPositiveStopAction("android:id/button1", "清空"))
    }

    @Test
    fun outsideAction_limitsAdJumpReturnsAndRespectsGrace() {
        assertEquals(
            AdPolicy.OutsideAction.WAIT,
            AdPolicy.outsideAction(
                samePackage = false,
                sinceStartMs = 30_000L,
                outsideElapsedMs = 8_000L,
                adJump = true,
                outsideReturns = 0
            )
        )
        assertEquals(
            AdPolicy.OutsideAction.RETURN,
            AdPolicy.outsideAction(
                samePackage = false,
                sinceStartMs = 30_000L,
                outsideElapsedMs = 8_001L,
                adJump = true,
                outsideReturns = 0
            )
        )
        assertEquals(
            AdPolicy.OutsideAction.RETURN,
            AdPolicy.outsideAction(
                samePackage = false,
                sinceStartMs = 30_000L,
                outsideElapsedMs = 8_001L,
                adJump = true,
                outsideReturns = 1
            )
        )
        assertEquals(
            AdPolicy.OutsideAction.PAUSE,
            AdPolicy.outsideAction(
                samePackage = false,
                sinceStartMs = 30_000L,
                outsideElapsedMs = 8_001L,
                adJump = true,
                outsideReturns = 2
            )
        )
        assertEquals(
            AdPolicy.OutsideAction.PAUSE,
            AdPolicy.outsideAction(
                samePackage = false,
                sinceStartMs = 30_000L,
                outsideElapsedMs = 2_501L,
                adJump = false,
                outsideReturns = 0
            )
        )
        assertEquals(
            AdPolicy.OutsideAction.WAIT,
            AdPolicy.outsideAction(
                samePackage = true,
                sinceStartMs = 5_000L,
                outsideElapsedMs = 10_000L,
                adJump = false,
                outsideReturns = 0
            )
        )
    }

    @Test
    fun stageCountsAndCredited_matchExpectedProgress() {
        assertEquals(listOf(9, 1, 0), AdPolicy.stageCounts(listOf("已完成", "1/3", "待解锁")))
        assertTrue(AdPolicy.credited(listOf(9, 0, 0), listOf(9, 1, 0), 1000, 1000))
        assertTrue(AdPolicy.credited(listOf(9, 1, 0), listOf(9, 1, 0), 1000, 1602))
        assertFalse(AdPolicy.credited(listOf(9, 1, 0), listOf(9, 1, 0), 1000, 1005))
    }

    @Test
    fun installGuardCommand_changesOnlyTaskRequests() {
        assertEquals("START", BackgroundClient.Command.START.wireName(false))
        assertEquals("START_NO_INSTALL_GUARD", BackgroundClient.Command.START.wireName(true))
        assertEquals("SCHEDULE_ALL_BACKGROUND_NO_INSTALL_GUARD",
            BackgroundClient.Command.SCHEDULE_ALL_BACKGROUND.wireName(true))
        assertEquals("STATUS", BackgroundClient.Command.STATUS.wireName(true))
        assertEquals("STOP", BackgroundClient.Command.STOP.wireName(true))
    }

    @Test
    fun dueTime_skipsPastAndSentDays() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = LocalDateTime.of(2026, 11, 25, 9, 0).atZone(zone).toInstant().toEpochMilli()
        val fromEarlier = LocalDateTime.of(2026, 11, 25, 7, 30).atZone(zone).toInstant().toEpochMilli()
        val fromLater = LocalDateTime.of(2026, 11, 25, 9, 0).atZone(zone).toInstant().toEpochMilli()

        val dueTodayMissed = RunSchedule.dueTime(now, zone, 8 * 60, fromEarlier, emptySet())
        assertEquals(
            LocalDateTime.of(2026, 11, 25, 8, 0).atZone(zone).toInstant().toEpochMilli(),
            dueTodayMissed
        )

        val dueAfterSwitch = RunSchedule.dueTime(now, zone, 8 * 60, fromLater, emptySet())
        assertEquals(
            LocalDateTime.of(2026, 11, 26, 8, 0).atZone(zone).toInstant().toEpochMilli(),
            dueAfterSwitch
        )

        val dueAfterSent = RunSchedule.dueTime(now, zone, 8 * 60, fromEarlier, setOf("2026-11-25"))
        assertEquals(
            LocalDateTime.of(2026, 11, 26, 8, 0).atZone(zone).toInstant().toEpochMilli(),
            dueAfterSent
        )
    }
}
