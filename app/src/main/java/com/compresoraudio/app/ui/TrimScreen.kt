package com.compresoraudio.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.compresoraudio.app.audio.MIN_SEGMENT_MS
import com.compresoraudio.app.audio.OutputFormat
import com.compresoraudio.app.audio.Quality
import com.compresoraudio.app.audio.formatBytes
import com.compresoraudio.app.audio.formatMs
import kotlin.math.abs
import kotlin.math.round

/** Stable accent color per loaded audio, by position in the list. */
private val AudioPalette = listOf(
    Color(0xFF7C5CFF),
    Color(0xFF0E9F6E),
    Color(0xFFE67E22),
    Color(0xFFD6336C),
    Color(0xFF1971C2),
    Color(0xFF0CA678),
    Color(0xFFF08C00),
    Color(0xFF9C36B5),
)

private fun colorForFile(files: List<TrimFileItem>, fileId: Long): Color {
    val idx = files.indexOfFirst { it.id == fileId }
    return AudioPalette[(if (idx >= 0) idx else fileId.toInt()).mod(AudioPalette.size)]
}

@Composable
fun TrimScreen(viewModel: TrimViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val pickFiles = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }
            viewModel.addUris(uris)
        }
    }

    val pickInputFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.addFolder(uri)
        }
    }

    val pickOutputFolder = rememberLauncherForActivityResult(
        MusicFolderPickerContract(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.setOutputFolder(uri)
        }
    }

    val selected = state.files.firstOrNull { it.id == state.selectedFileId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Elige un audio, recorta su fragmento y añádelo. " +
                "Luego elige otro audio y repite.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // ---- Tus audios: selector claro ----
        Spacer(Modifier.height(14.dp))
        SectionTitle("Tus audios")
        Spacer(Modifier.height(8.dp))
        state.files.forEach { file ->
            AudioSelectorCard(
                file = file,
                color = colorForFile(state.files, file.id),
                selected = file.id == state.selectedFileId,
                enabled = !state.isExporting,
                onSelect = { viewModel.selectFile(file.id) },
                onRemove = { viewModel.removeFile(file.id) },
            )
            Spacer(Modifier.height(7.dp))
        }
        AddAudioButton(
            enabled = !state.isExporting,
            onClick = { pickFiles.launch(arrayOf("audio/*")) },
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { pickInputFolder.launch(null) },
                enabled = !state.isExporting,
            ) {
                Icon(
                    Icons.Filled.Folder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Añadir carpeta")
            }
        }
        if (state.files.isEmpty()) {
            Text(
                text = "Puedes mezclar formatos: mp3, ogg, opus, wav, flac y m4a. " +
                    "Los fragmentos se unen en un solo archivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ---- Editor del audio elegido ----
        if (selected != null) {
            Spacer(Modifier.height(10.dp))
            SectionTitle("Fragmento de: ${selected.name}")
            Spacer(Modifier.height(8.dp))
            TrimEditor(
                file = selected,
                accent = colorForFile(state.files, selected.id),
                isPreviewing = state.isPreviewing,
                previewPositionMs = state.previewPositionMs,
                isExporting = state.isExporting,
                onRangeChange = { s, e -> viewModel.setRange(selected.id, s, e) },
                onTogglePreview = { viewModel.togglePreview() },
                onRestartPreview = { viewModel.restartPreview() },
                onAddSegment = { viewModel.addSegment() },
                onAddWholeFile = { viewModel.addWholeFile(selected.id) },
            )
        }

        // ---- Resultado final: un solo preview ----
        Spacer(Modifier.height(18.dp))
        SectionTitle("Resultado final")
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Todos los fragmentos juntos, a escala y con el color de su audio. " +
                "Toca un bloque para verlo arriba; la × lo quita.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        ResultPreview(
            state = state,
            onSelectSegment = { viewModel.selectSegment(it) },
            onRemoveSegment = { viewModel.removeSegment(it) },
        )
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "${state.segments.size} " +
                    if (state.segments.size == 1) "fragmento" else "fragmentos",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "Duración total " +
                    formatMs(state.segments.sumOf { it.endMs - it.startMs }),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ---- Exportar ----
        Spacer(Modifier.height(18.dp))
        SectionTitle("Exportar")
        Spacer(Modifier.height(8.dp))
        ExportSection(
            state = state,
            onFormat = { viewModel.setOutputFormat(it) },
            onQuality = { viewModel.setQuality(it) },
            onBitrate = { viewModel.setManualBitrate(it) },
            onPickOutput = { pickOutputFolder.launch(Unit) },
            onExport = { viewModel.export() },
            onCancel = { viewModel.cancelExport() },
            onShare = { viewModel.shareIntentForExport()?.let { context.startActivity(it) } },
        )

        if (state.message.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun AudioSelectorCard(
    file: TrimFileItem,
    color: Color,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        onClick = onSelect,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) color else MaterialTheme.colorScheme.outlineVariant,
        ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(color),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatBytes(file.sizeBytes)} · ${formatMs(file.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(color),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Audio elegido",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(2.dp))
            }
            IconButton(onClick = onRemove, enabled = enabled, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Quitar ${file.name}",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun AddAudioButton(enabled: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .drawBehind {
                drawRoundRect(
                    color = primary,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 9f)),
                    ),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                )
            }
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = primary)
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Añadir audio",
                style = MaterialTheme.typography.titleMedium,
                color = primary,
            )
        }
    }
}

