import Shared
import SwiftUI

extension EnvironmentValues {
    @Entry var careCardAnnounce: (String) -> Void = { AccessibilityNotification.Announcement($0).post() }
    @Entry var careCardNow: () -> Date = { Date() }
}

private struct CareFreshnessNote: Equatable {
    let freshness: CardFreshness
    let text: String?
}

struct CareFeedbackActions {
    var yes: (DomainCareSection) -> Void = { _ in }
    var no: (DomainCareSection) -> Void = { _ in }
    var send: (DomainCareSection, DomainCareReasonCode?, String) -> Void = { _, _, _ in }
    var skip: (DomainCareSection) -> Void = { _ in }
}

private struct CareFeedbackSnapshot: Equatable {
    let version: String?
    let steps: [DomainCareSection: CareFeedbackStep]
}

private struct CareReasonSheetItem: Identifiable, Equatable {
    static let sections: [DomainCareSection] = [.whatItIs, .water, .placement, .ease]

    let section: DomainCareSection
    var id: String { section.identifier }
}

private extension DomainCareSection {
    var identifier: String {
        switch self {
        case .whatItIs: "whatItIs"
        case .water: "water"
        case .placement: "placement"
        case .ease: "ease"
        }
    }
}

struct CareCardScreen: View {
    let target: CareCardTarget
    let state: CareCardState
    var feedback: [DomainCareSection: CareFeedbackStep] = [:]
    var feedbackActions = CareFeedbackActions()
    let onRetry: () -> Void

    @Environment(\.careCardAnnounce) private var announce
    @Environment(\.careCardNow) private var now
    @Environment(\.timeZone) private var timeZone
    @Environment(\.locale) private var locale

    var body: some View {
        let note = freshnessNote
        return ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.sm) {
                CareCardNames(commonName: target.commonName, latinName: target.latinName)
                switch onEnum(of: state) {
                case .content(let content):
                    CareCardContent(
                        card: content.card,
                        basicCareOnly: target.basicCareOnly,
                        note: note?.text,
                        feedback: feedback,
                        actions: feedbackActions,
                        onRetry: content.freshness == .notChecked ? onRetry : nil
                    )
                case .loading:
                    chip
                    CareCardLoading()
                case .error(let error):
                    chip
                    CareCardFailure(reason: error.reason, onRetry: onRetry)
                }
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.top, Flora.Spacing.xs)
            .padding(.bottom, Flora.Spacing.lg)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .background(Flora.canvas)
        .navigationBarTitleDisplayMode(.inline)
        .sheet(item: reasonSheet) { item in
            CareFeedbackSheet(
                section: item.section,
                onSend: { feedbackActions.send(item.section, $0, $1) }
            )
            .presentationDetents([.large])
            .presentationDragIndicator(.visible)
        }
        .onChange(of: note) { old, new in
            if old?.freshness != new?.freshness, let text = new?.text {
                announce(text)
            }
        }
        .onChange(of: feedbackSnapshot) { old, new in
            let thanked = new.steps.contains { section, step in
                step == .thanked && old.version == new.version && old.steps[section].map { $0 != .thanked } == true
            }
            if thanked {
                announce(CareCardText.feedbackThanks)
            }
        }
    }

    private var reasonSheet: Binding<CareReasonSheetItem?> {
        Binding(
            get: {
                var item: CareReasonSheetItem?
                if case .content = onEnum(of: state) {
                    item = CareReasonSheetItem.sections.first { feedback[$0] == .reason }.map {
                        CareReasonSheetItem(section: $0)
                    }
                }
                return item
            },
            set: { item in
                if item == nil {
                    for section in CareReasonSheetItem.sections where feedback[section] == .reason {
                        feedbackActions.skip(section)
                    }
                }
            }
        )
    }

    private var feedbackSnapshot: CareFeedbackSnapshot {
        let version: String? = if case .content(let content) = onEnum(of: state) { content.card.version } else { nil }
        return CareFeedbackSnapshot(version: version, steps: version == nil ? [:] : feedback)
    }

    @ViewBuilder
    private var chip: some View {
        if target.basicCareOnly {
            BasicCareChip()
        }
    }

    private var freshnessNote: CareFreshnessNote? {
        guard case .content(let content) = onEnum(of: state) else { return nil }
        let text = CareCardText.freshnessNote(
            content.freshness,
            checkedAtMillis: content.checkedAtMillis,
            now: now(),
            timeZone: timeZone,
            locale: locale
        )
        return CareFreshnessNote(freshness: content.freshness, text: text)
    }
}

private struct CareCardNames: View {
    let commonName: String?
    let latinName: String

    var body: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
            Text(commonName ?? latinName)
                .font(.title2.bold())
                .foregroundStyle(.primary)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
                .accessibilityIdentifier("careCard.name")
            if commonName != nil {
                Text(latinName)
                    .font(.subheadline.italic())
                    .foregroundStyle(Flora.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityIdentifier("careCard.latinName")
            }
        }
    }
}

private struct CareCardContent: View {
    let card: DomainCareCard
    let basicCareOnly: Bool
    let note: String?
    let feedback: [DomainCareSection: CareFeedbackStep]
    let actions: CareFeedbackActions
    let onRetry: (() -> Void)?

