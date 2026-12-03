import Foundation
import Presentation

extension HomeViewModel {
    /// A first recorded the way the dad does it: the grid, its page, Save (ADR-0104), with the page's own date unless
    /// another is given.
    func saveFirst(_ id: String, date: Date? = nil, note: String = "", photos: PhotoDrafts = PhotoDrafts()) async {
        if momentCapture?.firsts == nil { startCapture() }
        pickFirst(id: id)
        guard let page = momentCapture?.page else { return }
        await saveMoment(date: date ?? page.date, note: note, photos: photos)
    }
}
