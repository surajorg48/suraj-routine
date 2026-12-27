package com.suraj.routine.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.ui.theme.BrandPrimary
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.LocalAccentColor
import com.suraj.routine.ui.theme.PureBlack
import com.suraj.routine.ui.theme.SlateContainer
import com.suraj.routine.ui.theme.SlateSurface
import com.suraj.routine.ui.theme.TextMuted
import com.suraj.routine.ui.theme.TextPrimary

/**
 * openGym pure-black header with bold screen title, till-date Day badge, and clean circular icon triggers.
 */
@Composable
fun AppHeader(
    title: String = "Summary",
    subtitle: String = "Suraj ${com.suraj.routine.data.AppVersion.VERSION_LABEL} • Recomp",
    useCustomPhotoBadge: Boolean = false,
    onOpenGuide: () -> Unit,
    onQuickToday: () -> Unit,
    onOpenWarmup: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val activeAccent = LocalAccentColor.current
    val context = LocalContext.current
    val customPhotoBmp = androidx.compose.runtime.remember(useCustomPhotoBadge) {
        if (!useCustomPhotoBadge) null else runCatching {
            val f = com.suraj.routine.service.AppIconManager.getSavedCustomIconFile(context) ?: return@runCatching null
            android.graphics.BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
        }.getOrNull()
    }
    Surface(
        color = PureBlack,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(activeAccent),
                    contentAlignment = Alignment.Center
                ) {
                    if (customPhotoBmp != null) {
                        Image(
                            bitmap = customPhotoBmp,
                            contentDescription = "Custom App Icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(34.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.FitnessCenter,
                            contentDescription = "Suraj Routine",
                            tint = LimeOnAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SlateContainer
                        ) {
                            Text(
                                text = com.suraj.routine.data.AppVersion.VERSION_LABEL,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = activeAccent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = TextMuted,
                        maxLines = 1
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeaderActionPill(
                    icon = Icons.Rounded.Today,
                    label = "Today",
                    tint = activeAccent,
                    onClick = onQuickToday
                )
                HeaderIconDot(
                    icon = Icons.Rounded.LocalFireDepartment,
                    contentDesc = "Warmup",
                    tint = activeAccent,
                    onClick = onOpenWarmup
                )
                HeaderIconDot(
                    icon = Icons.Rounded.Settings,
                    contentDesc = "Settings",
                    tint = TextPrimary,
                    onClick = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun HeaderActionPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = SlateContainer,
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun HeaderIconDot(
    icon: ImageVector,
    contentDesc: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = SlateContainer,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}
