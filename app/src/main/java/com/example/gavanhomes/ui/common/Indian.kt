package com.example.gavanhomes.ui.common

import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/** 1,02,416 — a number grouped the Indian way, with exactly [decimals] decimals. */
fun indian(v: Double, decimals: Int = 0): String = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
    minimumFractionDigits = decimals; maximumFractionDigits = decimals; roundingMode = RoundingMode.HALF_UP
}.format(v)
