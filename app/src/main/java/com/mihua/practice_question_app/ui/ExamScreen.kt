package com.mihua.practice_question_app.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import com.mihua.practice_question_app.data.ExamQuestionStats
import com.mihua.practice_question_app.data.ExamRecord
import com.mihua.practice_question_app.data.ExamSession
import com.mihua.practice_question_app.data.PracticeState
import com.mihua.practice_question_app.data.Question
import com.mihua.practice_question_app.data.QuestionFilter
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
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 考试状态放在 HomeShell 这一层，切换底部导航时不会被销毁，可随时切回继续作答。
 */
@Stable
internal class ExamController(
    initialSaved: String = "",
    initialIndex: Int = 0,
    initialReviewing: Boolean = false,
    initialViewingHistory: Boolean = false,
    initialShowingStats: Boolean = false,
    initialStatsSelectedType: String = Exam.plan().first().first,
    initialStatsSort: ExamStatsSort = ExamStatsSort.NUMBER,
    initialStatsAscending: Boolean = true,
    initialStatsScrollIndex: Int = 0,
    initialStatsScrollOffset: Int = 0,
) {
    var saved by mutableStateOf(initialSaved)
        private set
    var index by mutableIntStateOf(initialIndex)
        private set
    var reviewing by mutableStateOf(initialReviewing)
        private set
    var viewingHistory by mutableStateOf(initialViewingHistory)
        private set
    var showingStats by mutableStateOf(initialShowingStats)
        private set
    var statsSelectedType by mutableStateOf(initialStatsSelectedType)
    var statsSort by mutableStateOf(initialStatsSort)
    var statsAscending by mutableStateOf(initialStatsAscending)

    // 滚动值仅用于恢复，不参与界面重组，避免逐像素滚动时反复重组统计列表。
    var statsScrollIndex: Int = initialStatsScrollIndex
        private set
    var statsScrollOffset: Int = initialStatsScrollOffset
        private set

    val session: ExamSession? by derivedStateOf {
        if (saved.isEmpty()) null else ExamSession.fromJson(saved)
    }

    val inProgress: Boolean by derivedStateOf { session?.submitted == false }

    fun start(questions: List<Question>, records: List<ExamRecord>) {
        saved = Exam.createSession(questions, records).toJson()
        index = 0
        reviewing = false
        viewingHistory = false
    }

    fun select(number: Int, keys: Set<String>) {
        session?.let { saved = it.withSelection(number, keys).toJson() }
    }

    fun submit(now: Long = System.currentTimeMillis()): ExamSession? {
        val submitted = session?.copy(submitted = true, submittedAt = now) ?: return null
        saved = submitted.toJson()
        return submitted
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

    fun openRecord(record: ExamRecord) {
        saved = record.session.toJson()
        index = 0
        reviewing = false
        viewingHistory = true
    }

    fun openStats() {
        showingStats = true
    }

    fun closeStats() {
        showingStats = false
    }

    fun updateStatsScroll(index: Int, offset: Int) {
        statsScrollIndex = index
        statsScrollOffset = offset
    }

    fun returnToIntro() {
        saved = ""
        index = 0
        reviewing = false
        viewingHistory = false
        showingStats = false
    }
}

internal val ExamControllerSaver: Saver<ExamController, Any> = listSaver(
    save = {
        listOf(
            it.saved,
            it.index,
            it.reviewing,
            it.viewingHistory,
            it.showingStats,
            it.statsSelectedType,
            it.statsSort.name,
            it.statsAscending,
            it.statsScrollIndex,
            it.statsScrollOffset,
        )
    },
    restore = {
        ExamController(
            initialSaved = it[0] as String,
            initialIndex = it[1] as Int,
            initialReviewing = it[2] as Boolean,
            initialViewingHistory = it.getOrNull(3) as? Boolean ?: false,
            initialShowingStats = it.getOrNull(4) as? Boolean ?: false,
            initialStatsSelectedType = it.getOrNull(5) as? String ?: Exam.plan().first().first,
            initialStatsSort = (it.getOrNull(6) as? String)
                ?.let { name -> ExamStatsSort.entries.firstOrNull { it.name == name } }
                ?: ExamStatsSort.NUMBER,
            initialStatsAscending = it.getOrNull(7) as? Boolean ?: true,
            initialStatsScrollIndex = it.getOrNull(8) as? Int ?: 0,
            initialStatsScrollOffset = it.getOrNull(9) as? Int ?: 0,
        )
    },
)

@Composable
internal fun ExamScreen(
    store: AppStore,
    controller: ExamController,
    onOpenPractice: () -> Unit,
) {
    val byNumber = remember(store) { store.questions.associateBy { it.number } }
    val available = remember(store) { store.questions.groupingBy { it.type }.eachCount() }
    val records by store.examRecords.collectAsState()
    val session = controller.session
    val paper = remember(session, byNumber) { session?.numbers?.mapNotNull { byNumber[it] }.orEmpty() }

    when {
        controller.showingStats -> {
            BackHandler(onBack = controller::closeStats)
            ExamStatsScreen(
                store = store,
                records = records,
                controller = controller,
                onBack = controller::closeStats,
                onOpenPractice = onOpenPractice,
            )
        }
        session == null || paper.isEmpty() -> ExamIntro(
            available = available,
            records = records,
            onStart = { controller.start(store.questions, records) },
            onOpenRecord = controller::openRecord,
            onShowStats = controller::openStats,
        )
        controller.reviewing -> {
            BackHandler(onBack = controller::closeReview)
            ExamReview(
                store = store,
                paper = paper,
                session = session,
                onBack = controller::closeReview,
            )
        }
        session.submitted -> {
            BackHandler(onBack = controller::returnToIntro)
            ExamResult(
                paper = paper,
                session = session,
                onReview = controller::openReview,
                onRetake = { controller.start(store.questions, records) },
                onBack = controller::returnToIntro,
                backLabel = if (controller.viewingHistory) "返回考试记录" else "返回考试首页",
            )
        }
        else -> ExamAnswering(
            paper = paper,
            session = session,
            index = controller.index.coerceIn(0, paper.lastIndex),
            onIndexChange = controller::goTo,
            onSelect = controller::select,
            onSubmit = { controller.submit()?.let(store::recordExam) },
        )
    }
}

@Composable
private fun ExamIntro(
    available: Map<String, Int>,
    records: List<ExamRecord>,
    onStart: () -> Unit,
    onOpenRecord: (ExamRecord) -> Unit,
    onShowStats: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "模拟考试",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onShowStats) {
                        Icon(Icons.Filled.Insights, contentDescription = "查看抽题统计")
                    }
                }
            }
            item {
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
                        Text("· 单选题、多选题选项随机打乱，判断题保持原始顺序", fontSize = 15.sp)
                        Text("· 按全部历史记录均衡抽题，错题加权随答对逐次降低", fontSize = 15.sp)
                        Text("· 多选题必须全部选对才得分，完整交卷后保存考试记录", fontSize = 15.sp)
                    }
                }
            }
            item {
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                    Text("开始考试")
                }
            }
            item {
                Text(
                    text = "考试记录（${records.size}）",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (records.isEmpty()) {
                item {
                    Text(
                        "暂无记录。只有全部题目都已作答的完整考试才会保存。",
                        color = TextMuted,
                        fontSize = 14.sp,
                    )
                }
            } else {
                items(records, key = { it.session.id }) { record ->
                    ExamRecordRow(record = record, onClick = { onOpenRecord(record) })
                }
            }
        }
    }
}

