package com.mihua.practice_question_app.data

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

/** 与 Flutter 版导出格式一致的 Word 分类文档生成器。 */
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

        // 多标签题目还会进入对应的组合标签文档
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
            file.writeBytes(buildDocument(title, group.sortedBy { it.number }))
            written += file
        }
        return written
    }

    private fun buildDocument(title: String, questions: List<Question>): ByteArray {
        val body = StringBuilder()
        val relationships = StringBuilder()
        val media = mutableListOf<Pair<String, ByteArray>>()
        var relationshipId = 1

        body.append(paragraph(run(title, bold = true, size = 32)))
        body.append(paragraph(run("共 ${questions.size} 题｜保留原题号", color = "64748B")))
        for (question in questions) {
            body.append(
                paragraph(run("${question.number}. [${question.type}]", bold = true, size = 25), spacingBefore = 280),
            )
            for (block in question.stem) {
                relationshipId = writeBlock(body, relationships, media, block, relationshipId)
            }
            for (option in question.options) {
                body.append(paragraph(run("${option.key}. ${option.text}")))
                for (block in option.images + option.extra) {
                    relationshipId = writeBlock(body, relationships, media, block, relationshipId)
                }
            }
            body.append(paragraph(run("答案：${question.answer}", bold = true, color = "166534")))
            question.explanation.forEachIndexed { index, block ->
                if (block.isImage) {
                    relationshipId = writeBlock(body, relationships, media, block, relationshipId)
                } else {
                    val prefix = if (index == 0) "解析：" else ""
                    body.append(paragraph(run(prefix + block.text.orEmpty(), color = "475569")))
                }
            }
        }
        body.append(SECTION_PROPERTIES)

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
            zip.putText("word/document.xml", document)
            zip.putText("word/_rels/document.xml.rels", documentRelationships)
            zip.putText("[Content_Types].xml", CONTENT_TYPES)
            zip.putText("_rels/.rels", ROOT_RELATIONSHIPS)
            zip.putText("word/styles.xml", STYLES)
            for ((name, bytes) in media) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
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
    ): Int {
        if (!block.isImage) {
            body.append(paragraph(run(block.text.orEmpty())))
            return relationshipId
        }
        val path = block.path.orEmpty()
        val extension = path.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        val name = "image$relationshipId$extension"
        media += "word/media/$name" to images.bytes(path)
        relationships.append(
            "<Relationship Id=\"rId$relationshipId\" " +
                "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" " +
                "Target=\"media/$name\"/>",
        )
        val cx = ((block.width ?: 320.0) * EMU_PER_PIXEL).roundToInt()
        val cy = ((block.height ?: 240.0) * EMU_PER_PIXEL).roundToInt()
        body.append(
            "<w:p><w:r><w:drawing><w:inline>" +
                "<wp:extent cx=\"$cx\" cy=\"$cy\"/><wp:effectExtent l=\"0\" t=\"0\" r=\"0\" b=\"0\"/>" +
                "<wp:docPr id=\"$relationshipId\" name=\"图片 $relationshipId\"/>" +
                "<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">" +
                "<pic:pic><pic:nvPicPr><pic:cNvPr id=\"0\" name=\"$name\"/><pic:cNvPicPr/></pic:nvPicPr>" +
                "<pic:blipFill><a:blip r:embed=\"rId$relationshipId\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>" +
                "<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm>" +
                "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr></pic:pic>" +
                "</a:graphicData></a:graphic></w:inline></w:drawing></w:r></w:p>",
        )
        return relationshipId + 1
    }

    private fun ZipOutputStream.putText(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun paragraph(content: String, spacingBefore: Int = 0) =
        "<w:p><w:pPr><w:spacing w:before=\"$spacingBefore\" w:after=\"100\" w:line=\"320\" w:lineRule=\"auto\"/></w:pPr>$content</w:p>"

    private fun run(text: String, bold: Boolean = false, size: Int = 22, color: String = "0F172A") =
        "<w:r><w:rPr>${if (bold) "<w:b/>" else ""}<w:color w:val=\"$color\"/><w:sz w:val=\"$size\"/></w:rPr>" +
            "<w:t xml:space=\"preserve\">${escape(text)}</w:t></w:r>"

    private fun escape(value: String) = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun safeFileName(name: String) =
        name.replace(Regex("[<>:\"/\\\\|?*\\u0000-\\u001F]"), "_").trim()

    private companion object {
        const val EMU_PER_PIXEL = 9525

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
</Types>"""

        const val ROOT_RELATIONSHIPS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Microsoft YaHei" w:eastAsia="微软雅黑" w:hAnsi="Microsoft YaHei"/><w:sz w:val="22"/></w:rPr></w:rPrDefault></w:docDefaults>
<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
</w:styles>"""
    }
}
