package com.mihua.practice_question_app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.data.ContentBlock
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
    noteDrafts: NoteDraftController,
    selection: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    searchController: PracticeSearchController,
) {
    val state by store.state.collectAsState()
    val list = remember(state) { store.filteredQuestions(state) }
    val question = remember(state, list) { store.currentQuestion(state) }
    val index = remember(state, list) { store.currentIndex(state) }
    val compact = LocalConfiguration.current.screenWidthDp < 600
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showFilter by remember { mutableStateOf(false) }
    var showNumbers by remember { mutableStateOf(false) }
    var showNewTag by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var showClearProgress by remember { mutableStateOf(false) }
    val rangeNumbers = remember(list) { list.map { it.number } }
    var previousRange by remember { mutableStateOf(rangeNumbers) }

    LaunchedEffect(rangeNumbers) {
        if (previousRange != rangeNumbers) {
            searchController.clear()
            previousRange = rangeNumbers
        }
    }

    LaunchedEffect(question?.number) {
        onSelectionChange(emptySet())
        scrollState.scrollTo(0)
    }

    Scaffold(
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
                val optionImageHeight = optionImageMaxHeight(
                    screenHeightDp = screenHeight,
                    compact = compact,
                    imageOptions = question.displayOptions.count { option ->
                        option.images.isNotEmpty() || option.extra.any(ContentBlock::isImage)
                    },
                )

                Column(modifier = Modifier.widthIn(max = 860.dp).fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(scrollState),
                    ) {
                        QuestionHeader(
                            question = question,
                            index = index,
                            total = list.size,
                            onFilter = { showFilter = true },
                            onNumbers = { showNumbers = true },
                            onSearch = { showSearch = true },
                            onNotes = { showNotes = true },
                        )

                        TagSelector(
                            store = store,
                            state = state,
                            question = question,
                            onNewTag = { showNewTag = true },
                        )
                        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))

                        QuestionStemCard(stem = question.stem, compact = compact)
                        Spacer(Modifier.height(if (compact) 6.dp else 10.dp))

                        Column(modifier = Modifier.padding(horizontal = if (compact) 10.dp else 16.dp)) {
                            if (question.isMultiple && !answered) {
                                Text(
                                    text = "多选题：选择所有正确答案后提交",
                                    fontSize = if (compact) 12.sp else 13.sp,
                                    color = TextMuted,
                                    modifier = Modifier.padding(bottom = 5.dp),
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
                                    imageMaxHeight = optionImageHeight,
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
                                Spacer(Modifier.height(2.dp))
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
                                Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, CardBorder),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(if (compact) 10.dp else 16.dp),
                                    ) {
                                        Text(
                                            text = "解析",
                                            color = TextSecondary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = if (compact) 13.sp else 15.sp,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        if (question.explanation.isNotEmpty()) {
                                            ContentBlocks(
                                                blocks = question.explanation,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                    fontSize = if (compact) 13.sp else 15.sp,
                                                    lineHeight = if (compact) 19.sp else 24.sp,
                                                ),
                                            )
                                        } else {
                                            Text("本题没有解析。", color = TextMuted)
                                        }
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
                                    horizontal = if (compact) 10.dp else 16.dp,
                                    vertical = if (compact) 5.dp else 8.dp,
                                ),
                        ) {
                            OutlinedButton(
                                onClick = { store.previous() },
                                enabled = index > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = if (compact) 38.dp else 46.dp),
                            ) {
                                Icon(
                                    Icons.Filled.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("上一题")
                            }
                            Spacer(Modifier.width(if (compact) 10.dp else 14.dp))
                            Button(
                                onClick = { store.next() },
                                enabled = index < list.lastIndex,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = if (compact) 38.dp else 46.dp),
                            ) {
                                Icon(
                                    Icons.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("下一题")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilter) {
        QuestionFilterSheet(
            store = store,
            onDismiss = { showFilter = false },
            onClearProgress = {
                showFilter = false
                showClearProgress = true
            },
        )
    }

    if (showSearch) {
        PracticeSearchSheet(
            store = store,
            scopeQuestions = list,
            controller = searchController,
            onDismiss = { showSearch = false },
            onSelect = { number ->
                store.setCurrent(number)
                showSearch = false
            },
        )
    }

    if (showNotes && question != null) {
        PracticeNoteSheet(
            store = store,
            question = question,
            drafts = noteDrafts,
            onDismiss = { showNotes = false },
        )
    }

    if (showClearProgress) {
        val affected = list.count { state.answers.containsKey(it.number) }
        AlertDialog(
            onDismissRequest = { showClearProgress = false },
            title = { Text("清除当前范围的刷题进度？") },
            text = {
                Text("当前范围共 ${list.size} 题，将清除其中 $affected 道题的答题记录，并回到第一题。标签、笔记和其他范围的进度不会受影响。此操作不可撤销。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleared = store.clearProgressInCurrentFilter()
                        showClearProgress = false
                        scope.launch { snackbarHostState.showSnackbar("已清除 $cleared 道题的刷题进度，可以重新刷题了") }
                    },
                ) { Text("确认清除") }
            },
            dismissButton = {
                TextButton(onClick = { showClearProgress = false }) { Text("取消") }
            },
        )
    }

    if (showNumbers) {
        val sheetState = rememberModalBottomSheetState()
        val flingBlocker = rememberExpandedSheetFlingBlocker(sheetState)
        ModalBottomSheet(
            onDismissRequest = { showNumbers = false },
            sheetState = sheetState,
            containerColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nestedScroll(flingBlocker)
                    .padding(bottom = 12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("全部题号", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    AnswerLegend(questions = list, state = state)
                }
                QuestionNumberGrid(
                    questions = list,
                    state = state,
                    currentNumber = state.currentNumber,
                    onSelect = { number ->
                        store.setCurrent(number)
                        showNumbers = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = (screenHeight * 0.62).dp),
                )
            }
        }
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

@Composable
private fun QuestionHeader(
    question: Question,
    index: Int,
    total: Int,
    onFilter: () -> Unit,
    onNumbers: () -> Unit,
    onSearch: () -> Unit,
    onNotes: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 4.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "原题号 ${question.number}",
            fontSize = 15.sp,
            color = Teal,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.width(6.dp))
        TypeBadge(question.type)
        Spacer(Modifier.weight(1f))
        Text(
            text = "${index + 1} / $total",
            fontSize = 12.sp,
            color = TextMuted,
        )
        IconButton(onClick = onSearch, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "搜索当前范围",
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onNotes, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "题目笔记",
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onFilter, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = "选择题库范围",
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onNumbers, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Filled.GridView,
                contentDescription = "全部题号",
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun QuestionStemCard(stem: List<ContentBlock>, compact: Boolean) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 10.dp else 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        ContentBlocks(
            blocks = stem,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontSize = if (compact) 15.sp else 17.sp,
                lineHeight = if (compact) 21.sp else 27.sp,
            ),
            modifier = Modifier.padding(if (compact) 10.dp else 16.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagSelector(
    store: AppStore,
    state: PracticeState,
    question: Question,
    onNewTag: () -> Unit,
) {
    val assigned = store.tagsFor(state, question.number)
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        store.tags(state).forEach { tag ->
            val selected = assigned.contains(tag.id)
            TagChip(
                label = tag.name,
                selected = selected,
                onClick = { store.setTag(question.number, tag.id, !selected) },
            )
        }
        TagChip(label = "+ 新建", selected = false, accent = true, onClick = onNewTag)
    }
}

@Composable
private fun TagChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Boolean = false,
) {
    val highlighted = selected || accent
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                when {
                    selected -> TealSoft
                    accent -> TealTint
                    else -> Color.White
                },
            )
            .border(
                width = 1.dp,
                color = when {
                    selected -> Teal
                    accent -> TealBorder
                    else -> SlateBorder
                },
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (highlighted) Teal else TextMuted,
            maxLines = 1,
        )
    }
}

