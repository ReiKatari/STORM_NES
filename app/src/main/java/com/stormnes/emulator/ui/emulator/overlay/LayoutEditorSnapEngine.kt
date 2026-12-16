package com.stormnes.emulator.ui.emulator.overlay

import kotlin.math.abs
import kotlin.math.roundToInt

enum class GridSnapMode(val stepFraction: Float, val percentLabel: Int) {
    OFF(0f, 0),
    PCT_2(0.02f, 2),
    PCT_4(0.04f, 4),
    PCT_5(0.05f, 5),
    PCT_8(0.08f, 8);

    fun cycleNext(): GridSnapMode = when (this) {
        OFF -> PCT_4
        PCT_4 -> PCT_5
        PCT_5 -> PCT_8
        PCT_8 -> PCT_2
        PCT_2 -> OFF
    }
}

enum class GuideAxis {
    VERTICAL,
    HORIZONTAL,
}

enum class GuideKind {
    SIBLING_CENTER,
    SIBLING_EDGE,
    MIRROR,
    SCREEN_CENTER,
    WING_CENTER,
    GAME_RECT_EDGE,
}

data class SmartAlignmentGuide(
    val axis: GuideAxis,
    val positionFraction: Float,
    val kind: GuideKind,
    val badgeText: String,
    val targetLabel: String = "",
)

