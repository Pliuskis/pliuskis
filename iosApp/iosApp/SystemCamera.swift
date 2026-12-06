import AVFoundation
import Shared
import SwiftUI
import UIKit

final class SystemCamera: NSObject, CameraSource, @unchecked Sendable {
    private static let portraitAngle: CGFloat = 90

    private let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back)
    private let output = AVCapturePhotoOutput()
    private let queue = DispatchQueue(label: "lt.setkus.pliuskis.camera")
    private let captureSession = AVCaptureSession()
    private var configured = false
    private var inFlight: [Int64: PhotoCaptureDelegate] = [:]

    var isAvailable: Bool {
        device != nil && AVCaptureDevice.authorizationStatus(for: .video) == .authorized
    }

    var hasFlash: Bool {
        device?.hasFlash ?? false
    }

    var session: AVCaptureSession? {
        isAvailable ? captureSession : nil
    }

    func start() async {
        let available = isAvailable
        await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
            queue.async { [self] in
                if available {
                    configureIfNeeded()
                    if !captureSession.isRunning {
                        captureSession.startRunning()
                    }
                }
                continuation.resume()
            }
        }
    }

    func stop() {
        queue.async { [captureSession] in
            if captureSession.isRunning {
                captureSession.stopRunning()
            }
        }
    }

    func capture(flash: FlashMode) async -> Data? {
        await withCheckedContinuation { (continuation: CheckedContinuation<Data?, Never>) in
            queue.async { [self] in
                let connection = output.connection(with: .video)
                if let connection, connection.isEnabled, connection.isActive {
                    if connection.isVideoRotationAngleSupported(Self.portraitAngle) {
                        connection.videoRotationAngle = Self.portraitAngle
                    }
                    let settings = AVCapturePhotoSettings()
                    let mode: AVCaptureDevice.FlashMode = flash == .on ? .on : .off
                    if output.supportedFlashModes.contains(mode) {
                        settings.flashMode = mode
                    }
                    let id = settings.uniqueID
                    let delegate = PhotoCaptureDelegate { [weak self] data in
                        self?.queue.async { self?.inFlight[id] = nil }
                        continuation.resume(returning: data)
                    }
                    inFlight[id] = delegate
                    output.capturePhoto(with: settings, delegate: delegate)
                } else {
                    continuation.resume(returning: nil)
                }
            }
        }
    }

    private func configureIfNeeded() {
        if !configured, let device, let input = try? AVCaptureDeviceInput(device: device) {
            captureSession.beginConfiguration()
            captureSession.sessionPreset = .photo
            if captureSession.canAddInput(input) {
                captureSession.addInput(input)
            }
            if captureSession.canAddOutput(output) {
                captureSession.addOutput(output)
            }
            captureSession.commitConfiguration()
            configured = true
        }
    }
}

private final class PhotoCaptureDelegate: NSObject, AVCapturePhotoCaptureDelegate {
    private let completion: (Data?) -> Void
    private var photo: Data?
    private var finished = false

    init(completion: @escaping (Data?) -> Void) {
        self.completion = completion
    }

    func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        self.photo = error == nil ? photo.fileDataRepresentation() : nil
    }

    func photoOutput(
        _ output: AVCapturePhotoOutput,
        didFinishCaptureFor resolvedSettings: AVCaptureResolvedPhotoSettings,
        error: Error?
    ) {
        if !finished {
            finished = true
            completion(error == nil ? photo : nil)
        }
    }
}

struct CameraPreview: UIViewRepresentable {
    let session: AVCaptureSession

    func makeUIView(context: Context) -> CameraPreviewView {
        let view = CameraPreviewView()
        view.previewLayer?.session = session
        view.previewLayer?.videoGravity = .resizeAspectFill
        return view
    }

    func updateUIView(_ view: CameraPreviewView, context: Context) {
        view.previewLayer?.session = session
    }
}

final class CameraPreviewView: UIView {
    override class var layerClass: AnyClass {
        AVCaptureVideoPreviewLayer.self
    }

    var previewLayer: AVCaptureVideoPreviewLayer? {
        layer as? AVCaptureVideoPreviewLayer
    }
}
