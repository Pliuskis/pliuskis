import Shared
import SwiftUI

struct ScanActions {
    var onRetake: () -> Void = {}
    var onRetry: () -> Void = {}
    var onConfirm: () -> Void = {}
    var onChoose: (String) -> Void = { _ in }
    var onNotMyPlant: () -> Void = {}
    var onSearchByName: () -> Void = {}
    var onCancel: () -> Void = {}
    var onTryAgain: () -> Void = {}
    var onHome: () -> Void = {}
    var onClose: (() -> Void)?
}

struct ScanScreen: View {
    let state: ScanState
    let actions: ScanActions

    var body: some View {
        content
            .background(Flora.canvas)
            .navigationBarTitleDisplayMode(.inline)
            .navigationBarBackButtonHidden()
            .toolbar {
                if let onClose = actions.onClose {
                    ToolbarItem(placement: .topBarLeading) {
                        Button(action: onClose) {
                            Image(systemName: "xmark")
                        }
                        .accessibilityLabel("Close")
                    }
                }
                if showsBackToCamera {
                    ToolbarItem(placement: actions.onClose == nil ? .topBarLeading : .topBarTrailing) {
                        Button(action: actions.onRetake) {
                            Image(systemName: actions.onClose == nil ? "chevron.left" : "camera")
                        }
                        .accessibilityLabel("Back to camera")
                    }
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        if let identified = state as? ScanStateIdentified {
            IdentifiedScanScreen(state: identified, actions: actions)
        } else if let lowConfidence = state as? ScanStateLowConfidence {
            LowConfidenceScanScreen(state: lowConfidence, actions: actions)
        } else if let noPlant = state as? ScanStateNoPlantFound {
            NoPlantScanScreen(state: noPlant, actions: actions)
        } else if let kept = state as? ScanStateKept {
            KeptScanScreen(state: kept, actions: actions)
        } else if let error = state as? ScanStateError {
            ScanErrorScreen(reason: error.reason, actions: actions)
        } else if let analysing = state as? ScanStateAnalysing {
            AnalysingScanScreen(state: analysing, actions: actions)
        } else {
            Color.clear
        }
    }

    private var showsBackToCamera: Bool {
        !(state is ScanStateCapturing || state is ScanStateAnalysing || state is ScanStateKept)
    }
}

private struct AnalysingScanScreen: View {
    let state: ScanStateAnalysing
    let actions: ScanActions

    var body: some View {
        ScanLayout {
            ScanPhotoStack(photos: state.photos)
            Text("Identifying your plant…")
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
                .padding(.top, Flora.Spacing.sm)
            VStack(alignment: .leading, spacing: Flora.Spacing.md) {
                StepRow(status: state.steps.upload, text: ScanText.uploadStep(state.steps.upload))
                StepRow(status: state.steps.matches, text: ScanText.matchesStep(state.steps.matches))
                StepRow(status: state.steps.care, text: ScanText.careStep(state.steps.care))
            }
            .padding(Flora.Spacing.md)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Flora.card, in: RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
            .padding(.top, Flora.Spacing.xs)
            if state.slow {
                SlowNote()
                    .padding(.top, Flora.Spacing.sm)
            }
        } actions: {
            if state.slow {
                ScanPrimaryButton(title: "Try again", action: actions.onTryAgain)
            }
            ScanSecondaryButton(title: "Cancel", action: actions.onCancel)
        }
    }
}

private struct ScanPhotoStack: View {
    let photos: [KotlinByteArray]

    var body: some View {
        if let first = photos.first {
            UserPhotoView(photo: first)
                .aspectRatio(1.3, contentMode: .fit)
                .overlay(alignment: .bottomTrailing) {
                    HStack(spacing: Flora.Spacing.xs) {
                        ForEach(Array(photos.dropFirst().enumerated()), id: \.offset) { _, photo in
                            UserPhotoView(photo: photo)
                                .frame(width: 56, height: 56)
                                .overlay {
                                    RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous)
                                        .stroke(Flora.canvas, lineWidth: 2)
                                }
                        }
                    }
                    .padding(Flora.Spacing.sm)
                }
        }
    }
}

private struct StepRow: View {
    let status: StepStatus
    let text: String