data class SnapRectFraction(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

data class EditorSiblingBox(
    val id: String,
    val label: String,
    val xFraction: Float,
    val yFraction: Float,
    val halfWFraction: Float,
    val halfHFraction: Float,
)

data class SnapResult(
    val xFraction: Float,
    val yFraction: Float,
    val guides: List<SmartAlignmentGuide>,
)

object LayoutEditorSnapEngine {

    private data class Candidate(
        val snappedCenter: Float,
        val guidePos: Float,
        val dist: Float,
        val kind: GuideKind,
        val badge: String,
        val targetLabel: String = "",
    )

    fun snapToGrid(value: Float, gridMode: GridSnapMode, min: Float, max: Float): Float {
        if (gridMode == GridSnapMode.OFF || gridMode.stepFraction <= 0f) {
            return value.coerceIn(min, max)
        }
        val step = gridMode.stepFraction
        val snapped = (value / step).roundToInt() * step
        return snapped.coerceIn(min, max)
    }

    fun snapControlDrag(
        dragId: String,
        rawX: Float,
        rawY: Float,
        dragHalfWFraction: Float,
        dragHalfHFraction: Float,
        canvasW: Float,
        canvasH: Float,
        densityPx: Float,
        gridMode: GridSnapMode,
        siblings: List<EditorSiblingBox>,
        isLandscape: Boolean,
        gameRectFrac: SnapRectFraction?,
        leftWingCenterX: Float? = null,
        rightWingCenterX: Float? = null,
        snapThresholdDp: Float = 8f,
        minX: Float = 0.03f,
        maxX: Float = 0.97f,
        minY: Float = 0.05f,
        maxY: Float = 0.95f,
    ): SnapResult {
        val safeW = canvasW.coerceAtLeast(1f)
        val safeH = canvasH.coerceAtLeast(1f)
        val safeDensity = densityPx.coerceIn(1.0f, 5.0f)
        val threshX = (snapThresholdDp * safeDensity) / safeW
        val threshY = (snapThresholdDp * safeDensity) / safeH

        val xCandidates = ArrayList<Candidate>(siblings.size * 6 + 8)
        val yCandidates = ArrayList<Candidate>(siblings.size * 5 + 6)

        fun addX(targetCenter: Float, guideLine: Float, kind: GuideKind, badge: String, targetLabel: String = "") {
            if (targetCenter !in minX..maxX) return
            val d = abs(rawX - targetCenter)
            if (d <= threshX) {
                xCandidates.add(Candidate(targetCenter, guideLine, d, kind, badge, targetLabel))
            }
        }

        fun addY(targetCenter: Float, guideLine: Float, kind: GuideKind, badge: String, targetLabel: String = "") {
            if (targetCenter !in minY..maxY) return
            val d = abs(rawY - targetCenter)
            if (d <= threshY) {
                yCandidates.add(Candidate(targetCenter, guideLine, d, kind, badge, targetLabel))
            }
        }

        // Screen 50% centerlines
        addX(0.5f, 0.5f, GuideKind.SCREEN_CENTER, "50%")
        addY(0.5f, 0.5f, GuideKind.SCREEN_CENTER, "50%")

        // Landscape wing centerlines
        if (isLandscape) {
            leftWingCenterX?.let { lx ->
                if (lx in 0.02f..0.48f) addX(lx, lx, GuideKind.WING_CENTER, "L-CTR")
            }
            rightWingCenterX?.let { rx ->
                if (rx in 0.52f..0.98f) addX(rx, rx, GuideKind.WING_CENTER, "R-CTR")
            }
        }

        // Zero-overlap magnet against gameRect outer edges
        if (gameRectFrac != null) {
            val lEdge = gameRectFrac.left - dragHalfWFraction
            val rEdge = gameRectFrac.right + dragHalfWFraction
            val tEdge = gameRectFrac.top - dragHalfHFraction
            val bEdge = gameRectFrac.bottom + dragHalfHFraction
            addX(lEdge, gameRectFrac.left, GuideKind.GAME_RECT_EDGE, "0px")
            addX(rEdge, gameRectFrac.right, GuideKind.GAME_RECT_EDGE, "0px")
            addY(tEdge, gameRectFrac.top, GuideKind.GAME_RECT_EDGE, "0px")
            addY(bEdge, gameRectFrac.bottom, GuideKind.GAME_RECT_EDGE, "0px")
        }

        // Sibling center, edges, flush gap, and horizontal L<->R mirror
        for (sib in siblings) {
            if (sib.id == dragId) continue
            addX(sib.xFraction, sib.xFraction, GuideKind.SIBLING_CENTER, "CTR", sib.label)
            addY(sib.yFraction, sib.yFraction, GuideKind.SIBLING_CENTER, "CTR", sib.label)

            val mirrorX = 1f - sib.xFraction
            addX(mirrorX, mirrorX, GuideKind.MIRROR, "L-R", sib.label)

            val sibLeft = sib.xFraction - sib.halfWFraction
            val sibRight = sib.xFraction + sib.halfWFraction
            addX(sibLeft + dragHalfWFraction, sibLeft, GuideKind.SIBLING_EDGE, "EDGE", sib.label)
            addX(sibRight - dragHalfWFraction, sibRight, GuideKind.SIBLING_EDGE, "EDGE", sib.label)
            addX(sibLeft - dragHalfWFraction, sibLeft, GuideKind.SIBLING_EDGE, "0px", sib.label)
            addX(sibRight + dragHalfWFraction, sibRight, GuideKind.SIBLING_EDGE, "0px", sib.label)

            val sibTop = sib.yFraction - sib.halfHFraction
            val sibBot = sib.yFraction + sib.halfHFraction
            addY(sibTop + dragHalfHFraction, sibTop, GuideKind.SIBLING_EDGE, "EDGE", sib.label)
            addY(sibBot - dragHalfHFraction, sibBot, GuideKind.SIBLING_EDGE, "EDGE", sib.label)
            addY(sibTop - dragHalfHFraction, sibTop, GuideKind.SIBLING_EDGE, "0px", sib.label)
            addY(sibBot + dragHalfHFraction, sibBot, GuideKind.SIBLING_EDGE, "0px", sib.label)
        }

        val bestX = xCandidates.minByOrNull { it.dist }
        val bestY = yCandidates.minByOrNull { it.dist }

        val finalX = bestX?.snappedCenter ?: snapToGrid(rawX, gridMode, minX, maxX)
        val finalY = bestY?.snappedCenter ?: snapToGrid(rawY, gridMode, minY, maxY)

        val guides = buildList {
            if (bestX != null) {
                add(
                    SmartAlignmentGuide(
                        axis = GuideAxis.VERTICAL,
                        positionFraction = bestX.guidePos,
                        kind = bestX.kind,
                        badgeText = bestX.badge,
                        targetLabel = bestX.targetLabel,
                    ),
                )
            }
            if (bestY != null) {
                add(
                    SmartAlignmentGuide(
                        axis = GuideAxis.HORIZONTAL,
                        positionFraction = bestY.guidePos,
                        kind = bestY.kind,
                        badgeText = bestY.badge,
                        targetLabel = bestY.targetLabel,
                    ),
                )
            }
        }

        return SnapResult(
            xFraction = finalX.coerceIn(minX, maxX),
            yFraction = finalY.coerceIn(minY, maxY),
            guides = guides,
        )
    }
}
