package com.mihua.practice_question_app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeNoteSheet(
    store: AppStore,
    question: Question,
    drafts: NoteDraftController,
    onDismiss: () -> Unit,
) {
    val notes by store.notes.collectAsState()
    val isNotesExporting by store.isNotesExporting.collectAsState()
    val notesExportError by store.notesExportError.collectAsState()
    val currentNotes = notes.filter { question.number in it.questionNumbers }
    val candidates = notes.filter { question.number !in it.questionNumbers }
    val newText = drafts.newText(question.number)
    var showLinks by remember(question.number) { mutableStateOf(false) }
    var linkQuery by remember(question.number) { mutableStateOf("") }
    var message by remember(question.number) { mutableStateOf<String?>(null) }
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("题目笔记", style = MaterialTheme.typography.headlineSmall)
                    Text("原题号 ${question.number} · 保存后自动更新 DOCX", fontSize = 12.sp, color = TextMuted)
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
                        store = store,
                        drafts = drafts,
                        note = note,
                        currentNumber = question.number,
                        onMessage = { message = it },
                    )
                }
            }

            OutlinedTextField(
                value = newText,
                onValueChange = { drafts.setNewText(question.number, it) },
                label = { Text("新建笔记") },
                placeholder = { Text("记录本题的考点、易错点或记忆方法") },
                minLines = 3,
                maxLines = 7,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            )
            if (newText.isNotEmpty()) {
                Text("未保存的输入已保留，关闭此页后返回仍可继续编辑。", fontSize = 12.sp, color = TextMuted)
            }
            Button(
                onClick = {
                    val note = store.createNote(question.number, newText)
                    if (note != null) {
                        drafts.clearNewText(question.number)
                        message = "笔记已保存，DOCX 会自动更新。"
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
                OutlinedTextField(
                    value = linkQuery,
                    onValueChange = { linkQuery = it },
                    placeholder = { Text("搜索笔记内容或原题号") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (linkQuery.isNotEmpty()) {
                            IconButton(onClick = { linkQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "清空搜索")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                val matchedCandidates = if (linkQuery.isBlank()) {
                    candidates
                } else {
                    val query = linkQuery.trim()
                    candidates.filter { note ->
                        note.text.contains(query, ignoreCase = true) ||
                            note.originNumber.toString().contains(query)
                    }
                }
                if (matchedCandidates.isEmpty()) {
                    Text("没有匹配的笔记", color = TextMuted)
                } else {
                    matchedCandidates.forEach { note ->
                        LinkNoteCard(
                            note = note,
                            query = linkQuery,
                            onLink = {
                                if (store.linkNote(note.id, question.number)) {
                                    message = "已关联到第 ${question.number} 题，DOCX 会自动更新。"
                                }
                            },
                        )
                    }
                }
            }

            if (isNotesExporting) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("正在自动更新 DOCX…", fontSize = 12.sp, color = TextMuted)
                }
            }
            notesExportError?.let {
                Text("笔记已保存在应用数据中，但 DOCX 更新失败：$it", color = Danger, fontSize = 13.sp)
            }
            SelectionContainer {
                Text(
                    text = "自动保存位置：${store.directories.notesExportFile.path}",
                    fontSize = 11.sp,
                    color = TextMuted,
                )
            }
            message?.let {
                Text(it, color = SuccessDark, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun CurrentNoteCard(
    store: AppStore,
    drafts: NoteDraftController,
    note: QuestionNote,
    currentNumber: Int,
    onMessage: (String) -> Unit,
) {
    val editing = drafts.isEditing(note.id)
    val editText = drafts.editText(note.id)
    var showDeleteDialog by remember(note.id) { mutableStateOf(false) }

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
            if (editing) {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { drafts.setEditText(note.id, it) },
                    label = { Text("修改笔记") },
                    minLines = 3,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                )
                Text("未保存的修改也会保留，返回后可继续编辑。", fontSize = 11.sp, color = TextMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { drafts.finishEditing(note.id) }) { Text("取消") }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            if (store.updateNote(note.id, editText)) {
                                drafts.finishEditing(note.id)
                                onMessage("修改已保存，所有关联题目共用新正文，DOCX 会自动更新。")
                            }
                        },
                        enabled = editText.isNotBlank(),
                    ) { Text("保存修改") }
                }
            } else {
                Text(note.text, fontSize = 14.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = Danger),
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("删除笔记")
                    }
                    TextButton(onClick = { drafts.startEditing(note) }) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("修改笔记")
                    }
                    if (note.originNumber != currentNumber) {
                        TextButton(
                            onClick = {
                                if (store.unlinkNote(note.id, currentNumber)) {
                                    onMessage("已取消与第 $currentNumber 题的关联，其他题目仍保留该笔记。")
                                }
                            },
                        ) { Text("取消关联本题") }
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("删除这条笔记？") },
            text = {
                Text(
                    if (note.questionNumbers.size > 1) {
                        "这条笔记关联第 ${note.questionNumbers.sorted().joinToString("、")} 题，删除后将从所有这些题目中移除，且无法恢复。DOCX 会自动更新。"
                    } else {
                        "删除后将无法恢复，DOCX 会自动更新。"
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        if (store.deleteNote(note.id)) {
                            drafts.finishEditing(note.id)
                            onMessage("笔记已删除，DOCX 会自动更新。")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Danger,
                        contentColor = Color.White,
                    ),
                ) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun LinkNoteCard(note: QuestionNote, query: String, onLink: () -> Unit) {
    val keywords = listOf(query.trim()).filter(String::isNotEmpty)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightedText("记录于第 ${note.originNumber} 题", keywords),
                    color = Teal,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = highlightedText(note.text, keywords),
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
