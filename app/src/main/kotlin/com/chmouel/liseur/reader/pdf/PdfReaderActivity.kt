package com.chmouel.liseur.reader.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.chmouel.liseur.container
import com.chmouel.liseur.ui.theme.FormatBadgePill
import com.chmouel.liseur.ui.theme.LiquidGlassCard
import com.chmouel.liseur.ui.theme.LiseurTheme
import com.chmouel.liseur.ui.theme.liquidGlassTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

/**
 * Native Liquid Glass PDF Document Reader powered by Android PdfRenderer.
 * Supports smooth vertical/paged reading, pinch-to-zoom, dark invert mode,
 * thumbnail grid jumping, and persistent reading progress in Room.
 */
class PdfReaderActivity : ComponentActivity() {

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
                PdfReaderScreen(
                    fileUrl = fileUrl,
                    bookUrl = bookId,
                    onBack = { finish() },
                )
            }
        }
    }

    companion object {
        const val EXTRA_URL = "pdf_url"
        const val EXTRA_ID = "pdf_book_id"

        fun intent(context: Context, url: String, id: String = url): Intent =
            Intent(context, PdfReaderActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_ID, id)
    }
}

private class PdfEngine(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
) {
    val pageCount: Int get() = renderer.pageCount
    private val mutex = Mutex()

    suspend fun renderPage(index: Int, targetWidth: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (index < 0 || index >= pageCount) return@withContext null
        mutex.withLock {
            runCatching {
                renderer.openPage(index).use { page ->
                    val width = targetWidth.coerceIn(240, 2200)
                    val height = ((width.toFloat() / page.width.coerceAtLeast(1)) * page.height).roundToInt().coerceAtLeast(1)
                    val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(AndroidColor.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }.getOrNull()
        }
    }

    fun close() {
        runCatching { renderer.close() }
        runCatching { descriptor.close() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfReaderScreen(
    fileUrl: String,
    bookUrl: String,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val tokens = liquidGlassTokens()
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("Document") }
    var initialPage by remember { mutableIntStateOf(0) }
    var readyToShow by remember { mutableStateOf(false) }

    val engineState = produceState<PdfEngine?>(initialValue = null, fileUrl) {
        val loaded = withContext(Dispatchers.IO) {
            val dbBook = context.container.database.bookDao().getByUrl(bookUrl)
            if (dbBook != null) title = dbBook.title

            val progress = context.container.database.readingProgressDao().get(bookUrl)
            if (progress != null) {
                runCatching {
                    val obj = JSONObject(progress.locatorJson)
                    initialPage = obj.optInt("page", 0).coerceAtLeast(0)
                }
            }
            readyToShow = true

            val pfd = openPdfDescriptor(context, fileUrl) ?: return@withContext null
            runCatching { PdfEngine(pfd, PdfRenderer(pfd)) }.getOrNull()
        }
        value = loaded
    }

    val engine = engineState.value
    DisposableEffect(engine) {
        onDispose { engine?.close() }
    }

    var showHud by remember { mutableStateOf(true) }
    var darkInvert by remember { mutableStateOf(true) }
    var verticalScroll by remember { mutableStateOf(true) }
    var showGridSheet by remember { mutableStateOf(false) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val invertMatrix = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.92f, 0f, 0f, 0f, 240f,
                    0f, -0.92f, 0f, 0f, 242f,
                    0f, 0f, -0.90f, 0f, 246f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (darkInvert) Color(0xFF070B14) else Color(0xFFE9EFF6)),
    ) {
        if (engine == null || !readyToShow) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.neonCyan)
            }
            return@Box
        }

        val pageCount = engine.pageCount.coerceAtLeast(1)
        val safeInitial = initialPage.coerceIn(0, pageCount - 1)

        val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeInitial)
        val pagerState = rememberPagerState(initialPage = safeInitial) { pageCount }

        val currentPage by remember(verticalScroll) {
            derivedStateOf {
                if (verticalScroll) listState.firstVisibleItemIndex else pagerState.currentPage
            }
        }

        LaunchedEffect(currentPage, pageCount) {
            withContext(Dispatchers.IO) {
                val progression = ((currentPage + 1).toDouble() / pageCount.toDouble()).coerceIn(0.0, 1.0)
                val locator = JSONObject().put("page", currentPage).put("totalPages", pageCount).toString()
                val now = System.currentTimeMillis()
                context.container.database.readingProgressDao().recordLocal(
                    bookUrl = bookUrl,
                    locatorJson = locator,
                    progression = progression,
                    readingSecondsPerPosition = null,
                    readingPaceSamples = null,
                    readingPaceElapsedMs = null,
                    readingPaceEvidence = null,
                    status = null,
                    updatedAt = now,
                    resumesReading = true,
                )
            }
        }

        val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
            val newScale = (zoomScale * zoomChange).coerceIn(1f, 3.5f)
            zoomScale = newScale
            panOffset = if (newScale > 1.02f) {
                panOffset + panChange
            } else {
                Offset.Zero
            }
        }

        Box(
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
                .then(
                    if (zoomScale > 1.02f) Modifier.transformable(transformableState)
                    else Modifier
                )
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                },
        ) {
            if (verticalScroll) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 84.dp, bottom = 110.dp, start = 10.dp, end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(pageCount, key = { it }) { pageIndex ->
                        PdfPageTile(
                            engine = engine,
                            pageIndex = pageIndex,
                            colorFilter = if (darkInvert) invertMatrix else null,
                        )
                    }
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) { pageIndex ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        PdfPageTile(
                            engine = engine,
                            pageIndex = pageIndex,
                            colorFilter = if (darkInvert) invertMatrix else null,
                        )
                    }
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
                            FormatBadgePill("PDF")
                        }
                        Text(
                            text = "Page ${currentPage + 1} of $pageCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.neonCyan,
                        )
                    }
                    IconButton(onClick = { verticalScroll = !verticalScroll }) {
                        Icon(
                            imageVector = if (verticalScroll) Icons.Outlined.SwapHoriz else Icons.Outlined.SwapVert,
                            contentDescription = "Toggle scroll mode",
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = { darkInvert = !darkInvert }) {
                        Icon(
                            imageVector = if (darkInvert) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Toggle dark paper",
                            tint = tokens.neonAmber,
                        )
                    }
                    IconButton(onClick = { showGridSheet = true }) {
                        Icon(Icons.Outlined.GridView, contentDescription = "Page grid", tint = Color.White)
                    }
                }
            }
        }

        // Bottom Liquid Glass Scrubber Capsule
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
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Page ${currentPage + 1}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        val pct = (((currentPage + 1).toFloat() / pageCount) * 100).roundToInt()
                        Text(
                            text = "$pct%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = tokens.neonCyan,
                        )
                    }
                    Slider(
                        value = currentPage.toFloat(),
                        onValueChange = { target ->
                            val idx = target.roundToInt().coerceIn(0, pageCount - 1)
                            scope.launch {
                                if (verticalScroll) listState.scrollToItem(idx)
                                else pagerState.scrollToPage(idx)
                            }
                        },
                        valueRange = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = tokens.neonCyan,
                            activeTrackColor = tokens.neonCyan,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                        ),
                    )
                }
            }
        }

        if (showGridSheet) {
            ModalBottomSheet(
                onDismissRequest = { showGridSheet = false },
                containerColor = Color(0xFF101625),
            ) {
                Text(
                    text = "Jump to Page ($pageCount)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(96.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(420.dp),
                ) {
                    items(pageCount) { idx ->
                        val selected = idx == currentPage
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) tokens.neonCyan else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable {
                                    showGridSheet = false
                                    scope.launch {
                                        if (verticalScroll) listState.scrollToItem(idx)
                                        else pagerState.scrollToPage(idx)
                                    }
                                }
                                .padding(4.dp),
                        ) {
                            PdfPageTile(
                                engine = engine,
                                pageIndex = idx,
                                targetWidth = 260,
                                colorFilter = if (darkInvert) invertMatrix else null,
                                modifier = Modifier.aspectRatio(0.72f),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${idx + 1}",
                                fontSize = 11.sp,
                                color = if (selected) tokens.neonCyan else Color.White.copy(alpha = 0.8f),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageTile(
    engine: PdfEngine,
    pageIndex: Int,
    targetWidth: Int = 1440,
    colorFilter: ColorFilter? = null,
    modifier: Modifier = Modifier,
) {
    val bitmapState = produceState<Bitmap?>(initialValue = null, engine, pageIndex) {
        value = engine.renderPage(pageIndex, targetWidth)
    }
    val bmp = bitmapState.value
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
            }
        }
    }
}

private fun openPdfDescriptor(context: Context, url: String): ParcelFileDescriptor? {
    val uri = url.toUri()
    return when (uri.scheme) {
        null, "file" -> {
            val path = uri.path ?: url
            val file = File(path)
            if (file.exists()) ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY) else null
        }
        "content" -> runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
        else -> null
    }
}
