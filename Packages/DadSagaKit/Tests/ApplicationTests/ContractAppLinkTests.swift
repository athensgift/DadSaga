import Application
import ContractTestSupport
import Foundation
import Testing

/// `contract/links.json`, replayed by Android's suite of the same name. The other tests are the record's own
/// checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract app links", .serialized)
struct ContractAppLinkTests {
    /// The one test that writes `contract/links.json`.
    @Test("Given the link cases, when writing and reading each URL, then it is what contract/links.json records")
    func recordedLinks() throws {
        try Contract.check(try AppLinkContract.recorded(), at: "links.json")
    }

    @Test("Given Swift's malformed URLs, when reading the record, then each is no link, and every kind is read")
    func malformedAndKinds() throws {
        let reads = try AppLinkContract.recorded().reads
        for url in AppLinkCases.malformed {
            #expect(reads.contains { $0.url == url && $0.link == nil }, "\(url)")
        }
        #expect(Set(reads.compactMap(\.link?.kind)) == ["quest", "moment", "child"])
    }

    @Test("Given links whose ids hold only unreserved characters, when written and read back, then each is itself")
    func unreservedRoundTrip() throws {
        let unreserved = CharacterSet(charactersIn: "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~")
        let urls = try AppLinkContract.recorded().urls
        #expect(Set(AppLinkCases.sweep).count == 95)
        for written in urls {
            #expect(written.url != "file:///", "\(written.link)")
            let id = written.link.id ?? ""
            if !id.isEmpty, id != ".", id != "..", id.unicodeScalars.allSatisfy(unreserved.contains) {
                #expect(written.readBack == written.link, "\(id)")
            }
        }
    }

    @Test("Given the reads, when looking for the UUID traps, then Java's lenient form is refused and case is ignored")
    func uuidTraps() throws {
        let reads = try AppLinkContract.recorded().reads
        #expect(reads.contains { $0.url == "dadsaga://child/1-1-1-1-1" && $0.link == nil })
        let lower = AppLinkCases.child.uuidString.lowercased()
        #expect(reads.first { $0.url == "dadsaga://child/\(lower)" }?.link?.childID == AppLinkCases.child.uuidString)
        #expect(reads.contains { $0.url.contains("%26") })
    }

    @Test("Given a UUID followed by a NUL, when reading it, then it is no link")
    func nulIsNoLink() throws {
        let reads = try AppLinkContract.recorded().reads
        #expect(reads.contains { $0.url.hasSuffix("%00x") && $0.link == nil })
    }
}