    var body: some View {
        HStack(spacing: Flora.Spacing.sm) {
            icon
                .frame(width: 24, height: 24)
                .accessibilityHidden(true)
            Text(text)
                .font(status == .active ? .body.weight(.semibold) : .body)
                .foregroundStyle(status == .waiting ? .secondary : .primary)
            Spacer(minLength: 0)
        }
    }

    @ViewBuilder
    private var icon: some View {
        switch status {
        case .done:
            Image(systemName: "checkmark.circle.fill")
                .foregroundStyle(Flora.leaf)
        case .active:
            ProgressView()
        default:
            Image(systemName: "circle")
                .foregroundStyle(.secondary)
        }
    }
}

private struct SlowNote: View {
    var body: some View {
        HStack(alignment: .top, spacing: Flora.Spacing.sm) {
            Image(systemName: "clock")
                .font(.title3)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                Text("Taking longer than usual")
                    .font(.headline)
                Text("Your photos are saved. Try again, or keep waiting.")
                    .font(.subheadline)
            }
            Spacer(minLength: 0)
        }
        .foregroundStyle(Flora.onClayContainer)
        .padding(Flora.Spacing.md)
        .background(Flora.clayContainer, in: RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
    }
}

private struct KeptScanScreen: View {
    let state: ScanStateKept
    let actions: ScanActions

    var body: some View {
        ScanLayout {
            UserPhotoView(photo: state.firstPhoto)
                .aspectRatio(1.3, contentMode: .fit)
            Text(ScanText.keptTitle(state.variant))
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
                .padding(.top, Flora.Spacing.sm)
            Text(ScanText.keptMessage(state.variant))
                .foregroundStyle(.secondary)
            HStack(spacing: Flora.Spacing.sm) {
                Image(systemName: "clock.arrow.circlepath")
                    .font(.title3)
                    .foregroundStyle(Flora.leaf)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                    Text("Waiting to identify")
                        .font(.headline)
                    Text(ScanText.savedPhotos(Int(state.photoCount)))
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
            }
            .padding(Flora.Spacing.md)
            .background(Flora.card, in: RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
            .padding(.top, Flora.Spacing.sm)
        } actions: {
            ScanPrimaryButton(title: "Back to home", action: actions.onHome)
        }
    }
}

private struct IdentifiedScanScreen: View {
    let state: ScanStateIdentified
    let actions: ScanActions

    var body: some View {
        let candidate = state.candidate
        ScanLayout {
            HStack(alignment: .top, spacing: Flora.Spacing.sm) {
                CaptionedPhoto(caption: "Your photo") {
                    UserPhotoView(photo: state.userPhoto)
                        .aspectRatio(state.gardenPlant ? 1.3 : 0.78, contentMode: .fit)
                }
                CaptionedPhoto(caption: ScanText.typicalCaption(candidate)) {
                    ReferencePhotoView(url: candidate.referencePhotos.first)
                        .aspectRatio(state.gardenPlant ? 1.3 : 0.78, contentMode: .fit)
                }
            }
            BandChip(band: state.band)
                .padding(.top, Flora.Spacing.sm)
            PlantNames(commonName: candidate.commonName, latinName: candidate.latinName)
            if let otherName = candidate.otherCommonNames.first {
                Text("Also called \(otherName)")
                    .font(.subheadline)
            }
            if state.gardenPlant {
                GardenNote()
                    .padding(.top, Flora.Spacing.sm)
            }
        } actions: {
            if state.gardenPlant {
                ScanPrimaryButton(title: "Save with basic care", action: actions.onConfirm)
            } else {
                Text("Is this your plant?")
                    .font(.headline)
                    .frame(maxWidth: .infinity, alignment: .leading)
                ScanPrimaryButton(title: "Yes, that's it", action: actions.onConfirm)
            }
            ScanSecondaryButton(title: "Not my plant", action: actions.onNotMyPlant)
        }
    }
}

private struct GardenNote: View {
    var body: some View {
        HStack(alignment: .top, spacing: Flora.Spacing.sm) {
            Image(systemName: "sun.max")
                .font(.title3)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                Text("This looks like a garden plant")
                    .font(.headline)
                Text(
                    "It usually grows outdoors. Our care steps are written for plants indoors, "
                        + "so we can only show basic care for it."
                )
                .font(.subheadline)
            }
            Spacer(minLength: 0)
        }
        .foregroundStyle(Flora.onClayContainer)
        .padding(Flora.Spacing.md)
        .background(Flora.clayContainer, in: RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
    }
}

private struct LowConfidenceScanScreen: View {
    let state: ScanStateLowConfidence
    let actions: ScanActions

