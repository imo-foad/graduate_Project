package com.alumniconnect.ai.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alumniconnect.ai.core.designsystem.token.AppDimens
import com.alumniconnect.ai.core.designsystem.token.AppFontFamily
import com.alumniconnect.ai.core.designsystem.token.AppRadius
import com.alumniconnect.ai.core.designsystem.token.AppSpacing
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette

/**
 * حقل إدخال مشترك مطابق للتصميم:
 * `.inp` بارتفاع 45dp ونصف قطر 10dp وخلفية بيضاء وحد --line،
 * وحد أزرق عند التركيز، وحد --clay عند الخطأ.
 *
 * استخدمنا `BasicTextField` لأن `OutlinedTextField` بيفرض ارتفاعاً أدنى (~56dp)
 * وحشواً داخلياً مختلفاً عن التصميم.
 *
 * النص العربي والإنجليزي بياخد اتجاهه من `LocalLayoutDirection`، ومحاذاة
 * البداية تلقائية، فمفيش أي `textAlign` يدوي هنا.
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    optionalLabel: String? = null,
    errorMessage: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textDirection: TextDirection = TextDirection.Content,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val palette = LocalAppPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val borderColor = when {
        errorMessage != null -> palette.error
        isFocused -> palette.primary
        else -> palette.line
    }
    val shape = RoundedCornerShape(AppRadius.small)
    val inputTextStyle = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        color = palette.ink,
        textDirection = textDirection
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkSecondary
            )
            if (optionalLabel != null) {
                Text(
                    text = optionalLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkQuaternary
                )
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(AppDimens.inputHeight)
                .clip(shape)
                .background(palette.card)
                .border(AppDimens.borderWidth, borderColor, shape)
                .semantics { if (errorMessage != null) error(errorMessage) },
            enabled = enabled,
            singleLine = singleLine,
            textStyle = inputTextStyle,
            cursorBrush = SolidColor(palette.primary),
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            interactionSource = interactionSource,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.mdPlus),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leadingIcon != null) {
                        leadingIcon()
                        Spacer(modifier = Modifier.width(AppSpacing.md))
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                text = placeholder,
                                style = inputTextStyle.copy(color = palette.inkQuaternary)
                            )
                        }
                        innerTextField()
                    }
                    if (trailingIcon != null) {
                        trailingIcon()
                    }
                }
            }
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = palette.error
            )
        }
    }
}
