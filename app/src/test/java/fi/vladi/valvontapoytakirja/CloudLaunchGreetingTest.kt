package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.AppLanguage
import org.junit.Assert.*
import org.junit.Test

class CloudLaunchGreetingTest {
    @Test fun firstLaunchAndRecreationDoNotStartANewTimer() {
        assertEquals(0L, CloudLaunchGreeting.deadline(false, false, 1_000L))
        assertEquals(0L, CloudLaunchGreeting.deadline(true, true, 1_000L))
        val deadline = CloudLaunchGreeting.deadline(true, false, 1_000L)
        assertEquals(3_500L, deadline)
        assertEquals(2_500L, CloudLaunchGreeting.remaining(deadline, 1_000L))
        assertEquals(1_000L, CloudLaunchGreeting.remaining(deadline, 2_500L))
        assertEquals(0L, CloudLaunchGreeting.remaining(deadline, 3_500L))
        assertEquals(0L, CloudLaunchGreeting.remaining(deadline, 4_000L))
    }

    @Test fun usesLocalDayPartAndOnlyAnUnambiguousName() {
        assertEquals("Влад", CloudLaunchGreeting.firstName("  Влад Вастсенко ", listOf("Alex")))
        assertEquals("Vlad", CloudLaunchGreeting.firstName("", listOf("Vlad Vastsenko")))
        assertEquals("", CloudLaunchGreeting.firstName("", listOf("Vlad", "Alex")))
        assertEquals("", CloudLaunchGreeting.firstName("", emptyList()))
        assertEquals("Добрый вечер, Влад", CloudLaunchGreeting.message("ru", 18, "Влад"))
        assertEquals("Good evening", CloudLaunchGreeting.message("en", 4, ""))
        assertEquals("Good morning", CloudLaunchGreeting.message("en", 5, ""))
        assertEquals("Good morning", CloudLaunchGreeting.message("en", 11, ""))
        assertEquals("Good afternoon", CloudLaunchGreeting.message("en", 12, ""))
        assertEquals("Good afternoon", CloudLaunchGreeting.message("en", 17, ""))
        assertEquals("Good evening", CloudLaunchGreeting.message("en", 18, ""))
    }

    @Test fun coversCurrentAndPlannedLocales() {
        assertTrue(CloudLaunchGreeting.languageCodes.containsAll(AppLanguage.supported))
        assertEquals(25, CloudLaunchGreeting.languageCodes.size)
        CloudLaunchGreeting.languageCodes.forEach { locale ->
            listOf(6, 12, 19).forEach { hour ->
                assertFalse(CloudLaunchGreeting.message(locale, hour, "").isBlank())
                assertTrue(CloudLaunchGreeting.message(locale, hour, "Test").endsWith(", Test"))
            }
        }
        assertEquals("Goedemorgen", CloudLaunchGreeting.message("nl", 8, ""))
    }
}
