import Foundation
import Shared

struct CareSourceRow {
    let texts: [String]
    let url: URL?
}

struct CareSourcesModel {
    let line: String?
    let rows: [CareSourceRow]
    let safetyRow: CareSourceRow?
}

struct CareSafetyTexts {
    let headline: String
    let action: String?
    let detail: String?
}

enum CareSafetyLook: Equatable {
    case warning
    case positive
    case neutral

    init(_ summary: DomainSafetySummary) {
        switch summary {
        case .toxic, .unknown: self = .warning
        case .safe: self = .positive
        case .safeForPets: self = .neutral
        }
    }

    var containerColorName: String {
        switch self {
        case .warning: "ClayContainer"
        case .positive: "LeafContainer"
        case .neutral: "Card"
        }
    }

    var symbolName: String? {
        switch self {
        case .warning: "exclamationmark.triangle.fill"
        case .positive: "checkmark"
        case .neutral: nil
        }
    }
}

struct CareSymptomPair: Equatable {
    let symptom: String
    let fix: String
}

struct CareNotice {
    let title: String
    let text: String
}

enum CareCardText {
    static let safetyLabel = "Pets and children"
    static let whatItIsLabel = "What it is"
    static let waterLabel = "Water"
    static let placementLabel = "Where to put it"
    static let easeLabel = "How easy it is"
    static let generalGuidance = "General guidance"
    static let basicCareOnly = "Basic care only"
    static let whatItIsMissing = "We don't have a description of this plant yet."
    static let waterMissing = "Feel the soil before you water. If the top still feels wet, wait a few days."
    static let placementMissing = "Keep it near a window, away from strong midday sun, heaters and cold draughts."
    static let easeMissing = "We can't say yet how easy this plant is."
    static let opening = "Opening the care card…"
    static let offlineTitle = "You're offline"
    static let offlineMessage = "This care card opens when you're back online."
    static let failedTitle = "We couldn't open this care card"
    static let failedMessage = "Please try again."
    static let tryAgain = "Try again"
    static let sourcesHeading = "Sources"
    static let aiLine = "Pliuškis uses AI to name plants from your photos and to help draft care advice."
    static let safetySourceLine = "Pets and children safety comes from:"
    static let openSource = "Open source"
    static let feedbackQuestion = "Did this help?"
    static let feedbackYes = "Yes"
    static let feedbackNo = "No"
    static let feedbackSheetTitle = "What didn't help?"
    static let feedbackDetailsLabel = "Anything else? (optional)"
    static let feedbackDetailsPlaceholder = "For example: my flat is cold in winter"
    static let feedbackSend = "Send"
    static let feedbackSkip = "Skip"
    static let feedbackThanks = "Thanks for telling us."
    static let feedbackReasonLimit = 200

    static let feedbackReasons: [(code: DomainCareReasonCode, id: String, title: String)] = [
        (.hardToUnderstand, "hard_to_understand", "Hard to understand"),
        (.doesntFitMyHome, "doesnt_fit_my_home", "Doesn't fit my home"),
        (.seemsWrong, "seems_wrong", "Seems wrong"),
        (.tooLong, "too_long", "Too long"),
        (.somethingMissing, "something_missing", "Something's missing"),
    ]

    static func feedbackSubtitle(sectionName: String) -> String {
        "Optional. It helps us improve the \(sectionName) section."
    }

    static func sectionName(_ section: DomainCareSection) -> String {
        switch section {
        case .whatItIs: whatItIsLabel
        case .water: waterLabel
        case .placement: placementLabel
        case .ease: easeLabel
        }
    }

    static let deeperHeading = "One tap deeper"
    static let whenNeededHeading = "When needed"
    static let collapsed = "collapsed"
    static let expanded = "expanded"

    static func rowTitle(_ kind: CareRowKind) -> String {
        switch kind {
        case .humidity: "Humidity"
        case .temperature: "Temperature"
        case .feeding: "Feeding"
        case .repotting: "Repotting"
        case .soil: "Soil and pot"
        case .seasons: "Seasons"
        case .symptoms: "Symptoms and fixes"
        case .propagation: "Propagation"
        case .size: "Pruning and size"
        }
    }