    var body: some View {
        ScanLayout {
            HStack(alignment: .top, spacing: Flora.Spacing.md) {
                VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
                    Text("Is it one of these?")
                        .font(.title2.bold())
                        .accessibilityAddTraits(.isHeader)
                    Text("We're not sure. Pick the one that looks like your plant.")
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
                VStack(spacing: Flora.Spacing.xxs) {
                    UserPhotoView(photo: state.userPhoto)
                        .frame(width: 88, height: 88)
                    Text("Yours")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
            }
            VStack(spacing: Flora.Spacing.sm) {
                ForEach(state.options, id: \.candidate.speciesId) { option in
                    OptionRow(option: option) {
                        actions.onChoose(option.candidate.speciesId)
                    }
                }
            }
            .padding(.top, Flora.Spacing.sm)
            Button(action: actions.onNotMyPlant) {
                Text("None of these")
                    .font(.headline)
                    .frame(maxWidth: .infinity, minHeight: 44)
            }
            .buttonStyle(.borderless)
            .tint(Flora.leaf)
        } actions: {
            EmptyView()
        }
    }
}

private struct OptionRow: View {
    let option: ScanOption
    let action: () -> Void

    var body: some View {
        let candidate = option.candidate
        Button(action: action) {
            HStack(spacing: Flora.Spacing.md) {
                ReferencePhotoView(url: candidate.referencePhotos.first)
                    .frame(width: 64, height: 64)
                VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                    Text(candidate.commonName ?? candidate.latinName)
                        .font(.headline)
                        .foregroundStyle(.primary)
                    if candidate.commonName != nil {
                        Text(candidate.latinName)
                            .font(.subheadline.italic())
                            .foregroundStyle(.secondary)
                    }
                    Text(ScanText.band(option.band))
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(Flora.leaf)
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
                    .foregroundStyle(.secondary)
                    .accessibilityHidden(true)
            }
            .padding(Flora.Spacing.sm)
            .background(Flora.card, in: RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("scan.option.\(candidate.speciesId)")
    }
}

private struct NoPlantScanScreen: View {
    let state: ScanStateNoPlantFound
    let actions: ScanActions

    var body: some View {
        ScanLayout {
            UserPhotoView(photo: state.userPhoto)
                .aspectRatio(1.8, contentMode: .fit)
            Text("We couldn't find a plant in this photo")
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
                .padding(.top, Flora.Spacing.sm)
            Text("Try again with these tips:")
                .foregroundStyle(.secondary)
            VStack(alignment: .leading, spacing: Flora.Spacing.md) {
                TipRow(systemImage: "sun.max", text: "Good light, near a window")
                TipRow(systemImage: "arrow.up.left.and.arrow.down.right", text: "Step back to fit the whole plant")
                TipRow(systemImage: "leaf", text: "One plant per photo")
            }
            .padding(.top, Flora.Spacing.xs)
        } actions: {
            ScanPrimaryButton(title: "Retake photo", systemImage: "camera", action: actions.onRetake)
            ScanSecondaryButton(title: "Search by name", action: actions.onSearchByName)
        }
    }
}

private struct TipRow: View {
    let systemImage: String
    let text: String

    var body: some View {
        HStack(spacing: Flora.Spacing.md) {
            Image(systemName: systemImage)
                .foregroundStyle(Flora.leaf)
                .frame(width: 24)
                .accessibilityHidden(true)
            Text(text)
        }
    }
}

private struct ScanErrorScreen: View {
    let reason: ScanError
    let actions: ScanActions

    var body: some View {
        ScanMessageLayout(title: ScanText.errorTitle(reason), message: ScanText.errorMessage(reason)) {
            if reason == .failed {
                ScanPrimaryButton(title: "Try again", action: actions.onRetry)
                ScanSecondaryButton(title: "Retake photo", action: actions.onRetake)
            } else if reason == .unavailableOnDevice {
                ScanPrimaryButton(title: "Try again", action: actions.onRetry)
            } else {
                ScanPrimaryButton(title: "Retake photo", action: actions.onRetake)
            }
        }
    }
}

struct NotMyPlantSheet: View {
    var scan: ScanViewModel?
    let onRetake: () -> Void
    let onSearchByName: () -> Void

    var body: some View {
        ViewThatFits(in: .vertical) {
            sheetContent
            ScrollView {
                sheetContent
            }
        }
    }

    private var sheetContent: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
            Text("Not your plant?")
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
            Text("Try another way to find it.")
                .foregroundStyle(.secondary)
            VStack(spacing: 0) {
                SheetRow(
                    systemImage: "camera",
                    title: "Retake photo",
                    hint: "Try another angle, or one leaf up close",
                    action: onRetake
                )
                .accessibilityIdentifier("scan.sheet.retake")
                Divider()
                SheetRow(
                    systemImage: "magnifyingglass",
                    title: "Search by name",
                    hint: "If you know what it's called",
                    action: onSearchByName
                )
                .accessibilityIdentifier("scan.sheet.searchByName")
            }
            .padding(.top, Flora.Spacing.sm)
            if let scan {
                Divider()
                    .padding(.top, Flora.Spacing.xs)
                WrongPlantReportSection(scan: scan)
            }
        }
        .padding(Flora.Spacing.md)
        .padding(.top, Flora.Spacing.sm)
    }
}

private struct WrongPlantReportSection: View {
    let scan: ScanViewModel

