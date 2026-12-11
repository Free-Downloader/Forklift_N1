package com.mihua.practice_question_app.data

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.random.Random

class AppStore(
    val questions: List<Question>,
    val directories: AppDirectories,
    initialState: PracticeState,
    private val exporter: DocxExporter,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()
    private val exportMutex = Mutex()

    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<PracticeState> = _state.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportError = MutableStateFlow<String?>(null)
    val exportError: StateFlow<String?> = _exportError.asStateFlow()

    private val _lastExportAt = MutableStateFlow<Long?>(null)
    val lastExportAt: StateFlow<Long?> = _lastExportAt.asStateFlow()

    fun tags(state: PracticeState): List<PracticeTag> = state.tags.values.sortedBy { it.name }

    fun tagsFor(state: PracticeState, number: Int): Set<String> =
        state.questionTags[number] ?: emptySet()

    fun answerFor(state: PracticeState, number: Int): AnswerRecord? = state.answers[number]

    fun filteredQuestions(state: PracticeState): List<Question> {
        if (state.untaggedOnly) {
            return questions.filter { tagsFor(state, it.number).isEmpty() }
        }
        if (state.filterTagIds.isEmpty()) return questions
        return questions.filter { question ->
            val actual = tagsFor(state, question.number)
            if (state.matchAll) state.filterTagIds.all(actual::contains)
            else state.filterTagIds.any(actual::contains)
        }
    }

    fun currentIndex(state: PracticeState): Int {
        val index = filteredQuestions(state).indexOfFirst { it.number == state.currentNumber }
        return if (index < 0) 0 else index
    }

    fun currentQuestion(state: PracticeState): Question? =
        filteredQuestions(state).getOrNull(currentIndex(state))

    fun answeredCount(state: PracticeState): Int =
        filteredQuestions(state).count { state.answers.containsKey(it.number) }

    fun setCurrent(number: Int) {
        if (filteredQuestions(_state.value).none { it.number == number }) return
        _state.update { it.copy(currentNumber = number) }
        touch()
    }

    fun next() = step(1)

    fun previous() = step(-1)

    private fun step(offset: Int) {
        val current = _state.value
        val list = filteredQuestions(current)
        if (list.isEmpty()) return
        val index = currentIndex(current)
        val target = (index + offset).coerceIn(0, list.lastIndex)
        if (target != index) {
            _state.update { it.copy(currentNumber = list[target].number) }
            touch()
        }
    }

    fun setFilter(tagIds: Set<String>? = null, untagged: Boolean? = null, matchAll: Boolean? = null) {
        _state.update { current ->
            var next = current
            if (tagIds != null) {
                next = next.copy(filterTagIds = tagIds.filter(current.tags::containsKey).toSet())
                if (tagIds.isNotEmpty()) next = next.copy(untaggedOnly = false)
            }
            if (untagged != null) {
                next = next.copy(untaggedOnly = untagged)
                if (untagged) next = next.copy(filterTagIds = emptySet())
            }
            if (matchAll != null) next = next.copy(matchAll = matchAll)
            val list = filteredQuestions(next)
            if (list.isNotEmpty() && list.none { it.number == next.currentNumber }) {
                next = next.copy(currentNumber = list.first().number)
            }
            next
        }
        touch()
    }

    fun submitAnswer(number: Int, selected: Set<String>) {
        if (selected.isEmpty()) return
        _state.update {
            it.copy(
                answers = it.answers + (number to AnswerRecord(selected, System.currentTimeMillis())),
            )
        }
        touch()
    }

    fun clearAnswer(number: Int) {
        _state.update { it.copy(answers = it.answers - number) }
        touch()
    }

    fun createTag(rawName: String): PracticeTag? {
        val name = rawName.trim()
        val current = _state.value
        if (name.isEmpty() || tags(current).any { it.name.equals(name, ignoreCase = true) }) return null
        val id = "${System.currentTimeMillis() * 1000}-${Random.nextInt(9999)}"
        val tag = PracticeTag(id, name)
        _state.update { it.copy(tags = it.tags + (id to tag)) }
        touch(export = true)
        return tag
    }

    fun renameTag(id: String, rawName: String): Boolean {
        val name = rawName.trim()
        val current = _state.value
        if (current.tags[id] == null || name.isEmpty()) return false
        if (tags(current).any { it.id != id && it.name.equals(name, ignoreCase = true) }) return false
        _state.update { it.copy(tags = it.tags + (id to PracticeTag(id, name))) }
        touch(export = true)
        return true
    }

    fun deleteTag(id: String) {
        _state.update { current ->
            current.copy(
                tags = current.tags - id,
                filterTagIds = current.filterTagIds - id,
                questionTags = current.questionTags.mapNotNull { (number, ids) ->
                    val remaining = ids - id
                    if (remaining.isEmpty()) null else number to remaining
                }.toMap(),
            )
        }
        touch(export = true)
    }

    fun setTag(number: Int, id: String, enabled: Boolean) {
        _state.update { current ->
            val updated = tagsFor(current, number).toMutableSet().apply {
                if (enabled) add(id) else remove(id)
            }
            val questionTags = if (updated.isEmpty()) {
                current.questionTags - number
            } else {
                current.questionTags + (number to updated)
            }
            current.copy(questionTags = questionTags)
        }
        touch(export = true)
    }

    fun queueExport() {
        scope.launch { runCatching { exportAll() } }
    }

    suspend fun exportAll() {
        _isExporting.value = true
        _exportError.value = null
        try {
            exportMutex.withLock {
                exporter.exportAll(questions, _state.value)
                _lastExportAt.value = System.currentTimeMillis()
            }
        } catch (error: Exception) {
            _exportError.value = error.toString()
            throw error
        } finally {
            _isExporting.value = false
        }
    }

    suspend fun applySyncedState(json: JSONObject) {
        _state.value = PracticeState.fromJson(json)
        save()
    }

    suspend fun saveNow() = save()

    private fun touch(export: Boolean = false) {
        _state.update { it.copy(updatedAt = System.currentTimeMillis()) }
        scope.launch {
            save()
            if (export) queueExport()
        }
    }

    private suspend fun save() {
        saveMutex.withLock {
            try {
                val temp = File("${directories.stateFile.path}.tmp")
                temp.writeText(_state.value.toJson().toString(), Charsets.UTF_8)
                if (!temp.renameTo(directories.stateFile)) {
                    directories.stateFile.delete()
                    temp.renameTo(directories.stateFile)
                }
            } catch (error: Exception) {
                Log.e(TAG, "保存刷题进度失败", error)
            }
        }
    }

    companion object {
        private const val TAG = "AppStore"

        suspend fun load(
            questions: List<Question>,
            directories: AppDirectories,
            exporter: DocxExporter,
        ): AppStore = withContext(Dispatchers.IO) {
            directories.ensure()
            var state = PracticeState()
            if (directories.stateFile.exists()) {
                state = try {
                    PracticeState.fromJson(JSONObject(directories.stateFile.readText(Charsets.UTF_8)))
                } catch (error: Exception) {
                    val backup = File("${directories.stateFile.path}.损坏备份")
                    directories.stateFile.copyTo(backup, overwrite = true)
                    PracticeState()
                }
            }
            if (questions.none { it.number == state.currentNumber }) {
                state = state.copy(currentNumber = questions.first().number)
            }
            AppStore(questions, directories, state, exporter)
        }
    }
}
