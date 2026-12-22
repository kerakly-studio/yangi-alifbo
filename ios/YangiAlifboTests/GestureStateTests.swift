import XCTest

/// `PaletteDrag`, `SymbolPeek` and `SymbolPageMemory` (ported from the Android tests).
final class PaletteDragTests: XCTestCase {

    private let threshold: CGFloat = 4

    private func drag() -> PaletteDrag {
        var drag = PaletteDrag()
        drag.start(at: CGPoint(x: 100, y: 100))
        return drag
    }

    func testAStillFingerOnTheEmojiKeyPinsThePalette() {
        var drag = drag()
        drag.update(to: CGPoint(x: 101, y: 99), threshold: threshold)
        XCTAssertFalse(drag.moved)
        XCTAssertEqual(drag.releaseAction(pinnable: true), .pin)
    }

    func testASlideOnTheEmojiKeyPicksTheSelectedEmoji() {
        var drag = drag()
        drag.update(to: CGPoint(x: 160, y: 70), threshold: threshold)
        XCTAssertTrue(drag.moved)
        XCTAssertEqual(drag.releaseAction(pinnable: true), .commit)
    }

    func testAStillFingerOnAnOrdinaryKeyStillCommits() {
        XCTAssertEqual(drag().releaseAction(pinnable: false), .commit)
    }

    func testASlideThatComesBackStillCountsAsAPick() {
        var drag = drag()
        drag.update(to: CGPoint(x: 180, y: 100), threshold: threshold)
        drag.update(to: CGPoint(x: 100, y: 100), threshold: threshold)
        XCTAssertEqual(drag.releaseAction(pinnable: true), .commit)
    }

    func testStartingAgainForgetsAnEarlierSlide() {
        var drag = drag()
        drag.update(to: CGPoint(x: 180, y: 100), threshold: threshold)
        drag.start(at: CGPoint(x: 10, y: 10))
        XCTAssertFalse(drag.moved)
        XCTAssertEqual(drag.releaseAction(pinnable: true), .pin)
    }

    func testTheThresholdIsMeasuredOnEitherAxis() {
        var a = drag(); a.update(to: CGPoint(x: 100, y: 105), threshold: threshold)
        var b = drag(); b.update(to: CGPoint(x: 95, y: 100), threshold: threshold)
        var c = drag(); c.update(to: CGPoint(x: 104, y: 96), threshold: threshold)
        XCTAssertTrue(a.moved)
        XCTAssertTrue(b.moved)
        XCTAssertFalse(c.moved)
    }
}

final class SymbolPeekTests: XCTestCase {

    private let minTravel: CGFloat = 28

    private func peek(eligible: Bool = true) -> SymbolPeek {
        var peek = SymbolPeek()
        peek.begin(eligible: eligible)
        return peek
    }

    func testAPlainTapIsNotAPeek() {
        var peek = peek()
        XCTAssertFalse(peek.isPeeking)
        XCTAssertEqual(peek.onRelease(overSymbol: false), .none)
    }

    func testSlidingOntoAnotherKeyFarEnoughOpensTheSymbolPageOnce() {
        var peek = peek()
        XCTAssertTrue(peek.onMove(travelled: 60, minTravel: minTravel, overOtherKey: true))
        XCTAssertTrue(peek.isPeeking)
        XCTAssertFalse(peek.onMove(travelled: 90, minTravel: minTravel, overOtherKey: true))
    }

    func testASmallDriftIsStillATap() {
        var peek = peek()
        XCTAssertFalse(peek.onMove(travelled: 10, minTravel: minTravel, overOtherKey: true))
        XCTAssertFalse(peek.isPeeking)
        XCTAssertEqual(peek.onRelease(overSymbol: false), .none)
    }

    func testMovingFarButStayingOnTheSameKeyIsNotAPeek() {
        var peek = peek()
        XCTAssertFalse(peek.onMove(travelled: 60, minTravel: minTravel, overOtherKey: false))
        XCTAssertFalse(peek.isPeeking)
    }

    func testLiftingOverASymbolTypesItAndReturns() {
        var peek = peek()
        _ = peek.onMove(travelled: 60, minTravel: minTravel, overOtherKey: true)
        XCTAssertEqual(peek.onRelease(overSymbol: true), .typeAndReturn)
        XCTAssertFalse(peek.isPeeking)
    }

    func testLiftingOverAFunctionKeyOrNothingJustReturns() {
        var peek = peek()
        _ = peek.onMove(travelled: 60, minTravel: minTravel, overOtherKey: true)
        XCTAssertEqual(peek.onRelease(overSymbol: false), .returnToLetters)
    }

