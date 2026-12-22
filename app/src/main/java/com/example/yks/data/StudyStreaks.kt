package com.example.yks.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Default YKS exam date (June 20 of the next upcoming June cycle). */
fun defaultYksDate(today: LocalDate = LocalDate.now()): LocalDate {
    val thisYear = LocalDate.of(today.year, 6, 20)
    return if (!today.isAfter(thisYear)) thisYear else thisYear.plusYears(1)
}

/** Days remaining until [targetDate]; returns 0 when on or past the exam date. */
fun daysUntilYks(targetDate: LocalDate, today: LocalDate = LocalDate.now()): Long =
    ChronoUnit.DAYS.between(today, targetDate).coerceAtLeast(0L)

/**
 * Consecutive active days ending on [today] (or yesterday if [today] has no activity yet).
 * A day counts as active if it has any recorded study time or solved questions > 0.
 */
fun studyStreakDays(
    sessions: List<StudySession>,
    solved: List<SolvedQuestion>,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault()
): Int {
    val activeDays = HashSet<LocalDate>()
    sessions.forEach { s ->
        if (s.endMs > s.startMs) {
            activeDays.add(Instant.ofEpochMilli(s.startMs).atZone(zone).toLocalDate())
        }
    }
    solved.forEach { q ->
        if (q.count > 0) activeDays.add(LocalDate.ofEpochDay(q.day))
    }
    if (activeDays.isEmpty()) return 0

    var cursor = when {
        today in activeDays -> today
        today.minusDays(1) in activeDays -> today.minusDays(1)
        else -> return 0
    }
    var streak = 0
    while (cursor in activeDays) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return streak
}
