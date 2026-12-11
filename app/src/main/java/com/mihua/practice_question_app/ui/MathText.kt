package com.mihua.practice_question_app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.mihua.practice_question_app.ui.theme.TextSecondary

/** 题库解析里出现的 LaTeX 子集：分式、上下标、\text{}、希腊字母与常用运算符。 */
internal sealed interface MathNode {
    data class Symbol(val text: String, val italic: Boolean) : MathNode
    data class Group(val children: List<MathNode>) : MathNode
    data class Upright(val child: MathNode) : MathNode
    data class Script(val base: MathNode, val script: MathNode, val superscript: Boolean) : MathNode
    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode
    data class Radical(val radicand: MathNode) : MathNode
}

internal data class MathSegment(val text: String, val math: Boolean)

internal object MathLatex {

    private val SEGMENT = Regex(
        """\\\((.+?)\\\)|\\\[(.+?)\\\]|\$([^$\n]+?)\$""",
        RegexOption.DOT_MATCHES_ALL,
    )

    private val SYMBOLS = mapOf(
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "epsilon" to "ε",
        "theta" to "θ", "lambda" to "λ", "mu" to "μ", "pi" to "π", "rho" to "ρ",
        "sigma" to "σ", "tau" to "τ", "phi" to "φ", "psi" to "ψ", "omega" to "ω",
        "Delta" to "Δ", "Omega" to "Ω", "Sigma" to "Σ", "Phi" to "Φ",
        "times" to "×", "div" to "÷", "cdot" to "·", "pm" to "±", "mp" to "∓",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥", "neq" to "≠",
        "approx" to "≈", "equiv" to "≡", "infty" to "∞", "partial" to "∂",
        "sum" to "∑", "int" to "∫", "nabla" to "∇", "deg" to "°", "circ" to "∘",
        "in" to "∈", "to" to "→", "rightarrow" to "→", "Rightarrow" to "⇒",
    )

    fun segments(text: String): List<MathSegment> {
        val result = mutableListOf<MathSegment>()
        var last = 0
        for (match in SEGMENT.findAll(text)) {
            if (match.range.first > last) {
                result += MathSegment(text.substring(last, match.range.first), math = false)
            }
            val body = match.groupValues.drop(1).firstOrNull { it.isNotEmpty() }.orEmpty()
            result += MathSegment(body, math = true)
            last = match.range.last + 1
        }
        if (last < text.length) result += MathSegment(text.substring(last), math = false)
        return result
    }

    fun parse(source: String): List<MathNode> = Parser(source).parseList(stopAtBrace = false)

    fun plainText(nodes: List<MathNode>): String = nodes.joinToString("") { plainText(it) }

    private fun plainText(node: MathNode): String = when (node) {
        is MathNode.Symbol -> node.text
        is MathNode.Group -> plainText(node.children)
        is MathNode.Upright -> plainText(node.child)
        is MathNode.Script -> plainText(node.base) +
            (if (node.superscript) "^" else "_") + "{" + plainText(node.script) + "}"
        is MathNode.Fraction -> "(" + plainText(node.numerator) + ")/(" + plainText(node.denominator) + ")"
        is MathNode.Radical -> "√(" + plainText(node.radicand) + ")"
    }

    private class Parser(private val source: String) {
        private var index = 0

        fun parseList(stopAtBrace: Boolean): List<MathNode> {
            val nodes = mutableListOf<MathNode>()
            while (index < source.length) {
                when (source[index]) {
                    '}' -> {
                        index++
                        if (stopAtBrace) return nodes
                        nodes += MathNode.Symbol("}", italic = false)
                    }
                    '{' -> {
                        index++
                        nodes += MathNode.Group(parseList(stopAtBrace = true))
                    }
                    '^', '_' -> {
                        val superscript = source[index] == '^'
                        index++
                        val script = parseAtom() ?: MathNode.Group(emptyList())
                        val base = nodes.removeLastOrNull() ?: MathNode.Group(emptyList())
                        nodes += MathNode.Script(base, script, superscript)
                    }
                    '\\' -> nodes += parseCommand()
                    else -> {
                        val char = source[index]
                        index++
                        nodes += MathNode.Symbol(char.toString(), italic = char.isAsciiLetter())
                    }
                }
            }
            return nodes
        }

        private fun parseAtom(): MathNode? {
            if (index >= source.length) return null
            return when (source[index]) {
                '{' -> {
                    index++
                    MathNode.Group(parseList(stopAtBrace = true))
                }
                '\\' -> parseCommand()
                '}' -> null
                else -> {
                    val char = source[index]
                    index++
                    MathNode.Symbol(char.toString(), italic = char.isAsciiLetter())
                }
            }
        }

        private fun parseCommand(): MathNode {
            index++
            if (index >= source.length) return MathNode.Group(emptyList())
            if (!source[index].isAsciiLetter()) {
                val char = source[index]
                index++
                val text = if (char == ',' || char == ';' || char == ':') " " else char.toString()
                return MathNode.Symbol(text, italic = false)
            }
            val start = index
            while (index < source.length && source[index].isAsciiLetter()) index++
            val name = source.substring(start, index)
            val empty = MathNode.Group(emptyList())
            return when (name) {
                "frac", "dfrac", "tfrac" -> MathNode.Fraction(parseAtom() ?: empty, parseAtom() ?: empty)
                "text", "mathrm", "operatorname", "textbf", "mathbf" -> MathNode.Upright(parseAtom() ?: empty)
                "sqrt" -> MathNode.Radical(parseAtom() ?: empty)
                else -> MathNode.Symbol(SYMBOLS[name] ?: "\\$name", italic = false)
            }
        }
    }
}

