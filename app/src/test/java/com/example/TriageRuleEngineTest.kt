package com.example

import com.example.data.model.TriageRuleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
}