    @State private var report: WrongPlantReportState?

    var body: some View {
        let current = report ?? scan.wrongPlantReport.value
        VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
            HStack(spacing: Flora.Spacing.md) {
                Image(systemName: "flag")
                    .foregroundStyle(Flora.leaf)
                    .frame(width: 24)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Report wrong plant")
                        .font(.headline)
                    Text("Let us know this match is wrong.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
            }
            .padding(.top, Flora.Spacing.xs)
            if current.report == .sent {
                HStack(spacing: Flora.Spacing.xs) {
                    Image(systemName: "checkmark.circle.fill")
                        .foregroundStyle(Flora.leaf)
                        .accessibilityHidden(true)
                    Text("Thanks, report sent")
                        .font(.headline)
                }
                .padding(.top, Flora.Spacing.xs)
            } else {
                if current.report == .failed {
                    Text("Couldn't send the report. Check your connection and try again.")
                        .font(.subheadline)
                        .foregroundStyle(Flora.clay)
                }
                keepPhotosRow(current)
                sendButton(current)
            }
        }
        .task {
            for await latest in scan.wrongPlantReport {
                report = latest
            }
        }
    }

    private func keepPhotosRow(_ current: WrongPlantReportState) -> some View {
        let sending = current.report == .sending
        return VStack(alignment: .leading, spacing: 2) {
            Button {
                scan.setKeepPhotos(keepPhotos: !current.keepPhotos)
            } label: {
                HStack(spacing: Flora.Spacing.sm) {
                    Image(systemName: current.keepPhotos ? "checkmark.square.fill" : "square")
                        .font(.title3)
                        .foregroundStyle(Flora.leaf)
                        .accessibilityHidden(true)
                    Text("Also keep my photo to improve plant matching")
                        .font(.body)
                        .foregroundStyle(.primary)
                        .multilineTextAlignment(.leading)
                    Spacer(minLength: 0)
                }
                .frame(minHeight: 44)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .disabled(sending)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Also keep my photo to improve plant matching")
            .accessibilityValue(current.keepPhotos ? "1" : "0")
            .accessibilityAddTraits(.isToggle)
            .accessibilityIdentifier("scan.sheet.keepPhotos")
            Text("Optional. If unticked, your photo isn't kept.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .padding(.leading, 32)
        }
    }

    private func sendButton(_ current: WrongPlantReportState) -> some View {
        let sending = current.report == .sending
        return Button {
            scan.sendWrongPlantReport()
        } label: {
            Text(sending ? "Sending…" : "Send report")
                .font(.headline)
                .frame(maxWidth: .infinity, minHeight: 44)
        }
        .buttonStyle(.bordered)
        .buttonBorderShape(.capsule)
        .controlSize(.large)
        .tint(Flora.leaf)
        .disabled(sending)
        .accessibilityIdentifier("scan.sheet.sendReport")
    }
}

struct CorrectionBanner: View {
    let scan: ScanViewModel

    @State private var report: WrongPlantReportState?
    @State private var shownStatus: ReportStatus?

    var body: some View {
        ZStack(alignment: .bottom) {
            Color.clear
            if let message {
                Text(message)
                    .font(.subheadline.weight(.semibold))
                    .padding(.horizontal, Flora.Spacing.md)
                    .padding(.vertical, Flora.Spacing.xs)
                    .background(.thinMaterial, in: Capsule())
                    .padding(.bottom, Flora.Spacing.md)
                    .transition(.opacity)
            }
        }
        .allowsHitTesting(false)
        .animation(.default, value: shownStatus)
        .task {
            for await latest in scan.wrongPlantReport {
                report = latest
            }
        }
        .task(id: report?.correction) {
            shownStatus = report?.correction
            if shownStatus == .sent || shownStatus == .failed {
                try? await Task.sleep(for: .seconds(4))
                shownStatus = nil
            }
        }
    }

    private var message: String? {
        switch shownStatus {
        case .sent: "Thanks, report sent"
        case .failed: "Couldn't send the report."
        default: nil
        }
    }
}

private struct SheetRow: View {
    let systemImage: String
    let title: String
    let hint: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Flora.Spacing.md) {
                Image(systemName: systemImage)
                    .foregroundStyle(Flora.leaf)
                    .frame(width: 24)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.headline)
                        .foregroundStyle(.primary)
                    Text(hint)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
                    .foregroundStyle(.secondary)
                    .accessibilityHidden(true)
            }
            .padding(.vertical, Flora.Spacing.sm)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

struct CareCardPlaceholderScreen: View {
    let target: CareCardTarget

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
                PlantNames(commonName: target.commonName, latinName: target.latinName)
                if target.basicCareOnly {
                    Text("Basic care only")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(Flora.onClayContainer)
                        .padding(.horizontal, Flora.Spacing.sm)
                        .padding(.vertical, Flora.Spacing.xxs)
                        .background(Flora.clayContainer, in: Capsule())
                        .padding(.top, Flora.Spacing.md)
                }
                Text("Care card coming soon")
                    .foregroundStyle(.secondary)
                    .padding(.top, Flora.Spacing.md)
            }
            .padding(Flora.Spacing.md)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .background(Flora.canvas)
        .navigationBarTitleDisplayMode(.inline)
    }
}

enum ScanText {
    static func band(_ band: ConfidenceBand) -> String {
        switch band {
        case .veryLikely: "Very likely"
        case .probably: "Probably"
        case .notSure: "Not sure"
        }
    }

