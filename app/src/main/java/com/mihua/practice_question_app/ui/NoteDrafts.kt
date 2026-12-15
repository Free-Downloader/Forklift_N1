package com.mihua.practice_question_app.ui

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.listSaver
import com.mihua.practice_question_app.data.QuestionNote

/**
 * 笔记输入的进程内存草稿。由 AppRoot 持有，关闭底部页或切换页面不会清空；
 * rememberSaveable 还会在界面重建时恢复这些文字，但不把草稿写入笔记数据文件。
 */
class NoteDraftController internal constructor(entries: List<String> = emptyList()) {
    private val newNotes = mutableStateMapOf<Int, String>()
    private val edits = mutableStateMapOf<String, String>()

    init {
        entries.chunked(3).forEach { entry ->
            if (entry.size != 3) return@forEach
            val (kind, key, text) = entry
            when (kind) {
                NEW_NOTE -> key.toIntOrNull()?.takeIf { it > 0 }?.let { newNotes[it] = text }
                EDIT_NOTE -> if (key.isNotEmpty()) edits[key] = text
            }
        }
    }

    fun newText(questionNumber: Int): String = newNotes[questionNumber].orEmpty()

    fun setNewText(questionNumber: Int, text: String) {
        newNotes[questionNumber] = text
    }

    fun clearNewText(questionNumber: Int) {
        newNotes.remove(questionNumber)
    }

    fun isEditing(noteId: String): Boolean = edits.containsKey(noteId)

    fun editText(noteId: String): String = edits[noteId].orEmpty()

    fun startEditing(note: QuestionNote) {
        if (!edits.containsKey(note.id)) edits[note.id] = note.text
    }

    fun setEditText(noteId: String, text: String) {
        if (edits.containsKey(noteId)) edits[noteId] = text
    }

    fun finishEditing(noteId: String) {
        edits.remove(noteId)
    }

    internal fun toSaveableList(): List<String> = buildList {
        newNotes.forEach { (number, text) ->
            add(NEW_NOTE)
            add(number.toString())
            add(text)
        }
        edits.forEach { (id, text) ->
            add(EDIT_NOTE)
            add(id)
            add(text)
        }
    }

    private companion object {
        const val NEW_NOTE = "new"
        const val EDIT_NOTE = "edit"
    }
}

val NoteDraftControllerSaver = listSaver<NoteDraftController, String>(
    save = { it.toSaveableList() },
    restore = { NoteDraftController(it) },
)
