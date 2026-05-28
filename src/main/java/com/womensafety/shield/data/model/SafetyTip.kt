package com.womensafety.shield.data.model

data class SafetyTip(
    val id: Int,
    val title: String,
    val content: String,
    val category: String,
    val language: String = "en"
)