    static func typicalCaption(_ candidate: DomainScanCandidate) -> String {
        "Typical " + (candidate.commonName?.lowercased() ?? candidate.latinName)
    }

    static func uploadStep(_ status: StepStatus) -> String {
        switch status {
        case .active: "Uploading photos…"
        case .done: "Photos uploaded"
        default: "Uploading photos"
        }
    }

    static func matchesStep(_ status: StepStatus) -> String {
        switch status {
        case .active: "Finding matches…"
        case .done: "Matches found"
        default: "Finding matches"
        }
    }

    static func careStep(_ status: StepStatus) -> String {
        switch status {
        case .active: "Checking care…"
        case .done: "Care checked"
        default: "Checking care"
        }
    }

    static func keptTitle(_ variant: KeptVariant) -> String {
        variant == .unavailable ? "We can't identify plants right now" : "You're offline"
    }

    static func keptMessage(_ variant: KeptVariant) -> String {
        variant == .unavailable
            ? "We'll identify it as soon as we can and let you know."
            : "We'll identify it when you're back and let you know."
    }

    static func savedPhotos(_ count: Int) -> String {
        count == 1 ? "1 photo saved on your phone" : "\(count) photos saved on your phone"
    }

    static func errorTitle(_ reason: ScanError) -> String {
        switch reason {
        case .photoTooLarge: "This photo is too large"
        case .unsupportedPhoto: "We can't read this photo"
        case .unavailableOnDevice: "Scanning isn't available on this device."
        case .failed: "Something went wrong"
        }
    }

