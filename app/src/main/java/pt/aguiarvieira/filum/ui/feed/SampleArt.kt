package pt.aguiarvieira.filum.ui.feed

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import pt.aguiarvieira.filum.model.SampleScene
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Flat, made-up illustrations for sample posts, so previews and screenshots show something
 * picture-like without using anyone's photos.
 */
@Composable
fun SampleArt(scene: SampleScene, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        when (scene) {
            SampleScene.Valley -> valley()
            SampleScene.City -> city()
            SampleScene.Pet -> pet()
            SampleScene.Nebula -> nebula()
            SampleScene.Keyboard -> keyboard()
        }
    }
}

private fun DrawScope.ridge(color: Color, base: Float, amplitude: Float, waves: Float, phase: Float) {
    val steps = 64
    val path = Path().apply {
        moveTo(0f, size.height)
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val y = base - amplitude * sin(t * waves * 2f * PI.toFloat() + phase) -
                amplitude * 0.35f * sin(t * waves * 5.3f * PI.toFloat() + phase * 2f)
            lineTo(size.width * t, y)
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.fogBand(y: Float, thickness: Float, alpha: Float) {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = alpha), Color.White.copy(alpha = 0f)),
            startY = y - thickness,
            endY = y + thickness,
        ),
        topLeft = Offset(0f, y - thickness),
        size = Size(size.width, thickness * 2),
    )
}

/** Misty layered hills at sunrise. */
private fun DrawScope.valley() {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFFF6DFC0), Color(0xFFC9DCCD)), endY = h * 0.6f))
    drawCircle(Color(0xFFFFF3DC), radius = min(w, h) * 0.11f, center = Offset(w * 0.7f, h * 0.3f))
    ridge(Color(0xFFA3BEA9), h * 0.47f, h * 0.06f, 1.2f, 0.4f)
    fogBand(h * 0.52f, h * 0.05f, 0.55f)
    ridge(Color(0xFF739883), h * 0.6f, h * 0.06f, 1.7f, 1.3f)
    fogBand(h * 0.65f, h * 0.05f, 0.5f)
    ridge(Color(0xFF4A6F5B), h * 0.74f, h * 0.05f, 2.3f, 2.2f)
    fogBand(h * 0.79f, h * 0.04f, 0.35f)
    ridge(Color(0xFF2C4738), h * 0.9f, h * 0.05f, 3.1f, 0.9f)
}

/** Rooftops at golden hour with a yellow tram climbing the street. */
private fun DrawScope.city() {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFFF2B15C), Color(0xFFE98A5C), Color(0xFFB8604C)), endY = h * 0.7f))
    drawCircle(Color(0xFFFFE2A8), radius = w * 0.16f, center = Offset(w * 0.3f, h * 0.42f))
    val random = Random(28)
    var x = -w * 0.05f
    while (x < w) {
        val bw = w * (0.12f + random.nextFloat() * 0.12f)
        val top = h * (0.34f + random.nextFloat() * 0.18f)
        val shade = if (random.nextBoolean()) Color(0xFF7A3B32) else Color(0xFF8F4A36)
        drawRect(shade, Offset(x, top), Size(bw, h - top))
        // Roof.
        val roof = Path().apply {
            moveTo(x - bw * 0.04f, top)
            lineTo(x + bw / 2, top - bw * 0.28f)
            lineTo(x + bw * 1.04f, top)
            close()
        }
        drawPath(roof, Color(0xFFB4533A))
        var wy = top + bw * 0.2f
        while (wy < h * 0.8f) {
            var wx = x + bw * 0.16f
            while (wx < x + bw * 0.8f) {
                val lit = random.nextFloat() < 0.35f
                drawRect(if (lit) Color(0xFFFFD58A) else Color(0xFF5E2C27), Offset(wx, wy), Size(bw * 0.16f, bw * 0.22f))
                wx += bw * 0.3f
            }
            wy += bw * 0.4f
        }
        x += bw
    }
    // Street rising to the right, with rails and the overhead wire.
    val street = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.9f)
        lineTo(w, h * 0.78f)
        lineTo(w, h)
        close()
    }
    drawPath(street, Color(0xFF4A2A26))
    drawLine(Color(0xFFD9A273), Offset(0f, h * 0.93f), Offset(w, h * 0.81f), strokeWidth = w * 0.006f)
    drawLine(Color(0xFF2E1B19), Offset(0f, h * 0.6f), Offset(w, h * 0.48f), strokeWidth = w * 0.004f)
    // The tram.
    val tw = w * 0.5f
    val th = tw * 0.42f
    val tx = w * 0.36f
    val ty = h * 0.86f - th - (tx + tw / 2) / w * h * 0.12f
    drawLine(Color(0xFF2E1B19), Offset(tx + tw * 0.5f, ty), Offset(tx + tw * 0.62f, h * 0.6f - (tx + tw * 0.62f) / w * h * 0.12f), strokeWidth = w * 0.006f)
    drawRoundRect(Color(0xFFF6C12E), Offset(tx, ty), Size(tw, th), CornerRadius(th * 0.22f))
    drawRect(Color(0xFFEDEBE3), Offset(tx, ty + th * 0.62f), Size(tw, th * 0.14f))
    for (i in 0 until 4) {
        drawRoundRect(
            Color(0xFF3B2F2A),
            Offset(tx + tw * (0.07f + i * 0.23f), ty + th * 0.16f),
            Size(tw * 0.17f, th * 0.36f),
            CornerRadius(th * 0.06f),
        )
    }
    drawCircle(Color(0xFF231614), radius = th * 0.1f, center = Offset(tx + tw * 0.22f, ty + th))
    drawCircle(Color(0xFF231614), radius = th * 0.1f, center = Offset(tx + tw * 0.78f, ty + th))
}

