package com.billstracker.app.sms

import com.billstracker.app.model.Category
import com.billstracker.app.model.SourceType

/**
 * A spend (or, when [isCredit], money received) recognised from a bank / card / UPI / wallet SMS.
 * For income, [merchant] is who the money came from.
 */
data class ParsedSpend(
    val amount: Double,
    val merchant: String,
    val sourceType: SourceType,
    val bank: String?,
    val last4: String?,
    val isAtm: Boolean,
    val isCredit: Boolean = false,
    /** Income category picked from the SMS wording (salary, refund, interest…). */
    val incomeHint: Category? = null,
) {
    /** e.g. "HDFC Bank ••1234" or "UPI". */
    val sourceName: String
        get() = buildString {
            append(bank ?: sourceType.label)
            if (last4 != null) append(" ••").append(last4)
        }

    val suggestedCategory: Category
        get() = when {
            isCredit -> incomeHint ?: Category.OTHER_INCOME
            isAtm -> Category.CASH
            else -> CategoryGuesser.guess(merchant)
        }
}

/**
 * Reads Indian bank, credit card, UPI and wallet SMS alerts and pulls out the spend.
 * Pure Kotlin so it can be unit tested on the JVM.
 */
object SmsParser {

    private const val NUM = """([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    private val currencyAmount = Regex("""(?i)(?:rs\.?|inr|₹|rupees)\s*:?\s*$NUM""")
    private val bareAmount = Regex("""(?i)\b(?:debited|deducted|withdrawn|spent|paid|sent)\s+(?:by|for|of|with)?\s*$NUM""")

    private val strongDebit = Regex(
        """(?i)\b(debited|debit(?:ed)? of|spent|sent|paid|withdrawn|withdrawal|purchase[d]?|deducted|charged|debit by|used for|txn of|transaction of|dr\.?)(?![a-z])"""
    )
    private val creditWords = Regex("""(?i)\b(credited|received|deposited|refund(?:ed)?|cashback)\b""")
    private val instrument = Regex("""(?i)(a/c|acct|account|(?<![a-z])ac(?![a-z])|card|upi|vpa|wallet|bank|atm|neft|imps|rtgs|ref)""")

    private val ignorePatterns = Regex(
        """(?i)(\botp\b|one time password|verification code|will be debited|to be debited|is due|due date|due on|""" +
            """min(?:imum)? (?:amt|amount) due|total (?:amt|amount) due|payment due|bill generated|statement (?:for|is)|""" +
            """has requested|collect request|requested money|requesting|declined|\bfailed\b|unsuccessful|""" +
            """reversed|reversal|refund|cashback|e-?mandate.*(?:registered|created)|autopay.*(?:setup|registered))"""
    )

    private val last4Regex = Regex(
        """(?i)(?:a/c|acct|account|(?<![a-z])ac|card)\.?\s*(?:no\.?|number)?\s*(?:ending(?:\s+(?:with|in))?)?\s*[:\-]?\s*[x*•.]*\s*(\d{3,6})\b"""
    )

    private data class Bank(val name: String, val senderCodes: List<String>, val body: Regex)

    private fun bank(name: String, codes: List<String>, body: String) =
        Bank(name, codes, Regex("""(?i)\b(?:$body)\b"""))

    // Order matters: more specific names first.
    private val banks = listOf(
        bank("SBI Card", listOf("SBICRD", "SBIC"), "sbi ?card"),
        bank("HDFC Bank", listOf("HDFC"), "hdfc"),
        bank("ICICI Bank", listOf("ICICI"), "icici"),
        bank("Axis Bank", listOf("AXIS"), "axis"),
        bank("Kotak Bank", listOf("KOTAK", "KMBL"), "kotak"),
        bank("SBI", listOf("SBI", "SBIINB", "SBIUPI", "ATMSBI", "CBSSBI"), "sbi|state bank"),
        bank("Yes Bank", listOf("YESB", "YESBNK"), "yes ?bank"),
        bank("IDFC First", listOf("IDFC"), "idfc"),
        bank("IndusInd Bank", listOf("INDUS", "IBL"), "indusind"),
        bank("PNB", listOf("PNB", "PUNBNK"), "pnb|punjab national"),
        bank("Bank of Baroda", listOf("BOB", "BARODA"), "bob|bank of baroda|baroda"),
        bank("Canara Bank", listOf("CANBNK", "CANARA"), "canara"),
        bank("Union Bank", listOf("UNIONB", "UBOI", "UBI"), "union bank"),
        bank("IDBI Bank", listOf("IDBI"), "idbi"),
        bank("Federal Bank", listOf("FEDBNK", "FEDFIB", "FEDERAL"), "federal bank"),
        bank("AU Bank", listOf("AUBANK", "AUSFB"), "au bank|au small finance"),
        bank("RBL Bank", listOf("RBL"), "rbl"),
        bank("Standard Chartered", listOf("SCB", "STANCB", "SCBANK"), "standard chartered|stanchart"),
        bank("HSBC", listOf("HSBC"), "hsbc"),
        bank("Citi", listOf("CITI"), "citi ?bank|citi"),
        bank("Amex", listOf("AMEX"), "amex|american express"),
        bank("OneCard", listOf("ONECRD", "ONECARD"), "onecard|one card"),
        bank("slice", listOf("SLICE"), "slice"),
        bank("Jupiter", listOf("JUPITR", "JUPITER"), "jupiter"),
        bank("Paytm", listOf("PAYTM", "PYTM"), "paytm"),
        bank("Airtel Payments Bank", listOf("AIRBNK", "AIRTEL"), "airtel payments"),
        bank("Indian Bank", listOf("INDBNK", "INDIAN"), "indian bank"),
        bank("Bank of India", listOf("BOIIND", "BOI"), "bank of india|boi"),
        bank("Central Bank", listOf("CBOI", "CENTBK"), "central bank"),
        bank("UCO Bank", listOf("UCO"), "uco"),
        bank("Indian Overseas Bank", listOf("IOB"), "iob|indian overseas"),
        bank("DBS Bank", listOf("DBS", "DIGIBK"), "dbs|digibank"),
        bank("Bandhan Bank", listOf("BANDHN"), "bandhan"),
        bank("South Indian Bank", listOf("SIBSMS", "SIB"), "south indian bank"),
        bank("Federal Bank", listOf("FEDBK"), "fedbank"),
        bank("Karnataka Bank", listOf("KBL", "KTKBNK"), "karnataka bank"),
        bank("Karur Vysya Bank", listOf("KVB"), "kvb|karur vysya"),
        bank("City Union Bank", listOf("CUB"), "city union"),
        bank("TMB", listOf("TMB"), "tmb|tamilnad mercantile"),
        bank("PhonePe", listOf("PHONPE", "PHONEPE"), "phonepe"),
        bank("Amazon Pay", listOf("AMZPAY", "AMAZON"), "amazon ?pay"),
        bank("MobiKwik", listOf("MOBIKW"), "mobikwik"),
    )

    // Merchant patterns, most reliable first.
    private val vpaPattern = Regex("""(?i)\bvpa\s*:?\s*([a-z0-9.\-_]+@[a-z0-9]+)""")
    private val upiPathPattern = Regex("""(?i)upi/(?:p2[am]|dr|mb)/\d+/([a-z0-9 .&'_@-]+)""")
    /** ICICI: "debited for Rs 1,000.00 on 05-Dec-26; GROWW INVEST TECH credited." */
    private val creditedPayee = Regex("""(?i);\s*([a-z][a-z0-9 .&'*_-]{1,40}?)\s+credited\b""")
    /** Auto-debits and dividends: "ACH D- INDIAN CLEARING CORP-0001", "InfoACH*Zerodha", "NACH MANDATE of BSE LTD". */
    private val achName = Regex(
        """(?i)(?:(?<![a-z])|(?<=info))n?ach(?![a-z])[\s*:/.-]*(?:(?:dr|d|debit|cr|c|credit)(?![a-z])[\s*:/.-]*)?""" +
            """(?:tp\s+ach\s+)?(?:mandate\s+(?:of|for)\s+)?(?!(?:of|for|by|on|rs|inr|mandate|ref|txn)\b)([a-z][a-z0-9 .&'_]{2,40})"""
    )
    private val merchantPatterns = listOf(
        Regex("""(?i)\b(?:at|@)\s+([a-z0-9][a-z0-9 .&'*_@/-]{1,40})"""),
        Regex("""(?i)\b(?:trf to|transferred to|transfer to|paid to|sent to|to)\s+([a-z0-9][a-z0-9 .&'*_@-]{1,40})"""),
        Regex("""(?i)\bon\s+([a-z][a-z0-9 .&'*_-]{1,40})"""),
        Regex("""(?i)\b(?:towards|for)\s+([a-z][a-z0-9 .&'*_-]{1,40})"""),
        Regex("""(?i)\binfo:?\s*([a-z0-9 .&*/_-]{2,40})"""),
    )
    private val stopTokens = Regex(
        """(?i)\s+(?:on|ref|ref\.?no|refno|rrn|avl|avbl|bal|not|if|via|using|thru|through|txn|from|info|call|sms|dated|date|with|by|is|has|and|for|upi|imps|neft|-)(?=\s|[:.\-]|$)|[;,()\n]|\.\s|\.$|\s{2,}|\s-\s"""
    )
    private val junkMerchant = Regex(
        """(?i)^(your|you|a/c|ac|account|card|credit card|debit card|bank|rs|inr|the|vpa|upi|ref|txn|mobile|net ?banking|date|dispute.*|(?:rs|inr)\.?\s*\d.*|\d.*)$"""
    )
    private val email = Regex("""(?i)^\S+@[a-z0-9-]+(?:\.[a-z0-9-]+)*\.(?:com|in|co|org|net|bank)\b""")
    private val instrumentWords = Regex("""(?i)\b(a/c|account|acct|card|your|bank a/c)\b""")
    private val dateLike = Regex("""(?i)^\d{1,2}[-/ ]?(?:\d{1,2}|jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)""")

    /** True for names that older versions made up from bits of the SMS, or used when they found no payee. */
    fun isMisread(merchant: String): Boolean = misread.containsMatchIn(merchant.trim())
    private val misread = Regex("""(?i)^(?:(?:rs|inr)\.?\s*\d.*|dispute.*|n?ach\b.*|bil\*.*|bank debit|bank credit)$""")

    /** A spend or, failing that, money received. */
    fun parseAny(sender: String?, body: String): ParsedSpend? = parse(sender, body) ?: parseCredit(sender, body)

    // ---- Money received ----

    private val creditVerb = Regex(
        """(?i)\b(credited|deposited|received|refund(?:ed)?|cashback|reversed|reversal|added to (?:your )?(?:a/c|account|wallet))\b"""
    )
    private val debitVerb = Regex("""(?i)\b(debited|spent|withdrawn|sent|paid|purchase[d]?|deducted)\b""")
    private val refundWords = Regex("""(?i)\b(refund(?:ed)?|cashback|reversed|reversal)\b""")
    private val creditIgnore = Regex(
        """(?i)(\botp\b|one time password|verification code|will be credited|to be credited|shall be credited|would be credited|""" +
            """received towards|towards your (?:\w+ )*(?:credit )?card|credit card payment|payment (?:of .{0,30})?(?:has been |is |was )?received|""" +
            """received (?:your |the )?payment|thank you for (?:your |the )?payment|bill payment|""" +
            """has requested|collect request|requested money|requesting|declined|\bfailed\b|unsuccessful|""" +
            """\boffer\b|eligible|pre-?approved|\bapply\b|\bwin\b|\bwon\b|up ?to rs|upto|\bget rs|loan of|reward points?)"""
    )
    private val creditAmount = Regex("""(?i)\b(?:credited|deposited|received)\s+(?:by|for|of|with)?\s*$NUM""")
    private val neftPayer = Regex("""(?i)\b(?:neft|imps|rtgs)[ -]?cr-[a-z0-9]+-([a-z][a-z0-9 .&']{1,40})""")
    private val payerPatterns = listOf(
        Regex("""(?i)\bfrom\s+([a-z0-9][a-z0-9 .&'*_@-]{1,40})"""),
        Regex("""(?i)\bby\s+([a-z][a-z0-9 .&'*_@-]{1,40})"""),
        Regex("""(?i)\binfo:?\s*([a-z0-9 .&*/_-]{2,40})"""),
    )
    private val salaryWords = Regex("""(?i)\b(salary|sal(?:ary)? for|payroll|\bsal\b)""")
    private val interestWords = Regex("""(?i)\b(interest|int\.? ?(?:pd|paid|cr)|dividend|div\b)""")

    // Patterns used while reading each SMS. Built once, because hundreds of messages are read in a row.
    private val spaces = Regex("""\s+""")
    private val debitCardWords = Regex("""debit card|\bdc\b""")
    private val cardWords = Regex("""credit card|creditcard|\bcard\b""")
    private val walletWords = Regex("""wallet|amazon ?pay balance|mobikwik|freecharge""")
    private val upiWords = Regex("""\bupi\b|\bvpa\b|@[a-z]{2,}""")
    private val notAPayer = Regex("""(?i)^(neft|imps|rtgs|upi|transfer|cash|a/c linked.*|linked.*|(?:rs|inr)\.?\s*\d.*)$""")
    private val spentWords = Regex("""(?i)\b(debited|spent|withdrawn|sent|paid|purchase|deducted)\b""")
    private val atmWord = Regex("""\batm\b""")
    private val cashWords = Regex("""withdrawn|withdrawal|cash""")
    private val creditCardWords = Regex("""credit card|creditcard|\bcc\b|avl lmt|avl limit|available limit|credit limit""")
    private val anyCardWord = Regex("""\bcard\b""")
    private val balanceWords = Regex("""bal|limit|lmt|avl|available|outstanding""")
    private val vpaSeparators = Regex("""[._\-]""")
    private val longNumber = Regex("""\d{4,}""")

    private const val LOAN_ACCOUNT = """loan\s*(?:a/c|account|acct|ac|no)(?![a-z])"""
    private val creditedToLoan = Regex(
        // "credited to your Home Loan A/c XX12", but not "credited to your A/c XX34 from loan account XX12"
        """(?i)\b(?:credited|deposited|received|added)\b.{0,60}?\b(?:to|in|into|towards|against)\s+(?:(?!from\b|account\b|acct\b|ac\b)[a-z]+\s+){0,5}$LOAN_ACCOUNT""" +
            // "Your loan account XX12 has been credited with"
            """|(?<!from )(?<!from your )(?<!from the )\b$LOAN_ACCOUNT[^,;]{0,30}?\bcredited\b(?!\s+(?:to|in|into)\b)"""
    )
    private val loanPaidOut = Regex("""(?i)\bdisburs""")

    /** The user's own repayment reaching their loan account. The debit from their bank is the spend; this is not income. */
    fun isLoanRepayment(body: String): Boolean {
        val text = body.replace('\n', ' ').replace(spaces, " ")
        return creditedToLoan.containsMatchIn(text) && !loanPaidOut.containsMatchIn(text)
    }

    /** Reads an SMS that says money came in (credited / received / refund). Returns null for anything else. */
    fun parseCredit(sender: String?, body: String): ParsedSpend? {
        val text = body.replace('\n', ' ').replace(spaces, " ").trim()
        if (text.isEmpty()) return null
        if (creditIgnore.containsMatchIn(text)) return null
        if (!creditVerb.containsMatchIn(text)) return null
        if (isLoanRepayment(text)) return null
        val isRefund = refundWords.containsMatchIn(text)
        // "Debited from your a/c and credited to X" is a spend, unless it is a refund of an earlier purchase.
        if (debitVerb.containsMatchIn(text) && !isRefund) return null
        if (!instrument.containsMatchIn(text)) return null

        val amount = findAmount(text)
            ?: creditAmount.find(text)?.groupValues?.get(1)?.replace(",", "")?.trimEnd('.')?.toDoubleOrNull()
            ?: return null
        if (amount <= 0.0) return null

        val lower = text.lowercase()
        val sourceType = when {
            debitCardWords.containsMatchIn(lower) -> SourceType.DEBIT_CARD
            cardWords.containsMatchIn(lower) -> SourceType.CREDIT_CARD
            walletWords.containsMatchIn(lower) -> SourceType.WALLET
            upiWords.containsMatchIn(lower) -> SourceType.UPI
            else -> SourceType.BANK_ACCOUNT
        }
        val hint = when {
            isRefund -> Category.REFUNDS
            salaryWords.containsMatchIn(text) -> Category.SALARY
            interestWords.containsMatchIn(text) -> Category.INTEREST
            else -> Category.RECEIVED
        }
        val bank = detectBank(sender, text)
        val last4 = last4Regex.find(text)?.groupValues?.get(1)?.takeLast(4)
        val refundFrom = if (isRefund) merchantPatterns.first().find(text)?.let { clean(it.groupValues[1]) } else null
        val payer = refundFrom ?: findPayer(text) ?: when {
            isRefund -> "Refund"
            hint == Category.SALARY -> "Salary"
            hint == Category.INTEREST -> "Interest"
            sourceType == SourceType.UPI -> "UPI received"
            else -> "Bank credit"
        }
        return ParsedSpend(amount, payer, sourceType, bank, last4, isAtm = false, isCredit = true, incomeHint = hint)
    }

    private fun findPayer(text: String): String? {
        vpaPattern.find(text)?.let { m -> cleanVpa(m.groupValues[1])?.let { return it } }
        upiPathPattern.find(text)?.let { m -> clean(m.groupValues[1])?.let { return it } }
        neftPayer.find(text)?.let { m -> clean(m.groupValues[1])?.let { return it } }
        achName.find(text)?.let { m -> clean(m.groupValues[1])?.let { return it } }
        for (p in payerPatterns) {
            for (m in p.findAll(text)) {
                val raw = m.groupValues[1]
                if (email.containsMatchIn(raw)) continue
                if (raw.contains('@')) {
                    cleanVpa(raw.trim().split(' ').first())?.let { return it }
                    continue
                }
                if (dateLike.containsMatchIn(raw.trim())) continue
                val candidate = clean(raw) ?: continue
                if (instrumentWords.containsMatchIn(candidate)) continue
                if (notAPayer.matches(candidate)) continue
                return candidate
            }
        }
        return null
    }

    // ---- Spends ----

    fun parse(sender: String?, body: String): ParsedSpend? {
        val text = body.replace('\n', ' ').replace(spaces, " ").trim()
        if (text.isEmpty()) return null
        if (ignorePatterns.containsMatchIn(text)) return null
        val hasDebit = strongDebit.containsMatchIn(text)
        if (!hasDebit) return null
        // "credited" alone means money came in; with a debit word it is usually "debited from X and credited to Y".
        if (creditWords.containsMatchIn(text) && !spentWords.containsMatchIn(text)) return null
        if (!instrument.containsMatchIn(text)) return null

        val amount = findAmount(text) ?: return null
        if (amount <= 0.0) return null

        val lower = text.lowercase()
        val isAtm = atmWord.containsMatchIn(lower) &&
            cashWords.containsMatchIn(lower)

        val sourceType = when {
            debitCardWords.containsMatchIn(lower) -> SourceType.DEBIT_CARD
            isAtm -> SourceType.DEBIT_CARD
            creditCardWords.containsMatchIn(lower) -> SourceType.CREDIT_CARD
            anyCardWord.containsMatchIn(lower) -> SourceType.CREDIT_CARD
            walletWords.containsMatchIn(lower) -> SourceType.WALLET
            upiWords.containsMatchIn(lower) -> SourceType.UPI
            else -> SourceType.BANK_ACCOUNT
        }

        val bank = detectBank(sender, text)
        val last4 = last4Regex.find(text)?.groupValues?.get(1)?.takeLast(4)
        val merchant = when {
            isAtm -> "ATM withdrawal"
            else -> findMerchant(text) ?: when (sourceType) {
                SourceType.UPI -> "UPI payment"
                SourceType.CREDIT_CARD, SourceType.DEBIT_CARD -> "Card payment"
                SourceType.WALLET -> "Wallet payment"
                else -> "Bank debit"
            }
        }
        return ParsedSpend(amount, merchant, sourceType, bank, last4, isAtm)
    }

    private fun findAmount(text: String): Double? {
        for (m in currencyAmount.findAll(text)) {
            val before = text.substring(maxOf(0, m.range.first - 25), m.range.first).lowercase()
            if (balanceWords.containsMatchIn(before)) continue
            return m.groupValues[1].replace(",", "").toDoubleOrNull() ?: continue
        }
        return bareAmount.find(text)?.groupValues?.get(1)?.replace(",", "")?.trimEnd('.')?.toDoubleOrNull()
    }

    private fun detectBank(sender: String?, text: String): String? {
        if (sender != null) {
            // "VM-HDFCBK-S" -> "HDFCBK"
            val code = sender.uppercase().split('-').filter { it.any(Char::isLetter) }
                .maxByOrNull { it.length } ?: ""
            if (code.isNotEmpty()) {
                banks.firstOrNull { b -> b.senderCodes.any { code.startsWith(it) || (it.length >= 4 && code.contains(it)) } }
                    ?.let { return it.name }
            }
        }
        return banks.firstOrNull { it.body.containsMatchIn(text) }?.name
    }

    private fun findMerchant(text: String): String? {
        vpaPattern.find(text)?.let { m -> cleanVpa(m.groupValues[1])?.let { return it } }
        upiPathPattern.find(text)?.let { m -> clean(m.groupValues[1])?.let { return it } }
        creditedPayee.find(text)?.let { m -> clean(m.groupValues[1])?.let { return it } }
        achName.find(text)?.let { m ->
            // Say it was an auto-debit unless the name alone tells what it is for.
            clean(m.groupValues[1])?.let { return if (CategoryGuesser.guess(it) == Category.OTHERS) "NACH $it" else it }
        }
        for (p in merchantPatterns) {
            for (m in p.findAll(text)) {
                val raw = m.groupValues[1]
                if (email.containsMatchIn(raw)) continue
                if (raw.contains('@')) {
                    cleanVpa(raw.trim().split(' ').first())?.let { return it }
                    continue
                }
                if (dateLike.containsMatchIn(raw.trim())) continue
                val candidate = clean(raw) ?: continue
                if (instrumentWords.containsMatchIn(candidate)) continue
                return candidate
            }
        }
        return null
    }

    private fun clean(raw: String): String? {
        var s = raw.trim()
        stopTokens.find(s)?.let { s = s.substring(0, it.range.first) }
        s = s.trim().trim('.', '-', '/', ':', '*', '\'').trim()
        // Info: UPI/SWIGGY/1234 -> SWIGGY
        if (s.contains('/')) s = s.split('/').lastOrNull { part -> part.count(Char::isLetter) >= 2 }?.trim() ?: s
        if (s.length < 2 || s.none(Char::isLetter)) return null
        if (junkMerchant.matches(s)) return null
        return prettify(s)
    }

    private fun cleanVpa(vpa: String): String? {
        val handle = vpa.substringBefore('@')
        var name = handle.replace(vpaSeparators, " ")
            .replace(longNumber, " ")
            .split(' ')
            .filter { it.isNotBlank() && it.lowercase() !in setOf("upi", "pay", "payment", "payments", "paytmqr", "qr", "bharatpe", "ok", "rzp", "razorpay", "yespay", "mab") }
            .joinToString(" ")
            .trim()
        if (name.count(Char::isLetter) < 2) return if (handle.isNotBlank()) "UPI payment" else null
        if (name.length > 30) name = name.take(30).trim()
        return prettify(name)
    }

    private fun prettify(s: String): String {
        val words = s.split(' ').filter { it.isNotBlank() }
        val mixed = s.any(Char::isUpperCase) && s.any(Char::isLowerCase)
        return if (mixed) words.joinToString(" ")
        else words.joinToString(" ") { w ->
            if (w.length <= 3 && w.all { it.isLetter() } && w == w.uppercase() && w.length > 1 && w.lowercase() !in setOf("the", "and", "pvt", "ltd"))
                w // keep short acronyms like KFC, IRCTC-ish
            else w.lowercase().replaceFirstChar { it.titlecase() }
        }
    }
}

/** Guesses a spend category from the merchant name using keyword rules. */
object CategoryGuesser {
    private val rules: List<Pair<Category, Regex>> = listOf(
        Category.FOOD to "swiggy|zomato|restaurant|restro|cafe|caf[eé]|coffee|starbucks|ccd|domino'?s|pizza|mcdonald'?s|kfc|burger|eatsure|barbeque|biryani|food|foods|dine|dining|bakery|bakers|chai|tea|juice|subway|haldiram|eatfit|box8|faasos|behrouz|dunkin|baskin|ice cream|sweets",
        Category.GROCERIES to "bigbasket|big basket|blinkit|zepto|instamart|dmart|d mart|grofers|jiomart|reliance fresh|reliance smart|more retail|grocery|groceries|supermarket|super market|kirana|milk|dairy|nature'?s basket|spencer'?s|ratnadeep|vegetables|fruits|bbdaily|milkbasket|country delight",
        Category.FUEL to "petrol|fuel|hpcl|bpcl|indian oil|iocl|ioc|shell|bharat petroleum|hindustan petroleum|filling station|fuels|petroleum|service station",
        Category.TRANSPORT to "uber|ola|olacabs|rapido|metro|namma yatri|blusmart|parking|fastag|toll|auto|cab|cabs|taxi|bmtc|best bus|ksrtc|tsrtc|apsrtc",
        Category.TRAVEL to "irctc|makemytrip|make my trip|goibibo|cleartrip|yatra|indigo|air india|vistara|akasa|spicejet|oyo|airbnb|booking\\.com|redbus|agoda|ixigo|easemytrip|hotel|hotels|resort|airlines|airways|travels",
        Category.BILLS to "electricity|bescom|tneb|tangedco|mseb|mahadiscom|kseb|bses|tata power|adani electricity|cesc|airtel|jio|vodafone|vi|bsnl|act fibernet|hathway|broadband|recharge|dth|tata ?sky|tata play|dish tv|gas|indane|bharat ?gas|hp gas|water|postpaid|prepaid|bill ?desk|billdesk|bill|bills|insurance|lic|premium|policy|mobile",
        Category.RENT to "rent|nobroker|no broker|landlord|housing|maintenance|society|apartment|nestaway|furlenco|urban ladder|pepperfry",
        Category.ENTERTAINMENT to "netflix|prime video|primevideo|hotstar|disney|spotify|youtube|bookmyshow|book my show|pvr|inox|cinepolis|sonyliv|zee5|jiocinema|jio cinema|gaana|wynk|steam|playstation|xbox|gaming|games|movies|apple\\.com|google play",
        Category.HEALTH to "pharmacy|pharma|chemist|medical|medicals|apollo|medplus|1mg|tata 1mg|pharmeasy|netmeds|hospital|clinic|diagnostic|diagnostics|lab|labs|doctor|dr|practo|cult\\.?fit|cultfit|gym|fitness|healthkart|dental|healthcare",
        Category.EDUCATION to "school|college|university|udemy|coursera|byju'?s|unacademy|vedantu|fees|tuition|academy|books|bookstore|stationery|edtech|upgrad|simplilearn",
        Category.SHOPPING to "amazon|flipkart|myntra|ajio|meesho|nykaa|tata ?cliq|croma|reliance digital|decathlon|ikea|lifestyle|pantaloons|westside|max fashion|zara|h&m|uniqlo|trends|shoppers stop|mall|store|stores|mart|retail|fashion|apparel|electronics|snapdeal|firstcry|lenskart|bewakoof|boat|apple",
        // Before EMI: mutual fund SIPs are collected by these clearing houses through ACH / NACH.
        Category.INVESTMENTS to "indian clearing corp(?:oration)?(?: ltd| limited)?|iccl|nsccl|nse clearing|bse(?: ltd| limited)?|bse star|cams|mf|amc|mutual fund|mutual funds|sip",
        Category.EMI to "emi|loan|bajaj finserv|bajaj finance|home credit|nach|ach|finance|lending|kreditbee|moneyview|navi|cred",
        Category.INVESTMENTS to "zerodha|groww|upstox|mutual fund|mutual funds|sip|nps|ppf|kuvera|smallcase|indmoney|angel ?one|paytm money|etmoney|coin by zerodha|icici direct|hdfc securities|5paisa|dhan",
        Category.PERSONAL_CARE to "salon|spa|urban company|urbanclap|lakme|barber|parlour|parlor|beauty|naturals|grooming|unisex",
        Category.GIFTS to "gift|gifts|donation|donate|temple|charity|trust|church|mosque|gurudwara|ferns|fnp|igp",
        Category.CASH to "atm|cash withdrawal|atm withdrawal",
    ).map { (cat, words) -> cat to Regex("""(?i)(?<![a-z0-9])(?:$words)(?![a-z0-9])""") }

    fun guess(merchant: String): Category =
        rules.firstOrNull { it.second.containsMatchIn(merchant) }?.first ?: Category.OTHERS
}