    static func errorMessage(_ reason: ScanError) -> String {
        switch reason {
        case .photoTooLarge: "Try a smaller photo."
        case .unsupportedPhoto: "Try a JPEG or PNG photo."
        case .unavailableOnDevice: ""
        case .failed: "Please try again."
        }
    }
}

private struct PlantNames: View {
    let commonName: String?
    let latinName: String

    var body: some View {
        Text(commonName ?? latinName)
            .font(.largeTitle.bold())
            .accessibilityAddTraits(.isHeader)
        if commonName != nil {
            Text(latinName)
                .font(.title3.italic())
                .foregroundStyle(.secondary)
        }
    }
}

private struct BandChip: View {
    let band: ConfidenceBand

    var body: some View {
        Label(ScanText.band(band), systemImage: "checkmark")
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(Flora.onLeafContainer)
            .padding(.horizontal, Flora.Spacing.sm)
            .padding(.vertical, Flora.Spacing.xxs)
            .background(Flora.leafContainer, in: Capsule())
    }
}

private struct CaptionedPhoto<Photo: View>: View {
    let caption: String
    @ViewBuilder let photo: () -> Photo

    var body: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
            photo()
            Text(caption)
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
    }
}

private struct ScanLayout<Content: View, Actions: View>: View {
    @ViewBuilder let content: () -> Content
    @ViewBuilder let actions: () -> Actions

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
                content()
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.vertical, Flora.Spacing.sm)
            .frame(maxWidth: 480)
            .frame(maxWidth: .infinity)
        }
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: Flora.Spacing.sm) {
                actions()
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.bottom, Flora.Spacing.xs)
            .frame(maxWidth: 480)
        }
    }
}

private struct ScanMessageLayout<Actions: View>: View {
    let title: String
    let message: String
    @ViewBuilder let actions: () -> Actions

    var body: some View {
        VStack(spacing: Flora.Spacing.xs) {
            Text(title)
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
            if !message.isEmpty {
                Text(message)
                    .foregroundStyle(.secondary)
            }
        }
        .multilineTextAlignment(.center)
        .padding(.horizontal, Flora.Spacing.md)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: Flora.Spacing.sm) {
                actions()
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.bottom, Flora.Spacing.xs)
            .frame(maxWidth: 480)
        }
    }
}

struct ScanPrimaryButton: View {
    let title: String
    var systemImage: String?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Flora.Spacing.xs) {
                if let systemImage {
                    Image(systemName: systemImage)
                        .accessibilityHidden(true)
                }
                Text(title)
            }
            .font(.headline)
            .frame(maxWidth: .infinity, minHeight: 44)
        }
        .controlSize(.large)
        .floraProminentButton(tint: Flora.leaf)
    }
}

private struct ScanSecondaryButton: View {
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.headline)
                .frame(maxWidth: .infinity, minHeight: 44)
        }
        .buttonStyle(.bordered)
        .buttonBorderShape(.capsule)
        .controlSize(.large)
        .tint(Flora.leaf)
    }
}
