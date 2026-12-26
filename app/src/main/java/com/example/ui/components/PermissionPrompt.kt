package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SecondaryGray

@Composable
fun PermissionPrompt(
    permanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Outlined.VideoLibrary,
            contentDescription = null,
            tint = PrimaryWhite,
            modifier = Modifier.size(40.dp),
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.permission_title),
            style = MaterialTheme.typography.titleLarge,
            color = PrimaryWhite,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (permanentlyDenied) {
                stringResource(R.string.permission_denied_note)
            } else {
                stringResource(R.string.permission_body)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryGray,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = if (permanentlyDenied) onOpenSettings else onRequestPermission,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryWhite,
                contentColor = PureBlack,
            ),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("permission_action_button"),
        ) {
            Text(
                text = if (permanentlyDenied) {
                    stringResource(R.string.permission_open_settings)
                } else {
                    stringResource(R.string.permission_grant)
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        if (permanentlyDenied) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onRequestPermission,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("permission_retry_button"),
            ) {
                Text(
                    text = stringResource(R.string.permission_grant),
                    color = SecondaryGray,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
