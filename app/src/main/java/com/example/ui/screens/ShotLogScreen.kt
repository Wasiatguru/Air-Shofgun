package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.ShotSessionEntity
import com.example.ui.theme.NvgGreen
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ShotLogScreen(
  sessions: List<ShotSessionEntity>,
  onDeleteSession: (Long) -> Unit,
  onClearAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text("SHOT TIMER & SWAY LOGS", style = MaterialTheme.typography.headlineMedium, color = TacticalCyan)
            Text(
              "Recorded reaction times, split intervals, stability & cant control.",
              style = MaterialTheme.typography.bodyMedium,
              color = TacticalTextSecondary,
            )
          }
          if (sessions.isNotEmpty()) {
            OutlinedButton(onClick = onClearAll, modifier = Modifier.minimumInteractiveComponentSize()) {
              Text("Clear")
            }
          }
        }
      }

      if (sessions.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = TacticalSurface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, TacticalBorder, RoundedCornerShape(14.dp)),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Default.Timer, contentDescription = null, tint = TacticalCyan)
              Text("No Shot Timer Drills Recorded Yet", style = MaterialTheme.typography.titleMedium, color = TacticalTextPrimary)
              Text(
                "Enter Live Scope or 2D Sim, open TIMER, and press START to record acoustic or dry-fire split times.",
                style = MaterialTheme.typography.bodyMedium,
                color = TacticalTextSecondary,
              )
            }
          }
        }
      } else {
        items(sessions, key = { it.id }) { session ->
          val splits = session.splitList()
          Card(
            colors = CardDefaults.cardColors(containerColor = TacticalSurface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, TacticalBorder, RoundedCornerShape(14.dp)),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(session.loadoutName, style = MaterialTheme.typography.titleMedium, color = TacticalTextPrimary)
                  Text(
                    "${session.mode} • ${session.targetDistanceM.toInt()}m • ${fmt.format(Date(session.createdAt))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalTextSecondary,
                  )
                }
                IconButton(
                  onClick = { onDeleteSession(session.id) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Default.Delete, contentDescription = "Delete log", tint = TacticalCrimson)
                }
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                  String.format("1st Shot: %.2fs", session.firstShotMs / 1000f),
                  style = MaterialTheme.typography.labelLarge,
                  color = TacticalAmber,
                )
                Text(
                  "Shots: ${session.shotCount}",
                  style = MaterialTheme.typography.labelLarge,
                  color = TacticalTextPrimary,
                )
                Text(
                  String.format("Stab: %d%%", session.avgStabilityPercent.toInt()),
                  style = MaterialTheme.typography.labelLarge,
                  color = NvgGreen,
                )
                Text(
                  String.format("Cant: %.1f°", session.peakCantDeg),
                  style = MaterialTheme.typography.labelLarge,
                  color = if (session.peakCantDeg > 2f) TacticalCrimson else TacticalCyan,
                )
              }

              if (splits.isNotEmpty()) {
                Text(
                  "Splits: " + splits.joinToString(" | ") { String.format("+%.2fs", it / 1000f) },
                  style = MaterialTheme.typography.labelSmall,
                  color = TacticalTextSecondary,
                )
              }
            }
          }
        }
      }
    }
  }
}