/** Icon tool with a tiny label underneath, so its function is clear. */
@Composable
private fun RowScope.ToolButton(
    icon: ImageVector,
    label: String,
    primary: Boolean = false,
    enabled: Boolean = true,
    weight: Float = 1f,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (primary) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (primary) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier
            .weight(weight)
            .alpha(if (enabled) 1f else 0.4f),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 2.dp),
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun TrimEditor(
    file: TrimFileItem,
    accent: Color,
    isPreviewing: Boolean,
    previewPositionMs: Long?,
    isExporting: Boolean,
    onRangeChange: (Long, Long) -> Unit,
    onTogglePreview: () -> Unit,
    onRestartPreview: () -> Unit,
    onAddSegment: () -> Unit,
    onAddWholeFile: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            when {
                file.peaks != null -> {
                    WaveformView(
                        peaks = file.peaks,
                        durationMs = file.durationMs,
                        startMs = file.selStartMs,
                        endMs = file.selEndMs,
                        playheadMs = previewPositionMs,
                        accent = accent,
                        onRangeChange = onRangeChange,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Inicio ${formatMs(file.selStartMs)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (previewPositionMs != null) {
                                "${formatMs(previewPositionMs)} / ${formatMs(file.selEndMs)}"
                            } else {
                                "Selección ${formatMs(file.selEndMs - file.selStartMs)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "Fin ${formatMs(file.selEndMs)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeField(
                            label = "Inicio",
                            valueMs = file.selStartMs,
                            fileKey = file.id,
                            onApply = { onRangeChange(it, file.selEndMs) },
                            modifier = Modifier.weight(1f),
                        )
                        TimeField(
                            label = "Fin",
                            valueMs = file.selEndMs,
                            fileKey = file.id * 10 + 1,
                            onApply = { onRangeChange(file.selStartMs, it) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                file.waveLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Cargando onda…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No se pudo generar la onda. " +
                                "Puedes añadir el audio completo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            val paused = !isPreviewing && previewPositionMs != null &&
                previewPositionMs > file.selStartMs && previewPositionMs < file.selEndMs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton(
                    icon = if (isPreviewing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    label = when {
                        isPreviewing -> "Pausar"
                        paused -> "Continuar"
                        else -> "Reproducir"
                    },
                    primary = true,
                    enabled = !isExporting,
                    onClick = onTogglePreview,
                )
                ToolButton(
                    icon = Icons.Filled.Replay,
                    label = "Reiniciar",
                    enabled = !isExporting,
                    onClick = onRestartPreview,
                )
                ToolButton(
                    icon = Icons.Filled.ContentCut,
                    label = "Añadir fragmento",
                    primary = true,
                    enabled = !isExporting && file.cachedPath != null,
                    onClick = onAddSegment,
                )
                ToolButton(
                    icon = Icons.Filled.MusicNote,
                    label = "Audio completo",
                    enabled = !isExporting && file.cachedPath != null,
                    onClick = onAddWholeFile,
                )
            }
        }
    }
}

@Composable
private fun ResultPreview(
    state: TrimUiState,
    onSelectSegment: (Long) -> Unit,
    onRemoveSegment: (Long) -> Unit,
) {
    if (state.segments.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(14.dp),
                )
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Aún no hay fragmentos.\n" +
                    "Elige un audio, recorta y toca las tijeras.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    val totalMs = state.segments.sumOf { it.endMs - it.startMs }.coerceAtLeast(1L)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        state.segments.forEachIndexed { idx, seg ->
            val durMs = (seg.endMs - seg.startMs).coerceAtLeast(1L)
            // Small minimum share so very short fragments stay tappable,
            // without distorting the scale much.
            val weight = maxOf(durMs.toFloat(), totalMs * 0.08f)
            val color = colorForFile(state.files, seg.fileId)
            val selected = seg.id == state.selectedSegmentId
            Box(
                modifier = Modifier
                    .weight(weight)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(9.dp))
                    .background(color)
                    .then(
                        if (selected) {
                            Modifier.border(
                                2.dp,
                                MaterialTheme.colorScheme.onSurface,
                                RoundedCornerShape(9.dp),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clickable(enabled = !state.isExporting) { onSelectSegment(seg.id) }
                    .padding(horizontal = 5.dp, vertical = 3.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${idx + 1} · " +
                                seg.fileName.substringBeforeLast('.', seg.fileName),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        // Nested clickable: consumes its own tap, so removing
                        // does not also select the block underneath.
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .clickable(enabled = !state.isExporting) {
                                    onRemoveSegment(seg.id)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Quitar fragmento ${idx + 1}",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    MiniWave(
                        file = state.files.firstOrNull { it.id == seg.fileId },
                        seg = seg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                    Text(
                        text = formatMs(durMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Real waveform slice of the source audio between the fragment's times. */
@Composable
private fun MiniWave(file: TrimFileItem?, seg: TrimSegment, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val peaks = file?.peaks
        val durationMs = file?.durationMs ?: 0L
        if (peaks == null || peaks.isEmpty() || durationMs <= 0L) {
            drawLine(
                color = Color.White.copy(alpha = 0.7f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2f,
            )
            return@Canvas
        }
        val from = (seg.startMs.toFloat() / durationMs * peaks.size)
            .toInt().coerceIn(0, peaks.size - 1)
        val to = (seg.endMs.toFloat() / durationMs * peaks.size)
            .toInt().coerceIn(from + 1, peaks.size)
        val count = to - from
        val barW = size.width / count
        val midY = size.height / 2f
        for (i in 0 until count) {
            val amp = (peaks[from + i] * size.height * 0.45f).coerceAtLeast(1f)
            val x = i * barW + barW / 2f
            drawLine(
                color = Color.White.copy(alpha = 0.92f),
                start = Offset(x, midY - amp),
                end = Offset(x, midY + amp),
                strokeWidth = (barW * 0.65f).coerceAtLeast(1f),
            )
        }
    }
}

@Composable
private fun ExportSection(
    state: TrimUiState,
    onFormat: (OutputFormat) -> Unit,
    onQuality: (Quality) -> Unit,
    onBitrate: (Int) -> Unit,
    onPickOutput: () -> Unit,
    onExport: () -> Unit,
    onCancel: () -> Unit,
    onShare: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        OutputFormat.entries.forEach { format ->
            FilterChip(
                selected = state.outputFormat == format,
                onClick = { onFormat(format) },
                enabled = !state.isExporting,
                label = { Text(format.ext.uppercase()) },
            )
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Quality.entries.forEach { quality ->
            FilterChip(
                selected = state.quality == quality,
                onClick = { onQuality(quality) },
                enabled = !state.isExporting,
                label = { Text(quality.label) },
            )
        }
    }
    if (state.quality == Quality.MANUAL &&
        state.outputFormat != OutputFormat.WAV &&
        state.outputFormat != OutputFormat.FLAC
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Bitrate: ${state.manualBitrateKbps} kbps",
            style = MaterialTheme.typography.bodySmall,
        )
        Slider(
            value = state.manualBitrateKbps.toFloat(),
            onValueChange = { v ->
                val snapped = ((v - 32f) / 8f).let { round(it).toInt() } * 8 + 32
                onBitrate(snapped)
            },
            valueRange = 32f..320f,
            steps = 35,
            enabled = !state.isExporting,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Spacer(Modifier.height(10.dp))
    LinearProgressIndicator(
        progress = { if (state.isExporting) state.exportProgress else 0f },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(4.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = when {
                state.isExporting && state.exportProgress < 0.4f -> "Uniendo…"
                state.isExporting && state.exportProgress < 0.8f ->
                    "Convirtiendo a ${state.outputFormat.ext.uppercase()}…"
                state.isExporting -> "Guardando…"
                state.exportedUri != null -> "Listo. Guardado en ${state.outputFolderLabel}."
                else -> "Listo para exportar"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = if (state.isExporting) {
                "${(state.exportProgress * 100).toInt()}%"
            } else {
                "0%"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ToolButton(
            icon = Icons.Filled.FileDownload,
            label = "Exportar ${state.outputFormat.ext.uppercase()}",
            primary = true,
            enabled = !state.isExporting && state.segments.isNotEmpty(),
            weight = 2f,
            onClick = onExport,
        )
        ToolButton(
            icon = Icons.Filled.Close,
            label = "Cancelar",
            enabled = state.isExporting,
            onClick = onCancel,
        )
        ToolButton(
            icon = Icons.Filled.Folder,
            label = state.outputFolderLabel,
            enabled = !state.isExporting,
            onClick = onPickOutput,
        )
    }
    if (state.exportedUri != null && !state.isExporting) {
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Share, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Compartir ${state.exportedName ?: ""}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TimeField(
    label: String,
    valueMs: Long,
    fileKey: Long,
    onApply: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember(fileKey) { mutableStateOf(formatMs(valueMs)) }
    var focused by remember(fileKey) { mutableStateOf(false) }
    LaunchedEffect(valueMs) {
        if (!focused) text = formatMs(valueMs)
    }
    fun commit() {
        val parsed = parseMs(text)
        if (parsed != null) onApply(parsed) else text = formatMs(valueMs)
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { commit() }),
        modifier = modifier.onFocusChanged { state ->
            focused = state.isFocused
            if (!state.isFocused) commit()
        },
    )
}

/** Parses "m:ss.mmm", "m:ss", "ss.mmm" or plain seconds into milliseconds. */
private fun parseMs(text: String): Long? {
    val t = text.trim()
    if (t.isEmpty()) return null
    return try {
        val parts = t.split(":")
        when (parts.size) {
            1 -> (parts[0].toDouble() * 1000).toLong()
            2 -> {
                val minutes = parts[0].toLong()
                val seconds = parts[1].toDouble()
                minutes * 60_000L + (seconds * 1000).toLong()
            }
            else -> null
        }
    } catch (e: Exception) {
        null
    }
}

@Composable
fun WaveformView(
    peaks: FloatArray,
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    playheadMs: Long?,
    onRangeChange: (Long, Long) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color.Unspecified,
) {
    val density = LocalDensity.current
    val handleTouchPx = with(density) { 40.dp.toPx() }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val primary = if (accent == Color.Unspecified) {
        MaterialTheme.colorScheme.primary
    } else {
        accent
    }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val selColor = primary.copy(alpha = 0.12f)
    val playheadColor = MaterialTheme.colorScheme.onSurface
    // The gesture coroutine outlives recompositions, so it must read the
    // current range/callback instead of the values captured at first layout.
    val currentStart by rememberUpdatedState(startMs)
    val currentEnd by rememberUpdatedState(endMs)
    val currentOnRangeChange by rememberUpdatedState(onRangeChange)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(peaks, durationMs) {
                awaitEachGesture {
                    if (widthPx <= 0f || durationMs <= 0L) return@awaitEachGesture
                    val down = awaitFirstDown()
                    down.consume()
                    val x = down.position.x
                    val startX = currentStart.toFloat() / durationMs * widthPx
                    val endX = currentEnd.toFloat() / durationMs * widthPx
                    val dragging = when {
                        abs(x - startX) <= handleTouchPx -> 1
                        abs(x - endX) <= handleTouchPx -> 2
                        else -> 0
                    }
                    if (dragging == 0) {
                        val t = (x / widthPx * durationMs).toLong()
                        if (abs(t - currentStart) <= abs(t - currentEnd)) {
                            currentOnRangeChange(
                                t.coerceIn(0L, currentEnd - MIN_SEGMENT_MS),
                                currentEnd,
                            )
                        } else {
                            currentOnRangeChange(
                                currentStart,
                                t.coerceIn(currentStart + MIN_SEGMENT_MS, durationMs),
                            )
                        }
                        return@awaitEachGesture
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val t = (change.position.x / widthPx * durationMs)
                            .toLong().coerceIn(0L, durationMs)
                        if (dragging == 1) {
                            currentOnRangeChange(
                                t.coerceIn(0L, currentEnd - MIN_SEGMENT_MS),
                                currentEnd,
                            )
                        } else {
                            currentOnRangeChange(
                                currentStart,
                                t.coerceIn(currentStart + MIN_SEGMENT_MS, durationMs),
                            )
                        }
                        change.consume()
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val startX = if (durationMs > 0) startMs.toFloat() / durationMs * w else 0f
            val endX = if (durationMs > 0) endMs.toFloat() / durationMs * w else w
            drawRect(
                color = selColor,
                topLeft = Offset(startX, 0f),
                size = Size((endX - startX).coerceAtLeast(0f), h),
            )
            val n = peaks.size
            if (n > 0) {
                val barW = w / n
                val midY = h / 2f
                for (i in 0 until n) {
                    val x = i * barW
                    val amp = (peaks[i] * h * 0.45f).coerceAtLeast(1.5f)
                    val inSel = x >= startX && x <= endX
                    drawLine(
                        color = if (inSel) primary else dim.copy(alpha = 0.55f),
                        start = Offset(x + barW / 2f, midY - amp),
                        end = Offset(x + barW / 2f, midY + amp),
                        strokeWidth = (barW * 0.6f).coerceAtLeast(1.5f),
                    )
                }
            }
            drawLine(primary, Offset(startX, 0f), Offset(startX, h), strokeWidth = 3f)
            drawLine(primary, Offset(endX, 0f), Offset(endX, h), strokeWidth = 3f)
            drawCircle(primary, radius = 9f, center = Offset(startX, 16f))
            drawCircle(primary, radius = 9f, center = Offset(endX, 16f))
            if (playheadMs != null && durationMs > 0) {
                val px = playheadMs.toFloat() / durationMs * w
                drawLine(playheadColor, Offset(px, 0f), Offset(px, h), strokeWidth = 2.5f)
            }
        }
    }
}
