package lt.setkus.pliuskis.feature.scan.carecard

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

class Story2CheckedAtFormatterTest {
    private val checkedAt = story2Millis("2026-12-19T12:00:00Z")

    @Test
    fun testStory2_sameDayShowsOnlyTheTime() {
        val formatter = story2Formatter(nowMillis = story2Millis("2026-12-19T18:00:00Z"))

        assertEquals("12:00", formatter.format(checkedAt))
    }

    @Test
    fun testStory2_anotherDayOfTheSameYearShowsDateAndTime() {
        val formatter = story2Formatter(nowMillis = story2Millis("2026-12-20T09:00:00Z"))

        assertEquals("Dec 19, 12:00", formatter.format(checkedAt))
    }

    @Test
    fun testStory2_anotherYearShowsDateWithYearAndNoTime() {
        val formatter = story2Formatter(nowMillis = story2Millis("2027-01-05T09:00:00Z"))

        assertEquals("Dec 19, 2026", formatter.format(checkedAt))
    }

    @Test
    fun testStory2_oneSecondAfterMidnightIsAnotherDay() {
        val formatter = story2Formatter(nowMillis = story2Millis("2026-12-20T00:00:01Z"))

        assertEquals("Dec 19, 12:00", formatter.format(checkedAt))
    }

    @Test
    fun testStory2_lastMinuteBeforeMidnightIsStillToday() {
        val formatter = story2Formatter(nowMillis = story2Millis("2026-12-19T23:59:59Z"))

        assertEquals("12:00", formatter.format(checkedAt))
    }

    @Test
    fun testStory2_newYearsDayShowsTheYearOfAnEarlierCheck() {
        val formatter = story2Formatter(nowMillis = story2Millis("2027-01-01T00:30:00Z"))

        assertEquals("Dec 31, 2026", formatter.format(story2Millis("2026-12-31T23:30:00Z")))
    }

    @Test
    fun testStory2_timeUsesTheGivenZone() {
        val formatter = story2Formatter(zone = ZoneId.of("Europe/Vilnius"))

        assertEquals("14:00", formatter.format(checkedAt))
    }

    @Test
    fun testStory2_sameDayIsDecidedInTheGivenZone() {
        val checkedLateInUtc = story2Millis("2026-12-19T23:30:00Z")
        val nowInVilnius = story2Millis("2026-12-20T10:00:00Z")
        val vilnius = story2Formatter(nowMillis = nowInVilnius, zone = ZoneId.of("Europe/Vilnius"))
        val utc = story2Formatter(nowMillis = nowInVilnius, zone = ZoneId.of("UTC"))

        assertEquals("01:30", vilnius.format(checkedLateInUtc))
        assertEquals("Dec 19, 23:30", utc.format(checkedLateInUtc))
    }

    @Test
    fun testStory2_clockIsTwentyFourHourInEveryLocale() {
        val formatter = story2Formatter(locale = Locale.US)

        assertEquals("15:00", formatter.format(story2Millis("2026-12-19T15:00:00Z")))
        assertEquals("00:05", formatter.format(story2Millis("2026-12-19T00:05:00Z")))
    }

    @Test
    fun testStory2_monthNameFollowsTheGivenLocale() {
        val formatter =
            story2Formatter(
                nowMillis = story2Millis("2026-12-20T09:00:00Z"),
                locale = Locale.GERMAN,
            )

        assertEquals("Dez. 19, 12:00", formatter.format(checkedAt))
    }
}
