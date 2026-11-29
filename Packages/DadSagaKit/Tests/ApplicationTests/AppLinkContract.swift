import Application
import ContractTestSupport
import Foundation

/// `contract/links.json`: each `AppLink` written as a URL and read back, and URLs read as links or as none
/// (ADR-0023). A link is the app's interface to the widget and the note, so the file sits at `contract/`'s root
/// (ADR-0084 §3). Every input is a URI by RFC 3986; what a string that isn't one becomes is each platform's parser's.
struct AppLinkContract: Codable, Equatable {
    /// `kind` is `quest`, `moment` or `child`; `id` is a quest's, `eventID` a moment's.
    struct Link: Codable, Equatable {
        let kind: String
        let id: String?
        let eventID: String?
        let childID: String

        init(_ link: AppLink) {
            switch link {
            case .quest(let id, let childID):
                (kind, self.id, eventID, self.childID) = ("quest", id, nil, childID.uuidString)
            case .moment(let eventID, let childID):
                (kind, id, self.eventID, self.childID) = ("moment", nil, eventID.uuidString, childID.uuidString)
            case .child(let childID):
                (kind, id, eventID, self.childID) = ("child", nil, nil, childID.uuidString)
            }
        }
    }

    /// A link, its URL as Swift writes it, and that URL read back (missing when it is no link).
    struct Written: Codable, Equatable {
        let link: Link
        let url: String
        let readBack: Link?
    }

    /// A URL and the link it is, missing when it is none.
    struct Read: Codable, Equatable {
        let url: String
        let link: Link?
    }

    let urls: [Written]
    let reads: [Read]

    static func recorded() throws -> AppLinkContract {
        try AppLinkContract(
            urls: AppLinkCases.links.map { link in
                Written(link: Link(link), url: link.url.absoluteString, readBack: AppLink(url: link.url).map(Link.init))
            },
            reads: AppLinkCases.reads.map { text in
                guard let url = URL(string: text, encodingInvalidCharacters: false) else {
                    throw ContractValueError(text: text)
                }
                return Read(url: text, link: AppLink(url: url).map(Link.init))
            }
        )
    }
}

/// The cases of `contract/links.json`: where a port's URL reading could part from `URLComponents`'.
enum AppLinkCases {
    static let child = id("C1000000-0000-4000-8000-000000000001")
    static let other = id("C2000000-0000-4000-8000-000000000002")
    static let event = id("E1000000-0000-4000-8000-00000000000E")

    static func id(_ text: String) -> UUID {
        guard let id = try? ContractValues.uuid(text) else { preconditionFailure(text) }
        return id
    }

    /// Every printable ASCII character after `q`, once each.
    static let sweep: [String] = (0x20...0x7E).map { "q" + String(UnicodeScalar(UInt8($0))) }

    static let links: [AppLink] = [
        .quest(id: "q-w1-rock", childID: child), .quest(id: "q-w0-first-aid", childID: child),
        .moment(eventID: event, childID: child), .child(child)
    ] + (sweep + [
        "q-βόλτα", "q-€", "q-🚀", "q-\u{E9}", "q-e\u{301}", "\u{301}q", "q/\u{301}", "", ".", "..",
        String(repeating: "q", count: 120)
    ]).map { .quest(id: $0, childID: child) }

    private static let upper = child.uuidString
    private static let second = other.uuidString
    private static let lower = upper.lowercased()
    /// The event id with its first letter lowercase and its last uppercase.
    private static let mixed = "e1000000-0000-4000-8000-00000000000E"
    private static let moment = event.uuidString

    /// Swift's `AppLinkTests.rejectsMalformed`.
    static let malformed = [
        "https://quest/q1?child=\(upper)", "dadsaga://quest/q1", "dadsaga://quest/q1?child=not-a-uuid",
        "dadsaga://moment/not-a-uuid?child=\(upper)", "dadsaga://child/123", "dadsaga://boss/b1?child=\(upper)",
        "dadsaga://quest/a/b?child=\(upper)"
    ]

    static let reads: [String] = [
        "dadsaga://quest/q-w0-first-aid?child=\(upper)", "dadsaga://moment/\(moment)?child=\(upper)",
        "dadsaga://child/\(upper)", "dadsaga://child/\(lower)", "dadsaga://child/C1000000-0000-4000-8000-00000000000a",
        "dadsaga://quest/q1?child=\(lower)", "dadsaga://moment/\(mixed)?child=\(lower)",
        "dadsaga://quest//q1?child=\(upper)", "dadsaga://quest/q1/?child=\(upper)",
        "dadsaga://quest/q1?child=\(upper)#x", "dadsaga://quest/q1?child=\(upper)#",
        "dadsaga://quest/q1?x=1&child=\(upper)", "dadsaga://quest/q1?&child=\(upper)",
        "dadsaga://quest/q1?child=\(upper)&", "dadsaga://quest/q1?child=\(upper)&child=\(second)",
        "dadsaga://quest/q%2Dw1?child=\(upper)", "dadsaga://quest/q%CE%B2?child=\(upper)",
        "dadsaga://quest/q%ce%b2?child=\(upper)", "dadsaga://quest/q%201?child=\(upper)",
        "dadsaga://quest/q+1?child=\(upper)", "dadsaga://quest/q1?%63%68%69%6C%64=%43" + upper.dropFirst(),
        "dadsaga://qu%65st/q1?child=\(upper)", "dadsaga://u@child/\(upper)", "dadsaga://child:80/\(upper)",
        "dadsaga://child:/\(upper)", "dadsaga://child/\(upper)?child=\(second)", "dadsaga://quest/..?child=\(upper)"
    ] + malformed + [
        "dadsaga://child/1-1-1-1-1", "dadsaga://child/+0000000-0000-0000-0000-000000000000",
        "dadsaga://child/C1000000000040008000000000000001", "dadsaga://child/C100000-00000-4000-8000-000000000001",
        "dadsaga://child/\(upper)0", "dadsaga://child/\(upper)%20", "dadsaga://child/\(upper)%00x",
        "dadsaga://child/%7B\(upper)%7D", "dadsaga://quest/q1?child", "dadsaga://quest/q1?child=",
        "dadsaga://quest/q1?Child=\(upper)", "dadsaga://quest/q1?child=\(upper)%26x=1",
        "dadsaga://quest/q1?child%3D\(upper)", "dadsaga://quest/q1?child==\(upper)",
        "dadsaga://quest/q1?child=\(upper)+", "dadsaga://quest/q1?child=bad&child=\(upper)",
        "dadsaga://quest/q%2Fx?child=\(upper)", "dadsaga://quest/./q1?child=\(upper)",
        "dadsaga://quest?child=\(upper)", "dadsaga://quest/?child=\(upper)", "dadsaga:///child/\(upper)",
        "dadsaga:child/\(upper)", "DADSAGA://child/\(upper)", "dadsaga://CHILD/\(upper)",
        "dadsaga://moment/q1?child=\(upper)", "dadsaga://child/\(upper)/\(upper)", "dadsaga://quest/%FF?child=\(upper)",
        "dadsaga://quest/q1?child=%FF", "dadsaga://quest/q1?child=\(upper)%FF",
        "dadsaga://quest/q1/%CC%81?child=\(upper)", "dadsaga://quest/a/%CC%81b?child=\(upper)",
        "dadsaga://quest/%CC%81q?child=\(upper)", "dadsaga://quest/q1/%EF%B8%8F?child=\(upper)",
        "dadsaga://quest/q1/%E2%80%8D?child=\(upper)", "dadsaga://quest/q1/%F0%9F%8F%BB?child=\(upper)"
    ]
}
