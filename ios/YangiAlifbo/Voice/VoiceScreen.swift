#if VOICE
import SwiftUI

/// "Ovozli yozish (Beta)": one big button for the background session, and the model's download. Reached from
/// the settings list; the keyboard's 🎤 key shows the same screen with the session starting.
struct VoiceScreen: View {

    /// The keyboard opened the app: start the session and say "go back".
    var fromKeyboard = false

    @ObservedObject private var model = VoiceModelStore.shared
    @ObservedObject private var session = WarmSession.shared
    @ObservedObject private var router = VoiceRouter.shared
    @Environment(\.scenePhase) private var scenePhase
    @State private var confirmsDownload = false
    @State private var minutes = WarmSession.timeoutMinutes
    /// A start the keyboard asked for and that has not happened yet. Cleared once it has, so that coming back
    /// to the app does not reopen a microphone the person turned off.
    @State private var startPending = false

    var body: some View {
        List {
            if model.state == .ready {
                if fromKeyboard && isOpen { readyBanner }
                heroSection
                modelSection
                creditSection
                #if DEBUG
                VoiceTestSection()
                #endif
            } else {
                modelSection
                creditSection
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle("voice.title")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .principal) {
                HStack(spacing: 6) {
                    Text("voice.title").font(.headline).lineLimit(1).minimumScaleFactor(0.8)
                    if session.isOn { SessionBadge() }
                }
            }
        }
        .onAppear { if fromKeyboard { requestStart() } }
        .onChange(of: router.requestID) { _ in if fromKeyboard { requestStart() } }
        // A cold start may ask for the microphone before the app is in front.
        .onChange(of: scenePhase) { phase in if phase == .active { startIfPending() } }
        .onChange(of: model.state) { _ in startIfPending() }
        .onChange(of: session.phase) { phase in if phase != .off && phase != .starting { startPending = false } }
        .alert("voice.download.confirm.title", isPresented: $confirmsDownload) {
            Button("voice.download.confirm.action") { model.download() }
            Button("voice.cancel", role: .cancel) {}
        } message: {
            Text("voice.download.confirm.message")
        }
    }

    private var isOpen: Bool { session.phase == .ready || session.phase == .listening }

    private func requestStart() {
        startPending = true
        startIfPending()
    }

    private func startIfPending() {
        guard startPending, model.state == .ready else { return }
        session.start()
        // Already open: nothing left to start (no phase change will say so).
        if isOpen { startPending = false }
    }

    // MARK: The button

