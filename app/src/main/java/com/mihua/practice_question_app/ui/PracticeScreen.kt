package com.mihua.practice_question_app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.data.PracticeState
import com.mihua.practice_question_app.data.Question
import com.mihua.practice_question_app.data.QuestionOption
import com.mihua.practice_question_app.ui.theme.AppBackground
import com.mihua.practice_question_app.ui.theme.BadgeFill
import com.mihua.practice_question_app.ui.theme.CardBorder
import com.mihua.practice_question_app.ui.theme.ChipFill
import com.mihua.practice_question_app.ui.theme.Danger
import com.mihua.practice_question_app.ui.theme.DangerSoft
import com.mihua.practice_question_app.ui.theme.SlateBorder
import com.mihua.practice_question_app.ui.theme.Success
import com.mihua.practice_question_app.ui.theme.SuccessDark
import com.mihua.practice_question_app.ui.theme.SuccessSoft
import com.mihua.practice_question_app.ui.theme.Teal
import com.mihua.practice_question_app.ui.theme.TealBorder
import com.mihua.practice_question_app.ui.theme.TealSoft
import com.mihua.practice_question_app.ui.theme.TealTint
import com.mihua.practice_question_app.ui.theme.TextMuted
import com.mihua.practice_question_app.ui.theme.TextSecondary
import com.mihua.practice_question_app.ui.theme.Warning
import com.mihua.practice_question_app.ui.theme.WarningSoft
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(
    store: AppStore,
    selection: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
) {
    val state by store.state.collectAsState()
    val list = remember(state) { store.filteredQuestions(state) }
    val question = remember(state, list) { store.currentQuestion(state) }
    val index = remember(state, list) { store.currentIndex(state) }
    val compact = LocalConfiguration.current.screenWidthDp < 600
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showFilter by remember { mutableStateOf(false) }
    var showJump by remember { mutableStateOf(false) }
    var showNewTag by remember { mutableStateOf(false) }

    LaunchedEffect(question?.number) {
        onSelectionChange(emptySet())
        scrollState.scrollTo(0)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("叉车 N1 刷题", fontSize = if (compact) 17.sp else 19.sp)
                        Text(
                            text = "已答 ${store.answeredCount(state)} / ${list.size}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showFilter = true }) {
                        Icon(Icons.Filled.Tune, contentDescription = "选择题库范围")
                    }
                    IconButton(onClick = { showJump = true }) {
                        Icon(Icons.Outlined.PushPin, contentDescription = "跳转题号")
                    }
                    Spacer(Modifier.width(if (compact) 2.dp else 8.dp))
                },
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
            if (question == null) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Outlined.FilterAltOff,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("当前筛选范围没有题目")
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { showFilter = true }) { Text("重新选择范围") }
                }
            } else {
                val answer = store.answerFor(state, question.number)
                val answered = answer != null
                val correct = answered && answer!!.selected == question.correctKeys

                Column(modifier = Modifier.widthIn(max = 860.dp).fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(scrollState)
                            .padding(
                                start = if (compact) 10.dp else 18.dp,
                                end = if (compact) 10.dp else 18.dp,
                                top = 2.dp,
                                bottom = if (compact) 12.dp else 24.dp,
                            ),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "原题号 ${question.number}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Teal,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(8.dp))
                            TypeBadge(question.type)
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "${index + 1} / ${list.size}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))

                        TagSelector(
                            store = store,
                            state = state,
                            question = question,
                            compact = compact,
                            onNewTag = { showNewTag = true },
                        )
                        Spacer(Modifier.height(if (compact) 6.dp else 10.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, CardBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        ) {
                            ContentBlocks(
                                blocks = question.stem,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = if (compact) 16.sp else 18.sp,
                                    lineHeight = if (compact) 22.sp else 29.sp,
                                ),
                                modifier = Modifier.padding(if (compact) 12.dp else 20.dp),
                            )
                        }
                        Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

                        if (question.isMultiple && !answered) {
                            Text(
                                text = "多选题：选择所有正确答案后提交",
                                fontSize = if (compact) 12.sp else 14.sp,
                                color = TextMuted,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }

                        question.displayOptions.forEach { option ->
                            OptionCard(
                                option = option,
                                compact = compact,
                                selected = if (answered) {
                                    answer!!.selected.contains(option.key)
                                } else {
                                    selection.contains(option.key)
                                },
                                correct = answered && question.correctKeys.contains(option.key),
                                wrong = answered &&
                                    answer!!.selected.contains(option.key) &&
                                    !question.correctKeys.contains(option.key),
                                onClick = if (answered) {
                                    null
                                } else {
                                    {
                                        if (question.isMultiple) {
                                            onSelectionChange(
                                                if (selection.contains(option.key)) {
                                                    selection - option.key
                                                } else {
                                                    selection + option.key
                                                },
                                            )
                                        } else {
                                            store.submitAnswer(question.number, setOf(option.key))
                                        }
                                    }
                                },
                            )
                        }

                        if (question.isMultiple && !answered) {
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { store.submitAnswer(question.number, selection) },
                                enabled = selection.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (selection.isEmpty()) {
                                        "提交答案"
                                    } else {
                                        "提交答案（已选 ${selection.size} 项）"
                                    },
                                )
                            }
                        }

                        if (answered) {
                            Spacer(Modifier.height(if (compact) 8.dp else 14.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, CardBorder),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(if (compact) 12.dp else 18.dp),
                                ) {
                                    Text(
                                        text = "解析",
                                        color = TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    if (question.explanation.isNotEmpty()) {
                                        ContentBlocks(
                                            blocks = question.explanation,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = if (compact) 14.sp else 16.sp,
                                                lineHeight = if (compact) 20.sp else 26.sp,
                                            ),
                                        )
                                    } else {
                                        Text("本题没有解析。", color = TextMuted)
                                    }
                                }
                            }
                        }
                    }

                    if (answered) {
                        AnswerSummary(
                            answer = question.answer,
                            correct = correct,
                            compact = compact,
                            onRetry = { store.clearAnswer(question.number) },
                        )
                    }

                    Surface(color = Color.White, shadowElevation = 4.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (compact) 10.dp else 18.dp,
                                    vertical = if (compact) 7.dp else 10.dp,
                                ),
                        ) {
                            OutlinedButton(
                                onClick = { store.previous() },
                                enabled = index > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = if (compact) 42.dp else 48.dp),
                            ) {
                                Icon(
                                    Icons.Filled.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("上一题")
                            }
                            Spacer(Modifier.width(if (compact) 10.dp else 14.dp))
                            Button(
                                onClick = { store.next() },
                                enabled = index < list.lastIndex,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = if (compact) 42.dp else 48.dp),
                            ) {
                                Icon(
                                    Icons.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("下一题")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilter) {
        QuestionFilterSheet(store = store, onDismiss = { showFilter = false })
    }

    if (showJump) {
        NumberDialog(
            title = "跳转到原题号",
            label = "原题号",
            hint = "例如：125",
            confirmText = "跳转",
            onDismiss = { showJump = false },
            onConfirm = { number ->
                showJump = false
                if (number != null) {
                    if (store.filteredQuestions(store.state.value).any { it.number == number }) {
                        store.setCurrent(number)
                    } else {
                        scope.launch { snackbarHostState.showSnackbar("该题不在当前筛选范围内") }
                    }
                }
            },
        )
    }

    if (showNewTag && question != null) {
        TextDialog(
            title = "新建标签",
            label = "标签名称",
            hint = "创建后直接添加到本题",
            confirmText = "创建并添加",
            onDismiss = { showNewTag = false },
            onConfirm = { name ->
                val tag = store.createTag(name)
                if (tag == null) {
                    scope.launch { snackbarHostState.showSnackbar("标签名为空或已存在") }
                } else {
                    store.setTag(question.number, tag.id, true)
                    showNewTag = false
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagSelector(
    store: AppStore,
    state: PracticeState,
    question: Question,
    compact: Boolean,
    onNewTag: () -> Unit,
) {
    val assigned = store.tagsFor(state, question.number)
    Row {
        Text(
            text = "标签",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 7.dp),
        )
        Spacer(Modifier.width(8.dp))
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            store.tags(state).forEach { tag ->
                val selected = assigned.contains(tag.id)
                FilterChip(
                    selected = selected,
                    onClick = { store.setTag(question.number, tag.id, !selected) },
                    label = { Text(tag.name, fontSize = if (compact) 12.sp else 14.sp) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(17.dp)) }
                    } else {
                        null
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.White,
                        labelColor = TextMuted,
                        selectedContainerColor = TealSoft,
                        selectedLabelColor = Teal,
                        iconColor = Teal,
                        selectedLeadingIconColor = Teal,
                    ),
                    border = BorderStroke(1.dp, if (selected) Teal else SlateBorder),
                )
            }
            AssistChip(
                onClick = onNewTag,
                label = { Text("新建", fontSize = if (compact) 12.sp else 14.sp) },
                leadingIcon = {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = TealTint,
                    labelColor = Teal,
                    leadingIconContentColor = Teal,
                ),
                border = BorderStroke(1.dp, TealBorder),
            )        }
    }
}

@Composable
private fun OptionCard(
    option: QuestionOption,
    compact: Boolean,
    selected: Boolean,
    correct: Boolean,
    wrong: Boolean,
    onClick: (() -> Unit)?,
) {
    val color = when {
        correct -> Success
        wrong -> Danger
        selected -> Teal
        else -> CardBorder
    }
    val container = when {
        correct -> SuccessSoft
        wrong -> DangerSoft
        selected -> TealTint
        else -> Color.White
    }
    val shape = RoundedCornerShape(if (compact) 10.dp else 13.dp)
    val blocks = option.images + option.extra
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (compact) 6.dp else 10.dp)
            .clickable(enabled = onClick != null) { onClick?.invoke() },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(if (selected || correct || wrong) 1.5.dp else 1.dp, color),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 16.dp,
                vertical = if (compact) 8.dp else 13.dp,
            ),
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 26.dp else 32.dp)
                    .clip(CircleShape)
                    .background(if (selected || correct || wrong) color else ChipFill),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option.key,
                    fontSize = if (option.key.length > 1) 11.sp else if (compact) 13.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected || correct || wrong) Color.White else TextSecondary,
                )
            }
            Spacer(Modifier.width(if (compact) 9.dp else 13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                Text(
                    text = option.text,
                    fontSize = if (compact) 15.sp else 17.sp,
                    lineHeight = if (compact) 20.sp else 26.sp,
                )
                if (blocks.isNotEmpty()) {
                    ContentBlocks(
                        blocks = blocks,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = if (compact) 6.dp else 10.dp),
                    )
                }
            }
            if (correct || wrong) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = if (correct) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(if (compact) 20.dp else 24.dp),
                )
            }
        }
    }
}

