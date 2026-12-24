package com.example.sloka.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.sloka.ui.theme.CardWhite
import com.example.sloka.ui.theme.Ink
import com.example.sloka.ui.theme.LiveGreen
import com.example.sloka.ui.theme.Saffron

@Composable
fun HomeScreen() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Scheduled talks. Join when the session is live.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
        }
        item { SectionTitle("Live now") }
        item {
            SessionPlaceholderCard(
                title = "No live session yet",
                subtitle = "Live talks will appear here.",
                status = "Live",
                statusColor = LiveGreen,
            )
        }
        item { SectionTitle("Upcoming") }
        item {
            SessionPlaceholderCard(
                title = "Evening talk placeholder",
                subtitle = "Session name, speaker, and local time will show here.",
                status = "Notify me",
                statusColor = Saffron,
            )
        }
        item { SectionTitle("Past") }
        item {
            SessionPlaceholderCard(
                title = "No past sessions",
                subtitle = "Ended sessions will move here.",
                status = "Ended",
                statusColor = Ink,
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}

@Composable
private fun SessionPlaceholderCard(
    title: String,
    subtitle: String,
    status: String,
    statusColor: Color,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = status, color = statusColor, style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
