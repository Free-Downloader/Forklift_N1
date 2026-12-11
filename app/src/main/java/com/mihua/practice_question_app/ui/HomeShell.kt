package com.mihua.practice_question_app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.ui.theme.AppBackground
import com.mihua.practice_question_app.ui.theme.Teal
import com.mihua.practice_question_app.ui.theme.TealSoft

private data class Destination(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

private val destinations = listOf(
    Destination("刷题", Icons.Outlined.MenuBook, Icons.Filled.MenuBook),
    Destination("题目", Icons.Outlined.GridView, Icons.Filled.GridView),
    Destination("标签", Icons.Outlined.Sell, Icons.Filled.Sell),
    Destination("考试", Icons.Outlined.Quiz, Icons.Filled.Quiz),
)

private const val ExamTab = 3

@Composable
fun HomeShell(store: AppStore) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    var selection by remember { mutableStateOf(emptySet<String>()) }
    var query by rememberSaveable { mutableStateOf("") }
    var answeredFilter by rememberSaveable { mutableStateOf("全部") }
    val exam = rememberSaveable(saver = ExamControllerSaver) { ExamController() }
    var leavingTo by remember { mutableStateOf<Int?>(null) }

    val openTab = { target: Int ->
        when {
            target == index -> Unit
            index == ExamTab && exam.inProgress -> leavingTo = target
            else -> index = target
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val desktop = maxWidth >= 900.dp
        Scaffold(
            containerColor = AppBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!desktop) {
                    NavigationBar {
                        destinations.forEachIndexed { position, destination ->
                            NavigationBarItem(
                                selected = index == position,
                                onClick = { openTab(position) },
                                icon = {
                                    Icon(
                                        imageVector = if (index == position) {
                                            destination.selectedIcon
                                        } else {
                                            destination.icon
                                        },
                                        contentDescription = null,
                                    )
                                },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Row(
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(
                        if (desktop) WindowInsets(0, 0, 0, 0) else WindowInsets.navigationBars,
                    )
                    .fillMaxSize(),
            ) {
                if (desktop) {
                    NavigationRail(
                        header = {
                            Box(
                                modifier = Modifier
                                    .padding(top = 12.dp, bottom = 28.dp)
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(TealSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.FactCheck, contentDescription = null, tint = Teal)
                            }
                        },
                    ) {
                        destinations.forEachIndexed { position, destination ->
                            NavigationRailItem(
                                selected = index == position,
                                onClick = { openTab(position) },
                                icon = {
                                    Icon(
                                        imageVector = if (index == position) {
                                            destination.selectedIcon
                                        } else {
                                            destination.icon
                                        },
                                        contentDescription = null,
                                    )
                                },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                    VerticalDivider()
                }
                Box(modifier = Modifier.weight(1f)) {
                    when (index) {
                        0 -> PracticeScreen(
                            store = store,
                            selection = selection,
                            onSelectionChange = { selection = it },
                        )
                        1 -> QuestionsScreen(
                            store = store,
                            query = query,
                            onQueryChange = { query = it },
                            answeredFilter = answeredFilter,
                            onAnsweredFilterChange = { answeredFilter = it },
                            onOpen = { index = 0 },
                        )
                        2 -> TagsScreen(store = store, onOpen = { index = 0 })
                        ExamTab -> ExamScreen(store = store, controller = exam)
                    }
                }
            }
        }
    }

    val target = leavingTo
    if (target != null) {
        AlertDialog(
            onDismissRequest = { leavingTo = null },
            title = { Text("考试进行中") },
            text = { Text("模拟考试尚未交卷，离开后作答进度会保留，随时可以回到「考试」继续。") },
            confirmButton = {
                Button(
                    onClick = {
                        index = target
                        leavingTo = null
                    },
                ) { Text("离开考试") }
            },
            dismissButton = {
                TextButton(onClick = { leavingTo = null }) { Text("继续考试") }
            },
        )
    }
}
