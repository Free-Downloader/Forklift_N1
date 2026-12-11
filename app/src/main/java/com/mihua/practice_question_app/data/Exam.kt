package com.mihua.practice_question_app.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/** 模拟考试的组卷规则与评分。 */
object Exam {
    const val PASS_SCORE = 70

    private val PLAN = listOf("单选题" to 50, "判断题" to 30, "多选题" to 20)

    fun plan(): List<Pair<String, Int>> = PLAN

    fun buildPaper(questions: List<Question>, random: Random = Random.Default): List<Question> =
        PLAN.flatMap { (type, count) ->
            questions.filter { it.type == type }.shuffled(random).take(count)
        }

    /** 多选题少选、错选都不给分，只有与标准答案完全一致才得分。 */
    fun isCorrect(question: Question, selected: Set<String>): Boolean =
        selected.isNotEmpty() && selected == question.correctKeys

    fun score(questions: List<Question>, selections: Map<Int, Set<String>>): Int =
        questions.count { isCorrect(it, selections[it.number].orEmpty()) }
}

/** 一次考试的作答状态，保存为 JSON 以便进程重建后继续。 */
data class ExamSession(
    val numbers: List<Int>,
    val selections: Map<Int, Set<String>> = emptyMap(),
    val submitted: Boolean = false,
) {
    fun withSelection(number: Int, keys: Set<String>): ExamSession =
        copy(selections = selections + (number to keys))

    fun toJson(): String = JSONObject().apply {
        put("numbers", JSONArray(numbers))
        put("submitted", submitted)
        put("selections", JSONObject().apply {
            selections.forEach { (number, keys) -> put(number.toString(), JSONArray(keys.sorted())) }
        })
    }.toString()

    companion object {
        fun fromJson(text: String): ExamSession {
            val json = JSONObject(text)
            val numbers = json.optJSONArray("numbers") ?: JSONArray()
            val selectionsJson = json.optJSONObject("selections")
            return ExamSession(
                numbers = List(numbers.length()) { numbers.getInt(it) },
                selections = buildMap {
                    selectionsJson?.keys()?.forEach { key ->
                        val number = key.toIntOrNull() ?: return@forEach
                        put(number, selectionsJson.optJSONArray(key).toStringSet())
                    }
                },
                submitted = json.optBoolean("submitted", false),
            )
        }
    }
}
