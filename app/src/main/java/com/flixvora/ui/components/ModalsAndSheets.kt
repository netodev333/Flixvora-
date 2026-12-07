package com.flixvora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.res.stringResource
import com.flixvora.core.PinRules
import com.flixvora.data.MediaTitle
import com.flixvora.R
import com.flixvora.ui.design.glassPanel
import com.flixvora.ui.theme.*

private fun isValidPin(pin: String) = PinRules.isValid(pin)

@Composable
fun PinLockDialog(
    onVerify: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentTheme.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    // A PIN can be 4, 5 or 6 digits. The field used to stop at 4, so a 6-digit PIN could be
    // created and never entered again.
    val canSubmit = isValidPin(pin)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel(shape = RoundedCornerShape(20.dp), elevation = 24)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = accent.primary, modifier = Modifier.size(28.dp))
            Text(stringResource(R.string.unlock_adult_18_profile), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.enter_parental_pin), color = TextSecondary, fontSize = 12.sp)
            OutlinedTextField(
                value = pin,
                onValueChange = {
                    pin = PinRules.normalize(it)
                    error = false
                },
                label = { Text(stringResource(R.string.pin_label), color = TextSecondary, fontSize = 12.sp) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                isError = error,
                modifier = Modifier.fillMaxWidth(),
            )
            if (error) {
                Text(stringResource(R.string.incorrect_pin), color = LiveCrimson, fontSize = 11.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.cancel), color = TextSecondary)
                }
                Button(
                    onClick = { if (!onVerify(pin)) error = true },
                    enabled = canSubmit,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = accent.onPrimary,
                        disabledContainerColor = accent.primary.copy(alpha = 0.35f),
                        disabledContentColor = accent.onPrimary.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.unlock), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * First-run PIN creation for Adult mode. There is nothing to verify yet, so the dialog asks for
 * the same PIN twice and the submitted PIN becomes the lock.
 */
@Composable
fun PinSetupDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentTheme.current
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val mismatch = next.length >= PinRules.MIN_LENGTH && confirm.isNotEmpty() && next != confirm
    val canSubmit = isValidPin(next) && next == confirm

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel(shape = RoundedCornerShape(20.dp), elevation = 24)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = accent.primary, modifier = Modifier.size(28.dp))
            Text(stringResource(R.string.pin_setup_title), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.pin_setup_body), color = TextSecondary, fontSize = 12.sp)
            OutlinedTextField(
                value = next,
                onValueChange = { next = PinRules.normalize(it) },
                label = { Text(stringResource(R.string.pin_new), color = TextSecondary, fontSize = 12.sp) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = confirm,
                onValueChange = { confirm = PinRules.normalize(it) },
                label = { Text(stringResource(R.string.pin_confirm), color = TextSecondary, fontSize = 12.sp) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                isError = mismatch,
                modifier = Modifier.fillMaxWidth(),
            )
            if (mismatch) {
                Text(stringResource(R.string.pins_do_not_match), color = LiveCrimson, fontSize = 11.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.cancel), color = TextSecondary)
                }
                Button(
                    onClick = { onConfirm(next) },
                    enabled = canSubmit,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = accent.onPrimary,
                        disabledContainerColor = accent.primary.copy(alpha = 0.35f),
                        disabledContentColor = accent.onPrimary.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.pin_save_and_unlock), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun WatchPartyDialog(
    title: MediaTitle,
    onStartWatchParty: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentTheme.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel(shape = RoundedCornerShape(20.dp), elevation = 24)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.watch_party_room_fx_8492), color = accent.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Sync playback of \"${title.title}\" with friends.", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.subtitles_playback_timestamps_sync_automatically), color = TextSecondary, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.close), color = TextSecondary)
                }
                Button(
                    onClick = onStartWatchParty,
                    colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = accent.onPrimary),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.start_sync), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
