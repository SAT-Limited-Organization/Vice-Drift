package com.example.data

import java.util.TimeZone

data class DailyRewardTier(
    val dayNumber: Int,
    val title: String,
    val subtitle: String,
    val baseCredits: Long,
    val isJackpot: Boolean = false
)

data class DailyStreakStatus(
    val currentStreak: Long,
    val longestStreak: Long,
    val nextClaimStreak: Long,
    val canClaimToday: Boolean,
    val streakWasReset: Boolean,
    val activeCycleDay: Int,
    val baseCredits: Long,
    val streakBonusCredits: Long,
    val totalClaimCredits: Long,
    val raceCreditBonusPercent: Int,
    val msUntilNextReward: Long
)

data class DailyClaimReceipt(
    val newStreak: Long,
    val baseCredits: Long,
    val streakBonusCredits: Long,
    val totalCreditsAwarded: Long,
    val newBalance: Long
)

data class RaceCreditBreakdown(
    val basePurse: Long,
    val victoryBonus: Long,
    val driftBonus: Long,
    val streakBonusPercent: Int,
    val streakBonusCredits: Long,
    val totalEarned: Long
)

object DailyRewardCatalog {
    private const val ONE_DAY_MS = 86_400_000L

    val tiers: List<DailyRewardTier> = listOf(
        DailyRewardTier(1, "Warm Up", "Starter garage crate", 250L),
        DailyRewardTier(2, "Apex Tuner", "Cornering grip stash", 400L),
        DailyRewardTier(3, "Neon Drift", "Mid-week drift purse", 600L),
        DailyRewardTier(4, "Turbo Night", "High-octane fuel bonus", 850L),
        DailyRewardTier(5, "Harbor King", "Coastal street payout", 1100L),
        DailyRewardTier(6, "Nitro Surge", "Pro circuit prize", 1500L),
        DailyRewardTier(7, "Vice Jackpot", "7-Day Mega Crate!", 2500L, isJackpot = true)
    )

    fun currentLocalEpochDay(nowMs: Long = System.currentTimeMillis()): Long {
        val tzOffset = TimeZone.getDefault().getOffset(nowMs)
        return (nowMs + tzOffset) / ONE_DAY_MS
    }

    fun msUntilNextLocalMidnight(nowMs: Long = System.currentTimeMillis()): Long {
        val tzOffset = TimeZone.getDefault().getOffset(nowMs)
        val localMs = nowMs + tzOffset
        val remainder = localMs % ONE_DAY_MS
        return (ONE_DAY_MS - remainder).coerceAtLeast(1_000L)
    }

    fun evaluate(profile: UserProfile, nowMs: Long = System.currentTimeMillis()): DailyStreakStatus {
        val today = currentLocalEpochDay(nowMs)
        val lastDay = profile.lastRewardClaimEpochDay
        val storedStreak = profile.loginStreak.coerceAtLeast(0L)

        val canClaimToday = lastDay == 0L || today > lastDay
        val consecutive = lastDay > 0L && today == lastDay + 1L
        val streakWasReset = lastDay > 0L && today > lastDay + 1L && storedStreak > 0L

        val effectiveCurrentStreak = when {
            lastDay == 0L -> 0L
            today == lastDay -> storedStreak.coerceAtLeast(1L)
            consecutive -> storedStreak
            else -> 0L
        }

        val nextClaimStreak = when {
            !canClaimToday -> storedStreak.coerceAtLeast(1L)
            consecutive -> storedStreak + 1L
            else -> 1L
        }

        val cycleDay = (((nextClaimStreak - 1L) % tiers.size.toLong()).toInt() + 1).coerceIn(1, 7)
        val tier = tiers[cycleDay - 1]
        val streakBonusCredits = ((nextClaimStreak - 1L) * 50L).coerceAtMost(1000L)
        val totalClaimCredits = tier.baseCredits + streakBonusCredits
        val bonusPercent = (effectiveCurrentStreak.toInt() * 5).coerceIn(0, 50)

        return DailyStreakStatus(
            currentStreak = effectiveCurrentStreak,
            longestStreak = maxOf(profile.longestStreak, effectiveCurrentStreak),
            nextClaimStreak = nextClaimStreak,
            canClaimToday = canClaimToday,
            streakWasReset = streakWasReset,
            activeCycleDay = cycleDay,
            baseCredits = tier.baseCredits,
            streakBonusCredits = streakBonusCredits,
            totalClaimCredits = totalClaimCredits,
            raceCreditBonusPercent = bonusPercent,
            msUntilNextReward = if (canClaimToday) 0L else msUntilNextLocalMidnight(nowMs)
        )
    }

    fun upcomingReminderPreview(status: DailyStreakStatus): Pair<Long, Long> {
        if (status.canClaimToday) {
            return status.nextClaimStreak to status.totalClaimCredits
        }
        val upcomingDay = status.currentStreak + 1L
        val cycleDay = (((upcomingDay - 1L) % tiers.size.toLong()).toInt() + 1).coerceIn(1, 7)
        val base = tiers[cycleDay - 1].baseCredits
        val streakBonus = ((upcomingDay - 1L) * 50L).coerceAtMost(1000L)
        return upcomingDay to (base + streakBonus)
    }

    fun calculateRacePayout(
        won: Boolean,
        multiplayer: Boolean,
        driftScore: Long,
        loginStreak: Long
    ): RaceCreditBreakdown {
        val basePurse = if (multiplayer) 175L else 100L
        val victoryBonus = if (won) 150L else 0L
        val driftBonus = (driftScore / 15L).coerceIn(0L, 300L)
        val streakBonusPercent = (loginStreak.toInt().coerceAtLeast(0) * 5).coerceIn(0, 50)
        val subtotal = basePurse + victoryBonus + driftBonus
        val streakBonusCredits = (subtotal * streakBonusPercent) / 100L
        return RaceCreditBreakdown(
            basePurse = basePurse,
            victoryBonus = victoryBonus,
            driftBonus = driftBonus,
            streakBonusPercent = streakBonusPercent,
            streakBonusCredits = streakBonusCredits,
            totalEarned = subtotal + streakBonusCredits
        )
    }
}
