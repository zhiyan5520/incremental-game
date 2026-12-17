package com.example.incremental.data

interface SaveStore {
    fun load(): String?
    fun save(raw: String)
}
