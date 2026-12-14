package com.mihua.practice_question_app.data

import org.json.JSONArray
import org.json.JSONObject

data class PracticeTag(val id: String, val name: String) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name)

    companion object {
        fun fromJson(json: JSONObject) = PracticeTag(json.getString("id"), json.getString("name"))
    }
}

data class AnswerRecord(val selected: Set<String>, val answeredAt: Long) {
    fun toJson(): JSONObject = JSONObject()
        .put("selected", JSONArray(selected.sorted()))
        .put("answeredAt", answeredAt)

    companion object {
        fun fromJson(json: JSONObject) = AnswerRecord(
            selected = json.optJSONArray("selected").toStringSet(),
            answeredAt = json.optLong("answeredAt", 0),
        )
    }
}

/**
 * 与 Flutter 版写入的 刷题进度.json 完全同构，升级安装后可直接读取旧数据。
 */
data class PracticeState(
    val updatedAt: Long = 0,
    val currentNumber: Int = 1,
    val filterTagIds: Set<String> = emptySet(),
    val untaggedOnly: Boolean = false,
    val matchAll: Boolean = true,
    val filterExpression: QuestionFilter = QuestionFilter.all(),
    val tags: Map<String, PracticeTag> = emptyMap(),
    val questionTags: Map<Int, Set<String>> = emptyMap(),
    val answers: Map<Int, AnswerRecord> = emptyMap(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 1)
        put("updatedAt", updatedAt)
        put("currentNumber", currentNumber)
        put("filterTagIds", JSONArray(filterTagIds.sorted()))
        put("untaggedOnly", untaggedOnly)
        put("matchAll", matchAll)
        put("filterExpression", filterExpression.toJson())
        put("tags", JSONArray().apply {
            tags.values.sortedBy { it.name }.forEach { put(it.toJson()) }
        })
        put("questionTags", JSONObject().apply {
            questionTags.forEach { (number, ids) ->
                put(number.toString(), JSONArray(ids.filter(tags::containsKey).sorted()))
            }
        })
        put("answers", JSONObject().apply {
            answers.forEach { (number, record) -> put(number.toString(), record.toJson()) }
        })
    }

    companion object {
        fun fromJson(json: JSONObject): PracticeState {
            val tagsArray = json.optJSONArray("tags")
            val tags = buildMap {
                for (index in 0 until (tagsArray?.length() ?: 0)) {
                    val tag = PracticeTag.fromJson(tagsArray!!.getJSONObject(index))
                    put(tag.id, tag)
                }
            }
            val filterTagIds = json.optJSONArray("filterTagIds").toStringSet()
                .filter(tags::containsKey)
                .toSet()
            val untaggedOnly = json.optBoolean("untaggedOnly", false)
            val matchAll = json.optBoolean("matchAll", true)
            val filterExpression = QuestionFilter.fromJson(
                json.optJSONObject("filterExpression"),
                tags.keys,
            ) ?: QuestionFilter.fromLegacy(filterTagIds, untaggedOnly, matchAll)
            val questionTagsJson = json.optJSONObject("questionTags")
            val answersJson = json.optJSONObject("answers")
            return PracticeState(
                updatedAt = json.optLong("updatedAt", 0),
                currentNumber = json.optInt("currentNumber", 1),
                filterTagIds = filterTagIds,
                untaggedOnly = untaggedOnly,
                matchAll = matchAll,
                filterExpression = filterExpression,
                tags = tags,
                questionTags = buildMap {
                    questionTagsJson?.keys()?.forEach { key ->
                        val number = key.toIntOrNull() ?: return@forEach
                        put(
                            number,
                            questionTagsJson.optJSONArray(key).toStringSet()
                                .filter(tags::containsKey)
                                .toSet(),
                        )
                    }
                },
                answers = buildMap {
                    answersJson?.keys()?.forEach { key ->
                        val number = key.toIntOrNull() ?: return@forEach
                        answersJson.optJSONObject(key)?.let { put(number, AnswerRecord.fromJson(it)) }
                    }
                },
            )
        }
    }
}

internal fun JSONArray?.toStringSet(): Set<String> {
    if (this == null) return emptySet()
    return buildSet { for (index in 0 until length()) add(optString(index)) }
}
