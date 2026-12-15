package com.mihua.practice_question_app.data

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

/** 分类题目与笔记的 Word 文档生成器，分类分组和文件名保持旧版格式。 */
class DocxExporter(
    private val directories: AppDirectories,
    private val images: ImageSource,
) {

    fun exportAll(questions: List<Question>, state: PracticeState): List<File> {
        directories.exports.mkdirs()
        val groups = linkedMapOf<String, List<Question>>()
        val sortedTags = state.tags.values.sortedBy { it.name }
        for (tag in sortedTags) {
            groups[tag.name] = questions.filter { state.questionTags[it.number]?.contains(tag.id) == true }
        }
        groups["未打标签"] = questions.filter { state.questionTags[it.number]?.isEmpty() ?: true }

        // 多标签题目还会进入对应的组合标签文档，保持旧版分组兼容。
        val combinations = linkedMapOf<String, Set<String>>()
        for (question in questions) {
            val ids = (state.questionTags[question.number] ?: emptySet())
                .filter(state.tags::containsKey)
                .sortedBy { state.tags.getValue(it).name }
            if (ids.size < 2) continue
            for (mask in 1 until (1 shl ids.size)) {
                if (Integer.bitCount(mask) < 2) continue
                val combination = ids.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.toSet()
                combinations[combination.sorted().joinToString("|")] = combination
            }
        }
        for (combination in combinations.values) {
            val title = combination.map { state.tags.getValue(it).name }.sorted().joinToString("＋")
            groups[title] = questions.filter { question ->
                val actual = state.questionTags[question.number] ?: emptySet()
                combination.all(actual::contains)
            }
        }

        directories.exports.listFiles()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".docx") }
            ?.forEach { it.delete() }

        val written = mutableListOf<File>()
        for ((title, group) in groups) {
            if (group.isEmpty()) continue
            val file = File(directories.exports, "${safeFileName(title)}.docx")
            writeAtomically(file, buildQuestionDocument(title, group.sortedBy { it.number }))
            written += file
        }
        return written
    }

    /** 每条共享笔记只导出一次，并明确区分最初记录题和后续关联题。 */
    fun exportNotes(notes: List<QuestionNote>, questions: List<Question>): File {
        directories.data.mkdirs()
        val byNumber = questions.associateBy { it.number }
        val sorted = notes.sortedWith(
            compareBy(QuestionNote::originNumber, QuestionNote::createdAt, QuestionNote::id),
        )
        val body = StringBuilder()
        body.append(paragraph(run("题目笔记", bold = true, size = 32)))
        body.append(
            paragraph(
                run(
                    "共 ${sorted.size} 条笔记｜涉及 ${sorted.flatMap { it.questionNumbers }.toSet().size} 道题",
                    color = "64748B",
                ),
            ),
        )
        if (sorted.isEmpty()) {
            body.append(paragraph(run("还没有记录笔记。")))
        }
        sorted.forEachIndexed { index, note ->
            body.append(paragraph(run("笔记 ${index + 1}", bold = true, size = 27), spacingBefore = 280))
            body.append(
                paragraph(
                    run("记录时间：${noteDate(note.createdAt)}", size = 19, color = "64748B"),
                ),
            )
            note.text.split(Regex("\\r\\n|\\r|\\n")).forEach { line ->
                body.append(paragraph(run(line)))
            }
            body.append(
                paragraph(
                    run("记录题目：${questionLabel(note.originNumber, byNumber)}", bold = true, color = "0F766E"),
                    spacingBefore = 100,
                ),
            )
            byNumber[note.originNumber]?.let { question ->
                val preview = QuestionSearch.stemText(question).take(160)
                if (preview.isNotEmpty()) {
                    body.append(paragraph(run("原题摘要：$preview", size = 19, color = "64748B")))
                }
            }
            val linked = note.linkedNumbers.sorted()
            if (linked.isNotEmpty()) {
                body.append(
                    paragraph(
                        run(
                            "关联题目：${linked.joinToString("；") { questionLabel(it, byNumber) }}",
                            bold = true,
                            color = "B45309",
                        ),
                    ),
                )
            }
        }
        body.append(SECTION_PROPERTIES)
        val file = directories.notesExportFile
        writeAtomically(file, createDocx(body.toString(), StringBuilder(), emptyList()))
        return file
    }

    private fun questionLabel(number: Int, byNumber: Map<Int, Question>): String {
        val type = byNumber[number]?.type?.let { " [$it]" }.orEmpty()
        return "第 $number 题$type"
    }

    private fun noteDate(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(timestamp))

    private fun coreProperties(): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date())
        return CORE_PROPERTIES.replace("{{NOW}}", timestamp)
    }

    private fun buildQuestionDocument(title: String, questions: List<Question>): ByteArray {
        val body = StringBuilder()
        val relationships = StringBuilder()
        val media = mutableListOf<Pair<String, ByteArray>>()
        var relationshipId = 1

        body.append(paragraph(run(title, bold = true, size = 32)))
        body.append(paragraph(run("共 ${questions.size} 题｜保留原题号", color = "64748B")))
        for (question in questions) {
            val hasImages = (question.stem + question.options.flatMap { it.images + it.extra })
                .any(ContentBlock::isImage)
            val background = if (hasImages) IMAGE_QUESTION_BACKGROUND else null
            body.append(
                paragraph(
                    run("${question.number}. [${question.type}]", bold = true, size = 25),
                    spacingBefore = 280,
                    background = background,
                ),
            )
            for (block in question.stem) {
                relationshipId = writeBlock(body, relationships, media, block, relationshipId, background)
            }
            for (option in question.options) {
                body.append(paragraph(run("${option.key}. ${option.text}"), background = background))
                for (block in option.images + option.extra) {
                    relationshipId = writeBlock(body, relationships, media, block, relationshipId, background)
                }
            }
            val judgmentIsCorrect = question.isJudgment &&
                (question.answer.trim() == "正确" || question.answer.trim() == "对")
            val answer = if (question.isJudgment) {
                if (judgmentIsCorrect) "对" else "错"
            } else {
                question.answer
            }
            val answerColor = if (question.isJudgment && judgmentIsCorrect) CORRECT_GREEN else ANSWER_RED
            body.append(
                paragraph(
                    run("答案：$answer", bold = true, color = answerColor),
                    background = background,
                ),
            )
            // 按新格式不导出解析；题干、选项、图片和答案均保留。
        }
        body.append(SECTION_PROPERTIES)
        return createDocx(body.toString(), relationships, media)
    }

    private fun createDocx(
        body: String,
        relationships: StringBuilder,
        media: List<Pair<String, ByteArray>>,
    ): ByteArray {
        val document = XML_HEADER +
            "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" " +
            "xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\" " +
            "xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" " +
            "xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">" +
            "<w:body>$body</w:body></w:document>"
        val documentRelationships = XML_HEADER +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rIdStyles\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
            relationships +
            "</Relationships>"

        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            // 固定条目长度并使用 STORED，避免部分手机 Office 软件无法读取流式数据描述符。
            zip.putText("[Content_Types].xml", CONTENT_TYPES)
            zip.putText("_rels/.rels", ROOT_RELATIONSHIPS)
            zip.putText("word/document.xml", document)
            zip.putText("word/_rels/document.xml.rels", documentRelationships)
            zip.putText("word/styles.xml", STYLES)
            // Word 会校验根关系中的核心/扩展属性；缺少这些部件会直接提示“文件内容损坏”。
            zip.putText("docProps/core.xml", coreProperties())
            zip.putText("docProps/app.xml", APP_PROPERTIES)
            for ((name, bytes) in media) {
                zip.putBytes(name, bytes)
            }
        }
        return output.toByteArray()
    }

    private fun writeBlock(
        body: StringBuilder,
        relationships: StringBuilder,
        media: MutableList<Pair<String, ByteArray>>,
        block: ContentBlock,
        relationshipId: Int,
        background: String?,
    ): Int {
        if (!block.isImage) {
            body.append(paragraph(run(block.text.orEmpty()), background = background))
            return relationshipId
        }
        val path = block.path.orEmpty()
        val bytes = images.bytes(path)
        // 题库中部分 .jpg 文件实际存储的是 PNG。扩展名必须与真实格式一致，
        // 否则 Word 会按错误的 ContentType 解码并判定整个文档损坏。
        val extension = when {
            bytes.size >= 8 && PNG_SIGNATURE.indices.all { bytes[it] == PNG_SIGNATURE[it] } -> ".png"
            bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte() -> ".jpg"
            else -> path.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".${it.lowercase()}" }
        }
        val name = "image$relationshipId$extension"
        media += "word/media/$name" to bytes
        relationships.append(
            "<Relationship Id=\"rId$relationshipId\" " +
                "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" " +
                "Target=\"media/$name\"/>",
        )
        val cx = ((block.width ?: 320.0) * EMU_PER_PIXEL).roundToInt()
        val cy = ((block.height ?: 240.0) * EMU_PER_PIXEL).roundToInt()
        val drawing = "<w:r><w:drawing><wp:inline>" +
            "<wp:extent cx=\"$cx\" cy=\"$cy\"/><wp:effectExtent l=\"0\" t=\"0\" r=\"0\" b=\"0\"/>" +
            "<wp:docPr id=\"$relationshipId\" name=\"图片 $relationshipId\"/>" +
            "<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">" +
            "<pic:pic><pic:nvPicPr><pic:cNvPr id=\"0\" name=\"$name\"/><pic:cNvPicPr/></pic:nvPicPr>" +
            "<pic:blipFill><a:blip r:embed=\"rId$relationshipId\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>" +
            "<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"$cx\" cy=\"$cy\"/>" +
            "</a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr></pic:pic>" +
            "</a:graphicData></a:graphic></wp:inline></w:drawing></w:r>"
        body.append(paragraph(drawing, background = background))
        return relationshipId + 1
    }

    private fun writeAtomically(file: File, bytes: ByteArray) {
        file.parentFile?.mkdirs()
        val temp = File("${file.path}.tmp")
        try {
            temp.writeBytes(bytes)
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

    private fun ZipOutputStream.putText(name: String, content: String) {
        putBytes(name, content.toByteArray(Charsets.UTF_8))
    }

    private fun ZipOutputStream.putBytes(name: String, bytes: ByteArray) {
        val checksum = CRC32().apply { update(bytes) }
        val entry = ZipEntry(name).apply {
            method = ZipEntry.STORED
            size = bytes.size.toLong()
            compressedSize = bytes.size.toLong()
            crc = checksum.value
        }
        putNextEntry(entry)
        write(bytes)
        closeEntry()
    }

    private fun paragraph(content: String, spacingBefore: Int = 0, background: String? = null): String {
        val shading = background?.let { "<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"$it\"/>" }.orEmpty()
        return "<w:p><w:pPr>$shading<w:spacing w:before=\"$spacingBefore\" w:after=\"100\" w:line=\"320\" " +
            "w:lineRule=\"auto\"/></w:pPr>$content</w:p>"
    }

    private fun run(text: String, bold: Boolean = false, size: Int = 22, color: String = "0F172A") =
        "<w:r><w:rPr>${if (bold) "<w:b/>" else ""}<w:color w:val=\"$color\"/><w:sz w:val=\"$size\"/></w:rPr>" +
            "<w:t xml:space=\"preserve\">${escape(text)}</w:t></w:r>"

    private fun escape(value: String): String {
        // XML 1.0 不允许大部分控制字符和孤立代理项；粘贴的笔记也可能包含这些字符。
        val validText = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            val codePoint = value.codePointAt(index)
            index += Character.charCount(codePoint)
            val valid = codePoint == 0x9 || codePoint == 0xA || codePoint == 0xD ||
                codePoint in 0x20..0xD7FF || codePoint in 0xE000..0xFFFD ||
                codePoint in 0x10000..0x10FFFF
            if (valid) validText.appendCodePoint(codePoint)
        }
        return validText.toString()
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun safeFileName(name: String) =
        name.replace(Regex("[<>:\"/\\\\|?*\\u0000-\\u001F]"), "_").trim()

    private companion object {
        const val EMU_PER_PIXEL = 9525
        const val ANSWER_RED = "FF0000"
        const val CORRECT_GREEN = "008000"
        const val IMAGE_QUESTION_BACKGROUND = "FECACA"
        val PNG_SIGNATURE = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        )

        const val XML_HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"

        const val SECTION_PROPERTIES =
            "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>" +
                "<w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\" " +
                "w:header=\"708\" w:footer=\"708\" w:gutter=\"0\"/></w:sectPr>"

        const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Default Extension="png" ContentType="image/png"/>
<Default Extension="jpg" ContentType="image/jpeg"/>
<Default Extension="jpeg" ContentType="image/jpeg"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
<Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>
<Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>
</Types>"""

        const val ROOT_RELATIONSHIPS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Microsoft YaHei" w:eastAsia="微软雅黑" w:hAnsi="Microsoft YaHei"/><w:sz w:val="22"/></w:rPr></w:rPrDefault></w:docDefaults>
<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
</w:styles>"""

        const val CORE_PROPERTIES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
<dc:title>叉车N1刷题</dc:title><dc:creator>叉车N1刷题</dc:creator><cp:lastModifiedBy>叉车N1刷题</cp:lastModifiedBy><cp:revision>1</cp:revision>
<dcterms:created xsi:type="dcterms:W3CDTF">{{NOW}}</dcterms:created><dcterms:modified xsi:type="dcterms:W3CDTF">{{NOW}}</dcterms:modified>
</cp:coreProperties>"""

        const val APP_PROPERTIES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties" xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes">
<Application>叉车N1刷题</Application><DocSecurity>0</DocSecurity><ScaleCrop>false</ScaleCrop><Company></Company><LinksUpToDate>false</LinksUpToDate><SharedDoc>false</SharedDoc><HyperlinksChanged>false</HyperlinksChanged><AppVersion>16.0000</AppVersion>
</Properties>"""
    }
}
