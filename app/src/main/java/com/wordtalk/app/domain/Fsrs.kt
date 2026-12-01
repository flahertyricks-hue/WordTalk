package com.wordtalk.app.domain

import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * FSRS-4.5 的简化实现（纯函数，可单测）。
 * 不自创调度算法：参数直接用官方默认 17 个权重，后续可用真实复习记录拟合。
 *
 * 记忆三要素：
 *  - stability S：记忆稳定度（天），可理解为“想起来的半衰期尺度”
 *  - difficulty D：材料难度 1..10
 *  - retrievability R：此刻还能想起的概率
 */
object Fsrs {

    private val W = doubleArrayOf(
        0.4872, 1.4003, 3.7145, 13.8206, 5.1618, 1.2298, 0.8975,
        0.031, 1.6474, 0.1367, 1.0461, 2.1072, 0.0793, 0.3246,
        1.587, 0.2272, 2.8755
    )

    private const val DECAY = -0.5
    private const val FACTOR = 19.0 / 81.0 // = 0.9^(1/DECAY) - 1

    const val AGAIN = 1
    const val HARD = 2
    const val GOOD = 3
    const val EASY = 4

    fun retrievability(elapsedDays: Double, stability: Double): Double {
        if (stability <= 0.0) return 0.0
        val t = elapsedDays.coerceAtLeast(0.0)
        return (1.0 + FACTOR * t / stability).pow(DECAY)
    }

    fun initialStability(grade: Int): Double = W[(grade - 1).coerceIn(0, 3)]

    fun initialDifficulty(grade: Int): Double =
        (W[4] - (grade - 3) * W[5]).coerceIn(1.0, 10.0)

    fun nextDifficulty(difficulty: Double, grade: Int): Double {
        val delta = difficulty - W[6] * (grade - 3)
        // 均值回归，避免难度一路漂到 1 或 10
        val next = W[7] * initialDifficulty(EASY) + (1 - W[7]) * delta
        return next.coerceIn(1.0, 10.0)
    }

    fun nextStability(
        difficulty: Double,
        stability: Double,
        retrievability: Double,
        grade: Int,
    ): Double {
        if (stability <= 0.0) return initialStability(grade)

        val hardPenalty = if (grade == HARD) W[15] else 1.0
        val easyBonus = if (grade == EASY) W[16] else 1.0

        return if (grade == AGAIN) {
            val s = W[11] *
                difficulty.pow(-W[12]) *
                ((stability + 1).pow(W[13]) - 1) *
                exp(W[14] * (1 - retrievability))
            s.coerceIn(0.1, 36500.0)
        } else {
            val s = stability * (
                1 + exp(W[8]) *
                    (11 - difficulty) *
                    stability.pow(-W[9]) *
                    (exp(W[10] * (1 - retrievability)) - 1) *
                    hardPenalty * easyBonus
                )
            s.coerceIn(0.1, 36500.0)
        }
    }

    /** 目标保持率 0.9 时的下次间隔（天）。 */
    fun intervalDays(stability: Double): Int =
        stability.roundToInt().coerceIn(1, 3650)

    /**
     * 一次评分后的新状态。
     * @param elapsedDays 距上次复习的天数；首次学习传 0
     */
    fun update(
        stability: Double,
        difficulty: Double,
        grade: Int,
        elapsedDays: Double,
    ): Pair<Double, Double> { // (newStability, newDifficulty)
        val g = grade.coerceIn(1, 4)
        if (stability <= 0.0) {
            return initialStability(g) to initialDifficulty(g)
        }
        val r = retrievability(elapsedDays, stability)
        val newS = nextStability(difficulty, stability, r, g)
        val newD = nextDifficulty(difficulty, g)
        return newS to newD
    }

    /**
     * 把听写/跟读的表现折算成 1..4 的评分。
     * 这是产品决策点：拼写 100% 且无提示 = 简单；靠提示才对 = 勉强。
     */
    fun gradeFromPerformance(
        accuracy: Float,
        hintUsed: Boolean,
        hadSecondTry: Boolean,
    ): Int = when {
        accuracy >= 0.999f && !hintUsed && !hadSecondTry -> EASY
        accuracy >= 0.85f && !hintUsed -> GOOD
        accuracy >= 0.6f || hintUsed -> HARD
        else -> AGAIN
    }
}
