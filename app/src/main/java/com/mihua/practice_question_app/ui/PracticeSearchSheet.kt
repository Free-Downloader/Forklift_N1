package com.mihua.practice_question_app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.data.Question
import com.mihua.practice_question_app.data.QuestionSearch
import com.mihua.practice_question_app.ui.theme.CardBorder
import com.mihua.practice_question_app.ui.theme.Teal
import com.mihua.practice_question_app.ui.theme.TealSoft
import com.mihua.practice_question_app.ui.theme.TextMuted

/** 搜索状态提升到 HomeShell，关闭窗口或切换页面后仍保留查询和结果。 */
@Stable
class PracticeSearchController(
    initialQuery: String = "",
    initialResults: List<Int> = emptyList(),
) {
    var query by mutableStateOf(initialQuery)
        private set
    var resultNumbers by mutableStateOf(initialResults)
        private set

    fun search(questions: List<Question>, rawQuery: String) {
        query = rawQuery
        resultNumbers = QuestionSearch.search(questions, rawQuery).map { it.number }
    }

    fun clear() {
        query = ""
        resultNumbers = emptyList()
    }
}

internal val PracticeSearchControllerSaver: Saver<PracticeSearchController, Any> = listSaver(
    save = { listOf(it.query, it.resultNumbers.joinToString(",")) },
    restore = {
        val numbers = (it[1] as String).split(',')
            .mapNotNull(String::toIntOrNull)
            .filter { number -> number > 0 }
        PracticeSearchController(it[0] as String, numbers)
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeSearchSheet(
    store: AppStore,
    scopeQuestions: List<Question>,
    controller: PracticeSearchController,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val byNumber = store.questions.associateBy { it.number }
    val results = controller.resultNumbers.mapNotNull(byNumber::get)
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val sheetState = rememberModalBottomSheetState()
    val flingBlocker = rememberExpandedSheetFlingBlocker(sheetState)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(flingBlocker)
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("搜索当前刷题范围", style = MaterialTheme.typography.headlineSmall)
                    Text("共 ${scopeQuestions.size} 题 · 只检索题干和选项", fontSize = 12.sp, color = TextMuted)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "关闭搜索")
                }
            }
            OutlinedTextField(
                value = controller.query,
                onValueChange = { controller.search(scopeQuestions, it) },
                placeholder = { Text("输入题干或选项关键词") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (controller.query.isBlank()) "多个关键词可用空格分隔" else "找到 ${results.size} 道题",
                    color = TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = controller::clear,
                    enabled = controller.query.isNotEmpty() || controller.resultNumbers.isNotEmpty(),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("清除搜索结果")
                }
            }

            when {
                controller.query.isBlank() -> Box(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("关闭窗口后再次打开，已有搜索结果仍会保留。", color = TextMuted)
                }
                results.isEmpty() -> Box(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("当前范围内没有匹配的题干或选项", color = TextMuted)
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = (screenHeight * 0.56).dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    items(results, key = Question::number) { question ->
                        SearchResultCard(
                            question = question,
                            query = controller.query,
                            onClick = { onSelect(question.number) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(question: Question, query: String, onClick: () -> Unit) {
    val keywords = QuestionSearch.keywords(query)
    val matchedOptions = question.options.mapNotNull { option ->
        val text = buildList {
            add(option.text)
            (option.images + option.extra).forEach { block ->
                if (!block.isImage) add(block.text.orEmpty())
            }
        }.filter(String::isNotBlank).joinToString(" ")
        if (text.isNotBlank() && keywords.any { text.contains(it, ignoreCase = true) }) {
            option.key to text
        } else {
            null
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = TealSoft),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("原题号 ${question.number}", color = Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.width(8.dp))
                TypeBadge(question.type)
                Spacer(Modifier.weight(1f))
                Text("点击跳转", color = Teal, fontSize = 12.sp)
            }
            Text(
                text = highlightedText(
                    QuestionSearch.stemText(question).ifEmpty { "（图片题）" },
                    keywords,
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                fontSize = 14.sp,
            )
            matchedOptions.forEach { (key, text) ->
                Text(
                    text = highlightedText("$key. $text", keywords),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp,
                    color = TextMuted,
                )
            }
        }
    }
}