@Composable
private fun ExamRecordRow(record: ExamRecord, onClick: () -> Unit) {
    val passed = record.score >= Exam.PASS_SCORE
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatExamTime(record.session.submittedAt),
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "答对 ${record.score} / ${record.session.numbers.size} 题 · 点击查看",
                    color = TextMuted,
                    fontSize = 13.sp,
                )
            }
            Text(
                text = "${record.score} 分",
                color = if (passed) Success else Danger,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
            )
        }
    }
}

private fun formatExamTime(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))

internal enum class ExamStatsSort(val label: String) {
    NUMBER("原题号"),
    APPEARANCES("抽中次数"),
    CORRECT("答对次数"),
    WRONG("答错次数"),
    CORRECT_RATE("正确率"),
    WEIGHT("最终权重"),
    WRONG_WEIGHT("待复习加权"),
    SKIPPED("漏抽场次"),
}

internal data class ExamStatsScrollPosition(
    val index: Int,
    val offset: Int,
    val itemCount: Int,
) {
    fun targetIndex(newItemCount: Int): Int {
        if (index <= 0 || itemCount <= 1 || newItemCount <= 1) return 0
        val oldIndex = index.coerceIn(0, itemCount - 1)
        val progress = oldIndex.toFloat() / (itemCount - 1)
        return (progress * (newItemCount - 1)).roundToInt().coerceIn(0, newItemCount - 1)
    }

    fun targetOffset(newItemCount: Int): Int = if (itemCount == newItemCount) offset else 0
}

