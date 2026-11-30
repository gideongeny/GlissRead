package com.chmouel.liseur.reader.cbz

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.chmouel.liseur.container
import com.chmouel.liseur.ui.theme.FormatBadgePill
import com.chmouel.liseur.ui.theme.LiquidGlassCard
import com.chmouel.liseur.ui.theme.LiseurTheme
import com.chmouel.liseur.ui.theme.liquidGlassTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile
import kotlin.math.roundToInt

/**
 * Native Liquid Glass Comic & Manga (.cbz) Reader.
 * Supports smooth paging, LTR / RTL (Manga) reading direction, zoom & pan,
 * and automatic reading progress saving in Room.
 */
class CbzReaderActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val fileUrl = intent.getStringExtra(EXTRA_URL) ?: intent.dataString
        val bookId = intent.getStringExtra(EXTRA_ID) ?: fileUrl.orEmpty()
        if (fileUrl.isNullOrBlank()) {
            finish()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            container.database.bookDao().touchLastOpened(bookId, System.currentTimeMillis())
        }

        setContent {
            LiseurTheme(darkTheme = true, dynamicColor = false) {
                CbzReaderScreen(
                    fileUrl = fileUrl,
                    bookUrl = bookId,
                    onBack = { finish() },
                )
            }
        }
    }

    companion object {
        const val EXTRA_URL = "cbz_url"
        const val EXTRA_ID = "cbz_book_id"

        fun intent(context: Context, url: String, id: String = url): Intent =
            Intent(context, CbzReaderActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_ID, id)
    }
}

private class CbzArchive(
    private val zipFile: ZipFile,
    private val tempFileToDelete: File?,
) {
    val entries: List<String> = zipFile.entries()
        .asSequence()
        .filter { !it.isDirectory && isImageEntry(it.name) }
        .map { it.name }
        .sortedWith(compareBy { naturalKey(it) })
        .toList()

    suspend fun loadPage(index: Int): Bitmap? = withContext(Dispatchers.IO) {
        val name = entries.getOrNull(index) ?: return@withContext null
        val entry = zipFile.getEntry(name) ?: return@withContext null
        runCatching {
            zipFile.getInputStream(entry).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    fun close() {
        runCatching { zipFile.close() }
        runCatching { tempFileToDelete?.delete() }
    }

    private fun isImageEntry(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".png") || lower.endsWith(".webp")
    }

    private fun naturalKey(s: String): String =
        s.replace(Regex("""\d+""")) { it.value.padStart(8, '0') }
}

@Composable
private fun CbzReaderScreen(
    fileUrl: String,
    bookUrl: String,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val tokens = liquidGlassTokens()
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("Comic") }
    var initialPage by remember { mutableIntStateOf(0) }
    var readyToShow by remember { mutableStateOf(false) }

    val archiveState = produceState<CbzArchive?>(initialValue = null, fileUrl) {
        val loaded = withContext(Dispatchers.IO) {
            context.container.database.bookDao().getByUrl(bookUrl)?.let { title = it.title }
            context.container.database.readingProgressDao().get(bookUrl)?.let { progress ->
                runCatching {
                    initialPage = JSONObject(progress.locatorJson).optInt("page", 0).coerceAtLeast(0)
                }
            }
            readyToShow = true

            val uri = fileUrl.toUri()
            when (uri.scheme) {
                null, "file" -> {
                    val file = File(uri.path ?: fileUrl)
                    if (file.exists()) runCatching { CbzArchive(ZipFile(file), null) }.getOrNull() else null
                }
                "content" -> {
                    val tmp = File(context.cacheDir, "cbz_view_${bookUrl.hashCode()}.cbz")
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(tmp).use { out -> input.copyTo(out) }
                        }
                        CbzArchive(ZipFile(tmp), tmp)
                    }.getOrNull()
                }
                else -> null
            }
        }
        value = loaded
    }

    val archive = archiveState.value
    DisposableEffect(archive) {
        onDispose { archive?.close() }
    }

    var showHud by remember { mutableStateOf(true) }
    var mangaRtl by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060911)),
    ) {
        if (archive == null || !readyToShow || archive.entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.neonAmber)
            }
            return@Box
        }

        val pageCount = archive.entries.size
        val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, pageCount - 1)) { pageCount }

        LaunchedEffect(pagerState.currentPage, pageCount) {
            withContext(Dispatchers.IO) {
                val progression = ((pagerState.currentPage + 1).toDouble() / pageCount.toDouble()).coerceIn(0.0, 1.0)
                val locator = JSONObject().put("page", pagerState.currentPage).put("totalPages", pageCount).toString()
                context.container.database.readingProgressDao().recordLocal(
                    bookUrl = bookUrl,
                    locatorJson = locator,
                    progression = progression,
                    readingSecondsPerPosition = null,
                    readingPaceSamples = null,
                    readingPaceElapsedMs = null,
                    readingPaceEvidence = null,
                    status = null,
                    updatedAt = System.currentTimeMillis(),
                    resumesReading = true,
                )
            }
        }

        val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
            val newScale = (zoomScale * zoomChange).coerceIn(1f, 3.5f)
            zoomScale = newScale
            panOffset = if (newScale > 1.02f) panOffset + panChange else Offset.Zero
        }

        HorizontalPager(
            state = pagerState,
            reverseLayout = mangaRtl,
            userScrollEnabled = zoomScale <= 1.02f,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { showHud = !showHud },
                        onDoubleTap = {
                            if (zoomScale > 1.1f) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            } else {
                                zoomScale = 2f
                            }
                        },
                    )
                }
                .then(if (zoomScale > 1.02f) Modifier.transformable(transformableState) else Modifier)
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                },
        ) { pageIdx ->
            val bmpState = produceState<Bitmap?>(initialValue = null, archive, pageIdx) {
                value = archive.loadPage(pageIdx)
            }
            val bmp = bmpState.value
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Page ${pageIdx + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    CircularProgressIndicator(color = tokens.neonAmber)
                }
            }
        }

        // Top Liquid Glass HUD
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            FormatBadgePill("CBZ")
                        }
                        Text(
                            text = "${if (mangaRtl) "Manga RTL" else "Comic LTR"} • Page ${pagerState.currentPage + 1} / $pageCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.neonAmber,
                        )
                    }
                    IconButton(onClick = { mangaRtl = !mangaRtl }) {
                        Icon(Icons.Outlined.SwapHoriz, contentDescription = "Toggle RTL Manga mode", tint = tokens.neonAmber)
                    }
                }
            }
        }

        // Bottom Liquid Glass Scrubber
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Page ${pagerState.currentPage + 1}", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                        val pct = (((pagerState.currentPage + 1).toFloat() / pageCount) * 100).roundToInt()
                        Text("$pct%", fontSize = 12.sp, color = tokens.neonAmber, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = pagerState.currentPage.toFloat(),
                        onValueChange = { target ->
                            val idx = target.roundToInt().coerceIn(0, pageCount - 1)
                            scope.launch { pagerState.scrollToPage(idx) }
                        },
                        valueRange = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = tokens.neonAmber,
                            activeTrackColor = tokens.neonAmber,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                        ),
                    )
                }
            }
        }
    }
}
