import SwiftUI
import UIKit

struct BackSwipe: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> BackSwipeController {
        BackSwipeController()
    }

    func updateUIViewController(_ controller: BackSwipeController, context: Context) {}
}

final class BackSwipeController: UIViewController, UIGestureRecognizerDelegate {
    private weak var recognizer: UIGestureRecognizer?
    private weak var previousDelegate: UIGestureRecognizerDelegate?

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        let popGesture = navigationController?.interactivePopGestureRecognizer
        if let popGesture, popGesture.delegate !== self {
            previousDelegate = popGesture.delegate
            popGesture.delegate = self
            popGesture.isEnabled = true
            recognizer = popGesture
        }
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        if let recognizer, recognizer.delegate === self {
            recognizer.delegate = previousDelegate
        }
        recognizer = nil
    }

    func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
        (navigationController?.viewControllers.count ?? 0) > 1
    }
}

extension View {
    func keepsBackSwipe() -> some View {
        background(BackSwipe().frame(width: 0, height: 0).accessibilityHidden(true))
    }
}
