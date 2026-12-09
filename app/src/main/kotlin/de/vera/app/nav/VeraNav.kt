package de.vera.app.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.vera.core.model.CharacterId

/** Die vier Bereiche der unteren Leiste (Navigation 3.0 §2.1; ersetzt N2 mit drei Bereichen). */
enum class Tab(val label: String, val icon: String) {
    HOME("Home", "🏠"),
    CHATS("Chats", "💬"),
    CHARACTERS("Charaktere", "👥"),
    ME("Ich", "🙂"),
}

/** Alle Ziele der App. Jedes lässt sich als Text speichern (Drehen, Prozessneustart). */
sealed interface Dest {
    data object Home : Dest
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
    val isRoot: Boolean get() = this == Home || this == ChatList || this == CharacterList || this == Settings

    /*
     * Feste Namen statt Klassennamen (R8 benennt Klassen um). Bewusst KEINE Map im Companion: Die Objekte erben von
     * Dest, und eine Map im Companion, die diese Objekte enthält, kann beim Klassenstart zirkulär initialisiert werden
     * (ein Eintrag wäre dann null und encode() würfe beim Speichern des Zustands, Absturz build-195).
     */
    companion object {
        fun root(tab: Tab): Dest = when (tab) {
            Tab.HOME -> Home
            Tab.CHATS -> ChatList
            Tab.CHARACTERS -> CharacterList
            Tab.ME -> Settings
        }

        fun encode(d: Dest): String = when (d) {
            is Chat -> "chat:${d.id.value}"
            is Detail -> "detail:${d.id.value}"
            is Edit -> "edit:${d.id?.value.orEmpty()}"
            Home -> "home"
            ChatList -> "chats"
            CharacterList -> "characters"
            Settings -> "settings"
            Memory -> "memory"
            Intimacy -> "intimacy"
            Voice -> "voice"
            Notify -> "notify"
            Models -> "models"
            Measure -> "measure"
            Privacy -> "privacy"
        }

        fun decode(s: String): Dest? {
            val (kind, arg) = s.substringBefore(':') to s.substringAfter(':', "")
            return when (kind) {
                "chat" -> arg.takeIf { it.isNotEmpty() }?.let { Chat(CharacterId(it)) }
                "detail" -> arg.takeIf { it.isNotEmpty() }?.let { Detail(CharacterId(it)) }
                "edit" -> Edit(arg.takeIf { it.isNotEmpty() }?.let(::CharacterId))
                "home" -> Home
                "chats" -> ChatList
                "characters" -> CharacterList
                "settings" -> Settings
                "memory" -> Memory
                "intimacy" -> Intimacy
                "voice" -> Voice
                "notify" -> Notify
                "models" -> Models
                "measure" -> Measure
                "privacy" -> Privacy
                else -> null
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
    val canGoBack: Boolean get() = stack().size > 1 || tab != Tab.HOME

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
            tab != Tab.HOME -> { tab = Tab.HOME; true }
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

    /** Nach dem Löschen einer Figur: alle Ziele entfernen, die auf sie zeigen. */
    fun forget(id: CharacterId) {
        stacks = stacks.mapValues { (t, s) ->
            s.filterNot { it == Dest.Chat(id) || it == Dest.Detail(id) || it == Dest.Edit(id) }.ifEmpty { listOf(Dest.root(t)) }
        }
    }

    companion object {
        val saver: Saver<Navigator, String> = Saver(
            save = { n -> (listOf(n.tab.name) + Tab.entries.map { t -> n.stack(t).joinToString("|") { Dest.encode(it) } }).joinToString("\n") },
            restore = { text ->
                val lines = text.split("\n")
                val tab = Tab.entries.firstOrNull { it.name == lines.firstOrNull() } ?: Tab.HOME
                val stacks = Tab.entries.mapIndexed { i, t -> t to lines.getOrNull(i + 1).orEmpty().split("|").mapNotNull(Dest::decode) }.toMap()
                Navigator(tab, stacks)
            },
        )
    }
}

/** Start im zuletzt benutzten Chat (Entscheidung N1); Zurück führt zu Home. */
@Composable
fun rememberNavigator(startChat: CharacterId?): Navigator = rememberSaveable(saver = Navigator.saver) {
    Navigator(Tab.HOME, mapOf(Tab.HOME to listOfNotNull(Dest.Home, startChat?.let { Dest.Chat(it) })))
}