    private var readyBanner: some View {
        VStack(alignment: .leading, spacing: 8) {
            Image(systemName: "arrow.up.left")
                .font(.system(size: 40, weight: .bold))
                .foregroundColor(.accentColor)
                .accessibilityHidden(true)
            Text("voice.ready.title").font(.largeTitle.bold())
            Text("voice.ready.hint").font(.subheadline).foregroundColor(.secondary)
        }
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity, alignment: .leading)
        .listRowBackground(Color.clear)
        .listRowInsets(EdgeInsets(top: 4, leading: 4, bottom: 4, trailing: 4))
    }

    /// Two sections: the circle stands on the page itself, the timeout in a card under it.
    @ViewBuilder private var heroSection: some View {
        Section {
            VStack(spacing: 16) {
                bigButton
                statusText
                    .accessibilityLabel(Text(verbatim: spokenStatus))
                    .font(.headline)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                if session.phase == .ready { countdown }
                if session.phase == .denied {
                    Button("voice.permission.open") { openSettings() }.buttonStyle(.bordered)
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 8)
            .listRowBackground(Color.clear)
            .listRowSeparator(.hidden)
        }
        Section(footer: Text("voice.session.footer")) {
            Picker("voice.session.timeout", selection: $minutes) {
                ForEach(WarmSession.timeoutChoices, id: \.self) { n in
                    Text(verbatim: String(format: NSLocalizedString("voice.session.minutes", comment: ""), n)).tag(n)
                }
            }
            .onChange(of: minutes) { WarmSession.timeoutMinutes = $0 }
            .appRow()
        }
    }

    private var bigButton: some View {
        Button {
            startPending = false
            if session.isOn { session.end() } else { session.start() }
        } label: {
            ZStack {
                Circle().fill(session.isOn ? Color.accentColor : Color(.systemGray5))
                switch session.phase {
                case .ready:
                    Waveform(level: nil)
                case .listening:
                    Waveform(level: session.level)
                case .starting:
                    ProgressView().progressViewStyle(.circular).tint(.white).scaleEffect(1.8)
                case .off:
                    Image(systemName: "mic.fill").font(.system(size: 64)).foregroundColor(Color(.systemGray))
                case .failed, .denied:
                    Image(systemName: "mic.slash.fill").font(.system(size: 64)).foregroundColor(Color(.systemGray))
                }
            }
            .frame(width: 180, height: 180)
            .contentShape(Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(session.isOn ? "voice.session.end" : "voice.session.begin"))
        .accessibilityValue(Text(verbatim: spokenStatus))
    }

    /// "4:32 dan keyin o'chadi".
    private var countdown: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let end = session.lastUsed.addingTimeInterval(Double(minutes * 60))
            let left = max(Int(end.timeIntervalSince(context.date).rounded()), 0)
            Text(verbatim: String(format: NSLocalizedString("voice.session.remaining", comment: ""),
                                  String(format: "%d:%02d", left / 60, left % 60)))
                .font(.subheadline.monospacedDigit())
                .foregroundColor(.secondary)
        }
    }

    /// The status with the keyboard's own microphone sign where the string says `{mic}`.
    private var statusText: Text {
        let parts = NSLocalizedString(statusKey, comment: "").components(separatedBy: "{mic}")
        let sign = Text(Image(systemName: "mic.fill")).foregroundColor(.accentColor)
        return parts.dropFirst().reduce(Text(verbatim: parts[0])) { $0 + sign + Text(verbatim: $1) }
    }

    private var spokenStatus: String {
        NSLocalizedString(statusKey, comment: "")
            .replacingOccurrences(of: "{mic}", with: NSLocalizedString("voice.mic.spoken", comment: ""))
    }

    private var statusKey: String {
        switch session.phase {
        case .off: return "voice.session.off"
        case .starting: return "voice.status.loading"
        case .ready: return "voice.session.ready"
        case .listening: return "voice.session.listening"
        case .denied: return "voice.status.denied"
        case .failed: return "voice.status.failed"
        }
    }

    private func openSettings() {
        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
    }

    // MARK: Model

    private var modelSection: some View {
        Section(header: Text("voice.model.title"), footer: Text("voice.model.footer")) {
            switch model.state {
            case .missing:
                row("voice.state.missing")
                Button { confirmsDownload = true } label: { Label("voice.download", systemImage: "arrow.down.circle") }
                    .appRow()
            case .downloading(let fraction):
                VStack(alignment: .leading, spacing: 8) {
                    Text("voice.state.downloading")
                    ProgressView(value: fraction)
                    Text(verbatim: "\(Int(fraction * 100)) %").font(.caption).foregroundColor(.secondary)
                }
                Button(role: .cancel) { model.cancel() } label: { Text("voice.cancel") }.appRow()
            case .unpacking:
                HStack(spacing: 12) { ProgressView(); Text("voice.state.unpacking") }.appRow()
            case .ready:
                row("voice.state.ready")
                Button(role: .destructive) { session.end(); model.delete() } label: {
                    Label("voice.delete", systemImage: "trash")
                }
                .appRow()
            case .failed(let reason):
                VStack(alignment: .leading, spacing: 4) {
                    Text("voice.state.failed").foregroundColor(.red)
                    Text(verbatim: reason).font(.caption).foregroundColor(.secondary)
                }
                Button { confirmsDownload = true } label: { Label("voice.retry", systemImage: "arrow.clockwise") }.appRow()
            }
        }
    }

    private func row(_ key: LocalizedStringKey) -> some View { Text(key).appRow() }

    private var creditSection: some View {
        Section {
            Button { UIApplication.shared.open(AppLinks.tinyasr) } label: {
                SettingValueLabel(title: "voice.credit.title", icon: "waveform",
                                  value: Text("voice.credit.value"))
            }
            .foregroundColor(.primary)
            .appRow()
        }
    }
}

/// Seven bars. `level == nil`: they breathe (a 2 s cycle), the session is waiting. Otherwise they follow the
/// voice. Still with "Reduce Motion".
struct Waveform: View {
    let level: Double?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private static let shape: [Double] = [0.35, 0.6, 0.82, 1, 0.82, 0.6, 0.35]

