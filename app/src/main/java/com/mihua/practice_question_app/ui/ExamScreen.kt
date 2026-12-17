package com.mihua.practice_question_app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.data.ContentBlock
import com.mihua.practice_question_app.data.Exam
import com.mihua.practice_question_app.data.ExamSession
import com.mihua.practice_question_app.data.Question
import com.mihua.practice_question_app.ui.theme.AppBackground
import com.mihua.practice_question_app.ui.theme.CardBorder
import com.mihua.practice_question_app.ui.theme.ChipFill
import com.mihua.practice_question_app.ui.theme.Danger
import com.mihua.practice_question_app.ui.theme.SlateBorder
import com.mihua.practice_question_app.ui.theme.Success
import com.mihua.practice_question_app.ui.theme.SuccessSoft
import com.mihua.practice_question_app.ui.theme.Teal
import com.mihua.practice_question_app.ui.theme.TextMuted
import com.mihua.practice_question_app.ui.theme.TextPrimary
import com.mihua.practice_question_app.ui.theme.TextSecondary
import com.mihua.practice_question_app.ui.theme.Warning
import com.mihua.practice_question_app.ui.theme.WarningSoft

/**
 * 考试状态放在 HomeShell 这一层，切换底部导航时不会被销毁，可随时切回继续作答。
 */
@Stable
internal class ExamController(
    initialSaved: String = "",
    initialIndex: Int = 0,
    initialReviewing: Boolean = false,
) {
    var saved by mutableStateOf(initialSaved)
        private set
    var index by mutableIntStateOf(initialIndex)
        private set
    var reviewing by mutableStateOf(initialReviewing)
        private set

    val session: ExamSession? by derivedStateOf {
        if (saved.isEmpty()) null else ExamSession.fromJson(saved)
    }

    val inProgress: Boolean by derivedStateOf { session?.submitted == false }

    fun start(questions: List<Question>) {
        saved = ExamSession(Exam.buildPaper(questions).map { it.number }).toJson()
        index = 0
        reviewing = false
    }

    fun select(number: Int, keys: Set<String>) {
        session?.let { saved = it.withSelection(number, keys).toJson() }
    }

    fun submit() {
        session?.let { saved = it.copy(submitted = true).toJson() }
    }

    fun goTo(position: Int) {
        index = position
    }

    fun openReview() {
        reviewing = true
    }

    fun closeReview() {
        reviewing = false
    }
}

internal val ExamControllerSaver: Saver<ExamController, Any> = listSaver(
    save = { listOf(it.saved, it.index, it.reviewing) },
    restore = { ExamController(it[0] as String, it[1] as Int, it[2] as Boolean) },
)

@Composable
internal fun ExamScreen(store: AppStore, controller: ExamController) {
    val byNumber = remember(store) { store.questions.associateBy { it.number } }
    val available = remember(store) { store.questions.groupingBy { it.type }.eachCount() }
    val session = controller.session
    val paper = remember(session, byNumber) { session?.numbers?.mapNotNull { byNumber[it] }.orEmpty() }

    when {
        session == null || paper.isEmpty() -> ExamIntro(
            available = available,
            onStart = { controller.start(store.questions) },
        )
        controller.reviewing -> ExamReview(
            paper = paper,
            session = session,
            onBack = controller::closeReview,
        )
        session.submitted -> ExamResult(
            paper = paper,
            session = session,
            onReview = controller::openReview,
            onRetake = { controller.start(store.questions) },
        )
        else -> ExamAnswering(
            paper = paper,
            session = session,
            index = controller.index.coerceIn(0, paper.lastIndex),
            onIndexChange = controller::goTo,
            onSelect = controller::select,
            onSubmit = controller::submit,
        )
    }
}

