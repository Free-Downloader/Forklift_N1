package com.mihua.practice_question_app.data

import org.json.JSONArray
import org.json.JSONObject

/** 一个可作为集合参与筛选的题目来源。 */
data class QuestionSetRef(
    val kind: String,
    val tagId: String? = null,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("kind", kind)
        .apply { if (tagId != null) put("tagId", tagId) }

    companion object {
        const val ALL = "all"
        const val UNTAGGED = "untagged"
        const val TAG = "tag"

        fun all() = QuestionSetRef(ALL)
        fun untagged() = QuestionSetRef(UNTAGGED)
        fun tag(id: String) = QuestionSetRef(TAG, id)

        fun fromJson(json: JSONObject?, validTagIds: Set<String>): QuestionSetRef? {
            json ?: return null
            return when (json.optString("kind")) {
                ALL -> all()
                UNTAGGED -> untagged()
                TAG -> json.optString("tagId")
                    .takeIf(validTagIds::contains)
                    ?.let(::tag)
                else -> null
            }
        }
    }
}

/**
 * 集合表达式中的一项。operator 表示本项与前一项结果的运算，第一项忽略它。
 * 取补集时使用 universe - set，因此可以表示“在某个标签范围内排除另一个标签”。
 */
data class QuestionSetTerm(
    val set: QuestionSetRef = QuestionSetRef.all(),
    val operator: String = UNION,
    val complement: Boolean = false,
    val universe: QuestionSetRef = QuestionSetRef.all(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("set", set.toJson())
        .put("operator", operator)
        .put("complement", complement)
        .put("universe", universe.toJson())

    companion object {
        const val UNION = "union"
        const val INTERSECT = "intersect"

        fun fromJson(json: JSONObject, validTagIds: Set<String>): QuestionSetTerm? {
            val set = QuestionSetRef.fromJson(json.optJSONObject("set"), validTagIds) ?: return null
            val universe = QuestionSetRef.fromJson(json.optJSONObject("universe"), validTagIds)
                ?: QuestionSetRef.all()
            return QuestionSetTerm(
                set = set,
                operator = if (json.optString("operator") == INTERSECT) INTERSECT else UNION,
                complement = json.optBoolean("complement", false),
                universe = universe,
            )
        }
    }
}

/** 按从左上到右下的顺序计算的集合并、交、补表达式。 */
data class QuestionFilter(
    val terms: List<QuestionSetTerm> = listOf(QuestionSetTerm()),
) {
    fun toJson(): JSONObject = JSONObject().put(
        "terms",
        JSONArray().apply { terms.forEach { put(it.toJson()) } },
    )

    /**
     * tagQuestionNumbers 的键是有效标签 ID，值是属于该标签的原题号。
     * 未打标签集合由全部题目减去所有有效标签题目的并集得到。
     */
    fun evaluate(
        allQuestionNumbers: Set<Int>,
        tagQuestionNumbers: Map<String, Set<Int>>,
    ): Set<Int> {
        if (terms.isEmpty()) return allQuestionNumbers
        val tagged = tagQuestionNumbers.values.flatten().toSet()
        val untagged = allQuestionNumbers - tagged

        fun resolve(ref: QuestionSetRef): Set<Int> = when (ref.kind) {
            QuestionSetRef.ALL -> allQuestionNumbers
            QuestionSetRef.UNTAGGED -> untagged
            QuestionSetRef.TAG -> ref.tagId?.let(tagQuestionNumbers::get).orEmpty()
            else -> emptySet()
        }

        fun resolve(term: QuestionSetTerm): Set<Int> {
            val value = resolve(term.set)
            return if (term.complement) resolve(term.universe) - value else value
        }

        var result = resolve(terms.first())
        terms.drop(1).forEach { term ->
            val right = resolve(term)
            result = if (term.operator == QuestionSetTerm.INTERSECT) {
                result intersect right
            } else {
                result union right
            }
        }
        return result
    }

    companion object {
        fun all() = QuestionFilter()

        fun fromLegacy(
            tagIds: Set<String>,
            untaggedOnly: Boolean,
            matchAll: Boolean,
        ): QuestionFilter {
            if (untaggedOnly) return QuestionFilter(listOf(QuestionSetTerm(set = QuestionSetRef.untagged())))
            if (tagIds.isEmpty()) return all()
            val operator = if (matchAll) QuestionSetTerm.INTERSECT else QuestionSetTerm.UNION
            return QuestionFilter(
                tagIds.sorted().mapIndexed { index, id ->
                    QuestionSetTerm(
                        set = QuestionSetRef.tag(id),
                        operator = if (index == 0) QuestionSetTerm.UNION else operator,
                    )
                },
            )
        }

        fun fromJson(json: JSONObject?, validTagIds: Set<String>): QuestionFilter? {
            json ?: return null
            val array = json.optJSONArray("terms") ?: return null
            val terms = buildList {
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)
                        ?.let { QuestionSetTerm.fromJson(it, validTagIds) }
                        ?.let(::add)
                }
            }
            return QuestionFilter(terms.ifEmpty { listOf(QuestionSetTerm()) })
        }
    }
}
