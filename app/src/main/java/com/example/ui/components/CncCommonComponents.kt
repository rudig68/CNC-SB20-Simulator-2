package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.MachinePath
import com.example.ui.theme.CncBluePrimary
import com.example.ui.theme.CncBorder
import com.example.ui.theme.CncGreenNormal
import com.example.ui.theme.CncMaterialGray
import com.example.ui.theme.CncMonoSmall
import com.example.ui.theme.CncOrangeActive
import com.example.ui.theme.CncPanel
import com.example.ui.theme.CncPanelElevated
import com.example.ui.theme.CncTextSecondary
import com.example.ui.theme.CncYellowArc
import com.example.ui.theme.CncYellowContainer

@Composable
fun StarSb20LogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val cd = stringResource(R.string.cd_app_logo)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(CncPanelElevated)
            .border(1.dp, CncBluePrimary.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .semantics { contentDescription = cd },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.78f)) {
            val w = this.size.width
            val h = this.size.height
            val cy = h / 2f
            val cx = w / 2f
            val r = minOf(w, h) * 0.42f

            // Outer precision chuck ring
            drawCircle(
                color = CncBluePrimary,
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = w * 0.06f)
            )
            // Centerline
            drawLine(
                color = CncBluePrimary.copy(alpha = 0.6f),
                start = Offset(w * 0.08f, cy),
                end = Offset(w * 0.92f, cy),
                strokeWidth = w * 0.03f
            )
            // Stepped bar stock
            val stockPath = Path().apply {
                moveTo(w * 0.16f, cy - h * 0.17f)
                lineTo(w * 0.48f, cy - h * 0.17f)
                lineTo(w * 0.48f, cy - h * 0.10f)
                lineTo(w * 0.68f, cy - h * 0.10f)
                lineTo(w * 0.68f, cy + h * 0.10f)
                lineTo(w * 0.48f, cy + h * 0.10f)
                lineTo(w * 0.48f, cy + h * 0.17f)
                lineTo(w * 0.16f, cy + h * 0.17f)
                close()
            }
            drawPath(stockPath, color = CncMaterialGray)

            // Rapid green vector
            drawLine(
                color = CncGreenNormal,
                start = Offset(w * 0.84f, h * 0.18f),
                end = Offset(w * 0.68f, cy - h * 0.12f),
                strokeWidth = w * 0.055f,
                cap = StrokeCap.Round
            )
            // Active orange insert
            val insertPath = Path().apply {
                moveTo(w * 0.66f, cy - h * 0.10f)
                lineTo(w * 0.82f, h * 0.16f)
                lineTo(w * 0.88f, h * 0.34f)
                close()
            }
            drawPath(insertPath, color = CncOrangeActive)
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = CncMonoSmall,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PathSwitcherBar(
    activePath: MachinePath,
    onSelectPath: (MachinePath) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = CncPanel,
        border = BorderStroke(1.dp, CncBorder)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MachinePath.entries.forEach { path ->
                val selected = path == activePath
                Surface(
                    onClick = { onSelectPath(path) },
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("path_tab_${path.name.lowercase()}"),
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) CncBluePrimary.copy(alpha = 0.22f) else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, CncBluePrimary) else null
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = path.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) CncBluePrimary else CncTextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SafetyDisclaimerBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = CncYellowContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, CncYellowArc.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = "Disclaimer keselamatan",
                tint = CncYellowArc,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.disclaimer_safety),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CncTextSecondary
            )
        }
    }
}