    static let generalTips: [CareRowKind: String] = [
        .humidity: "Normal room air suits most houseplants. Keep it away from heaters. If leaf tips turn brown "
            + "and crisp, the air is too dry: group it with other plants or move it to a bright bathroom.",
        .temperature: "Keep it where you feel comfortable yourself, away from heaters, open windows and cold "
            + "draughts. If leaves droop or drop suddenly, look for a draught or a heater nearby.",
        .feeding: "Feed it in spring and summer with houseplant fertiliser at half the strength on the label. "
            + "Don't feed it in winter. If new leaves come out small and pale in summer, it may need feeding.",
        .repotting: "Repot in spring when roots grow out of the drainage holes or the soil dries out much "
            + "faster than before. Choose a pot only a little bigger, with a drainage hole.",
        .soil: "Use houseplant potting mix in a pot with a drainage hole. If water stays on top or the soil "
            + "stays wet for days, the mix is too dense.",
        .seasons: "Most houseplants grow in spring and summer and rest in winter. In winter, water less often "
            + "and don't feed it. Feel the soil before you water.",
        .propagation: "Many houseplants grow from a stem cutting with a few leaves, put in water or moist "
            + "potting mix in spring. When you see new roots or new leaves, it has taken.",
        .size: "Indoors, most houseplants grow slower and stay smaller than in nature. When it outgrows its "
            + "spot, trim it in spring just above a leaf, or repot it.",
    ]

    static let generalSymptomPairs: [CareSymptomPair] = [
        CareSymptomPair(
            symptom: "Yellow, soft leaves",
            fix: "Often too much water. Let the top of the soil dry before you water again."
        ),
        CareSymptomPair(
            symptom: "Brown, crisp leaf edges",
            fix: "Often dry air or too little water. Feel the soil more often and keep it away from heaters."
        ),
        CareSymptomPair(symptom: "Long, pale stems", fix: "Too little light. Move it closer to a window."),
    ]

    static func safety(_ safety: DomainCareSafety) -> CareSafetyTexts {
        let levels: [(String, DomainSafetyLevel)] = [
            ("cats", safety.cats),
            ("dogs", safety.dogs),
            ("children", safety.children),
        ]
        func groups(_ level: DomainSafetyLevel) -> [String] {
            levels.filter { $0.1 == level }.map(\.0)
        }
        let toxic = groups(.toxic)
        let unknown = groups(.unknown)
        let safe = groups(.safe)
        let summary = safety.summary
        let headline: String
        let action: String?
        switch summary {
        case .toxic:
            headline = "Toxic to \(list(toxic))"
            action = "Keep it out of their reach."
        case .unknown:
            headline = "Unknown, treat as toxic"
            action = "Not known for \(list(unknown)). Keep it out of their reach."
        case .safeForPets:
            headline = "Safe for cats and dogs"
            action = "Not known for children, keep it out of their reach."
        case .safe:
            headline = "Safe for cats, dogs and children"
            action = nil
        }
        var sentences: [String] = []
        if (summary == .toxic || summary == .unknown) && (1...2).contains(safe.count) {
            sentences.append("Safe for \(list(safe)).")
        }
        if summary == .toxic && (1...2).contains(unknown.count) {
            sentences.append("Unknown for \(list(unknown)), treat as toxic.")
        }
        if safety.appliesTo == .genus && unknown.count < levels.count {
            sentences.append("Known for its genus, not for this exact plant.")
        }
        let detail = sentences.isEmpty ? nil : sentences.joined(separator: " ")
        return CareSafetyTexts(headline: headline, action: action, detail: detail)
    }

    static func waterLines(_ water: DomainWaterAdvice?) -> [String] {
        var lines = [water?.text ?? waterMissing]
        if let depth = water?.checkDepthCm?.int32Value, depth >= 1 {
            lines.append("To check, feel the soil \(depth) cm down.")
        }
        if let days = water?.days, isValid(days.summer), isValid(days.winter) {
            if days.summer.min == days.winter.min && days.summer.max == days.winter.max {
                lines.append("About every \(range(days.summer)), all year.")
            } else {
                lines.append("About every \(range(days.summer)) in summer, every \(range(days.winter)) in winter.")
            }
        }
        return lines
    }

