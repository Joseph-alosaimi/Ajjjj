/*
 * Copyright © 2019-2020 Djalel Chefrour and the Zaid project contributors.
 * Kotlin conversion of the original Java libjfaraid library.
 * Licensed under the GNU General Public License v3.0.
 */

package com.josephlawyer.app.tools.inheritance.data

/** محرك حساب الفرائض: يحسب أسهم الورثة وأصل المسألة والعول والرد والتصحيح */
class Masala {

    private lateinit var mInput: WarathahInput
    private var mFar3WarithDhakar = false
    private var mFar3WarithOntha = false
    private var mFar3Warith = false
    private var mJam3Alikhwa = false
    private var mAslWarithDhaker = false
    private var mFar3WaAslWarithDhaker = false
    private var mAlikhwaAlashikaWaLiAb = false
    private var mAlikhwaWaAbnaAlikhwa = false
    private var mAla3mam = false

    private enum class AljadMa3aAlikhwa {
        LA,                 // لا
        NA3AM,
        MA3A_FARDH,
        THULUTH_ALMAL,
        MUQASSAMA,
        SUDUSS,
        THULUTH_ALBAQI,
    }

    private var mAljadMa3aAlikhwa: AljadMa3aAlikhwa = AljadMa3aAlikhwa.LA

    private val mHalList: MutableList<WarathahOutput> = ArrayList()
    private var mHal: WarathahOutput = WarathahOutput()

    private var mAlakhawatAshakikat3assabatMa3aLghayr = false
    private var mAlakhawat3assabatMa3aLghayr = false
    private var mAlakhawatTarithnaAlbakiIlaAlfardh = false

    private var mSharh: String = "لم يتم إدخال أية ورثة.\n"

    init {
        mHalList.add(mHal)
    }

    private fun addMirath(m: Mirath) = addMirath(0, m)

    private fun addMirath(halIdx: Int, m: Mirath) {
        if ((0 <= halIdx) && (halIdx < mHalList.size)) {
            mHalList[halIdx].mWarathah.add(m)
            if (m.bast != 0 && !m.isTholuthAlbaqi() && !m.isShakikatTarithnaAlbaqiIlaFardh()) {
                mHalList[halIdx].mNbrFurudh++      // وارث بالفرض (فقط أو مع التعصيب)
            }
            if (m.isTa3seeb()) {
                mHalList[halIdx].mNbr3assabat++    // وارث بالتعصيب (فقط أو مع الفرض)
            }
        }
    }

    private fun addHajb(warith: Warith, nw: Int, hajib: String?, hajib2: Warith?, nh: Int) {
        for (m in mHal.mMahjoobin) {
            if (warith == m.warith) {
                m.addHajib(hajib ?: hajib2?.getName(nh) ?: "")
                return
            }
        }
        var hajb = warith.getName(nw) + " حجب"
        if (hajib != null) {
            // ALAB below is for male tense only
            hajb += warith.getDhamirHajaba(nw, Warith.ALAB) + " " + hajib
        } else if (hajib2 != null) {
            hajb += warith.getDhamirHajaba(nw, hajib2) + " " + hajib2.getName(nh)
        }
        mHal.mMahjoobin.add(Mirath(warith, hajb, nw))
    }

    private fun addHajb(warith: Warith, nw: Int, hajib2: Warith, nh: Int) =
        addHajb(warith, nw, null, hajib2, nh)

    private fun addHajb(warith: Warith, nw: Int, hajib: String) =
        addHajb(warith, nw, hajib, null, 1)

    private fun addHajb(warith: Warith, nw: Int, hajib: Warith) =
        addHajb(warith, nw, hajib, 1)

    private fun addHajb(warith: Warith, hajib: Warith) =
        addHajb(warith, 1, hajib, 1)

    fun hissabMawarith(input: WarathahInput) {
        mInput = input

        mFar3WarithDhakar = (mInput.alabna + mInput.abnaAlabna) > 0
        mFar3WarithOntha = (mInput.albanat + mInput.banatAlabna) > 0
        mFar3Warith = mFar3WarithDhakar || mFar3WarithOntha
        mJam3Alikhwa = (mInput.alikhwaAlashika + mInput.alikhwaLiAb + mInput.alikhwaLiOm +
            mInput.alakhawatAshakikat + mInput.alakhawatLiAb + mInput.alakhawatLiOm) > 1
        mAslWarithDhaker = mInput.alab || mInput.aljad
        mFar3WaAslWarithDhaker = mFar3WarithDhakar || mAslWarithDhaker
        mAlikhwaAlashikaWaLiAb = (mInput.alikhwaAlashika + mInput.alikhwaLiAb) > 0
        mAlikhwaWaAbnaAlikhwa = (mInput.alikhwaAlashika + mInput.alikhwaLiAb +
            mInput.abnaAlikhwaAlashika + mInput.abnaAlikhwaLiAb) > 0
        mAla3mam = (mInput.ala3mamAlashika + mInput.ala3mamLiAb) > 0

        // Order matters. Here be dragons
        // أصحاب الفروض
        mirathAzawj()
        mirathAzawjat()
        mirathAlab()
        mirathAljad()
        mirathAlom()
        mirathAljadat()
        mirathAwladAlom()
        mirathAlbanatBiAlfardh()
        mirathAlakhawatAshakikatBiAlfardh()
        mirathAlakhawatLiAbBiAlfardh()

        // أصحاب التعصيب
        mirathAlabnaWaAlbanatBita3seeb()
        mirathAbnaWaBanatAlabnaBita3seeb()
        if (mAljadMa3aAlikhwa == AljadMa3aAlikhwa.LA) {
            mirathAlashikaWaAshakikatBita3seeb(0, false, false)
            mirathAlikhwaWaAlakhawatLiAbBita3seeb(0, false, false)
        } else {
            mirathAljadMa3aAlikhwa()
        }
        mirathAbnaAlikhwaAlashika()
        mirathAbnaAlikhwaLiAb()
        mirathAla3mamAlashika()
        mirathAla3mamLiAb()
        mirathAbnaAla3mamAlashika()
        mirathAbnaAla3mamLiAb()

        if (mHal.mWarathah.size == 0) {
            println(mSharh)
            return
        }

        if (mAljadMa3aAlikhwa == AljadMa3aAlikhwa.MA3A_FARDH) {
            mHalList[1].copyWarathahExceptAljadWaAlikhwa(mHal)
            mHalList[2].copyWarathahExceptAljadWaAlikhwa(mHal)
        }

        for (hal in mHalList) {
            hissabAlaslWaRo2os(hal)
            hissabAlashom(hal)
            hissabAlbaqiWaRad(hal)
        }

        if (mAljadMa3aAlikhwa == AljadMa3aAlikhwa.MA3A_FARDH) {
            hissabAlahadhLiljad()
        }

        hissabAnsiba()
        hissabAsharh()
    }

    private fun mirathAzawj() {
        if (!mInput.zawj) return

        mHal.saveZawjiaIndex()

        val maqam: Int

        var sharh = Warith.AZAWJ.getSharhPrefix()
        if (mFar3Warith) {
            maqam = 4
            sharh += "الربع 1\\4 فرضا"
        } else {
            maqam = 2
            sharh += "النصف 1\\2 فرضا"
        }
        addMirath(Mirath(Warith.AZAWJ, sharh, 1, maqam))
    }

    private fun mirathAzawjat() {
        val nbr = mInput.azawjat
        if (nbr == 0) return

        mHal.saveZawjiaIndex()

        val maqam: Int

        var sharh = Warith.AZAWJAT.getSharhPrefix(nbr)
        if (mFar3Warith) {
            maqam = 8
            sharh += "الثمن 1\\8 فرضا"
        } else {
            maqam = 4
            sharh += "الربع 1\\4 فرضا"
        }
        addMirath(Mirath(Warith.AZAWJAT, nbr, sharh, 1, maqam))
    }

