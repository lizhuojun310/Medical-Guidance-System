package com.example.data.model

import com.example.ui.viewmodel.TriageResult
import com.example.ui.viewmodel.TriageUrgency

/**
 * 确定性规则层：危险信号在调用 AI 前硬拦截，科室推荐可解释，
 * AI 超时/失败时走规则兜底。规则优先于 AI，AI 只做补充。
 */
object TriageRuleEngine {

    private data class RedFlag(val keywords: List<String>, val warning: String)

    private val redFlags = listOf(
        RedFlag(listOf("胸痛", "胸闷压榨", "心前区痛"), "胸痛可能提示心血管急症，请立即前往急诊或拨打120。"),
        RedFlag(listOf("呼吸困难", "喘不上气", "窒息"), "呼吸困难请立即前往急诊或拨打120。"),
        RedFlag(listOf("意识不清", "昏迷", "晕倒", "抽搐"), "意识障碍或抽搐请立即拨打120。"),
        RedFlag(listOf("大出血", "吐血", "便血量大", "咯血"), "出血量大请立即前往急诊。"),
        RedFlag(listOf("高热不退", "39度", "40度", "高烧抽搐"), "持续高热请尽快急诊评估。"),
        RedFlag(listOf("口角歪斜", "半身无力", "言语不清", "肢体麻木无力"), "疑似卒中信号，请立即拨打120，记录发病时间。"),
        RedFlag(listOf("剧烈头痛", "爆炸样头痛"), "突发剧烈头痛请立即急诊。"),
        RedFlag(listOf("自杀", "轻生"), "请立即联系身边人并拨打120或心理援助热线。"),
    )

    private data class DeptRule(val deptId: String, val keywords: List<String>)

    private val deptRules = listOf(
        DeptRule("respiratory", listOf("咳嗽", "发热", "发烧", "咳痰", "气喘", "咽痛", "感冒")),
        DeptRule("cardiology", listOf("心慌", "心悸", "胸闷", "心跳快", "血压高")),
        DeptRule("ortho", listOf("膝盖痛", "关节痛", "腰痛", "骨折", "扭伤", "骨头痛")),
        DeptRule("gastro", listOf("胃痛", "腹痛", "腹泻", "恶心", "呕吐", "反酸")),
        DeptRule("neurology", listOf("头晕", "头痛", "失眠", "手抖", "记忆力下降")),
        DeptRule("pediatrics", listOf("孩子", "宝宝", "儿童", "幼儿")),
        DeptRule("ophth", listOf("眼睛", "视力", "眼痛", "看不清")),
        DeptRule("derm", listOf("皮疹", "瘙痒", "皮肤", "湿疹", "痘痘")),
    )

    /** 命中红旗返回急诊结果，否则 null（继续走 AI）。 */
    private val negations = listOf("没有", "无", "不", "未", "否认")

    fun checkRedFlags(text: String): TriageResult? {
        val hit = redFlags.firstOrNull { flag ->
            flag.keywords.any { kw ->
                val idx = text.indexOf(kw)
                idx >= 0 && negations.none { neg ->
                    val start = maxOf(0, idx - 3)
                    neg in text.substring(start, idx)
                }
            }
        } ?: return null
        return TriageResult(
            urgency = TriageUrgency.EMERGENCY,
            urgencyLabel = "建议急诊",
            recommendedDepartmentId = "emergency",
            recommendedDepartmentName = "急诊科",
            alternativeDepartmentId = null,
            reasoning = "症状包含危险信号，已由规则层优先拦截，未等待AI判断。",
            preparationTips = listOf("立即前往急诊或拨打120", "携带身份证件与既往病历", "不要自行驾车"),
            redFlagWarning = hit.warning,
            disclaimer = "规则拦截结果仅供参考，不替代执业医师诊断。",
        )
    }

    /** AI 不可用时的规则兜底：关键词评分选科室，可解释。 */
    fun fallback(text: String): TriageResult {
        checkRedFlags(text)?.let { return it }
        val scored = deptRules.map { rule ->
            rule to rule.keywords.filter { it in text }
        }.filter { it.second.isNotEmpty() }.sortedByDescending { it.second.size }
        val best = scored.firstOrNull()
        val dept = HospitalCatalog.departments.firstOrNull { it.id == best?.first?.deptId }
            ?: HospitalCatalog.departments.first()
        val alt = scored.getOrNull(1)?.first?.deptId
        return TriageResult(
            urgency = TriageUrgency.ROUTINE,
            urgencyLabel = "常规门诊",
            recommendedDepartmentId = dept.id,
            recommendedDepartmentName = dept.name,
            alternativeDepartmentId = alt,
            reasoning = if (best != null)
                "AI暂时不可用，规则兜底：症状命中关键词「${best.second.joinToString("、")}」，推荐${dept.name}。"
            else "AI暂时不可用且未命中明确规则，建议先到导诊台或全科评估。",
            preparationTips = listOf("携带身份证件", "记录症状持续时间", "带上既往检查报告"),
            redFlagWarning = "如出现胸痛、呼吸困难、意识不清，请立即急诊或拨打120。",
            disclaimer = "规则兜底结果仅供参考，不替代执业医师诊断。",
        )
    }
}
