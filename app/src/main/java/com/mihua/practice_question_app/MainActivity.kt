package com.mihua.practice_question_app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mihua.practice_question_app.data.AppDirectories
import com.mihua.practice_question_app.data.AppStore
import com.mihua.practice_question_app.data.AssetImages
import com.mihua.practice_question_app.data.DocxExporter
import com.mihua.practice_question_app.data.QuestionRepository
import com.mihua.practice_question_app.ui.HomeShell
import com.mihua.practice_question_app.ui.LocalAssetImages
import com.mihua.practice_question_app.ui.NoteDraftController
import com.mihua.practice_question_app.ui.NoteDraftControllerSaver
import com.mihua.practice_question_app.ui.theme.叉车N1刷题Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val images = AssetImages(assets)
        setContent {
            叉车N1刷题Theme {
                AppRoot(images)
            }
        }
    }
}

@Composable
private fun AppRoot(images: AssetImages) {
    val context = LocalContext.current
    var store by remember { mutableStateOf<AppStore?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    val noteDrafts = rememberSaveable(saver = NoteDraftControllerSaver) { NoteDraftController() }

    LaunchedEffect(Unit) {
        runCatching {
            val questions = withContext(Dispatchers.IO) { QuestionRepository(images).load() }
            val directories = AppDirectories.resolve(context)
            AppStore.load(questions, directories, DocxExporter(directories, images))
        }.onSuccess { store = it }
            .onFailure { failure = it.toString() }
    }

    when {
        failure != null -> Message("应用启动失败\n$failure")
        store == null -> Message("正在加载题库…", loading = true)
        else -> {
            val current = store!!
            CompositionLocalProvider(LocalAssetImages provides images) {
                HomeShell(store = current, noteDrafts = noteDrafts)
            }
        }
    }
}

@Composable
private fun Message(text: String, loading: Boolean = false) {
    Scaffold { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (loading) {
                    CircularProgressIndicator()
                }
                Text(text = text, textAlign = TextAlign.Center, modifier = Modifier.padding(28.dp))
            }
        }
    }
}
