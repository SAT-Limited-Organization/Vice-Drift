package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DailyClaimReceipt
import com.example.data.DailyRewardCatalog
import com.example.data.DailyRewardTier
import com.example.data.UserProfile
import com.example.notifications.DailyRewardNotifier
import com.example.ui.theme.AsphaltElevated
import com.example.ui.theme.AsphaltNight
import com.example.ui.theme.AsphaltSurface
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.EmeraldNitro
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SodiumAmber
import kotlinx.coroutines.delay

@Composable
fun DailyRewardsDialog(
    profile: UserProfile,
    isBusy: Boolean,
    lastClaimReceipt: DailyClaimReceipt?,
    onClaimReward: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val status = remember(profile, nowMs) { DailyRewardCatalog.evaluate(profile, nowMs) }
    var hasNotificationPermission by remember {
        mutableStateOf(DailyRewardNotifier.hasNotificationPermission(context))
    }
    var permissionDeniedNotice by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            permissionDeniedNotice = false
            onToggleReminder(true)
            val (remDay, remCredits) = DailyRewardCatalog.upcomingReminderPreview(status)
            DailyRewardNotifier.scheduleDailyReminder(
                context = context,
                delayMs = DailyRewardCatalog.msUntilNextLocalMidnight() + 9 * 3_600_000L,
                nextStreakDay = remDay,
                nextRewardCredits = remCredits
            )
            DailyRewardNotifier.showRewardReminderNotification(
                context = context,
                nextStreakDay = remDay,
                nextRewardCredits = remCredits,
                isPreview = true
            )
        } else {
            permissionDeniedNotice = true
            onToggleReminder(false)
            DailyRewardNotifier.cancelDailyReminder(context)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = AsphaltNight,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(14.dp)
                .border(1.5.dp, SodiumAmber.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = SodiumAmber.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = SodiumAmber)
                            }
                        }
                        Column {
                            Text(
                                text = "DAILY LOGIN REWARDS",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Build streaks for bigger crates & race SC",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(AsphaltSurface)
                            .testTag("close_daily_rewards_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Daily Rewards", tint = Color.White)
                    }
                }

                // Balance + Streak Stats Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StreakMetricCard(
                        icon = Icons.Filled.MonetizationOn,
                        label = "CREDITS",
                        value = "${profile.credits} SC",
                        accent = SodiumAmber,
                        modifier = Modifier.weight(1f)
                    )
                    StreakMetricCard(
                        icon = Icons.Filled.LocalFireDepartment,
                        label = "STREAK",
                        value = "${status.currentStreak} DAYS",
                        accent = ElectricCoral,
                        modifier = Modifier.weight(1f)
                    )
                    StreakMetricCard(
                        icon = Icons.Filled.CardGiftcard,
                        label = "RACE BONUS",
                        value = "+${status.raceCreditBonusPercent}%",
                        accent = EmeraldNitro,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (status.streakWasReset) {
                    Surface(
                        color = ElectricCoral.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ElectricCoral.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = "Missed a day—streak restarted at Day 1. Enable streak alerts below so you never miss a crate!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (lastClaimReceipt != null && !status.canClaimToday) {
                    Surface(
                        color = EmeraldNitro.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, EmeraldNitro, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "DAY ${lastClaimReceipt.newStreak} CRATE CLAIMED!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldNitro
                            )
                            Text(
                                text = "+${lastClaimReceipt.totalCreditsAwarded} SC added (${lastClaimReceipt.baseCredits} base + ${lastClaimReceipt.streakBonusCredits} streak bonus). New balance: ${lastClaimReceipt.newBalance} SC.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }

                // 7-Day Escalating Reward Track
                Card(
                    colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("7-DAY STREAK TRACK", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Best: ${status.longestStreak} days",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }

                        // Days 1..4
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DailyRewardCatalog.tiers.take(4).forEach { tier ->
                                DayTierTile(
                                    tier = tier,
                                    activeCycleDay = status.activeCycleDay,
                                    canClaimToday = status.canClaimToday,
                                    streakBonus = status.streakBonusCredits,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Days 5..7
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DailyRewardCatalog.tiers.drop(4).forEach { tier ->
                                DayTierTile(
                                    tier = tier,
                                    activeCycleDay = status.activeCycleDay,
                                    canClaimToday = status.canClaimToday,
                                    streakBonus = status.streakBonusCredits,
                                    modifier = Modifier.weight(if (tier.isJackpot) 1.4f else 1f)
                                )
                            }
                        }
                    }
                }

                // Today's Payout & Claim Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(AsphaltElevated, SodiumAmber.copy(alpha = 0.18f))
                            )
                        )
                        .border(1.dp, SodiumAmber.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (status.canClaimToday) {
                            Text(
                                text = "DAY ${status.nextClaimStreak} REWARD READY",
                                style = MaterialTheme.typography.labelLarge,
                                color = SodiumAmber
                            )
                            Text(
                                text = "+${status.totalClaimCredits} STREET CREDITS",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Base crate ${status.baseCredits} SC + ${status.streakBonusCredits} SC streak bonus (+50 SC per consecutive day, up to +1,000 SC).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onClaimReward()
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("claim_daily_reward_button")
                            ) {
                                Icon(Icons.Filled.CardGiftcard, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isBusy) "CLAIMING..." else "CLAIM +${status.totalClaimCredits} SC",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Text(
                                text = "TODAY'S CRATE COLLECTED",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldNitro
                            )
                            Text(
                                text = "Next crate in ${formatCountdown(status.msUntilNextReward)}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "While your Day ${status.currentStreak} streak is active, every Solo & PvP race earns +${status.raceCreditBonusPercent}% bonus Street Credits!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Retention Notifications Settings Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (profile.dailyReminderEnabled && hasNotificationPermission) {
                                        Icons.Filled.NotificationsActive
                                    } else {
                                        Icons.Filled.NotificationsOff
                                    },
                                    contentDescription = null,
                                    tint = NeonCyan
                                )
                                Column {
                                    Text(
                                        text = "Daily Streak Notifications",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (hasNotificationPermission) {
                                            "Remind me daily before my streak resets"
                                        } else {
                                            "Tap to allow notification alerts on Android"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Switch(
                                checked = profile.dailyReminderEnabled && hasNotificationPermission,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            hasNotificationPermission = true
                                            permissionDeniedNotice = false
                                            onToggleReminder(true)
                                            val (remDay, remCredits) = DailyRewardCatalog.upcomingReminderPreview(status)
                                            DailyRewardNotifier.scheduleDailyReminder(
                                                context = context,
                                                delayMs = DailyRewardCatalog.msUntilNextLocalMidnight() + 9 * 3_600_000L,
                                                nextStreakDay = remDay,
                                                nextRewardCredits = remCredits
                                            )
                                        }
                                    } else {
                                        onToggleReminder(false)
                                        DailyRewardNotifier.cancelDailyReminder(context)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AsphaltNight,
                                    checkedTrackColor = NeonCyan
                                ),
                                modifier = Modifier.testTag("daily_reminder_switch")
                            )
                        }

                        if (permissionDeniedNotice) {
                            Text(
                                text = "Notifications permission was denied. Enable notifications in Android Settings to receive daily streak alerts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ElectricCoral
                            )
                        }

                        if (profile.dailyReminderEnabled && hasNotificationPermission) {
                            OutlinedButton(
                                onClick = {
                                    val (remDay, remCredits) = DailyRewardCatalog.upcomingReminderPreview(status)
                                    DailyRewardNotifier.showRewardReminderNotification(
                                        context = context,
                                        nextStreakDay = remDay,
                                        nextRewardCredits = remCredits,
                                        isPreview = true
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("test_daily_notification_button")
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("SEND PREVIEW STREAK ALERT", color = NeonCyan)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakMetricCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AsphaltSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(15.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun DayTierTile(
    tier: DailyRewardTier,
    activeCycleDay: Int,
    canClaimToday: Boolean,
    streakBonus: Long,
    modifier: Modifier = Modifier
) {
    val isClaimedInCycle = tier.dayNumber < activeCycleDay || (!canClaimToday && tier.dayNumber == activeCycleDay)
    val isReadyToday = canClaimToday && tier.dayNumber == activeCycleDay
    val borderColor = when {
        isReadyToday -> SodiumAmber
        isClaimedInCycle -> EmeraldNitro.copy(alpha = 0.65f)
        tier.isJackpot -> HotMagenta.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outline
    }
    val bgColor = when {
        isReadyToday -> SodiumAmber.copy(alpha = 0.18f)
        isClaimedInCycle -> EmeraldNitro.copy(alpha = 0.14f)
        tier.isJackpot -> HotMagenta.copy(alpha = 0.14f)
        else -> AsphaltNight
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(if (isReadyToday) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (tier.isJackpot) "DAY 7 ★" else "DAY ${tier.dayNumber}",
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    isReadyToday -> SodiumAmber
                    isClaimedInCycle -> EmeraldNitro
                    tier.isJackpot -> HotMagenta
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = FontWeight.Bold
            )

            if (isClaimedInCycle) {
                Icon(Icons.Filled.Check, contentDescription = "Claimed", tint = EmeraldNitro, modifier = Modifier.size(18.dp))
            } else {
                val displayed = tier.baseCredits + if (isReadyToday) streakBonus else 0L
                Text(
                    text = "+$displayed",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = if (isReadyToday) "READY" else if (isClaimedInCycle) "DONE" else "SC",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun formatCountdown(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}
