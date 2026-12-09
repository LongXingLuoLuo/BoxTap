package com.boxtap.app.domain.model

data class LockerLink(
    val id: Long = 0L,
    val keyword: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis(),
)
