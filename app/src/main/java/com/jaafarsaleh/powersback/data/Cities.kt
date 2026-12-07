package com.jaafarsaleh.powersback.data

import androidx.annotation.StringRes
import com.jaafarsaleh.powersback.R

/** City list for anonymous outage stats. The code is what gets sent; the name is localized. */
enum class City(val code: String, @param:StringRes val label: Int) {
    DAMASCUS("damascus", R.string.city_damascus),
    RIF_DIMASHQ("rif_dimashq", R.string.city_rif_dimashq),
    ALEPPO("aleppo", R.string.city_aleppo),
    HOMS("homs", R.string.city_homs),
    HAMA("hama", R.string.city_hama),
    LATAKIA("latakia", R.string.city_latakia),
    TARTUS("tartus", R.string.city_tartus),
    IDLIB("idlib", R.string.city_idlib),
    DARAA("daraa", R.string.city_daraa),
    SUWAYDA("suwayda", R.string.city_suwayda),
    QUNEITRA("quneitra", R.string.city_quneitra),
    DEIR_EZ_ZOR("deir_ez_zor", R.string.city_deir_ez_zor),
    RAQQA("raqqa", R.string.city_raqqa),
    HASAKAH("hasakah", R.string.city_hasakah),
    QAMISHLI("qamishli", R.string.city_qamishli);

    companion object {
        fun fromCode(code: String?): City? = entries.firstOrNull { it.code == code }
    }
}
