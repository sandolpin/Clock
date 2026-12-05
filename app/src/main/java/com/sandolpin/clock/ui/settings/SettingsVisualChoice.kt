package com.sandolpin.clock.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val CardWidth = 132.dp
private val CardHeight = 86.dp

/**
 * 図(イラスト)つきの選択項目。選択肢が図の入ったカードとして並び、タップで選ぶ。
 * 選ばれているカードは、色つきの太い枠と薄い色の背景で目立たせる。
 *
 * @param illustration 選択肢ごとの図を描く関数。カードの中(132×86dp)に入る
 */
@Composable
fun <T> SettingsVisualChoice(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    illustration: @Composable (T) -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.38f)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            options.forEach { option ->
                val isSelected = option == selected
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .size(CardWidth, CardHeight)
                            .selectable(
                                selected = isSelected,
                                enabled = enabled,
                                role = Role.RadioButton,
                                onClick = { onSelected(option) },
                            ),
                    ) {
                        Box(
                            modifier = Modifier.padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) { illustration(option) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

// ---------------- 図の部品 ----------------

/** 図の中の「21:48」。 */
@Composable
private fun SampleTime() {
    Text("21:48", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

/** 図の中の、アナログ時計を表す灰色の丸。 */
@Composable
private fun SampleAnalog() {
    Box(
        modifier = Modifier
            .size(46.dp)
            .background(MaterialTheme.colorScheme.outline, androidx.compose.foundation.shape.CircleShape),
    )
}

/** 図の中の、ウィジェットを表す灰色の小さな四角2つ。 */
@Composable
private fun SampleWidgets() {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(2) {
            Box(
                modifier = Modifier
                    .size(width = 16.dp, height = 12.dp)
                    .background(MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp)),
            )
        }
    }
}

/** アナログ時計の位置の図。左: 丸が左・時刻が右 / 右: その逆。 */
@Composable
fun AnalogPositionIllustration(left: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        if (left) {
            SampleAnalog()
            SampleTime()
        } else {
            SampleTime()
            SampleAnalog()
        }
    }
}

/** 非表示のときのレイアウトの図。パターン1: 時刻の下に線と四角 / パターン2: 左に時刻、縦線、右に四角。 */
@Composable
fun NoAnalogLayoutIllustration(stacked: Boolean) {
    val line = MaterialTheme.colorScheme.outline
    if (stacked) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SampleTime()
            Spacer(Modifier.height(4.dp))
            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(line))
            Spacer(Modifier.height(6.dp))
            SampleWidgets()
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SampleTime()
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.width(2.dp).height(46.dp).background(line))
            Spacer(Modifier.width(8.dp))
            SampleWidgets()
        }
    }
}
