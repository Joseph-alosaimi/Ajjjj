/*
 * Copyright © 2019-2020 Djalel Chefrour and the Zaid project contributors.
 * Kotlin conversion of the original Java libjfaraid library.
 * Licensed under the GNU General Public License v3.0.
 */

package com.josephlawyer.app.tools.inheritance.data

/** معطيات المسألة: معلومات المتوفى والورثة الأحياء ومبلغ التركة */
class WarathahInput {

    var madhab: Madhab = Madhab.CHAFI3I
    var male: Boolean = true

    var alab: Boolean = false
    var alom: Boolean = false
    var aljad: Boolean = false
    var aljadahLiAb: Boolean = false
    var aljadahLiOm: Boolean = false
    var zawj: Boolean = false

    var azawjat: Int = 0
    var alabna: Int = 0
    var albanat: Int = 0
    var abnaAlabna: Int = 0
    var banatAlabna: Int = 0
    var alikhwaLiOm: Int = 0
    var alakhawatLiOm: Int = 0
    var alikhwaAlashika: Int = 0
    var alakhawatAshakikat: Int = 0
    var alikhwaLiAb: Int = 0
    var alakhawatLiAb: Int = 0
    var abnaAlikhwaAlashika: Int = 0
    var abnaAlikhwaLiAb: Int = 0
    var ala3mamAlashika: Int = 0
    var ala3mamLiAb: Int = 0
    var abnaAla3mamAlashika: Int = 0
    var abnaAla3mamLiAb: Int = 0

    var tarika: Double = 0.0

    fun resetWarathahInput() {
        madhab = Madhab.CHAFI3I
        male = true

        alab = false
        alom = false
        aljad = false
        aljadahLiAb = false
        aljadahLiOm = false
        zawj = false

        azawjat = 0
        alabna = 0
        albanat = 0
        abnaAlabna = 0
        banatAlabna = 0
        alikhwaLiOm = 0
        alakhawatLiOm = 0
        alikhwaAlashika = 0
        alakhawatAshakikat = 0
        alikhwaLiAb = 0
        alakhawatLiAb = 0
        abnaAlikhwaAlashika = 0
        abnaAlikhwaLiAb = 0
        ala3mamAlashika = 0
        ala3mamLiAb = 0
        abnaAla3mamAlashika = 0
        abnaAla3mamLiAb = 0

        tarika = 0.0
    }
}
