package com.patrykandpatrick.liftapp.functionality.musclebitmap

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff.Mode.SRC_IN
import android.graphics.PorterDuffColorFilter
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.domain.muscle.MuscleShades
import com.patrykandpatrick.liftapp.functionality.musclebitmap.provider.ResourceBitmapProvider
import javax.inject.Inject

class MuscleBitmapGeneratorImpl
@Inject
constructor(private val resourceBitmapProvider: ResourceBitmapProvider) : MuscleBitmapGenerator {

    private val borderPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val primaryPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val secondaryPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val tertiaryPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun generateBitmap(
        config: MuscleBitmapConfig,
        primaryMuscles: List<Muscle>,
        secondaryMuscles: List<Muscle>,
        tertiaryMuscles: List<Muscle>,
    ): Bitmap {
        applyConfig(config)
        return drawBody(
            config,
            listOf(
                tertiaryMuscles to tertiaryPaint,
                secondaryMuscles to secondaryPaint,
                primaryMuscles to primaryPaint,
            ),
        )
    }

    override fun generateShadedBitmap(config: MuscleBitmapConfig, shades: MuscleShades): Bitmap {
        applyConfig(config)
        val layers =
            shades.levels.entries.groupBy({ it.value }, { it.key }).map { (level, muscles) ->
                muscles to shadePaint(config.primaryColor, level)
            }
        return drawBody(config, layers)
    }

    /**
     * Fainter levels keep a quarter of the colour, so the faintest muscle still reads as worked.
     */
    private fun shadePaint(color: Int, level: Int): Paint {
        val strength = MIN_SHADE + (1 - MIN_SHADE) * level / MuscleShades.LEVELS
        val alpha = (Color.alpha(color) * strength).toInt()
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter =
                PorterDuffColorFilter(color and RGB_MASK or (alpha shl ALPHA_SHIFT), SRC_IN)
        }
    }

    /** Draws [layers] in order, so a later layer covers an earlier one where muscles overlap. */
    private fun drawBody(
        config: MuscleBitmapConfig,
        layers: List<Pair<Collection<Muscle>, Paint>>,
    ): Bitmap {
        val frontBitmap = resourceBitmapProvider.getBodyFrontBitmap()
        val rearBitmap = resourceBitmapProvider.getBodyRearBitmap()

        val frontBitmapWidth = frontBitmap.width * 2
        val rearBitmapStartOffset = (frontBitmapWidth + config.bitmapMargin).toFloat()

        val wholeBitmap =
            Bitmap.createBitmap(
                frontBitmapWidth * 2 + config.bitmapMargin,
                frontBitmap.height,
                frontBitmap.config ?: Bitmap.Config.ARGB_8888,
            )

        wholeBitmap.prepareToDraw()
        val canvas = Canvas(wholeBitmap)

        layers.forEach { (muscles, paint) ->
            muscles.forEach { muscle ->
                canvas.drawBitmapOnBothSides(muscle, paint, rearBitmapStartOffset)
            }
        }

        canvas.drawBitmapOnBothSides(bitmap = frontBitmap, paint = borderPaint, left = 0f)

        canvas.drawBitmapOnBothSides(
            bitmap = rearBitmap,
            paint = borderPaint,
            left = rearBitmapStartOffset,
        )

        return wholeBitmap
    }

    private fun applyConfig(config: MuscleBitmapConfig) {
        borderPaint.colorFilter = PorterDuffColorFilter(config.borderColor, SRC_IN)
        primaryPaint.colorFilter = PorterDuffColorFilter(config.primaryColor, SRC_IN)
        secondaryPaint.colorFilter = PorterDuffColorFilter(config.secondaryColor, SRC_IN)
        tertiaryPaint.colorFilter = PorterDuffColorFilter(config.tertiaryColor, SRC_IN)
    }

    private fun Canvas.drawBitmapOnBothSides(
        muscle: Muscle,
        paint: Paint,
        rearBitmapStartOffset: Float,
    ) {
        if (muscle.isFrontMuscle) {
            drawBitmapOnBothSides(
                bitmap = resourceBitmapProvider.getMuscleBitmap(muscle = muscle, isFront = true),
                paint = paint,
                left = 0f,
            )
        }
        if (muscle.isRearMuscle) {
            drawBitmapOnBothSides(
                bitmap = resourceBitmapProvider.getMuscleBitmap(muscle = muscle, isFront = false),
                paint = paint,
                left = rearBitmapStartOffset,
            )
        }
    }

    private fun Canvas.drawBitmapOnBothSides(bitmap: Bitmap, paint: Paint, left: Float) {
        drawBitmap(bitmap, left, 0f, paint)

        val checkpoint = save()

        translate((left + bitmap.width) * 2f, 0f)
        scale(-1f, 1f)
        drawBitmap(bitmap, left, 0f, paint)

        restoreToCount(checkpoint)
    }
}

private const val MIN_SHADE = 0.25f

private const val RGB_MASK = 0x00FFFFFF

private const val ALPHA_SHIFT = 24

// Each deltoid head is drawn where it is actually visible: the front head at the front, the rear
// head at the back, and the side head on both, since the lateral fibres wrap round the shoulder.
// The trapezius also shows on both — the upper fibres run up the neck at the front, the rest of the
// sheet covers the upper back.
internal val Muscle.isFrontMuscle: Boolean
    get() =
        when (this) {
            Muscle.Abs,
            Muscle.Abductors,
            Muscle.Adductors,
            Muscle.Biceps,
            Muscle.Chest,
            Muscle.Forearms,
            Muscle.FrontDelts,
            Muscle.Obliques,
            Muscle.Quadriceps,
            Muscle.Serratus,
            Muscle.SideDelts,
            Muscle.Traps -> true

            Muscle.Calves,
            Muscle.Glutes,
            Muscle.Hamstrings,
            Muscle.Lats,
            Muscle.LowerBack,
            Muscle.RearDelts,
            Muscle.Triceps -> false
        }

internal val Muscle.isRearMuscle: Boolean
    get() =
        when (this) {
            Muscle.Adductors,
            Muscle.Calves,
            Muscle.Forearms,
            Muscle.Glutes,
            Muscle.Hamstrings,
            Muscle.Lats,
            Muscle.LowerBack,
            Muscle.RearDelts,
            Muscle.SideDelts,
            Muscle.Traps,
            Muscle.Triceps -> true

            Muscle.Abductors,
            Muscle.Abs,
            Muscle.Biceps,
            Muscle.Chest,
            Muscle.FrontDelts,
            Muscle.Obliques,
            Muscle.Quadriceps,
            Muscle.Serratus -> false
        }
