package pt.upca.vendanzacare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.GuideQuizRules
import pt.upca.vendanzacare.models.GuideQuiz
import pt.upca.vendanzacare.models.QuizQuestion

class GuideQuizRulesTest {
    private val first = QuizQuestion("First?", listOf("A", "B"), 1, "Why B.")
    private val quiz = GuideQuiz("Review", listOf(first, first.copy(prompt = "Second?", correctIndex = 0)))

    @Test
    fun emptyAndPartialAnswersLeaveQuestionsOpen() {
        assertTrue(GuideQuizRules.isValid(quiz))
        assertEquals(0, GuideQuizRules.score(quiz, emptyList()))
        assertFalse(GuideQuizRules.isCompleted(quiz, emptyList()))
        assertEquals(1, GuideQuizRules.score(quiz, listOf(1)))
        assertFalse(GuideQuizRules.isCompleted(quiz, listOf(1)))
        assertEquals(1, GuideQuizRules.score(quiz, listOf(-1, 0)))
        assertFalse(GuideQuizRules.isCompleted(quiz, listOf(-1, 0)))
    }

    @Test
    fun completionCountsValidChoicesEvenWhenIncorrect() {
        assertTrue(GuideQuizRules.isCompleted(quiz, listOf(1, 0)))
        assertEquals(2, GuideQuizRules.score(quiz, listOf(1, 0)))
        assertTrue(GuideQuizRules.isCompleted(quiz, listOf(0, 1)))
        assertEquals(0, GuideQuizRules.score(quiz, listOf(0, 1)))
    }

    @Test
    fun outOfBoundsAndExtraAnswersCannotCompleteTheQuizOrInflateTheScore() {
        assertEquals(0, GuideQuizRules.score(quiz, listOf(-1, 2)))
        assertFalse(GuideQuizRules.isCompleted(quiz, listOf(1, 2)))
        assertFalse(GuideQuizRules.isCompleted(quiz, listOf(1, 0, 0)))
        assertEquals(2, GuideQuizRules.score(quiz, listOf(1, 0, 0)))
    }

    @Test
    fun rejectsMissingContentAmbiguousChoicesAndInvalidAnswerKeys() {
        val empty = quiz.copy(questions = emptyList())
        assertFalse(GuideQuizRules.isValid(empty))
        assertFalse(GuideQuizRules.isCompleted(empty, emptyList()))
        assertFalse(GuideQuizRules.isValid(quiz.copy(title = " ")))
        for (invalid in listOf(
            first.copy(prompt = ""), first.copy(explanation = " "),
            first.copy(options = listOf("A"), correctIndex = 0),
            first.copy(options = listOf("A", " ")), first.copy(options = listOf("A", " A ")),
            first.copy(correctIndex = -1), first.copy(correctIndex = 2),
        )) {
            val broken = quiz.copy(questions = listOf(invalid))
            assertFalse(GuideQuizRules.isValid(broken))
            assertFalse(GuideQuizRules.isCompleted(broken, listOf(0)))
            assertEquals(0, GuideQuizRules.score(broken, listOf(invalid.correctIndex)))
        }
    }
}
