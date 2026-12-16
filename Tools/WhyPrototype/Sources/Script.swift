/// Eight lines, drafts, not reviewed.
enum Script {
    struct Round {
        let kind: Kind
        let why: String
        let tale: String
    }

    static let rounds = [
        Round(kind: .sun,
              why: "Κοιτάζει έξω. Το ξέρεις αυτό το βλέμμα. Γιατί έχει νύχτα;",
              tale: "Τα αστέρια σου έγιναν ήλιος με σκούφο. Άρα, λες, ο ήλιος πήγε για ύπνο."),
        Round(kind: .moon,
              why: "Τώρα κοιτάζει το φεγγάρι. Αν ο ήλιος κοιμάται, αυτό γιατί είναι ξύπνιο;",
              tale: "Ένα φεγγάρι με μαξιλάρι και μάτια ορθάνοιχτα. Λες: κοιμήθηκε το μεσημέρι."),
        Round(kind: .cloud,
              why: "Κοιτάζει τα ανοιχτά του μάτια. Γιατί δεν του λέει κανείς «κλείσε τα μάτια»;",
              tale: "Ένα σύννεφο. Λες: του το λένε κάθε βράδυ. Απαντάει «άλλο ένα σύννεφο»."),
        // The design's fourth figure is a glass, and the prototype has three: the sun again, on other lines.
        Round(kind: .sun,
              why: "Τώρα κοιτάζει το σύννεφο. Κι αυτό, γιατί δεν πάει για ύπνο;",
              tale: "Πάλι ο ήλιος με τον σκούφο. Λες: διψάει, και το σύννεφο του πάει νερό.")
    ]
}