    func testOnlyTheLetterLayersSymbolsKeyCanStartAPeek() {
        var peek = peek(eligible: false)
        XCTAssertFalse(peek.isCandidate)
        XCTAssertFalse(peek.onMove(travelled: 60, minTravel: minTravel, overOtherKey: true))
        XCTAssertEqual(peek.onRelease(overSymbol: true), .none)
    }

    func testACancelledPeekPutsTheLettersBack() {
        var peek = peek()
        _ = peek.onMove(travelled: 60, minTravel: minTravel, overOtherKey: true)
        XCTAssertTrue(peek.cancel())
        XCTAssertFalse(peek.isPeeking)
    }

    func testACancelledTapNeedsNoUndo() {
        var peek = peek()
        XCTAssertFalse(peek.cancel())
    }

    func testTheNextPressStartsFresh() {
        var peek = peek()
        _ = peek.onMove(travelled: 60, minTravel: minTravel, overOtherKey: true)
        _ = peek.onRelease(overSymbol: true)
        peek.begin(eligible: true)
        XCTAssertTrue(peek.isCandidate)
        XCTAssertFalse(peek.isPeeking)
    }
}

final class SymbolPageMemoryTests: XCTestCase {

    private let letters = LayerState.letters
    private let page1 = LayerState.symbols1
    private let page2 = LayerState.symbols2

    func testAPageOpenedAndLeftUntouchedKeepsTheSpaceOnThePage() {
        var memory = SymbolPageMemory()
        memory.onLayerChanged(from: letters, to: page1)
        XCTAssertFalse(memory.returnsToLettersAfterSpace(on: page1))
    }

    func testAfterASymbolTheSpaceGoesBackToTheLetters() {
        var memory = SymbolPageMemory()
        memory.onLayerChanged(from: letters, to: page1)
        memory.onTextTyped(on: page1)
        XCTAssertTrue(memory.returnsToLettersAfterSpace(on: page1))
    }

    /// Return asks the same question as the space bar and types nothing itself.
    func testReturnOnAnUntouchedPageStaysAndAfterASymbolGoesBack() {
        var memory = SymbolPageMemory()
        memory.onLayerChanged(from: letters, to: page1)
        XCTAssertFalse(memory.returnsToLettersAfterSpace(on: page1))
        XCTAssertFalse(memory.returnsToLettersAfterSpace(on: page1))
        memory.onTextTyped(on: page1)
        XCTAssertTrue(memory.returnsToLettersAfterSpace(on: page1))
    }

    func testTheLettersLayerNeverReturnsAnywhere() {
        var memory = SymbolPageMemory()
        memory.onTextTyped(on: letters)
        XCTAssertFalse(memory.returnsToLettersAfterSpace(on: letters))
        memory.onLayerChanged(from: letters, to: page1)
        XCTAssertFalse(memory.returnsToLettersAfterSpace(on: page1))
    }

    func testMovingBetweenTheTwoSymbolPagesKeepsTheMemory() {
        var memory = SymbolPageMemory()
        memory.onLayerChanged(from: letters, to: page1)
        memory.onTextTyped(on: page1)
        memory.onLayerChanged(from: page1, to: page2)
        XCTAssertTrue(memory.returnsToLettersAfterSpace(on: page2))

        var fresh = SymbolPageMemory()
        fresh.onLayerChanged(from: letters, to: page1)
        fresh.onLayerChanged(from: page1, to: page2)
        XCTAssertFalse(fresh.returnsToLettersAfterSpace(on: page2))
    }

    func testGoingBackToTheLettersForgetsTheVisit() {
        var memory = SymbolPageMemory()
        memory.onLayerChanged(from: letters, to: page1)
        memory.onTextTyped(on: page1)
        memory.onLayerChanged(from: page1, to: letters)
        memory.onLayerChanged(from: letters, to: page1)
        XCTAssertFalse(memory.returnsToLettersAfterSpace(on: page1))
    }

    func testTheSlideToASymbolLeavesNothingBehind() {
        var memory = SymbolPageMemory()
        memory.onLayerChanged(from: letters, to: page1)
        memory.onTextTyped(on: page1)
        memory.onLayerChanged(from: page1, to: letters)
        XCTAssertFalse(memory.returnsToLettersAfterSpace(on: letters))
        memory.onLayerChanged(from: letters, to: page1)
        XCTAssertFalse(memory.returnsToLettersAfterSpace(on: page1))
    }

    func testANewEditorForgetsTheOldVisit() {
        var memory = SymbolPageMemory()
        memory.onLayerChanged(from: letters, to: page1)
        memory.onTextTyped(on: page1)
        memory.reset()
        XCTAssertFalse(memory.returnsToLettersAfterSpace(on: page1))
    }
}
