/*
 * Copyright © 2019-2020 Djalel Chefrour and the Zaid project contributors.
 * Kotlin conversion of the original Java libjfaraid library.
 * Licensed under the GNU General Public License v3.0.
 */

package com.josephlawyer.app.tools.inheritance.data

import java.math.RoundingMode
import java.text.DecimalFormat

/** نصيب وارث واحد (أو مجموعة ورثة متشابهين) في المسألة */
class Mirath(
    val warith: Warith,
    val nbr: Int,            // عدد الورثة المتشابهين في كل شيء
    private var sharh: String,
    val bast: Int,           // البسط في نصيب صاحب الفرض
    val maqam: Int,          // المقام في نصيب صاحب الفرض
    val ta3seeb: Boolean,    // هل يرث بالتعصيب (مع الفرض أو لا)
    val ro2os: Int,          // عدد الرؤوس المشتركين في الباقي
) {
    val hokom: String
    val ism: String

    // calculated later
    var fardh: Int = 0           // أسهم صاحب الفرض من أصل المسألة
    var rad: Int = 0             // أسهم الوارث في مسألة الرد دون أحد الزوجين
    private var sahmJami3a: Int = 0 // أسهم الوارث في مسألة الرد الجامعة وفيها الفرض زائد الرد لغير الزوجين
    private var nassib: Double = 0.0      // النصيب الفردي لكل وارث قبل تصحيح الانكسار
    private var nassibSahih: Double = 0.0 // النصيب الفردي لكل وارث بعد التصحيح

    // short textual form of the solution to display in a table
    private var nassibMojmal: String? = null          // إجمالي نصيب الوارث (أو الورثة المتشابهين) من أصل المسألة
    private var nassibFardiText: String? = null       // تفصيل النصيب الفردي لكل وارث
    private var nassibFardiSahihText: String? = null  // النصيب الفردي لكل وارث بعد التصحيح

    val thuluthAlbaqi: Boolean
    val ashakikatTarithnaAlbaqiIlaAlfardh: Boolean

    init {
        var ashakikatTarithnaAlbaqiIlaAlfardh1 = false
        var thuluthAlbaqi1 = false

        hokom = when (bast) {
            1 -> when (maqam) {
                2 -> if (ta3seeb && (warith == Warith.ALAKHAWAT_ASHAKIKAT || warith == Warith.ALAKHAWAT_LI_AB)) {
                    ashakikatTarithnaAlbaqiIlaAlfardh1 = true
                    "الباقي إلى 1\\2"
                } else {
                    "1\\2"
                }
                3 ->
                    // من يأخذ ثلث الباقي: الأم في الغراوين أو بعض حالات الجد مع الإخوة
                    if (ta3seeb && (warith == Warith.ALOM || warith == Warith.ALJAD)) {
                        thuluthAlbaqi1 = true
                        "1\\3 الباقي"
                    } else {
                        "1\\3"
                    }
                4 -> "1\\4"
                6 -> if (ta3seeb) "1\\6 + تعصيب" else "1\\6"
                // الأب والجد يمكن أن يرثا السدس زائد الباقي
                8 -> "1\\8"
                else -> ""
            }
            2 ->
                // assert maqam == 3
                if (ta3seeb && (warith == Warith.ALAKHAWAT_ASHAKIKAT || warith == Warith.ALAKHAWAT_LI_AB)) {
                    ashakikatTarithnaAlbaqiIlaAlfardh1 = true
                    "الباقي إلى 2\\3"
                } else {
                    "2\\3"
                }
            else -> if (ta3seeb) "تعصيب" else "حجب"
        }

        ashakikatTarithnaAlbaqiIlaAlfardh = ashakikatTarithnaAlbaqiIlaAlfardh1
        thuluthAlbaqi = thuluthAlbaqi1

        val tmp = StringBuilder()
        tmp.append(warith.getName())
        if (nbr > 1) {
            tmp.append("(*").append(nbr).append(")")
        }
        ism = tmp.toString()
    }

    // وارث واحد يرث بالفرض فقط
    constructor(warith: Warith, sharh: String, bast: Int, maqam: Int) :
        this(warith, 1, sharh, bast, maqam, false, 1)

    // الجدة ترث بالفرض فقط وربما مقاسمة مع الجدة الأخرى
    constructor(warith: Warith, sharh: String, bast: Int, maqam: Int, ro2os: Int) :
        this(warith, 1, sharh, bast, maqam, false, ro2os)

    // عدة ورثة من نفس النوع (مثلا 3 زوجات أو بنتين دون ابن) يرثون بالفرض فقط
    constructor(warith: Warith, nbr: Int, sharh: String, bast: Int, maqam: Int) :
        this(warith, nbr, sharh, bast, maqam, false, nbr)

    // عدة ورثة (أولاد الأم) يرثون بالفرض فقط
    // أو حالة الأخ الشقيق يشترك في الثلث مع الإخوة لأم في المسألة المشتركة
    constructor(warith: Warith, nbr: Int, sharh: String, bast: Int, maqam: Int, ro2os: Int) :
        this(warith, nbr, sharh, bast, maqam, false, ro2os)

    // عدة ورثة متشابهين يرثون بالتعصيب بالتساوي
    constructor(warith: Warith, nbr: Int, sharh: String) :
        this(warith, nbr, sharh, 0, 1, true, nbr)

    // عدة ورثة يرثون بالتعصيب بالتساوي (الإخوة مع الجد) أو للذكر مثل حظ الأنثيين (الإخوة مع الأخوات)
    constructor(warith: Warith, nbr: Int, sharh: String, ro2os: Int) :
        this(warith, nbr, sharh, 0, 1, true, ro2os)

    // وارث واحد بالفرض والتعصيب لوحده (الأب والجد)
    constructor(warith: Warith, sharh: String, bast: Int, maqam: Int, ta3seeb: Boolean) :
        this(warith, 1, sharh, bast, maqam, ta3seeb, 1)

    // حالة وارث واحد بالفرض والتعصيب مقاسمة وهو الجد مع الإخوة
    // أو حالة من يأخذ ثلث الباقي وهي الأم في مسألة الغراوين
    constructor(warith: Warith, sharh: String, bast: Int, maqam: Int, ta3seeb: Boolean, ro2os: Int) :
        this(warith, 1, sharh, bast, maqam, ta3seeb, ro2os)

    // وارث محجوب
    constructor(warith: Warith, hajb: String, nbr: Int) :
        this(warith, nbr, hajb, 0, 1)

    // copy constructor
    constructor(src: Mirath) :
        this(src.warith, src.nbr, src.sharh, src.bast, src.maqam, src.ta3seeb, src.ro2os) {
        this.fardh = src.fardh
        this.nassib = src.nassib
        this.nassibSahih = src.nassibSahih
        this.rad = src.rad
        this.sahmJami3a = src.sahmJami3a

        this.nassibFardiText = src.nassibFardiText
        this.nassibFardiSahihText = src.nassibFardiSahihText
        this.nassibMojmal = src.nassibMojmal
    }

    fun addHajib(hajb: String) {
        sharh += " و " + hajb
    }

    fun getSharh(): String = sharh

    fun isTa3seeb(): Boolean = ta3seeb

    fun isShirka(): Boolean = ro2os > 1

    fun isMahjoob(): Boolean = (bast == 0) && !ta3seeb

    fun isFardh(): Boolean =
        (bast != 0) && (maqam != 1) && !thuluthAlbaqi && !ashakikatTarithnaAlbaqiIlaAlfardh

    fun isTholuthAlbaqi(): Boolean = thuluthAlbaqi

    fun isShakikatTarithnaAlbaqiIlaFardh(): Boolean = ashakikatTarithnaAlbaqiIlaAlfardh

    fun getNassibMojmal(): String? = nassibMojmal

    fun setNassibMojmal(nassibMojmal: String?) {
        this.nassibMojmal = nassibMojmal
    }

    fun getNassibFardiText(): String? = nassibFardiText

    fun setNassibFardiText(nassibFardi: String?) {
        nassibFardiText = nassibFardi
        nassibFardiSahihText = nassibFardi
    }

    fun getNassibFardi(): Double = nassib

    fun setNassibFardi(nassib: Double) {
        this.nassib = nassib
        this.nassibSahih = nassib
    }

    fun nassibFardiToString(): String {
        val tmp = StringBuilder()
        tmp.append(nassibToString(nassib))
        if (nbr > 1) {
            tmp.append("(*").append(nbr).append(")")
        }
        return tmp.toString()
    }

    fun getNassibFardiSahihText(): String? = nassibFardiSahihText

    fun setNassibFardiSahihText(nassibFardiSahih: String?) {
        this.nassibFardiSahihText = nassibFardiSahih
    }

    fun getNassibFardiSahih(): Double = nassibSahih

    fun setNassibFardiSahih(nassibSahih: Double) {
        this.nassibSahih = nassibSahih
    }

    fun nassibFardiSahihToString(): String {
        val tmp = StringBuilder()
        tmp.append(nassibToString(nassibSahih))
        if (nbr > 1) {
            tmp.append("(*").append(nbr).append(")")
        }
        return tmp.toString()
    }

    fun isJadah(): Boolean = (warith == Warith.ALJADAH_LI_OM || warith == Warith.ALJADAH_LI_AB)

    fun isWaladAlom(): Boolean = (warith == Warith.ALIKHWA_LI_OM) || (warith == Warith.ALAKHAWAT_LI_OM)

    fun isShakik(): Boolean = (warith == Warith.ALIKHWA_ALASHIKA) || (warith == Warith.ALAKHAWAT_ASHAKIKAT)

    fun isWaladOmAwShakik(): Boolean = isWaladAlom() || isShakik()

    fun isAhadZawjain(): Boolean = (warith == Warith.AZAWJ) || (warith == Warith.AZAWJAT)

    fun getJami3Alfardh(): Int = if (sahmJami3a != 0) sahmJami3a else fardh

    fun setJami3AlfardhWaRad(sahmJami3a: Int) {
        this.sahmJami3a = sahmJami3a
    }

    fun addSharh(extra: String) {
        sharh = "$sharh $extra"
    }

    fun getDhamir(): String = warith.getDhamir(nbr)

    companion object {
        // Locale.US يضمن أرقامًا إنجليزية (0-9) حتى لو كانت لغة الجهاز عربية.
        // "0.##" بدلًا من "0.00" حتى تُعرض الأنصبة دون الأصفار العشرية الزائدة.
        private val df = DecimalFormat("0.##", java.text.DecimalFormatSymbols(java.util.Locale.US))

        init {
            df.roundingMode = RoundingMode.FLOOR
        }

        fun nassibToString(nassib: Double): String {
            val isDecimal = (nassib - nassib.toInt()) != 0.0
            return if (isDecimal) df.format(nassib) else nassib.toInt().toString()
        }
    }
}
