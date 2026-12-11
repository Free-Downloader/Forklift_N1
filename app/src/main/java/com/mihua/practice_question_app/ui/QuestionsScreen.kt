package com.mihua.practice_question_app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.ui.theme.AppBackground
import com.mihua.practice_question_app.ui.theme.ChipFill
import com.mihua.practice_question_app.ui.theme.SuccessChip
import com.mihua.practice_question_app.ui.theme.SuccessDark
import com.mihua.practice_question_app.ui.theme.TealSoft

private val answeredFilters = listOf("全部", "已答", "未答")

@OptIn(ExperimentalMaterial3Api::class)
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("选择题目") },
                actions = {
                    IconButton(onClick = { showFilter = true }) {
                        Icon(Icons.Filled.Tune, contentDescription = "筛选题库")
                    }
                    Spacer(Modifier.width(8.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppBackground),
            )
        },
        containerColor = AppBackground,
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(modifier = Modifier.widthIn(max = 900.dp).fillMaxSize()) {
                Row(
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { onQueryChange(it.trim()) },
                        placeholder = { Text("搜索原题号") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Box {
                        TextButton(onClick = { menuExpanded = true }) { Text(answeredFilter) }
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
                }

                Text(
                    text = "共 ${questions.size} 题，点击即可开始作答",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
                Spacer(Modifier.height(8.dp))

                if (questions.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("没有符合条件的题目")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(questions, key = { _, question -> question.number }) { index, question ->
                            val answered = state.answers.containsKey(question.number)
                            val tagNames = store.tagsFor(state, question.number)
                                .mapNotNull { state.tags[it]?.name }
                                .joinToString("、")
                            ListItem(
                                headlineContent = { Text("${question.number}. ${question.type}") },
                                supportingContent = if (tagNames.isEmpty()) null else {
                                    { Text(tagNames) }
                                },
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(if (answered) SuccessChip else ChipFill),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (answered) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = SuccessDark,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        } else {
                                            Text(
                                                text = "${index + 1}",
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                },
                                trailingContent = {
                                    Icon(Icons.Filled.ChevronRight, contentDescription = null)
                                },
                                colors = ListItemDefaults.colors(
                                    containerColor = if (question.number == state.currentNumber) {
                                        TealSoft
                                    } else {
                                        Color.White
                                    },
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        store.setCurrent(question.number)
                                        onOpen()
                                    },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilter) {
        QuestionFilterSheet(store = store, onDismiss = { showFilter = false })
    }
}
