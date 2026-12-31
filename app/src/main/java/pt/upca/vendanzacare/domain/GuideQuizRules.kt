package pt.upca.vendanzacare.domain

import pt.upca.vendanzacare.models.GuideQuiz

/** Answers use zero-based option indices in question order. Missing or invalid choices are unanswered. */
object GuideQuizRules {
    fun isValid(quiz: GuideQuiz): Boolean =
        quiz.title.isNotBlank() && quiz.questions.isNotEmpty() && quiz.questions.all { question ->
            val options = question.options.map(String::trim)
            question.prompt.isNotBlank() && question.explanation.isNotBlank() &&
                options.size >= 2 && options.none(String::isBlank) &&
                options.distinct().size == options.size && question.correctIndex in options.indices
        }

    fun score(quiz: GuideQuiz, answers: List<Int>): Int =
        if (!isValid(quiz)) 0 else quiz.questions.indices.count { index ->
            answers.getOrNull(index) == quiz.questions[index].correctIndex
        }

    fun isCompleted(quiz: GuideQuiz, answers: List<Int>): Boolean =
        isValid(quiz) && answers.size == quiz.questions.size &&
            quiz.questions.indices.all { answers[it] in quiz.questions[it].options.indices }
}
