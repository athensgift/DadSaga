import ContractCatalogSupport
import Foundation
import Testing

/// `contract/content/valid/`: content both apps must accept, each case laid over the fixture catalog like an invalid
/// one. They are what a stricter port would wrongly refuse. Android's suite of the same name loads the same cases.
@Suite("Contract valid content")
struct ContractValidContentTests {
    /// Every folder of `contract/content/valid/`.
    static let cases = [
        "no-titles",
        "no-world-before-birth",
        "open-ended-last-world",
        "text-of-one-space",
        "world-with-only-a-retired-quest"
    ]

    @Test("Given a valid case laid over the fixture catalog, when loading, then it loads and passes validation",
          arguments: cases)
    func accepted(validCase: String) async throws {
        let files = try ContractCatalog.files(of: "valid/\(validCase)")
        #expect(!files.isEmpty)
        for file in files {
            #expect(ContractCatalog.resources.contains((file as NSString).deletingPathExtension), "\(file)")
            #expect(try !ContractCatalog.isUnchanged(file, of: "valid/\(validCase)"), "\(file)")
        }
        _ = try await ContractCatalog.load(overlay: "valid/\(validCase)")
    }

    @Test("Given the valid cases, when listing their folders, then they are the cases this suite runs, no more and no fewer")
    func everyFolderIsACase() throws {
        #expect(try ContractCatalog.cases("valid") == Self.cases.sorted())
    }
}
