import Application
import Domain
import Foundation
import Presentation
import Testing

/// The day of a quest or a boss, changed from the timeline.
extension TimelineViewModelTests {
    @Test("Given a quest, when its editor opens, then it offers its own day, and any day up to today")
    func editorOffersTheDays() async throws {
        let quest = ProgressEvent(kind: .quest(id: "q1"), childID: HeroStub.niko.id, date: january)
        let sut = makeSUT(profile: HeroStub.profile, events: [quest])
        await sut.onAppear()

        sut.edit(id: quest.id)

        let editor = try #require(journal(sut))
        #expect(editor.date == january)
        #expect(editor.dateWindow.range.contains(january))
        #expect(editor.dateWindow.latest == Date(timeIntervalSince1970: 10_000_000))
        #expect(editor.dateWindow.range.contains(february))
    }

    @Test("Given a quest of January, when its day is moved to February and saved, then the timeline lists it there")
    func movingAnEntryToAnotherMonth() async throws {
        let quest = ProgressEvent(kind: .quest(id: "q1"), childID: HeroStub.niko.id, date: january, note: "μπάνιο")
        let sut = makeSUT(profile: HeroStub.profile, events: [quest])
        await sut.onAppear()
        #expect(loadedContent(sut)?.sections.map(\.title) == ["Ιανουάριος 1970"])
        sut.edit(id: quest.id)

        await sut.saveJournal(date: february, note: "μπάνιο", photos: PhotoDrafts())

        #expect(sut.editor == nil)
        #expect(loadedContent(sut)?.sections.map(\.title) == ["Φεβρουάριος 1970"])
        #expect(loadedContent(sut)?.sections.first?.items.first?.subtitle.hasPrefix("15 Φεβ") == true)
        #expect(loadedContent(sut)?.sections.first?.items.first?.subtitle.hasSuffix(" · μπάνιο") == true)
    }

    @Test("Given an entry moved to another month, when the list is drawn, then it is the same line under the new heading")
    func movedEntryKeepsItsLine() async throws {
        let quest = ProgressEvent(kind: .quest(id: "q1"), childID: HeroStub.niko.id, date: january, note: "μπάνιο")
        let sut = makeSUT(profile: HeroStub.profile, events: [quest])
        await sut.onAppear()
        let before = try #require(loadedContent(sut)?.rows.map(\.id))
        sut.edit(id: quest.id)

        await sut.saveJournal(date: february, note: "μπάνιο", photos: PhotoDrafts())

        let after = try #require(loadedContent(sut)?.rows)
        #expect(after.map(\.id) == ["month-1970-02", quest.id.uuidString])
        #expect(before.last == quest.id.uuidString)
        guard case .entry(let item, let isLast) = after.last else { Issue.record("No entry line"); return }
        #expect(item.subtitle.hasPrefix("15 Φεβ"))
        #expect(isLast)
    }
}
