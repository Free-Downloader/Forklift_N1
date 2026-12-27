package com.mihua.practice_question_app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.random.Random

data class ExamQuestionStats(
    val appearances: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val needsReview: Boolean = false,
    val skippedSinceWrong: Int = 0,
    val wrongWeightRemaining: Int = 0,
)

/** 模拟考试的全历史权重组卷、选项顺序与评分。 */
object Exam {
    const val PASS_SCORE = 70

    private const val WRONG_WEIGHT = 6
    private const val SKIPPED_WRONG_BONUS = 1.5
    private val PLAN = listOf("单选题" to 50, "判断题" to 30, "多选题" to 20)

    fun plan(): List<Pair<String, Int>> = PLAN

    /**
     * 每个题型独立加权并无重复抽样。累计出现次数低于题型平均值时提高均衡权重；
     * 普通题按累计正确率降权，错题每次答对抵消 1 点额外权重，漏抽场次继续增加权重。
     */
    fun buildPaper(
        questions: List<Question>,
        random: Random = Random.Default,
        records: List<ExamRecord> = emptyList(),
    ): List<Question> {
        val weights = questionWeights(questions, records)
        return PLAN.flatMap { (type, count) ->
            weightedSample(questions.filter { it.type == type }, count, weights, random)
        }
    }

    /** 汇总全部考试记录；错题 6 点加权由后续答对逐次抵消，再次答错会重置为 6 点。 */
    fun questionStats(
        questions: List<Question>,
        records: List<ExamRecord>,
    ): Map<Int, ExamQuestionStats> {
        data class MutableStats(
            var appearances: Int = 0,
            var correctCount: Int = 0,
            var wrongCount: Int = 0,
            var skippedSinceWrong: Int = 0,
            var wrongWeightRemaining: Int = 0,
        )

        val stats = questions.associate { it.number to MutableStats() }
        records.sortedWith(
            compareBy<ExamRecord> { it.session.submittedAt }
                .thenBy { it.session.startedAt }
                .thenBy { it.session.id },
        ).forEach { record ->
            val paperNumbers = record.session.numbers.toSet()
            questions.forEach { question ->
                val current = stats.getValue(question.number)
                if (question.number !in paperNumbers) {
                    if (current.wrongWeightRemaining > 0) current.skippedSinceWrong++
                    return@forEach
                }
                current.appearances++
                if (isCorrect(question, record.session.selections[question.number].orEmpty())) {
                    current.correctCount++
                    if (current.wrongWeightRemaining > 0) current.wrongWeightRemaining--
                    current.skippedSinceWrong = 0
                } else {
                    current.wrongCount++
                    current.wrongWeightRemaining = WRONG_WEIGHT
                    current.skippedSinceWrong = 0
                }
            }
        }
        return stats.mapValues { (_, value) ->
            ExamQuestionStats(
                appearances = value.appearances,
                correctCount = value.correctCount,
                wrongCount = value.wrongCount,
                needsReview = value.wrongWeightRemaining > 0,
                skippedSinceWrong = value.skippedSinceWrong,
                wrongWeightRemaining = value.wrongWeightRemaining,
            )
        }
    }

    fun questionWeights(questions: List<Question>, records: List<ExamRecord>): Map<Int, Double> {
        val stats = questionStats(questions, records)
        val averageByType = questions.groupBy { it.type }.mapValues { (_, typedQuestions) ->
            if (typedQuestions.isEmpty()) {
                0.0
            } else {
                typedQuestions.sumOf { stats.getValue(it.number).appearances }.toDouble() / typedQuestions.size
            }
        }
        return questions.associate { question ->
            val current = stats.getValue(question.number)
            val belowAverage = (averageByType[question.type] ?: 0.0) - current.appearances
            val catchUp = 1.0 + belowAverage.coerceAtLeast(0.0)
            val balanceWeight = catchUp * catchUp
            val correctRatio = if (current.appearances == 0) {
                0.0
            } else {
                current.correctCount.toDouble() / current.appearances
            }
            val outcomeWeight = if (current.needsReview) {
                current.wrongWeightRemaining + SKIPPED_WRONG_BONUS * current.skippedSinceWrong
            } else {
                // 累计正确率越高，权重越低；最低保留一半基础权重。
                1.0 - 0.5 * correctRatio
            }
            question.number to balanceWeight * outcomeWeight
        }
    }

    private fun weightedSample(
        questions: List<Question>,
        count: Int,
        weights: Map<Int, Double>,
        random: Random,
    ): List<Question> {
        val remaining = questions.toMutableList()
        return buildList {
            repeat(minOf(count, remaining.size)) {
                var target = random.nextDouble() * remaining.sumOf { weights[it.number] ?: 1.0 }
                var selectedIndex = remaining.lastIndex
                for (position in remaining.indices) {
                    target -= (weights[remaining[position].number] ?: 1.0).coerceAtLeast(0.0001)
                    if (target < 0) {
                        selectedIndex = position
                        break
                    }
                }
                add(remaining.removeAt(selectedIndex))
            }
        }
    }

