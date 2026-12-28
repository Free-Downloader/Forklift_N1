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
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.random.Random

class AppStore(
    val questions: List<Question>,
    val directories: AppDirectories,
    initialState: PracticeState,
    private val exporter: DocxExporter,
    initialNotes: List<QuestionNote> = emptyList(),
    initialExamRecords: List<ExamRecord> = emptyList(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()
    private val notesSaveMutex = Mutex()
    private val examRecordsSaveMutex = Mutex()
    private val exportMutex = Mutex()
    private var lastPersistedNotes: List<QuestionNote>? = null
    private var lastPersistedExamRecords: List<ExamRecord>? = null

    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<PracticeState> = _state.asStateFlow()

    private val _notes = MutableStateFlow(initialNotes)
    val notes: StateFlow<List<QuestionNote>> = _notes.asStateFlow()

    private val _examRecords = MutableStateFlow(
        initialExamRecords.sortedByDescending { it.session.submittedAt },
    )
    val examRecords: StateFlow<List<ExamRecord>> = _examRecords.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportError = MutableStateFlow<String?>(null)
    val exportError: StateFlow<String?> = _exportError.asStateFlow()

    private val _lastExportAt = MutableStateFlow<Long?>(null)
    val lastExportAt: StateFlow<Long?> = _lastExportAt.asStateFlow()

    private val _isNotesExporting = MutableStateFlow(false)
    val isNotesExporting: StateFlow<Boolean> = _isNotesExporting.asStateFlow()

    private val _notesExportError = MutableStateFlow<String?>(null)
    val notesExportError: StateFlow<String?> = _notesExportError.asStateFlow()

    fun tags(state: PracticeState): List<PracticeTag> = state.tags.values.sortedBy { it.name }

    fun tagsFor(state: PracticeState, number: Int): Set<String> =
        state.questionTags[number] ?: emptySet()

    fun answerFor(state: PracticeState, number: Int): AnswerRecord? = state.answers[number]

    fun notesFor(number: Int): List<QuestionNote> = _notes.value
        .filter { number in it.questionNumbers }
        .sortedWith(compareBy(QuestionNote::originNumber, QuestionNote::createdAt, QuestionNote::id))

    fun filteredQuestions(state: PracticeState): List<Question> {
        val allNumbers = questions.mapTo(mutableSetOf()) { it.number }
        val tagNumbers = state.tags.keys.associateWith { id ->
            questions.mapNotNullTo(mutableSetOf()) { question ->
                question.number.takeIf { tagsFor(state, question.number).contains(id) }
            }
        }
        val selected = state.filterExpression.evaluate(allNumbers, tagNumbers)
        return questions.filter { it.number in selected }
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

    /** 保留旧界面和旧数据使用的筛选入口，同时生成等价的集合表达式。 */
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
            next = next.withFilterExpression(
                QuestionFilter.fromLegacy(next.filterTagIds, next.untaggedOnly, next.matchAll),
            )
            next.ensureCurrentInRange()
        }
        touch()
    }

    fun setFilterExpression(filter: QuestionFilter) {
        _state.update { current ->
            current.withFilterExpression(sanitizeFilter(filter, current.tags.keys)).ensureCurrentInRange()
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

    /** 仅保存全部题目均已作答的已交卷考试，同一考试重复提交不会生成重复记录。 */
    fun recordExam(session: ExamSession): Boolean {
        if (!session.submitted || !session.isComplete) return false
        val byNumber = questions.associateBy { it.number }
        val paper = session.numbers.mapNotNull { byNumber[it] }
        if (paper.size != session.numbers.size || paper.map { it.number }.toSet().size != paper.size) return false
        if (_examRecords.value.any { it.session.id == session.id }) return false

        val record = ExamRecord(session, Exam.score(paper, session.selections))
        _examRecords.update { records ->
            (listOf(record) + records).sortedByDescending { it.session.submittedAt }
        }
        saveExamRecordsAsync()
        return true
    }

    /** 只清除当前集合范围内的答题进度，并将起点重置到该范围第一题。 */
    fun clearProgressInCurrentFilter(): Int {
        val current = _state.value
        val range = filteredQuestions(current)
        val numbers = range.mapTo(mutableSetOf()) { it.number }
        val cleared = numbers.count { current.answers.containsKey(it) }
        _state.update {
            it.copy(
                answers = it.answers.filterKeys { number -> number !in numbers },
                currentNumber = range.firstOrNull()?.number ?: it.currentNumber,
            )
        }
        touch()
        return cleared
    }

    fun createNote(originNumber: Int, rawText: String): QuestionNote? {
        val text = rawText.trim()
        if (text.isEmpty() || questions.none { it.number == originNumber }) return null
        val now = System.currentTimeMillis()
        val note = QuestionNote(
            id = "${now * 1000}-${Random.nextInt(9999)}",
            text = text,
            originNumber = originNumber,
            questionNumbers = setOf(originNumber),
            createdAt = now,
            updatedAt = now,
        )
        _notes.update { it + note }
        saveNotesAsync()
        return note
    }

    /** 修改正文时保留笔记身份、原题号、关联题和创建时间，并走同一自动导出链。 */
    fun updateNote(id: String, rawText: String): Boolean {
        val text = rawText.trim()
        if (text.isEmpty()) return false
        var updated = false
        _notes.update { notes ->
            notes.map { note ->
                if (note.id == id) {
                    updated = true
                    note.copy(text = text, updatedAt = System.currentTimeMillis())
                } else {
                    note
                }
            }
        }
        if (updated) saveNotesAsync()
        return updated
    }

    /** 删除整条笔记及其全部题目关联，并通过同一链路保存 JSON、更新 DOCX。 */
    fun deleteNote(id: String): Boolean {
        var deleted = false
        _notes.update { notes ->
            notes.filterNot { note ->
                if (note.id == id) {
                    deleted = true
                    true
                } else {
                    false
                }
            }
        }
        if (deleted) saveNotesAsync()
        return deleted
    }

    /** 将已有笔记关联到另一道题，不复制正文，也不改变原记录题。 */
    fun linkNote(id: String, number: Int): Boolean {
        if (questions.none { it.number == number }) return false
        val note = _notes.value.firstOrNull { it.id == id } ?: return false
        if (number in note.questionNumbers) return false
        _notes.update { notes ->
            notes.map {
                if (it.id == id) {
                    it.copy(questionNumbers = it.questionNumbers + number, updatedAt = System.currentTimeMillis())
                } else {
                    it
                }
            }
        }
        saveNotesAsync()
        return true
    }

    /** 仅允许移除后续关联，最初记录题始终保留，避免笔记失去来源。 */
    fun unlinkNote(id: String, number: Int): Boolean {
        val note = _notes.value.firstOrNull { it.id == id } ?: return false
        if (number == note.originNumber || number !in note.questionNumbers) return false
        _notes.update { notes ->
            notes.map {
                if (it.id == id) {
                    it.copy(questionNumbers = it.questionNumbers - number, updatedAt = System.currentTimeMillis())
                } else {
                    it
                }
            }
        }
        saveNotesAsync()
        return true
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
            val remainingTags = current.tags - id
            val remainingTerms = current.filterExpression.terms.mapNotNull { term ->
                if (term.set.kind == QuestionSetRef.TAG && term.set.tagId == id) {
                    null
                } else if (term.universe.kind == QuestionSetRef.TAG && term.universe.tagId == id) {
                    term.copy(universe = QuestionSetRef.all())
                } else {
                    term
                }
            }
            val filter = QuestionFilter(remainingTerms.ifEmpty { listOf(QuestionSetTerm()) })
            current.copy(
                tags = remainingTags,
                questionTags = current.questionTags.mapNotNull { (number, ids) ->
                    val remaining = ids - id
                    if (remaining.isEmpty()) null else number to remaining
                }.toMap(),
            ).withFilterExpression(filter).ensureCurrentInRange()
        }
        touch(export = true)
    }

    fun setTag(number: Int, id: String, enabled: Boolean) {
        _state.update { current ->
            val previousRange = filteredQuestions(current)
            val previousIndex = previousRange.indexOfFirst { it.number == current.currentNumber }
            val updated = tagsFor(current, number).toMutableSet().apply {
                if (enabled) add(id) else remove(id)
            }
            val questionTags = if (updated.isEmpty()) {
                current.questionTags - number
            } else {
                current.questionTags + (number to updated)
            }
            val updatedState = current.copy(questionTags = questionTags)
            val updatedRange = filteredQuestions(updatedState)
            if (updatedRange.isNotEmpty() && updatedRange.none { it.number == current.currentNumber }) {
                val updatedNumbers = updatedRange.mapTo(mutableSetOf()) { it.number }
                // 当前题被移出范围时，优先进入原范围的下一题；末尾被移除时回退到最近的上一题。
                val nextNumber = previousRange.drop(previousIndex + 1)
                    .firstOrNull { it.number in updatedNumbers }?.number
                    ?: previousRange.take(previousIndex.coerceAtLeast(0)).asReversed()
                        .firstOrNull { it.number in updatedNumbers }?.number
                    ?: updatedRange.first().number
                updatedState.copy(currentNumber = nextNumber)
            } else {
                updatedState
            }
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

    private fun PracticeState.ensureCurrentInRange(): PracticeState {
        val list = filteredQuestions(this)
        return if (list.isNotEmpty() && list.none { it.number == currentNumber }) {
            copy(currentNumber = list.first().number)
        } else {
            this
        }
    }

    private fun PracticeState.withFilterExpression(filter: QuestionFilter): PracticeState {
        val terms = filter.terms
        val isAll = terms.size == 1 && terms[0] == QuestionSetTerm()
        val isUntagged = terms.size == 1 &&
            terms[0] == QuestionSetTerm(set = QuestionSetRef.untagged())
        val simpleTags = terms.isNotEmpty() && terms.all {
            !it.complement && it.set.kind == QuestionSetRef.TAG
        } && terms.drop(1).map { it.operator }.distinct().size <= 1
        val intersection = terms.drop(1).firstOrNull()?.operator == QuestionSetTerm.INTERSECT
        return copy(
            filterExpression = filter,
            filterTagIds = if (simpleTags) terms.map { it.set.tagId!! }.toSet() else emptySet(),
            untaggedOnly = isUntagged,
            matchAll = if (simpleTags) intersection else true,
        ).let {
            if (isAll || isUntagged) it.copy(filterTagIds = emptySet()) else it
        }
    }

    private fun sanitizeFilter(filter: QuestionFilter, validTagIds: Set<String>): QuestionFilter {
        val terms = filter.terms.mapNotNull { term ->
            val validSet = when (term.set.kind) {
                QuestionSetRef.ALL, QuestionSetRef.UNTAGGED -> true
                QuestionSetRef.TAG -> term.set.tagId?.let(validTagIds::contains) == true
                else -> false
            }
            if (!validSet) return@mapNotNull null
            val validUniverse = term.universe.kind != QuestionSetRef.TAG ||
                term.universe.tagId?.let(validTagIds::contains) == true
            if (validUniverse) term else term.copy(universe = QuestionSetRef.all())
        }
        return QuestionFilter(terms.ifEmpty { listOf(QuestionSetTerm()) })
    }

    private fun touch(export: Boolean = false) {
        _state.update { it.copy(updatedAt = System.currentTimeMillis()) }
        scope.launch {
            save()
            if (export) queueExport()
        }
    }

    private suspend fun save() {
        saveMutex.withLock {
            runCatching {
                writeAtomically(directories.stateFile, _state.value.toJson().toString())
            }.onFailure { Log.e(TAG, "保存刷题进度失败", it) }
        }
    }

    private fun saveExamRecordsAsync() {
        scope.launch {
            examRecordsSaveMutex.withLock {
                val snapshot = _examRecords.value
                if (snapshot == lastPersistedExamRecords) return@withLock
                val content = JSONObject()
                    .put("version", 1)
                    .put("records", org.json.JSONArray().apply {
                        snapshot.forEach { put(it.toJson()) }
                    })
                    .toString()
                runCatching {
                    writeAtomically(directories.examRecordsFile, content)
                    lastPersistedExamRecords = snapshot
                }.onFailure { Log.e(TAG, "保存考试记录失败", it) }
            }
        }
    }

    private fun saveNotesAsync() {
        scope.launch {
            // 串行读取同一快照并依次写 JSON、DOCX，杜绝较旧任务后完成而覆盖新笔记。
            notesSaveMutex.withLock {
                val snapshot = _notes.value.sortedWith(
                    compareBy(QuestionNote::originNumber, QuestionNote::createdAt, QuestionNote::id),
                )
                // 连续操作可能排入多个任务；前一个任务已保存相同快照时无需重复写文档。
                if (snapshot == lastPersistedNotes) return@withLock
                _notesExportError.value = null
                val content = JSONObject()
                    .put("version", 1)
                    .put("notes", org.json.JSONArray().apply {
                        snapshot.forEach { put(it.toJson()) }
                    })
                    .toString()
                try {
                    writeAtomically(directories.notesFile, content)
                } catch (error: Exception) {
                    Log.e(TAG, "保存题目笔记失败", error)
                    _notesExportError.value = "数据保存失败：${error.message ?: error.toString()}"
                    return@withLock
                }

                _isNotesExporting.value = true
                try {
                    exportMutex.withLock {
                        exporter.exportNotes(snapshot)
                    }
                    lastPersistedNotes = snapshot
                    _lastExportAt.value = System.currentTimeMillis()
                } catch (error: Exception) {
                    Log.e(TAG, "自动导出题目笔记失败", error)
                    _notesExportError.value = error.message ?: error.toString()
                } finally {
                    _isNotesExporting.value = false
                }
            }
        }
    }

    private fun writeAtomically(file: File, content: String) {
        file.parentFile?.mkdirs()
        val temp = File("${file.path}.tmp")
        try {
            temp.writeText(content, Charsets.UTF_8)
            try {
                Files.move(
                    temp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            temp.delete()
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
            if (questions.isNotEmpty() && questions.none { it.number == state.currentNumber }) {
                state = state.copy(currentNumber = questions.first().number)
            }
            val notes = loadNotes(directories.notesFile, questions.mapTo(mutableSetOf()) { it.number })
            val examRecords = loadExamRecords(directories.examRecordsFile, questions)
            val store = AppStore(questions, directories, state, exporter, notes, examRecords)
            // 升级目录或导出格式后，启动时即用现有 JSON 重建笔记 DOCX。
            if (notes.isNotEmpty()) store.saveNotesAsync()
            store
        }

        private fun loadExamRecords(file: File, questions: List<Question>): List<ExamRecord> {
            if (!file.exists()) return emptyList()
            return try {
                val array = JSONObject(file.readText(Charsets.UTF_8)).optJSONArray("records")
                val byNumber = questions.associateBy { it.number }
                buildList<ExamRecord> {
                    for (index in 0 until (array?.length() ?: 0)) {
                        val record = array?.optJSONObject(index)?.let(ExamRecord::fromJson) ?: continue
                        val session = record.session
                        val paper = session.numbers.mapNotNull { byNumber[it] }
                        if (!session.submitted || !session.isComplete || paper.size != session.numbers.size) continue
                        if (this.any { existing -> existing.session.id == record.session.id }) continue
                        add(record.copy(score = Exam.score(paper, session.selections)))
                    }
                }.sortedByDescending { it.session.submittedAt }
            } catch (error: Exception) {
                file.copyTo(File("${file.path}.损坏备份"), overwrite = true)
                emptyList()
            }
        }

        private fun loadNotes(file: File, validNumbers: Set<Int>): List<QuestionNote> {
            if (!file.exists()) return emptyList()
            return try {
                val array = JSONObject(file.readText(Charsets.UTF_8)).optJSONArray("notes")
                buildList {
                    for (index in 0 until (array?.length() ?: 0)) {
                        val note = array?.optJSONObject(index)?.let(QuestionNote::fromJson) ?: continue
                        if (note.originNumber !in validNumbers) continue
                        add(note.copy(questionNumbers = note.questionNumbers.filter { it in validNumbers }.toSet() + note.originNumber))
                    }
                }
            } catch (error: Exception) {
                file.copyTo(File("${file.path}.损坏备份"), overwrite = true)
                emptyList()
            }
        }
    }
}
