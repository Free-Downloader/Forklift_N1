package com.mihua.practice_question_app.data

import org.json.JSONArray
import org.json.JSONObject

data class ContentBlock(
    val kind: String,
    val text: String?,
    val path: String?,
    val width: Double?,
    val height: Double?,
) {
    val isImage: Boolean get() = kind == "image"

    companion object {
        fun text(value: String) = ContentBlock("text", value, null, null, null)

        fun image(path: String, width: Double?, height: Double?) =
            ContentBlock("image", null, path, width, height)

        fun fromJson(json: JSONObject): ContentBlock {
            val path = json.optString("path", "").takeIf { it.isNotEmpty() }
            if (json.optString("kind") == "image" || path != null) {
                return image(
                    path.orEmpty(),
                    json.optDoubleOrNull("width"),
                    json.optDoubleOrNull("height"),
                )
            }
            return text(json.optString("text", ""))
        }
    }
}

data class QuestionOption(
    val key: String,
    val text: String,
    val images: List<ContentBlock>,
    val extra: List<ContentBlock>,
) {
    companion object {
        fun fromJson(json: JSONObject) = QuestionOption(
            key = json.getString("key"),
            text = json.optString("text", ""),
            images = json.optJSONArray("images").toBlocks(),
            extra = json.optJSONArray("extra").toBlocks(),
        )
    }
}

data class Question(
    val number: Int,
    val type: String,
    val stem: List<ContentBlock>,
    val options: List<QuestionOption>,
    val answer: String,
    val explanation: List<ContentBlock>,
) {
    val isMultiple: Boolean get() = type == "多选题"

    val isJudgment: Boolean get() = type == "判断题"

    val correctKeys: Set<String>
        get() = if (isJudgment) setOf(answer) else LETTERS.findAll(answer).map { it.value }.toSet()

    val displayOptions: List<QuestionOption> get() = if (isJudgment) judgmentOptions else options

    companion object {
        private val LETTERS = Regex("[A-Z]")

        private val judgmentOptions = listOf(
            QuestionOption("正确", "正确", emptyList(), emptyList()),
            QuestionOption("错误", "错误", emptyList(), emptyList()),
        )

        fun fromJson(json: JSONObject) = Question(
            number = json.getInt("number"),
            type = json.getString("type"),
            stem = json.getJSONArray("stem").toBlocks(),
            options = json.optJSONArray("options").toOptions(),
            answer = json.getString("answer"),
            explanation = json.optJSONArray("explanation").toBlocks(),
        )
    }
}

private fun JSONObject.optDoubleOrNull(key: String): Double? =
    if (isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }

internal fun JSONArray?.toBlocks(): List<ContentBlock> {
    if (this == null) return emptyList()
    return List(length()) { ContentBlock.fromJson(getJSONObject(it)) }
}

private fun JSONArray?.toOptions(): List<QuestionOption> {
    if (this == null) return emptyList()
    return List(length()) { QuestionOption.fromJson(getJSONObject(it)) }
}
