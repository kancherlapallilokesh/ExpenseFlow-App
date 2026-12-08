package com.ai.expenseflow.utils

object CategorySuggester {

    private val rules: Map<String, List<String>> = mapOf(
        "Food" to listOf(
            "swiggy", "zomato", "mcdonalds", "kfc", "pizza", "burger", "restaurant",
            "cafe", "coffee", "lunch", "dinner", "breakfast", "food", "eat", "biryani",
            "hotel", "dhaba", "snack", "tea", "chai", "juice", "dosa", "idli",
            "dominos", "subway", "starbucks", "barbeque", "bbq", "noodles", "pasta",
            "haldirams", "bikanervala", "paratha", "roti", "sabzi", "sweet", "bakery",
            "ice cream", "maggi", "instamart"
        ),
        "Travel" to listOf(
            "uber", "ola", "rapido", "bus", "train", "flight", "ticket", "cab",
            "auto", "metro", "travel", "toll", "parking", "irctc", "indigo", "spicejet",
            "makemytrip", "goibibo", "redbus", "taxi", "rickshaw", "airways",
            "vistara", "airindia", "airport"
        ),
        "Shopping" to listOf(
            "amazon", "flipkart", "myntra", "meesho", "clothes", "shirt", "shoes",
            "shopping", "mall", "market", "grocery", "bigbasket", "blinkit", "zepto",
            "dress", "jeans", "watch", "bag", "wallet", "accessories", "ajio",
            "nykaa", "purplle", "tshirt", "saree", "kurta", "dunzo", "swiggy instamart",
            "supermarket", "reliance mart", "dmart", "big bazaar"
        ),
        "Fuel" to listOf(
            "petrol", "diesel", "fuel", "cng", "gas", "pump", "bpcl", "hpcl",
            "iocl", "indian oil", "bharat petroleum", "shell", "reliance petrol"
        ),
        "Health" to listOf(
            "medicine", "doctor", "hospital", "pharmacy", "gym", "fitness", "health",
            "clinic", "medical", "apollo", "chemist", "tablet", "capsule",
            "diagnostic", "lab", "scan", "xray", "blood test", "consultation",
            "netmeds", "pharmeasy", "1mg", "physio", "yoga", "medplus", "wellness"
        ),
        "Education" to listOf(
            "school", "college", "course", "book", "tuition", "exam", "fee", "udemy",
            "coaching", "stationery", "notebook", "education", "class",
            "library", "coursera", "byju", "unacademy", "degree", "pen", "pencil",
            "skillshare", "study"
        ),
        "Bills" to listOf(
            "electricity", "water", "internet", "wifi", "mobile", "recharge", "bill",
            "rent", "emi", "insurance", "subscription", "broadband", "airtel", "jio",
            "bsnl", "vodafone", "vi", "postpaid", "prepaid", "tax",
            "maintenance", "society", "cable", "lic", "premium"
        ),
        "Entertainment" to listOf(
            "netflix", "prime", "hotstar", "spotify", "youtube", "movie", "cinema",
            "game", "theatre", "concert", "event", "disney", "zee5", "sonyliv",
            "apple music", "gaming", "playstation", "steam", "bookmyshow", "pvr",
            "inox", "amusement", "arcade"
        )
    )

    fun suggest(title: String): String? {
        if (title.length < 3) return null
        val lower = title.lowercase().trim()
        for ((category, keywords) in rules) {
            if (keywords.any { lower.contains(it) }) return category
        }
        return null
    }
}