private fun Char.isAsciiLetter(): Boolean = this in 'a'..'z' || this in 'A'..'Z'

private const val FRACTION_HEIGHT_EM = 2.3f
private const val FRACTION_PADDING_EM = 0.4f
private const val SCRIPT_SCALE = 0.72f
private const val FRACTION_SCALE = 0.88f

private fun charWidthEm(char: Char): Float = when {
    char.code >= 0x2E80 -> 1f
    char in 'a'..'z' || char in 'A'..'Z' -> 0.58f
    char in '0'..'9' -> 0.56f
    char == ' ' -> 0.3f
    else -> 0.5f
}

private fun widthEm(node: MathNode): Float = when (node) {
    is MathNode.Symbol -> node.text.sumOf { charWidthEm(it).toDouble() }.toFloat()
    is MathNode.Group -> node.children.sumOf { widthEm(it).toDouble() }.toFloat()
    is MathNode.Upright -> widthEm(node.child)
    is MathNode.Script -> widthEm(node.base) + widthEm(node.script) * SCRIPT_SCALE
    is MathNode.Fraction -> maxOf(widthEm(node.numerator), widthEm(node.denominator))
    is MathNode.Radical -> 0.6f + widthEm(node.radicand)
}

private class MathRenderer(private val baseSize: TextUnit) {
    private val inline = mutableMapOf<String, InlineTextContent>()
    private var nextId = 0

    fun inlineContent(): Map<String, InlineTextContent> = inline

    fun appendNodes(builder: AnnotatedString.Builder, nodes: List<MathNode>) {
        nodes.forEach { append(builder, it, italic = true) }
    }

    private fun append(builder: AnnotatedString.Builder, node: MathNode, italic: Boolean) {
        when (node) {
            is MathNode.Symbol -> {
                if (italic && node.italic) {
                    builder.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { builder.append(node.text) }
                } else {
                    builder.append(node.text)
                }
            }
            is MathNode.Group -> node.children.forEach { append(builder, it, italic) }
            is MathNode.Upright -> append(builder, node.child, italic = false)
            is MathNode.Script -> {
                append(builder, node.base, italic)
                builder.withStyle(
                    SpanStyle(
                        baselineShift = BaselineShift(if (node.superscript) 0.45f else -0.25f),
                        fontSize = baseSize * SCRIPT_SCALE,
                    ),
                ) {
                    append(builder, node.script, italic)
                }
            }
            is MathNode.Fraction -> {
                val id = "math-fraction-${nextId++}"
                inline[id] = InlineTextContent(
                    placeholder = Placeholder(
                        width = (widthEm(node) + FRACTION_PADDING_EM).em,
                        height = FRACTION_HEIGHT_EM.em,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
                    ),
                ) {
                    FractionContent(node, baseSize)
                }
                builder.appendInlineContent(id, MathLatex.plainText(listOf(node)))
            }
            is MathNode.Radical -> {
                builder.append("√(")
                append(builder, node.radicand, italic)
                builder.append(")")
            }
        }
    }
}

private fun renderNode(node: MathNode, baseSize: TextUnit): Pair<AnnotatedString, Map<String, InlineTextContent>> {
    val renderer = MathRenderer(baseSize)
    val annotated = buildAnnotatedString { renderer.appendNodes(this, listOf(node)) }
    return annotated to renderer.inlineContent()
}

private fun renderText(text: String, baseSize: TextUnit): Pair<AnnotatedString, Map<String, InlineTextContent>> {
    val renderer = MathRenderer(baseSize)
    val annotated = buildAnnotatedString {
        MathLatex.segments(text).forEach { segment ->
            if (segment.math) renderer.appendNodes(this, MathLatex.parse(segment.text)) else append(segment.text)
        }
    }
    return annotated to renderer.inlineContent()
}

/** 文本中的 \( \)、\[ \] 与 $ $ 公式按数学格式渲染，其余内容原样输出。 */
@Composable
fun MathText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val baseSize = if (style.fontSize.isSpecified) style.fontSize else 14.sp
    val rendered = remember(text, baseSize) { renderText(text, baseSize) }
    // 指定 lineHeight 时每行高度都被固定，分式占位符撑不开所在行，只能让含公式的段落用字体默认行高。
    val textStyle = remember(style, rendered.second.isNotEmpty()) {
        if (rendered.second.isEmpty()) style else style.copy(lineHeight = TextUnit.Unspecified)
    }
    Text(
        text = rendered.first,
        style = textStyle,
        inlineContent = rendered.second,
        modifier = modifier,
    )
}

@Composable
private fun FractionContent(node: MathNode.Fraction, baseSize: TextUnit) {
    val size = baseSize * FRACTION_SCALE
    Column(
        modifier = Modifier
            .wrapContentSize(unbounded = true)
            .width(IntrinsicSize.Min),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MathNodeText(node.numerator, size)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(TextSecondary),
        )
        MathNodeText(node.denominator, size)
    }
}

@Composable
private fun MathNodeText(node: MathNode, size: TextUnit) {
    val rendered = remember(node, size) { renderNode(node, size) }
    Text(
        text = rendered.first,
        fontSize = size,
        lineHeight = size * 1.1f,
        inlineContent = rendered.second,
        maxLines = 1,
        softWrap = false,
    )
}
