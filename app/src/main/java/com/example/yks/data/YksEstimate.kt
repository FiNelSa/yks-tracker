package com.example.yks.data

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

/** Approximate coefficients: ÖSYM recalculates the real ones every year. Order matches the screen. */
private val SAY_WEIGHTS = doubleArrayOf(1.32, 1.36, 1.32, 1.36, 3.0, 2.85, 3.07, 3.07)

fun sayScore(nets: List<Double>, diploma: Double?): Double =
    100 + nets.indices.sumOf { nets[it] * SAY_WEIGHTS[it] } + (diploma?.coerceIn(50.0, 100.0) ?: 0.0) * 0.6

/** 2026 placement results (score to SAY rank), from programme cut-offs reported in the press. */
private val RANKS = listOf(239.65 to 699455, 274.27 to 425215, 298.96 to 312617, 468.61 to 30452,
    486.37 to 18272, 505.24 to 8855, 511.82 to 6494, 518.33 to 4532, 526.70 to 2562, 534.82 to 1169)

/** Null outside the known range, so no rank is made up. */
fun sayRank(score: Double): Int? {
    val (a, b) = RANKS.zipWithNext().firstOrNull { score >= it.first.first && score <= it.second.first } ?: return null
    val t = (score - a.first) / (b.first - a.first)
    return exp(ln(a.second.toDouble()) + t * (ln(b.second.toDouble()) - ln(a.second.toDouble()))).roundToInt()
}