@Composable
private fun ExamIntro(available: Map<String, Int>, onStart: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("模拟考试", style = MaterialTheme.typography.headlineSmall)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Exam.plan().forEach { (type, count) ->
                        Text("· $type $count 道（题库现有 ${available[type] ?: 0} 道）", fontSize = 15.sp)
                    }
                    Text(
                        "· 每题 1 分，共 ${Exam.plan().sumOf { it.second }} 分，${Exam.PASS_SCORE} 分及格",
                        fontSize = 15.sp,
                    )
                    Text("· 多选题必须全部选对才得分，少选、错选不给分", fontSize = 15.sp)
                    Text("· 交卷后给出成绩，并可回顾全部题目", fontSize = 15.sp)
                }
            }
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                Text("开始考试")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamAnswering(
    paper: List<Question>,
    session: ExamSession,
    index: Int,
    onIndexChange: (Int) -> Unit,
    onSelect: (Int, Set<String>) -> Unit,
    onSubmit: () -> Unit,
) {
    val question = paper[index]
    val compact = LocalConfiguration.current.screenWidthDp < 600
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val scrollState = rememberScrollState()
    var showSheet by remember { mutableStateOf(false) }
    var showSubmit by remember { mutableStateOf(false) }
    val selected = session.selections[question.number].orEmpty()
    val imageHeight = optionImageMaxHeight(
        screenHeightDp = screenHeight,
        compact = compact,
        imageOptions = question.displayOptions.count { option ->
            option.images.isNotEmpty() || option.extra.any(ContentBlock::isImage)
        },
    )

    LaunchedEffect(question.number) { scrollState.scrollTo(0) }

    Scaffold(containerColor = AppBackground) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(modifier = Modifier.widthIn(max = 860.dp).fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "第 ${index + 1} / ${paper.size} 题",
                            fontSize = 15.sp,
                            color = Teal,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(6.dp))
                        TypeBadge(question.type)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "已答 ${session.selections.size}",
                            fontSize = 12.sp,
                            color = TextMuted,
                        )
                        IconButton(onClick = { showSheet = true }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Filled.GridView,
                                contentDescription = "答题卡",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        TextButton(onClick = { showSubmit = true }) { Text("交卷") }
                    }

                    QuestionStemCard(stem = question.stem, compact = compact)
                    Spacer(Modifier.height(if (compact) 6.dp else 10.dp))

                    Column(modifier = Modifier.padding(horizontal = if (compact) 10.dp else 16.dp)) {
                        if (question.isMultiple) {
                            Text(
                                text = "多选题：选择所有正确答案",
                                fontSize = if (compact) 12.sp else 13.sp,
                                color = TextMuted,
                                modifier = Modifier.padding(bottom = 5.dp),
                            )
                        }
                        question.displayOptions.forEach { option ->
                            OptionCard(
                                option = option,
                                compact = compact,
                                selected = selected.contains(option.key),
                                correct = false,
                                wrong = false,
                                imageMaxHeight = imageHeight,
                                onClick = {
                                    val keys = if (question.isMultiple) {
                                        if (selected.contains(option.key)) {
                                            selected - option.key
                                        } else {
                                            selected + option.key
                                        }
                                    } else {
                                        setOf(option.key)
                                    }
                                    onSelect(question.number, keys)
                                },
                            )
                        }
                    }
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
                            onClick = { onIndexChange(index - 1) },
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
                            onClick = { onIndexChange(index + 1) },
                            enabled = index < paper.lastIndex,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = if (compact) 38.dp else 46.dp),
                        ) {
                            Text("下一题")
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState()
        val flingBlocker = rememberExpandedSheetFlingBlocker(sheetState)
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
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
                    Text("答题卡", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "已答 ${session.selections.size} / ${paper.size}",
                        fontSize = 12.sp,
                        color = TextMuted,
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 34.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = (screenHeight * 0.6).dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(paper, key = { _, item -> item.number }) { position, item ->
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            ExamNumberCircle(
                                label = (position + 1).toString(),
                                answered = session.selections.containsKey(item.number),
                                current = position == index,
                                onClick = {
                                    onIndexChange(position)
                                    showSheet = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSubmit) {
        val unanswered = paper.count { session.selections[it.number].isNullOrEmpty() }
        AlertDialog(
            onDismissRequest = { showSubmit = false },
            title = { Text("确认交卷？") },
            text = {
                Text(
                    if (unanswered > 0) {
                        "还有 $unanswered 题未作答，交卷后不能修改答案。"
                    } else {
                        "已答完全部题目，交卷后不能修改答案。"
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmit = false
                        onSubmit()
                    },
                ) { Text("交卷") }
            },
            dismissButton = { TextButton(onClick = { showSubmit = false }) { Text("继续答题") } },
        )
    }
}

@Composable
private fun ExamNumberCircle(
    label: String,
    answered: Boolean,
    current: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (answered) Teal else ChipFill)
            .border(
                width = if (current) 2.dp else 1.dp,
                color = if (current) TextPrimary else SlateBorder,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = if (label.length >= 3) 10.sp else 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (answered) Color.White else TextSecondary,
        )
    }
}

@Composable
private fun ExamResult(
    paper: List<Question>,
    session: ExamSession,
    onReview: () -> Unit,
    onRetake: () -> Unit,
) {
    val score = remember(paper, session) { Exam.score(paper, session.selections) }
    val passed = score >= Exam.PASS_SCORE
    val unanswered = paper.count { session.selections[it.number].isNullOrEmpty() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("本次得分", fontSize = 14.sp, color = TextMuted)
                    Text(
                        text = "$score",
                        fontSize = 56.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (passed) Success else Danger,
                    )
                    Surface(
                        color = if (passed) SuccessSoft else WarningSoft,
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text(
                            text = if (passed) "及格" else "不及格",
                            color = if (passed) Success else Warning,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Exam.plan().forEach { (type, count) ->
                        val correct = paper.count {
                            it.type == type && Exam.isCorrect(it, session.selections[it.number].orEmpty())
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(type, fontSize = 14.sp, color = TextSecondary)
                            Spacer(Modifier.weight(1f))
                            Text("$correct / $count", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    if (unanswered > 0) {
                        Text(
                            text = "未作答 $unanswered 题",
                            fontSize = 12.sp,
                            color = TextMuted,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
            OutlinedButton(onClick = onReview, modifier = Modifier.fillMaxWidth()) {
                Text("回顾题目")
            }
            Button(onClick = onRetake, modifier = Modifier.fillMaxWidth()) {
                Text("重新考试")
            }
        }
    }
}

@Composable
private fun ExamReview(
    paper: List<Question>,
    session: ExamSession,
    onBack: () -> Unit,
) {
    val compact = LocalConfiguration.current.screenWidthDp < 600
    val screenHeight = LocalConfiguration.current.screenHeightDp
    var wrongOnly by rememberSaveable { mutableStateOf(false) }
    val items = remember(paper, session, wrongOnly) {
        paper.mapIndexed { position, question -> position to question }
            .filter { (_, question) ->
                !wrongOnly || !Exam.isCorrect(question, session.selections[question.number].orEmpty())
            }
    }

    Scaffold(containerColor = AppBackground) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "返回成绩")
                }
                Text("回顾题目", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                FilterChip(
                    selected = wrongOnly,
                    onClick = { wrongOnly = !wrongOnly },
                    label = { Text("只看错题") },
                )
            }
            if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("没有错题", color = TextMuted)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = if (compact) 10.dp else 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items, key = { it.first }) { (position, question) ->
                        ReviewCard(
                            position = position,
                            question = question,
                            selected = session.selections[question.number].orEmpty(),
                            compact = compact,
                            imageMaxHeight = optionImageMaxHeight(
                                screenHeightDp = screenHeight,
                                compact = compact,
                                imageOptions = question.displayOptions.count { option ->
                                    option.images.isNotEmpty() || option.extra.any(ContentBlock::isImage)
                                },
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewCard(
    position: Int,
    question: Question,
    selected: Set<String>,
    compact: Boolean,
    imageMaxHeight: Dp,
) {
    val correct = Exam.isCorrect(question, selected)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(if (compact) 10.dp else 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "第 ${position + 1} 题",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Teal,
                )
                Spacer(Modifier.width(6.dp))
                TypeBadge(question.type)
                Spacer(Modifier.weight(1f))
                Text(
                    text = when {
                        selected.isEmpty() -> "未作答"
                        correct -> "答对"
                        else -> "答错"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        selected.isEmpty() -> TextMuted
                        correct -> Success
                        else -> Danger
                    },
                )
            }
            Spacer(Modifier.height(6.dp))
            ContentBlocks(
                blocks = question.stem,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = if (compact) 15.sp else 17.sp,
                    lineHeight = if (compact) 21.sp else 27.sp,
                ),
            )
            Spacer(Modifier.height(2.dp))
            question.displayOptions.forEach { option ->
                OptionCard(
                    option = option,
                    compact = compact,
                    selected = selected.contains(option.key),
                    correct = question.correctKeys.contains(option.key),
                    wrong = selected.contains(option.key) && !question.correctKeys.contains(option.key),
                    imageMaxHeight = imageMaxHeight,
                    onClick = null,
                )
            }
            Text(
                text = "你的答案：${selected.sorted().joinToString("").ifEmpty { "未作答" }}　正确答案：${question.answer}",
                fontSize = if (compact) 13.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (correct) Success else Danger,
            )
            if (question.explanation.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("解析", fontSize = 13.sp, color = TextSecondary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                ContentBlocks(
                    blocks = question.explanation,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = if (compact) 13.sp else 15.sp,
                        lineHeight = if (compact) 19.sp else 24.sp,
                    ),
                )
            }
        }
    }
}