    var body: some View {
        TimelineView(.animation) { context in
            let time = reduceMotion ? 0 : context.date.timeIntervalSinceReferenceDate
            HStack(spacing: 7) {
                ForEach(Self.shape.indices, id: \.self) { i in
                    Capsule().fill(Color.white).frame(width: 9, height: height(i, time: time))
                }
            }
            .frame(height: 110)
        }
        .accessibilityHidden(true)
    }

    private func height(_ i: Int, time: Double) -> CGFloat {
        guard let level else {
            let breath = 0.5 + 0.5 * sin(time * .pi)
            return CGFloat(9 + Self.shape[i] * (26 + 26 * breath))
        }
        let ripple = 0.7 + 0.3 * sin(time * 11 + Double(i) * 1.9)
        return CGFloat(9 + Self.shape[i] * (14 + 86 * min(max(level, 0), 1)) * ripple)
    }
}

/// Next to the title while a session is open: a waveform that blinks slowly.
private struct SessionBadge: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        TimelineView(.animation) { context in
            Image(systemName: "waveform")
                .font(.subheadline.weight(.bold))
                .foregroundColor(.accentColor)
                .opacity(reduceMotion ? 1 : 0.65 + 0.35 * sin(context.date.timeIntervalSinceReferenceDate * .pi))
        }
        .accessibilityLabel(Text("voice.session.on"))
    }
}

#if DEBUG
/// Debug builds only: speak into the app itself, in any of the model's languages. In the shipped builds the
/// language comes from the keyboard's layout and there is no second microphone.
private struct VoiceTestSection: View {
    @StateObject private var dictation = Dictation()
    @ObservedObject private var session = WarmSession.shared
    @EnvironmentObject private var toaster: Toaster
    @Environment(\.scenePhase) private var scenePhase
    @State private var language: DictationHandoff.Language = .uzLatin

    var body: some View {
        Section(header: Text(verbatim: "Debug: sinov maydoni")) {
            Picker("voice.language", selection: $language) {
                Text(verbatim: "Oʻzbekcha").tag(DictationHandoff.Language.uzLatin)
                Text(verbatim: "Ўзбекча").tag(DictationHandoff.Language.uzCyrillic)
                Text(verbatim: "English").tag(DictationHandoff.Language.english)
            }
            .pickerStyle(.segmented)
            .disabled(dictation.isBusy)

            Button {
                if dictation.isBusy { dictation.stop() } else { start() }
            } label: {
                Label(dictation.isBusy ? "voice.stop" : "voice.start", systemImage: dictation.isBusy ? "stop.fill" : "mic")
            }
            .appRow()
            Text(statusKey).font(.subheadline).foregroundColor(.secondary)

            if !dictation.text.isEmpty {
                Text(dictation.text).textSelection(.enabled)
                Button {
                    UIPasteboard.general.string = dictation.text
                    toaster.show("voice.copied")
                } label: { Label("voice.copy", systemImage: "doc.on.doc") }
                .appRow()
            }
        }
        .onChange(of: scenePhase) { phase in
            if phase == .background { dictation.stop(); dictation.unload() }
        }
    }

    private func start() {
        // One recorder at a time: the background session gives way to this one.
        session.end()
        dictation.language = language
        dictation.start()
    }

    private var statusKey: LocalizedStringKey {
        switch dictation.state {
        case .idle, .done: return dictation.state == .done && dictation.text.isEmpty ? "voice.status.nothing" : "voice.status.idle"
        case .needsPermission: return "voice.status.permission"
        case .denied: return "voice.status.denied"
        case .loading: return "voice.status.loading"
        case .listening: return "voice.status.listening"
        case .finishing: return "voice.status.finishing"
        case .failed: return "voice.status.failed"
        }
    }
}
#endif

/// The row in the settings list: opens the screen, also when the keyboard's microphone asks for it.
struct VoiceRow: View {
    @ObservedObject private var model = VoiceModelStore.shared

    var body: some View {
        NavigationLink {
            VoiceScreen()
        } label: {
            SettingValueLabel(title: "voice.row.title", icon: "mic",
                              value: Text(model.state == .ready ? "voice.row.ready" : "voice.row.off"))
        }
        .appRow()
    }
}
#endif