    var body: some View {
        safetyTile
        if let note {
            CareTile(
                identifier: "careCard.note",
                container: Flora.track,
                lines: [CareLine(note)]
            )
            if let onRetry {
                CareRetryButton(action: onRetry)
            }
        }
        if basicCareOnly {
            BasicCareChip()
        }
        if let notice = CareCardText.notice(advice: card.advice, latinName: card.latinName) {
            noticeBox(notice)
        }
        whatItIsTile
        waterTile
        placementTile
        easeTile
        if let sources = CareCardText.sources(card) {
            CareSourcesSection(model: sources)
        }
        Text(CareCardText.aiLine)
            .font(.subheadline)
            .foregroundStyle(Flora.onSurfaceVariant)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityIdentifier("careCard.aiLine")
    }

    private func tileFeedback(_ section: DomainCareSection) -> CareTileFeedback? {
        feedback[section].map { step in
            CareTileFeedback(
                identifier: "careCard.feedback.\(section.identifier)",
                step: step,
                onYes: { actions.yes(section) },
                onNo: { actions.no(section) }
            )
        }
    }

    private var safetyTile: some View {
        let look = CareSafetyLook(card.safety.summary)
        let texts = CareCardText.safety(card.safety)
        let ink: Color = switch look {
        case .warning: Flora.onClayContainer
        case .positive: Flora.onLeafContainer
        case .neutral: .primary
        }
        return CareTile(
            identifier: "careCard.safety",
            container: Color(look.containerColorName),
            label: CareCardText.safetyLabel,
            symbolName: look.symbolName,
            labelColor: ink,
            lines: [CareLine(texts.headline, font: .headline, color: ink)]
                + [texts.action, texts.detail].compactMap { $0 }.map { CareLine($0, color: ink) }
        )
    }

    private func noticeBox(_ notice: CareNotice) -> some View {
        CareTile(
            identifier: "careCard.notice",
            container: Flora.track,
            lines: [
                CareLine(notice.title, font: .subheadline.weight(.semibold)),
                CareLine(notice.text, color: Flora.onSurfaceVariant),
            ]
        )
    }

    private var whatItIsTile: some View {
        CareTile(
            identifier: "careCard.whatItIs",
            label: CareCardText.whatItIsLabel,
            symbolName: "leaf",
            lines: [CareLine(card.glance.whatItIs ?? CareCardText.whatItIsMissing)],
            feedback: tileFeedback(.whatItIs)
        )
    }

    private var waterTile: some View {
        CareTile(
            identifier: "careCard.water",
            label: CareCardText.waterLabel,
            symbolName: "drop",
            labelColor: Flora.rain,
            lines: CareCardText.waterLines(card.glance.water).map { CareLine($0) },
            general: card.glance.water == nil,
            feedback: tileFeedback(.water)
        )
    }

    private var placementTile: some View {
        CareTile(
            identifier: "careCard.placement",
            label: CareCardText.placementLabel,
            symbolName: "sun.max",
            lines: [CareLine(card.glance.placement ?? CareCardText.placementMissing)],
            general: card.glance.placement == nil,
            feedback: tileFeedback(.placement)
        )
    }

    private var easeTile: some View {
        let lines: [CareLine] = if let ease = card.glance.ease {
            [CareLine(CareCardText.easeWord(ease.level), font: .headline), CareLine(ease.text)]
        } else {
            [CareLine(CareCardText.easeMissing)]
        }
        return CareTile(
            identifier: "careCard.ease",
            label: CareCardText.easeLabel,
            lines: lines,
            feedback: tileFeedback(.ease)
        )
    }
}

private struct CareLine {
    let text: String
    let font: Font
    let color: Color

    init(_ text: String, font: Font = .subheadline, color: Color = .primary) {
        self.text = text
        self.font = font
        self.color = color
    }
}

