package com.example.ocrchecker.model

import com.google.gson.annotations.SerializedName

data class LanguageToolResponse(
    @SerializedName("matches") val matches: List<Match> = emptyList()
)

data class Match(
    @SerializedName("message") val message: String = "",
    @SerializedName("shortMessage") val shortMessage: String = "",
    @SerializedName("offset") val offset: Int = 0,
    @SerializedName("length") val length: Int = 0,
    @SerializedName("replacements") val replacements: List<Replacement> = emptyList(),
    @SerializedName("rule") val rule: Rule? = null
)

data class Replacement(
    @SerializedName("value") val value: String = ""
)

data class Rule(
    @SerializedName("id") val id: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("issueType") val issueType: String = ""
)