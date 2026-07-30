package com.metrolist.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R

data class FriendActivity(
    val id: String,
    val name: String,
    val songTitle: String,
    val artistName: String,
    val timestamp: String,
)

@Composable
fun FriendActivitySection(
    modifier: Modifier = Modifier,
    onFriendClick: (String) -> Unit = {},
) {
    val nowLabel = stringResource(R.string.side_menu_friend_activity_live)
    val mockActivities = remember(nowLabel) {
        listOf(
            FriendActivity("1", "Alex", "Blinding Lights", "The Weeknd", nowLabel),
            FriendActivity("2", "Jamie", "Bohemian Rhapsody", "Queen", nowLabel),
            FriendActivity("3", "Sam", "Flowers", "Miley Cyrus", "2m"),
            FriendActivity("4", "Riley", "Shape of You", "Ed Sheeran", "5m"),
            FriendActivity("5", "Taylor", "Lose Yourself", "Eminem", "12m"),
            FriendActivity("6", "Morgan", "Hotel California", "Eagles", "18m"),
        )
    }

    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.side_menu_friend_activity),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 28.dp, bottom = 6.dp, top = 4.dp),
        )

        mockActivities.forEach { activity ->
            FriendActivityRow(
                activity = activity,
                onClick = { onFriendClick(activity.id) },
            )
        }
    }
}

@Composable
private fun FriendActivityRow(
    activity: FriendActivity,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = activity.name.take(1).uppercase(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.titleSmall,
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = activity.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${activity.songTitle} · ${activity.artistName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))

        Text(
            text = activity.timestamp,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
