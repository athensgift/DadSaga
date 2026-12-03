import Application
import Domain
import Foundation

/// Where a photo on screen comes from.
public enum PhotoSource: Equatable, Sendable {
    /// A photo stored on the device, by id.
    case stored(String)
    /// A photo just picked, not stored yet.
    case data(Data)
}

/// One photo in a sheet's photo field: already stored with the entry, or picked and waiting for Save.
public struct PhotoDraft: Equatable, Identifiable, Sendable {
    /// The stored id, or a new one for a picked photo, so the field and the viewer can tell photos apart.
    public let id: String
    public let source: PhotoSource
    /// When a photo picked from the library says it was taken (ADR-0101); `nil` for a stored photo, a camera shot or
    /// a photo that says no time.
    public var takenAt: Date?

    public static func stored(_ id: String) -> PhotoDraft {
        PhotoDraft(id: id, source: .stored(id))
    }

    public static func picked(_ photo: PickedPhoto) -> PhotoDraft {
        PhotoDraft(id: "picked-" + UUID().uuidString, source: .data(photo.data), takenAt: photo.takenAt)
    }
}

/// A photo just picked, with when it says it was taken, if it says so (ADR-0101).
public struct PickedPhoto: Equatable, Sendable {
    public let data: Data
    public let takenAt: Date?

    public init(_ data: Data, takenAt: Date? = nil) {
        self.data = data
        self.takenAt = takenAt
    }
}

/// The photos an entry will have once saved, as the dad arranges them: in his order, the first the cover, at most
/// `ProgressEvent.photoLimit` (ADR-0042 §3). Picked photos stay as they came until Save.
public struct PhotoDrafts: Equatable, Sendable {
    public static let limit = ProgressEvent.photoLimit

    public private(set) var items: [PhotoDraft]
    /// Photos picked and still being read from the library. They hold their room, keep Save waiting, and count as
    /// unsaved, so a Save or a close in the meantime never drops them.
    public private(set) var loadingCount = 0

    /// The photos an entry already has, in its order.
    public init(storedIDs: [String] = []) {
        items = storedIDs.prefix(Self.limit).map(PhotoDraft.stored)
    }

    /// How many more fit.
    public var remaining: Int { max(Self.limit - items.count - loadingCount, 0) }

    public var isLoading: Bool { loadingCount > 0 }

    public var isFull: Bool { remaining == 0 }

    public var isEmpty: Bool { items.isEmpty }

    /// Adds picked photos after the others, as many as fit; the rest are left out.
    public mutating func append(_ photos: [PickedPhoto]) {
        items += photos.prefix(remaining).map(PhotoDraft.picked)
    }

    /// Adds picked photos that say no time, such as the camera's.
    public mutating func append(_ photos: [Data]) {
        append(photos.map { PickedPhoto($0) })
    }

    /// `count` picked photos are being read; their room is kept for them.
    public mutating func startLoading(_ count: Int) {
        loadingCount += min(max(count, 0), remaining)
    }

    /// The photos being read have arrived: `readable` are the ones the app can open, out of `picked`. Returns how many
    /// were left out (couldn't be read, or didn't fit), so the field can say so instead of dropping them without a
    /// word. Given up with the field, it ends with none and returns 0.
    @discardableResult
    public mutating func finishLoading(_ readable: [PickedPhoto] = [], picked: Int = 0) -> Int {
        loadingCount = 0
        let added = min(readable.count, remaining)
        append(readable)
        return max(picked - added, 0)
    }

    public mutating func remove(id: String) {
        items.removeAll { $0.id == id }
    }

    /// Moves the photo first; the others keep their order.
    public mutating func makeCover(id: String) {
        guard let index = items.firstIndex(where: { $0.id == id }), index > 0 else { return }
        items.insert(items.remove(at: index), at: 0)
    }

    /// The whole list as the entry should keep it, for editing an entry.
    var entryPhotos: [EntryPhoto] {
        items.map { photo in
            switch photo.source {
            case .stored(let id): .kept(id)
            case .data(let data): .added(data)
            }
        }
    }

    /// The picked photos alone, in order, for an entry being recorded.
    var pickedPhotos: [Data] {
        items.compactMap { photo in
            if case .data(let data) = photo.source { data } else { nil }
        }
    }
}
