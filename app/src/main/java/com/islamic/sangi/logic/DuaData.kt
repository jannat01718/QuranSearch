package com.islamic.sangi.logic

import com.islamic.sangi.R

/** One block of a dua: optional label, the Arabic text and the meaning in the app language (HTML `parts[]`; [bn] holds the English meaning in English). */
data class DuaPart(val lbl: String?, val ar: String, val bn: String)

/** One dua (HTML `DUAS[]`). [cat] is the English key used by the tabs; [id] is also the bookmark key `d:<id>`. */
class Dua(val id: String, val cat: String, private val titleBn: String, private val srcBn: String, private val partsBn: List<DuaPart>) {
    private val en: DuaData.En? get() = if (AppLang.isBn) null else DuaData.EN[id]
    val title: String get() = en?.title ?: titleBn
    val src: String get() = en?.src ?: srcBn
    val parts: List<DuaPart> get() {
        val e = en ?: return partsBn
        return partsBn.mapIndexed { i, p -> e.parts.getOrNull(i)?.let { DuaPart(it.first, p.ar, it.second) } ?: p }
    }
}

/** The dua list of the prototype (js/10-dua.js), copied as is by a script, in the same order. */
object DuaData {

    /** English texts per dua id: title, source, then one (label, meaning) per part, in the same order as [ALL]. */
    class En(val title: String, val src: String, val parts: List<Pair<String?, String>>)

    val EN: Map<String, En> = mapOf(
        "morning" to En("Morning dua", "Source: Tirmidhi", listOf(null to "O Allah, by Your grace we have reached the morning, and by Your grace we reach the evening. By Your will we live and die, and to You is the resurrection.")),
        "waking" to En("Dua on waking up", "Source: Sahih al-Bukhari", listOf(null to "All praise is for Allah, who gave us life after having taken our souls (in sleep), and to Him is the resurrection.")),
        "before-eating" to En("Dua before eating", "Source: Bukhari, Abu Dawud, Tirmidhi", listOf("At the start of the meal" to "In the name of Allah (I begin).", "If you forgot at the start" to "In the name of Allah, at its beginning and at its end.")),
        "after-eating" to En("Dua after eating", "Source: Abu Dawud, Tirmidhi", listOf(null to "All praise is for Allah, who fed us, gave us drink and made us Muslims.")),
        "sleeping" to En("Dua before sleeping", "Source: Sahih al-Bukhari", listOf(null to "O Allah, in Your name I die (sleep) and I live (wake up).")),
        "knowledge" to En("Dua for increase in knowledge", "Source: Surah Ta-Ha 20:114", listOf(null to "My Lord, increase me in knowledge.")),
        "forgiveness" to En("Dua for forgiveness", "Source: Abu Dawud, Tirmidhi", listOf(null to "My Lord, forgive me and accept my repentance. Indeed You are the Accepter of repentance, the Most Merciful.")),
        "istighfar" to En("Sayyid al-Istighfar", "Source: Sahih al-Bukhari", listOf(null to "O Allah, You are my Lord; there is no god but You. You created me and I am Your servant. I keep Your covenant and promise as best I can. I seek refuge in You from the evil of what I have done. I acknowledge Your favour upon me and I acknowledge my sin. So forgive me, for none forgives sins except You.")),
        "guidance" to En("Dua for guidance", "Source: Sahih Muslim; Surah Al-Fatihah 1:6", listOf(null to "O Allah, I ask You for guidance, piety, chastity and self-sufficiency.", "Dua from the Quran" to "Guide us to the straight path.")),
        "prayer" to En("Dua for steadfastness in prayer", "Source: Surah Ibrahim 14:40", listOf(null to "My Lord, make me one who establishes prayer, and my descendants too. Our Lord, accept my supplication.")),
        "protection" to En("Dua for seeking refuge", "Source: Sahih Muslim", listOf(null to "I seek refuge in the perfect words of Allah from the evil of what He has created.")),
        "satan" to En("Dua for refuge from Satan", "Source: Surah An-Nahl 16:98; Surah Al-Mu'minun 23:97-98", listOf(null to "I seek refuge in Allah from Satan, the accursed.", "Dua from the Quran" to "My Lord, I seek refuge in You from the whisperings of the devils. And I seek refuge in You, my Lord, lest they be present with me.")),
    )

