package lt.setkus.pliuskis.data.carecard

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection

internal suspend fun CareCardAnswerStore.checkKeptAnswersSurviveANewInstanceOldestFirst(
    open: () -> CareCardAnswerStore,
) {
    val later = waterAnswer(id = "answer-b", section = CareSection.EASE, recordedAtMillis = 2_000L, reason = null)
    val earlier = waterAnswer(id = "answer-a", section = CareSection.WATER, recordedAtMillis = 1_000L)

    add(later) shouldBe true
    add(earlier) shouldBe true

    open().pending() shouldBe listOf(earlier, later)
}

internal suspend fun CareCardAnswerStore.checkARemovedAnswerStaysRemovedButItsSectionStaysAnswered(
    open: () -> CareCardAnswerStore,
) {
    val first = waterAnswer(id = "answer-a", section = CareSection.WATER, recordedAtMillis = 1_000L)
    val second = waterAnswer(id = "answer-b", section = CareSection.EASE, recordedAtMillis = 2_000L)
    add(first)
    add(second)

    remove(first.id)

    val reopened = open()
    reopened.pending() shouldBe listOf(second)
    reopened.answeredSections(MONSTERA_SPECIES, "7") shouldBe setOf(CareSection.WATER, CareSection.EASE)
}

internal suspend fun CareCardAnswerStore.checkAnsweredMarksAreScopedToPlantAndVersion(open: () -> CareCardAnswerStore) {
    add(waterAnswer(section = CareSection.WATER, speciesId = MONSTERA_SPECIES, cardVersion = "7"))

    val reopened = open()

    reopened.answeredSections(MONSTERA_SPECIES, "7") shouldBe setOf(CareSection.WATER)
    reopened.answeredSections(MONSTERA_SPECIES, "8") shouldBe emptySet()
    reopened.answeredSections("ficus-lyrata", "7") shouldBe emptySet()
}

internal suspend fun CareCardAnswerStore.checkASecondAnswerForAnAnsweredSectionIsNotKept(
    open: () -> CareCardAnswerStore,
) {
    val first = waterAnswer(id = "answer-a", section = CareSection.WATER, helped = true, reason = null)
    val second = waterAnswer(id = "answer-b", section = CareSection.WATER, helped = false, recordedAtMillis = 2_000L)

    add(first) shouldBe true
    add(second) shouldBe false
    open().add(second) shouldBe false

    open().pending() shouldBe listOf(first)
}

internal suspend fun CareCardAnswerStore.checkAnUnreadableAnswerFileIsSkipped(
    open: () -> CareCardAnswerStore,
    corrupt: (String) -> Unit,
) {
    val survivor = waterAnswer(id = "answer-a", section = CareSection.WATER, recordedAtMillis = 1_000L)
    val damaged = waterAnswer(id = "answer-b", section = CareSection.EASE, recordedAtMillis = 2_000L)
    add(survivor)
    add(damaged)
    corrupt(damaged.id)

    open().pending() shouldBe listOf(survivor)
}

internal suspend fun CareCardAnswerStore.checkAKeptReasonCodeSurvivesANewInstance(open: () -> CareCardAnswerStore) {
    val answer =
        waterAnswer(
            id = "answer-a",
            reasonCode = CareReasonCode.TOO_LONG,
            reason = null,
        )
    add(answer) shouldBe true

    open().pending().single().reasonCode shouldBe CareReasonCode.TOO_LONG
    open().pending() shouldBe listOf(answer)
}

internal suspend fun CareCardAnswerStore.checkEveryReasonCodeSurvivesANewInstance(open: () -> CareCardAnswerStore) {
    CareReasonCode.entries.forEachIndexed { index, code ->
        add(
            waterAnswer(
                id = "answer-$index",
                section = CareSection.entries[index % CareSection.entries.size],
                cardVersion = "v$index",
                reasonCode = code,
                reason = null,
                recordedAtMillis = 1_000L + index,
            ),
        )
    }

    open().pending().map { it.reasonCode } shouldBe CareReasonCode.entries
}

internal suspend fun CareCardAnswerStore.checkAKeptAnswerWithoutAReasonCodeIsReadWithNone(
    open: () -> CareCardAnswerStore,
    rewrite: (id: String, text: String) -> Unit,
) {
    add(waterAnswer(id = "answer-old", reasonCode = CareReasonCode.SEEMS_WRONG, reason = "Yellow"))
    rewrite(
        "answer-old",
        """
        {"id":"answer-old","speciesId":"monstera-deliciosa","cardVersion":"7","section":"WATER",
         "helped":false,"reason":"Yellow","recordedAtMillis":1000}
        """.trimIndent(),
    )

    val read = open().pending().single()

    read.reasonCode shouldBe null
    read.reason shouldBe "Yellow"
    read.id shouldBe "answer-old"
}

internal suspend fun CareCardAnswerStore.checkClearDeletesTheAnswersAndTheMarks(
    open: () -> CareCardAnswerStore,
    fileNames: () -> List<String>,
) {
    add(waterAnswer(id = "answer-a", section = CareSection.WATER, recordedAtMillis = 1_000L))
    add(waterAnswer(id = "answer-b", section = CareSection.EASE, recordedAtMillis = 2_000L))

    clear()

    fileNames().shouldBeEmpty()
    val reopened = open()
    reopened.pending().shouldBeEmpty()
    reopened.answeredSections(MONSTERA_SPECIES, "7") shouldBe emptySet()
    reopened.add(waterAnswer(id = "answer-c", section = CareSection.WATER)) shouldBe true
}
