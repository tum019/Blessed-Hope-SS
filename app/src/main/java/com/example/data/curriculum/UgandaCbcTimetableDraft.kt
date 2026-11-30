package com.example.data.curriculum

import com.example.data.model.BHSS_SCHOOL_CODE
import com.example.data.model.CloudTimetableSlot
import com.example.data.model.DirectoryEntry
import com.example.data.model.effectiveClasses
import com.example.data.model.effectiveSubjects

object UgandaCbcTimetableDraft {

    val WEEKDAYS: List<String> = listOf(
        "Monday",
        "Tuesday",
        "Wednesday",
        "Thursday",
        "Friday"
    )

    val DEFAULT_SLOTS: List<Pair<String, String>> = listOf(
        "07:45" to "08:00",
        "08:00" to "08:40",
        "08:40" to "09:20",
        "09:20" to "10:00",
        "10:00" to "10:30",
        "10:30" to "11:10",
        "11:10" to "11:50",
        "11:50" to "12:30",
        "12:30" to "13:40",
        "13:40" to "14:20",
        "14:20" to "15:00",
        "15:00" to "16:00"
    )

    val SLOT_TYPES: List<String> = listOf(
        "LESSON",
        "PRACTICAL",
        "BREAK",
        "LUNCH",
        "ASSEMBLY",
        "CO_CURRICULAR"
    )

    fun dayOrderFor(dayOfWeek: String): Int = when (dayOfWeek.trim().lowercase()) {
        "monday", "mon" -> 1
        "tuesday", "tue" -> 2
        "wednesday", "wed" -> 3
        "thursday", "thu" -> 4
        "friday", "fri" -> 5
        "saturday", "sat" -> 6
        else -> 7
    }

    private data class PeriodTemplate(
        val startTime: String,
        val endTime: String,
        val periodLabel: String,
        val subject: String,
        val room: String,
        val slotType: String
    )

    /**
     * Generates an authentic Uganda NCDC Lower-Secondary CBC (S.1–S.4) or UACE Upper-Secondary (S.5–S.6)
     * Monday–Friday school timetable with 40-minute single periods, 80-minute Science/Practical/Project blocks,
     * Morning Assembly, Break, Lunch, and Co-curricular Games/Clubs.
     */
    fun buildStandardUgandaCbcTimetable(
        grade: String,
        teachers: List<DirectoryEntry> = emptyList(),
        updatedByUid: String = ""
    ): List<CloudTimetableSlot> {
        val normalizedGrade = grade.trim().ifBlank { "Senior 4" }
        val isUpperSecondary = normalizedGrade.equals("Senior 5", ignoreCase = true) ||
            normalizedGrade.equals("Senior 6", ignoreCase = true)

        fun resolveTeacher(subject: String): String {
            val activeTeachers = teachers.filter {
                it.role.equals("TEACHER", ignoreCase = true) && !it.isBlocked
            }
            val exactBoth = activeTeachers.firstOrNull { t ->
                t.effectiveSubjects().any { it.equals(subject, ignoreCase = true) } &&
                    (t.effectiveClasses().isEmpty() || t.effectiveClasses().any { it.equals(normalizedGrade, ignoreCase = true) })
            }
            if (exactBoth != null) return exactBoth.displayName
            val subjectOnly = activeTeachers.firstOrNull { t ->
                t.effectiveSubjects().any { it.equals(subject, ignoreCase = true) }
            }
            return subjectOnly?.displayName ?: "BHSS Faculty"
        }

        val weeklyTemplates: Map<String, List<PeriodTemplate>> = if (isUpperSecondary) {
            upperSecondarySchedule()
        } else {
            lowerSecondaryCbcSchedule(normalizedGrade)
        }

        val gradeSlug = normalizedGrade.lowercase().replace(Regex("[^a-z0-9]+"), "_")
        val result = mutableListOf<CloudTimetableSlot>()
        WEEKDAYS.forEach { day ->
            val order = dayOrderFor(day)
            val periods = weeklyTemplates[day].orEmpty()
            periods.forEachIndexed { idx, p ->
                val daySlug = day.take(3).lowercase()
                val slotId = "tt_${gradeSlug}_${daySlug}_${idx + 1}"
                val teacherName = when (p.slotType) {
                    "BREAK", "LUNCH" -> "All Campus"
                    "ASSEMBLY" -> "Headteacher / Duty Teacher"
                    "CO_CURRICULAR" -> "Games & Club Patrons"
                    else -> resolveTeacher(p.subject)
                }
                result += CloudTimetableSlot(
                    id = slotId,
                    grade = normalizedGrade,
                    dayOfWeek = day,
                    dayOrder = order,
                    startTime = p.startTime,
                    endTime = p.endTime,
                    periodLabel = p.periodLabel,
                    subject = p.subject,
                    teacherName = teacherName,
                    room = p.room,
                    slotType = p.slotType,
                    schoolCode = BHSS_SCHOOL_CODE,
                    updatedByUid = updatedByUid
                )
            }
        }
        return result
    }

