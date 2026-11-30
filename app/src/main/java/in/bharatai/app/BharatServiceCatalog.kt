package `in`.bharatai.app

/**
 * Nationwide public-service catalogue and deterministic intent router.
 *
 * This catalogue only identifies a service family. It does not assert that a
 * portal is currently accepting applications or that a user is eligible.
 * The agent must resolve the current official portal/notice before acting.
 */
internal object BharatServiceCatalog {
    enum class Category {
        RECRUITMENT, IDENTITY, CERTIFICATES, EDUCATION, SOCIAL_SECURITY,
        FARMER, LABOUR, TRANSPORT, TAX, CIVIC, HEALTH, BUSINESS, UTILITIES,
        STATE_SERVICE, OTHER
    }

    data class Service(
        val id: String,
        val nameHindi: String,
        val nameEnglish: String,
        val category: Category,
        val aliases: List<String>,
        val needsOfficialNotice: Boolean = false,
        val needsPersonalDocuments: Boolean = true,
        val userApprovalPoints: Set<String> = setOf("review", "payment_if_any", "final_submit")
    )

    data class Match(val service: Service, val matchedTerms: List<String>, val confidence: Int)

    val services: List<Service> = listOf(
        Service("recruitment", "सरकारी भर्ती और नौकरी", "Government recruitment", Category.RECRUITMENT,
            listOf("bharti", "भर्ती", "job form", "सरकारी नौकरी", "army", "सेना", "agniveer", "railway", "रेलवे", "ssc", "upsc", "police", "दिल्ली पुलिस", "reet", "patwari", "teacher", "शिक्षक"), true),
        Service("pan", "पैन कार्ड", "PAN services", Category.IDENTITY,
            listOf("pan", "पैन", "pan card", "पैन कार्ड", "pan correction", "पैन सुधार", "pan status")),
        Service("aadhaar", "आधार सेवाएँ", "Aadhaar services", Category.IDENTITY,
            listOf("aadhaar", "आधार", "uidai", "आधार अपडेट", "aadhaar update", "आधार डाउनलोड")),
        Service("voter", "मतदाता पहचान पत्र", "Voter services", Category.IDENTITY,
            listOf("voter", "मतदाता", "वोटर कार्ड", "epic", "voter id")),
        Service("passport", "पासपोर्ट", "Passport services", Category.IDENTITY,
            listOf("passport", "पासपोर्ट", "passport renewal")),
        Service("birth-death", "जन्म और मृत्यु प्रमाणपत्र", "Birth/death certificates", Category.CERTIFICATES,
            listOf("birth certificate", "जन्म प्रमाणपत्र", "जन्म प्रमाण पत्र", "death certificate", "मृत्यु प्रमाणपत्र")),
        Service("caste", "जाति प्रमाणपत्र", "Caste certificate", Category.CERTIFICATES,
            listOf("caste", "जाति", "जाति प्रमाणपत्र", "sc certificate", "st certificate", "obc certificate")),
        Service("income", "आय प्रमाणपत्र", "Income certificate", Category.CERTIFICATES,
            listOf("income certificate", "आय प्रमाणपत्र", "आय प्रमाण पत्र")),
        Service("domicile", "निवास/मूल निवासी प्रमाणपत्र", "Domicile/residence certificate", Category.CERTIFICATES,
            listOf("domicile", "मूल निवासी", "निवास प्रमाणपत्र", "residence certificate")),
        Service("scholarship", "छात्रवृत्ति", "Scholarships", Category.EDUCATION,
            listOf("scholarship", "छात्रवृत्ति", "छात्रवृत्ति फॉर्म", "शिक्षा सहायता")),
        Service("admission", "प्रवेश और परीक्षा आवेदन", "Admissions and exam applications", Category.EDUCATION,
            listOf("admission", "प्रवेश", "entrance exam", "परीक्षा फॉर्म", "exam form", "university form"), true),
        Service("pension", "पेंशन और सामाजिक सुरक्षा", "Pension/social security", Category.SOCIAL_SECURITY,
            listOf("pension", "पेंशन", "वृद्धावस्था पेंशन", "विधवा पेंशन", "दिव्यांग पेंशन")),
        Service("ration", "राशन कार्ड और खाद्य सेवाएँ", "Ration and food services", Category.CIVIC,
            listOf("ration", "राशन कार्ड", "खाद्य सुरक्षा", "nfsa")),
        Service("farmer", "किसान योजनाएँ", "Farmer schemes", Category.FARMER,
            listOf(" किसान", "kisan", "pm kisan", "पीएम किसान", "फसल बीमा", "किसान योजना", "kcc")),
        Service("labour", "श्रमिक और ई-श्रम सेवाएँ", "Worker/labour services", Category.LABOUR,
            listOf("e shram", "ई-श्रम", "श्रमिक", "labour card", "मजदूर कार्ड", "निर्माण श्रमिक")),
        Service("driving-licence", "ड्राइविंग लाइसेंस", "Driving licence", Category.TRANSPORT,
            listOf("driving licence", "ड्राइविंग लाइसेंस", "learning licence", "लर्निंग लाइसेंस", "dl renewal")),
        Service("vehicle", "वाहन पंजीकरण और सेवाएँ", "Vehicle registration services", Category.TRANSPORT,
            listOf("vehicle", "वाहन", "rc", "रजिस्ट्रेशन", "वाहन ट्रांसफर", "parivahan", "challan")),
        Service("gst", "GST पंजीकरण और रिटर्न", "GST registration/returns", Category.TAX,
            listOf("gst", "जीएसटी", "gst registration", "gst return")),
        Service("income-tax", "आयकर सेवाएँ", "Income tax services", Category.TAX,
            listOf("income tax", "आयकर", "itr", "इनकम टैक्स रिटर्न")),
        Service("business-registration", "व्यवसाय पंजीकरण", "Business registration", Category.BUSINESS,
            listOf("udyam", "उद्यम", "msme", "shop act", "business registration", "व्यवसाय पंजीकरण")),
        Service("utility", "बिजली, पानी और गैस सेवाएँ", "Electricity/water/gas services", Category.UTILITIES,
            listOf("बिजली बिल", "electricity bill", "water bill", "पानी बिल", "gas connection", "गैस कनेक्शन")),
        Service("state-emitra", "राज्य पोर्टल और ई-मित्र सेवाएँ", "State portals/e-Mitra", Category.STATE_SERVICE,
            listOf("e-mitra", "emitra", "ई-मित्र", "जन सेवा केंद्र", "लोक सेवा केंद्र", "state portal"))
    )

    fun findMatches(userText: String, limit: Int = 3): List<Match> {
        val normalized = userText.lowercase().replace(Regex("[\\p{Punct}\\s]+"), " ").trim()
        if (normalized.isBlank()) return emptyList()
        return services.mapNotNull { service ->
            val hits = service.aliases.filter { alias ->
                val term = alias.lowercase().trim()
                term.isNotEmpty() && normalized.contains(term)
            }.distinct()
            if (hits.isEmpty()) null else Match(service, hits, (hits.maxOf { it.length } * 10).coerceAtMost(100))
        }.sortedWith(compareByDescending<Match> { it.confidence }.thenByDescending { it.matchedTerms.size })
            .take(limit)
    }
}
