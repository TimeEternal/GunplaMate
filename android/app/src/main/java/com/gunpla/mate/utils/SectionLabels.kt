package com.gunpla.mate.utils

object SectionLabels {
    private val exactLabels = mapOf(
        "head" to "头部",
        "body" to "躯干",
        "torso" to "躯干",
        "chest" to "胸部",
        "waist" to "腰部",
        "arms" to "双臂",
        "arm" to "手臂",
        "right arm" to "右臂",
        "left arm" to "左臂",
        "shoulders" to "肩甲",
        "shoulder" to "肩甲",
        "legs" to "双腿",
        "leg" to "腿部",
        "right leg" to "右腿",
        "left leg" to "左腿",
        "feet" to "脚部",
        "foot" to "脚部",
        "backpack" to "背包",
        "back pack" to "背包",
        "weapons" to "武器",
        "weapon" to "武器",
        "armaments" to "武装",
        "shield" to "盾牌",
        "wings" to "翼部",
        "wing" to "翼部",
        "funnels" to "浮游炮",
        "bits" to "浮游件",
        "gund-bits" to "高达浮游件",
        "core fighter" to "核心战机",
        "inner frame" to "骨架",
        "frame" to "骨架",
        "stand" to "支架",
        "display stand" to "展示支架",
        "action base" to "动作支架",
        "effects" to "特效件",
        "effect parts" to "特效件",
        "hands" to "手型",
        "hand" to "手型",
        "decals" to "贴纸水贴",
        "leftover" to "多余废件",
        "leftovers" to "多余废件",
        "other" to "其他部件",
        "accessories" to "配件",
        "optional" to "可选配件"
    )

    fun translate(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "未命名部位"
        val lower = trimmed.lowercase()
        exactLabels[lower]?.let { return "$it · $trimmed" }

        val prefix = when {
            "head" in lower -> "头部"
            "chest" in lower || "torso" in lower || "body" in lower -> "躯干"
            "waist" in lower || "skirt" in lower || "pelvis" in lower -> "腰部"
            "arm" in lower || "shoulder" in lower -> "手臂"
            "leg" in lower || "thigh" in lower || "knee" in lower || "ankle" in lower -> "腿部"
            "foot" in lower || "feet" in lower -> "脚部"
            "backpack" in lower || "booster" in lower || "thruster" in lower -> "背包"
            "wing" in lower || "binder" in lower -> "翼部"
            "shield" in lower -> "盾牌"
            "rifle" in lower || "saber" in lower || "weapon" in lower ||
                "bazooka" in lower || "cannon" in lower || "broom" in lower || "sword" in lower -> "武装"
            "funnel" in lower || "bit" in lower -> "浮游炮"
            "stand" in lower || "base" in lower -> "支架"
            "hand" in lower -> "手型"
            "leftover" in lower || "unused" in lower -> "废件"
            else -> null
        }
        return if (prefix != null) "$prefix · $trimmed" else trimmed
    }

    fun shortZh(raw: String): String {
        val full = translate(raw)
        val idx = full.indexOf(" · ")
        return if (idx > 0) full.substring(0, idx) else full
    }
}
