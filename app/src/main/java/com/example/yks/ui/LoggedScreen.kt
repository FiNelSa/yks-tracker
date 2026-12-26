package com.example.yks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.yks.data.LoggedRow
import com.example.yks.data.MISTAKE_REASONS
import com.example.yks.data.QuestionPhotos
import com.example.yks.data.Section
import kotlinx.coroutines.launch
import java.io.File

/**
 * Every logged question with its exam, lesson and number. Tap the thumbnail to view it full-screen;
 * tap the add tile to attach a photo later. The edit icon tags a topic and mistake reason.
 * The trash icon removes it from this list (the exam's score is untouched).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoggedScreen(
    rows: List<LoggedRow>,
    lessonName: (String) -> String,
    sections: List<Section> = emptyList(),
    onDelete: (LoggedRow) -> Unit,
    onPhotoChange: (LoggedRow, String?) -> Unit,
    onMetaChange: (LoggedRow, String?, String?) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var viewerId by rememberSaveable { mutableLongStateOf(-1L) }
    var dialogId by rememberSaveable { mutableLongStateOf(-1L) }
    var editMetaId by rememberSaveable { mutableLongStateOf(-1L) }
    var photoError by remember { mutableStateOf(false) }
    val dialogRow = rows.firstOrNull { it.id == dialogId }
    val viewerRow = rows.firstOrNull { it.id == viewerId }
    val editMetaRow = rows.firstOrNull { it.id == editMetaId }
    val topicNames = remember(sections) {
        sections.flatMap { s -> s.topics.map { it.id to it.name } }.toMap()
    }
    val attach = rememberQuestionPhotoAttach(
        onPhoto = { path ->
            val target = rows.firstOrNull { it.id == dialogId }
            if (target != null) onPhotoChange(target, path)
            else scope.launch { QuestionPhotos.delete(context, path) }
            dialogId = -1L
            photoError = false
        },
        onError = { photoError = true }
    )

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (rows.isEmpty()) item(key = "empty-state", contentType = "empty-state") {
            AppleCard(Modifier.fillMaxWidth()) {
                Text(tr("No logged questions."), Modifier.padding(16.dp), color = LocalLook.current.label2)
            }
        }
        itemsIndexed(rows, key = { _, r -> r.id }, contentType = { _, _ -> "logged-question" }) { i, r ->
            AppleCard(Modifier.fillMaxWidth().animateItem().appear(i), radius = 20.dp) {
                Row(Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically) {
                    LoggedPhotoThumb(r) {
                        photoError = false
                        if (r.photoPath != null) viewerId = r.id else dialogId = r.id
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${lessonName(r.sectionId)} · ${tr("Q")}${r.number}",
                            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${r.label} · ${examDay(r.date)}", style = MaterialTheme.typography.bodySmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val metaParts = listOfNotNull(
                            tr(r.outcome.name.lowercase()),
                            r.reason?.let { tr(it) },
                            r.topicId?.let { topicNames[it] ?: it.substringAfter(':') }
                        )
                        Text(metaParts.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton({ editMetaId = r.id }) { Icon(Icons.Default.Edit, tr("Tag mistake")) }
                    IconButton({
                        onDelete(r)
                        if (viewerId == r.id) viewerId = -1L
                        if (dialogId == r.id) dialogId = -1L
                        if (editMetaId == r.id) editMetaId = -1L
                    }) { Icon(Icons.Default.Delete, tr("Remove from logged")) }
                }
            }
        }
    }

    if (viewerRow != null && viewerRow.photoPath != null) {
        val title = "${lessonName(viewerRow.sectionId)} · ${tr("Q")}${viewerRow.number}"
        Dialog(
            onDismissRequest = { viewerId = -1L },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                AsyncImage(
                    model = File(viewerRow.photoPath!!),
                    contentDescription = tr("Question photo"),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().systemBarsPadding().padding(top = 56.dp, bottom = 84.dp)
                )
                Row(
                    Modifier.fillMaxWidth().align(Alignment.TopCenter).systemBarsPadding().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    TextButton({ viewerId = -1L }) { Text(tr("Close"), color = Color.White) }
                }
                Row(
                    Modifier.fillMaxWidth().align(Alignment.BottomCenter).systemBarsPadding().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button({ photoError = false; dialogId = viewerRow.id }, Modifier.weight(1f)) {
                        Text(tr("Replace photo"))
                    }
                    OutlinedButton(
                        {
                            onPhotoChange(viewerRow, null)
                            dialogId = -1L
                            viewerId = -1L
                        },
                        Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) { Text(tr("Remove photo")) }
                }
            }
        }
    }

    if (dialogRow != null) {
        val hasPhoto = dialogRow.photoPath != null
        QuestionPhotoDialog(
            title = "${tr(if (hasPhoto) "Replace photo" else "Add photo")} · ${lessonName(dialogRow.sectionId)} #${dialogRow.number}",
            busy = attach.busy,
            error = if (photoError) tr("Couldn't load that photo. Try another.") else null,
            onCamera = { photoError = false; attach.takePhoto() },
            onGallery = { photoError = false; attach.pickFromGallery() },
            primaryDismissLabel = "Cancel",
            onPrimaryDismiss = { dialogId = -1L; photoError = false },
            secondaryDismissLabel = if (hasPhoto) "Remove photo" else null,
            onSecondaryDismiss = if (hasPhoto) ({
                onPhotoChange(dialogRow, null)
                dialogId = -1L
                photoError = false
            }) else null,
            onDismissRequest = { dialogId = -1L; photoError = false }
        )
    }

    if (editMetaRow != null) {
        val sectionTopics = remember(sections, editMetaRow.sectionId) {
            sections.firstOrNull { it.id == editMetaRow.sectionId }?.topics.orEmpty()
        }
        var selectedReason by remember(editMetaRow.id) { mutableStateOf(editMetaRow.reason) }
        var selectedTopic by remember(editMetaRow.id) { mutableStateOf(editMetaRow.topicId) }
        AlertDialog(
            onDismissRequest = { editMetaId = -1L },
            containerColor = LocalLook.current.solid,
            title = { Text("${tr("Tag mistake")} · ${lessonName(editMetaRow.sectionId)} #${editMetaRow.number}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Reason"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MISTAKE_REASONS.forEach { reason ->
                            FilterChip(
                                selected = selectedReason == reason,
                                onClick = { selectedReason = if (selectedReason == reason) null else reason },
                                label = { Text(tr(reason)) }
                            )
                        }
                    }
                    if (sectionTopics.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(tr("Topic"), style = MaterialTheme.typography.labelLarge)
                        LazyColumn(Modifier.heightIn(max = 180.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            itemsIndexed(sectionTopics, key = { _, t -> t.id }) { _, topic ->
                                FilterChip(
                                    selected = selectedTopic == topic.id,
                                    onClick = { selectedTopic = if (selectedTopic == topic.id) null else topic.id },
                                    label = { Text(topic.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton({
                    onMetaChange(editMetaRow, selectedTopic, selectedReason)
                    editMetaId = -1L
                }) { Text(tr("Save")) }
            },
            dismissButton = {
                TextButton({ editMetaId = -1L }) { Text(tr("Cancel")) }
            }
        )
    }
}

@Composable
private fun LoggedPhotoThumb(row: LoggedRow, onClick: () -> Unit) {
    val look = LocalLook.current
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.size(60.dp).clip(shape).background(look.accent.copy(alpha = 0.12f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (row.photoPath != null) {
            AsyncImage(
                model = File(row.photoPath),
                contentDescription = tr("Question photo"),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(Icons.Default.Add, contentDescription = tr("Add photo"), tint = look.accent)
        }
    }
}
