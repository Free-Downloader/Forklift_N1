package com.mihua.practice_question_app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mihua.practice_question_app.data.PracticeState
import com.mihua.practice_question_app.data.Question
import com.mihua.practice_question_app.ui.theme.ChipFill
import com.mihua.practice_question_app.ui.theme.Danger
import com.mihua.practice_question_app.ui.theme.SlateBorder
import com.mihua.practice_question_app.ui.theme.Success
import com.mihua.practice_question_app.ui.theme.TextMuted
import com.mihua.practice_question_app.ui.theme.TextPrimary
import com.mihua.practice_question_app.ui.theme.TextSecondary

private enum class AnswerStatus { Correct, Wrong, Unanswered }

private fun statusOf(question: Question, state: PracticeState): AnswerStatus {
    val record = state.answers[question.number] ?: return AnswerStatus.Unanswered
    return if (record.selected == question.correctKeys) AnswerStatus.Correct else AnswerStatus.Wrong
}

@Composable
fun QuestionNumberGrid(
    questions: List<Question>,
    state: PracticeState,
    currentNumber: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    highlightQuery: String = "",
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 34.dp),
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(questions, key = { it.number }) { question ->
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                NumberCircle(
                    number = question.number,
                    status = statusOf(question, state),
                    current = question.number == currentNumber,
                    highlightQuery = highlightQuery,
                    onClick = { onSelect(question.number) },
                )
            }
        }
    }
}

@Composable
private fun NumberCircle(
    number: Int,
    status: AnswerStatus,
    current: Boolean,
    highlightQuery: String,
    onClick: () -> Unit,
) {
    val unanswered = status == AnswerStatus.Unanswered
    val digits = number.toString().length
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(
                when (status) {
                    AnswerStatus.Correct -> Success
                    AnswerStatus.Wrong -> Danger
                    AnswerStatus.Unanswered -> ChipFill
                },
            )
            .border(
                width = if (current) 2.dp else 1.dp,
                color = when {
                    current -> TextPrimary
                    unanswered -> SlateBorder
                    else -> Color.Transparent
                },
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = highlightedText(number.toString(), highlightQuery),
            fontSize = when {
                digits >= 4 -> 9.sp
                digits == 3 -> 10.sp
                else -> 12.sp
            },
            fontWeight = FontWeight.Medium,
            color = if (unanswered) TextSecondary else Color.White,
        )
    }
}

@Composable
fun AnswerLegend(
    questions: List<Question>,
    state: PracticeState,
    modifier: Modifier = Modifier,
) {
    val statuses = remember(questions, state) { questions.map { statusOf(it, state) } }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LegendItem(Success, "答对 ${statuses.count { it == AnswerStatus.Correct }}")
        LegendItem(Danger, "答错 ${statuses.count { it == AnswerStatus.Wrong }}")
        LegendItem(ChipFill, "未答 ${statuses.count { it == AnswerStatus.Unanswered }}")
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, SlateBorder, CircleShape),
        )
        Spacer(Modifier.width(4.dp))
        Text(text = label, fontSize = 12.sp, color = TextMuted)
    }
}