@Composable
private fun ExamStatsScreen(
    store: AppStore,
    records: List<ExamRecord>,
    controller: ExamController,
    onBack: () -> Unit,
    onOpenPractice: () -> Unit,
) {
    val questions = store.questions
    val selectedType = controller.statsSelectedType
    val sort = controller.statsSort
    val ascending = controller.statsAscending
    val listState = remember(controller) {
        LazyListState(controller.statsScrollIndex, controller.statsScrollOffset)
    }
    var pendingScroll by remember { mutableStateOf<ExamStatsScrollPosition?>(null) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var pendingNumber by remember { mutableStateOf<Int?>(null) }
    val stats = remember(questions, records) { Exam.questionStats(questions, records) }
    val weights = remember(questions, records) { Exam.questionWeights(questions, records) }
    val filtered = remember(questions, selectedType) {
        if (selectedType == "全部") questions else questions.filter { it.type == selectedType }
    }
    val sorted = remember(filtered, stats, weights, sort, ascending) {
        val comparator: Comparator<Question> = when (sort) {
            ExamStatsSort.NUMBER -> compareBy { it.number }
            ExamStatsSort.APPEARANCES -> compareBy { stats.getValue(it.number).appearances }
            ExamStatsSort.CORRECT -> compareBy { stats.getValue(it.number).correctCount }
            ExamStatsSort.WRONG -> compareBy { stats.getValue(it.number).wrongCount }
            ExamStatsSort.CORRECT_RATE -> compareBy {
                val current = stats.getValue(it.number)
                if (current.appearances == 0) 0.0 else current.correctCount.toDouble() / current.appearances
            }
            ExamStatsSort.WEIGHT -> compareBy { weights.getValue(it.number) }
            ExamStatsSort.WRONG_WEIGHT -> compareBy { stats.getValue(it.number).wrongWeightRemaining }
            ExamStatsSort.SKIPPED -> compareBy { stats.getValue(it.number).skippedSinceWrong }
        }
        filtered.sortedWith(if (ascending) comparator else comparator.reversed())
    }
    val average = if (filtered.isEmpty()) {
        0.0
    } else {
        filtered.sumOf { stats.getValue(it.number).appearances }.toDouble() / filtered.size
    }
    val pendingCount = filtered.count { stats.getValue(it.number).needsReview }
    val preserveScroll = {
        pendingScroll = ExamStatsScrollPosition(
            index = listState.firstVisibleItemIndex,
            offset = listState.firstVisibleItemScrollOffset,
            itemCount = sorted.size,
        )
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) -> controller.updateStatsScroll(index, offset) }
    }
    LaunchedEffect(selectedType, sort, ascending) {
        val position = pendingScroll ?: return@LaunchedEffect
        if (sorted.isNotEmpty()) {
            listState.scrollToItem(
                index = position.targetIndex(sorted.size),
                scrollOffset = position.targetOffset(sorted.size),
            )
        }
        pendingScroll = null
    }

    Scaffold(containerColor = AppBackground) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回考试首页")
                    }
                    Text(
                        "抽题统计",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text("${records.size} 场完整考试", fontSize = 12.sp, color = TextMuted)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (listOf("全部") + Exam.plan().map { it.first }).forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                if (selectedType != type) {
                                    preserveScroll()
                                    controller.statsSelectedType = type
                                }
                            },
                            label = { Text(type) },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("排序", color = TextSecondary, fontSize = 13.sp)
                    Box {
                        TextButton(onClick = { sortMenuExpanded = true }) {
                            Text(sort.label)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                        ) {
                            ExamStatsSort.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        if (sort != option) {
                                            preserveScroll()
                                            controller.statsSort = option
                                        }
                                        sortMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            preserveScroll()
                            controller.statsAscending = !ascending
                        },
                    ) {
                        Icon(
                            imageVector = if (ascending) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (ascending) "升序" else "降序")
                    }
                }
                Text(
                    text = "${if (selectedType == "全部") "全部题目" else selectedType} 平均每题抽中 ${String.format(Locale.getDefault(), "%.1f", average)} 次 · 待复习 $pendingCount 题",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = TextSecondary,
                    fontSize = 13.sp,
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sorted, key = { it.number }) { question ->
                        ExamQuestionStatsRow(
                            number = question.number,
                            stats = stats.getValue(question.number),
                            weight = weights.getValue(question.number),
                            onClick = {
                                val current = store.state.value
                                if (store.filteredQuestions(current).any { it.number == question.number }) {
                                    store.setCurrent(question.number)
                                    onOpenPractice()
                                } else {
                                    pendingNumber = question.number
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    pendingNumber?.let { number ->
        AlertDialog(
            onDismissRequest = { pendingNumber = null },
            title = { Text("题目不在当前范围内") },
            text = { Text("原题号 $number 不在当前刷题范围内。是否将题目范围重置为全部题目，并跳转到该题？") },
            confirmButton = {
                Button(
                    onClick = {
                        store.setFilterExpression(QuestionFilter.all())
                        store.setCurrent(number)
                        pendingNumber = null
                        onOpenPractice()
                    },
                ) { Text("重置并跳转") }
            },
            dismissButton = {
                TextButton(onClick = { pendingNumber = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun ExamQuestionStatsRow(
    number: Int,
    stats: ExamQuestionStats,
    weight: Double,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("原题号 $number", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    "答对 ${stats.correctCount} 次 · 答错 ${stats.wrongCount} 次",
                    color = TextMuted,
                    fontSize = 13.sp,
                )
                Text(
                    "抽中 ${stats.appearances} 次 · 漏抽 ${stats.skippedSinceWrong} 场",
                    color = TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 3.dp),
                )
                if (stats.needsReview) {
                    Text(
                        "待复习 · 剩余加权 ${stats.wrongWeightRemaining}",
                        color = Danger,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = String.format(Locale.getDefault(), "%.4f", weight),
                    color = Teal,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
                Text("最终权重", color = TextMuted, fontSize = 11.sp)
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
    val orderedOptions = remember(question, session.optionOrders) {
        Exam.orderedOptions(question, session)
    }
    val imageHeight = optionImageMaxHeight(
        screenHeightDp = screenHeight,
        compact = compact,
        imageOptions = orderedOptions.count { option ->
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
                            text = "已答 ${session.answeredCount}",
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
                        orderedOptions.forEachIndexed { position, option ->
                            OptionCard(
                                option = option,
                                compact = compact,
                                selected = selected.contains(option.key),
                                correct = false,
                                wrong = false,
                                imageMaxHeight = imageHeight,
                                displayKey = Exam.displayKey(question, position, option),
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
                        text = "已答 ${session.answeredCount} / ${paper.size}",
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
                        "还有 $unanswered 题未作答，交卷后不能修改答案，本次考试也不会计入考试记录。"
                    } else {
                        "已答完全部题目，交卷后不能修改答案，本次考试将保存到考试记录。"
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
    onBack: () -> Unit,
    backLabel: String,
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
                            text = "未作答 $unanswered 题，本次考试未计入考试记录",
                            fontSize = 12.sp,
                            color = TextMuted,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    } else {
                        Text(
                            text = "全部题目已作答 · 已保存到考试记录",
                            fontSize = 12.sp,
                            color = Success,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (session.submittedAt > 0) {
                        Text(
                            text = "交卷时间：${formatExamTime(session.submittedAt)}",
                            fontSize = 12.sp,
                            color = TextMuted,
                        )
                    }
                }
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(backLabel)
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
    store: AppStore,
    paper: List<Question>,
    session: ExamSession,
    onBack: () -> Unit,
) {
    val state by store.state.collectAsState()
    val compact = LocalConfiguration.current.screenWidthDp < 600
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var wrongOnly by rememberSaveable { mutableStateOf(false) }
    var newTagFor by remember { mutableStateOf<Question?>(null) }
    val items = remember(paper, session, wrongOnly) {
        paper.mapIndexed { position, question -> position to question }
            .filter { (_, question) ->
                !wrongOnly || !Exam.isCorrect(question, session.selections[question.number].orEmpty())
            }
    }

    Scaffold(
        containerColor = AppBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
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
                            store = store,
                            state = state,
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
                            onNewTag = { newTagFor = question },
                        )
                    }
                }
            }
        }
    }

    newTagFor?.let { question ->
        TagNameDialog(
            title = "新建标签",
            confirmText = "创建并添加",
            onDismiss = { newTagFor = null },
            onConfirm = { name ->
                val tag = store.createTag(name)
                if (tag == null) {
                    scope.launch { snackbarHostState.showSnackbar("标签名为空或已存在") }
                } else {
                    store.setTag(question.number, tag.id, true)
                    newTagFor = null
                }
            },
        )
    }
}

@Composable
private fun ReviewCard(
    store: AppStore,
    state: PracticeState,
    position: Int,
    question: Question,
    selected: Set<String>,
    compact: Boolean,
    imageMaxHeight: Dp,
    onNewTag: () -> Unit,
) {
    val correct = Exam.isCorrect(question, selected)
    val orderedOptions = question.displayOptions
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
            Text(
                text = "题目标签",
                fontSize = 12.sp,
                color = TextMuted,
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
            )
            TagSelector(
                store = store,
                state = state,
                question = question,
                onNewTag = onNewTag,
            )
            Spacer(Modifier.height(6.dp))
            ContentBlocks(
                blocks = question.stem,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = if (compact) 15.sp else 17.sp,
                    lineHeight = if (compact) 21.sp else 27.sp,
                ),
            )
            Spacer(Modifier.height(2.dp))
            orderedOptions.forEachIndexed { optionPosition, option ->
                OptionCard(
                    option = option,
                    compact = compact,
                    selected = selected.contains(option.key),
                    correct = question.correctKeys.contains(option.key),
                    wrong = selected.contains(option.key) && !question.correctKeys.contains(option.key),
                    imageMaxHeight = imageMaxHeight,
                    onClick = null,
                    displayKey = Exam.displayKey(question, optionPosition, option),
                )
            }
            Text(
                text = "你的答案：${Exam.displayOriginalAnswer(question, selected)}　正确答案：${Exam.displayOriginalAnswer(question, question.correctKeys)}",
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
