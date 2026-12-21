package com.alienbooster.claimer

/** Decisions shared by the accessibility loop and its focused unit tests. */
object AdPolicy {
    enum class OutsideAction { WAIT, RETURN, PAUSE }
    private val stageTitles = listOf("阶段一", "阶段二", "加油包")
    private val stopActions = setOf("强行停止", "强制停止", "结束运行", "强制结束", "强行结束", "强制关闭", "停止运行")
    private val destructiveAction = Regex("卸载|清除|删除|清空|移除|重置|擦除|恢复出厂")
    private val spacing = Regex("\\s+")
    private val fraction = Regex("(\\d+)\\s*/\\s*(\\d+)")
    private val countdown = Regex("\\d+\\s*(?:秒|s|S)|(?:跳过|关闭|skip).{0,8}\\d+|\\d+.{0,8}(?:跳过|关闭|skip)", RegexOption.IGNORE_CASE)
    private val reward = Regex("奖励已到账|奖励已发放|已获得奖励|领取成功|已领取奖励|恭喜获得|恭喜完成|任务已完成|reward received|reward granted", RegexOption.IGNORE_CASE)
    fun stageCounts(labels: List<String>): List<Int>? {
        if (labels.size != 3) return null
        val max = listOf(9, 3, 9)
        val counts = labels.mapIndexed { i, label ->
            val match = fraction.find(label)
            when {
                match != null && match.groupValues[2].toIntOrNull() == max[i] ->
                    match.groupValues[1].toIntOrNull()?.takeIf { it in 0..max[i] } ?: return null
                label.contains("已完成") -> max[i]
                label.contains("待解锁") -> 0
                else -> return null
            }
        }
        // Android may expose the next row before the previous row has refreshed.
        if (counts[1] > 0 && counts[0] < max[0]) return null
        if (counts[2] > 0 && counts[1] < max[1]) return null
        return counts
    }
    fun complete(stages: List<Int>?) = stages == listOf(9, 3, 9)

    /** Some ROMs omit resource IDs. Only accept one unambiguous state per named row. */
    fun textStages(labels: List<String>): List<Int>? {
        val headings = labels.indices.filter { labels[it] in stageTitles }
        if (headings.map { labels[it] } != stageTitles) return null
        val states = headings.mapIndexed { index, heading ->
            val end = headings.getOrNull(index + 1) ?: labels.size
            labels.subList(heading + 1, end).singleOrNull {
                it == "待解锁" || it == "已完成" || fraction.matches(it)
            } ?: return null
        }
        return stageCounts(states)
    }

    fun isRewardAction(text: String): Boolean {
        val compact = text.replace(spacing, "").replace("，", "").replace(",", "")
        return compact == "看广告领时长" || compact == "点广告领时长" || compact == "广告加载失败点击重试"
    }

    fun isForceStop(text: String) = text.replace(spacing, "") in stopActions

    fun isAppHeader(labelId: String?, visibleText: List<String>): Boolean {
        val id = labelId?.substringAfterLast('/')
        return id in setOf("title", "app_name", "entity_header_title", "app_label", "app_title", "app_info_name") ||
            visibleText.any { it in setOf("应用信息", "应用详情", "应用程序信息", "应用详细信息") }
    }

    /** Never use the force-stop button itself as evidence of a confirmation prompt. */
    fun isStopPrompt(visibleText: List<String>): Boolean {
        val lines = visibleText.map { it.replace(spacing, "") }
        if (lines.any(destructiveAction::containsMatchIn)) return false
        return lines.any { line ->
            line !in stopActions && (stopActions.any(line::contains) ||
                line.contains("停止该应用") || line.contains("停止此应用"))
        }
    }

    fun isPositiveStopAction(id: String?, text: String): Boolean {
        val key = id?.substringAfterLast('/').orEmpty()
        if (key in setOf("button2", "button3", "negative", "cancel", "neutral") ||
            key.contains("cancel", true) || key.contains("negative", true)) return false
        return isForceStop(text) || text.replace(spacing, "") in setOf("确定", "确认")
    }

    fun credited(before: List<Int>?, after: List<Int>?, beforeDuration: Int?, afterDuration: Int?): Boolean {
        if (before != null && after != null && after.sum() > before.sum()) return true
        if (beforeDuration == null || afterDuration == null) return false
        val delta = afterDuration - beforeDuration
        // A running target timer may tick while the normal video plays.
        return listOf(600, 1200, 1800).any { delta in (it - 10)..(it + 5) }
    }
    fun hasCountdown(text: String) = countdown.containsMatchIn(text)
    fun rewardConfirmed(text: String) = reward.containsMatchIn(text)
    fun readyCloseText(text: String): Boolean {
        val compact = text.trim().replace(Regex("\\s+"), "")
        if (compact.any(Char::isDigit)) return false
        return compact in setOf("跳过", "跳过广告", "关闭广告", "关闭", "返回领取", "返回领奖", "领取奖励", "完成", "Skip", "SKIP", "Close", "CLOSE", "close")
    }
    fun closeAllowed(text: String, reward: Boolean): Boolean {
        val compact = text.trim().replace(Regex("\\s+"), "")
        if (!readyCloseText(compact)) return false
        // Plain close buttons may exist before a video has finished. A skip
        // button without a countdown is the SDK's normal enabled exit.
        return reward || compact in setOf("跳过", "跳过广告", "返回领取", "返回领奖", "领取奖励", "Skip", "SKIP")
    }
    fun outsideAction(
        samePackage: Boolean,
        sinceStartMs: Long,
        outsideElapsedMs: Long,
        adJump: Boolean,
        outsideReturns: Int
    ): OutsideAction {
        val grace = when {
            samePackage && sinceStartMs < 12_000L -> 12_000L
            adJump -> 8_000L
            else -> 2_500L
        }
        if (outsideElapsedMs <= grace) return OutsideAction.WAIT
        return if (adJump && outsideReturns < 2) OutsideAction.RETURN else OutsideAction.PAUSE
    }
}
