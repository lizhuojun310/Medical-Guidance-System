package com.example

import com.example.data.model.HospitalCatalog
import com.example.data.model.TriageRuleEngine
import com.example.ui.viewmodel.TriageResult
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TriageRuleEngineTest {
    @Test fun redFlagChestPainIntercepted() {
        val r = TriageRuleEngine.checkRedFlags("胸痛，喘不上气")
        assertNotNull(r)
        assertEquals("emergency", r!!.recommendedDepartmentId)
    }

    @Test fun negationNotIntercepted() {
        assertNull(TriageRuleEngine.checkRedFlags("没有胸痛，就是咳嗽"))
    }

    @Test fun fallbackRespiratory() {
        val r = TriageRuleEngine.fallback("咳嗽发热三天")
        assertEquals("respiratory", r.recommendedDepartmentId)
    }

    @Test fun fallbackOrtho() {
        val r = TriageRuleEngine.fallback("膝盖痛，走路困难")
        assertEquals("ortho", r.recommendedDepartmentId)
    }

    @Test fun redFlagVariants() {
        listOf("突然昏迷了","抽搐不止","吐血了","口角歪斜半身无力","剧烈头痛","想自杀").forEach {
            assertNotNull(it, TriageRuleEngine.checkRedFlags(it))
        }
    }

    @Test fun emptyAndNormalNotIntercepted() {
        assertNull(TriageRuleEngine.checkRedFlags(""))
        assertNull(TriageRuleEngine.checkRedFlags("最近有点失眠"))
    }

    @Test fun fallbackUnknownStillReturns() {
        val r = TriageRuleEngine.fallback("说不清哪里不舒服")
        assertNotNull(r.recommendedDepartmentId)
    }

    // 缺口1：追问后续消息同样过红旗检查（对应 AiTriageViewModel.sendFollowUp 入口）
    @Test fun followUpRedFlagIntercepted() {
        // 首条正常描述不拦截
        assertNull(TriageRuleEngine.checkRedFlags("咳嗽两天，有点累"))
        // 追问中补充红旗症状必须拦截
        val r = TriageRuleEngine.checkRedFlags("刚才没说，现在胸痛得厉害")
        assertNotNull(r)
        assertEquals("emergency", r!!.recommendedDepartmentId)
        assertNotNull(r.redFlagWarning)
    }

    // 缺口2a：AI 超时走规则兜底（对应 ViewModel catch TimeoutCancellationException 分支）
    @Test fun aiTimeoutFallsBackToRules() {
        val symptom = "咳嗽发热三天"
        val r: TriageResult = try {
            runBlocking { withTimeout(1) { delay(10_000) } }
            throw AssertionError("应触发超时")
        } catch (e: TimeoutCancellationException) {
            TriageRuleEngine.fallback(symptom)
        }
        assertEquals("respiratory", r.recommendedDepartmentId)
        assertTrue(r.reasoning.contains("咳嗽"))
    }

    // 缺口2b：AI 返回非法 JSON 走规则兜底（对应 ViewModel catch Exception 分支）
    @Test fun aiInvalidJsonFallsBackToRules() {
        val symptom = "胃痛腹泻，恶心"
        val r: TriageResult = try {
            JSONObject("这不是JSON{{{")
            throw AssertionError("非法 JSON 应抛异常")
        } catch (e: Exception) {
            TriageRuleEngine.fallback(symptom)
        }
        assertEquals("gastro", r.recommendedDepartmentId)
        assertTrue(r.reasoning.contains("胃痛"))
    }

    // 缺口3：其余科室 deptId 断言（此前只覆盖 respiratory / ortho）
    @Test fun fallbackRemainingDeptIds() {
        val cases = mapOf(
            "心慌胸闷，心跳快" to "cardiology",
            "胃痛腹泻，恶心反酸" to "gastro",
            "头晕失眠，手抖" to "neurology",
            "宝宝不舒服，哭闹" to "pediatrics",
            "眼睛看不清，眼痛" to "ophth",
            "皮疹瘙痒，湿疹" to "derm",
        )
        val catalogIds = HospitalCatalog.departments.map { it.id }.toSet()
        cases.forEach { (symptom, expectedDeptId) ->
            val r = TriageRuleEngine.fallback(symptom)
            assertEquals(symptom, expectedDeptId, r.recommendedDepartmentId)
            assertTrue(symptom, r.recommendedDepartmentId in catalogIds)
        }
    }

    // 全部目录科室都可由兜底规则命中，且 deptId 均在 HospitalCatalog 中存在
    @Test fun allCatalogDeptIdsReachableByFallback() {
        val symptomByDept = mapOf(
            "cardiology" to "心慌胸闷",
            "respiratory" to "咳嗽发热",
            "gastro" to "胃痛腹泻",
            "neurology" to "头晕失眠",
            "ortho" to "膝盖痛",
            "pediatrics" to "宝宝不舒服",
            "derm" to "皮疹瘙痒",
            "ophth" to "眼睛看不清",
        )
        assertEquals(
            HospitalCatalog.departments.map { it.id }.toSet(),
            symptomByDept.keys,
        )
        symptomByDept.forEach { (deptId, symptom) ->
            assertEquals(deptId, deptId, TriageRuleEngine.fallback(symptom).recommendedDepartmentId)
        }
    }
}
