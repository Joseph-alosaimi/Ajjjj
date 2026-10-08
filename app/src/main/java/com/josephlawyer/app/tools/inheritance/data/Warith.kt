/*
 * Copyright © 2019-2020 Djalel Chefrour and the Zaid project contributors.
 * Kotlin conversion of the original Java libjfaraid library.
 * Licensed under the GNU General Public License v3.0.
 */

package com.josephlawyer.app.tools.inheritance.data

/** أصناف الورثة (الترتيب مهم) */
enum class Warith(
    private val mofrad: String,
    private val mothana: String,
    private val djam3: String,
    private val shortName: String,
) {
    ALAB("الأب", "الأب", "الأب", "أب"),
    ALOM("الأم", "الأم", "الأم", "أم"),
    ALJAD("الجد الصحيح(لأب)", "الجد الصحيح(لأب)", "الجد الصحيح(لأب)", "جد صحيح"),
    ALJADAH_LI_AB("الجدة لأب", "الجدة لأب", "الجدة لأب", "جدة ب"),
    ALJADAH_LI_OM("الجدة لأم", "الجدة لأم", "الجدة لأم", "جدة م"),
    AZAWJ("الزوج", "الزوج", "الزوج", "زوج"),
    AZAWJAT("الزوجة", "الزوجتان", "الزوجات", "زوجة"),
    ALABNA("الابن", "الإبنان", "الأبناء", "ابن"),
    ALBANAT("البنت", "البنتان", "البنات", "بنت"),
    ABNA_ALABNA("ابن الابن", "ابنا الابن", "أبناء الأبناء", "ابن ابن"),
    BANAT_ALABNA("بنت الابن", "بنتا الابن", "بنات الأبناء", "بنت ابن"),
    ALIKHWA_LI_OM("الأخ لأم", "الأخوان لأم", "الإخوة لأم", "خ م"),
    ALAKHAWAT_LI_OM("الأخت لأم", "الأختان لأم", "الأخوات لأم", "خت م"),
    ALIKHWA_ALASHIKA("الأخ الشقيق", "الأخوان الشقيقان", "الإخوة الأشقاء", "خ ش"),
    ALAKHAWAT_ASHAKIKAT("الأخت الشقيقة", "الأختان الشقيقتان", "الأخوات الشقيقات", "خت ش"),
    ALIKHWA_LI_AB("الأخ لأب", "الأخوان لأب", "الإخوة لأب", "خ ب"),
    ALAKHAWAT_LI_AB("الأخت لأب", "الأختان لأب", "الأخوات لأب", "خت ب"),
    ABNA_ALIKHWA_ALASHIKA("ابن الأخ الشقيق", "ابنا الأخ الشقيق", "أبناء الإخوة الأشقاء", "ابن خ ش"),
    ABNA_ALIKHWA_LI_AB("ابن الأخ لأب", "ابنا الأخ لأب", "أبناء الإخوة لأب", "ابن خ ب"),
    ALA3MAM_ALASHIKA("العم الشقيق", "العمان الشقيقان", "الأعمام الأشقاء", "عم ش"),
    ALA3MAM_LI_AB("العم لأب", "العمان لأب", "الأعمام لأب", "عم ب"),
    ABNA_ALA3MAM_ALASHIKA("ابن العم الشقيق", "ابنا العم الشقيق", "أبناء الأعمام الأشقاء", "ابن عم ش"),
    ABNA_ALA3MAM_LI_AB("ابن العم لأب", "ابنا العم لأب", "أبناء الأعمام لأب", "ابن عم ب");

    fun getName(): String = mofrad

    fun getName(n: Int): String = when (n) {
        1 -> mofrad
        2 -> mothana
        else -> djam3
    }

    fun getShortName(): String = shortName

    fun getVerb(n: Int, shirka: Boolean): String = when (this) {
        ALAB, AZAWJ -> "يرث"
        ALOM -> "ترث"
        ALJAD -> if (!shirka) "يرث" else "يشترك"
        ALJADAH_LI_AB, ALJADAH_LI_OM -> if (!shirka) "ترث" else "تشترك"
        AZAWJAT, ALBANAT, BANAT_ALABNA, ALAKHAWAT_LI_OM, ALAKHAWAT_ASHAKIKAT, ALAKHAWAT_LI_AB ->
            if (n == 1) {
                if (shirka) "تشترك" else "ترث"
            } else {
                if (n == 2) "تشتركان" else "تشتركن"
            }
        else ->
            if (n == 1) {
                if (shirka) "يشترك" else "يرث"
            } else {
                if (n == 2) "يشتركان" else "يشتركون"
            }
    }

    fun getVerb(): String = getVerb(1, false)

    fun getDhamirHajaba(n: Int, hajib: Warith): String {
        val fa3el: String = when (hajib) {
            ALOM, ALAKHAWAT_ASHAKIKAT -> "ت"
            else -> ""
        }
        val maf3oul = getDhamir(n)
        return fa3el + maf3oul
    }

    fun getDhamir(n: Int): String {
        if (n == 2) {
            return "هما"
        }
        return when (this) {
            ALAB, ALJAD, AZAWJ -> "ه"
            ALOM, ALJADAH_LI_AB, ALJADAH_LI_OM -> "ها"
            AZAWJAT, ALBANAT, BANAT_ALABNA, ALAKHAWAT_LI_OM, ALAKHAWAT_ASHAKIKAT, ALAKHAWAT_LI_AB ->
                if (n == 1) "ها" else "هن"
            ALABNA, ABNA_ALABNA, ALIKHWA_LI_OM, ALIKHWA_ALASHIKA, ALIKHWA_LI_AB,
            ABNA_ALIKHWA_ALASHIKA, ABNA_ALIKHWA_LI_AB, ALA3MAM_ALASHIKA, ALA3MAM_LI_AB,
            ABNA_ALA3MAM_ALASHIKA, ABNA_ALA3MAM_LI_AB -> if (n == 1) "ه" else "هم"
            else -> ""
        }
    }

    fun getSharhPrefix(n: Int, ma3a: Warith, n2: Int, tassawi: Boolean = false): String {
        val prefix = StringBuilder()
        prefix.append(getName(n))
        prefix.append(" ")
        prefix.append(getVerb(n, true))
        prefix.append(" مع ")
        prefix.append(ma3a.getName(n2))
        prefix.append(if (tassawi) " (بالتساوي)" else " (للذكر مثل حظ الأنثيين)")
        prefix.append(" في ")
        return prefix.toString()
    }

    fun getAlikhwa(input: WarathahInput): String {
        val n1 = input.alikhwaAlashika
        val n2 = input.alakhawatAshakikat
        val n3 = input.alikhwaLiAb
        val n4 = input.alakhawatLiAb

        val ma3a = StringBuilder()
        if (n1 > 0) { ma3a.append(ALIKHWA_ALASHIKA.getName(n1)) }
        if (n2 > 0) { if (n1 > 0) { ma3a.append(" و") }; ma3a.append(ALAKHAWAT_ASHAKIKAT.getName(n2)) }
        if (n3 > 0) { if ((n1 + n2) > 0) { ma3a.append(" و") }; ma3a.append(ALIKHWA_LI_AB.getName(n3)) }
        if (n4 > 0) { if ((n1 + n2 + n3) > 0) { ma3a.append(" و") }; ma3a.append(ALAKHAWAT_LI_AB.getName(n4)) }

        return ma3a.toString()
    }

    fun getAlikhwaAshika(input: WarathahInput): String {
        val n1 = input.alikhwaAlashika
        val n2 = input.alakhawatAshakikat

        val ma3a = StringBuilder()
        if (n1 > 0) { ma3a.append(ALIKHWA_ALASHIKA.getName(n1)) }
        if (n2 > 0) { if (n1 > 0) { ma3a.append(" و") }; ma3a.append(ALAKHAWAT_ASHAKIKAT.getName(n2)) }

        return ma3a.toString()
    }

    fun getAlikhwaLiOm(input: WarathahInput): String {
        val n1 = input.alikhwaLiOm
        val n2 = input.alakhawatLiOm

        val ma3a = StringBuilder()
        if (n1 > 0) { ma3a.append(ALIKHWA_LI_OM.getName(n1)) }
        if (n2 > 0) { if (n1 > 0) { ma3a.append(" و") }; ma3a.append(ALAKHAWAT_LI_OM.getName(n2)) }

        return ma3a.toString()
    }

    fun getSharhMa3aAlikhwaPrefix(input: WarathahInput): String {
        val prefix = StringBuilder()
        prefix.append(getName(1))
        prefix.append(" ")
        prefix.append(getVerb(1, false))
        prefix.append(" مع ")
        prefix.append(getAlikhwa(input))
        prefix.append(" النصيب الأفضل وهو ")
        return prefix.toString()
    }

    fun getSharhPrefix(n: Int = 1, tassawi: Boolean = true): String {
        val prefix = StringBuilder()
        prefix.append(getName(n))
        prefix.append(" ")
        prefix.append(getVerb(n, false))
        prefix.append(" ")
        if (n > 1) {
            if (tassawi) {
                prefix.append("(بالتساوي) ")
            }
            prefix.append(" في ")
        }
        return prefix.toString()
    }

    fun isThakar(): Boolean = when (this) {
        AZAWJ, ALAB, ALJAD, ALABNA, ABNA_ALABNA, ALIKHWA_LI_OM, ALIKHWA_ALASHIKA, ALIKHWA_LI_AB,
        ABNA_ALIKHWA_ALASHIKA, ABNA_ALIKHWA_LI_AB, ALA3MAM_ALASHIKA, ALA3MAM_LI_AB,
        ABNA_ALA3MAM_ALASHIKA, ABNA_ALA3MAM_LI_AB -> true
        else -> false
    }

    fun isOntha(): Boolean = !isThakar()
}
