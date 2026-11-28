package fi.vladi.valvontapoytakirja.cloud

import org.junit.Assert.*
import org.junit.Test

class SyncDecisionTest {
    @Test fun allHashCombinations() {
        for (l in listOf(null,"a","b","c"))
            for (r in listOf(null,"a","b","c"))
                for (b in listOf(null,"a","b","c")) {
                    val d = syncDecision(l,r,b)
                    when {
                        l == r -> assertEquals(SyncDecision.NONE,d)
                        l == null -> assertEquals(SyncDecision.DOWNLOAD,d)
                        r == null -> assertEquals(SyncDecision.UPLOAD,d)
                        l == b -> assertEquals(SyncDecision.DOWNLOAD,d)
                        r == b -> assertEquals(SyncDecision.UPLOAD,d)
                        else -> assertEquals(SyncDecision.CONFLICT,d)
                    }
                }
    }
    @Test fun twoDeviceEditCycle() {
        assertEquals(SyncDecision.UPLOAD,syncDecision("v1",null,null))
        assertEquals(SyncDecision.DOWNLOAD,syncDecision(null,"v1",null))
        assertEquals(SyncDecision.UPLOAD,syncDecision("v2","v1","v1"))
        assertEquals(SyncDecision.DOWNLOAD,syncDecision("v1","v2","v1"))
        assertEquals(SyncDecision.CONFLICT,syncDecision("v3","v4","v2"))
        assertEquals(SyncDecision.NONE,syncDecision("v4","v4","v4"))
        assertEquals(SyncDecision.UPLOAD,syncDecision("v4",null,"v4"))
    }
}
