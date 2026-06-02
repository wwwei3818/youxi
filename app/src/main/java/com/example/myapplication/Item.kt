package com.example.myapplication

enum class ItemType {
    POTION,
    CHEST
}

data class Item(val x: Int, val y: Int, val type: ItemType)
