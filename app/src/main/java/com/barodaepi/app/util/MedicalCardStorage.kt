package com.barodaepi.app.util

import android.content.Context

/**
 * 응급 의료카드 - SharedPreferences 에 저장된 개인 안전 정보.
 *
 * 응급 상황 시 본인을 못 챙길 때, 발견자나 구급대원이 빠르게 확인할 수 있도록.
 */
data class MedicalCard(
    val name: String = "",
    val bloodType: String = "",
    val allergies: String = "",
    val conditions: String = "",       // 지병/복용약
    val emergencyContact1: String = "", // 가족 이름:전화
    val emergencyContact2: String = ""
) {
    val isEmpty: Boolean
        get() = name.isBlank() && bloodType.isBlank() && allergies.isBlank() &&
                conditions.isBlank() && emergencyContact1.isBlank() && emergencyContact2.isBlank()
}

object MedicalCardStorage {

    private const val PREFS = "barodaepi_medical"

    fun save(context: Context, card: MedicalCard) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("name", card.name)
            .putString("blood", card.bloodType)
            .putString("allergies", card.allergies)
            .putString("conditions", card.conditions)
            .putString("contact1", card.emergencyContact1)
            .putString("contact2", card.emergencyContact2)
            .apply()
    }

    fun load(context: Context): MedicalCard {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return MedicalCard(
            name = p.getString("name", "") ?: "",
            bloodType = p.getString("blood", "") ?: "",
            allergies = p.getString("allergies", "") ?: "",
            conditions = p.getString("conditions", "") ?: "",
            emergencyContact1 = p.getString("contact1", "") ?: "",
            emergencyContact2 = p.getString("contact2", "") ?: ""
        )
    }
}
