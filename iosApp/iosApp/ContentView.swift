import SwiftUI
import UIKit
import Shared

private enum AppBuildInfo {
    static var version: String {
        let shortVersion = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "0.0.0"
        let buildNumber = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "0"
        return "\(shortVersion) (\(buildNumber))"
    }

    static var commitSha: String {
        let raw = Bundle.main.infoDictionary?["AppCommitSha"] as? String ?? "local"
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? "local" : trimmed
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        #if DEBUG
        return DebugMainViewControllerKt.DebugMainViewController(
            appVersion: AppBuildInfo.version,
            commitSha: AppBuildInfo.commitSha
        )
        #else
        return MainViewControllerKt.MainViewController()
        #endif
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea(.all)
    }
}
