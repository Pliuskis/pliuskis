import Shared
import XCTest

final class Story6ScanSwiftTests: XCTestCase {
    @MainActor
    func testStory6_scanViewModelFromFactoryAcceptsPhotosFromDataAndEndsInAState() throws {
        let settings = MqttSettings(clientId: "story6swift", host: "localhost", port: 1883, tlsMode: TlsMode.none)
        try SharedEntryPointKt.doInitShared(settings: settings, transport: NoScanBrokerTransport())

        let viewModel = SharedEntryPointKt.createScanViewModel()
        XCTAssertTrue(viewModel.state.value is ScanStateCapturing, "A new scan ViewModel starts Capturing")

        let photo = Data([0xFF, 0xD8, 0xFF, 0xE0])
        viewModel.scan(photos: [photo.toKotlinByteArray()])

        let deadline = Date().addingTimeInterval(30)
        while isInProgress(viewModel.state.value), Date() < deadline {
            RunLoop.main.run(until: Date().addingTimeInterval(0.1))
        }
        let settled = viewModel.state.value
        XCTAssertTrue(
            settled is ScanStateQueuedOffline || settled is ScanStateError,
            "Without a reachable scan API the scan ends offline or in an error, not \(String(describing: settled))"
        )
    }

    private func isInProgress(_ state: ScanState) -> Bool {
        state is ScanStateCapturing || state is ScanStateUploading || state is ScanStateAnalysing
    }
}

private extension Data {
    func toKotlinByteArray() -> KotlinByteArray {
        let bytes = KotlinByteArray(size: Int32(count))
        for (index, byte) in enumerated() {
            bytes.set(index: Int32(index), value: Int8(bitPattern: byte))
        }
        return bytes
    }
}

private final class NoScanBrokerTransport: NSObject, MqttTransport {
    var listener: MqttTransportListener?

    func connect(host: String, port: Int32, clientId: String) {
        listener?.onDisconnected()
    }

    func disconnect() {}
    func subscribe(topicFilter: String) {}

    func unsubscribe(topicFilter: String) {}

    func publish(topic: String, payload: Data) -> Int32 { -1 }
}