private struct CareTile: View {
    let identifier: String
    var container: Color = Flora.card
    var label: String?
    var symbolName: String?
    var labelColor: Color = Flora.onSurfaceVariant
    let lines: [CareLine]
    var general = false
    var feedback: CareTileFeedback?

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            adviceText
                .padding(.horizontal, Flora.Spacing.md)
                .padding(.top, Flora.Spacing.md)
                .padding(.bottom, feedback == nil ? Flora.Spacing.md : Flora.Spacing.sm)
                .overlay {
                    Color.clear
                        .contentShape(Rectangle())
                        .accessibilityElement()
                        .accessibilityLabel(accessibilityText)
                        .accessibilityIdentifier(identifier)
                }
            if let feedback {
                VStack(alignment: .leading, spacing: Flora.Spacing.sm) {
                    Divider()
                    CareFeedbackRow(feedback: feedback)
                }
                .padding(.horizontal, Flora.Spacing.md)
                .padding(.bottom, Flora.Spacing.md)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(container, in: RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
    }

    private var adviceText: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
            if let label {
                HStack(alignment: .firstTextBaseline, spacing: Flora.Spacing.xs) {
                    if let symbolName {
                        Image(systemName: symbolName)
                            .accessibilityHidden(true)
                    }
                    Text(label)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .font(.footnote.weight(.semibold))
                .foregroundStyle(labelColor)
            }
            ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
                Text(line.text)
                    .font(line.font)
                    .foregroundStyle(line.color)
                    .fixedSize(horizontal: false, vertical: true)
            }
            if general {
                Text(CareCardText.generalGuidance)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(Flora.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityHidden(true)
    }

    private var accessibilityText: String {
        let parts = [label] + lines.map(\.text) + [general ? CareCardText.generalGuidance : nil]
        return parts.compactMap { $0 }.joined(separator: "\n")
    }
}

private struct BasicCareChip: View {
    var body: some View {
        Text(CareCardText.basicCareOnly)
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(Flora.onClayContainer)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, Flora.Spacing.sm)
            .padding(.vertical, Flora.Spacing.xxs)
            .background(Flora.clayContainer, in: Capsule())
            .accessibilityIdentifier("careCard.chip")
    }
}

private struct CareCardLoading: View {
    var body: some View {
        ProgressView()
            .controlSize(.large)
            .frame(maxWidth: .infinity)
            .padding(.vertical, Flora.Spacing.lg)
            .accessibilityLabel(CareCardText.opening)
            .accessibilityIdentifier("careCard.loading")
    }
}

private struct CareCardFailure: View {
    let reason: CareCardError
    let onRetry: () -> Void

    var body: some View {
        let offline = reason == .offline
        Text(offline ? CareCardText.offlineTitle : CareCardText.failedTitle)
            .font(.title3.bold())
            .foregroundStyle(.primary)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.top, Flora.Spacing.xs)
            .accessibilityAddTraits(.isHeader)
            .accessibilityIdentifier("careCard.error.title")
        Text(offline ? CareCardText.offlineMessage : CareCardText.failedMessage)
            .font(.body)
            .foregroundStyle(Flora.onSurfaceVariant)
            .fixedSize(horizontal: false, vertical: true)
            .accessibilityIdentifier("careCard.error.message")
        CareRetryButton(action: onRetry)
    }
}

private struct CareRetryButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(CareCardText.tryAgain)
                .font(.headline)
                .foregroundStyle(Flora.onLeafContainer)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, Flora.Spacing.md)
                .padding(.vertical, Flora.Spacing.xs)
                .frame(maxWidth: .infinity, minHeight: 44)
                .background(Flora.leafContainer, in: Capsule())
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("careCard.retry")
    }
}

private struct CareSourcesSection: View {
    let model: CareSourcesModel

    var body: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
            Text(CareCardText.sourcesHeading)
                .font(.headline)
                .foregroundStyle(.primary)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
                .accessibilityIdentifier("careCard.sources.heading")
            if let line = model.line {
                sourcesLine(line, identifier: "careCard.sources.line")
            }
            ForEach(Array(model.rows.enumerated()), id: \.offset) { index, row in
                CareSourceRowView(identifier: "careCard.source.\(index)", row: row)
            }
            if let safetyRow = model.safetyRow {
                sourcesLine(CareCardText.safetySourceLine, identifier: "careCard.sources.safetyLine")
                CareSourceRowView(identifier: "careCard.source.safety", row: safetyRow)
            }
        }
        .padding(.top, Flora.Spacing.xs)
    }

    private func sourcesLine(_ text: String, identifier: String) -> some View {
        Text(text)
            .font(.subheadline)
            .foregroundStyle(Flora.onSurfaceVariant)
            .fixedSize(horizontal: false, vertical: true)
            .accessibilityIdentifier(identifier)
    }
}

private struct CareSourceRowView: View {
    let identifier: String
    let row: CareSourceRow

    @Environment(\.openURL) private var openURL

    var body: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
            ForEach(Array(row.texts.enumerated()), id: \.offset) { index, text in
                Text(text)
                    .font(index == 0 ? .subheadline : .footnote)
                    .underline(index == 0 && row.url != nil)
                    .foregroundStyle(index == 0 ? Color.primary : Flora.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(.vertical, Flora.Spacing.xs)
        .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
        .accessibilityHidden(true)
        .overlay {
            if let url = row.url {
                Button {
                    openURL(url)
                } label: {
                    Color.clear.contentShape(Rectangle())
                }
                .buttonStyle(CareSourceRowButtonStyle())
                .accessibilityLabel(accessibilityText)
                .accessibilityHint(CareCardText.openSource)
                .accessibilityRemoveTraits(.isButton)
                .accessibilityAddTraits(.isLink)
                .accessibilityIdentifier(identifier)
            } else {
                Color.clear
                    .contentShape(Rectangle())
                    .accessibilityElement()
                    .accessibilityLabel(accessibilityText)
                    .accessibilityAddTraits(.isStaticText)
                    .accessibilityIdentifier(identifier)
            }
        }
    }

    private var accessibilityText: String {
        row.texts.joined(separator: "\n")
    }
}

private struct CareSourceRowButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .background(Color.primary.opacity(configuration.isPressed ? 0.08 : 0))
    }
}
