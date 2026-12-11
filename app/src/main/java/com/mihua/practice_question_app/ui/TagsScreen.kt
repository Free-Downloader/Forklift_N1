package com.mihua.practice_question_app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LabelOff
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.data.PracticeTag
import com.mihua.practice_question_app.ui.theme.AppBackground
import com.mihua.practice_question_app.ui.theme.CardBorder
import com.mihua.practice_question_app.ui.theme.Danger
import com.mihua.practice_question_app.ui.theme.Teal
import com.mihua.practice_question_app.ui.theme.TealSoft
import com.mihua.practice_question_app.ui.theme.TealTint
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TagsScreen(store: AppStore, onOpen: () -> Unit) {
    val state by store.state.collectAsState()
    val isExporting by store.isExporting.collectAsState()
    val exportError by store.exportError.collectAsState()
    val tags = remember(state) { store.tags(state) }
    val untagged = remember(state) { store.questions.count { store.tagsFor(state, it.number).isEmpty() } }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCreate by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<PracticeTag?>(null) }
    var deleting by remember { mutableStateOf<PracticeTag?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("标签与分类文档") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppBackground),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = AppBackground,
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 900.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = TealTint),
                        border = BorderStroke(1.dp, CardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = Teal,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Word 分类文档",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isExporting) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("标签变化后自动导出。每个标签一个文档；多标签题目还会进入对应的组合标签文档，均按原题号排序。")
                            Spacer(Modifier.height(8.dp))
                            SelectionContainer {
                                Text(
                                    text = "保存位置：${store.directories.exports.path}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (exportError != null) {
                                Text(
                                    text = "导出失败：$exportError",
                                    color = Danger,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { store.queueExport() },
                                    enabled = !isExporting,
                                ) {
                                    Icon(Icons.Filled.SaveAlt, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("立即导出全部")
                                }
                                OutlinedButton(onClick = { showCreate = true }) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("创建标签")
                                }
                            }
                        }
                    }
                }

                item {
                    TagRow(
                        name = "全部",
                        supporting = "${store.questions.size} 题",
                        icon = Icons.Outlined.AllInclusive,
                        onClick = {
                            store.setFilter(tagIds = emptySet(), untagged = false)
                            onOpen()
                        },
                    )
                }

                item {
                    TagRow(
                        name = "未打标签",
                        supporting = "$untagged 题",
                        icon = Icons.Outlined.LabelOff,
                        onClick = {
                            store.setFilter(untagged = true)
                            onOpen()
                        },
                    )
                }

                items(tags, key = { it.id }) { tag ->
                    val count = remember(state, tag.id) {
                        store.questions.count { store.tagsFor(state, it.number).contains(tag.id) }
                    }
                    TagRow(
                        name = tag.name,
                        supporting = "$count 题 · ${tag.name}.docx",
                        icon = Icons.Outlined.Sell,
                        onClick = {
                            store.setFilter(tagIds = setOf(tag.id))
                            onOpen()
                        },
                    ) {
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { expanded = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "更多操作")
                            }
                            DropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("重命名") },
                                    onClick = {
                                        expanded = false
                                        renaming = tag
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("删除标签") },
                                    onClick = {
                                        expanded = false
                                        deleting = tag
                                    },
                                )
                            }
                        }
                    }
                }

                if (tags.isEmpty()) {
                    item {
                        Text(
                            text = "还没有标签，点击“创建标签”开始整理。",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        TagNameDialog(
            title = "创建标签",
            confirmText = "确定",
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                val tag = store.createTag(name)
                if (tag == null) {
                    scope.launch { snackbarHostState.showSnackbar("标签名为空或已存在") }
                } else {
                    showCreate = false
                }
            },
        )
    }

    renaming?.let { tag ->
        TagNameDialog(
            title = "重命名标签",
            confirmText = "确定",
            initial = tag.name,
            onDismiss = { renaming = null },
            onConfirm = { name ->
                store.renameTag(tag.id, name)
                renaming = null
            },
        )
    }

    deleting?.let { tag ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除“${tag.name}”？") },
            text = { Text("只会删除标签，不会删除题目或答题记录；对应分类文档将在导出时移除。") },
            confirmButton = {
                Button(
                    onClick = {
                        store.deleteTag(tag.id)
                        deleting = null
                    },
                ) {
                    Text("删除")
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun TagRow(
    name: String,
    supporting: String,
    icon: ImageVector,
    onClick: () -> Unit,
    actions: @Composable (() -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(name) },
        supportingContent = { Text(supporting) },
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(TealSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Teal)
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                actions?.invoke()
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.White),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    )
}
