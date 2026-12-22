import Foundation

#if DEBUG
/// Debug only: the process's physical footprint (what the system's memory limit for an
/// extension counts), logged as `MEMORY <label> <MB>`.
enum MemoryProbe {
    static var footprintMB: Double {
        var info = task_vm_info_data_t()
        var count = mach_msg_type_number_t(MemoryLayout<task_vm_info_data_t>.size / MemoryLayout<natural_t>.size)
        let result = withUnsafeMutablePointer(to: &info) {
            $0.withMemoryRebound(to: integer_t.self, capacity: Int(count)) {
                task_info(mach_task_self_, task_flavor_t(TASK_VM_INFO), $0, &count)
            }
        }
        return result == KERN_SUCCESS ? Double(info.phys_footprint) / 1_048_576 : -1
    }

    static func log(_ label: String) {
        Log.debug(String(format: "MEMORY %@ %.1f MB", label, footprintMB))
    }
}
#endif
