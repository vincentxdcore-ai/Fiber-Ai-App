package com.example.core

import android.util.Log
import java.util.Calendar

object GreetingHelper {
    fun currentPeriod(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    fun greetingForTime(name: String): String {
        val period = currentPeriod()
        val cleanName = name.trim()
        return if (cleanName.isNotEmpty()) "$period, $cleanName" else period
    }

    fun printGreeting(name: String): String {
        val greeting = greetingForTime(name)
        println(greeting)
        Log.i("FiberGreeting", greeting)
        return greeting
    }

    fun relativeTimeLabel(timestampMs: Long): String {
        val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
        val minutes = diff / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days == 1L -> "Yesterday"
            days < 7 -> "${days}d ago"
            else -> "${days / 7}w ago"
        }
    }
}