    /** Category name (tab key -> text in the app language). */
    fun catName(cat: String): String = AppLang.s(
        when (cat) {
            "Daily Life" -> R.string.du_cat_daily
            "Protection" -> R.string.du_cat_protection
            "Worship" -> R.string.du_cat_worship
            else -> R.string.du_cat_forgiveness
        },
    )

    val ALL: List<Dua> = listOf(
        Dua("morning", "Daily Life", "সকালের দোয়া", "সূত্র: তিরমিযি", listOf(
            DuaPart(null, "اللَّهُمَّ بِكَ أَصْبَحْنَا وَبِكَ أَمْسَيْنَا وَبِكَ نَحْيَا وَبِكَ نَمُوتُ وَإِلَيْكَ النُّشُورُ", "হে আল্লাহ! আপনার অনুগ্রহেই আমরা সকালে উপনীত হয়েছি, আপনার অনুগ্রহেই সন্ধ্যায় উপনীত হই। আপনার ইচ্ছাতেই আমরা জীবিত থাকি ও মৃত্যুবরণ করি, আর আপনার কাছেই আমাদের পুনরুত্থান।"),
        )),
        Dua("waking", "Daily Life", "ঘুম থেকে ওঠার দোয়া", "সূত্র: সহিহ বুখারি", listOf(
            DuaPart(null, "الْحَمْدُ لِلَّهِ الَّذِي أَحْيَانَا بَعْدَ مَا أَمَاتَنَا وَإِلَيْهِ النُّشُورُ", "সমস্ত প্রশংসা আল্লাহর, যিনি আমাদের মৃত্যুর (ঘুমের) পর জীবিত করেছেন, আর তাঁর কাছেই আমাদের পুনরুত্থান।"),
        )),
        Dua("before-eating", "Daily Life", "খাওয়ার আগের দোয়া", "সূত্র: বুখারি, আবু দাউদ, তিরমিযি", listOf(
            DuaPart("খাওয়ার শুরুতে", "بِسْمِ اللَّهِ", "আল্লাহর নামে (শুরু করছি)।"),
            DuaPart("শুরুতে ভুলে গেলে", "بِسْمِ اللَّهِ أَوَّلَهُ وَآخِرَهُ", "এর শুরুতে ও শেষে আল্লাহর নামে।"),
        )),
        Dua("after-eating", "Daily Life", "খাওয়ার পরের দোয়া", "সূত্র: আবু দাউদ, তিরমিযি", listOf(
            DuaPart(null, "الْحَمْدُ لِلَّهِ الَّذِي أَطْعَمَنَا وَسَقَانَا وَجَعَلَنَا مُسْلِمِينَ", "সমস্ত প্রশংসা আল্লাহর, যিনি আমাদের খাইয়েছেন, পান করিয়েছেন এবং আমাদের মুসলিম বানিয়েছেন।"),
        )),
        Dua("sleeping", "Daily Life", "ঘুমানোর আগের দোয়া", "সূত্র: সহিহ বুখারি", listOf(
            DuaPart(null, "بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا", "হে আল্লাহ! আপনার নামেই আমি মৃত্যুবরণ করি (ঘুমাই) এবং জীবিত হই (জেগে উঠি)।"),
        )),
        Dua("knowledge", "Worship", "জ্ঞান বৃদ্ধির দোয়া", "সূত্র: সূরা ত্বহা ২০:১১৪", listOf(
            DuaPart(null, "رَبِّ زِدْنِي عِلْمًا", "হে আমার রব! আমার জ্ঞান বৃদ্ধি করে দিন।"),
        )),
        Dua("forgiveness", "Forgiveness", "ক্ষমা প্রার্থনার দোয়া", "সূত্র: আবু দাউদ, তিরমিযি", listOf(
            DuaPart(null, "رَبِّ اغْفِرْ لِي وَتُبْ عَلَيَّ إِنَّكَ أَنْتَ التَّوَّابُ الرَّحِيمُ", "হে আমার রব! আমাকে ক্ষমা করুন এবং আমার তওবা কবুল করুন। নিশ্চয়ই আপনি তওবা কবুলকারী, পরম দয়ালু।"),
        )),
        Dua("istighfar", "Forgiveness", "সাইয়্যিদুল ইস্তিগফার", "সূত্র: সহিহ বুখারি", listOf(
            DuaPart(null, "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ، وَأَبُوءُ لَكَ بِذَنْبِي فَاغْفِرْ لِي، فَإِنَّهُ لَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ", "হে আল্লাহ! আপনি আমার রব, আপনি ছাড়া কোনো ইলাহ নেই। আপনি আমাকে সৃষ্টি করেছেন, আমি আপনার বান্দা। আমি যথাসাধ্য আপনার অঙ্গীকার ও প্রতিশ্রুতির ওপর আছি। আমি যা করেছি তার অনিষ্ট থেকে আপনার আশ্রয় চাই। আমার ওপর আপনার নিয়ামত স্বীকার করছি এবং আমার গুনাহও স্বীকার করছি। অতএব আমাকে ক্ষমা করুন, কারণ আপনি ছাড়া গুনাহ ক্ষমা করার কেউ নেই।"),
        )),
        Dua("guidance", "Worship", "হেদায়াতের দোয়া", "সূত্র: সহিহ মুসলিম; সূরা ফাতিহা ১:৬", listOf(
            DuaPart(null, "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْهُدَى وَالتُّقَى وَالْعَفَافَ وَالْغِنَى", "হে আল্লাহ! আমি আপনার কাছে হেদায়াত, তাকওয়া, চারিত্রিক পবিত্রতা ও অভাবমুক্ততা চাই।"),
            DuaPart("কুরআনের দোয়া", "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ", "আমাদের সরল পথ দেখান।"),
        )),
        Dua("prayer", "Worship", "নামাজে অবিচল থাকার দোয়া", "সূত্র: সূরা ইবরাহিম ১৪:৪০", listOf(
            DuaPart(null, "رَبِّ اجْعَلْنِي مُقِيمَ الصَّلَاةِ وَمِنْ ذُرِّيَّتِي رَبَّنَا وَتَقَبَّلْ دُعَاءِ", "হে আমার রব! আমাকে নামাজ কায়েমকারী বানান এবং আমার বংশধরদেরও। হে আমাদের রব! আমার দোয়া কবুল করুন।"),
        )),
        Dua("protection", "Protection", "আশ্রয় প্রার্থনার দোয়া", "সূত্র: সহিহ মুসলিম", listOf(
            DuaPart(null, "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ", "আমি আল্লাহর পরিপূর্ণ বাণীসমূহের উসিলায় তাঁর সৃষ্টির সব অনিষ্ট থেকে আশ্রয় চাই।"),
        )),
        Dua("satan", "Protection", "শয়তান থেকে আশ্রয়ের দোয়া", "সূত্র: সূরা নাহল ১৬:৯৮; সূরা মুমিনূন ২৩:৯৭-৯৮", listOf(
            DuaPart(null, "أَعُوذُ بِاللَّهِ مِنَ الشَّيْطَانِ الرَّجِيمِ", "আমি বিতাড়িত শয়তান থেকে আল্লাহর কাছে আশ্রয় চাই।"),
            DuaPart("কুরআনের দোয়া", "رَبِّ أَعُوذُ بِكَ مِنْ هَمَزَاتِ الشَّيَاطِينِ وَأَعُوذُ بِكَ رَبِّ أَنْ يَحْضُرُونِ", "হে আমার রব! আমি শয়তানদের প্ররোচনা থেকে আপনার আশ্রয় চাই। আর হে আমার রব! তারা আমার কাছে উপস্থিত হওয়া থেকেও আপনার আশ্রয় চাই।"),
        )),
    )

    fun byId(id: String): Dua? = ALL.firstOrNull { it.id == id }
}
