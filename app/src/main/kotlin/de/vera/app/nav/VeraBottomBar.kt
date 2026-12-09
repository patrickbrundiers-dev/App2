package de.vera.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight

/** Untere Leiste: Chats · Charaktere · Ich. Ungelesen-Punkt am Chats-Symbol. */
@Composable
fun VeraBottomBar(current: Tab, unreadChats: Boolean, onSelect: (Tab) -> Unit) {
    NavigationBar {
        Tab.entries.forEach { t ->
            val selected = t == current
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(t) },
                icon = {
                    if (t == Tab.CHATS && unreadChats) {
                        BadgedBox(badge = { Badge() }, modifier = Modifier.semantics { contentDescription = "Neue Nachrichten" }) { Text(t.icon) }
                    } else Box { Text(t.icon) }
                },
                label = { Text(t.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
            )
        }
    }
}
