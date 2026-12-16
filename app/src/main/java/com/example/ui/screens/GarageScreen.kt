package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CarClass
import com.example.data.PaintSwatches
import com.example.data.UserProfile
import com.example.game.CarPreviewCanvas
import com.example.ui.theme.AsphaltElevated
import com.example.ui.theme.AsphaltNight
import com.example.ui.theme.AsphaltSurface
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.EmeraldNitro
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SodiumAmber

@Composable
fun GarageScreen(
    profile: UserProfile,
    isSaving: Boolean,
    onSaveGarage: (String, CarClass, String) -> Unit,
    onUnlockCar: (CarClass) -> Unit
) {
    var driverName by remember(profile.driverName) { mutableStateOf(profile.driverName) }
    var selectedCar by remember(profile.selectedCarId) { mutableStateOf(CarClass.fromId(profile.selectedCarId)) }
    var selectedPaintHex by remember(profile.primaryPaintHex) { mutableStateOf(profile.primaryPaintHex) }

    val paintColor = remember(selectedPaintHex) { parsePaintColor(selectedPaintHex) }
    val unlockedSet = remember(profile.unlockedCarIds, profile.selectedCarId) {
        (profile.unlockedCarIds + CarClass.BANSHEE_GT.id + profile.selectedCarId).toSet()
    }
    val selectedUnlocked = selectedCar.unlockCostCredits == 0L || unlockedSet.contains(selectedCar.id)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(paintColor.copy(alpha = 0.25f), AsphaltNight)
                        )
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            ) {
                CarPreviewCanvas(
                    carClass = selectedCar,
                    paintColor = paintColor,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = AsphaltNight.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .border(1.dp, SodiumAmber.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.MonetizationOn, contentDescription = "Street Credits", tint = SodiumAmber, modifier = Modifier.size(16.dp))
                        Text("${profile.credits} SC", style = MaterialTheme.typography.labelLarge, color = SodiumAmber)
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Text(
                        text = selectedCar.displayName.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = selectedCar.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Performance Telemetry Bars
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBar("TOP SPEED", selectedCar.statSpeed, ElectricCoral)
                    StatBar("ACCELERATION", selectedCar.statAccel, SodiumAmber)
                    StatBar("HANDLING", selectedCar.statHandling, NeonCyan)
                    StatBar("DRIFT CONTROL", selectedCar.statDrift, EmeraldNitro)
                }
            }
        }

        // Car Selector
        item {
            Text("CHOOSE VEHICLE", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(CarClass.entries, key = { it.id }) { car ->
                    val active = car == selectedCar
                    val isUnlocked = car.unlockCostCredits == 0L || unlockedSet.contains(car.id)
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (active) AsphaltElevated else AsphaltSurface
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) NeonCyan else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedCar = car }
                            .testTag("car_option_${car.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = car.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) NeonCyan else MaterialTheme.colorScheme.onSurface
                                )
                                if (!isUnlocked) {
                                    Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = SodiumAmber, modifier = Modifier.size(15.dp))
                                }
                            }
                            Text(
                                text = if (isUnlocked) {
                                    "${(car.maxSpeedPx * 0.24f).toInt()} KM/H • OWNED"
                                } else {
                                    "UNLOCK ${car.unlockCostCredits} SC"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUnlocked) MaterialTheme.colorScheme.onSurfaceVariant else SodiumAmber
                            )
                        }
                    }
                }
            }
        }

        // Paint Swatch Selector
        item {
            Text("CUSTOM PAINT", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(PaintSwatches, key = { it.first }) { (hex, label) ->
                    val swatchColor = parsePaintColor(hex)
                    val active = hex.equals(selectedPaintHex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (active) 3.dp else 1.dp,
                                color = if (active) Color.White else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { selectedPaintHex = hex }
                            .testTag("paint_swatch_$hex"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (active) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = "$label selected",
                                tint = AsphaltNight
                            )
                        }
                    }
                }
            }
        }

        // Driver Callsign & Save
        item {
            OutlinedTextField(
                value = driverName,
                onValueChange = { if (it.length <= 24) driverName = it },
                label = { Text("Driver Callsign (2-24 chars)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("driver_name_input")
            )
            Spacer(Modifier.height(12.dp))
            if (selectedUnlocked) {
                Button(
                    onClick = { onSaveGarage(driverName, selectedCar, selectedPaintHex) },
                    enabled = !isSaving && driverName.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_garage_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = if (isSaving) "SAVING..." else "SAVE GARAGE SETUP",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                val canAfford = profile.credits >= selectedCar.unlockCostCredits
                Button(
                    onClick = { onUnlockCar(selectedCar) },
                    enabled = !isSaving && canAfford,
                    colors = ButtonDefaults.buttonColors(containerColor = SodiumAmber),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("unlock_car_button")
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = AsphaltNight)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = if (canAfford) {
                            "UNLOCK ${selectedCar.displayName.uppercase()} • ${selectedCar.unlockCostCredits} SC"
                        } else {
                            "NEED ${selectedCar.unlockCostCredits - profile.credits} MORE SC"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AsphaltNight
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBar(label: String, value: Float, color: Color) {
    val animated by animateFloatAsState(targetValue = value.coerceIn(0f, 1f), label = label)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${(animated * 100).toInt()}", style = MaterialTheme.typography.labelSmall, color = color)
        }
        LinearProgressIndicator(
            progress = { animated },
            color = color,
            trackColor = AsphaltNight,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}
