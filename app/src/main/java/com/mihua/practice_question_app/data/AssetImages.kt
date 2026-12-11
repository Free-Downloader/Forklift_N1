package com.mihua.practice_question_app.data

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream

/** 题库配图读取；导出器只依赖这个接口，便于在单元测试中替换。 */
fun interface ImageSource {
    fun bytes(path: String): ByteArray
}

/** 题库资源（questions.json 与配图）读取。JSON 中的路径沿用 Flutter 版的 assets/ 前缀。 */
class AssetImages(private val assets: AssetManager) : ImageSource {

    fun open(path: String): InputStream = assets.open(path.removePrefix("assets/"))

    override fun bytes(path: String): ByteArray = open(path).use { it.readBytes() }

    suspend fun bitmap(path: String): Bitmap? = withContext(Dispatchers.IO) {
        open(path).use { BitmapFactory.decodeStream(it) }
    }
}

class QuestionRepository(private val images: AssetImages) {

    fun load(): List<Question> {
        val raw = images.open(QUESTIONS_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val array = JSONObject(raw).getJSONArray("questions")
        return List(array.length()) { Question.fromJson(array.getJSONObject(it)) }
    }

    private companion object {
        const val QUESTIONS_PATH = "questions/questions.json"
    }
}
