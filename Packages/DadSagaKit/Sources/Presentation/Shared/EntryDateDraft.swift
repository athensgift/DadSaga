import Foundation

/// An entry's date while its form is open, when its photos may set it (ADR-0101): the earliest time a picked photo says
/// it was taken, inside the date row's range, until the dad sets the date himself. Derived from the photos, never
/// written by them: removing that photo gives the next earliest, or the date the form opened with.
public struct EntryDateDraft: Equatable, Sendable {
    /// The date the form opened with.
    public let opened: Date
    /// The date row's range: a photo outside it is not of this entry, and is passed over, never clamped (§3).
    public let range: ClosedRange<Date>
    /// Whether the photos may set the date at all: not once the dad chose it, nor for an entry that already has photos
    /// (§1).
    public let photosMayDate: Bool
    /// The date the dad set by hand in this form; it wins over every photo.
    public private(set) var setByHand: Date?

    public init(opened: Date, range: ClosedRange<Date>, photosMayDate: Bool) {
        self.opened = opened
        self.range = range
        self.photosMayDate = photosMayDate
    }

    /// The date the entry will be saved with.
    public func date(with photos: PhotoDrafts) -> Date {
        setByHand ?? photoDate(in: photos) ?? opened
    }

    /// Whether the date shown is a photo's, so the row can say so.
    public func isFromPhoto(_ photos: PhotoDrafts) -> Bool {
        setByHand == nil && photoDate(in: photos) != nil
    }

    /// The dad set the date himself: the photos never change it again.
    public mutating func setByHand(_ date: Date) {
        setByHand = date
    }

    private func photoDate(in photos: PhotoDrafts) -> Date? {
        guard photosMayDate else { return nil }
        return photos.items.compactMap(\.takenAt).filter(range.contains).min()
    }
}