    fun createSession(
        questions: List<Question>,
        records: List<ExamRecord> = emptyList(),
        random: Random = Random.Default,
        startedAt: Long = System.currentTimeMillis(),
    ): ExamSession {
        val paper = buildPaper(questions, random, records)
        return ExamSession(
            id = UUID.randomUUID().toString(),
            startedAt = startedAt,
            numbers = paper.map { it.number },
            optionOrders = paper.associate { question ->
                val options = if (question.isJudgment) {
                    question.displayOptions
                } else {
                    question.displayOptions.shuffled(random)
                }
                question.number to options.map { it.key }
            },
        )
    }

    /** 按本场考试保存的顺序展示选项，旧数据没有顺序时沿用题库顺序。 */
    fun orderedOptions(question: Question, session: ExamSession): List<QuestionOption> {
        val options = question.displayOptions
        val ordered = session.optionOrders[question.number].orEmpty().mapNotNull { key ->
            options.firstOrNull { it.key == key }
        }
        return ordered + options.filter { option -> ordered.none { it.key == option.key } }
    }

    /** 兼容历史乱序试卷的选项标注，作答和评分始终使用原选项 key。 */
    fun displayKey(question: Question, position: Int, option: QuestionOption): String =
        if (question.isJudgment || position !in 0..25) option.key else ('A' + position).toString()

    fun displayAnswer(question: Question, keys: Set<String>, session: ExamSession): String =
        displayAnswer(question, keys, orderedOptions(question, session))

    fun displayOriginalAnswer(question: Question, keys: Set<String>): String =
        displayAnswer(question, keys, question.displayOptions)

    private fun displayAnswer(
        question: Question,
        keys: Set<String>,
        options: List<QuestionOption>,
    ): String = options.mapIndexedNotNull { position, option ->
        if (option.key in keys) displayKey(question, position, option) else null
    }.joinToString("").ifEmpty { "未作答" }

    /** 多选题少选、错选都不给分，只有与标准答案完全一致才得分。 */
    fun isCorrect(question: Question, selected: Set<String>): Boolean =
        selected.isNotEmpty() && selected == question.correctKeys

    fun score(questions: List<Question>, selections: Map<Int, Set<String>>): Int =
        questions.count { isCorrect(it, selections[it.number].orEmpty()) }
}

/** 一次考试的完整作答与选项顺序，保存为 JSON 以便重建试卷和回顾。 */
data class ExamSession(
    val numbers: List<Int>,
    val selections: Map<Int, Set<String>> = emptyMap(),
    val submitted: Boolean = false,
    val id: String = "",
    val startedAt: Long = 0L,
    val submittedAt: Long = 0L,
    val optionOrders: Map<Int, List<String>> = emptyMap(),
) {
    val isComplete: Boolean
        get() = numbers.isNotEmpty() && numbers.all { !selections[it].isNullOrEmpty() }

    val answeredCount: Int
        get() = numbers.count { !selections[it].isNullOrEmpty() }

    fun withSelection(number: Int, keys: Set<String>): ExamSession = copy(
        selections = if (keys.isEmpty()) selections - number else selections + (number to keys),
    )

    fun toJson(): String = JSONObject().apply {
        put("id", id)
        put("startedAt", startedAt)
        put("submittedAt", submittedAt)
        put("numbers", JSONArray(numbers))
        put("submitted", submitted)
        put("selections", JSONObject().apply {
            selections.forEach { (number, keys) -> put(number.toString(), JSONArray(keys.sorted())) }
        })
        put("optionOrders", JSONObject().apply {
            optionOrders.forEach { (number, keys) -> put(number.toString(), JSONArray(keys)) }
        })
    }.toString()

    companion object {
        fun fromJson(text: String): ExamSession {
            val json = JSONObject(text)
            val numbers = json.optJSONArray("numbers") ?: JSONArray()
            val selectionsJson = json.optJSONObject("selections")
            val optionOrdersJson = json.optJSONObject("optionOrders")
            val startedAt = json.optLong("startedAt", 0L)
            return ExamSession(
                id = json.optString("id").ifEmpty { "legacy-$startedAt-${numbers.toString().hashCode()}" },
                startedAt = startedAt,
                submittedAt = json.optLong("submittedAt", 0L),
                numbers = List(numbers.length()) { numbers.getInt(it) },
                selections = buildMap {
                    selectionsJson?.keys()?.forEach { key ->
                        val number = key.toIntOrNull() ?: return@forEach
                        put(number, selectionsJson.optJSONArray(key).toStringSet())
                    }
                },
                submitted = json.optBoolean("submitted", false),
                optionOrders = buildMap {
                    optionOrdersJson?.keys()?.forEach { key ->
                        val number = key.toIntOrNull() ?: return@forEach
                        val array = optionOrdersJson.optJSONArray(key)
                        put(number, List(array?.length() ?: 0) { array?.getString(it).orEmpty() })
                    }
                },
            )
        }
    }
}

/** 仅完整作答并交卷的考试会生成此记录。 */
data class ExamRecord(
    val session: ExamSession,
    val score: Int,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("score", score)
        .put("session", JSONObject(session.toJson()))

    companion object {
        fun fromJson(json: JSONObject): ExamRecord? = runCatching {
            ExamRecord(
                session = ExamSession.fromJson(json.getJSONObject("session").toString()),
                score = json.getInt("score"),
            )
        }.getOrNull()
    }
}