@Composable
internal fun OptionCard(
    option: QuestionOption,
    compact: Boolean,
    selected: Boolean,
    correct: Boolean,
    wrong: Boolean,
    imageMaxHeight: Dp,
    onClick: (() -> Unit)?,
    displayKey: String = option.key,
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
    val shape = RoundedCornerShape(if (compact) 9.dp else 12.dp)
    val blocks = option.images + option.extra
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (compact) 5.dp else 8.dp)
            .clickable(enabled = onClick != null) { onClick?.invoke() },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(if (selected || correct || wrong) 1.5.dp else 1.dp, color),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 9.dp else 14.dp,
                vertical = if (compact) 6.dp else 11.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 24.dp else 30.dp)
                    .clip(CircleShape)
                    .background(if (selected || correct || wrong) color else ChipFill),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = displayKey,
                    fontSize = if (displayKey.length > 1) 10.sp else if (compact) 12.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected || correct || wrong) Color.White else TextSecondary,
                )
            }
            Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (option.text.isNotBlank()) {
                    if (onClick == null) {
                        SelectionContainer {
                            Text(
                                text = option.text,
                                fontSize = if (compact) 14.sp else 16.sp,
                                lineHeight = if (compact) 19.sp else 24.sp,
                            )
                        }
                    } else {
                        Text(
                            text = option.text,
                            fontSize = if (compact) 14.sp else 16.sp,
                            lineHeight = if (compact) 19.sp else 24.sp,
                        )
                    }
                }
                if (blocks.isNotEmpty()) {
                    ContentBlocks(
                        blocks = blocks,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = if (compact) 5.dp else 9.dp),
                        maxImageHeight = imageMaxHeight,
                    )
                }
            }
            if (correct || wrong) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = if (correct) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(if (compact) 19.dp else 23.dp),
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
                    horizontal = if (compact) 12.dp else 16.dp,
                    vertical = if (compact) 4.dp else 8.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (correct) Icons.Filled.CheckCircle else Icons.Filled.Info,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(if (compact) 19.dp else 23.dp),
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
                    withStyle(SpanStyle(fontSize = if (compact) 16.sp else 18.sp)) {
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
                modifier = Modifier.heightIn(min = if (compact) 32.dp else 38.dp),
            ) {
                Text("重新作答")
            }
        }
    }
}

@Composable
internal fun TypeBadge(type: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(BadgeFill)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(text = type, fontSize = 11.sp, color = Teal)
    }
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
