package com.sandolpin.clock.ui.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.ByteMatrix
import com.google.zxing.qrcode.encoder.Encoder

/** 周囲の余白(モジュール数)。QRコードの規格では4が推奨。 */
private const val QUIET_ZONE = 4

/** 文字列からQRコードの白黒のマス目を作る。作れない(長すぎる等)ときは null。 */
private fun buildQrMatrix(content: String): ByteMatrix? = try {
    val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
    Encoder.encode(content, ErrorCorrectionLevel.M, hints).matrix
} catch (e: Exception) {
    null
}

/**
 * QRコード。白い角丸の台の上に、黒いマスを描く。
 * ビットマップを作らず、マスを直接 Canvas に描く。マスの大きさを整数のピクセルにそろえて、
 * 線のにじみを防ぎ、他のスマホのカメラで読み取りやすくしている。
 */
@Composable
fun QrCode(content: String, modifier: Modifier = Modifier) {
    val matrix = remember(content) { buildQrMatrix(content) } ?: return

    Box(
        modifier = modifier
            .border(2.dp, Color(0xFF555555), RoundedCornerShape(18.dp))
            .background(Color.White, RoundedCornerShape(18.dp)),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val modules = matrix.width + QUIET_ZONE * 2
            val cell = (size.minDimension / modules).toInt().coerceAtLeast(1).toFloat()
            val origin = Offset(
                x = (size.width - cell * modules) / 2f,
                y = (size.height - cell * modules) / 2f,
            )
            for (y in 0 until matrix.height) {
                for (x in 0 until matrix.width) {
                    if (matrix.get(x, y).toInt() == 1) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(
                                origin.x + (x + QUIET_ZONE) * cell,
                                origin.y + (y + QUIET_ZONE) * cell,
                            ),
                            size = Size(cell, cell),
                        )
                    }
                }
            }
        }
    }
}
