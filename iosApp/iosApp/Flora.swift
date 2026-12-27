import SwiftUI

enum Flora {
    static let leaf = Color("Leaf")
    static let leafContainer = Color("LeafContainer")
    static let onLeafContainer = Color("OnLeafContainer")
    static let rain = Color("Rain")
    static let onRain = Color("OnRain")
    static let clay = Color("Clay")
    static let clayContainer = Color("ClayContainer")
    static let onClayContainer = Color("OnClayContainer")
    static let canvas = Color("Canvas")
    static let card = Color("Card")
    static let track = Color("Track")
    static let onSurfaceVariant = Color("OnSurfaceVariant")

    enum Spacing {
        static let xxs: CGFloat = 4
        static let xs: CGFloat = 8
        static let sm: CGFloat = 12
        static let md: CGFloat = 16
        static let lg: CGFloat = 24
    }

    enum Radius {
        static let tile: CGFloat = 16
        static let healthCard: CGFloat = 28
    }
}

extension View {
    @ViewBuilder
    func floraGlassCapsule(tint: Color? = nil) -> some View {
        if #available(iOS 26, *) {
            glassEffect(tint.map { Glass.regular.tint($0) } ?? .regular, in: Capsule())
        } else {
            background(.thinMaterial, in: Capsule())
                .overlay(Capsule().fill(tint ?? .clear).allowsHitTesting(false))
        }
    }

    @ViewBuilder
    func floraProminentButton(tint: Color) -> some View {
        if #available(iOS 26, *) {
            buttonStyle(.glassProminent)
                .tint(tint)
        } else {
            buttonStyle(.borderedProminent)
                .buttonBorderShape(.capsule)
                .tint(tint)
        }
    }
}
