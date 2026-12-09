package de.vera.app.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.vera.core.model.CharacterId

/** Die drei Bereiche der unteren Leiste (Entscheidung N2). */
enum class Tab(val label: String, val icon: String) {
    CHATS("Chats", "💬"),
    CHARACTERS("Charaktere", "👥"),
    ME("Ich", "🙂"),
}

/** Alle Ziele der App. Jedes lässt sich als Text speichern (Drehen, Prozessneustart). */
sealed interface Dest {
    data object ChatList : Dest
    data object CharacterList : Dest
    data object Settings : Dest
    data class Chat(val id: CharacterId) : Dest
    data class Detail(val id: CharacterId) : Dest
    /** Charakter-Zentrale; id = null legt eine neue Figur an. */
    data class Edit(val id: CharacterId?) : Dest
    data object Memory : Dest
    data object Intimacy : Dest
    data object Voice : Dest
    data object Notify : Dest
    data object Models : Dest
    data object Measure : Dest
    data object Privacy : Dest

    /** Wurzel eines Bereichs: dort ist die untere Leiste sichtbar. */
    val isRoot: Boolean get() = this == ChatList || this == CharacterList || this == Settings

    companion object {
        /** Feste Namen statt Klassennamen (R8 benennt Klassen im Release um). */
        private val SIMPLE: Map<String, Dest> = mapOf(
            "chats" to ChatList, "characters" to CharacterList, "settings" to Settings, "memory" to Memory,
            "intimacy" to Intimacy, "voice" to Voice, "notify" to Notify, "models" to Models, "measure" to Measure, "privacy" to Privacy,
        )

        fun root(tab: Tab): Dest = when (tab) {
            Tab.CHATS -> ChatList
            Tab.CHARACTERS -> CharacterList
            Tab.ME -> Settings
        }

        fun encode(d: Dest): String = when (d) {
            is Chat -> "chat:${d.id.value}"
            is Detail -> "detail:${d.id.value}"
            is Edit -> "edit:${d.id?.value.orEmpty()}"
            else -> SIMPLE.entries.first { it.value == d }.key
        }

        fun decode(s: String): Dest? {
            val (kind, arg) = s.substringBefore(':') to s.substringAfter(':', "")
            return when (kind) {
                "chat" -> arg.takeIf { it.isNotEmpty() }?.let { Chat(CharacterId(it)) }
                "detail" -> arg.takeIf { it.isNotEmpty() }?.let { Detail(CharacterId(it)) }
                "edit" -> Edit(arg.takeIf { it.isNotEmpty() }?.let(::CharacterId))
                else -> SIMPLE[kind]
            }
        }
    }
}

/**
 * Backstack je Bereich ohne Bibliothek (docs/NAVIGATION_2_PHASE_A_B.md §2.3). Jeder Bereich behält seinen Stapel
 * beim Wechsel; die Unterhaltung selbst lebt im ChatViewModel weiter.
 */
class Navigator(initialTab: Tab, initialStacks: Map<Tab, List<Dest>>) {
    var tab by mutableStateOf(initialTab)
        private set
    private var stacks by mutableStateOf(Tab.entries.associateWith { t -> initialStacks[t]?.takeIf { it.isNotEmpty() } ?: listOf(Dest.root(t)) })

    val current: Dest get() = stacks.getValue(tab).last()
    fun stack(t: Tab = tab): List<Dest> = stacks.getValue(t)

    /** Zurück möglich, ohne die App zu verlassen? */
    val canGoBack: Boolean get() = stack().size > 1 || tab != Tab.CHATS

    fun push(d: Dest) {
        val s = stack()
        if (s.last() == d) return
        stacks = stacks + (tab to s + d)
    }

    /** Ersetzt das oberste Ziel (z. B. Zentrale nach dem Anlegen einer Figur). */
    fun replaceTop(d: Dest) {
        val s = stack()
        stacks = stacks + (tab to if (s.size > 1) s.dropLast(1) + d else s + d)
    }

    fun back(): Boolean {
        val s = stack()
        return when {
            s.size > 1 -> { stacks = stacks + (tab to s.dropLast(1)); true }
            tab != Tab.CHATS -> { tab = Tab.CHATS; true }
            else -> false
        }
    }

    /** Erneutes Tippen auf den aktiven Bereich führt zu seiner Wurzel. */
    fun select(t: Tab) {
        if (t == tab) stacks = stacks + (t to listOf(Dest.root(t))) else tab = t
    }

    /** „Weiterchatten“ im Profil: liegt derselbe Chat direkt darunter, einfach zurück statt neu stapeln. */
    fun openChat(id: CharacterId) {
        val s = stack()
        if (s.size >= 2 && s[s.size - 2] == Dest.Chat(id) && s.last() is Dest.Detail) back() else push(Dest.Chat(id))
    }

    companion object {
        val saver: Saver<Navigator, String> = Saver(
            save = { n -> (listOf(n.tab.name) + Tab.entries.map { t -> n.stack(t).joinToString("|") { Dest.encode(it) } }).joinToString("\n") },
            restore = { text ->
                val lines = text.split("\n")
                val tab = Tab.entries.firstOrNull { it.name == lines.firstOrNull() } ?: Tab.CHATS
                val stacks = Tab.entries.mapIndexed { i, t -> t to lines.getOrNull(i + 1).orEmpty().split("|").mapNotNull(Dest::decode) }.toMap()
                Navigator(tab, stacks)
            },
        )
    }
}

/** Start im zuletzt benutzten Chat (Entscheidung N1); Zurück führt zur Chatliste. */
@Composable
fun rememberNavigator(startChat: CharacterId?): Navigator = rememberSaveable(saver = Navigator.saver) {
    Navigator(Tab.CHATS, mapOf(Tab.CHATS to listOfNotNull(Dest.ChatList, startChat?.let { Dest.Chat(it) })))
}
