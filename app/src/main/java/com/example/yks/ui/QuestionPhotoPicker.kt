package com.example.yks.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.yks.data.QuestionPhotos
import kotlinx.coroutines.launch
import java.io.File

@Stable
class QuestionPhotoAttach internal constructor(
    val busy: Boolean,
    val takePhoto: () -> Unit,
    val pickFromGallery: () -> Unit
)

/**
 * Camera + Photo Picker launchers. Both paths copy into app-private storage before returning [onPhoto];
 * no storage or camera permission is required.
 */
@Composable
fun rememberQuestionPhotoAttach(
    onPhoto: (String) -> Unit,
    onError: () -> Unit
): QuestionPhotoAttach {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pendingCameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val currentOnPhoto by rememberUpdatedState(onPhoto)
    val currentOnError by rememberUpdatedState(onError)

    fun import(uri: Uri, tempPath: String?) {
        if (busy) return
        busy = true
        scope.launch {
            val path = QuestionPhotos.import(context, uri)
            if (tempPath != null) runCatching { File(tempPath).delete() }
            busy = false
            if (path != null) currentOnPhoto(path) else currentOnError()
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        val temp = pendingCameraPath
        pendingCameraUri = null
        pendingCameraPath = null
        if (ok && uri != null) import(Uri.parse(uri), temp)
        else if (temp != null) runCatching { File(temp).delete() }
    }

    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) import(uri, null)
    }

    return remember(busy, takePicture, pickMedia) {
        QuestionPhotoAttach(
            busy = busy,
            takePhoto = {
                if (!busy) {
                    var temp: File? = null
                    try {
                        temp = QuestionPhotos.newCameraFile(context)
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.applicationContext.packageName}.fileprovider",
                            temp
                        )
                        pendingCameraUri = uri.toString()
                        pendingCameraPath = temp.absolutePath
                        takePicture.launch(uri)
                    } catch (_: Exception) {
                        pendingCameraUri = null
                        pendingCameraPath = null
                        if (temp != null) runCatching { temp.delete() }
                        currentOnError()
                    }
                }
            },
            pickFromGallery = {
                if (!busy) {
                    try {
                        pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    } catch (_: Exception) {
                        currentOnError()
                    }
                }
            }
        )
    }
}

/**
 * Shared choose-source dialog. [primaryDismissLabel] is the right-hand button ("Skip for now" after
 * logging, or "Cancel" in the logged list). Optional [onSecondaryDismiss] is used for "Remove photo".
 */
@Composable
fun QuestionPhotoDialog(
    title: String,
    busy: Boolean,
    error: String?,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    primaryDismissLabel: String,
    onPrimaryDismiss: () -> Unit,
    secondaryDismissLabel: String? = null,
    onSecondaryDismiss: (() -> Unit)? = null,
    onDismissRequest: () -> Unit = onPrimaryDismiss
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismissRequest() },
        containerColor = LocalLook.current.solid,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (busy) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(tr("Preparing photo…"))
                    }
                }
                if (error != null) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                Button(onClick = onCamera, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Take photo"))
                }
                OutlinedButton(onClick = onGallery, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Choose from gallery"))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onPrimaryDismiss, enabled = !busy) {
                Text(tr(primaryDismissLabel))
            }
        },
        dismissButton = if (onSecondaryDismiss != null && secondaryDismissLabel != null) {
            {
                TextButton(onClick = onSecondaryDismiss, enabled = !busy) {
                    Text(tr(secondaryDismissLabel))
                }
            }
        } else null
    )
}
