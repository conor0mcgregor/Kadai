package com.example.kadai.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.Notification
import com.example.kadai.ui.theme.KadaiTheme

@Composable
fun NotificationsScreen(
    notifications: List<Notification> = MockData.notifications.filter { it.userId == MockData.currentUserId },
    onNotificationClick: (Notification) -> Unit = {}
) {
    LazyColumn(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("Benachrichtigungen", style = MaterialTheme.typography.headlineSmall) }
        items(notifications, key = { it.notificationId }) { notification ->
            Card(onClick = { onNotificationClick(notification) }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(notification.title, style = MaterialTheme.typography.titleMedium)
                    Text(notification.body)
                    if (notification.readAt == null) Text("Neu")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NotificationsScreenPreview() {
    KadaiTheme { NotificationsScreen() }
}
