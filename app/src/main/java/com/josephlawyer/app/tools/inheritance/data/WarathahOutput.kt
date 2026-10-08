/*
 * Copyright © 2019-2020 Djalel Chefrour and the Zaid project contributors.
 * Kotlin conversion of the original Java libjfaraid library.
 * Licensed under the GNU General Public License v3.0.
 */

package com.josephlawyer.app.tools.inheritance.data

/** ناتج حل المسألة: قائمة الورثة والمحجوبين ومعطيات القسمة */
class WarathahOutput {

    var mWarathah: MutableList<Mirath> = ArrayList()
    var mMahjoobin: MutableList<Mirath> = ArrayList()

    var mTassawi: Boolean = true          // تعصيب بالتساوي أو للذكر مثل حظ الأنثيين
    var mIstighraq: Boolean = false
    var mShirkaTa3seeb: Boolean = false   // اشتراك عدة ورثة مختلفين في الباقي (جد وإخوة أو أبناء وبنات)
    var mMu3addah: Boolean = false
    var mAkdaria: Boolean = false

    var mNbrFurudh: Int = 0
    var mNbr3assabat: Int = 0
    var mAsl: Int = 1
    var mAshom: Int = 0
    var mBaqi: Int = 0
    var mBaqiAlbaqi: Double = 0.0
    var mRo2osAlbaqi: Int = 1
    var mRo2osBaqiAlbaqi: Int = 1
    var mAwl: Int = 0
    var mMissah: Int = 0

    var mAslRad: Int = 0
    var mAslZawjia: Int = 0
    var mAslJami3a: Int = 0
    var mBaqiZawjia: Int = 0
    var mIndexZawjia: Int = -1

    var mNaw3: Naw3 = Naw3.NAW3_3ADIA

    fun copyWarathahExceptAljadWaAlikhwa(from: WarathahOutput) {
        // This is kind of late copy constructor used for Aljad ma3a Alikhwa
        // 'from' is Hal al-Masala till Aljad who is the last Sahib Fard in the list with 1/6
        // 'mWarathah' contains only Aljad + Ikhwa for the other two cases where aljad part != 1/6
        val tmp = mWarathah
        mWarathah = ArrayList()
        var i: Int
        // Deep copy of Warathah (except Aljad and Ikhwa) as their Mirath Hissab might change between the 3 cases
        i = 0
        while (i < (from.mNbrFurudh - 1)) {
            mWarathah.add(Mirath(from.mWarathah[i]))
            i++
        }
        // Preserve already calculated aljad and alikhwa in this Hal
        i = 0
        while (i < tmp.size) {
            mWarathah.add(tmp[i])
            i++
        }

        mMahjoobin = from.mMahjoobin    // reference copy as hajb is the same for all cases

        mNbrFurudh += from.mNbrFurudh - 1
        mNbr3assabat = from.mNbr3assabat + 1
        mTassawi = from.mTassawi

        // remaining fields are unique to each case DO NOT COPY
    }

    fun copyWarathahExceptAhadZawjayn(): WarathahOutput {
        // deep copy of initial part of Hal
        val tmp = WarathahOutput()
        for (m in this.mWarathah) {
            if (m.isAhadZawjain()) { continue }
            tmp.mWarathah.add(Mirath(m))
        }
        tmp.mNbrFurudh = tmp.mWarathah.size
        return tmp
    }

    fun getFardh(w: Warith): Int {
        for (m in mWarathah) {
            if (w == m.warith) { return m.fardh }
        }
        return 0
    }

    fun isInkissar(): Boolean = when (mNaw3) {
        Naw3.NAW3_AWL -> mAwl != mMissah
        Naw3.NAW3_RAD_3ALA_WAHED,
        Naw3.NAW3_RAD_3ALA_MUTAJANISEEN,
        Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN,
        Naw3.NAW3_RAD_3ALA_WAHED_ZAWJIA,
        Naw3.NAW3_RAD_3ALA_MUTAJANISEEN_ZAWJIA,
        Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN_ZAWJIA -> mAslJami3a != mMissah
        else -> mAsl != mMissah
    }

    fun saveZawjiaIndex() {
        mIndexZawjia = mWarathah.size
    }

    fun isZawjia(): Boolean = mIndexZawjia != -1
}
