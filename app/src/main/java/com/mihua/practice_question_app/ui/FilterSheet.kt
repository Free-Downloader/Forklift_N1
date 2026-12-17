package com.mihua.practice_question_app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.data.QuestionFilter
import com.mihua.practice_question_app.data.QuestionSetRef
import com.mihua.practice_question_app.data.QuestionSetTerm
import com.mihua.practice_question_app.ui.theme.CardBorder
import com.mihua.practice_question_app.ui.theme.Danger
import com.mihua.practice_question_app.ui.theme.TextMuted

private data class SetChoice(val ref: QuestionSetRef, val label: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionFilterSheet(
    store: AppStore,
    onDismiss: () -> Unit,
    onClearProgress: (() -> Unit)? = null,
) {
    val state by store.state.collectAsState()
    val tags = remember(state) { store.tags(state) }
    var draft by remember(state.filterExpression) { mutableStateOf(state.filterExpression) }
    val choices = remember(tags) {
        buildList {
            add(SetChoice(QuestionSetRef.all(), "全部"))
            add(SetChoice(QuestionSetRef.untagged(), "未打标签"))
            tags.forEach { add(SetChoice(QuestionSetRef.tag(it.id), it.name)) }
        }
    }
    val previewCount = remember(state, draft) {
        store.filteredQuestions(state.copy(filterExpression = draft)).size
    }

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
                .fillMaxHeight()
                .nestedScroll(flingBlocker)
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("选择题库范围", style = MaterialTheme.typography.headlineSmall)
            Text(
                "每个标签都是一个集合。添加集合后选择并集或交集；需要排除题目时，对集合取补集即可。",
                fontSize = 13.sp,
                color = TextMuted,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("集合表达式", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { draft = QuestionFilter.all() }) { Text("重置为全部") }
            }

            draft.terms.forEachIndexed { index, term ->
                if (index > 0) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = term.operator == QuestionSetTerm.UNION,
                            onClick = {
                                draft = draft.replacing(index) { it.copy(operator = QuestionSetTerm.UNION) }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        ) { Text("并集 ∪") }
                        SegmentedButton(
                            selected = term.operator == QuestionSetTerm.INTERSECT,
                            onClick = {
                                draft = draft.replacing(index) { it.copy(operator = QuestionSetTerm.INTERSECT) }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        ) { Text("交集 ∩") }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, CardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("集合 ${index + 1}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            if (draft.terms.size > 1) {
                                IconButton(
                                    onClick = { draft = QuestionFilter(draft.terms.filterIndexed { i, _ -> i != index }) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "删除集合 ${index + 1}")
                                }
                            }
                        }
                        SetDropdown(
                            label = "选择集合",
                            selected = term.set,
                            choices = choices,
                            onSelect = { ref -> draft = draft.replacing(index) { it.copy(set = ref) } },
                        )
                        FilterChip(
                            selected = term.complement,
                            onClick = { draft = draft.replacing(index) { it.copy(complement = !it.complement) } },
                            label = { Text(if (term.complement) "已取补集" else "取补集") },
                        )
                        if (term.complement) {
                            SetDropdown(
                                label = "相对全集（不修改则为全部题目）",
                                selected = term.universe,
                                choices = choices,
                                onSelect = { ref -> draft = draft.replacing(index) { it.copy(universe = ref) } },
                            )
                            Text(
                                "本项结果 = ${choices.labelOf(term.universe)} − ${choices.labelOf(term.set)}",
                                fontSize = 12.sp,
                                color = TextMuted,
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { draft = QuestionFilter(draft.terms + QuestionSetTerm()) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("添加集合")
            }
            Text(
                "运算按从上到下的顺序执行。例如：A ∪ B ∩ C 表示先计算 A ∪ B，再与 C 求交集。",
                fontSize = 12.sp,
                color = TextMuted,
            )
            Text("当前：${describeFilter(draft, choices)}", fontSize = 13.sp)

            Button(
                onClick = {
                    store.setFilterExpression(draft)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Done, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("应用范围并开始刷题（$previewCount 题）")
            }
            Text("应用后的范围和进度会自动保存，下次打开自动恢复。", fontSize = 12.sp, color = TextMuted)

            if (onClearProgress != null) {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onClearProgress,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("清除已应用范围的刷题进度")
                }
                Text(
                    "只清除答题记录，不删除标签和笔记；点击后仍需二次确认。",
                    fontSize = 12.sp,
                    color = TextMuted,
                )
            }
        }
    }
}

private fun QuestionFilter.replacing(
    index: Int,
    transform: (QuestionSetTerm) -> QuestionSetTerm,
): QuestionFilter = QuestionFilter(terms.mapIndexed { i, term -> if (i == index) transform(term) else term })

private fun List<SetChoice>.labelOf(ref: QuestionSetRef): String =
    firstOrNull { it.ref == ref }?.label ?: "全部"

@Composable
private fun SetDropdown(
    label: String,
    selected: QuestionSetRef,
    choices: List<SetChoice>,
    onSelect: (QuestionSetRef) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, fontSize = 12.sp, color = TextMuted)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(choices.labelOf(selected), modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                choices.forEach { choice ->
                    DropdownMenuItem(
                        text = { Text(choice.label) },
                        onClick = {
                            onSelect(choice.ref)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

private fun describeFilter(filter: QuestionFilter, choices: List<SetChoice>): String =
    filter.terms.mapIndexed { index, term ->
        val value = if (term.complement) {
            "（${choices.labelOf(term.universe)} − ${choices.labelOf(term.set)}）"
        } else {
            choices.labelOf(term.set)
        }
        if (index == 0) {
            value
        } else {
            val operator = if (term.operator == QuestionSetTerm.INTERSECT) " ∩ " else " ∪ "
            "$operator$value"
        }
    }.joinToString("")