    private fun mirathAlab() {
        if (!mInput.alab) return

        val bast: Int
        val maqam: Int
        val ro2os: Int
        val ta3seeb: Boolean

        var sharh = Warith.ALAB.getSharhPrefix()
        if (mFar3WarithDhakar) {
            sharh += "السدس 1\\6 فرضا فقط"
            bast = 1
            maqam = 6
            ro2os = 1
            ta3seeb = false
        } else if (mFar3WarithOntha) {
            sharh += "السدس 1\\6 فرضا والباقي تعصيبا بالنفس"
            bast = 1
            maqam = 6
            ro2os = 1
            ta3seeb = true
        } else {
            bast = 0
            ta3seeb = true
            if (!mJam3Alikhwa && mInput.alom && ((mInput.azawjat > 0) || mInput.zawj)) {
                sharh += "ثلثي 2\\3 الباقي تعصيبا بالنفس"
                maqam = 3      // not used anyway
                ro2os = 3
                mHal.mTassawi = false
                mHal.mShirkaTa3seeb = true
                mHal.mNaw3 = Naw3.NAW3_ALGHARRAWAYN
            } else {
                maqam = 1
                ro2os = 1
                sharh += "الباقي تعصيبا بالنفس"
            }
        }
        addMirath(Mirath(Warith.ALAB, sharh, bast, maqam, ta3seeb, ro2os))

        // alhajb bi alab
        if (mInput.aljad) {
            addHajb(Warith.ALJAD, Warith.ALAB)
        }
        if (mInput.madhab != Madhab.HAMBALI) {
            // تسقط الجدة من جهة الأب بالأب، ولا تسقط الجدة من جهة الأم بالأب
            if (mInput.aljadahLiAb) {
                addHajb(Warith.ALJADAH_LI_AB, Warith.ALAB)
            }
        }
        if (mInput.alikhwaAlashika >= 1) {
            addHajb(Warith.ALIKHWA_ALASHIKA, mInput.alikhwaAlashika, Warith.ALAB)
        }
        if (mInput.alakhawatAshakikat >= 1) {
            addHajb(Warith.ALAKHAWAT_ASHAKIKAT, mInput.alakhawatAshakikat, Warith.ALAB)
        }
        if (mInput.alikhwaLiOm >= 1) {
            addHajb(Warith.ALIKHWA_LI_OM, mInput.alikhwaLiOm, Warith.ALAB)
        }
        if (mInput.alakhawatLiOm >= 1) {
            addHajb(Warith.ALAKHAWAT_LI_OM, mInput.alakhawatLiOm, Warith.ALAB)
        }
        if (mInput.alikhwaLiAb >= 1) {
            addHajb(Warith.ALIKHWA_LI_AB, mInput.alikhwaLiAb, Warith.ALAB)
        }
        if (mInput.alakhawatLiAb >= 1) {
            addHajb(Warith.ALAKHAWAT_LI_AB, mInput.alakhawatLiAb, Warith.ALAB)
        }
        if (mInput.abnaAlikhwaAlashika >= 1) {
            addHajb(Warith.ABNA_ALIKHWA_ALASHIKA, mInput.abnaAlikhwaAlashika, Warith.ALAB)
        }
        if (mInput.abnaAlikhwaLiAb >= 1) {
            addHajb(Warith.ABNA_ALIKHWA_LI_AB, mInput.abnaAlikhwaLiAb, Warith.ALAB)
        }
        if (mInput.ala3mamAlashika >= 1) {
            addHajb(Warith.ALA3MAM_ALASHIKA, mInput.ala3mamAlashika, Warith.ALAB)
        }
        if (mInput.ala3mamLiAb >= 1) {
            addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ALAB)
        }
        if (mInput.abnaAla3mamAlashika >= 1) {
            addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ALAB)
        }
        if (mInput.abnaAla3mamLiAb >= 1) {
            addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ALAB)
        }
    }

    private fun mirathAljad() {
        if (!mInput.aljad || mInput.alab) return

        var sharh: String
        val bast: Int
        val maqam: Int
        val alakhawatAshakikatWaLiAb = (mInput.alakhawatAshakikat + mInput.alakhawatLiAb) > 0

        if (mFar3WarithDhakar) {
            sharh = Warith.ALJAD.getSharhPrefix()
            sharh += "السدس 1\\6 فرضا فقط"
            bast = 1
            maqam = 6
            addMirath(Mirath(Warith.ALJAD, sharh, bast, maqam))
        } else if (!mAlikhwaAlashikaWaLiAb && !alakhawatAshakikatWaLiAb) {
            // الجد يرث فرضا وتعصيبا أو تعصيبا فقط
            if (mFar3WarithOntha) {
                sharh = Warith.ALJAD.getSharhPrefix()
                sharh += "السدس 1\\6 فرضا و"
                bast = 1
                maqam = 6
            } else {             // الجد يرث بالتعصيب فقط
                sharh = ""
                bast = 0
                maqam = 1
            }
            sharh += Warith.ALJAD.getSharhPrefix()
            sharh += "الباقي تعصيبا بالنفس"
            addMirath(Mirath(Warith.ALJAD, sharh, bast, maqam, true))
        } else if (mInput.madhab == Madhab.HANAFI) {
            // عند الحنفية: الجد يحجب الإخوة والأخوات الأشقاء ولأب، ويرث تعصيبًا
            // (أو فرضًا وتعصيبًا مع الفرع الوارث الأنثى) ولا يقاسمهم.
            if (mFar3WarithOntha) {
                sharh = Warith.ALJAD.getSharhPrefix()
                sharh += "السدس 1\\6 فرضا و"
                bast = 1
                maqam = 6
            } else {
                sharh = ""
                bast = 0
                maqam = 1
            }
            sharh += Warith.ALJAD.getSharhPrefix()
            sharh += "الباقي تعصيبا بالنفس"
            addMirath(Mirath(Warith.ALJAD, sharh, bast, maqam, true))
            if (mInput.alikhwaAlashika >= 1) {
                addHajb(Warith.ALIKHWA_ALASHIKA, mInput.alikhwaAlashika, Warith.ALJAD)
            }
            if (mInput.alakhawatAshakikat >= 1) {
                addHajb(Warith.ALAKHAWAT_ASHAKIKAT, mInput.alakhawatAshakikat, Warith.ALJAD)
            }
            if (mInput.alikhwaLiAb >= 1) {
                addHajb(Warith.ALIKHWA_LI_AB, mInput.alikhwaLiAb, Warith.ALJAD)
            }
            if (mInput.alakhawatLiAb >= 1) {
                addHajb(Warith.ALAKHAWAT_LI_AB, mInput.alakhawatLiAb, Warith.ALJAD)
            }
        } else {
            bast = 0
            maqam = 1
            // عند الجمهور الجد يرث مع الإخوة بالأحظ له
            mAljadMa3aAlikhwa = AljadMa3aAlikhwa.NA3AM
            // يؤجل إلى ما بعد أصحاب الفروض وقبل الفصل في ميراث الإخوة بالتعصيب
        }

        // alhajb by aljad
        if (mInput.alikhwaLiOm >= 1) {
            addHajb(Warith.ALIKHWA_LI_OM, mInput.alikhwaLiOm, Warith.ALJAD)
        }
        if (mInput.alakhawatLiOm >= 1) {
            addHajb(Warith.ALAKHAWAT_LI_OM, mInput.alakhawatLiOm, Warith.ALJAD)
        }
        if (mInput.abnaAlikhwaAlashika >= 1) {
            addHajb(Warith.ABNA_ALIKHWA_ALASHIKA, mInput.abnaAlikhwaAlashika, Warith.ALJAD)
        }
        if (mInput.abnaAlikhwaLiAb >= 1) {
            addHajb(Warith.ABNA_ALIKHWA_LI_AB, mInput.abnaAlikhwaLiAb, Warith.ALJAD)
        }
        if (mInput.ala3mamAlashika >= 1) {
            addHajb(Warith.ALA3MAM_ALASHIKA, mInput.ala3mamAlashika, Warith.ALJAD)
        }
        if (mInput.ala3mamLiAb >= 1) {
            addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ALJAD)
        }
        if (mInput.abnaAla3mamAlashika >= 1) {
            addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ALJAD)
        }
        if (mInput.abnaAla3mamLiAb >= 1) {
            addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ALJAD)
        }
    }

    private fun mirathAlom() {
        if (!mInput.alom) return

        val bast: Int
        val maqam: Int
        val ro2os: Int
        val ta3seeb: Boolean

        var sharh = Warith.ALOM.getSharhPrefix()
        if (mJam3Alikhwa || mFar3Warith) {
            sharh += "السدس 1\\6 فرضا"
            bast = 1
            maqam = 6
            ro2os = 1
            ta3seeb = false
        } else if (mInput.alab && ((mInput.azawjat > 0) || mInput.zawj)) {
            sharh = "الأم ترث ثلث 1\\3 الباقي"
            bast = 0
            maqam = 3  // not used anyway
            ro2os = 3
            ta3seeb = true
            mHal.mTassawi = false
            mHal.mShirkaTa3seeb = true
            mHal.mNaw3 = Naw3.NAW3_ALGHARRAWAYN
        } else {
            sharh += "الثلث 1\\3 فرضا"
            bast = 1
            maqam = 3
            ro2os = 1
            ta3seeb = false
        }
        addMirath(Mirath(Warith.ALOM, sharh, bast, maqam, ta3seeb, ro2os))

        // alhajb bi alom
        if (mInput.aljadahLiAb) {
            addHajb(Warith.ALJADAH_LI_AB, Warith.ALOM)
        }
        if (mInput.aljadahLiOm) {
            addHajb(Warith.ALJADAH_LI_OM, Warith.ALOM)
        }
    }

    private fun mirathAljadat() {
        if (mInput.alom) return

        var sharh: String
        var ro2os: Int

        if (mInput.aljadahLiAb && (!mInput.alab || mInput.madhab == Madhab.HAMBALI)) {
            sharh = "الجدة لأب "
            if (mInput.aljadahLiOm) {
                sharh += "تشترك (بالتساوي) مع الجدة لأم في السدس 1\\6 فرضا"
                ro2os = 2
            } else {
                sharh += "ترث السدس 1\\6 فرضا"
                ro2os = 1
            }
            addMirath(Mirath(Warith.ALJADAH_LI_AB, sharh, 1, 6, ro2os))
        }

        if (mInput.aljadahLiOm) {
            sharh = "الجدة لأم "
            if (mInput.aljadahLiAb && (!mInput.alab || mInput.madhab == Madhab.HAMBALI)) {
                sharh += "تشترك (بالتساوي) مع الجدة لأب في السدس 1\\6 فرضا"
                ro2os = 2
            } else {
                sharh += "ترث السدس 1\\6 فرضا"
                ro2os = 1
            }
            addMirath(Mirath(Warith.ALJADAH_LI_OM, sharh, 1, 6, ro2os))
        }
    }

    private fun mirathAwladAlom() {
        val nbrA = mInput.alikhwaLiOm
        val nbrB = mInput.alakhawatLiOm
        val awladAlom = nbrA + nbrB
        if (awladAlom == 0) return

        if (mFar3Warith) {
            if (nbrA > 0) {
                addHajb(Warith.ALIKHWA_LI_OM, nbrA, "الفرع الوارث")
            }
            if (nbrB > 0) {
                addHajb(Warith.ALAKHAWAT_LI_OM, nbrB, "الفرع الوارث")
            }
        } else if (!mAslWarithDhaker) { // hajb by asl warith dhaker done above
            var sharh: String

            if (awladAlom > 1) {
                // Mushtarika?
                val nbrAa = mInput.alikhwaAlashika
                val ashika = nbrAa + mInput.alakhawatAshakikat
                var ro2os = awladAlom
                var ishtirak = false
                var ma3aAshika = ""

                if (!mInput.male && mInput.zawj && nbrAa > 0 &&
                    (mInput.alom || mInput.aljadahLiOm || mInput.aljadahLiAb)
                ) {
                    mHal.mNaw3 = Naw3.NAW3_MUSHTARIKA
                    if (mInput.madhab == Madhab.MALIKI || mInput.madhab == Madhab.CHAFI3I) {
                        ishtirak = true
                        ma3aAshika = Warith.ALIKHWA_ALASHIKA.getAlikhwaAshika(mInput)
                        ro2os = awladAlom + ashika
                    }
                }

                if (nbrA > 0) {
                    if (nbrB > 0) {
                        var sharh2: String

                        sharh = Warith.ALIKHWA_LI_OM.getSharhPrefix(nbrA, Warith.ALAKHAWAT_LI_OM, nbrB, true)
                        sharh += "الثلث 1\\3 فرضا"
                        sharh2 = Warith.ALAKHAWAT_LI_OM.getSharhPrefix(nbrB, Warith.ALIKHWA_LI_OM, nbrA, true)
                        sharh2 += "الثلث 1\\3 فرضا"
                        if (ishtirak) {
                            sharh += "، ويشترك معهم أيضا (بالتساوي)" + ma3aAshika
                            sharh2 += "، ويشترك معهم أيضا (بالتساوي) " + ma3aAshika
                        }
                        addMirath(Mirath(Warith.ALIKHWA_LI_OM, nbrA, sharh, 1, 3, ro2os))
                        addMirath(Mirath(Warith.ALAKHAWAT_LI_OM, nbrB, sharh2, 1, 3, ro2os))
                    } else {
                        sharh = Warith.ALIKHWA_LI_OM.getSharhPrefix(nbrA)
                        sharh += "الثلث 1\\3 فرضا"
                        if (ishtirak) {
                            sharh += "، ويشترك معه" + (if (nbrA > 1) "م" else "")
                            sharh += " أيضا (بالتساوي) " + ma3aAshika
                        }
                        addMirath(Mirath(Warith.ALIKHWA_LI_OM, nbrA, sharh, 1, 3, ro2os))
                    }
                } else if (nbrB > 0) {
                    sharh = Warith.ALAKHAWAT_LI_OM.getSharhPrefix(nbrB)
                    sharh += "الثلث 1\\3 فرضا"
                    if (ishtirak) {
                        sharh += "، ويشترك معه" + (if (nbrB > 1) "نّ" else "ا")
                        sharh += " أيضا (بالتساوي) " + ma3aAshika
                    }
                    addMirath(Mirath(Warith.ALAKHAWAT_LI_OM, nbrB, sharh, 1, 3, ro2os))
                }
            } else if (nbrA == 1) {
                sharh = Warith.ALIKHWA_LI_OM.getSharhPrefix()
                sharh += "السدس 1\\6 فرضا"
                addMirath(Mirath(Warith.ALIKHWA_LI_OM, sharh, 1, 6))
            } else { // nbrB == 1
                sharh = Warith.ALAKHAWAT_LI_OM.getSharhPrefix()
                sharh += "السدس 1\\6 فرضا"
                addMirath(Mirath(Warith.ALAKHAWAT_LI_OM, sharh, 1, 6))
            }
        }
    }

    private fun mirathAlbanatBiAlfardh() {
        if (mInput.alabna > 0) return

        var sharh: String
        val bast: Int
        val maqam: Int
        val nbr = mInput.albanat

        // mirath albanat ma3a 3adam wojud alabna
        if (nbr == 1) {
            sharh = Warith.ALBANAT.getSharhPrefix()
            sharh += "النصف 1\\2 فرضا"
            addMirath(Mirath(Warith.ALBANAT, sharh, 1, 2))
            if ((mInput.abnaAlabna == 0) && (mInput.banatAlabna > 0)) {
                sharh = Warith.BANAT_ALABNA.getSharhPrefix(mInput.banatAlabna)
                sharh += "السدس 1\\6 تتمة الثلثين فرضا"
                addMirath(Mirath(Warith.BANAT_ALABNA, mInput.banatAlabna, sharh, 1, 6))
            }
        } else if (nbr >= 2) {
            sharh = Warith.ALBANAT.getSharhPrefix(nbr)
            sharh += "الثلثين 2\\3 فرضا"
            addMirath(Mirath(Warith.ALBANAT, nbr, sharh, 2, 3))
            if ((mInput.abnaAlabna == 0) && (mInput.banatAlabna > 0)) {
                addHajb(Warith.BANAT_ALABNA, mInput.banatAlabna, "الجمع من البنات")
            }
        } else { // nbr == 0
            // same logic holds for 2nd generation if present
            if ((mInput.abnaAlabna == 0) && (mInput.banatAlabna > 0)) {
                sharh = Warith.BANAT_ALABNA.getSharhPrefix(mInput.banatAlabna)
                if (mInput.banatAlabna == 1) {
                    bast = 1; maqam = 2
                    sharh += "النصف 1\\2 فرضا"
                } else {
                    bast = 2; maqam = 3
                    sharh += "الثلثين 2\\3 فرضا"
                }
                addMirath(Mirath(Warith.BANAT_ALABNA, mInput.banatAlabna, sharh, bast, maqam))
            }
        }
    }

    private fun mirathAlakhawatAshakikatBiAlfardh() {
        // mirath alakhawat ashakikat 3inda 3adam wojud alikhwa alashika
        val nbr = mInput.alakhawatAshakikat
        if ((nbr == 0) || mInput.alab || mFar3WarithDhakar || (mInput.alikhwaAlashika > 0) ||
            mFar3WarithOntha || (mAljadMa3aAlikhwa != AljadMa3aAlikhwa.LA)
        ) return

        val bast: Int
        val maqam: Int

        var sharh: String
        sharh = Warith.ALAKHAWAT_ASHAKIKAT.getSharhPrefix(nbr)
        if (nbr == 1) {
            bast = 1; maqam = 2
            sharh += "النصف 1\\2 فرضا"
        } else { // (nbr >= 2)
            bast = 2; maqam = 3
            sharh += "الثلثين 2\\3 فرضا"
            if ((mInput.alakhawatLiAb >= 1) && (mInput.alikhwaLiAb == 0)) {
                addHajb(Warith.ALAKHAWAT_LI_AB, nbr, Warith.ALAKHAWAT_ASHAKIKAT.getName(mInput.alakhawatAshakikat))
            }
        }
        addMirath(Mirath(Warith.ALAKHAWAT_ASHAKIKAT, nbr, sharh, bast, maqam))
    }

    private fun mirathAlakhawatLiAbBiAlfardh() {
        // mirath alakhawat li ab 3inda 3adam wojud alikhwa
        val nbr = mInput.alakhawatLiAb
        if ((nbr == 0) || mInput.alab || mFar3WarithDhakar || mAlikhwaAlashikaWaLiAb ||
            mAlakhawatAshakikat3assabatMa3aLghayr || mFar3WarithOntha ||
            (mAljadMa3aAlikhwa != AljadMa3aAlikhwa.LA)
        ) return

        var sharh: String
        val bast: Int
        val maqam: Int

        sharh = Warith.ALAKHAWAT_LI_AB.getSharhPrefix(nbr)
        if (mInput.alakhawatAshakikat == 0) {
            if (nbr == 1) {
                bast = 1; maqam = 2
                sharh += "النصف 1\\2 فرضا"
            } else { // (nbr >= 2)
                bast = 2; maqam = 3
                sharh += "الثلثين 2\\3 فرضا"
            }
            addMirath(Mirath(Warith.ALAKHAWAT_LI_AB, nbr, sharh, bast, maqam))
        } else if (mInput.alakhawatAshakikat == 1) {
            bast = 1; maqam = 6
            sharh += "السدس 1\\6 تتمة الثلثين فرضا"
            addMirath(Mirath(Warith.ALAKHAWAT_LI_AB, nbr, sharh, bast, maqam))
        }
        // else hajb by alakhawat_ashakikat() >=2 handled above
    }

    private fun mirathAlabnaWaAlbanatBita3seeb() {
        // mirath alabna + albanat 3inda woujoud alabna
        val nbrA = mInput.alabna
        if (nbrA == 0) return

        var sharh: String
        val nbrB = mInput.albanat
        if (nbrB == 0) {
            sharh = Warith.ALABNA.getSharhPrefix(nbrA)
            sharh += " الباقي تعصيبا بالنفس"
            addMirath(Mirath(Warith.ALABNA, nbrA, sharh))
        } else {
            val ro2os = 2 * nbrA + nbrB
            mHal.mTassawi = false
            mHal.mShirkaTa3seeb = true
            sharh = Warith.ALABNA.getSharhPrefix(nbrA, Warith.ALBANAT, nbrB)
            sharh += "الباقي تعصيبا بالنفس"
            addMirath(Mirath(Warith.ALABNA, nbrA, sharh, ro2os))

            sharh = Warith.ALBANAT.getSharhPrefix(nbrB, Warith.ALABNA, nbrA)
            sharh += "الباقي تعصيبا بالغير"
            addMirath(Mirath(Warith.ALBANAT, nbrB, sharh, ro2os))
        }

        // hajb by alabna
        if (mInput.abnaAlabna > 0) {
            addHajb(Warith.ABNA_ALABNA, mInput.abnaAlabna, Warith.ALABNA, nbrA)
        }
        if (mInput.banatAlabna > 0) {
            addHajb(Warith.BANAT_ALABNA, mInput.banatAlabna, Warith.ALABNA, nbrA)
        }
        if (mInput.alikhwaAlashika > 0) {
            addHajb(Warith.ALIKHWA_ALASHIKA, mInput.alikhwaAlashika, Warith.ALABNA, nbrA)
        }
        if (mInput.alakhawatAshakikat > 0) {
            addHajb(Warith.ALAKHAWAT_ASHAKIKAT, mInput.alakhawatAshakikat, Warith.ALABNA, nbrA)
        }
        if (mInput.alikhwaLiAb > 0) {
            addHajb(Warith.ALIKHWA_LI_AB, mInput.alikhwaLiAb, Warith.ALABNA, nbrA)
        }
        if (mInput.alakhawatLiAb > 0) {
            addHajb(Warith.ALAKHAWAT_LI_AB, mInput.alakhawatLiAb, Warith.ALABNA, nbrA)
        }
        // الحجب تم بالفرع الوارث سابقا في ميراث أولاد الأم
        if (mInput.abnaAlikhwaAlashika > 0) {
            addHajb(Warith.ABNA_ALIKHWA_ALASHIKA, mInput.abnaAlikhwaAlashika, Warith.ALABNA, nbrA)
        }
        if (mInput.abnaAlikhwaLiAb > 0) {
            addHajb(Warith.ABNA_ALIKHWA_LI_AB, mInput.abnaAlikhwaLiAb, Warith.ALABNA, nbrA)
        }
        if (mInput.ala3mamAlashika > 0) {
            addHajb(Warith.ALA3MAM_ALASHIKA, mInput.ala3mamAlashika, Warith.ALABNA, nbrA)
        }
        if (mInput.ala3mamLiAb > 0) {
            addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ALABNA, nbrA)
        }
        if (mInput.abnaAla3mamAlashika > 0) {
            addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ALABNA, nbrA)
        }
        if (mInput.abnaAla3mamLiAb > 0) {
            addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ALABNA, nbrA)
        }
    }

    private fun mirathAbnaWaBanatAlabnaBita3seeb() {
        val nbrA = mInput.abnaAlabna
        if ((nbrA == 0) || (mInput.alabna > 0)) return

        var sharh: String
        val nbrB = mInput.banatAlabna

        if (nbrB == 0) {
            sharh = Warith.ABNA_ALABNA.getSharhPrefix(nbrA)
            sharh += "الباقي تعصيبا بالنفس"
            addMirath(Mirath(Warith.ABNA_ALABNA, nbrA, sharh))
        } else {
            val ro2os = 2 * nbrA + nbrB
            mHal.mTassawi = false
            mHal.mShirkaTa3seeb = true
            sharh = Warith.ABNA_ALABNA.getSharhPrefix(nbrA, Warith.BANAT_ALABNA, nbrB)
            sharh += "الباقي تعصيبا بالنفس"
            addMirath(Mirath(Warith.ABNA_ALABNA, nbrA, sharh, ro2os))

            sharh = Warith.BANAT_ALABNA.getSharhPrefix(nbrB, Warith.ABNA_ALABNA, nbrA)
            sharh += "الباقي تعصيبا بالغير"
            addMirath(Mirath(Warith.BANAT_ALABNA, nbrB, sharh, ro2os))
        }

        // hajb by abna alabna
        if (mInput.alikhwaAlashika > 0) {
            addHajb(Warith.ALIKHWA_ALASHIKA, mInput.alikhwaAlashika, Warith.ABNA_ALABNA, nbrA)
        }
        if (mInput.alakhawatAshakikat > 0) {
            addHajb(Warith.ALAKHAWAT_ASHAKIKAT, mInput.alakhawatAshakikat, Warith.ABNA_ALABNA, nbrA)
        }
        if (mInput.alikhwaLiAb > 0) {
            addHajb(Warith.ALIKHWA_LI_AB, mInput.alikhwaLiAb, Warith.ABNA_ALABNA, nbrA)
        }
        if (mInput.alakhawatLiAb > 0) {
            addHajb(Warith.ALAKHAWAT_LI_AB, mInput.alakhawatLiAb, Warith.ABNA_ALABNA, nbrA)
        }
        // الحجب تم بالفرع الوارث سابقا في ميراث أولاد الأم
        if (mInput.abnaAlikhwaAlashika > 0) {
            addHajb(Warith.ABNA_ALIKHWA_ALASHIKA, mInput.abnaAlikhwaAlashika, Warith.ABNA_ALABNA, nbrA)
        }
        if (mInput.abnaAlikhwaLiAb > 0) {
            addHajb(Warith.ABNA_ALIKHWA_LI_AB, mInput.abnaAlikhwaLiAb, Warith.ABNA_ALABNA, nbrA)
        }
        if (mInput.ala3mamAlashika > 0) {
            addHajb(Warith.ALA3MAM_ALASHIKA, mInput.ala3mamAlashika, Warith.ABNA_ALABNA, nbrA)
        }
        if (mInput.ala3mamLiAb > 0) {
            addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ABNA_ALABNA, nbrA)
        }
        if (mInput.abnaAla3mamAlashika > 0) {
            addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ABNA_ALABNA, nbrA)
        }
        if (mInput.abnaAla3mamLiAb > 0) {
            addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ABNA_ALABNA, nbrA)
        }
    }

    private fun mirathAlashikaWaAshakikatBita3seeb(halIdx: Int, muqassamaMa3aAljad: Boolean, ta3seebBiljad: Boolean) {
        // Here be dragons
        if (mFar3WarithDhakar || mInput.alab || (mInput.aljad && mInput.madhab == Madhab.HANAFI)) return

        var sharh: String
        val nbrA = mInput.alikhwaAlashika
        val nbrB = mInput.alakhawatAshakikat

        if (nbrA > 0) {
            var ro2os = 2 * nbrA + nbrB
            var ishtirak = false
            var ma3aAlikhwaLiOm = ""

            if (mHal.mNaw3 == Naw3.NAW3_MUSHTARIKA &&
                (mInput.madhab == Madhab.MALIKI || mInput.madhab == Madhab.CHAFI3I)
            ) {
                ishtirak = true
                ma3aAlikhwaLiOm = Warith.ALIKHWA_LI_OM.getAlikhwaLiOm(mInput)
                ro2os = mInput.alikhwaLiOm + mInput.alakhawatLiOm + nbrA + nbrB
            }

            if (nbrB == 0) {
                sharh = Warith.ALIKHWA_ALASHIKA.getSharhPrefix(nbrA)
                if (ishtirak) {
                    mHalList[halIdx].mShirkaTa3seeb = true
                    sharh += "الثلث 1\\3، ويشترك معه" + (if (nbrA > 1) "م" else "")
                    sharh += " أيضا (بالتساوي) " + ma3aAlikhwaLiOm
                    // Here be dragons: Mirath.ta3seeb below is false so Ikhwa Ashika are counted with Awlad Alom
                    addMirath(halIdx, Mirath(Warith.ALIKHWA_ALASHIKA, nbrA, sharh, 1, 3, ro2os))
                } else {
                    sharh += "الباقي تعصيبا بالنفس"
                    if (muqassamaMa3aAljad) { sharh += " ومقاسمة مع الجد" }
                    addMirath(halIdx, Mirath(Warith.ALIKHWA_ALASHIKA, nbrA, sharh))
                }
            } else {
                var sharh2: String

                mHalList[halIdx].mShirkaTa3seeb = true
                if (ishtirak) {
                    sharh = Warith.ALIKHWA_ALASHIKA.getSharhPrefix(nbrA, Warith.ALAKHAWAT_ASHAKIKAT, nbrB, true)
                    sharh2 = Warith.ALAKHAWAT_ASHAKIKAT.getSharhPrefix(nbrB, Warith.ALIKHWA_ALASHIKA, nbrA, true)
                    mHalList[halIdx].mTassawi = true
                    sharh += "الثلث 1\\3، ويشترك معهم أيضا (بالتساوي) " + ma3aAlikhwaLiOm
                    sharh2 += "الثلث 1\\3، ويشترك معهم أيضا (بالتساوي) " + ma3aAlikhwaLiOm
                    addMirath(halIdx, Mirath(Warith.ALIKHWA_ALASHIKA, nbrA, sharh, 1, 3, ro2os))
                    addMirath(halIdx, Mirath(Warith.ALAKHAWAT_ASHAKIKAT, nbrB, sharh2, 1, 3, ro2os))
                } else {
                    sharh = Warith.ALIKHWA_ALASHIKA.getSharhPrefix(nbrA, Warith.ALAKHAWAT_ASHAKIKAT, nbrB)
                    sharh2 = Warith.ALAKHAWAT_ASHAKIKAT.getSharhPrefix(nbrB, Warith.ALIKHWA_ALASHIKA, nbrA)
                    mHalList[halIdx].mTassawi = false
                    sharh += "الباقي تعصيبا بالنفس"
                    sharh2 += "الباقي تعصيبا بالغير"
                    if (muqassamaMa3aAljad) {
                        sharh += " ومقاسمة مع الجد"
                        sharh2 += " ومقاسمة مع الجد"
                    }
                    addMirath(halIdx, Mirath(Warith.ALIKHWA_ALASHIKA, nbrA, sharh, ro2os))
                    addMirath(halIdx, Mirath(Warith.ALAKHAWAT_ASHAKIKAT, nbrB, sharh2, ro2os))
                }
            }

            // Hajb bi alikhwa is the same for all Jad & Ikhwa cases. So we do it only once.
            if (halIdx == 0) {
                // الحجب بالإخوة الأشقاء
                if (mInput.alikhwaLiAb > 0) {
                    addHajb(Warith.ALIKHWA_LI_AB, mInput.alikhwaLiAb, Warith.ALIKHWA_ALASHIKA, nbrA)
                }
                if (mInput.alakhawatLiAb > 0) {
                    addHajb(Warith.ALAKHAWAT_LI_AB, mInput.alakhawatLiAb, Warith.ALIKHWA_ALASHIKA, nbrA)
                }
                if (mInput.abnaAlikhwaAlashika > 0) {
                    addHajb(Warith.ABNA_ALIKHWA_ALASHIKA, mInput.abnaAlikhwaAlashika, Warith.ALIKHWA_ALASHIKA, nbrA)
                }
                if (mInput.abnaAlikhwaLiAb > 0) {
                    addHajb(Warith.ABNA_ALIKHWA_LI_AB, mInput.abnaAlikhwaAlashika, Warith.ALIKHWA_ALASHIKA, nbrA)
                }
                if (mInput.ala3mamAlashika > 0) {
                    addHajb(Warith.ALA3MAM_ALASHIKA, mInput.ala3mamAlashika, Warith.ALIKHWA_ALASHIKA, nbrA)
                }
                if (mInput.ala3mamLiAb > 0) {
                    addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ALIKHWA_ALASHIKA, nbrA)
                }
                if (mInput.abnaAla3mamAlashika > 0) {
                    addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ALIKHWA_ALASHIKA, nbrA)
                }
                if (mInput.abnaAla3mamLiAb > 0) {
                    addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ALIKHWA_ALASHIKA, nbrA)
                }
            }
        } else if (nbrB > 0) {
            if (mFar3WarithOntha) {
                sharh = Warith.ALAKHAWAT_ASHAKIKAT.getSharhPrefix(nbrB)
                sharh += "الباقي تعصيبا مع الغير"
                if (muqassamaMa3aAljad) { sharh += " ومقاسمة مع الجد" }
                addMirath(halIdx, Mirath(Warith.ALAKHAWAT_ASHAKIKAT, nbrB, sharh))
                mAlakhawatAshakikat3assabatMa3aLghayr = true
                mAlakhawat3assabatMa3aLghayr = true

                // الأخت الشقيقة حال العصبة مع الغير (أي مع الفرع الوارث الأنثى) تقمن مقام الإخوة الأشقاء وتعملن عملهم في الحجب
                if (halIdx == 0) {
                    if (mInput.alikhwaLiAb >= 1) {
                        addHajb(Warith.ALIKHWA_LI_AB, mInput.alikhwaLiAb, Warith.ALAKHAWAT_ASHAKIKAT, nbrB)
                    }
                    if (mInput.alakhawatLiAb >= 1) {
                        addHajb(Warith.ALAKHAWAT_LI_AB, mInput.alakhawatLiAb, Warith.ALAKHAWAT_ASHAKIKAT, nbrB)
                    }
                    if (mInput.abnaAlikhwaAlashika >= 1) {
                        addHajb(Warith.ABNA_ALIKHWA_ALASHIKA, mInput.abnaAlikhwaAlashika, Warith.ALAKHAWAT_ASHAKIKAT, nbrB)
                    }
                    if (mInput.abnaAlikhwaLiAb >= 1) {
                        addHajb(Warith.ABNA_ALIKHWA_LI_AB, mInput.abnaAlikhwaLiAb, Warith.ALAKHAWAT_ASHAKIKAT, nbrB)
                    }
                    if (mInput.ala3mamAlashika >= 1) {
                        addHajb(Warith.ALA3MAM_ALASHIKA, mInput.ala3mamAlashika, Warith.ALAKHAWAT_ASHAKIKAT, nbrB)
                    }
                    if (mInput.ala3mamLiAb >= 1) {
                        addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ALAKHAWAT_ASHAKIKAT, nbrB)
                    }
                    if (mInput.abnaAla3mamAlashika >= 1) {
                        addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ALAKHAWAT_ASHAKIKAT, nbrB)
                    }
                    if (mInput.abnaAla3mamLiAb >= 1) {
                        addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ALAKHAWAT_ASHAKIKAT, nbrB)
                    }
                }
            } else if (ta3seebBiljad) {
                // الأخت بلا أخ ولا فرع وارث أنثى مع الجد تصبح عصبة به وترث الباقي إلى النصف (أو الباقي إلى الثلثين للأختين)
                mAlakhawatTarithnaAlbakiIlaAlfardh = true
                mHalList[halIdx].mShirkaTa3seeb = false
                mHalList[halIdx].mTassawi = false
                sharh = Warith.ALAKHAWAT_ASHAKIKAT.getSharhPrefix(nbrB, false)
                sharh += "الباقي إلى "
                val bast: Int
                val maqam: Int
                if (nbrB == 1) {
                    sharh += "النصف 1\\2"
                    bast = 1; maqam = 2
                } else {
                    sharh += "الثلثين 2\\3"
                    bast = 2; maqam = 3
                }
                sharh += " بعد نصيب الجد"
                addMirath(halIdx, Mirath(Warith.ALAKHAWAT_ASHAKIKAT, nbrB, sharh, bast, maqam, true, nbrB))
            }
            // else يرثن بالفرض وقد تم أعلاه
        }
    }

    private fun mirathAlikhwaWaAlakhawatLiAbBita3seeb(halIdx: Int, muqassamaMa3aAljad: Boolean, ta3seebBiljad: Boolean) {
        if (mFar3WarithDhakar || mInput.alab || (mInput.aljad && mInput.madhab == Madhab.HANAFI) ||
            (mInput.alikhwaAlashika > 0) || mAlakhawatAshakikat3assabatMa3aLghayr
        ) return

        var sharh: String
        val name: String
        val nbrA = mInput.alikhwaLiAb
        val nbrB = mInput.alakhawatLiAb

        if (nbrA > 0) {
            if (nbrB == 0) {
                sharh = Warith.ALIKHWA_LI_AB.getSharhPrefix(nbrA)
                sharh += "الباقي تعصيبا بالنفس"
                if (muqassamaMa3aAljad && !mAlakhawatTarithnaAlbakiIlaAlfardh) { sharh += " ومقاسمة مع الجد" }
                addMirath(halIdx, Mirath(Warith.ALIKHWA_LI_AB, nbrA, sharh, nbrA))
            } else {
                var sharh2: String
                mHalList[halIdx].mTassawi = false
                mHalList[halIdx].mShirkaTa3seeb = true
                sharh = Warith.ALIKHWA_LI_AB.getSharhPrefix(nbrA, Warith.ALAKHAWAT_LI_AB, nbrB)
                sharh2 = Warith.ALAKHAWAT_LI_AB.getSharhPrefix(nbrB, Warith.ALIKHWA_LI_AB, nbrA)
                sharh += "الباقي تعصيبا بالنفس"
                sharh2 += "الباقي تعصيبا بالغير"
                if (muqassamaMa3aAljad && !mAlakhawatTarithnaAlbakiIlaAlfardh) {
                    sharh += " ومقاسمة مع الجد"
                    sharh2 += " ومقاسمة مع الجد"
                }
                addMirath(halIdx, Mirath(Warith.ALIKHWA_LI_AB, nbrA, sharh, 2 * nbrA + nbrB))
                addMirath(halIdx, Mirath(Warith.ALAKHAWAT_LI_AB, nbrB, sharh2, 2 * nbrA + nbrB))
            }

            // Hajb bi alikhwa is the same for all Jad & Ikhwa cases. So we do it only once.
            if (halIdx == 0) {
                // alhajb by alikhwa li ab
                if (mInput.abnaAlikhwaAlashika > 0) {
                    addHajb(Warith.ABNA_ALIKHWA_ALASHIKA, mInput.abnaAlikhwaAlashika, Warith.ALIKHWA_LI_AB, nbrA)
                }
                if (mInput.abnaAlikhwaLiAb > 0) {
                    addHajb(Warith.ABNA_ALIKHWA_LI_AB, mInput.abnaAlikhwaLiAb, Warith.ALIKHWA_LI_AB, nbrA)
                }
                if (mInput.ala3mamAlashika > 0) {
                    addHajb(Warith.ALA3MAM_ALASHIKA, mInput.ala3mamAlashika, Warith.ALIKHWA_LI_AB, nbrA)
                }
                if (mInput.ala3mamLiAb > 0) {
                    addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ALIKHWA_LI_AB, nbrA)
                }
                if (mInput.abnaAla3mamAlashika > 0) {
                    addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ALIKHWA_LI_AB, nbrA)
                }
                if (mInput.abnaAla3mamLiAb > 0) {
                    addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ALIKHWA_LI_AB, nbrA)
                }
            }
        } else if (nbrB > 0) {
            if (mFar3WarithOntha) {
                sharh = Warith.ALAKHAWAT_LI_AB.getSharhPrefix(nbrB)
                sharh += " الباقي تعصيبا مع الغير"
                if (muqassamaMa3aAljad) { sharh += " ومقاسمة مع الجد" }
                addMirath(halIdx, Mirath(Warith.ALAKHAWAT_LI_AB, nbrB, sharh))
                mAlakhawat3assabatMa3aLghayr = true

                // alhajb by ALAKHAWAT_LI_AB
                if (halIdx == 0) {
                    if (mInput.abnaAlikhwaAlashika >= 1) {
                        addHajb(Warith.ABNA_ALIKHWA_ALASHIKA, mInput.abnaAlikhwaAlashika, Warith.ALAKHAWAT_LI_AB, nbrB)
                    }
                    if (mInput.abnaAlikhwaLiAb >= 1) {
                        addHajb(Warith.ABNA_ALIKHWA_LI_AB, mInput.abnaAlikhwaLiAb, Warith.ALAKHAWAT_LI_AB, nbrB)
                    }
                    if (mInput.ala3mamAlashika >= 1) {
                        addHajb(Warith.ALA3MAM_ALASHIKA, mInput.ala3mamAlashika, Warith.ALAKHAWAT_LI_AB, nbrB)
                    }
                    if (mInput.ala3mamLiAb >= 1) {
                        addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ALAKHAWAT_LI_AB, nbrB)
                    }
                    if (mInput.abnaAla3mamAlashika >= 1) {
                        addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ALAKHAWAT_LI_AB, nbrB)
                    }
                    if (mInput.abnaAla3mamLiAb >= 1) {
                        addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ALAKHAWAT_LI_AB, nbrB)
                    }
                }
            } else if (ta3seebBiljad) {
                // الأخت لأب بلا أخ ولا فرع وارث أنثى مع الجد تصبح عصبة به وترث الباقي إلى النصف (أو الباقي إلى الثلثين للأختين)
                // هذا إذا بقي شيء بعد الأخوات الشقيقات وإلا سقطت
                mHalList[halIdx].mShirkaTa3seeb = false
                mHalList[halIdx].mTassawi = false
                sharh = Warith.ALAKHAWAT_LI_AB.getSharhPrefix(nbrB, false)
                name = Warith.ALAKHAWAT_LI_AB.getName(nbrB)
                sharh += "الباقي إلى "
                val bast: Int
                val maqam: Int
                if (nbrB == 1) {
                    sharh += "النصف 1\\2"
                    bast = 1; maqam = 2
                } else {
                    sharh += "الثلثين 2\\3"
                    bast = 2; maqam = 3
                }
                sharh += " بعد نصيب الجد"
                if (!mAlakhawatTarithnaAlbakiIlaAlfardh) {
                    mAlakhawatTarithnaAlbakiIlaAlfardh = true
                    addMirath(halIdx, Mirath(Warith.ALAKHAWAT_LI_AB, nbrB, sharh, bast, maqam, true, nbrB))
                } else {
                    val shakikatName = Warith.ALAKHAWAT_ASHAKIKAT.getName(mInput.alakhawatAshakikat)
                    sharh += " و" + shakikatName
                    sharh += ". لكن لم يبق شيء، فتسقط "
                    sharh += name
                    addMirath(halIdx, Mirath(Warith.ALAKHAWAT_LI_AB, nbrB, sharh, 0, 1, true, nbrB))
                }
            }
            // else يرثن بالفرض وقد تم أعلاه
        }
    }

    private fun mirathAljadMa3aAlikhwa() {
        val tassawi = mInput.alakhawatAshakikat == 0 && mInput.alakhawatLiAb == 0

        val ro2osAljad = if (tassawi) 1 else 2
        val ro2osAshika = if (tassawi) mInput.alikhwaAlashika else mInput.alikhwaAlashika * 2 + mInput.alakhawatAshakikat
        val ro2osLiAb = if (tassawi) mInput.alikhwaLiAb else mInput.alikhwaLiAb * 2 + mInput.alakhawatLiAb
        val ro2osAlikhwa = ro2osAshika + ro2osLiAb
        val ro2os = ro2osAljad + ro2osAlikhwa

        var sharh = Warith.ALJAD.getSharhMa3aAlikhwaPrefix(mInput)

        // هل هناك صاحب فرض آخر غير الجد
        if (mHal.mNbrFurudh == 0) {
            if (ro2osAlikhwa >= 2 * ro2osAljad) {
                mAljadMa3aAlikhwa = AljadMa3aAlikhwa.THULUTH_ALMAL
                sharh += "الثلث 1\\3"
                addMirath(Mirath(Warith.ALJAD, sharh, 1, 3))
                mirathAlashikaWaAshakikatBita3seeb(0, false, true)
                mirathAlikhwaWaAlakhawatLiAbBita3seeb(0, false, true)
            } else {
                mAljadMa3aAlikhwa = AljadMa3aAlikhwa.MUQASSAMA
                mHal.mShirkaTa3seeb = true
                sharh += "المقاسمة"
                addMirath(Mirath(Warith.ALJAD, 1, sharh, ro2os)) // يُحسب عليه جميع الإخوة
                mirathAlashikaWaAshakikatBita3seeb(0, true, true)
                mirathAlikhwaWaAlakhawatLiAbBita3seeb(0, true, true)
            }
        } else {
            mAljadMa3aAlikhwa = AljadMa3aAlikhwa.MA3A_FARDH

            // مؤقتا نحسب ثلاث مسائل حيث يأخذ الجد في الأولى ([0]mHalList) السدس فرضا،
            // وفي الثانية (mHalList[1]) ثلث الباقي تعصيبا،
            // وفي الثالثة (mHalList[2]) يقاسم الإخوة كأخ منهم تعصيبا،
            // ثم عند الحساب بعد إكمال كل الورثة نختار له الأحظ من هذه المسائل الثلاثة.
            mHalList.add(WarathahOutput())
            mHalList.add(WarathahOutput())

            // 1
            addMirath(0, Mirath(Warith.ALJAD, sharh + "السدس 1\\6 فرضا", 1, 6))
            mirathAlashikaWaAshakikatBita3seeb(0, false, true)
            mirathAlikhwaWaAlakhawatLiAbBita3seeb(0, false, true)

            // 2
            mHalList[1].mShirkaTa3seeb = true
            addMirath(1, Mirath(Warith.ALJAD, sharh + "ثلث 1\\3 الباقي", 1, 3, true, 3))
            mirathAlashikaWaAshakikatBita3seeb(1, false, true)
            mirathAlikhwaWaAlakhawatLiAbBita3seeb(1, false, true)

            // 3
            mHalList[2].mShirkaTa3seeb = true
            sharh += "المقاسمة"
            addMirath(2, Mirath(Warith.ALJAD, 1, sharh, ro2os)) // يُحسب عليه جميع الإخوة
            mirathAlashikaWaAshakikatBita3seeb(2, true, true)
            mirathAlikhwaWaAlakhawatLiAbBita3seeb(2, true, true)
        }
        if ((ro2osAshika > 0) && (ro2osLiAb > 0)) {
            for (hal in mHalList) { hal.mMu3addah = true }
        }
    }

    private fun mirathAbnaAlikhwaAlashika() {
        val nbr = mInput.abnaAlikhwaAlashika
        if ((nbr == 0) || mFar3WaAslWarithDhaker || mAlikhwaAlashikaWaLiAb || mAlakhawat3assabatMa3aLghayr) return

        var sharh = Warith.ABNA_ALIKHWA_ALASHIKA.getSharhPrefix(nbr)
        sharh += "الباقي تعصيبا بالنفس"
        addMirath(Mirath(Warith.ABNA_ALIKHWA_ALASHIKA, nbr, sharh))

        // alhajb by abna alikhwa alashika
        if (mInput.abnaAlikhwaLiAb > 0) {
            addHajb(Warith.ABNA_ALIKHWA_LI_AB, mInput.abnaAlikhwaLiAb, Warith.ABNA_ALIKHWA_ALASHIKA, nbr)
        }
        if (mInput.ala3mamAlashika > 0) {
            addHajb(Warith.ALA3MAM_ALASHIKA, mInput.ala3mamAlashika, Warith.ABNA_ALIKHWA_ALASHIKA, nbr)
        }
        if (mInput.ala3mamLiAb > 0) {
            addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ABNA_ALIKHWA_ALASHIKA, nbr)
        }
        if (mInput.abnaAla3mamAlashika > 0) {
            addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ABNA_ALIKHWA_ALASHIKA, nbr)
        }
        if (mInput.abnaAla3mamLiAb > 0) {
            addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ABNA_ALIKHWA_ALASHIKA, nbr)
        }
    }

    private fun mirathAbnaAlikhwaLiAb() {
        val nbr = mInput.abnaAlikhwaLiAb
        if ((nbr == 0) || mFar3WaAslWarithDhaker || mAlikhwaAlashikaWaLiAb ||
            mAlakhawat3assabatMa3aLghayr || (mInput.abnaAlikhwaAlashika > 0)
        ) return

        var sharh = Warith.ABNA_ALIKHWA_LI_AB.getSharhPrefix(nbr)
        sharh += "الباقي تعصيبا بالنفس"
        addMirath(Mirath(Warith.ABNA_ALIKHWA_LI_AB, nbr, sharh))

        // alhajb by abna alikhwa li_ab
        if (mInput.ala3mamAlashika > 0) {
            addHajb(Warith.ALA3MAM_ALASHIKA, mInput.ala3mamAlashika, Warith.ABNA_ALIKHWA_LI_AB, nbr)
        }
        if (mInput.ala3mamLiAb > 0) {
            addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ABNA_ALIKHWA_LI_AB, nbr)
        }
        if (mInput.abnaAla3mamAlashika > 0) {
            addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ABNA_ALIKHWA_LI_AB, nbr)
        }
        if (mInput.abnaAla3mamLiAb > 0) {
            addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ABNA_ALIKHWA_LI_AB, nbr)
        }
    }

    private fun mirathAla3mamAlashika() {
        val nbr = mInput.ala3mamAlashika
        if ((nbr == 0) || mFar3WaAslWarithDhaker || mAlikhwaWaAbnaAlikhwa || mAlakhawat3assabatMa3aLghayr) return

        var sharh = Warith.ALA3MAM_ALASHIKA.getSharhPrefix(nbr)
        sharh += "الباقي تعصيبا بالنفس"
        addMirath(Mirath(Warith.ALA3MAM_ALASHIKA, nbr, sharh))

        // alhajb by ala3mam alashika
        if (mInput.ala3mamLiAb > 0) {
            addHajb(Warith.ALA3MAM_LI_AB, mInput.ala3mamLiAb, Warith.ALA3MAM_ALASHIKA, nbr)
        }
        if (mInput.abnaAla3mamAlashika > 0) {
            addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ALA3MAM_ALASHIKA, nbr)
        }
        if (mInput.abnaAla3mamLiAb > 0) {
            addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ALA3MAM_ALASHIKA, nbr)
        }
    }

    private fun mirathAla3mamLiAb() {
        val nbr = mInput.ala3mamLiAb
        if ((nbr == 0) || mFar3WaAslWarithDhaker || mAlikhwaWaAbnaAlikhwa ||
            mAlakhawat3assabatMa3aLghayr || (mInput.ala3mamAlashika > 0)
        ) return

        var sharh = Warith.ALA3MAM_LI_AB.getSharhPrefix(nbr)
        sharh += "الباقي تعصيبا بالنفس"
        addMirath(Mirath(Warith.ALA3MAM_LI_AB, nbr, sharh))

        // alhajb by ala3mam li ab
        if (mInput.abnaAla3mamAlashika > 0) {
            addHajb(Warith.ABNA_ALA3MAM_ALASHIKA, mInput.abnaAla3mamAlashika, Warith.ALA3MAM_LI_AB, nbr)
        }
        if (mInput.abnaAla3mamLiAb > 0) {
            addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ALA3MAM_LI_AB, nbr)
        }
    }

    private fun mirathAbnaAla3mamAlashika() {
        val nbr = mInput.abnaAla3mamAlashika
        if ((nbr == 0) || mFar3WaAslWarithDhaker || mAlikhwaWaAbnaAlikhwa ||
            mAlakhawat3assabatMa3aLghayr || mAla3mam
        ) return

        var sharh = Warith.ABNA_ALA3MAM_ALASHIKA.getSharhPrefix(nbr)
        sharh += "الباقي تعصيبا بالنفس"
        addMirath(Mirath(Warith.ABNA_ALA3MAM_ALASHIKA, nbr, sharh))

        // alhajb by abna ala3mam alashika
        if (mInput.abnaAla3mamLiAb > 0) {
            addHajb(Warith.ABNA_ALA3MAM_LI_AB, mInput.abnaAla3mamLiAb, Warith.ABNA_ALA3MAM_ALASHIKA, nbr)
        }
    }

    private fun mirathAbnaAla3mamLiAb() {
        val nbr = mInput.abnaAla3mamLiAb
        if ((nbr == 0) || mFar3WaAslWarithDhaker || mAlikhwaWaAbnaAlikhwa ||
            mAlakhawat3assabatMa3aLghayr || mAla3mam || (mInput.abnaAla3mamAlashika > 0)
        ) return

        var sharh = Warith.ABNA_ALA3MAM_LI_AB.getSharhPrefix(nbr)
        sharh += "الباقي تعصيبا بالنفس"
        addMirath(Mirath(Warith.ABNA_ALA3MAM_LI_AB, nbr, sharh))
    }

    private fun hissabAlaslWaRo2os(hal: WarathahOutput) {
        // استخراج أصل المسألة (ص 40 من كتاب "الفرائض المُيسر") وعدد رؤوس ورثة الباقي
        hal.mAsl = 1
        for (m in hal.mWarathah) {
            if (m.isFardh()) {
                hal.mAsl = lcm(hal.mAsl, m.maqam)
            }

            if (m.isTa3seeb() && (m.ro2os != 1)) {
                if (hal.mRo2osAlbaqi == 1) {
                    hal.mRo2osAlbaqi = m.ro2os            // بالأخص من يأخذ ثلث الباقي أو الجد مقاسمة مع الإخوة بصنفيهم (المعادة)
                } else if (hal.mRo2osBaqiAlbaqi == 1) {
                    hal.mRo2osBaqiAlbaqi = m.ro2os        // من يأخذ ثلثي الباقي بعد إعطاء ثلثه أو الإخوة بصنفيهم بعد الجد
                }
            }
        }
        if ((hal.mNbrFurudh == 0) && (hal.mNbr3assabat > 0)) {
            hal.mAsl = hal.mRo2osAlbaqi
        }
    }

    private fun hissabAlashom(hal: WarathahOutput) {
        // حساب مجموع أسهم أصحاب الفروض
        hal.mAshom = 0
        var jadahCounted = false
        var waladAlomCounted = false
        for (m in hal.mWarathah) {
            if (m.isFardh()) {
                val fardh = m.bast * hal.mAsl / m.maqam
                m.fardh = fardh
                if (m.isJadah()) {
                    if (jadahCounted) { continue }
                    jadahCounted = true
                } else if (m.isWaladAlom()) {
                    if (waladAlomCounted) { continue }
                    waladAlomCounted = true
                } else if (hal.mNaw3 == Naw3.NAW3_MUSHTARIKA && m.isShakik()) {
                    continue
                }
                hal.mAshom += fardh
            }
        }
    }

    private fun hissabAlbaqiWaRad(hal: WarathahOutput) {
        // حساب باقي المسألة
        hal.mBaqi = hal.mAsl - hal.mAshom
        if (hal.mBaqi == 0) {
            if (hal.mNbrFurudh > 0 && hal.mNaw3 != Naw3.NAW3_MUSHTARIKA) {
                hal.mNaw3 = Naw3.NAW3_3ADILA
            }
            if (hal.mNbr3assabat > 0) {
                hal.mIstighraq = true
            }
        } else if (hal.mBaqi > 0) { // مسألة فيها باقي
            if ((hal.mNbr3assabat == 0) && (hal.mAshom != 0)) {
                // مسألة ناقصة فيها رد
                // من صفحة 69 في كتاب الفرائض المُيسر
                if (hal.isZawjia()) {
                    if (hal.mNbrFurudh == 1) {
                        // TODO إضافة ميراث ذوي الأرحام حسب المذاهب
                        hal.mNaw3 = if (hal.mWarathah[0].nbr > 1) {     // عدة زوجات
                            Naw3.NAW3_RAD_3ALA_MUTAJANISEEN
                        } else {
                            Naw3.NAW3_RAD_3ALA_WAHED
                        }
                        hal.mAslRad = hal.mAsl
                        hal.mAslJami3a = 1
                        hal.mWarathah[0].rad = mHal.mBaqi
                        hal.mWarathah[0].setJami3AlfardhWaRad(1)
                        hal.mWarathah[0].addSharh("والباقي ردًا")
                    } else if (hal.mNbrFurudh == 2 ||
                        (hal.mNbrFurudh == 3 && (isJinsayAwladAlom() || isAljadatayn()))
                    ) {
                        hal.mNaw3 = if (hal.mNbrFurudh == 2 &&
                            hal.mWarathah[(hal.mIndexZawjia + 1) % 2].nbr == 1
                        ) {
                            Naw3.NAW3_RAD_3ALA_WAHED_ZAWJIA
                        } else {
                            Naw3.NAW3_RAD_3ALA_MUTAJANISEEN_ZAWJIA
                        }
                        hal.mAslRad = hal.mWarathah[hal.mIndexZawjia].maqam
                        hal.mAslJami3a = hal.mAslRad

                        var i = 0
                        for (m in hal.mWarathah) {
                            if (i == hal.mIndexZawjia) {
                                m.rad = 0
                                m.setJami3AlfardhWaRad(1)
                                m.addSharh("ولا يُرد علي" + m.getDhamir())
                            } else {
                                m.rad = mHal.mBaqi
                                m.setJami3AlfardhWaRad(hal.mAslRad - 1)
                                m.addSharh(
                                    if (hal.mNbrFurudh == 2) "والباقي ردًا"
                                    else "ويُرد علي${m.getDhamir()} من الباقي"
                                )
                            }
                            i++
                        }
                    } else {
                        hal.mNaw3 = Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN_ZAWJIA
                        hal.mAslZawjia = hal.mWarathah[hal.mIndexZawjia].maqam
                        hal.mBaqiZawjia = hal.mAslZawjia - 1

                        // Here be dragons
                        // Use one recursive call to recalculate ashom without Zawjayn
                        val halRad = hal.copyWarathahExceptAhadZawjayn()
                        hissabAlaslWaRo2os(halRad)
                        hissabAlashom(halRad)
                        hissabAlbaqiWaRad(halRad)

                        hal.mAslRad = halRad.mAshom
                        val gcd = gcd(hal.mAslRad, hal.mBaqiZawjia)
                        hal.mAslJami3a = hal.mAslRad / gcd * hal.mAslZawjia
                        var i = 0
                        for (m in hal.mWarathah) {
                            if (i == hal.mIndexZawjia) {
                                m.rad = 0
                                m.setJami3AlfardhWaRad(hal.mAslRad / gcd)
                                m.addSharh("ولا يُرد علي" + m.getDhamir())
                            } else {
                                m.rad = halRad.getFardh(m.warith)
                                m.setJami3AlfardhWaRad(m.rad * hal.mBaqiZawjia / gcd)
                                m.addSharh("ويُرد علي${m.getDhamir()} من الباقي")
                            }
                            i++
                        }
                    }
                } else if ((hal.mNbrFurudh == 1 ||
                        (hal.mNbrFurudh == 2 && (isJinsayAwladAlom() || isAljadatayn())))
                ) {
                    hal.mNaw3 = if (hal.mNbrFurudh == 1 && hal.mWarathah[0].nbr == 1) {
                        Naw3.NAW3_RAD_3ALA_WAHED
                    } else {
                        Naw3.NAW3_RAD_3ALA_MUTAJANISEEN
                    }
                    hal.mAslRad = hal.mAsl
                    hal.mAslJami3a = 1
                    for (m in hal.mWarathah) {
                        m.rad = hal.mBaqi
                        m.setJami3AlfardhWaRad(1)
                        m.addSharh(
                            if (hal.mNbrFurudh == 1) "والباقي ردًا"
                            else "ويُرد علي${m.getDhamir()} من الباقي"
                        )
                    }
                } else {
                    // assert hal.mNbrFurudh > 1
                    hal.mNaw3 = Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN
                    hal.mAslRad = hal.mAshom
                    hal.mAslJami3a = hal.mAshom
                    for (m in hal.mWarathah) {
                        m.setJami3AlfardhWaRad(m.fardh)
                        m.addSharh("ويُرد علي${m.getDhamir()} من الباقي")
                    }
                    // the 1 level deep recursive call ends here
                }
            }
        } else {   // mBaqi < 0 مسألة عائلة
            hal.mNaw3 = Naw3.NAW3_AWL
            hal.mAwl = hal.mAshom
            if (hal.mNbr3assabat > 0) {
                hal.mIstighraq = true
            }
            hal.mBaqi = 0
        }
    }

    private fun hissabAlahadhLiljad() {
        // اختيار الأحظ للجد في وجود صاحب فرض آخر غيره
        if (mHal.mBaqi == 0) {
            mAljadMa3aAlikhwa = AljadMa3aAlikhwa.SUDUSS
            mHalList.removeAt(2)
            mHalList.removeAt(1)
        } else { // if (mHal.get(0).mBaqi > 0) {
            // compare Jad parts (nassib = fraction of the total) in the three cases with Ikhwa
            val asl0 = mHal.mAsl.toDouble()
            val baqi0 = mHal.mBaqi.toDouble()
            val nassib0 = 1.0 / 6

            if (nassib0 >= (baqi0 / asl0)) {
                mAljadMa3aAlikhwa = AljadMa3aAlikhwa.SUDUSS
                mHalList.removeAt(2)
                mHalList.removeAt(1)
            } else {
                val asl1 = mHalList[1].mAsl.toDouble()
                val baqi1 = mHalList[1].mBaqi.toDouble()
                val nassib1 = (baqi1 / asl1) / 3

                var ro2os = 1
                for (mirath in mHalList[2].mWarathah) {
                    if (mirath.warith == Warith.ALJAD) {
                        ro2os = mirath.ro2os
                        break
                    }
                }
                val asl2 = mHalList[2].mAsl.toDouble()
                val baqi2 = mHalList[2].mBaqi.toDouble()
                var nassib2 = (baqi2 / asl2) / ro2os
                if (!mHalList[2].mTassawi) {
                    nassib2 *= 2.0
                }

                if ((nassib0 >= nassib1) && (nassib0 >= nassib2)) {
                    mAljadMa3aAlikhwa = AljadMa3aAlikhwa.SUDUSS
                    mHalList.removeAt(2)
                    mHalList.removeAt(1)
                } else if ((nassib1 >= nassib0) && (nassib1 >= nassib2)) {
                    mAljadMa3aAlikhwa = AljadMa3aAlikhwa.THULUTH_ALBAQI
                    mHalList.removeAt(2)
                    mHalList.removeAt(0)
                } else {
                    mAljadMa3aAlikhwa = AljadMa3aAlikhwa.MUQASSAMA
                    mHalList.removeAt(1)
                    mHalList.removeAt(0)
                }
                mHal = mHalList[0]
            }
        }
    }

    private fun hissabAnsiba() {
        // قسمة الأسهم في الجدول
        var nassib: Double
        var missahFactor = 1
        val all = getMawarith()

        for (m in all) {          // Here be dragons
            val nassibMojmal = StringBuilder()
            val nassibFardi = StringBuilder()

            if (m.isFardh()) {
                val fardh = m.getJami3Alfardh()
                nassib = fardh.toDouble()
                nassibMojmal.append(Mirath.nassibToString(nassib))
                nassibFardi.append(Mirath.nassibToString(nassib))

                if (m.isTa3seeb()) {
                    // حالات الأب والجد يرثان 1\6 + الباقي
                    // assert m.bast == 1 && m.maqam == 6
                    nassibMojmal.append(" + ").append(mHal.mBaqi)
                    nassibFardi.append(" + ").append(mHal.mBaqi)

                    if (m.isShirka()) {
                        // assert Aljada
                        val factor = if (mHal.mTassawi || m.warith.isOntha()) 1 else 2
                        nassibFardi.append(" * ")
                        nassibFardi.append(factor)
                        nassibFardi.append("\\").append(m.ro2os)

                        val bast = mHal.mBaqi * factor
                        if (bast % m.ro2os == 0) {
                            nassib += bast * 1.0 / m.ro2os
                            nassibFardi.append(" = ").append(Mirath.nassibToString(nassib))
                        } else { // إنكسار
                            missahFactor = lcm(missahFactor, m.ro2os / gcd(bast, m.ro2os))
                            nassib = bast * 1.0 / m.ro2os
                        }
                    } else {
                        nassib += mHal.mBaqi
                    }
                } else {              // وارث بالفرض فقط
                    if (m.isShirka()) {
                        nassibFardi.append(" * 1\\")
                        nassibFardi.append(m.ro2os)
                        if (fardh % m.ro2os == 0) {
                            nassib = fardh * 1.0 / m.ro2os
                            nassibFardi.append(" = ").append(Mirath.nassibToString(nassib))
                        } else {  // إنكسار
                            missahFactor = lcm(missahFactor, m.ro2os / gcd(fardh, m.ro2os))
                            nassib = fardh * 1.0 / m.ro2os
                        }
                    }
                }
            } else if (m.isTa3seeb()) {       // وارث بالتعصيب فقط
                // nasibFardi = (factor/ro2os) [ * (factor1/ro2os1) [ * (factor2/ro2os2)]]
                var factor: Double = mHal.mBaqi.toDouble()
                var ro2os = 1
                var factor1: Int
                var ro2os1: Int
                var ro2osAljad: Int
                var qissmatAlikhwa: Boolean
                var isDecimal = false        // النصيب دوما عدد صحيح ما عدا ربما حالة الشقيقات دون عصبة مع الجد

                when (mAljadMa3aAlikhwa) {
                    AljadMa3aAlikhwa.THULUTH_ALBAQI -> {
                        ro2osAljad = 1
                        if (m.warith == Warith.ALJAD) {
                            factor1 = ro2osAljad
                            ro2os1 = 3  // assert m.ro2os == 3
                            qissmatAlikhwa = false
                        } else {  // ikhwa
                            factor1 = 2
                            ro2os1 = 3
                            qissmatAlikhwa = true
                        }
                    }
                    AljadMa3aAlikhwa.MUQASSAMA -> {
                        ro2osAljad = if (mHal.mTassawi) 1 else 2
                        if (m.warith == Warith.ALJAD) {
                            factor1 = ro2osAljad
                            ro2os1 = m.ro2os
                            qissmatAlikhwa = false
                        } else {  // ikhwa
                            ro2os1 = mHal.mRo2osAlbaqi
                            factor1 = ro2os1 - ro2osAljad
                            qissmatAlikhwa = true
                        }
                    }
                    else -> {
                        factor1 = 0
                        ro2os1 = 0
                        ro2osAljad = 0
                        qissmatAlikhwa = true
                    }
                }

                if (mAlakhawatTarithnaAlbakiIlaAlfardh) {
                    if (m.isShakikatTarithnaAlbaqiIlaFardh()) {
                        var baqi = mHal.mBaqi.toDouble()
                        val limit = mHal.mAsl.toDouble() * m.bast / m.maqam
                        var nassibAljad = 0.0
                        if (mAljadMa3aAlikhwa == AljadMa3aAlikhwa.THULUTH_ALBAQI) {
                            nassibAljad = ro2osAljad.toDouble()
                        } else if (mAljadMa3aAlikhwa == AljadMa3aAlikhwa.MUQASSAMA) {
                            nassibAljad = all[mHal.mNbrFurudh].getNassibFardi()  // nassib aljad
                        }
                        baqi -= nassibAljad
                        if (baqi > limit) {
                            factor = limit
                            isDecimal = (factor - factor.toInt()) != 0.0
                            mHal.mBaqiAlbaqi = baqi - limit
                        } else {
                            factor = baqi
                            mHal.mBaqiAlbaqi = 0.0
                        }
                        factor1 = 1
                        ro2os1 = m.ro2os
                    } else if (m.warith != Warith.ALJAD) {
                        factor = mHal.mBaqiAlbaqi
                        isDecimal = (factor - factor.toInt()) != 0.0
                        if (m.ro2os > 1) {
                            factor1 = if (mHal.mTassawi) 1 else 2
                            ro2os1 = m.ro2os
                        } else {
                            factor1 = 0
                            ro2os1 = 0
                        }
                    }
                    qissmatAlikhwa = false
                }

                nassibMojmal.append(Mirath.nassibToString(factor))
                nassibFardi.append(Mirath.nassibToString(factor))

                if (ro2os1 != 0) {
                    nassibFardi.append(" * ")
                    nassibFardi.append(factor1).append("\\").append(ro2os1)
                    factor *= factor1
                    ro2os *= ro2os1
                }

                if (qissmatAlikhwa && m.isShirka()) {
                    val factor2 = if (mHal.mTassawi || m.warith.isOntha()) 1 else 2
                    factor *= factor2

                    val ro2os2 = m.ro2os
                    nassibFardi.append(" * ").append(factor2).append("\\").append(ro2os2)
                    ro2os *= ro2os2
                }

                if ((factor % ro2os) == 0.0) {
                    nassib = factor / ro2os
                } else { // إنكسار
                    if (mAlakhawatTarithnaAlbakiIlaAlfardh && isDecimal) {
                        if ((factor - factor.toInt()) == 0.5) {
                            missahFactor = lcm(missahFactor, 2 * ro2os / gcd((2 * factor).toInt(), 2 * ro2os))
                        } else {
                            missahFactor = lcm(missahFactor, 3 * ro2os / gcd((3 * factor).toInt(), 3 * ro2os))
                        }
                    } else {
                        missahFactor = lcm(missahFactor, ro2os / gcd(factor.toInt(), ro2os))
                    }
                    nassib = factor / ro2os
                }
            } else if (m.isMahjoob()) {
                nassibMojmal.append("--")
                nassibFardi.append("--")
                nassib = 0.0
            } else {
                println("BUG! ${m.warith.getName()} خطأ وارث ليس صاحب فرض أو تعصيب أو حجب")
                continue
            }

            if (mAlakhawatTarithnaAlbakiIlaAlfardh && m.warith == Warith.ALJAD) {
                m.setNassibMojmal(Mirath.nassibToString(nassib))
            } else {
                m.setNassibMojmal(nassibMojmal.toString())
            }
            m.setNassibFardiText(nassibFardi.toString())
            m.setNassibFardi(nassib)
        }

        if (mHal.mAwl != 0) {
            mHal.mMissah = mHal.mAwl
        } else if (mHal.mAslJami3a != 0) {
            mHal.mMissah = mHal.mAslJami3a
        } else if (mHal.mAslRad != 0) {
            mHal.mMissah = mHal.mAslRad
        } else if (mInput.madhab != Madhab.HANAFI && mInput.zawj && mInput.alom && mInput.aljad &&
            (mInput.alakhawatAshakikat == 1 || mInput.alakhawatLiAb == 1) &&
            mHal.mWarathah.size == 4 && mHal.mMahjoobin.size == 0
        ) {
            mHal.mAkdaria = true
            mHal.mNaw3 = Naw3.NAW3_AWL
            mHal.mAwl = 9
            mHal.mMissah = 9
            missahFactor = 3

            val aljad = mHal.mWarathah[mHal.mWarathah.size - 2]
            aljad.setNassibFardi(4.0 * 2 / 3)

            val alukht = mHal.mWarathah[mHal.mWarathah.size - 1]
            alukht.setNassibMojmal("3")
            alukht.setNassibFardi(4.0 / 3)
        } else {
            mHal.mMissah = mHal.mAsl
        }
        mHal.mMissah *= missahFactor            // assert !=0

        if (missahFactor != 1) {
            // Tashih, go again :-)
            for (m in all) {
                if (m.isMahjoob()) continue
                val oldNassib = m.getNassibFardi()
                nassib = if (m.isFardh() && m.isTa3seeb()) {
                    (m.fardh + oldNassib) * missahFactor
                } else {
                    oldNassib * missahFactor
                }
                m.setNassibFardiSahih(nassib)
                m.setNassibFardiSahihText(
                    m.getNassibFardiText() + " * " + missahFactor + " = " + Mirath.nassibToString(nassib)
                )
            }
        }
    }

    fun getSharh(): String = mSharh

    private fun hissabAsharh() {
        val sharh = StringBuilder("\n")

        for (m in mHal.mWarathah) {
            sharh.append("- ").append(m.getSharh()).append(".\n")
        }

        for (m in mHal.mMahjoobin) {
            sharh.append("- ").append(m.getSharh()).append(".\n")
        }

        sharh.append("\n- أصل المسألة ").append(mHal.mAsl)
        when (mHal.mNaw3) {
            Naw3.NAW3_3ADILA ->
                sharh.append("، وهي عادلة (تساوى أصلها مع أسهمها).\n")
            Naw3.NAW3_RAD_3ALA_WAHED,
            Naw3.NAW3_RAD_3ALA_WAHED_ZAWJIA,
            Naw3.NAW3_RAD_3ALA_MUTAJANISEEN_ZAWJIA,
            Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN_ZAWJIA,
            Naw3.NAW3_RAD_3ALA_MUTAJANISEEN,
            Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN -> {
                sharh.append(" وهي ناقصة (أسهمها ").append(mHal.mAshom).append(" أقل من أصلها).\n")
                sharh.append("- الباقي ").append(mHal.mBaqi).append(" يُرد على أصحاب الفروض عدا من وُجد من الزوجين.\n")
                if (mHal.mNaw3 != Naw3.NAW3_RAD_3ALA_MUKHTALIFEEN_ZAWJIA) {
                    sharh.append("- بعد الرد يُصبح أصل المسألة ").append(mHal.mAslJami3a).append(".\n")
                } else {
                    sharh.append("- مخرج مسألة الزوجية ").append(mHal.mAslZawjia)
                    sharh.append("، وأصل مسألة الرد (دون أحد الزوجين) ").append(mHal.mAslRad)
                    sharh.append("، وأصل مسألة الرد الجامعة ").append(mHal.mAslJami3a).append(".\n")
                }
            }
            Naw3.NAW3_AWL ->
                sharh.append(" وهي عائلة (أسهمها أكثر من أصلها)، تعول إلى ").append(mHal.mAwl).append(".\n")
            Naw3.NAW3_ALGHARRAWAYN ->
                sharh.append(" وتسمى الغرّاوين.\n")
            Naw3.NAW3_MUSHTARIKA -> {
                sharh.append(" وتسمى المشتركة (والمشرّكة واليمّية والحجرية والمنبرية والحمارية).\n")
                if (mInput.madhab == Madhab.HAMBALI || mInput.madhab == Madhab.HANAFI) {
                    sharh.append("- استغرق أصحاب الفروض الأسهم، ولم يبق للورثة بالتعصيب شيء فسقطوا، وهذا على مذهب الإمامين أبي حنيفة وابن حنبل رحمهما الله.\n")
                } else {
                    sharh.append("- استغرق أصحاب الفروض الأسهم، فاشترك الورثة بالتعصيب مع الإخوة لأم في الثلث، وهذا على مذهب الإمامين مالك والشافعي رحمهما الله.\n")
                }
            }
            else -> sharh.append(".\n")
        }

        if (mHal.mNbr3assabat > 0) {
            if (mHal.mIstighraq && !mHal.mAkdaria && mHal.mNaw3 != Naw3.NAW3_MUSHTARIKA) {
                sharh.append("- استغرق أصحاب الفروض الأسهم ولم يبق للورثة بالتعصيب شيء.\n")
            } else {
                sharh.append("- الباقي من أصل المسألة ").append(mHal.mBaqi)
                when (mAljadMa3aAlikhwa) {
                    AljadMa3aAlikhwa.MUQASSAMA ->
                        sharh.append("، يتقاسمه الجد و ").append(Warith.ALJAD.getAlikhwa(mInput))
                    AljadMa3aAlikhwa.THULUTH_ALBAQI ->
                        sharh.append("، يأخذ منه الجد الثلث، ويتقاسم ما بقي ").append(Warith.ALJAD.getAlikhwa(mInput))
                    else -> {}
                }
                sharh.append("، وعدد رؤوسه ").append(mHal.mRo2osAlbaqi).append(".\n")
                // Note: can be more verbose by showing BaqiAlbaqi and its Ro2osBaqiAlbaqi

                if (mHal.mMu3addah) {
                    sharh.append("- هذه المسألة من مسائل المُعادّة، أي يُعدُّ (بمعنى يُحسب) على الجد جميع الإخوة الأشقاء ولأب عند تقدير النصيب الأفضل له، ")
                    sharh.append(" ثم يشترك الأشقاء و\\أو الشقيقات في ما بقي، فإن كانوا عصبة حجبوا الإخوة و\\أو الأخوات لأب، ")
                    sharh.append("وإلا تأخذ الشقيقات في غياب العاصب (الأخ أو الفرع الوارث الأنثى) الباقي إلى فرضهن (وهو النصف للواحدة أو الثلثين للإثنتين فأكثر)، ")
                    sharh.append("فإن بقي شيء بعد ذلك فللإخوة و\\أو الأخوات لأب، وإلا سقطوا.\n")
                } else if (mHal.mAkdaria) {
                    sharh.append("- هذه المسألة تُسمى الأكدرية لأنها كدّرت قواعد الجد والإخوة، حيث بقي بعد فرض الزوج والأم سدس المال، ")
                    sharh.append("وكان المفروض أن يُعطى للجد وتسقط الأخت، لكنهم فرضوا لها الباقي إلى النصف (أي 3 أسهم)، فعالت المسألة من 6 إلى 9، ")
                    sharh.append("ثم يعود الجد والأخت إلى المقاسمة حيث يُجمع سدسه إلى نصفها ويُقسم عليهما للذكر مثل حظ الأنثيين، ")
                    sharh.append("فيُؤخذ عدد رؤوسهما 3 ويُضرب في 9 فتصح المسألة من 27.\n")
                }
            }
        }
        if (mHal.isInkissar() && !mHal.mAkdaria) {
            sharh.append("- المسألة فيها انكسار وتصح من ").append(mHal.mMissah).append(".\n")
        }
        mSharh = sharh.toString()
    }

    fun isMushtarika(): Boolean =
        mHal.mNaw3 == Naw3.NAW3_MUSHTARIKA &&
            (mInput.madhab == Madhab.MALIKI || mInput.madhab == Madhab.CHAFI3I)

    fun isShirkaTa3seeb(): Boolean = mHal.mShirkaTa3seeb

    fun isInkissar(): Boolean = mHal.isInkissar()

    fun isJinsayAwladAlom(): Boolean = (mInput.alikhwaLiOm > 0) && (mInput.alakhawatLiOm > 0)

    fun isAljadatayn(): Boolean = mInput.aljadahLiOm && mInput.aljadahLiAb

    fun isHissabFardi(): Boolean =
        isInkissar() || isShirkaTa3seeb() || isJinsayAwladAlom() || isAljadatayn() ||
            mInput.azawjat > 1 ||
            mInput.alabna > 1 ||
            mInput.albanat > 1 ||
            mInput.abnaAlabna > 1 ||
            mInput.banatAlabna > 1 ||
            mInput.alikhwaLiOm > 1 ||
            mInput.alakhawatLiOm > 1 ||
            mInput.alikhwaAlashika > 1 ||
            mInput.alakhawatAshakikat > 1 ||
            mInput.alikhwaLiAb > 1 ||
            mInput.alakhawatLiAb > 1 ||
            mInput.abnaAlikhwaAlashika > 1 ||
            mInput.abnaAlikhwaLiAb > 1 ||
            mInput.ala3mamAlashika > 1 ||
            mInput.ala3mamLiAb > 1 ||
            mInput.abnaAla3mamAlashika > 1 ||
            mInput.abnaAla3mamLiAb > 1

    fun getNaw3(): Naw3 = mHal.mNaw3

    fun getAsl(): Int = mHal.mAsl

    fun getAslRad(): Int = mHal.mAslRad

    fun getAslJami3a(): Int = mHal.mAslJami3a

    fun getAslZawjia(): Int = mHal.mAslZawjia

    fun getBaqiZawjia(): Int = mHal.mBaqiZawjia

    fun getAwl(): Int = mHal.mAwl

    fun getMissah(): Int = mHal.mMissah

    fun getMawarith(): ArrayList<Mirath> {
        val all = ArrayList<Mirath>()
        all.addAll(mHal.mWarathah)
        all.addAll(mHal.mMahjoobin)
        return all
    }

    private fun lcm(a: Int, b: Int): Int {
        if (a == 0 || b == 0) { return 0 }
        val aa = kotlin.math.abs(a)
        val ab = kotlin.math.abs(b)
        val h = maxOf(aa, ab)
        val l = minOf(aa, ab)
        var lcm = h
        while (lcm % l != 0) {
            lcm += h
        }
        return lcm
    }

    private fun gcd(a: Int, b: Int): Int {  // Euclid's Algorithm
        if (b == 0) { return a }
        return gcd(b, a % b)
    }
}
