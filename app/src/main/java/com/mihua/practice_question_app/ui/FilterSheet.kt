package com.mihua.practice_question_app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.LabelOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.ui.theme.Teal

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuestionFilterSheet(store: AppStore, onDismiss: () -> Unit) {
    val state by store.state.collectAsState()
    val tags = remember(state) { store.tags(state) }
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val untaggedCount = remember(state) { store.questions.count { store.tagsFor(state, it.number).isEmpty() } }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = (screenHeight * 0.78).dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Text("选择题库范围", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text("进度会随当前范围一起保存，下次打开自动恢复。")
            Spacer(Modifier.height(20.dp))

            ListItem(
                headlineContent = { Text("全部题目") },
                supportingContent = { Text("${store.questions.size} 题") },
                leadingContent = { Icon(Icons.Outlined.AllInclusive, contentDescription = null) },
                trailingContent = {
                    if (!state.untaggedOnly && state.filterTagIds.isEmpty()) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Teal)
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { store.setFilter(tagIds = emptySet(), untagged = false) },
            )
            ListItem(
                headlineContent = { Text("未打标签") },
                supportingContent = { Text("$untaggedCount 题") },
                leadingContent = { Icon(Icons.Outlined.LabelOff, contentDescription = null) },
                trailingContent = {
                    if (state.untaggedOnly) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Teal)
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { store.setFilter(untagged = true) },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 15.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("按标签筛选", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                if (state.filterTagIds.isNotEmpty()) {
                    TextButton(onClick = { store.setFilter(tagIds = emptySet(), untagged = false) }) {
                        Text("清除")
                    }
                }
            }

            if (tags.isEmpty()) {
                Text(
                    text = "还没有标签，可先在“标签”页创建。",
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tags.forEach { tag ->
                        FilterChip(
                            selected = state.filterTagIds.contains(tag.id),
                            onClick = {
                                val ids = state.filterTagIds.toMutableSet()
                                if (ids.contains(tag.id)) ids.remove(tag.id) else ids.add(tag.id)
                                store.setFilter(tagIds = ids)
                            },
                            label = { Text(tag.name) },
                        )
                    }
                }
                if (state.filterTagIds.size > 1) {
                    Spacer(Modifier.height(18.dp))
                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = state.matchAll,
                            onClick = { store.setFilter(matchAll = true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        ) {
                            Text("同时包含全部标签")
                        }
                        SegmentedButton(
                            selected = !state.matchAll,
                            onClick = { store.setFilter(matchAll = false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        ) {
                            Text("包含任意标签")
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Done, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("开始刷题（${store.filteredQuestions(state).size} 题）")
            }
        }
    }
}
