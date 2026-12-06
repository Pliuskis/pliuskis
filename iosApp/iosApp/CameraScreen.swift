import PhotosUI
import Shared
import SwiftUI

enum CameraWords {
    static func hint(_ guide: GuideMode) -> String {
        guide == .leaf ? "Fill the frame with one leaf" : "Fit the whole plant in the frame"
    }

    static func counter(_ count: Int, capacity: Int) -> String {
        "\(count) of \(capacity) photos"
    }

    static func identify(_ count: Int) -> String {
        switch count {
        case 0: "Identify"
        case 1: "Identify (1 photo)"
        default: "Identify (\(count) photos)"
        }
    }

    static func flash(_ mode: FlashMode) -> String {
        mode == .on ? "Flash on" : "Flash off"
    }
}

struct CameraScreen: View {
    let gallery: CameraGallery
    let startingPhoto: PhotosPickerItem?
    let onClose: () -> Void
    let onIdentify: ([Data]) -> Void

    @StateObject private var model: CameraModel
    @State private var capturing = false
    @State private var pickingPhoto = false
    @State private var picked: PhotosPickerItem?
    @State private var startingPhotoLoaded = false

    init(
        camera: @escaping @autoclosure () -> CameraSource,
        viewModel: @escaping @autoclosure () -> CameraViewModel = CameraEntryPointKt.createCameraViewModel(),
        gallery: CameraGallery = .system,
        startingPhoto: PhotosPickerItem? = nil,
        onClose: @escaping () -> Void,
        onIdentify: @escaping ([Data]) -> Void
    ) {
        _model = StateObject(wrappedValue: CameraModel(viewModel: viewModel(), camera: camera()))
        self.gallery = gallery
        self.startingPhoto = startingPhoto
        self.onClose = onClose
        self.onIdentify = onIdentify
    }

    var body: some View {
        let state = model.state
        VStack(spacing: 0) {
            viewfinder(state)
            controls(state)
        }
        .background(CameraColors.background.ignoresSafeArea())
        .environment(\.colorScheme, .dark)
        .toolbar(.hidden, for: .navigationBar)
        .keepsBackSwipe()
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("camera.screen")
        .task { await model.observe() }
        .task { await model.camera.start() }
        .task { await loadStartingPhoto() }
        .onDisappear { model.camera.stop() }
        .photosPicker(isPresented: $pickingPhoto, selection: $picked, matching: .images)
        .onChange(of: picked) { _, item in
            if let item {
                picked = nil
                Task { await model.addGalleryPhoto(try? await item.loadTransferable(type: Data.self)) }
            }
        }
        .sheet(isPresented: tipsShown) {
            CameraTipsSheet(onTryAgain: { model.dismissTips() })
        }
    }

    private var tipsShown: Binding<Bool> {
        Binding(
            get: { model.state.tipsVisible },
            set: { shown in
                if !shown {
                    model.dismissTips()
                }
            }
        )
    }

    private func viewfinder(_ state: CameraUiState) -> some View {
        ZStack {
            preview
            GuideFrame(guide: state.guide)
                .stroke(.white, style: StrokeStyle(lineWidth: 3, lineCap: .square))
                .padding(.horizontal, Flora.Spacing.lg)
                .padding(.top, 96)
                .padding(.bottom, 72)
                .accessibilityHidden(true)
            VStack(spacing: Flora.Spacing.sm) {
                topBar(state)
                Text(CameraWords.hint(state.guide))
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(.white)
                    .padding(.horizontal, Flora.Spacing.sm)
                    .padding(.vertical, Flora.Spacing.xxs + 2)
                    .background(.black.opacity(0.55), in: Capsule())
                    .accessibilityIdentifier("camera.hint")
                Spacer()
                guideSwitch(state.guide)
                    .padding(.bottom, Flora.Spacing.sm)
            }
            .padding(.horizontal, Flora.Spacing.md)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .clipped()
    }

    @ViewBuilder
    private var preview: some View {
        if model.cameraAvailable, let session = model.camera.session {
            CameraPreview(session: session)
                .accessibilityHidden(true)
        } else if model.cameraAvailable {
            CameraColors.viewfinder
        } else {
            CameraColors.viewfinder
                .overlay {
                    VStack(spacing: Flora.Spacing.xs) {
                        Image(systemName: "video.slash")
                            .font(.system(size: 36))
                            .accessibilityHidden(true)
                        Text("The camera is off")
                            .font(.headline)
                        Text("You can still choose photos from your gallery.")
                            .font(.subheadline)
                            .foregroundStyle(.white.opacity(0.75))
                    }
                    .foregroundStyle(.white)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, Flora.Spacing.lg)
                }
        }
    }

