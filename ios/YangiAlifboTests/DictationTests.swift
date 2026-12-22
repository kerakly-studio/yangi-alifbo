#if VOICE
import XCTest

final class DictationTests: XCTestCase {

    func testLanguagesOfTheModel() {
        XCTAssertEqual(DictationHandoff.language(for: .uzNew, variant: .qwertyUz), .uzLatin)
        XCTAssertEqual(DictationHandoff.language(for: .uzNew, variant: .qwertyEn), .english)
        XCTAssertEqual(DictationHandoff.language(for: .uzCyrl, variant: .qwertyUz), .uzCyrillic)
        XCTAssertNil(DictationHandoff.language(for: .ru, variant: .qwertyUz))
    }

    func testUrlRoundTrip() {
        let url = DictationHandoff.url(language: .uzCyrillic)
        XCTAssertEqual(DictationHandoff.parse(url), .some(.uzCyrillic))
        XCTAssertNil(DictationHandoff.parse(URL(string: "yangialifbo://other")!))
    }

    func testSilenceEndsAfterSpeech() {
        var watch = SilenceWatch(silenceMs: 1000, startTimeoutMs: 0)
        for _ in 0..<5 { XCTAssertEqual(watch.feed(rms: 3000, ms: 100), .listen) }
        var verdict = SilenceWatch.Verdict.listen
        for _ in 0..<15 where verdict == .listen { verdict = watch.feed(rms: 20, ms: 100) }
        XCTAssertEqual(verdict, .silence)
    }

    func testNoSpeechTimesOut() {
        var watch = SilenceWatch(silenceMs: 1000, startTimeoutMs: 500)
        var verdict = SilenceWatch.Verdict.listen
        for _ in 0..<10 where verdict == .listen { verdict = watch.feed(rms: 20, ms: 100) }
        XCTAssertEqual(verdict, .noSpeech)
    }

    func testWordsJoinAndReplace() {
        var text = DictationText()
        text.handle(#"[{"type":"commit","words":[{"text":"Salom","join":false},{"text":",","join":true}]},{"type":"partial","open":[{"text":"dunyo"}],"tail":[]}]"#)
        XCTAssertEqual(text.text, "Salom, dunyo")
        XCTAssertEqual(text.finalText, "Salom,")
        text.handle(#"[{"type":"replace","words":[{"text":"Salom"}]}]"#)
        text.closeOpen()
        XCTAssertEqual(text.finalText, "Salom")
    }

    // MARK: Warm session

    func testSessionSettingsInTheAppGroup() throws {
        let name = UUID().uuidString
        let defaults = try XCTUnwrap(UserDefaults(suiteName: name))
        defer { defaults.removePersistentDomain(forName: name) }
        XCTAssertEqual(DictationHandoff.sessionMinutes(defaults: defaults), 5)
        XCTAssertFalse(DictationHandoff.skipsExplanation(defaults: defaults))
        DictationHandoff.setSessionMinutes(15, defaults: defaults)
        DictationHandoff.setSkipsExplanation(true, defaults: defaults)
        XCTAssertEqual(DictationHandoff.sessionMinutes(defaults: defaults), 15)
        XCTAssertTrue(DictationHandoff.skipsExplanation(defaults: defaults))
        DictationHandoff.setSessionMinutes(7, defaults: defaults)
        XCTAssertEqual(DictationHandoff.sessionMinutes(defaults: defaults), 5)
    }

    private func mailbox() throws -> VoiceMailbox {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return VoiceMailbox(folder: folder)
    }

    func testHeartbeatGoesStale() throws {
        let box = try mailbox()
        let then = Date(timeIntervalSince1970: 1_000)
        XCTAssertFalse(box.isAlive(now: then))
        box.beat(now: then)
        XCTAssertTrue(box.isAlive(now: then.addingTimeInterval(VoiceMailbox.heartbeatMaxAge - 1)))
        XCTAssertFalse(box.isAlive(now: then.addingTimeInterval(VoiceMailbox.heartbeatMaxAge + 1)))
    }

    func testCommandAndStateCross() throws {
        let box = try mailbox()
        let command = VoiceMailbox.Command(id: "a", action: .start, language: .uzCyrillic)
        box.send(command)
        XCTAssertEqual(box.command(), command)
        box.report(.init(id: "a", phase: .listening, committed: "Salom", text: "Salom dunyo", level: 0.5))
        XCTAssertEqual(box.state()?.text, "Salom dunyo")
        box.beat()
        box.clear()
        XCTAssertNil(box.state())
        XCTAssertNil(box.command())
        XCTAssertFalse(box.isAlive())
    }

    private final class Field: VoiceField {
        var text = ""
        private var marked = ""
        var charBeforeCaret: Character? { (text + marked).last }
        func setMarked(_ s: String) { marked = s }
        func unmark() { text += marked; marked = "" }
        var shown: String { text + marked }
    }

    func testWriterMarksThenFreezes() {
        let field = Field()
        field.text = "Men."
        var writer = VoiceFieldWriter()
        writer.update(committed: "", text: "Salom", field: field)
        XCTAssertEqual(field.shown, "Men. Salom")
        XCTAssertEqual(field.text, "Men.")
        writer.update(committed: "Salom,", text: "Salom, dunyo", field: field)
        XCTAssertEqual(field.text, "Men. Salom,")
        XCTAssertEqual(field.shown, "Men. Salom, dunyo")
        writer.update(committed: "Salom, dunyo.", text: "Salom, dunyo.", field: field)
        XCTAssertEqual(field.text, "Men. Salom, dunyo.")
        XCTAssertFalse(writer.hasMarkedText)
    }

    func testWriterAfterASpaceAndAfterAKey() {
        let field = Field()
        field.text = "A "
        var writer = VoiceFieldWriter()
        writer.update(committed: "", text: "bir", field: field)
        writer.update(committed: "", text: "bir ikki", field: field)
        writer.freeze(field: field)
        XCTAssertEqual(field.text, "A bir ikki")
    }

    func testWriterSkipsRewrittenFrozenWords() {
        XCTAssertEqual(VoiceFieldWriter.rest(of: "Salom dunyo yana", after: "salom dunyo"), " yana")
        XCTAssertEqual(VoiceFieldWriter.rest(of: "Salom", after: "salom"), "")
    }
}
#endif
