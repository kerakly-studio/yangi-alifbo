import Foundation
import os

/// Debug-only structured logging. There is no `print` anywhere in this target.
enum Log {

    private static let logger = Logger(subsystem: AppGroupContainer.scope(),
                                       category: "keyboard")

    static func debug(_ message: String) {
        #if DEBUG
        logger.debug("\(message, privacy: .public)")
        #endif
    }

    static func warning(_ message: String) {
        #if DEBUG
        logger.warning("\(message, privacy: .public)")
        #endif
    }

    static func error(_ message: String) {
        #if DEBUG
        logger.error("\(message, privacy: .public)")
        #endif
    }
}
