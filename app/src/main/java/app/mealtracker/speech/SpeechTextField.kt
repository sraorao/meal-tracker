package app.mealtracker.speech

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.core.content.ContextCompat
import app.mealtracker.R

@Composable
fun rememberSpeechInput(): SpeechInput {
    val context = LocalContext.current
    val speech = remember { SpeechInput(context) }
    DisposableEffect(speech) { onDispose { speech.destroy() } }
    return speech
}

/**
 * A text field with a microphone button. Recognised speech replaces the text, or is
 * appended when [append] is true (for longer descriptions), after [appendWith].
 */
@Composable
fun SpeechTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    append: Boolean = false,
    appendWith: String = " ",
    singleLine: Boolean = true,
    supportingText: String? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val preview = LocalInspectionMode.current
    val speech = if (preview) null else rememberSpeechInput()
    val context = LocalContext.current

    fun listen() = speech?.start { heard ->
        onValueChange(if (append && value.isNotBlank()) "${value.trimEnd()}$appendWith$heard" else heard)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listen()
    }

    val listening = speech?.status == SpeechInput.Status.LISTENING
    val hint = when {
        listening -> "Listening… " + speech.partial
        speech?.error != null -> speech.error
        else -> supportingText
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        isError = isError || speech?.error != null,
        keyboardOptions = keyboardOptions,
        supportingText = hint?.let { { Text(it) } },
        trailingIcon = {
            if (preview || speech?.isAvailable == true) {
                IconButton(onClick = {
                    when {
                        listening -> speech.stop()
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED -> listen()
                        else -> permission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }) {
                    Icon(
                        painterResource(R.drawable.ic_mic),
                        contentDescription = if (listening) "Stop listening" else "Speak",
                        tint = if (listening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        modifier = modifier,
    )
}
