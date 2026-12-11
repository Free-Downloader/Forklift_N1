package com.mihua.practice_question_app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mihua.practice_question_app.data.AssetImages
import com.mihua.practice_question_app.data.ContentBlock
import com.mihua.practice_question_app.ui.theme.CardBorder

val LocalAssetImages = staticCompositionLocalOf<AssetImages> { error("AssetImages 未提供") }

private val MaxImageHeight = 200.dp

/** 选项配图按带图选项数均分屏幕高度，让全部选项尽量一屏放下。 */
internal fun optionImageMaxHeight(screenHeightDp: Int, compact: Boolean, imageOptions: Int): Dp {
    if (imageOptions <= 0) return 0.dp
    val budget = screenHeightDp * (if (compact) 0.36f else 0.5f) / imageOptions
    val chrome = if (compact) 30f else 44f
    val min = if (compact) 40.dp else 60.dp
    val max = if (compact) 80.dp else 120.dp
    return (budget - chrome).dp.coerceIn(min, max)
}

@Composable
fun ContentBlocks(
    blocks: List<ContentBlock>,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    maxImageHeight: Dp = MaxImageHeight,
) {
    Column(modifier) {
        blocks.forEach { block ->
            if (block.isImage) {
                ImageBlock(block, maxImageHeight)
            } else {
                SelectionContainer {
                    MathText(
                        text = block.text.orEmpty(),
                        style = textStyle,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageBlock(block: ContentBlock, maxImageHeight: Dp) {
    val images = LocalAssetImages.current
    val path = block.path.orEmpty()
    val result by produceState<Result<ImageBitmap>?>(null, path) {
        value = runCatching { requireNotNull(images.bitmap(path)) }.map { it.asImageBitmap() }
    }
    val originalWidth = block.width ?: 320.0
    val originalHeight = block.height ?: 240.0
    BoxWithConstraints(modifier = Modifier.padding(bottom = 8.dp)) {
        val ratio = (originalHeight / originalWidth).toFloat()
        val fitWidth = minOf(originalWidth.dp, 520.dp, maxWidth)
        val fitHeight = fitWidth * ratio
        val width = if (fitHeight > maxImageHeight) maxImageHeight / ratio else fitWidth
        Box(
            modifier = Modifier
                .width(width)
                .height(width * ratio)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .border(1.dp, CardBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val bitmap = result?.getOrNull()
            when {
                result == null -> Unit
                bitmap == null -> Text("图片加载失败", modifier = Modifier.padding(20.dp))
                else -> Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
