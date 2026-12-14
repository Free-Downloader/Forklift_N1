package com.mihua.practice_question_app.data

import android.content.Context
import java.io.File

/**
 * 与 Flutter 版保持同一目录结构：<外部应用专属目录>/应用数据/刷题进度.json 与 <…>/分类题目。
 * 升级安装后旧目录与旧进度文件仍然存在，因此已保存的数据不会丢失。
 */
class AppDirectories(val root: File) {
    val data = File(root, "应用数据")
    val exports = File(root, "分类题目")
    val stateFile = File(data, "刷题进度.json")
    val notesFile = File(data, "题目笔记.json")
    val notesExportFile = File(data, "题目笔记.docx")

    fun ensure() {
        data.mkdirs()
        exports.mkdirs()
    }

    companion object {
        fun resolve(context: Context): AppDirectories {
            val root = context.getExternalFilesDir(null)
                ?: throw IllegalStateException("无法访问 Android 应用专属外部目录")
            return AppDirectories(root)
        }
    }
}
