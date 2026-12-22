#if VOICE
import Compression
import Foundation

/// Unpacks a `.gz` file to another file in small pieces (the model is far bigger than is worth holding in memory).
enum Gunzip {
    struct Failure: Error { let reason: String }

    static func unpack(_ source: URL, to destination: URL) throws {
        let input = try FileHandle(forReadingFrom: source)
        defer { try? input.close() }
        try skipHeader(input)

        FileManager.default.createFile(atPath: destination.path, contents: nil)
        let output = try FileHandle(forWritingTo: destination)
        defer { try? output.close() }

        let bufferSize = 1 << 16
        let dummy = UnsafeMutablePointer<UInt8>.allocate(capacity: 1)
        let out = UnsafeMutablePointer<UInt8>.allocate(capacity: bufferSize)
        defer { dummy.deallocate(); out.deallocate() }
        var stream = compression_stream(dst_ptr: dummy, dst_size: 0, src_ptr: UnsafePointer(dummy), src_size: 0, state: nil)
        // COMPRESSION_ZLIB is the bare deflate stream, which is what follows a gzip header.
        guard compression_stream_init(&stream, COMPRESSION_STREAM_DECODE, COMPRESSION_ZLIB) == COMPRESSION_STATUS_OK else {
            throw Failure(reason: "init")
        }
        defer { compression_stream_destroy(&stream) }

        var status = COMPRESSION_STATUS_OK
        while status != COMPRESSION_STATUS_END {
            let chunk = try input.read(upToCount: bufferSize) ?? Data()
            let last = chunk.isEmpty
            try chunk.withUnsafeBytes { (raw: UnsafeRawBufferPointer) in
                let base = raw.bindMemory(to: UInt8.self).baseAddress ?? UnsafePointer(dummy)
                stream.src_ptr = base
                stream.src_size = chunk.count
                repeat {
                    stream.dst_ptr = out
                    stream.dst_size = bufferSize
                    status = compression_stream_process(&stream, last ? Int32(COMPRESSION_STREAM_FINALIZE.rawValue) : 0)
                    if status == COMPRESSION_STATUS_ERROR { throw Failure(reason: "deflate") }
                    let produced = bufferSize - stream.dst_size
                    if produced > 0 { try output.write(contentsOf: Data(bytes: out, count: produced)) }
                } while status == COMPRESSION_STATUS_OK && (stream.src_size > 0 || stream.dst_size == 0)
            }
            if last && status != COMPRESSION_STATUS_END { throw Failure(reason: "truncated") }
        }
    }

    private static func skipHeader(_ input: FileHandle) throws {
        guard let head = try input.read(upToCount: 10), head.count == 10,
              head[0] == 0x1f, head[1] == 0x8b, head[2] == 8 else { throw Failure(reason: "not gzip") }
        let flags = head[3]
        if flags & 4 != 0 {
            guard let len = try input.read(upToCount: 2), len.count == 2 else { throw Failure(reason: "header") }
            _ = try input.read(upToCount: Int(len[0]) | Int(len[1]) << 8)
        }
        for flag in [UInt8(8), UInt8(16)] where flags & flag != 0 {
            while let byte = try input.read(upToCount: 1), let b = byte.first, b != 0 {}
        }
        if flags & 2 != 0 { _ = try input.read(upToCount: 2) }
    }
}
#endif
