package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondaryGray

@Composable
fun PermissionPrompt(
    permanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            modifier = Modifier.widthIn(max = 360.dp),
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 16.dp,
            enableBlur = false,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LiquidGlassSurface(
                    modifier = Modifier.size(60.dp),
                    shape = CircleShape,
                    shadowElevation = 0.dp,
                    fillAlpha = 0.14f,
                    enableBlur = false,
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VideoLibrary,
                        contentDescription = null,
                        tint = PrimaryWhite,
                        modifier = Modifier.size(28.dp),
                    )
                }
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
                )
                Spacer(modifier = Modifier.height(26.dp))

                val primaryInteraction = remember { MutableInteractionSource() }
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .glassPressScale(primaryInteraction, pressedScale = 0.96f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = primaryInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = if (permanentlyDenied) onOpenSettings else onRequestPermission,
                        )
                        .testTag("permission_action_button"),
                    shape = CircleShape,
                    fillAlpha = 0.20f,
                    shadowElevation = 6.dp,
                    enableBlur = false,
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (permanentlyDenied) {
                            stringResource(R.string.permission_open_settings)
                        } else {
                            stringResource(R.string.permission_grant)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = PrimaryWhite,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }

                if (permanentlyDenied) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val retryInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .glassPressScale(retryInteraction, pressedScale = 0.95f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = retryInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onRequestPermission,
                            )
                            .padding(horizontal = 16.dp)
                            .testTag("permission_retry_button"),
                        contentAlignment = Alignment.Center,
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
    }
}
