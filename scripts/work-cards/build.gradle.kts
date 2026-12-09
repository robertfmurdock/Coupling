import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault(because = "The report is printed to the console")
abstract class ListOpenWorkCards : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val cardsDirectory: DirectoryProperty

    @TaskAction
    fun report() {
        val directory = cardsDirectory.get().asFile
        val cards = directory.listFiles().orEmpty()
            .filter { it.isFile && cardName.containsMatchIn(it.name) }
            .sortedBy { cardName.find(it.name)!!.groupValues[1].toInt() }

        println("Open work cards (${cards.size})")
        for (card in cards) {
            val lines = card.readLines()
            val title = lines.firstOrNull { it.startsWith("# ") }?.removePrefix("# ") ?: card.name
            val estimate = lines.asSequence()
                .dropWhile { it.trim() != "## Time" }
                .drop(1)
                .takeWhile { !it.startsWith("## ") }
                .mapNotNull { estimateLine.find(it)?.groupValues?.get(1) }
                .lastOrNull()
                ?: "No estimate recorded"
            println("$title | $estimate | agents.d/work/${card.name}")
        }
    }

    private val cardName = Regex("""^CPL-(\d+)-.+\.md$""")
    private val estimateLine = Regex(
        """^\s*(?:-\s+)?\*\*(?:(?:Initial|Revised) )?(?:remaining-work )?estimate\b[^:]*:\s*(?:\*\*\s*)?(\d+\s+(?:hours?|days?|weeks?))\b""",
        RegexOption.IGNORE_CASE,
    )
}

tasks.register<ListOpenWorkCards>("listOpenWorkCards") {
    group = "help"
    description = "Lists open repository work cards and their latest recorded estimates."
    cardsDirectory.set(rootProject.layout.projectDirectory.dir("agents.d/work"))
}
