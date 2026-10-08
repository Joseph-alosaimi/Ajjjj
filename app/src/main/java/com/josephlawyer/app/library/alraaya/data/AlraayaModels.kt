package com.josephlawyer.app.library.alraaya.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class AlraayaLaw(
    val lawName: String,
    val articleCount: Int,
    val articles: List<AlraayaArticle>,
    @Transient val category: String = "",
)

@Serializable
data class AlraayaArticle(
    val articleNumber: String,
    val articleText: String,
    val sections: Map<String, String> = emptyMap(),
)

/** مادة محفوظة في المحفوظات */
data class SavedAlraayaArticle(
    val key: String,
    val lawName: String,
    val article: AlraayaArticle,
    val note: String = "",
    val savedAt: Long = 0L,
)
