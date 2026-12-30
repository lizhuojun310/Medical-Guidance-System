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
}
