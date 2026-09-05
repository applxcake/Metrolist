/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

import SwiftUI
import AVFoundation

#if canImport(Shared)
import Shared
#endif

@main
struct MetrolistApp: App {
    init() {
        configureAppAudioSession()
        #if canImport(Shared)
        MetrolistPlatform.shared.initialize()
        #endif
    }

    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea()
                .preferredColorScheme(.dark)
        }
    }

    private func configureAppAudioSession() {
        do {
            let audioSession = AVAudioSession.sharedInstance()
            try audioSession.setCategory(.playback, mode: .default, options: [.allowAirPlay, .allowBluetoothHFP])
            try audioSession.setActive(true)
        } catch {
            print("Audio session configuration error: \(error.localizedDescription)")
        }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        #if canImport(Shared)
        return MainViewControllerKt.MainViewController()
        #else
        let viewController = UIViewController()
        let label = UILabel()
        label.text = "Metrolist Compose Multiplatform"
        label.textAlignment = .center
        label.textColor = .white
        label.frame = viewController.view.bounds
        label.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        viewController.view.addSubview(label)
        return viewController
        #endif
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
