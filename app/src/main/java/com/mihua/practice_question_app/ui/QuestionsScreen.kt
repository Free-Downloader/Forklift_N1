package com.mihua.practice_question_app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.ui.theme.AppBackground
import com.mihua.practice_question_app.ui.theme.TextMuted

private val answeredFilters = listOf("全部", "已答", "未答")

@Composable
fun QuestionsScreen(
    store: AppStore,
    query: String,
    onQueryChange: (String) -> Unit,
    answeredFilter: String,
    onAnsweredFilterChange: (String) -> Unit,
    onOpen: () -> Unit,
) {
    val state by store.state.collectAsState()
    var showFilter by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val questions = remember(state, query, answeredFilter) {
        store.filteredQuestions(state).filter { question ->
            if (query.isNotEmpty() && !question.number.toString().contains(query)) return@filter false
            val answered = state.answers.containsKey(question.number)
            when (answeredFilter) {
                "已答" -> answered
                "未答" -> !answered
                else -> true
            }
        }
    }

    Scaffold(containerColor = AppBackground) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(modifier = Modifier.widthIn(max = 900.dp).fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { onQueryChange(it.trim()) },
                        placeholder = { Text("搜索原题号", fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(4.dp))
                    Box {
                        TextButton(onClick = { menuExpanded = true }) {
                            Text(answeredFilter, fontSize = 13.sp)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            answeredFilters.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        onAnsweredFilterChange(option)
                                        menuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showFilter = true }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "筛选题库",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnswerLegend(questions = questions, state = state)
                    Spacer(Modifier.weight(1f))
                    Text(text = "共 ${questions.size} 题", fontSize = 12.sp, color = TextMuted)
                }

                if (questions.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("没有符合条件的题目")
                    }
                } else {
                    QuestionNumberGrid(
                        questions = questions,
                        state = state,
                        currentNumber = state.currentNumber,
                        highlightQuery = query,
                        onSelect = { number ->
                            store.setCurrent(number)
                            onOpen()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showFilter) {
        QuestionFilterSheet(store = store, onDismiss = { showFilter = false })
    }
}