/** A dog looking very pleased with itself next to an open fridge. */
private fun DrawScope.pet() {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFFE9D8C4), Color(0xFFD8C2A8)), endY = h * 0.72f))
    drawRect(Color(0xFFB08A68), Offset(0f, h * 0.72f), Size(w, h * 0.28f))
    for (i in 0..6) {
        drawLine(Color(0xFF9C7757), Offset(w * i / 6f, h * 0.72f), Offset(w * (i - 0.6f) / 6f, h), strokeWidth = w * 0.006f)
    }
    // Fridge with its door swung open.
    val fx = w * 0.46f
    val fy = h * 0.18f
    val fw = w * 0.46f
    val fh = h * 0.56f
    drawRoundRect(Color(0xFFF4F1EC), Offset(fx, fy), Size(fw, fh), CornerRadius(w * 0.04f))
    drawRoundRect(Color(0xFFFFF6D8), Offset(fx + fw * 0.08f, fy + fh * 0.05f), Size(fw * 0.84f, fh * 0.9f), CornerRadius(w * 0.02f))
    for (i in 1..3) {
        drawLine(Color(0xFFD9D2C4), Offset(fx + fw * 0.08f, fy + fh * i / 4f), Offset(fx + fw * 0.92f, fy + fh * i / 4f), strokeWidth = w * 0.008f)
    }
    drawCircle(Color(0xFFE2725B), radius = fw * 0.07f, center = Offset(fx + fw * 0.3f, fy + fh * 0.2f))
    drawRoundRect(Color(0xFF8FB7D8), Offset(fx + fw * 0.55f, fy + fh * 0.36f), Size(fw * 0.14f, fh * 0.13f), CornerRadius(w * 0.01f))
    drawRoundRect(Color(0xFFF2C14E), Offset(fx + fw * 0.22f, fy + fh * 0.58f), Size(fw * 0.3f, fh * 0.1f), CornerRadius(w * 0.01f))
    val door = Path().apply {
        moveTo(fx + fw, fy)
        lineTo(w * 1.02f, fy - h * 0.03f)
        lineTo(w * 1.02f, fy + fh + h * 0.03f)
        lineTo(fx + fw, fy + fh)
        close()
    }
    drawPath(door, Color(0xFFDCD6CC))
    // The dog.
    val cx = w * 0.3f
    val body = Offset(cx, h * 0.72f)
    drawOval(Color(0xFFC98B4F), Offset(body.x - w * 0.2f, body.y - h * 0.1f), Size(w * 0.4f, h * 0.17f))
    drawOval(Color(0xFFC98B4F), Offset(cx - w * 0.07f, h * 0.5f), Size(w * 0.14f, h * 0.2f))
    val head = Offset(cx, h * 0.46f)
    val r = w * 0.15f
    drawOval(Color(0xFF8A5A33), Offset(head.x - r * 1.25f, head.y - r * 0.6f), Size(r * 0.6f, r * 1.5f))
    drawOval(Color(0xFF8A5A33), Offset(head.x + r * 0.65f, head.y - r * 0.6f), Size(r * 0.6f, r * 1.5f))
    drawCircle(Color(0xFFD9A066), radius = r, center = head)
    drawOval(Color(0xFFF1D3AE), Offset(head.x - r * 0.5f, head.y + r * 0.1f), Size(r, r * 0.75f))
    drawCircle(Color(0xFF2B1D14), radius = r * 0.11f, center = Offset(head.x - r * 0.38f, head.y - r * 0.15f))
    drawCircle(Color(0xFF2B1D14), radius = r * 0.11f, center = Offset(head.x + r * 0.38f, head.y - r * 0.15f))
    drawOval(Color(0xFF2B1D14), Offset(head.x - r * 0.17f, head.y + r * 0.2f), Size(r * 0.34f, r * 0.22f))
    drawArc(
        Color(0xFF2B1D14), startAngle = 20f, sweepAngle = 140f, useCenter = false,
        topLeft = Offset(head.x - r * 0.25f, head.y + r * 0.22f), size = Size(r * 0.5f, r * 0.4f),
        style = Stroke(width = r * 0.06f),
    )
    // Tail, mid-wag.
    drawLine(Color(0xFFC98B4F), Offset(body.x - w * 0.18f, body.y), Offset(body.x - w * 0.28f, body.y - h * 0.08f), strokeWidth = w * 0.035f)
}

