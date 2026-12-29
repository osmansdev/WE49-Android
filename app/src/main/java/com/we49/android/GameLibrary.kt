package com.we49.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Game(val uri: String, val name: String, val size: Long, val serial: String, val boot: String, val video: String)

/** Imported discs (references only; the ISO is never copied or modified). */
class GameLibrary(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    fun all(): List<Game> {
        val array = JSONArray(prefs.getString("games", "[]"))
        return (0 until array.length()).map { array.getJSONObject(it) }.map {
            Game(it.getString("uri"), it.getString("name"), it.getLong("size"), it.getString("serial"), it.getString("boot"), it.getString("video"))
        }
    }

    fun selected(): Game? = all().let { games -> games.firstOrNull { it.uri == prefs.getString("selected", null) } ?: games.firstOrNull() }
    fun select(game: Game) = prefs.edit().putString("selected", game.uri).apply()

    fun add(game: Game) {
        save(all().filter { it.uri != game.uri } + game)
        select(game)
    }

    fun remove(game: Game) = save(all().filter { it.uri != game.uri })

    private fun save(games: List<Game>) {
        val array = JSONArray()
        games.forEach {
            array.put(JSONObject().put("uri", it.uri).put("name", it.name).put("size", it.size)
                .put("serial", it.serial).put("boot", it.boot).put("video", it.video))
        }
        prefs.edit().putString("games", array.toString()).apply()
    }
}
