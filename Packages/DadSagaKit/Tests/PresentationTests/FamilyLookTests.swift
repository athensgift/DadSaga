import Domain
import Foundation
@testable import HeroArt
@testable import Presentation
import Testing

// A child's look on "My family", the one place it is chosen (ADR-0131 §2, §8).

extension FamilyViewModelTests {
    /// Νίκος at `months` months, with `look`.
    private func makeSUT(months: Int?, look: ChildLook = ChildLook()) async -> FamilyViewModel {
        let today = CalendarDay(HeroStub.today, in: .autoupdatingCurrent)
        var profile = HeroStub.profile
        profile.children = [Child(name: "Νίκος", birthDay: months.map { today.adding(months: -$0) }, look: look)]
        let sut = makeSUT(profile: profile)
        await sut.onAppear()
        return sut
    }

    private func row(_ id: String, _ sut: FamilyViewModel, child index: Int = 0) throws -> AppearanceRow {
        let section = try #require(sut.lookSection(for: sut.family.children[index]))
        return try #require(section.rows.first { $0.id == id })
    }

    private func select(_ optionID: String, in rowID: String, _ sut: FamilyViewModel, child index: Int = 0) {
        sut.selectLookOption(childID: sut.family.children[index].id, rowID: rowID, optionID: optionID)
    }

    @Test("Given a child with nothing chosen, when opening the look, then four menus in Greek, each on what isn't chosen")
    func nothingChosen() async throws {
        let sut = await makeSUT(months: 40)

        let section = try #require(sut.lookSection(for: sut.family.children[0]))

        #expect(section.title == "Στυλ")
        #expect(section.rows.map(\.title) == ["Μαλλιά", "Χρώμα μαλλιών", "Αξεσουάρ μαλλιών", "Γυαλιά"])
        #expect(section.rows.map(\.selectedID) == ["automatic", "automatic", "automatic", "none"])
    }

    @Test("Given each menu, then Automatic comes first in all but the glasses', apart from the accessory's None")
    func automaticFirst() async throws {
        let sut = await makeSUT(months: 40)

        #expect(try row("childHair", sut).options.map(\.id) == ["automatic"] + ChildLook.optionIDs(for: .hair))
        #expect(try row("childHairColor", sut).options.map(\.id) == ["automatic"] + ChildLook.optionIDs(for: .hairColor))
        #expect(try row("childGlasses", sut).options.map(\.id) == ["none", "round", "square"])
        let accessories = try row("childAccessory", sut).options
        #expect(accessories.map(\.id) == ["automatic", "none", "bow", "clip", "headband"])
        #expect(accessories.prefix(2).map(\.title) == ["Αυτόματα", "el-childAccessory-none"])
    }

    @Test("Given a child's age, when opening the hair menu, then a baby is offered three styles and an older child all",
          arguments: [(0, true), (11, true), (12, false), (40, false), (80, false)])
    func hairByAge(months: Int, isBaby: Bool) async throws {
        let sut = await makeSUT(months: months)

        let styles = try row("childHair", sut).options.map(\.id)

        #expect(styles == ["automatic"] + (isBaby ? ["little", "short", "curly"] : ChildLook.optionIDs(for: .hair)))
    }

    @Test("Given a boy and a girl of each age, when opening the look, then both are offered the same")
    func sameForEveryChild() async throws {
        for months in [3, 20, 40, 80] {
            let sut = await makeSUT(months: months)
            let boys = sut.lookSection(for: sut.family.children[0])
            sut.family.children[0].gender = .girl
            #expect(sut.lookSection(for: sut.family.children[0]) == boys)
        }
    }

    @Test("Given each hair style, when asked whether a baby is offered it, then the answer is what HeroArt draws on one")
    func babyStylesAgreeWithHeroArt() async throws {
        let offered = try row("childHair", await makeSUT(months: 3)).options.map(\.id)

        for hair in ChildLook.Hair.allCases {
            let drawn = try #require(ChildLookChoice(ChildLook(hair: hair)).avatarFeatures.hair)
            #expect(offered.contains(hair.rawValue) == ChildFeatures.Hair.ofABaby.contains(drawn), "\(hair)")
        }
    }

    @Test("Given a baby stored with braids, when opening the look, then the menu still marks them and nothing is unsaved")
    func styleABabyCantWearStays() async throws {
        let sut = await makeSUT(months: 3, look: ChildLook(hair: .braids))

        let hair = try row("childHair", sut)

        #expect(hair.selectedID == "braids")
        #expect(hair.options.map(\.id) == ["automatic", "little", "short", "curly", "braids"])
        #expect(!sut.hasUnsavedChanges)
    }

    @Test("Given a child, when an option is chosen, then it shows, is unsaved work, and only that field is sent",
          arguments: [
              ("childHair", "curly", ChildField.hair, ChildLook(hair: .curly)),
              ("childHairColor", "red", .hairColor, ChildLook(hairColor: .red)),
              ("childAccessory", "none", .accessory, ChildLook(accessory: .off)),
              ("childGlasses", "round", .glasses, ChildLook(glasses: .round))
          ])
    func choiceIsOneChangedField(rowID: String, optionID: String, field: ChildField, look: ChildLook) async throws {
        let sut = await makeSUT(months: 40)

        select(optionID, in: rowID, sut)

        #expect(try row(rowID, sut).selectedID == optionID)
        #expect(sut.hasUnsavedChanges)
        #expect(await update.saved == nil)
        await sut.save()
        let saved = try #require(await update.saved)
        #expect(saved.changed.map(\.fields) == [[field]])
        #expect(saved.changed.first?.child.look == look)
        #expect(!sut.hasUnsavedChanges)
    }