    private func topBar(_ state: CameraUiState) -> some View {
        HStack {
            RoundIconButton(systemImage: "xmark", label: "Close camera", action: onClose)
                .accessibilityIdentifier("camera.close")
            Spacer()
            if model.showsFlash {
                RoundIconButton(
                    systemImage: state.flash == .on ? "bolt.fill" : "bolt.slash",
                    label: CameraWords.flash(state.flash),
                    action: { model.toggleFlash() }
                )
                .accessibilityIdentifier("camera.flash")
            }
        }
        .padding(.top, Flora.Spacing.xs)
    }

    private func guideSwitch(_ guide: GuideMode) -> some View {
        HStack(spacing: Flora.Spacing.xxs) {
            GuideOption(title: "Whole plant", selected: guide == .wholePlant) { model.selectGuide(.wholePlant) }
                .accessibilityIdentifier("camera.guide.wholePlant")
            GuideOption(title: "Leaf", selected: guide == .leaf) { model.selectGuide(.leaf) }
                .accessibilityIdentifier("camera.guide.leaf")
        }
        .padding(Flora.Spacing.xxs)
        .background(.black.opacity(0.55), in: Capsule())
    }

    private func controls(_ state: CameraUiState) -> some View {
        let count = state.photos.count
        let capacity = Int(state.capacity)
        return VStack(spacing: Flora.Spacing.md) {
            HStack(spacing: Flora.Spacing.sm) {
                ForEach(0..<capacity, id: \.self) { index in
                    thumbnailSlot(index: index)
                }
                Text(CameraWords.counter(count, capacity: capacity))
                    .font(.subheadline)
                    .foregroundStyle(.white.opacity(0.75))
                    .accessibilityIdentifier("camera.counter")
                Spacer(minLength: 0)
            }
            ZStack {
                HStack {
                    RoundIconButton(systemImage: "photo", label: "Choose from gallery", action: chooseFromGallery)
                        .disabled(!state.canAddPhoto)
                        .accessibilityIdentifier("camera.gallery")
                    Spacer()
                }
                if model.cameraAvailable {
                    Button(action: takePhoto) {
                        Circle()
                            .fill(.white)
                            .padding(6)
                            .overlay(Circle().stroke(.white, lineWidth: 4))
                            .frame(width: 72, height: 72)
                            .opacity(state.canAddPhoto ? 1 : 0.4)
                    }
                    .buttonStyle(.plain)
                    .disabled(!state.canAddPhoto || capturing)
                    .accessibilityLabel("Take photo")
                    .accessibilityIdentifier("camera.shutter")
                }
            }
            .frame(minHeight: 72)
            Button(action: identify) {
                Text(CameraWords.identify(count))
                    .font(.headline)
                    .frame(maxWidth: .infinity, minHeight: 44)
            }
            .controlSize(.large)
            .floraProminentButton(tint: Flora.leaf)
            .environment(\.colorScheme, .light)
            .disabled(!state.canIdentify)
            .accessibilityIdentifier("camera.identify")
        }
        .padding(.horizontal, Flora.Spacing.md)
        .padding(.top, Flora.Spacing.md)
        .padding(.bottom, Flora.Spacing.xs)
        .background(CameraColors.tray)
    }

    @ViewBuilder
    private func thumbnailSlot(index: Int) -> some View {
        let shape = RoundedRectangle(cornerRadius: 10, style: .continuous)
        if index < model.thumbnails.count {
            Image(uiImage: model.thumbnails[index])
                .resizable()
                .scaledToFill()
                .frame(width: 56, height: 56)
                .clipShape(shape)
                .accessibilityHidden(true)
                .overlay(alignment: .topTrailing) {
                    Button { model.removePhoto(position: index + 1) } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.title3)
                            .symbolRenderingMode(.palette)
                            .foregroundStyle(.black, .white)
                    }
                    .buttonStyle(.plain)
                    .offset(x: 8, y: -8)
                    .accessibilityLabel("Remove photo \(index + 1)")
                    .accessibilityIdentifier("camera.remove.\(index + 1)")
                }
        } else {
            shape
                .stroke(.white.opacity(0.35), style: StrokeStyle(lineWidth: 1, dash: [4, 3]))
                .frame(width: 56, height: 56)
                .accessibilityHidden(true)
        }
    }

    private func takePhoto() {
        capturing = true
        Task {
            await model.takePhoto()
            capturing = false
        }
    }

    private func chooseFromGallery() {
        if let pick = gallery.pick {
            Task { await model.addGalleryPhoto(await pick()) }
        } else {
            pickingPhoto = true
        }
    }

    private func identify() {
        model.identify(onIdentify: onIdentify)
    }

    private func loadStartingPhoto() async {
        if !startingPhotoLoaded, let startingPhoto {
            startingPhotoLoaded = true
            await model.addGalleryPhoto(try? await startingPhoto.loadTransferable(type: Data.self))
        }
    }
}