    static func easeWord(_ level: DomainEaseLevel) -> String {
        switch level {
        case .easy: "Easy"
        case .moderate: "Medium"
        case .demanding: "Demanding"
        }
    }

    static func notice(advice: DomainCareAdvice, latinName: String?) -> CareNotice? {
        switch advice {
        case .species:
            nil
        case .genus:
            CareNotice(
                title: latinName.map { "Advice for \($0) plants" } ?? "Advice for this plant's genus",
                text: "We don't have advice for this exact plant yet. This is advice for its genus, "
                    + "so check your plant more often at first."
            )
        case .general:
            CareNotice(
                title: generalGuidance,
                text: "We don't have sourced advice for this plant yet. These tips are for houseplants in general, "
                    + "so check your plant more often at first."
            )
        }
    }

    static func freshnessNote(
        _ freshness: CardFreshness,
        checkedAtMillis: Int64,
        now: Date,
        timeZone: TimeZone,
        locale: Locale
    ) -> String? {
        let opening: String
        switch freshness {
        case .offline: opening = "You're offline."
        case .notChecked: opening = "We couldn't check for changes."
        case .checking, .current: return nil
        }
        let checked = Date(timeIntervalSince1970: TimeInterval(checkedAtMillis) / 1000)
        return "\(opening) Last checked: \(checkedAt(checked, now: now, timeZone: timeZone, locale: locale))"
    }

    static func sources(_ card: DomainCareCard) -> CareSourcesModel? {
        let rows = card.sources.compactMap { sourceRow($0.title, $0.publisher, $0.url) }
        let safetyRow = card.safety.source.flatMap { sourceRow($0.title, $0.publisher, $0.url) }
        let line: String? = if !rows.isEmpty {
            card.draftedByAi
                ? "An AI drafted the care advice from these sources:"
                : "The care advice comes from these sources:"
        } else if card.draftedByAi {
            "An AI drafted the care advice. Its sources aren't available."
        } else if card.advice != .general {
            "The sources of the care advice aren't available."
        } else {
            nil
        }
        if line == nil && safetyRow == nil {
            return nil
        }
        return CareSourcesModel(line: line, rows: rows, safetyRow: safetyRow)
    }

    private static func sourceRow(_ title: String, _ publisher: String, _ address: String) -> CareSourceRow? {
        let texts = [title, publisher].map(trimmed).filter { !$0.isEmpty }
        if texts.isEmpty {
            return nil
        }
        let url = URL(string: trimmed(address)).flatMap { url in
            ["http", "https"].contains(url.scheme?.lowercased()) ? url : nil
        }
        return CareSourceRow(texts: texts, url: url)
    }

    private static func trimmed(_ text: String) -> String {
        text.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func checkedAt(_ checked: Date, now: Date, timeZone: TimeZone, locale: Locale) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        let fixed = Locale(identifier: "en_US_POSIX")
        let language = Locale(identifier: locale.language.languageCode?.identifier ?? "en")
        func format(_ pattern: String, _ patternLocale: Locale) -> String {
            let formatter = DateFormatter()
            formatter.locale = patternLocale
            formatter.calendar = calendar
            formatter.timeZone = timeZone
            formatter.dateFormat = pattern
            return formatter.string(from: checked)
        }
        return if calendar.isDate(checked, inSameDayAs: now) {
            format("HH:mm", fixed)
        } else if calendar.component(.year, from: checked) == calendar.component(.year, from: now) {
            "\(format("MMM d", language)), \(format("HH:mm", fixed))"
        } else {
            format("MMM d, yyyy", language)
        }
    }

    private static func list(_ groups: [String]) -> String {
        guard let last = groups.last, groups.count > 1 else { return groups.first ?? "" }
        return groups.dropLast().joined(separator: ", ") + " and " + last
    }

    private static func isValid(_ range: DomainDayRange) -> Bool {
        range.min >= 1 && range.max >= range.min
    }

    private static func range(_ range: DomainDayRange) -> String {
        if range.min != range.max {
            "\(range.min) to \(range.max) days"
        } else if range.max == 1 {
            "day"
        } else {
            "\(range.min) days"
        }
    }
}
