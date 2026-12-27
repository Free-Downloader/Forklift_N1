package com.mihua.practice_question_app.data

import android.content.Context
import java.io.File

/**
 * 应用专属外部目录中，JSON 等数据保存在“应用数据”，全部 DOCX 保存在“导出文档”。
 * 首次启动时迁移旧版“分类题目”目录和“应用数据/题目笔记.docx”，保留已有导出文件。
 */
class AppDirectories(val root: File) {
    val data = File(root, "应用数据")
    val exports = File(root, "导出文档")
    val stateFile = File(data, "刷题进度.json")
    val notesFile = File(data, "题目笔记.json")
    val examRecordsFile = File(data, "考试记录.json")
    val notesExportFile = File(exports, "题目笔记.docx")

    private val legacyExports = File(root, "分类题目")
    private val legacyNotesExportFile = File(data, "题目笔记.docx")

    fun ensure() {
        data.mkdirs()
        migrateLegacyExports()
        exports.mkdirs()
        migrateLegacyNotesExport()
    }

    private fun migrateLegacyExports() {
        if (!legacyExports.isDirectory) return
        if (!exports.exists() && legacyExports.renameTo(exports)) return

        exports.mkdirs()
        legacyExports.listFiles()?.filter(File::isFile)?.forEach { source ->
            moveLegacyFile(source, File(exports, source.name))
        }
        if (legacyExports.listFiles()?.isEmpty() == true) legacyExports.delete()
    }

    private fun migrateLegacyNotesExport() {
        if (legacyNotesExportFile.isFile) moveLegacyFile(legacyNotesExportFile, notesExportFile)
    }

    private fun moveLegacyFile(source: File, target: File) {
        if (target.exists()) {
            // 新位置中的文件优先，旧位置仅清理重复的历史导出，不碰 JSON 数据。
            source.delete()
            return
        }
        target.parentFile?.mkdirs()
        if (source.renameTo(target)) return
        runCatching {
            source.copyTo(target)
            source.delete()
        }
    }

    companion object {
        fun resolve(context: Context): AppDirectories {
            val root = context.getExternalFilesDir(null)
                ?: throw IllegalStateException("无法访问 Android 应用专属外部目录")
            return AppDirectories(root)
        }
    }
}
