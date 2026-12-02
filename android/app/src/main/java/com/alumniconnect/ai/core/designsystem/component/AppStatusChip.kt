package com.alumniconnect.ai.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alumniconnect.ai.core.designsystem.token.AppDimens
import com.alumniconnect.ai.core.designsystem.token.AppFontFamily
import com.alumniconnect.ai.core.designsystem.token.AppRadius
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette

/**
 * نبرات شريحة الحالة الموجودة في التصميم (`.st`, `.st.ok`, `.st.warn`, `.st.bad`,
 * `.st.info`, `.st.ink`).
 */
enum class AppStatusTone { Neutral, Success, Warning, Error, Info, Ink }

@Immutable
private data class ChipVisuals(val content: Color, val background: Color, val border: Color)

/**
 * شريحة حالة صغيرة (`.st`): نص 10.5sp بوزن 600، نصف قطر 4dp، حشو 2x6.
 *
 * بترث الخط من الهوية (IBM Plex Sans Arabic) والنص بييجي من الشاشة،
 * فمفيش أي نص ثابت في المكوّن.
 */
@Composable
fun AppStatusChip(
    text: String,
    modifier: Modifier = Modifier,
    tone: AppStatusTone = AppStatusTone.Neutral
) {
    val palette = LocalAppPalette.current
    val visuals = when (tone) {
        AppStatusTone.Neutral -> ChipVisuals(palette.inkSecondary, palette.card, palette.line)
        AppStatusTone.Success -> ChipVisuals(
            palette.success,
            palette.success.copy(alpha = 0.06f),
            palette.success.copy(alpha = 0.28f)
        )
        AppStatusTone.Warning -> ChipVisuals(
            palette.brassOnContainer,
            palette.brass.copy(alpha = 0.08f),
            palette.brass.copy(alpha = 0.32f)
        )
        AppStatusTone.Error -> ChipVisuals(
            palette.error,
            palette.error.copy(alpha = 0.06f),
            palette.error.copy(alpha = 0.28f)
        )
        AppStatusTone.Info -> ChipVisuals(
            palette.primary,
            palette.primaryContainer,
            palette.primary.copy(alpha = 0.28f)
        )
        AppStatusTone.Ink -> ChipVisuals(palette.onInk, palette.ink, palette.ink)
    }

    val shape = RoundedCornerShape(AppRadius.extraSmall)
    Row(
        modifier = modifier
            .clip(shape)
            .background(visuals.background)
            .border(AppDimens.borderWidth, visuals.border, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(visuals.content)
        )
        Text(
            text = text,
            style = TextStyle(
                fontFamily = AppFontFamily.sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
                lineHeight = 15.sp
            ),
            color = visuals.content,
            maxLines = 1
        )
    }
}