/** Gas pillars against a starfield. */
private fun DrawScope.nebula() {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF0D1026))
    drawCircle(Brush.radialGradient(listOf(Color(0xAA2FA3A8), Color.Transparent), Offset(w * 0.3f, h * 0.35f), w * 0.6f), w * 0.6f, Offset(w * 0.3f, h * 0.35f))
    drawCircle(Brush.radialGradient(listOf(Color(0x99D0508C), Color.Transparent), Offset(w * 0.75f, h * 0.6f), w * 0.55f), w * 0.55f, Offset(w * 0.75f, h * 0.6f))
    drawCircle(Brush.radialGradient(listOf(Color(0x88F0A050), Color.Transparent), Offset(w * 0.55f, h * 0.2f), w * 0.35f), w * 0.35f, Offset(w * 0.55f, h * 0.2f))
    val random = Random(7)
    repeat(140) {
        val big = random.nextFloat() < 0.08f
        drawCircle(
            Color.White.copy(alpha = 0.4f + random.nextFloat() * 0.6f),
            radius = if (big) w * 0.006f else w * 0.0025f,
            center = Offset(random.nextFloat() * w, random.nextFloat() * h),
        )
    }
    listOf(0.28f to 0.55f, 0.52f to 0.35f, 0.74f to 0.62f).forEach { (px, top) ->
        val pw = w * 0.13f
        val pillar = Path().apply {
            moveTo(w * px - pw, h)
            cubicTo(w * px - pw * 0.6f, h * (top + 0.25f), w * px - pw * 0.9f, h * (top + 0.05f), w * px - pw * 0.3f, h * top)
            cubicTo(w * px, h * (top - 0.04f), w * px + pw * 0.4f, h * top, w * px + pw * 0.35f, h * (top + 0.08f))
            cubicTo(w * px + pw * 0.9f, h * (top + 0.3f), w * px + pw * 0.6f, h * 0.8f, w * px + pw * 1.1f, h)
            close()
        }
        drawPath(pillar, Brush.verticalGradient(listOf(Color(0xFFB86A45), Color(0xFF3B2230)), startY = h * top, endY = h))
    }
}

/** A walnut keyboard with cream keycaps and a few orange accents. */
private fun DrawScope.keyboard() {
    val w = size.width
    val h = size.height
    drawRect(Brush.linearGradient(listOf(Color(0xFF9C6B45), Color(0xFF6B4A33)), Offset.Zero, Offset(w, h)))
    for (i in 0..8) {
        drawLine(Color(0x22000000), Offset(0f, h * i / 8f + h * 0.03f), Offset(w, h * i / 8f), strokeWidth = h * 0.01f)
    }
    val kx = w * 0.08f
    val ky = h * 0.2f
    val kw = w * 0.84f
    val kh = h * 0.6f
    drawRoundRect(Color(0x55000000), Offset(kx + w * 0.01f, ky + h * 0.03f), Size(kw, kh), CornerRadius(h * 0.06f))
    drawRoundRect(Color(0xFF5A3A24), Offset(kx, ky), Size(kw, kh), CornerRadius(h * 0.06f))
    val cols = 14
    val rows = 5
    val pad = kw * 0.03f
    val gap = kw * 0.008f
    val key = (kw - pad * 2 - gap * (cols - 1)) / cols
    val rowH = (kh - pad * 2 - gap * (rows - 1)) / rows
    for (row in 0 until rows) {
        val y = ky + pad + row * (rowH + gap)
        if (row == rows - 1) {
            var x = kx + pad
            listOf(1.4f, 1.4f, 1.4f, 6.2f, 1.4f, 1.4f, 1.4f).forEachIndexed { i, units ->
                val kwid = key * units + gap * (units - 1)
                drawRoundRect(if (i == 3) Color(0xFFF1E6D0) else Color(0xFFE07B39), Offset(x, y), Size(kwid, rowH), CornerRadius(key * 0.18f))
                x += kwid + gap
            }
            continue
        }
        for (col in 0 until cols) {
            val accent = (row == 0 && col == 0) || (row == 2 && col == cols - 1)
            drawRoundRect(
                if (accent) Color(0xFFE07B39) else Color(0xFFF1E6D0),
                Offset(kx + pad + col * (key + gap), y),
                Size(key, rowH),
                CornerRadius(key * 0.18f),
            )
            drawRoundRect(
                Color(0x14000000),
                Offset(kx + pad + col * (key + gap), y + rowH * 0.78f),
                Size(key, rowH * 0.22f),
                CornerRadius(key * 0.18f),
            )
        }
    }
}