    private fun lowerSecondaryCbcSchedule(grade: String): Map<String, List<PeriodTemplate>> {
        val room = "$grade Classroom"
        return mapOf(
            "Monday" to listOf(
                PeriodTemplate("07:45", "08:00", "Assembly", "Morning Assembly & Briefing", "Main Quadrangle", "ASSEMBLY"),
                PeriodTemplate("08:00", "08:40", "Lesson 1", "Mathematics", room, "LESSON"),
                PeriodTemplate("08:40", "09:20", "Lesson 2", "English Language", room, "LESSON"),
                PeriodTemplate("09:20", "10:00", "Lesson 3", "Physics", room, "LESSON"),
                PeriodTemplate("10:00", "10:30", "Break", "Morning Tea Break", "Campus Grounds", "BREAK"),
                PeriodTemplate("10:30", "11:50", "Lessons 4–5 (Double)", "Biology Practical & Lab", "Science Lab 1", "PRACTICAL"),
                PeriodTemplate("11:50", "12:30", "Lesson 6", "History & Political Education", room, "LESSON"),
                PeriodTemplate("12:30", "13:40", "Lunch", "Lunch & Midday Rest", "Dining Hall", "LUNCH"),
                PeriodTemplate("13:40", "14:20", "Lesson 7", "Geography", room, "LESSON"),
                PeriodTemplate("14:20", "15:00", "Lesson 8", "Luganda", room, "LESSON"),
                PeriodTemplate("15:00", "16:00", "Co-Curricular", "CBC Club Projects & MDD", "Main Hall", "CO_CURRICULAR")
            ),
            "Tuesday" to listOf(
                PeriodTemplate("08:00", "08:40", "Lesson 1", "English Language", room, "LESSON"),
                PeriodTemplate("08:40", "10:00", "Lessons 2–3 (Double)", "Chemistry Practical & Theory", "Science Lab 2", "PRACTICAL"),
                PeriodTemplate("10:00", "10:30", "Break", "Morning Tea Break", "Campus Grounds", "BREAK"),
                PeriodTemplate("10:30", "11:10", "Lesson 4", "Mathematics", room, "LESSON"),
                PeriodTemplate("11:10", "11:50", "Lesson 5", "CRE", room, "LESSON"),
                PeriodTemplate("11:50", "12:30", "Lesson 6", "Entrepreneurship", room, "LESSON"),
                PeriodTemplate("12:30", "13:40", "Lunch", "Lunch & Midday Rest", "Dining Hall", "LUNCH"),
                PeriodTemplate("13:40", "15:00", "Lessons 7–8 (Double)", "Computer Studies (ICT Lab)", "ICT Lab", "PRACTICAL"),
                PeriodTemplate("15:00", "16:00", "Co-Curricular", "Sports, Athletics & Games", "School Pitch", "CO_CURRICULAR")
            ),
            "Wednesday" to listOf(
                PeriodTemplate("08:00", "08:40", "Lesson 1", "Mathematics", room, "LESSON"),
                PeriodTemplate("08:40", "09:20", "Lesson 2", "Geography", room, "LESSON"),
                PeriodTemplate("09:20", "10:00", "Lesson 3", "Kiswahili", room, "LESSON"),
                PeriodTemplate("10:00", "10:30", "Break", "Morning Tea Break", "Campus Grounds", "BREAK"),
                PeriodTemplate("10:30", "11:50", "Lessons 4–5 (Double)", "Physics Practical & Mechanics", "Science Lab 1", "PRACTICAL"),
                PeriodTemplate("11:50", "12:30", "Lesson 6", "Biology", room, "LESSON"),
                PeriodTemplate("12:30", "13:40", "Lunch", "Lunch & Midday Rest", "Dining Hall", "LUNCH"),
                PeriodTemplate("13:40", "15:00", "Lessons 7–8 (Double)", "Agriculture Field Practical", "School Demo Farm", "PRACTICAL"),
                PeriodTemplate("15:00", "16:00", "Co-Curricular", "Library Reading & Debate Society", "School Library", "CO_CURRICULAR")
            ),
            "Thursday" to listOf(
                PeriodTemplate("08:00", "08:40", "Lesson 1", "Chemistry", room, "LESSON"),
                PeriodTemplate("08:40", "09:20", "Lesson 2", "English Language", room, "LESSON"),
                PeriodTemplate("09:20", "10:00", "Lesson 3", "Mathematics", room, "LESSON"),
                PeriodTemplate("10:00", "10:30", "Break", "Morning Tea Break", "Campus Grounds", "BREAK"),
                PeriodTemplate("10:30", "11:10", "Lesson 4", "History & Political Education", room, "LESSON"),
                PeriodTemplate("11:10", "11:50", "Lesson 5", "Entrepreneurship", room, "LESSON"),
                PeriodTemplate("11:50", "12:30", "Lesson 6", "CRE", room, "LESSON"),
                PeriodTemplate("12:30", "13:40", "Lunch", "Lunch & Midday Rest", "Dining Hall", "LUNCH"),
                PeriodTemplate("13:40", "15:00", "Lessons 7–8 (Double)", "Art and Design Studio", "Art Studio", "PRACTICAL"),
                PeriodTemplate("15:00", "16:00", "Co-Curricular", "Physical Education & Football/Netball", "School Pitch", "CO_CURRICULAR")
            ),
            "Friday" to listOf(
                PeriodTemplate("07:45", "08:00", "Assembly", "Chapel / Values & CBC Review", "Main Quadrangle", "ASSEMBLY"),
                PeriodTemplate("08:00", "08:40", "Lesson 1", "Biology", room, "LESSON"),
                PeriodTemplate("08:40", "09:20", "Lesson 2", "Physics", room, "LESSON"),
                PeriodTemplate("09:20", "10:00", "Lesson 3", "English Language", room, "LESSON"),
                PeriodTemplate("10:00", "10:30", "Break", "Morning Tea Break", "Campus Grounds", "BREAK"),
                PeriodTemplate("10:30", "11:10", "Lesson 4", "Luganda", room, "LESSON"),
                PeriodTemplate("11:10", "11:50", "Lesson 5", "Kiswahili", room, "LESSON"),
                PeriodTemplate("11:50", "12:30", "Lesson 6", "Mathematics", room, "LESSON"),
                PeriodTemplate("12:30", "13:40", "Lunch", "Lunch & Midday Rest", "Dining Hall", "LUNCH"),
                PeriodTemplate("13:40", "15:00", "Lessons 7–8 (Double)", "CBC Integration Project Lab", room, "PRACTICAL"),
                PeriodTemplate("15:00", "16:00", "Co-Curricular", "Physical Education & Weekly House Cleaning", "Campus Grounds", "CO_CURRICULAR")
            )
        )
    }

