package com.sightcraft.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType

/**
 * 数值输入框（编辑器精确调参）：高 44dp（触控热区经 `minimumInteractiveComponentSize()` 扩至 ≥48dp，M5-05）、
 * 圆角 12dp、`--surface-2` 底 + 细描边，等宽数字居中，右侧可选单位后缀（dp / %）。
 *
 * 行为：输入时若落在 [range] 内立即回调；失焦或 IME「完成」时把越界 / 空值钳制回范围并同步文本。
 * 越界文本以 `--danger` 描边提示。
 */
@Composable
fun ScNumberField(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    range: IntRange = 0..9999,
    suffix: String? = null,
    enabled: Boolean = true,
) {
    val colors = SightCraftTheme.colors
    val focusManager = LocalFocusManager.current
    var text by remember(value) { mutableStateOf(value.toString()) }
    var focused by remember { mutableStateOf(false) }
    val parsed = text.toIntOrNull()
    val inRange = parsed != null && parsed in range

    fun commit() {
        val target = (parsed ?: value).coerceIn(range.start, range.endInclusive)
        text = target.toString()
        if (target != value) onValueChange(target)
    }

    val shape = RoundedCornerShape(12.dp)
    val borderColor = when {
        focused -> colors.brandLine
        text.isNotEmpty() && !inRange -> colors.danger
        else -> colors.lineStrong
    }
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .minimumInteractiveComponentSize()
            .height(44.dp)
            .clip(shape)
            .background(colors.surface2)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                val digits = raw.filter(Char::isDigit).take(4)
                text = digits
                val number = digits.toIntOrNull()
                if (number != null && number in range) onValueChange(number)
            },
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { state ->
                    if (focused && !state.isFocused) commit()
                    focused = state.isFocused
                },
            enabled = enabled,
            singleLine = true,
            textStyle = SightCraftType.monoValue.copy(color = colors.ink, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    commit()
                    focusManager.clearFocus()
                },
            ),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.Center) { innerTextField() }
            },
        )
        if (suffix != null) {
            Spacer(Modifier.width(4.dp))
            Text(text = suffix, style = SightCraftType.monoSmall, color = colors.muted)
        }
    }
}
