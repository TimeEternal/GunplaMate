package com.gunpla.mate.utils

object Formatters {
    fun formatDurationCompact(totalSeconds: Int): String {
        val safeSec = if (totalSeconds > 0) totalSeconds else 0
        val hours = safeSec / 3600
        val mins = (safeSec % 3600) / 60
        val secs = safeSec % 60
        val mm = mins.toString().padStart(2, '0')
        val ss = secs.toString().padStart(2, '0')
        return if (hours > 0) "$hours:$mm:$ss" else "$mm:$ss"
    }

    fun formatCutProgressText(
        cutCount: Int,
        totalParts: Int,
        currentStepIdx: Int,
        totalSteps: Int,
        currentPageIdx: Int,
        totalPages: Int
    ): String {
        if (totalParts == 0) {
            return "说明书浏览 · 第 ${currentPageIdx + 1}/${maxOf(1, totalPages)} 页"
        }
        if (totalSteps > 0) {
            return "已剪 $cutCount/$totalParts 件 · 第 ${currentStepIdx + 1}/$totalSteps 步"
        }
        return "已剪 $cutCount/$totalParts 件 · 第 ${currentPageIdx + 1}/${maxOf(1, totalPages)} 页"
    }
}
