import Shared
import SwiftUI

extension EnvironmentValues {
    @Entry var plantPlaceFactory: (String) -> PlantPlaceViewModel = {
        SharedEntryPointKt.createPlantPlaceViewModel(plantId: $0)
    }
}

struct PlantToPlace: Identifiable {
    let id: String
    let savedName: String
    let commonName: String?
}

struct PlantPlaceScreen: View {
    let plant: PlantToPlace
    let onFinished: () -> Void

    @Environment(\.plantPlaceFactory) private var factory
    @Environment(\.careCardAnnounce) private var announce
    @StateObject private var owner = IosViewModelStoreOwner()
    @State private var state: PlantPlaceState?

    var body: some View {
        PlantPlaceQuestions(
            commonName: plant.commonName,
            state: state ?? viewModel.state.value,
            viewModel: viewModel
        )
        .tint(Flora.leaf)
        .task {
            for await latest in viewModel.state {
                let previous = state
                state = latest
                if latest.failed && previous?.failed != true {
                    announce(PlantPlaceQuestions.failure)
                }
                if latest.finished && previous?.finished != true {
                    onFinished()
                }
            }
        }
    }

    private var viewModel: PlantPlaceViewModel {
        owner.viewModel(key: "plantPlace") { factory(plant.id) }
    }
}

private struct PlantPlaceQuestions: View {
    static let failure = "Couldn't save your answers. Check that your phone has free space and try again."

    private static let count = PlantPlaceQuestion.allCases.count

    let commonName: String?
    let state: PlantPlaceState
    let viewModel: PlantPlaceViewModel

    @AccessibilityFocusState private var titleFocused: Bool

    var body: some View {
        VStack(spacing: 0) {
            topBar
            ScrollView {
                VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
                    progress
                    Text(title)
                        .font(.title2.bold())
                        .accessibilityAddTraits(.isHeader)
                        .accessibilityFocused($titleFocused)
                        .accessibilityIdentifier("plantPlace.title")
                        .padding(.top, Flora.Spacing.xs)
                    question
                }
                .padding(.horizontal, Flora.Spacing.md)
                .padding(.bottom, Flora.Spacing.md)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .id(number)
            footer
        }
        .background(Flora.canvas)
        .onChange(of: number) { titleFocused = true }
    }

    private var number: Int {
        Int(state.question.ordinal) + 1
    }

    private var title: LocalizedStringKey {
        switch state.question {
        case .window: "Where's the nearest window?"
        case .warmth: "How warm is the room?"
        case .drainage: "Does the pot have a hole in the bottom?"
        case .home: "Who lives with your plants?"
        }
    }

    private var topBar: some View {
        HStack {
            Button {
                viewModel.back()
            } label: {
                Image(systemName: number == 1 ? "xmark" : "chevron.backward")
                    .font(.title3.weight(.semibold))
                    .frame(minWidth: 44, minHeight: 44, alignment: .leading)
                    .contentShape(Rectangle())
            }
            .foregroundStyle(.primary)
            .accessibilityLabel(number == 1 ? "Close" : "Back")
            .accessibilityIdentifier("plantPlace.back")
            Spacer()
            Button {
                viewModel.skip()
            } label: {
                Text("Skip")
                    .font(.headline)
                    .frame(minWidth: 44, minHeight: 44, alignment: .trailing)
                    .contentShape(Rectangle())
            }
            .foregroundStyle(Flora.leaf)
            .accessibilityIdentifier("plantPlace.skip")
        }
        .buttonStyle(.plain)
        .disabled(state.saving)
        .padding(.horizontal, Flora.Spacing.md)
    }

