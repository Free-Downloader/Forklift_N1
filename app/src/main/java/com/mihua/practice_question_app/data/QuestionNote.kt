package com.mihua.practice_question_app.data

import org.json.JSONArray
import org.json.JSONObject

/** 一条笔记可关联多道题；originNumber 始终表示最初记录笔记的题目。 */
data class QuestionNote(
    val id: String,
    val text: String,
    val originNumber: Int,
    val questionNumbers: Set<Int>,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val linkedNumbers: Set<Int> get() = questionNumbers - originNumber

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("text", text)
        .put("originNumber", originNumber)
        .put("questionNumbers", JSONArray(questionNumbers.sorted()))
        .put("createdAt", createdAt)
        .put("updatedAt", updatedAt)

    companion object {
        fun fromJson(json: JSONObject): QuestionNote? {
            val id = json.optString("id").trim()
            val text = json.optString("text").trim()
            val originNumber = json.optInt("originNumber", 0)
            if (id.isEmpty() || text.isEmpty() || originNumber <= 0) return null
            val numbers = json.optJSONArray("questionNumbers").toIntSet() + originNumber
            val createdAt = json.optLong("createdAt", 0)
            return QuestionNote(
                id = id,
                text = text,
                originNumber = originNumber,
                questionNumbers = numbers,
                createdAt = createdAt,
                updatedAt = json.optLong("updatedAt", createdAt),
            )
        }
    }
}

private fun JSONArray?.toIntSet(): Set<Int> {
    if (this == null) return emptySet()
    return buildSet {
        for (index in 0 until length()) {
            val number = optInt(index, 0)
            if (number > 0) add(number)
        }
    }
}
