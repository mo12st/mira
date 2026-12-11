/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 */
package com.lagradost.cloudstream3.ui.mira

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lagradost.cloudstream3.utils.MiraSync
import com.mivo.app.R
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Library sync, the way the settings page shows it: one sheet, the state it is in, and the one
 * button that applies. It says plainly when the build has no Firebase project in it instead of
 * offering a button that cannot work.
 */
@Composable
fun MiraSyncDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val configured = remember { MiraSync.isConfigured(context) }
    var account by remember { mutableStateOf(MiraSync.signedInAs()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            try {
                account = MiraSync.completeSignIn(context, result.data)
                if (account == null) message = context.getString(R.string.mira_sync_failed)
            } catch (t: Throwable) {
                message = t.message ?: context.getString(R.string.mira_sync_failed)
            } finally {
                busy = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(MiraToken.bgSurface)
                    .navigationBarsPadding()
                    .padding(horizontal = MiraScale.s5, vertical = MiraScale.s4),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(MiraShape.Pill)
                        .background(MiraToken.borderStrong)
                )
                Spacer(Modifier.height(18.dp))
            MiraText(
                text = stringResource(R.string.mira_sync_title),
                style = MiraType.Screen,
                color = MiraColors.Ivory,
            )
            Spacer(Modifier.height(8.dp))
            MiraText(
                text = stringResource(R.string.mira_sync_body),
                style = MiraType.Body,
                color = MiraColors.Muted,
            )
            Spacer(Modifier.height(20.dp))

            when {
                !configured -> {
                    MiraText(
                        text = stringResource(R.string.mira_sync_not_configured),
                        style = MiraType.Meta,
                        color = MiraColors.Muted,
                    )
                }

                account == null -> {
                    MiraPillButton(
                        text = stringResource(R.string.mira_sync_sign_in),
                        onClick = {
                            val intent = MiraSync.signInIntent(context)
                            if (intent == null) {
                                message = context.getString(R.string.mira_sync_failed)
                            } else {
                                picker.launch(intent)
                            }
                        },
                    )
                }

                else -> {
                    MiraText(
                        text = account ?: "",
                        style = MiraType.RowTitle,
                        color = MiraColors.Ivory,
                    )
                    Spacer(Modifier.height(4.dp))
                    val last = MiraSync.lastSyncAt(context)
                    MiraText(
                        text = if (last == 0L) {
                            stringResource(R.string.mira_sync_never)
                        } else {
                            val stamp = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())
                                .format(Date(last))
                            stringResource(R.string.mira_sync_last, stamp)
                        },
                        style = MiraType.Meta,
                        color = MiraColors.Muted,
                    )
                    Spacer(Modifier.height(16.dp))
                    MiraPillButton(
                        text = stringResource(R.string.mira_sync_now),
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val outcome = MiraSync.sync(context)
                                    message = context.getString(
                                        R.string.mira_sync_done, outcome.pushed, outcome.pulled
                                    )
                                } catch (t: Throwable) {
                                    message = t.message ?: context.getString(R.string.mira_sync_failed)
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    MiraPillButton(
                        text = stringResource(R.string.mira_sync_sign_out),
                        filled = false,
                        onClick = {
                            MiraSync.signOut()
                            account = null
                            message = null
                        },
                    )
                }
            }

            if (busy) {
                Spacer(Modifier.height(12.dp))
                MiraText(
                    text = stringResource(R.string.mira_sync_working),
                    style = MiraType.Meta,
                    color = MiraColors.Muted,
                )
            }
            message?.let { text ->
                Spacer(Modifier.height(12.dp))
                MiraText(text = text, style = MiraType.Meta, color = MiraColors.Muted)
            }

                Spacer(Modifier.height(16.dp))
                MiraText(
                    text = stringResource(R.string.mira_sync_close),
                    style = MiraType.Button,
                    color = MiraColors.Muted,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(MiraShape.Pill)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = MiraScale.s4, vertical = MiraScale.s3),
                )
            }
        }
    }
}
