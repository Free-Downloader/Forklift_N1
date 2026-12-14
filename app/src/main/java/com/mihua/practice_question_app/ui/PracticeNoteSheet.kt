package com.mihua.practice_question_app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.data.Question
import com.mihua.practice_question_app.data.QuestionNote
import com.mihua.practice_question_app.ui.theme.CardBorder
import com.mihua.practice_question_app.ui.theme.Danger
import com.mihua.practice_question_app.ui.theme.SuccessDark
import com.mihua.practice_question_app.ui.theme.Teal
import com.mihua.practice_question_app.ui.theme.TealSoft
import com.mihua.practice_question_app.ui.theme.TextMuted
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeNoteSheet(
    store: AppStore,
    question: Question,
    onDismiss: () -> Unit,
) {
    val notes by store.notes.collectAsState()
    val isExporting by store.isExporting.collectAsState()
    val currentNotes = notes.filter { question.number in it.questionNumbers }
    val candidates = notes.filter { question.number !in it.questionNumbers }
    var newText by remember(question.number) { mutableStateOf("") }
    var showLinks by remember(question.number) { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var exportFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val screenHeight = LocalConfiguration.current.screenHeightDp

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = (screenHeight * 0.86).dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("题目笔记", style = MaterialTheme.typography.headlineSmall)
                    Text("原题号 ${question.number} · 自动保存", fontSize = 12.sp, color = TextMuted)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "关闭笔记")
                }
            }

            if (currentNotes.isEmpty()) {
                Text("本题还没有笔记，可以在下方新建或关联同考点的笔记。", color = TextMuted)
            } else {
                currentNotes.forEach { note ->
                    CurrentNoteCard(
                        note = note,
                        currentNumber = question.number,
                        onUnlink = {
                            if (store.unlinkNote(note.id, question.number)) {
                                message = "已取消与第 ${question.number} 题的关联，其他题目仍保留该笔记。"
                                exportFailed = false
                            }
                        },
                    )
                }
            }

            OutlinedTextField(
                value = newText,
                onValueChange = { newText = it },
                label = { Text("新建笔记") },
                placeholder = { Text("记录本题的考点、易错点或记忆方法") },
                minLines = 3,
                maxLines = 7,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            )
            Button(
                onClick = {
                    val note = store.createNote(question.number, newText)
                    if (note != null) {
                        newText = ""
                        message = "笔记已保存，并标记为记录于第 ${question.number} 题。"
                        exportFailed = false
                    }
                },
                enabled = newText.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("保存为本题新笔记")
            }

            OutlinedButton(
                onClick = { showLinks = !showLinks },
                enabled = candidates.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Link, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (candidates.isEmpty()) "没有可关联的其他笔记" else "关联已有笔记（${candidates.size}）")
            }
            if (showLinks && candidates.isNotEmpty()) {
                Text("适用于不同题目考同一考点的情况；关联后共用同一份正文。", fontSize = 12.sp, color = TextMuted)
                candidates.forEach { note ->
                    LinkNoteCard(
                        note = note,
                        onLink = {
                            if (store.linkNote(note.id, question.number)) {
                                message = "已关联到第 ${question.number} 题，导出时会同时标明两道题目。"
                                exportFailed = false
                            }
                        },
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching { store.exportNotes() }
                            .onSuccess {
                                message = "笔记已导出为 DOCX。"
                                exportFailed = false
                            }
                            .onFailure {
                                message = "导出失败：${it.message ?: it.toString()}"
                                exportFailed = true
                            }
                    }
                },
                enabled = !isExporting,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isExporting) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Filled.SaveAlt, contentDescription = null)
                }
                Spacer(Modifier.width(8.dp))
                Text(if (isExporting) "正在导出…" else "导出全部笔记 DOCX")
            }
            SelectionContainer {
                Text(
                    text = "导出位置：${store.directories.notesExportFile.path}",
                    fontSize = 11.sp,
                    color = TextMuted,
                )
            }
            message?.let {
                Text(it, color = if (exportFailed) Danger else SuccessDark, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun CurrentNoteCard(
    note: QuestionNote,
    currentNumber: Int,
    onUnlink: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = TealSoft),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (note.originNumber == currentNumber) {
                    "首次记录于本题"
                } else {
                    "关联笔记 · 首次记录于第 ${note.originNumber} 题"
                },
                color = Teal,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(note.text, fontSize = 14.sp)
            if (note.originNumber != currentNumber) {
                TextButton(onClick = onUnlink, modifier = Modifier.align(Alignment.End)) {
                    Text("取消关联本题")
                }
            }
        }
    }
}

@Composable
private fun LinkNoteCard(note: QuestionNote, onLink: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("记录于第 ${note.originNumber} 题", color = Teal, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    note.text,
                    fontSize = 13.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onLink) { Text("关联") }
        }
    }
}
