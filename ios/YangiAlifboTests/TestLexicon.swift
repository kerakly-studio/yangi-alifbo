import Foundation
import XCTest

/// Writes the format of `tools/lexicon/build.py` for small hand-made lists (mirrors `TestLexicon.kt`).
enum TestLexicon {

    static func data(_ words: [String: Int], following: [String: [String]] = [:]) -> Data {
        let sorted = words.keys.sorted { Array(Lexicon.key($0).utf16).lexicographicallyPrecedes(Array(Lexicon.key($1).utf16)) }
        var ids: [String: Int] = [:]
        for (index, word) in sorted.enumerated() { ids[Lexicon.key(word)] = index }
        let next = sorted.map { word in (following[Lexicon.key(word)] ?? []).map { ids[$0]! } }
        let text = sorted.flatMap { Array($0.utf8) }
        var out = Data("UZLX".utf8)
        func u16(_ v: Int) { out.append(UInt8(v & 0xFF)); out.append(UInt8((v >> 8) & 0xFF)) }
        func u32(_ v: Int) { u16(v & 0xFFFF); u16((v >> 16) & 0xFFFF) }
        u16(1); u16(0); u32(sorted.count); u32(text.count); u32(next.reduce(0) { $0 + $1.count })
        sorted.forEach { out.append(UInt8($0.utf8.count)) }
        out.append(contentsOf: text)
        sorted.forEach { u16(Int((log(Double(words[$0]!)) * 2048).rounded())) }
        next.forEach { out.append(UInt8($0.count)) }
        next.flatMap { $0 }.forEach { u16($0) }
        return out
    }

    static func of(_ words: [String: Int], following: [String: [String]] = [:]) -> Lexicon {
        try! Lexicon(data: data(words, following: following))
    }

    /// The file the apps ship, bundled with the tests too.
    static let shipped: Lexicon = LexiconLoader.read(bundle: Bundle(for: BundleToken.self))!

    final class BundleToken {}
}