private enum CameraColors {
    static let background = Color(red: 0.11, green: 0.12, blue: 0.11)
    static let viewfinder = Color(red: 0.27, green: 0.30, blue: 0.27)
    static let tray = Color(red: 0.11, green: 0.12, blue: 0.11)
}

private struct GuideFrame: Shape {
    let guide: GuideMode

    func path(in rect: CGRect) -> Path {
        let frame = guide == .leaf ? Self.square(in: rect) : rect
        let arm = min(frame.width, frame.height) * 0.14
        var path = Path()
        for corner in [
            (frame.minX, frame.minY, 1.0, 1.0),
            (frame.maxX, frame.minY, -1.0, 1.0),
            (frame.minX, frame.maxY, 1.0, -1.0),
            (frame.maxX, frame.maxY, -1.0, -1.0),
        ] {
            path.move(to: CGPoint(x: corner.0, y: corner.1 + arm * corner.3))
            path.addLine(to: CGPoint(x: corner.0, y: corner.1))
            path.addLine(to: CGPoint(x: corner.0 + arm * corner.2, y: corner.1))
        }
        return path
    }

    private static func square(in rect: CGRect) -> CGRect {
        let side = min(rect.width, rect.height) * 0.7
        return CGRect(x: rect.midX - side / 2, y: rect.midY - side / 2, width: side, height: side)
    }
}

private struct GuideOption: View {
    let title: LocalizedStringKey
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(selected ? .black : .white)
                .padding(.horizontal, Flora.Spacing.md)
                .frame(minHeight: 36)
                .background(selected ? Color.white : Color.clear, in: Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

private struct RoundIconButton: View {
    let systemImage: String
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.system(size: 18, weight: .semibold))
                .foregroundStyle(.white)
                .frame(width: 44, height: 44)
                .background(.black.opacity(0.55), in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

struct CameraTipsSheet: View {
    let onTryAgain: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.md) {
                Text("Tips for a clearer photo")
                    .font(.title2.bold())
                    .accessibilityAddTraits(.isHeader)
                Text("We couldn't find a plant in your last 2 photos. These help most:")
                    .foregroundStyle(.secondary)
                TipRow(
                    systemImage: "sun.max",
                    title: "More light",
                    detail: "Near a window in daylight, without the flash."
                )
                TipRow(
                    systemImage: "arrow.up.left.and.arrow.down.right",
                    title: "Step closer",
                    detail: "Fill the frame with your plant so its leaves are sharp."
                )
                TipRow(
                    systemImage: "leaf",
                    title: "One plant per photo",
                    detail: "Move other plants out of the shot."
                )
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.top, Flora.Spacing.lg)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .safeAreaInset(edge: .bottom) {
            Button(action: onTryAgain) {
                Text("Try again")
                    .font(.headline)
                    .frame(maxWidth: .infinity, minHeight: 44)
            }
            .controlSize(.large)
            .floraProminentButton(tint: Flora.leaf)
            .accessibilityIdentifier("cameraTips.tryAgain")
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.bottom, Flora.Spacing.xs)
        }
        .background(Flora.canvas)
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("cameraTips.sheet")
    }
}

private struct TipRow: View {
    let systemImage: String
    let title: LocalizedStringKey
    let detail: LocalizedStringKey

    var body: some View {
        HStack(alignment: .top, spacing: Flora.Spacing.sm) {
            Image(systemName: systemImage)
                .foregroundStyle(Flora.onLeafContainer)
                .frame(width: 40, height: 40)
                .background(Flora.leafContainer, in: Circle())
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                Text(title)
                    .font(.headline)
                Text(detail)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            Spacer(minLength: 0)
        }
    }
}

struct IdentifyPlaceholderScreen: View {
    let onBack: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.lg) {
            Button(action: onBack) {
                Label("Back", systemImage: "chevron.left")
                    .font(.body.weight(.semibold))
                    .frame(minHeight: 44)
            }
            .tint(Flora.leaf)
            .accessibilityIdentifier("identifyPlaceholder.back")
            Spacer()
            VStack(spacing: Flora.Spacing.xs) {
                Text("Coming soon")
                    .font(.title2.bold())
                    .accessibilityAddTraits(.isHeader)
                Text("Pliuškis will name your plant here.")
                    .foregroundStyle(.secondary)
            }
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity)
            Spacer()
        }
        .padding(.horizontal, Flora.Spacing.md)
        .padding(.vertical, Flora.Spacing.xs)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Flora.canvas)
        .toolbar(.hidden, for: .navigationBar)
        .keepsBackSwipe()
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("identifyPlaceholder.screen")
    }
}