    private var progress: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
            Text("Where it lives · \(number) of \(Self.count)")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(Flora.onSurfaceVariant)
                .accessibilityIdentifier("plantPlace.progress")
            HStack(spacing: Flora.Spacing.xxs) {
                ForEach(1...Self.count, id: \.self) { step in
                    Capsule()
                        .fill(step <= number ? Flora.leaf : Flora.track)
                        .frame(height: 4)
                }
            }
            .accessibilityHidden(true)
        }
    }

    @ViewBuilder
    private var question: some View {
        switch state.question {
        case .window: WindowQuestion(commonName: commonName, answers: state.answers, viewModel: viewModel)
        case .warmth: WarmthQuestion(answers: state.answers, viewModel: viewModel)
        case .drainage: DrainageQuestion(answers: state.answers, viewModel: viewModel)
        case .home: HomeQuestion(home: state.answers.home, viewModel: viewModel)
        }
    }

    private var footer: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.sm) {
            if state.failed {
                Text(Self.failure)
                    .font(.subheadline)
                    .foregroundStyle(.red)
                    .accessibilityIdentifier("plantPlace.failed")
            }
            PrimaryActionButton(title: state.saving ? "Saving…" : number == Self.count ? "Make my plan" : "Next") {
                viewModel.next()
            }
            .disabled(state.saving)
            .accessibilityIdentifier("plantPlace.next")
        }
        .padding(.horizontal, Flora.Spacing.md)
        .padding(.top, Flora.Spacing.xs)
        .padding(.bottom, Flora.Spacing.xxs)
    }
}

private struct WindowQuestion: View {
    let commonName: String?
    let answers: DomainPlantPlace
    let viewModel: PlantPlaceViewModel

    var body: some View {
        QuestionHelp("Pick the way it faces. It tells us how much sun your \(commonName ?? "plant") gets.")
        Text("Tip: morning sun means east, evening sun means west.")
            .font(.subheadline)
            .foregroundStyle(Flora.onSurfaceVariant)
        VStack(spacing: Flora.Spacing.xs) {
            PictureCards(columns: 2, options: [
                window(.north, "PlaceNorth", "North", "Never direct sun"),
                window(.east, "PlaceEast", "East", "Morning sun"),
                window(.south, "PlaceSouth", "South", "Sun most of the day"),
                window(.west, "PlaceWest", "West", "Afternoon and evening sun"),
            ])
            AnswerRow(picture: "PlaceNotSure", name: "Not sure", selected: answers.window == .notSure) {
                viewModel.chooseWindow(window: .notSure)
            }
        }
        .padding(.top, Flora.Spacing.xs)
        Text("How far is it from the window?")
            .font(.headline)
            .accessibilityAddTraits(.isHeader)
            .padding(.top, Flora.Spacing.md)
        PictureCards(columns: 3, options: [
            distance(.onTheSill, "PlaceOnTheSill", "On the sill"),
            distance(.oneToTwoMetres, "PlaceNearWindow", "1–2 m"),
            distance(.further, "PlaceFarFromWindow", "Further"),
        ])
    }

    private func window(
        _ window: DomainWindowDirection,
        _ picture: String,
        _ name: String,
        _ detail: String
    ) -> PlaceOption {
        PlaceOption(picture: picture, name: name, detail: detail, selected: answers.window == window) {
            viewModel.chooseWindow(window: window)
        }
    }

    private func distance(_ distance: DomainWindowDistance, _ picture: String, _ name: String) -> PlaceOption {
        PlaceOption(picture: picture, name: name, selected: answers.distance == distance) {
            viewModel.chooseDistance(distance: distance)
        }
    }
}

private struct WarmthQuestion: View {
    let answers: DomainPlantPlace
    let viewModel: PlantPlaceViewModel

