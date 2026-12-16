import Foundation

@main
struct KotlinToSwift {
    static func main() throws {
        let empty = CloudDirectoryTransfer.NativeDirectory(inspectors: [], clients: [], sites: [])
        func read(_ path: String) throws -> CloudDirectoryTransfer.NativeDirectory {
            let input = try Data(contentsOf: URL(fileURLWithPath: path))
            return try CloudDirectoryTransfer.prepareAuthenticatedRecords(
                input, application: "tarkastus.cloud", appSchema: 1, attachmentCount: 0,
                into: empty, revision: "synthetic-cross-check"
            ).confirmedDirectory(currentRevision: "synthetic-cross-check")
        }

        let reference = try read(CommandLine.arguments[2])
        let output = CommandLine.arguments[3]
        if CommandLine.arguments[1] == "emit" {
            // Serialize from native Swift objects using the production encoder, not a byte copy.
            let reordered = CloudDirectoryTransfer.NativeDirectory(
                inspectors: reference.inspectors, clients: reference.clients, sites: Array(reference.sites.reversed())
            )
            let emitted = try CloudDirectoryTransfer.encodeRecords(reordered)
            let source = try Data(contentsOf: URL(fileURLWithPath: CommandLine.arguments[2]))
            precondition(emitted != source, "The reverse test must use original Swift output, not the checked-in JSON")
            try emitted.write(to: URL(fileURLWithPath: output))
            return
        }
        precondition(CommandLine.arguments[1] == "verify")
        let kotlin = try read(output)
        let expected = try CloudDirectoryTransfer.encodeRecords(reference)
        let actual = try CloudDirectoryTransfer.encodeRecords(kotlin)
        precondition(actual == expected, "Kotlin-produced bytes did not yield the same Swift records")
        precondition(kotlin.inspectors.first?.certificateNumber == "000123")
        precondition(kotlin.clients.first?.contactPerson == "Łukasz")
        precondition(kotlin.sites.first?.fieldDefinitions.map(\.label) == ["Kerros", "Huone"])
        print("Verified: Kotlin's original emitted bytes accepted by pinned Swift producer; Unicode, leading zeros and field order preserved.")
    }
}