@Composable
private fun AnswerSummary(
    answer: String,
    correct: Boolean,
    compact: Boolean,
    onRetry: () -> Unit,
) {
    val color = if (correct) SuccessDark else Warning
    Surface(color = if (correct) SuccessSoft else WarningSoft) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 12.dp else 18.dp,
                    vertical = if (compact) 7.dp else 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (correct) Icons.Filled.CheckCircle else Icons.Filled.Info,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(if (compact) 20.dp else 24.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontSize = if (compact) 13.sp else 15.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                    ) {
                        append(if (correct) "回答正确  " else "正确答案  ")
                    }
                    withStyle(SpanStyle(fontSize = if (compact) 17.sp else 19.sp)) {
                        append(answer)
                    }
                },
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = if (compact) 36.dp else 40.dp),
            ) {
                Text("重新作答")
            }
        }
    }
}

@Composable
private fun TypeBadge(type: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(BadgeFill)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text = type, fontSize = 11.sp, color = Teal)
    }
}

@Composable
private fun NumberDialog(
    title: String,
    label: String,
    hint: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (Int?) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                placeholder = { Text(hint) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                keyboardActions = KeyboardActions(onDone = { onConfirm(text.trim().toIntOrNull()) }),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                ),
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(text.trim().toIntOrNull()) }) { Text(confirmText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun TextDialog(
    title: String,
    label: String,
    hint: String,
    confirmText: String,
    initial: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 30) text = it },
                label = { Text(label) },
                placeholder = { Text(hint) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onConfirm(text) }),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                ),
            )
        },
        confirmButton = { Button(onClick = { onConfirm(text) }) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
internal fun TagNameDialog(
    title: String,
    confirmText: String,
    initial: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    TextDialog(
        title = title,
        label = "标签名称",
        hint = "",
        confirmText = confirmText,
        initial = initial,
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}
