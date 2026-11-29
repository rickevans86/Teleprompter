package dev.telepromptor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val day =
    lightColorScheme(
        primary = Color(0xFF006553),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFB8F5E3),
        onPrimaryContainer = Color(0xFF00382E),
        secondary = Color(0xFF3B6277),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD6E9F3),
        onSecondaryContainer = Color(0xFF153547),
        background = Color(0xFFF2F7F8),
        onBackground = Color(0xFF142733),
        surface = Color(0xFFF5F9FA),
        onSurface = Color(0xFF142733),
        surfaceVariant = Color(0xFFDDE8ED),
        onSurfaceVariant = Color(0xFF415662),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFEAF2F5),
        outline = Color(0xFF667D88),
        outlineVariant = Color(0xFFC4D4DB),
    )

private val night =
    darkColorScheme(
        primary = Color(0xFF70F3CE),
        onPrimary = Color(0xFF00382E),
        primaryContainer = Color(0xFF103C35),
        onPrimaryContainer = Color(0xFFB8F5E3),
        secondary = Color(0xFFACD3E9),
        onSecondary = Color(0xFF143849),
        secondaryContainer = Color(0xFF213C4F),
        onSecondaryContainer = Color(0xFFD6E9F3),
        background = Color(0xFF0C1924),
        onBackground = Color(0xFFE7F1F6),
        surface = Color(0xFF0C1924),
        onSurface = Color(0xFFE7F1F6),
        surfaceVariant = Color(0xFF2A404D),
        onSurfaceVariant = Color(0xFFB8CBD5),
        surfaceContainerLow = Color(0xFF122332),
        surfaceContainer = Color(0xFF192D3D),
        outline = Color(0xFF8CA5B2),
        outlineVariant = Color(0xFF304958),
    )

@Composable
internal fun TelepromptorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) night else day,
        shapes =
            Shapes(
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(24.dp),
            ),
        content = content,
    )
}
