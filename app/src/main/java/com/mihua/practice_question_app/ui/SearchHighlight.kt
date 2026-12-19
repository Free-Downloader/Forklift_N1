package com.mihua.practice_question_app.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.mihua.practice_question_app.data.QuestionSearch

/** 保留原始文本，只给搜索命中的区间添加粗体样式。 */
internal fun highlightedText(text: String, rawQuery: String): AnnotatedString =
    highlightedText(text, QuestionSearch.keywords(rawQuery))

internal fun highlightedText(text: String, keywords: List<String>): AnnotatedString {
    val terms = keywords
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinctBy { it.lowercase() }
        .sortedByDescending(String::length)
    if (text.isEmpty() || terms.isEmpty()) return AnnotatedString(text)

    return buildAnnotatedString {
        var cursor = 0
        while (cursor < text.length) {
            var matchStart = -1
            var matchTerm = ""
            for (term in terms) {
                val index = text.indexOf(term, startIndex = cursor, ignoreCase = true)
                if (index >= 0 && (
                    matchStart < 0 || index < matchStart ||
                        (index == matchStart && term.length > matchTerm.length)
                    )
                ) {
                    matchStart = index
                    matchTerm = term
                }
            }
            if (matchStart < 0) {
                append(text.substring(cursor))
                break
            }
            append(text.substring(cursor, matchStart))
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(text.substring(matchStart, matchStart + matchTerm.length))
            }
            cursor = matchStart + matchTerm.length
        }
    }
}
