import Shared
import SwiftUI

struct CareTileFeedback {
    let identifier: String
    let step: CareFeedbackStep
    let onYes: () -> Void
    let onNo: () -> Void
}

struct CareFeedbackRow: View {
    let feedback: CareTileFeedback

    var body: some View {
        switch feedback.step {
        case .asking, .reason:
            ViewThatFits(in: .horizontal) {
                HStack(spacing: Flora.Spacing.xs) {
                    question
                    Spacer(minLength: Flora.Spacing.xs)
                    pills
                }
                VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
                    question
                    pills
                }
            }
        case .thanked:
            Text(CareCardText.feedbackThanks)
                .font(.subheadline)
                .foregroundStyle(Flora.onSurfaceVariant)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                .accessibilityIdentifier("\(feedback.identifier).thanks")
        }
    }

    private var question: some View {
        Text(CareCardText.feedbackQuestion)
            .font(.subheadline)
            .foregroundStyle(Flora.onSurfaceVariant)
            .fixedSize(horizontal: false, vertical: true)
            .accessibilityIdentifier("\(feedback.identifier).question")
    }

    private var pills: some View {
        HStack(spacing: Flora.Spacing.xs) {
            pill(CareCardText.feedbackYes, suffix: "yes", selected: false, action: feedback.onYes)
            pill(CareCardText.feedbackNo, suffix: "no", selected: feedback.step == .reason, action: feedback.onNo)
        }
    }

    private func pill(_ title: String, suffix: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.headline)
                .foregroundStyle(selected ? Flora.onLeafContainer : Color.primary)
                .padding(.horizontal, Flora.Spacing.md)
                .frame(minWidth: 56, minHeight: 48)
                .background(selected ? Flora.leafContainer : Color.clear, in: Capsule())
                .overlay(
                    Capsule().strokeBorder(selected ? Flora.onLeafContainer : Flora.onSurfaceVariant, lineWidth: 1)
                )
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
        .accessibilityIdentifier("\(feedback.identifier).\(suffix)")
    }
}

struct CareFeedbackSheet: View {
    let section: DomainCareSection
    let onSend: (DomainCareReasonCode?, String) -> Void

    @State private var chosen: DomainCareReasonCode?
    @State private var details = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.sm) {
                Text(CareCardText.feedbackSheetTitle)
                    .font(.title2.bold())
                    .foregroundStyle(.primary)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                    .accessibilityIdentifier("careCard.feedbackSheet.title")
                Text(CareCardText.feedbackSubtitle(sectionName: CareCardText.sectionName(section)))
                    .font(.subheadline)
                    .foregroundStyle(Flora.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityIdentifier("careCard.feedbackSheet.subtitle")
                CareFlowLayout(spacing: Flora.Spacing.xs) {
                    ForEach(CareCardText.feedbackReasons, id: \.id) { reason in
                        chip(reason.code, id: reason.id, title: reason.title)
                    }
                }
                .padding(.vertical, Flora.Spacing.xs)
                Text(CareCardText.feedbackDetailsLabel)
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(Flora.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)
                CareDetailsField(
                    text: $details,
                    placeholder: CareCardText.feedbackDetailsPlaceholder,
                    limit: CareCardText.feedbackReasonLimit
                )
                .frame(minHeight: 88)
                .overlay(alignment: .topLeading) {
                    if details.isEmpty {
                        Text(CareCardText.feedbackDetailsPlaceholder)
                            .font(.body)
                            .foregroundStyle(Flora.onSurfaceVariant)
                            .padding(Flora.Spacing.sm)
                            .allowsHitTesting(false)
                            .accessibilityHidden(true)
                    }
                }
                .overlay(
                    RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous)
                        .strokeBorder(Flora.onSurfaceVariant, lineWidth: 1)
                )
                Button {
                    onSend(chosen, details)
                } label: {
                    Text(CareCardText.feedbackSend)
                        .font(.headline)
                        .foregroundStyle(Color.white)
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .background(Flora.leaf, in: Capsule())
                        .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("careCard.feedbackSheet.send")
                Button {
                    onSend(nil, "")
                } label: {
                    Text(CareCardText.feedbackSkip)
                        .font(.headline)
                        .foregroundStyle(Flora.leaf)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("careCard.feedbackSheet.skip")
            }
            .padding(Flora.Spacing.md)
            .padding(.top, Flora.Spacing.xs)
        }
        .background(Flora.card)
    }

    private func chip(_ code: DomainCareReasonCode, id: String, title: String) -> some View {
        let selected = chosen == code
        return Button {
            chosen = selected ? nil : code
        } label: {
            HStack(spacing: Flora.Spacing.xxs) {
                if selected {
                    Image(systemName: "checkmark")
                        .font(.subheadline.weight(.semibold))
                        .accessibilityHidden(true)
                }
                Text(title)
                    .font(.body)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .foregroundStyle(selected ? Flora.onLeafContainer : Color.primary)
            .padding(.horizontal, Flora.Spacing.sm)
            .padding(.vertical, Flora.Spacing.xs)
            .frame(minHeight: 48)
            .background(selected ? Flora.leafContainer : Color.clear, in: Capsule())
            .overlay(
                Capsule().strokeBorder(selected ? Flora.onLeafContainer : Flora.onSurfaceVariant, lineWidth: 1)
            )
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title)
        .accessibilityAddTraits(selected ? .isSelected : [])
        .accessibilityIdentifier("careCard.feedbackSheet.reason.\(id)")
    }
}