    @Test("Given a child with every part chosen, when each goes back, then nothing is chosen any more")
    func backToNotChosen() async throws {
        let sut = await makeSUT(
            months: 40, look: ChildLook(hair: .afro, hairColor: .black, accessory: .off, glasses: .square)
        )

        for rowID in ["childHair", "childHairColor", "childAccessory"] { select("automatic", in: rowID, sut) }
        select("none", in: "childGlasses", sut)

        #expect(sut.family.children[0].look == .standard)
        await sut.save()
        let saved = try #require(await update.saved)
        #expect(saved.changed.map(\.fields) == [[.hair, .hairColor, .accessory, .glasses]])
        #expect(saved.changed.first?.child.look == ChildLook())
    }

    @Test("Given a child, when picking what is marked or an option that isn't offered, then nothing is unsaved")
    func markedOrUnknownChangesNothing() async throws {
        let sut = await makeSUT(months: 3)

        for rowID in try #require(sut.lookSection(for: sut.family.children[0])).rows.map(\.id) {
            select(try row(rowID, sut).selectedID, in: rowID, sut)
            select("mohawk", in: rowID, sut)
        }
        select("braids", in: "childHair", sut)
        select("automatic", in: "childGlasses", sut)
        select("short", in: "hair", sut)
        sut.selectLookOption(childID: UUID(), rowID: "childHair", optionID: "short")

        #expect(!sut.hasUnsavedChanges)
    }

    @Test("Given two children, when one's hair is chosen, then the other's look stays")
    func eachChildTheirOwn() async throws {
        let sut = makeSUT(profile: HeroStub.family)
        await sut.onAppear()

        select("curly", in: "childHair", sut, child: 1)

        #expect(sut.family.children.map(\.look.hair) == [nil, .curly])
        await sut.save()
        #expect(await update.saved?.changed.map(\.child.id) == [HeroStub.eleni.id])
    }

    @Test("Given a chosen look, when saving fails, then the page keeps it unsaved; trying again sends it")
    func failedSaveKeepsTheLook() async throws {
        let sut = await makeSUT(months: 40)
        select("headband", in: "childAccessory", sut)
        await update.failNext()

        await sut.save()

        #expect(sut.errorMessage == "Δεν αποθηκεύτηκε. Δοκίμασε ξανά.")
        #expect(sut.family.children[0].look.accessory == .headband)
        #expect(sut.hasUnsavedChanges)
        await sut.save()
        #expect(await update.saved?.changed.first?.child.look == ChildLook(accessory: .headband))
    }

    @Test("Given a child not born yet, then there is no look to choose until they are born")
    func notBorn() async throws {
        let sut = await makeSUT(months: nil)
        #expect(sut.lookSection(for: sut.family.children[0]) == nil)
        select("short", in: "childHair", sut)
        #expect(!sut.hasUnsavedChanges)

        sut.family.children[0].setBorn(true, now: HeroStub.today, in: sut.timeZone)

        #expect(try row("childHair", sut).selectedID == "automatic")
    }

    @Test("Given a child just added, when their hair is chosen and saved, then they are added with it")
    func addedChild() async throws {
        let sut = await makeSUT(months: 40)
        sut.addChild()
        sut.family.children[1].name = "Ελένη"

        select("curly", in: "childHair", sut, child: 1)
        await sut.save()

        #expect(await update.saved?.added.map(\.look) == [ChildLook(hair: .curly)])
    }
}

extension FamilyRemovedChildrenTests {
    @Test("Given a removed child with a look, when brought back, then they have it, and another's unsaved look stays unsaved")
    func broughtBackWithTheirLook() async {
        let look = ChildLook(hair: .pigtails, hairColor: .darkBlond, accessory: .off, glasses: .square)
        let birthDay = CalendarDay(HeroStub.today, in: .gmt).adding(months: -40)
        let mara = Child(name: "Μάρα", birthDay: birthDay, look: look)
        let petros = Child(name: "Πέτρος", birthDay: birthDay)
        let sut = makeSUT(FakeFamily(children: [(mara, true), (petros, false)]))
        await sut.onAppear()
        sut.selectLookOption(childID: petros.id, rowID: "childHair", optionID: "afro")

        await sut.bringBack(id: mara.id)

        #expect(sut.family.children.map(\.look) == [ChildLookChoice(look), ChildLookChoice(ChildLook(hair: .afro))])
        #expect(sut.hasUnsavedChanges)
        await sut.save()
        #expect(await update.saved?.changed.map(\.child.id) == [petros.id])
        #expect(await update.saved?.changed.map(\.fields) == [[.hair]])
    }
}

extension OnboardingViewModelTests {
    @Test("Given onboarding, when a child is entered, then their card has no look to choose and they are saved with none")
    func onboardingDoesNotAskForALook() async throws {
        let sut = makeSUT()
        await sut.onAppear()
        guard case .loaded(let content) = sut.state else {
            Issue.record("Expected loaded state, got \(sut.state)")
            return
        }
        // As the onboarding screen makes the card: it names no look, so the row isn't there.
        let card = ChildEditorCard(
            child: .constant(sut.family.children[0]), number: 1, labels: content.childEditor,
            latestBirthDate: sut.latestBirthDate, timeZone: sut.timeZone, onRemove: nil
        )
        #expect(card.look == nil)

        sut.family.children[0].name = "Νίκος"
        sut.continueToHero()
        sut.selectHero(id: "h-cool")
        await sut.finish()

        #expect(try #require(await save.saved).children.map(\.look) == [ChildLook()])
    }
}
