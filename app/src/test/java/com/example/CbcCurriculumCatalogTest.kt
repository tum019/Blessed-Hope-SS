package com.example

import com.example.data.curriculum.CbcCurriculumCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CbcCurriculumCatalogTest {

    @Test
    fun `catalog covers all 15 compulsory cbc subjects with rich content quizzes and homework`() {
        val expectedSubjects = listOf(
            "English Language",
            "Mathematics",
            "Physics",
            "Chemistry",
            "Biology",
            "History & Political Education",
            "Geography",
            "CRE",
            "Entrepreneurship",
            "Agriculture",
            "Computer Studies",
            "Art and Design",
            "Luganda",
            "Kiswahili",
            "Physical Education"
        )

        assertEquals(15, CbcCurriculumCatalog.compulsorySubjects.size)
        expectedSubjects.forEach { subj ->
            assertTrue(
                "Missing compulsory CBC subject: $subj",
                CbcCurriculumCatalog.compulsorySubjects.contains(subj)
            )
        }

        val idRegex = Regex("^[a-zA-Z0-9_-]+$")
        assertEquals(15, CbcCurriculumCatalog.subjectPacks.size)

        CbcCurriculumCatalog.subjectPacks.forEach { pack ->
            assertTrue("Invalid resource ID: ${pack.resource.id}", idRegex.matches(pack.resource.id))
            assertTrue(
                "Study note for ${pack.subject} too short: ${pack.resource.content.length}",
                pack.resource.content.length >= 900
            )
            assertTrue(
                "Study note for ${pack.subject} exceeds Firestore rule length: ${pack.resource.content.length}",
                pack.resource.content.length <= 12000
            )

            assertTrue("Invalid quiz ID: ${pack.quizPack.quiz.id}", idRegex.matches(pack.quizPack.quiz.id))
            assertEquals("Expected 4 questions for ${pack.subject}", 4, pack.quizPack.questions.size)
            pack.quizPack.questions.forEach { q ->
                assertTrue(
                    "Invalid correctAnswer '${q.correctAnswer}' in ${pack.subject}",
                    q.correctAnswer in setOf("A", "B", "C", "D")
                )
                assertTrue(
                    q.optionA.isNotBlank() && q.optionB.isNotBlank() && q.optionC.isNotBlank() && q.optionD.isNotBlank()
                )
            }

            assertTrue("Invalid homework ID: ${pack.homework.id}", idRegex.matches(pack.homework.id))
            assertTrue(pack.homework.description.length >= 60)
        }
    }

    @Test
    fun `lookup helpers return bundled questions and null for unknown quiz`() {
        val questions = CbcCurriculumCatalog.getQuestionsForBundledQuiz("cbc_quiz_computer_studies")
        assertNotNull(questions)
        assertEquals(4, questions!!.size)

        val emptyLookup = CbcCurriculumCatalog.getQuestionsForBundledQuiz("non_existent_quiz")
        assertNull(emptyLookup)
    }
}