private struct CareDetailsField: UIViewRepresentable {
    @Binding var text: String
    let placeholder: String
    let limit: Int

    func makeCoordinator() -> Coordinator {
        Coordinator(text: $text, limit: limit)
    }

    func makeUIView(context: Context) -> UITextView {
        let view = UITextView()
        view.delegate = context.coordinator
        view.font = UIFont.preferredFont(forTextStyle: .body)
        view.adjustsFontForContentSizeCategory = true
        view.textColor = .label
        view.backgroundColor = .clear
        view.isScrollEnabled = true
        view.textContainer.lineFragmentPadding = 0
        view.textContainerInset = UIEdgeInsets(
            top: Flora.Spacing.sm,
            left: Flora.Spacing.sm,
            bottom: Flora.Spacing.sm,
            right: Flora.Spacing.sm
        )
        view.accessibilityLabel = placeholder
        view.accessibilityIdentifier = "careCard.feedbackSheet.details"
        view.text = String(text.prefix(limit))
        return view
    }

    func updateUIView(_ uiView: UITextView, context: Context) {
        context.coordinator.text = $text
        let shown = String(text.prefix(limit))
        if uiView.text != shown {
            uiView.text = shown
        }
    }

    func sizeThatFits(_ proposal: ProposedViewSize, uiView: UITextView, context: Context) -> CGSize? {
        let width = proposal.width ?? UIView.layoutFittingExpandedSize.width
        let fitted = uiView.sizeThatFits(CGSize(width: width, height: .greatestFiniteMagnitude))
        return CGSize(width: width, height: min(max(fitted.height, 88), 180))
    }

    final class Coordinator: NSObject, UITextViewDelegate {
        var text: Binding<String>
        let limit: Int

        init(text: Binding<String>, limit: Int) {
            self.text = text
            self.limit = limit
        }

        func textView(_ textView: UITextView, shouldChangeTextIn range: NSRange, replacementText: String) -> Bool {
            let current = textView.text ?? ""
            var allowed = true
            if let swiftRange = Range(range, in: current) {
                let kept = current.count - current[swiftRange].count
                if kept + replacementText.count > limit {
                    let inserted = String(replacementText.prefix(max(0, limit - kept)))
                    textView.text = current.replacingCharacters(in: swiftRange, with: inserted)
                    text.wrappedValue = textView.text
                    allowed = false
                }
            }
            return allowed
        }

        func textViewDidChange(_ textView: UITextView) {
            if textView.text.count > limit {
                let caret = textView.selectedRange.location
                textView.text = String(textView.text.prefix(limit))
                textView.selectedRange = NSRange(location: min(caret, textView.text.utf16.count), length: 0)
            }
            text.wrappedValue = textView.text
        }
    }
}

private struct CareFlowLayout: Layout {
    let spacing: CGFloat

    private struct Row {
        var indices: [Int] = []
        var widths: [CGFloat] = []
        var y: CGFloat = 0
        var width: CGFloat = 0
        var height: CGFloat = 0
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = arrange(width: proposal.width ?? .infinity, subviews: subviews)
        let height = rows.last.map { $0.y + $0.height } ?? 0
        let used = rows.map(\.width).max() ?? 0
        return CGSize(width: proposal.width ?? used, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for row in arrange(width: bounds.width, subviews: subviews) {
            var x = bounds.minX
            for (position, index) in row.indices.enumerated() {
                subviews[index].place(
                    at: CGPoint(x: x, y: bounds.minY + row.y),
                    proposal: ProposedViewSize(width: row.widths[position], height: row.height)
                )
                x += row.widths[position] + spacing
            }
        }
    }

    private func arrange(width: CGFloat, subviews: Subviews) -> [Row] {
        var rows: [Row] = []
        var current = Row()
        var y: CGFloat = 0
        for index in subviews.indices {
            let size = subviews[index].sizeThatFits(ProposedViewSize(width: width, height: nil))
            let itemWidth = min(size.width, width)
            let needed = current.indices.isEmpty ? itemWidth : current.width + spacing + itemWidth
            if needed > width, !current.indices.isEmpty {
                rows.append(current)
                y += current.height + spacing
                current = Row(y: y)
            }
            current.width = current.indices.isEmpty ? itemWidth : current.width + spacing + itemWidth
            current.height = max(current.height, size.height)
            current.indices.append(index)
            current.widths.append(itemWidth)
        }
        if !current.indices.isEmpty {
            rows.append(current)
        }
        return rows
    }
}
