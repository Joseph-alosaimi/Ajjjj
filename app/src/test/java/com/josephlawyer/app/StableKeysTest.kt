package com.josephlawyer.app

import com.josephlawyer.app.core.data.CaseSortKey
import com.josephlawyer.app.core.data.CaseStatusKey
import com.josephlawyer.app.core.data.ClientSortKey
import com.josephlawyer.app.core.data.OfficeFileSortKey
import com.josephlawyer.app.core.data.stableKeyLabelRes
import com.josephlawyer.app.core.ui.components.caseStatusOrder
import com.josephlawyer.app.core.ui.components.caseStatusRank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** إصلاح 7: اختبارات وحدة للمفاتيح الثابتة وترتيب حالات القضايا. */
class StableKeysTest {

    @Test
    fun caseStatusKeysMatchOfficialOrder() {
        assertEquals(caseStatusOrder, CaseStatusKey.entries.map { it.key })
    }

    @Test
    fun caseStatusRankFollowsOfficialOrder() {
        assertEquals(0, caseStatusRank("منظورة"))
        assertEquals(1, caseStatusRank("مؤجلة"))
        assertEquals(5, caseStatusRank("قيد المعاملة"))
        assertEquals(caseStatusOrder.size, caseStatusRank("غير معروفة"))
    }

    @Test
    fun storedKeysAreStableAndUnique() {
        assertEquals(CaseStatusKey.entries.size, CaseStatusKey.entries.map { it.key }.toSet().size)
        assertEquals(CaseSortKey.entries.size, CaseSortKey.entries.map { it.key }.toSet().size)
        assertEquals(ClientSortKey.entries.size, ClientSortKey.entries.map { it.key }.toSet().size)
        assertEquals(OfficeFileSortKey.entries.size, OfficeFileSortKey.entries.map { it.key }.toSet().size)
        assertEquals("تاريخ الإضافة", CaseSortKey.CREATED_AT.key)
        assertEquals(CaseSortKey.CREATED_AT.key, ClientSortKey.CREATED_AT.key)
    }

    @Test
    fun labelLookupFallsBackForUnknownKeys() {
        assertNotNull(stableKeyLabelRes("منظورة"))
        assertNotNull(stableKeyLabelRes("منظوره"))
        assertNotNull(stableKeyLabelRes("PENDING"))
        assertNotNull(stableKeyLabelRes(CaseStatusKey.ALL_KEY))
        assertNull(stableKeyLabelRes("مفتاح غير معروف"))
        assertTrue(CaseStatusKey.fromKey("تنفيذ") == CaseStatusKey.EXECUTION)
        assertTrue(CaseStatusKey.fromKey("منظوره") == CaseStatusKey.PENDING)
        assertTrue(CaseStatusKey.matches(CaseStatusKey.PENDING, "منظوره"))
        assertTrue(CaseStatusKey.matches(CaseStatusKey.POSTPONED, "مؤجله"))
    }
}
