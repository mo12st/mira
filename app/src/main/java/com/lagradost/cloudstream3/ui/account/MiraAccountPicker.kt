/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 */
package com.lagradost.cloudstream3.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lagradost.cloudstream3.ui.mira.MiraColors
import com.lagradost.cloudstream3.ui.mira.MiraSpace
import com.lagradost.cloudstream3.ui.mira.MiraText
import com.lagradost.cloudstream3.ui.mira.MiraType
import com.lagradost.cloudstream3.utils.DataStoreHelper.Account
import com.mira.app.R

/**
 * The account picker in MIRA's own identity: one page, rows with a hairline between them, the
 * account's first letter in a Graphite circle instead of the stock round picture, and the account
 * that was used last carrying the 2px red underline the tabs use.
 *
 * The actions are the ones the picker always had: a tap picks an account, a long press edits it,
 * the pencil switches the whole page into edit mode, and a locked account asks for its PIN first.
 */
@Composable
fun MiraAccountPicker(
    state: AccountState,
    onAction: (AccountAction) -> Unit,
) {
    var waitingForPin by remember { mutableStateOf<Account?>(null) }

    waitingForPin?.let { account ->
        val pin = account.lockPin
        if (pin == null) {
            waitingForPin = null
        } else {
            AccountScreen.EnterPinDialog(
                expected = pin,
                onDismissRequest = { waitingForPin = null },
                onCorrect = {
                    waitingForPin = null
                    onAction(AccountAction.LoginWithAccount(account.keyIndex))
                },
            )
        }
    }

    Scaffold { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MiraColors.Obsidian)
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Icon(
                    painter = painterResource(
                        if (state.canEditAccount) R.drawable.close_24px else R.drawable.edit_24px
                    ),
                    contentDescription = stringResource(R.string.manage_accounts),
                    tint = MiraColors.Muted,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { onAction(AccountAction.SetEditMode(!state.canEditAccount)) },
                )
            }
            Spacer(Modifier.height(10.dp))
            MiraText(
                text = stringResource(
                    if (state.canEditAccount) R.string.manage_accounts else R.string.select_an_account
                ),
                style = MiraType.Screen,
                color = MiraColors.Ivory,
            )
            Spacer(Modifier.height(6.dp))
            MiraText(
                text = stringResource(R.string.mira_accounts_subtitle),
                style = MiraType.Body,
                color = MiraColors.Muted,
            )
            Spacer(Modifier.height(20.dp))

            Hairline()
            state.accounts.sorted.forEach { key ->
                val account = state.accounts.data[key] ?: return@forEach
                AccountRow(
                    account = account,
                    isCurrent = state.lastLoginKeyIndex == account.keyIndex,
                    onClick = {
                        when {
                            state.canEditAccount -> onAction(AccountAction.EditAccount(account))
                            account.lockPin != null -> waitingForPin = account
                            else -> onAction(AccountAction.LoginWithAccount(account.keyIndex))
                        }
                    },
                    onLongClick = { onAction(AccountAction.EditAccount(account)) },
                )
                Hairline()
            }
            AddRow(onClick = { onAction(AccountAction.NewAccount) })
            Hairline()
            Spacer(Modifier.height(MiraSpace.Bottom))
        }
    }
}

@Composable
private fun Hairline() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MiraColors.Line),
    )
}

@Composable
private fun AccountRow(
    account: Account,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(account)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            MiraText(
                text = account.name,
                style = MiraType.RowTitle,
                color = MiraColors.Ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.drawBehind {
                    if (isCurrent) {
                        val thickness = 2.dp.toPx()
                        drawRect(
                            color = MiraColors.Red,
                            topLeft = Offset(0f, size.height - thickness),
                            size = Size(size.width, thickness),
                        )
                    }
                },
            )
            if (isCurrent) {
                Spacer(Modifier.height(4.dp))
                MiraText(
                    text = stringResource(R.string.mira_account_current),
                    style = MiraType.Meta,
                    color = MiraColors.Muted,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Icon(
            painter = painterResource(R.drawable.ic_set_chevron),
            contentDescription = null,
            tint = MiraColors.Muted,
            modifier = Modifier
                .size(16.dp)
                .scale(scaleX = if (rtl) 1f else -1f, scaleY = 1f),
        )
    }
}

/** His own picture wins when he set one; the initial is only what a new account starts with. */
@Composable
private fun Avatar(account: Account) {
    val custom = account.customImage
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MiraColors.Graphite)
            .border(1.dp, MiraColors.Line, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (!custom.isNullOrBlank()) {
            AsyncImage(
                model = custom,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MiraText(
                text = account.name.trim().firstOrNull()?.toString() ?: "?",
                style = MiraType.CardTitle,
                color = MiraColors.Ivory,
                fontSize = 18.sp,
            )
        }
    }
}

@Composable
private fun AddRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .border(1.dp, MiraColors.Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            MiraText(
                text = "+",
                style = MiraType.CardTitle,
                color = MiraColors.Muted,
                fontSize = 20.sp,
            )
        }
        Spacer(Modifier.width(14.dp))
        MiraText(
            text = stringResource(R.string.add_account),
            style = MiraType.RowTitle,
            color = MiraColors.Ivory,
        )
    }
}
