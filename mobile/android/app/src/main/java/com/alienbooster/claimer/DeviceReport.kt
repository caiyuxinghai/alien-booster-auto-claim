package com.alienbooster.claimer

import java.io.IOException

/** A probe checks the helper's capabilities without launching the target or tapping any window. */
internal data class DeviceReport(
    val accounts: Int?,
    val owner: Boolean,
    val honorClone: Boolean,
    val skipped: Int,
    val verifiedClone: Boolean,
    val windows: Boolean,
    val virtualDisplay: Boolean
) {
    fun dualAvailable(honor: Boolean) = owner && if (honor) honorClone else accounts == 2 && verifiedClone

    fun describe(honor: Boolean) = buildString {
        append(when {
            accounts == null -> "系统未提供账号列表，双号需另行确认"
            !owner -> "主空间未检测到已启用的外星仔"
            dualAvailable(honor) -> "检测到主号和分身，可试双号"
            !honor && accounts > 2 -> "检测到 ${accounts} 个空间，请选全部账号或仅主号"
            !honor && accounts == 2 -> "另一空间未确认为分身，建议选仅主号"
            honor && accounts > 1 -> "未检测到荣耀 128 分身，请试通用模式"
            else -> "检测到主号，建议选仅主号"
        })
        if (skipped > 0) append("，另有 ${skipped} 个空间不可用")
        append("\n")
        append(when {
            !windows -> "窗口工具检查未通过，建议试无障碍主屏"
            !virtualDisplay -> "虚拟屏未通过，建议试完整助手的主屏模式"
            else -> "虚拟屏已创建并释放，领取页读取能力需试跑确认"
        })
    }

    companion object {
        fun parse(reply: String): DeviceReport {
            if (reply == "DEVICE\tBUSY") throw IOException("助手正在运行，请在收尾后检测")
            val fields = reply.split('\t')
            fun invalid(): Nothing = throw IOException("助手返回的检测信息不完整")
            if (fields.size != 4 || fields[0] != "DEVICE") invalid()
            val windows = fields[2].toBooleanStrictOrNull() ?: invalid()
            val display = fields[3].toBooleanStrictOrNull() ?: invalid()
            if (fields[1] == "UNKNOWN") return DeviceReport(null, false, false, 0, false, windows, display)
            val users = fields[1].split(',')
            if (users.size != 5) invalid()
            return DeviceReport(
                users[0].toIntOrNull()?.takeIf { it >= 0 } ?: invalid(),
                users[1].toBooleanStrictOrNull() ?: invalid(),
                users[2].toBooleanStrictOrNull() ?: invalid(),
                users[3].toIntOrNull()?.takeIf { it >= 0 } ?: invalid(),
                users[4].toBooleanStrictOrNull() ?: invalid(),
                windows, display
            )
        }
    }
}
