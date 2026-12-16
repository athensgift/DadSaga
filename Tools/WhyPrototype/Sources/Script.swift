/// The four things of the night. A way through the story is their letters in the order he used them.
enum Thing: String, CaseIterable {
    case bucket = "B", teddy = "T", box = "M", stick = "S"
}

/// Story 1 of the design's §5, whole: 26 lines, drafts, as written there. And the hints, which are the prototype's own.
enum Script {
    /// The question after each way so far.
    static let why = [
        "": "Το φωτάκι ανάβει, ο ύπνος όχι. Κοιτάζει το παράθυρο. Γιατί έχει νύχτα;",
        "B": "Κοιτάζει τον κουβά. Και ποιος τον έβαλε εκεί;",
        "BT": "Κοιτάζει τα μάτια του αρκούδου. Ορθάνοιχτα. Τότε γιατί δεν κοιμάται;",
        "BM": "Κοιτάζει το χερούλι. Ναι, αλλά ποιος;",
        "T": "Κοιτάζει τον αρκούδο. Και γιατί στάθηκε εκεί;",
        "TB": "Κοιτάζει τον κουβά στο κεφάλι του. Και γιατί φοράει κουβά;",
        "TM": "Κοιτάζει τον αρκούδο που χορεύει. Και γιατί χορεύει τέτοια ώρα;"
    ]

    /// His answer, once the last thing has done what it does.
    static let tale = [
        "B": "Λες: κάποιος έβαλε έναν κουβά μπροστά στον ήλιο. Ήλιος: η κουκουβάγια.",
        "BT": "Λες: αυτός. Ήθελε να κοιμηθεί, και το φως τον χτυπούσε στα μάτια.",
        "BTM": "Λες: γιατί κάποιος δίπλα του παίζει μουσική. Όλη νύχτα.",
        "BTS": "Λες: γιατί κάποιος του χτυπάει τον κουβά. Τοκ, τοκ, όλη νύχτα.",
        "BM": "Λες: αυτός που κουρδίζει τη νύχτα. Κάθε βράδυ, έτσι.",
        "BMT": "Λες: αυτός. Κάθε βράδυ. Γι' αυτό έχει αυτό το βλέμμα.",
        "BMS": "Λες: εγώ. Με το ξυλάκι, από εδώ, για να μη σηκώνομαι.",
        "T": "Λες: ένας αρκούδος στάθηκε μπροστά στον ήλιο. Ήλιος: η κουκουβάγια.",
        "TB": "Λες: δεν έβλεπε πού πήγαινε. Φορούσε κουβά.",
        "TBM": "Λες: για να μην ακούει τη μουσική. Δεν του αρέσει το τραγούδι.",
        "TBS": "Λες: δεν είναι καπέλο. Είναι τύμπανο. Τοκ, τοκ.",
        "TM": "Λες: χορεύει. Όποιος χορεύει δεν κοιτάζει πού στέκεται.",
        "TMB": "Λες: γιατί η μουσική δεν έχει κουμπί. Έχει μόνο κουβά.",
        "TMS": "Λες: γιατί κάποιος γυρίζει το χερούλι από μακριά. Δεν λέω ποιος."
    ]

    static let asks = "Αφήνεις τα πράγματα κάτω. «Εσύ τι λες; Γιατί έχει νύχτα;»"

    static func theirs(_ first: Thing) -> String {
        first == .bucket
            ? "Η δική του εξήγηση: έχει νύχτα για να φαίνονται τα αστέρια."
            : "Η δική του εξήγηση: νύχτα έχει μόνο η πλάτη του. Η μύτη του έχει μέρα."
    }

    static func owl(_ first: Thing) -> String {
        first == .bucket
            ? "Η κουκουβάγια: «Νύχτα είναι η σκιά της ίδιας της Γης. Ο κουβάς ήταν κοντά.»"
            : "Η κουκουβάγια: «Έτσι κι η Γη: μισή μέρα, μισή νύχτα. Και γυρίζει.»"
    }

    static let takeHint = "Πάρε ένα από τα δύο. Άφησέ το στο φως."

    static func hint(_ need: Need) -> String? {
        switch need {
        case .none: nil
        case .turn: "Γύρισε το χερούλι, γύρω γύρω."
        case .knock: "Χτύπα τον κουβά με το ξυλάκι."
        case .push: "Σπρώξε το χερούλι με το ξυλάκι."
        }
    }
}

/// What a thing still asks of his finger once it is at the light.
enum Need {
    case none, turn, knock, push

    init(_ way: String) {
        switch way {
        case "BTM", "BM", "BMT", "TBM", "TM": self = .turn
        case "BTS", "TBS": self = .knock
        case "BMS", "TMS": self = .push
        default: self = .none
        }
    }

    /// One full turn, two knocks, four pushes.
    var times: Int { self == .knock ? 2 : 4 }
}
