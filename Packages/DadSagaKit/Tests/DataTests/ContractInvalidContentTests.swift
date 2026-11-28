import ContractCatalogSupport
import ContractTestSupport
import Foundation
import Testing
@testable import Data

/// `contract/content/invalid/`: content both apps must refuse, each case with the error in its `expected.json`
/// (ADR-0084 §3). Android's suite of the same name runs the same cases through its own loader and validator.
@Suite("Contract invalid content")
struct ContractInvalidContentTests {
    /// Every folder of `contract/content/invalid/`: `<code>.<variant>`, or `<code>` alone.
    static let cases = [
        "belowWorldAge.boss",
        "belowWorldAge.quest",
        "emptyText.guide-en",
        "emptyText.option",
        "emptyText.tip-step",
        "emptyText.world-tagline",
        "worldWithoutBoss",
        "worldWithoutQuest"
    ]

    static func code(of invalidCase: String) -> String {
        String(invalidCase.prefix { $0 != "." })
    }

    @Test("Given an invalid case laid over the fixture catalog, when loading, then it is refused with its expected error",
          arguments: cases)
    func refused(invalidCase: String) async throws {
        let expected = try ContractCatalog.expectedError(of: invalidCase)
        #expect(expected["code"] == Self.code(of: invalidCase))
        do {
            _ = try await ContractCatalog.load(invalidCase: invalidCase)
            Issue.record("\(invalidCase) loaded")
        } catch let error as ContentDataError {
            #expect(error.contract == expected)
        } catch is DecodingError {
            // What a decoder says about a broken file differs between the two apps: one code, no labels.
            #expect(expected == ["code": "undecodable"])
        }
    }

    @Test("Given the invalid cases, when listing their folders, then they are the cases this suite runs, no more and no fewer")
    func everyFolderIsACase() throws {
        #expect(try ContractCatalog.invalidCases() == Self.cases.sorted())
    }

    @Test("Given an invalid case, when reading its folder, then it holds only resource files that differ from the catalog's",
          arguments: cases)
    func holdsOnlyItsDefect(invalidCase: String) throws {
        let contract = try Contract.directory()
        let folder = contract.appending(path: "content/invalid/\(invalidCase)")
        let files = try FileManager.default.contentsOfDirectory(atPath: folder.path).filter { $0 != "expected.json" }
        #expect(!files.isEmpty)
        for file in files {
            #expect(ContractCatalog.resources.contains((file as NSString).deletingPathExtension), "\(file)")
            let original = try? Data(contentsOf: contract.appending(path: "catalog/\(file)"))
            #expect(try Data(contentsOf: folder.appending(path: file)) != original, "\(file)")
        }
    }
}