    var body: some View {
        QuestionHelp("Think of your living room on most days.")
        VStack(spacing: Flora.Spacing.xs) {
            PictureRow(option: warmth(.cool, "PlaceCool", "Cool", "You often want a jumper"))
            PictureRow(option: warmth(.comfortable, "PlaceComfortable", "Comfortable", "Normal indoor warmth"))
            PictureRow(option: warmth(.warm, "PlaceWarm", "Warm", "Feels warm most of the day"))
        }
        .padding(.top, Flora.Spacing.xs)
        Toggle(isOn: nearHeater) {
            HStack(spacing: Flora.Spacing.sm) {
                PlacePicture(name: "PlaceHeater")
                    .frame(width: 24, height: 24)
                VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                    Text("Near a radiator or heater")
                        .font(.headline)
                    Text("Heat dries the soil and the air faster.")
                        .font(.subheadline)
                        .foregroundStyle(Flora.onSurfaceVariant)
                }
            }
        }
        .tint(Flora.leaf)
        .padding(Flora.Spacing.md)
        .background(Flora.card, in: PlaceShape.card)
        .padding(.top, Flora.Spacing.md)
        .accessibilityIdentifier("plantPlace.heater")
    }

    private var nearHeater: Binding<Bool> {
        Binding(
            get: { answers.nearHeater?.boolValue == true },
            set: { viewModel.setNearHeater(near: $0) }
        )
    }

    private func warmth(
        _ warmth: DomainRoomWarmth,
        _ picture: String,
        _ name: String,
        _ detail: String
    ) -> PlaceOption {
        PlaceOption(picture: picture, name: name, detail: detail, selected: answers.warmth == warmth) {
            viewModel.chooseWarmth(warmth: warmth)
        }
    }
}

private struct DrainageQuestion: View {
    let answers: DomainPlantPlace
    let viewModel: PlantPlaceViewModel

    var body: some View {
        QuestionHelp("Lift it and look underneath. Water needs a way out, or the roots rot.")
        PlacePicture(name: "PlacePotFromBelow")
            .foregroundStyle(Flora.onSurfaceVariant)
            .frame(width: 72, height: 72)
            .frame(maxWidth: .infinity, minHeight: 120)
            .background(Flora.track.opacity(0.5), in: PlaceShape.card)
            .padding(.top, Flora.Spacing.xs)
        VStack(spacing: Flora.Spacing.xs) {
            hole(.yes, "Yes, it has a hole")
            hole(.no, "No hole")
            hole(.notSure, "Not sure")
        }
        .padding(.top, Flora.Spacing.xs)
        PlaceNote("A plastic pot inside a nicer one? The inner pot usually has holes. "
            + "Tip out any water that collects in the outer one.")
            .padding(Flora.Spacing.xs)
    }

    private func hole(_ hole: DomainDrainageHole, _ name: String) -> some View {
        AnswerRow(name: name, selected: answers.drainageHole == hole) {
            viewModel.chooseDrainageHole(hole: hole)
        }
    }
}

private struct HomeQuestion: View {
    let home: DomainPlantHome?
    let viewModel: PlantPlaceViewModel

    var body: some View {
        QuestionHelp("Pick all that apply. We use it to warn you about plants that are toxic if chewed.")
        HomeCards(options: [
            PlaceOption(picture: "PlaceCat", name: "Cats", selected: home?.cats == true) {
                viewModel.toggleCats()
            },
            PlaceOption(picture: "PlaceDog", name: "Dogs", selected: home?.dogs == true) {
                viewModel.toggleDogs()
            },
            PlaceOption(picture: "PlaceChild", name: "Children", selected: home?.children == true) {
                viewModel.toggleChildren()
            },
            PlaceOption(picture: "PlaceNobody", name: "None of these", selected: nobody) {
                viewModel.chooseNobodyAtHome()
            },
        ])
        .padding(.top, Flora.Spacing.xs)
        PlaceNote(
            "Saved in Settings for all your plants, so we only ask once. You can change it any time.",
            picture: "PlaceSettings"
        )
            .padding(Flora.Spacing.sm)
            .background(Flora.track.opacity(0.5), in: PlaceShape.card)
            .padding(.top, Flora.Spacing.xs)
    }

    private var nobody: Bool {
        home.map { !$0.cats && !$0.dogs && !$0.children } ?? false
    }
}

private struct QuestionHelp: View {
    let text: LocalizedStringKey

    init(_ text: LocalizedStringKey) {
        self.text = text
    }

    var body: some View {
        Text(text)
            .foregroundStyle(Flora.onSurfaceVariant)
    }
}
