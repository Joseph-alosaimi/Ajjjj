/*
 * Copyright © 2019-2020 Djalel Chefrour and the Zaid project contributors.
 * Kotlin/Jetpack Compose conversion of the original project.
 * Licensed under the GNU General Public License v3.0.
 */

package com.josephlawyer.app.tools.inheritance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josephlawyer.app.tools.inheritance.data.Madhab
import com.josephlawyer.app.tools.inheritance.data.Masala
import com.josephlawyer.app.tools.inheritance.data.WarathahInput

/** حالة نموذج إدخال المسألة */
data class FaraidForm(
    val madhab: Madhab = Madhab.CHAFI3I,
    val male: Boolean = true,
    val tarikaText: String = "",
    val alab: Boolean = false,
    val alom: Boolean = false,
    val aljad: Boolean = false,
    val aljadahLiAb: Boolean = false,
    val aljadahLiOm: Boolean = false,
    val zawj: Boolean = false,
    val azawjat: Int = 0,
    val alabna: Int = 0,
    val albanat: Int = 0,
    val abnaAlabna: Int = 0,
    val banatAlabna: Int = 0,
    val alikhwaLiOm: Int = 0,
    val alakhawatLiOm: Int = 0,
    val alikhwaAlashika: Int = 0,
    val alakhawatAshakikat: Int = 0,
    val alikhwaLiAb: Int = 0,
    val alakhawatLiAb: Int = 0,
    val abnaAlikhwaAlashika: Int = 0,
    val abnaAlikhwaLiAb: Int = 0,
    val ala3mamAlashika: Int = 0,
    val ala3mamLiAb: Int = 0,
    val abnaAla3mamAlashika: Int = 0,
    val abnaAla3mamLiAb: Int = 0,
) {
    /** عدد الورثة المدخلين */
    fun heirsCount(): Int {
        var n = 0
        if (alab) n++
        if (alom) n++
        if (aljad) n++
        if (aljadahLiAb) n++
        if (aljadahLiOm) n++
        if (zawj) n++
        n += azawjat + alabna + albanat + abnaAlabna + banatAlabna +
            alikhwaLiOm + alakhawatLiOm + alikhwaAlashika + alakhawatAshakikat +
            alikhwaLiAb + alakhawatLiAb + abnaAlikhwaAlashika + abnaAlikhwaLiAb +
            ala3mamAlashika + ala3mamLiAb + abnaAla3mamAlashika + abnaAla3mamLiAb
        return n
    }

    fun toInput(): WarathahInput {
        val i = WarathahInput()
        i.madhab = madhab
        i.male = male
        i.alab = alab
        i.alom = alom
        i.aljad = aljad
        i.aljadahLiAb = aljadahLiAb
        i.aljadahLiOm = aljadahLiOm
        i.zawj = if (male) false else zawj
        i.azawjat = if (male) azawjat else 0
        i.alabna = alabna
        i.albanat = albanat
        i.abnaAlabna = abnaAlabna
        i.banatAlabna = banatAlabna
        i.alikhwaLiOm = alikhwaLiOm
        i.alakhawatLiOm = alakhawatLiOm
        i.alikhwaAlashika = alikhwaAlashika
        i.alakhawatAshakikat = alakhawatAshakikat
        i.alikhwaLiAb = alikhwaLiAb
        i.alakhawatLiAb = alakhawatLiAb
        i.abnaAlikhwaAlashika = abnaAlikhwaAlashika
        i.abnaAlikhwaLiAb = abnaAlikhwaLiAb
        i.ala3mamAlashika = ala3mamAlashika
        i.ala3mamLiAb = ala3mamLiAb
        i.abnaAla3mamAlashika = abnaAla3mamAlashika
        i.abnaAla3mamLiAb = abnaAla3mamLiAb
        i.tarika = tarikaText.toDoubleOrNull() ?: 0.0
        return i
    }
}

/** يعوض ZaidApplication (Singleton) في النسخة الأصلية */
class FaraidViewModel : ViewModel() {

    var form by mutableStateOf(FaraidForm())
        private set

    var mas2ala by mutableStateOf<Masala?>(null)
        private set

    fun updateForm(transform: (FaraidForm) -> FaraidForm) {
        form = transform(form)
    }

    fun solve() {
        val m = Masala()
        m.hissabMawarith(form.toInput())
        mas2ala = m
    }

    /** مسألة جديدة: إعادة تهيئة النموذج والناتج */
    fun restart() {
        form = FaraidForm()
        mas2ala = null
    }
}
