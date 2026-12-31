package com.jeiel.daddylog.ui.components

import androidx.compose.ui.unit.dp
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.jeiel.daddylog.data.PhotoFileStore
import com.jeiel.daddylog.data.PhotoImages
import com.jeiel.daddylog.ui.theme.LocalInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 불러온 결과. 파일이 없으면 [image]가 null이다. */
class Loaded(val image: ImageBitmap?)

interface PhotoLoader {
    fun ready(name: String, edge: Int): ImageBitmap?
    suspend fun load(name: String, edge: Int): ImageBitmap?
}

class FilePhotoLoader(private val store: PhotoFileStore) : PhotoLoader {
    private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 6 / 1024).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024
    }

    override fun ready(name: String, edge: Int): ImageBitmap? = cache.get("$name@$edge")

    override suspend fun load(name: String, edge: Int): ImageBitmap? = ready(name, edge) ?: withContext(Dispatchers.IO) {
        PhotoImages.load(store.file(name), edge)?.asImageBitmap()?.also { cache.put("$name@$edge", it) }
    }

    fun clear() = cache.evictAll()
}

val LocalPhotos = staticCompositionLocalOf<PhotoLoader> { error("PhotoLoader가 없음") }

/** 불러오는 동안은 null. */
@Composable
fun rememberPhoto(name: String?, edge: Int): Loaded? {
    val loader = LocalPhotos.current
    val state by produceState(name?.let { loader.ready(it, edge) }?.let(::Loaded), name, edge) {
        value = if (name == null) null else loader.ready(name, edge)?.let(::Loaded) ?: run { value = null; Loaded(loader.load(name, edge)) }
    }
    return state
}

/** 넓은 화면에서 사진이 아래 단추를 밀어내지 않게 하는 높이. */
val PHOTO_HEIGHT = 600.dp

const val THUMB = 360
const val LARGE = 1600

@Composable
fun Thumb(name: String, description: String?, modifier: Modifier = Modifier, edge: Int = THUMB, scale: ContentScale = ContentScale.Crop) {
    val loaded = rememberPhoto(name, edge)
    Box(modifier.background(LocalInk.current.fill), contentAlignment = Alignment.Center) {
        val image = loaded?.image
        if (image != null) Image(image, description, Modifier.fillMaxSize(), contentScale = scale)
        else if (loaded != null) Text("사진 파일이 없어요", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
    }
}