    private fun upperSecondarySchedule(): Map<String, List<PeriodTemplate>> {
        val room = "A-Level Lecture Room"
        return mapOf(
            "Monday" to listOf(
                PeriodTemplate("07:45", "08:00", "Assembly", "Morning Assembly & Career Guidance", "Main Quadrangle", "ASSEMBLY"),
                PeriodTemplate("08:00", "09:20", "Lessons 1–2 (Double)", "Mathematics / History (Principals)", room, "LESSON"),
                PeriodTemplate("09:20", "10:00", "Lesson 3", "General Paper", room, "LESSON"),
                PeriodTemplate("10:00", "10:30", "Break", "Morning Tea Break", "Campus Grounds", "BREAK"),
                PeriodTemplate("10:30", "11:50", "Lessons 4–5 (Double)", "Physics / Economics (Principals)", room, "LESSON"),
                PeriodTemplate("11:50", "12:30", "Lesson 6", "Entrepreneurship", room, "LESSON"),
                PeriodTemplate("12:30", "13:40", "Lunch", "Lunch & Midday Rest", "Dining Hall", "LUNCH"),
                PeriodTemplate("13:40", "15:00", "Lessons 7–8 (Double)", "Chemistry Practical / Biology Lab", "Science Lab 1", "PRACTICAL"),
                PeriodTemplate("15:00", "16:00", "Co-Curricular", "Academic Seminar & Prep", "School Library", "CO_CURRICULAR")
            ),
            "Tuesday" to listOf(
                PeriodTemplate("08:00", "09:20", "Lessons 1–2 (Double)", "Biology / Geography (Principals)", room, "LESSON"),
                PeriodTemplate("09:20", "10:00", "Lesson 3", "Computer Studies (Sub-ICT)", "ICT Lab", "PRACTICAL"),
                PeriodTemplate("10:00", "10:30", "Break", "Morning Tea Break", "Campus Grounds", "BREAK"),
                PeriodTemplate("10:30", "11:50", "Lessons 4–5 (Double)", "Chemistry / CRE (Principals)", room, "LESSON"),
                PeriodTemplate("11:50", "12:30", "Lesson 6", "Mathematics (Principal / Sub-Math)", room, "LESSON"),
                PeriodTemplate("12:30", "13:40", "Lunch", "Lunch & Midday Rest", "Dining Hall", "LUNCH"),
                PeriodTemplate("13:40", "15:00", "Lessons 7–8 (Double)", "Physics Practical Workshop", "Science Lab 2", "PRACTICAL"),
                PeriodTemplate("15:00", "16:00", "Co-Curricular", "Sports, Athletics & Games", "School Pitch", "CO_CURRICULAR")
            ),
            "Wednesday" to listOf(
                PeriodTemplate("08:00", "09:20", "Lessons 1–2 (Double)", "Physics / Entrepreneurship (Principals)", room, "LESSON"),
                PeriodTemplate("09:20", "10:00", "Lesson 3", "General Paper", room, "LESSON"),
                PeriodTemplate("10:00", "10:30", "Break", "Morning Tea Break", "Campus Grounds", "BREAK"),
                PeriodTemplate("10:30", "11:50", "Lessons 4–5 (Double)", "Biology Practical / Agriculture Field", "Science Lab 1", "PRACTICAL"),
                PeriodTemplate("11:50", "12:30", "Lesson 6", "Luganda / Literature", room, "LESSON"),
                PeriodTemplate("12:30", "13:40", "Lunch", "Lunch & Midday Rest", "Dining Hall", "LUNCH"),
                PeriodTemplate("13:40", "15:00", "Lessons 7–8 (Double)", "Mathematics / Economics Tutorial", room, "LESSON"),
                PeriodTemplate("15:00", "16:00", "Co-Curricular", "Debate Society & UACE Past Paper Clinic", "Main Hall", "CO_CURRICULAR")
            ),
            "Thursday" to listOf(
                PeriodTemplate("08:00", "09:20", "Lessons 1–2 (Double)", "Chemistry / History (Principals)", room, "LESSON"),
                PeriodTemplate("09:20", "10:00", "Lesson 3", "Computer Studies (Sub-ICT)", "ICT Lab", "PRACTICAL"),
                PeriodTemplate("10:00", "10:30", "Break", "Morning Tea Break", "Campus Grounds", "BREAK"),
                PeriodTemplate("10:30", "11:50", "Lessons 4–5 (Double)", "Mathematics / Geography (Principals)", room, "LESSON"),
                PeriodTemplate("11:50", "12:30", "Lesson 6", "CRE / Political Education", room, "LESSON"),
                PeriodTemplate("12:30", "13:40", "Lunch", "Lunch & Midday Rest", "Dining Hall", "LUNCH"),
                PeriodTemplate("13:40", "15:00", "Lessons 7–8 (Double)", "Chemistry / Agriculture Practical", "Science Lab 2", "PRACTICAL"),
                PeriodTemplate("15:00", "16:00", "Co-Curricular", "Physical Education & Clubs", "School Pitch", "CO_CURRICULAR")
            ),
            "Friday" to listOf(
                PeriodTemplate("07:45", "08:00", "Assembly", "Chapel & Weekly Assessment Briefing", "Main Quadrangle", "ASSEMBLY"),
                PeriodTemplate("08:00", "09:20", "Lessons 1–2 (Double)", "General Paper & Essay Seminar", room, "LESSON"),
                PeriodTemplate("09:20", "10:00", "Lesson 3", "Biology / Economics", room, "LESSON"),
                PeriodTemplate("10:00", "10:30", "Break", "Morning Tea Break", "Campus Grounds", "BREAK"),
                PeriodTemplate("10:30", "11:50", "Lessons 4–5 (Double)", "Physics / Entrepreneurship", room, "LESSON"),
                PeriodTemplate("11:50", "12:30", "Lesson 6", "Agriculture / Art and Design", room, "LESSON"),
                PeriodTemplate("12:30", "13:40", "Lunch", "Lunch & Midday Rest", "Dining Hall", "LUNCH"),
                PeriodTemplate("13:40", "15:00", "Lessons 7–8 (Double)", "Weekly UACE Timed Assessment", "Main Hall", "PRACTICAL"),
                PeriodTemplate("15:00", "16:00", "Co-Curricular", "Guided Library Research & Cleanup", "School Library", "CO_CURRICULAR")
            )
        )
    }
}
