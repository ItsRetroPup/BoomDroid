package io.github.itsretropup.boomdroid.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import io.github.itsretropup.boomdroid.library.KnownGame

/**
 * WHY THIS FILE EXISTS (milestone S2)
 *
 * The bottom screen's Map tab: the level drawn like the game's own automap, live, while you
 * play on the top screen. You're the arrow in the middle. North stays up and the arrow turns
 * as you do (Alex's choice S3), so the map never spins under your eyes.
 *
 * The engine sends the walls you've seen (about every 2 seconds) and where you are (10 times a
 * second); see nativeMapLines and nativePlayerPosition in EngineActivity. Each wall is 5
 * numbers: x1, y1, x2, y2, kind. The kinds, the same list as boomdroid_stats.c:
 *   1 wall   2 floor step   3 ceiling step   4 not seen yet (computer map)   5 teleporter
 *
 * Colours: each game's classic automap colours (Alex's choice S2), see [MapColors].
 *
 * A plain Android View that draws itself with a Canvas: lines and one arrow, nothing more.
 */
@SuppressLint("ViewConstructor")
class MapView(context: Context, game: KnownGame?) : View(context) {

    /** The colours for one game's automap. */
    class MapColors(val background: Int, val wall: Int, val floor: Int, val ceiling: Int, val unseen: Int, val teleport: Int, val player: Int)

    private val colors = colorsFor(game)
    private var lines = FloatArray(0)
    private var x = 0f
    private var y = 0f
    private var angle = 90f
    private var hasPlayer = false

    /** How many screen pixels one map unit takes. Doom's corridors are 64-128 units wide. */
    private val scale = resources.displayMetrics.heightPixels / 2400f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2.5f * resources.displayMetrics.density; strokeCap = Paint.Cap.ROUND }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.player; style = Paint.Style.FILL }
    private val arrow = Path()
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(150, 255, 255, 255)
        textAlign = Paint.Align.CENTER
        textSize = 18f * resources.displayMetrics.density
    }

    /** New walls from the engine (null: no level, so the map is cleared). */
    fun setLines(walls: FloatArray?) {
        lines = walls ?: FloatArray(0)
        invalidate()
    }

    /** Where you are now. Only redraws if you moved or turned. */
    fun setPlayer(px: Float, py: Float, facing: Float) {
        if (hasPlayer && px == x && py == y && facing == angle) return
        x = px; y = py; angle = facing; hasPlayer = true
        invalidate()
    }

    fun clearPlayer() {
        hasPlayer = false
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(colors.background)
        if (!hasPlayer) {
            // No level yet (title screen, intermission): say why the box is empty.
            canvas.drawText("The map appears once a level starts", width / 2f, height / 2f, hintPaint)
            return
        }
        val cx = width / 2f
        val cy = height / 2f
        // Map to screen: you in the middle; map y grows north but screen y grows down, hence the minus.
        var i = 0
        while (i + 4 < lines.size) {
            paint.color = when (lines[i + 4].toInt()) {
                2 -> colors.floor
                3 -> colors.ceiling
                4 -> colors.unseen
                5 -> colors.teleport
                else -> colors.wall
            }
            canvas.drawLine(
                cx + (lines[i] - x) * scale, cy - (lines[i + 1] - y) * scale,
                cx + (lines[i + 2] - x) * scale, cy - (lines[i + 3] - y) * scale,
                paint,
            )
            i += 5
        }
        // The arrow: drawn pointing right (east, angle 0), then turned. Canvas turns clockwise,
        // the game's angles go anticlockwise, so it's turned by minus the angle.
        val size = 16f * resources.displayMetrics.density
        arrow.reset()
        arrow.moveTo(size, 0f)
        arrow.lineTo(-size * 0.7f, size * 0.6f)
        arrow.lineTo(-size * 0.35f, 0f)
        arrow.lineTo(-size * 0.7f, -size * 0.6f)
        arrow.close()
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-angle)
        canvas.drawPath(arrow, arrowPaint)
        canvas.restore()
    }

    companion object {
        /**
         * Doom, Doom II, Final Doom, Freedoom, Chex and Hacx: the classic red, brown and yellow
         * lines on black. Heretic and Hexen draw their map on parchment in browns.
         */
        fun colorsFor(game: KnownGame?): MapColors = when (game) {
            KnownGame.HERETIC, KnownGame.HEXEN -> MapColors(
                background = Color.rgb(210, 186, 140), wall = Color.rgb(75, 50, 16), floor = Color.rgb(140, 100, 55),
                ceiling = Color.rgb(165, 130, 80), unseen = Color.rgb(160, 150, 130), teleport = Color.rgb(120, 40, 20),
                player = Color.rgb(30, 20, 10),
            )
            else -> MapColors(
                background = Color.BLACK, wall = Color.rgb(252, 0, 0), floor = Color.rgb(188, 120, 72),
                ceiling = Color.rgb(252, 252, 0), unseen = Color.rgb(108, 108, 108), teleport = Color.rgb(143, 0, 0),
                player = Color.WHITE,
            )
        }
    }
}
