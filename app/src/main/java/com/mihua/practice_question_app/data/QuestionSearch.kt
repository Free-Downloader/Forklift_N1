package com.mihua.practice_question_app.data

/** 只检索题干和选项文字，不检索题号、图片路径或解析。 */
object QuestionSearch {
    fun keywords(rawQuery: String): List<String> = rawQuery.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }

    fun search(questions: List<Question>, rawQuery: String): List<Question> {
        val keywords = keywords(rawQuery)
        if (keywords.isEmpty()) return emptyList()
        return questions.filter { question ->
            val haystack = searchableText(question)
            keywords.all { haystack.contains(it, ignoreCase = true) }
        }
    }

    fun stemText(question: Question): String = question.stem
        .filterNot(ContentBlock::isImage)
        .mapNotNull { it.text?.trim()?.takeIf(String::isNotEmpty) }
        .joinToString(" ")

    private fun searchableText(question: Question): String = buildString {
        question.stem.forEach { appendText(it) }
        question.options.forEach { option ->
            append(' ').append(option.text)
            (option.images + option.extra).forEach { appendText(it) }
        }
    }

    private fun StringBuilder.appendText(block: ContentBlock) {
        if (!block.isImage) append(' ').append(block.text.orEmpty())
    }
}
