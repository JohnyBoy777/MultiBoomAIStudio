package com.multiboom.studio.ai

import com.multiboom.studio.data.CharacterEntity
import com.multiboom.studio.data.SceneEntity
import com.multiboom.studio.data.SeriesEntity

/** An offline, deterministic draft. This is explicitly NOT a cloud AI. */
object StoryEngine {
    data class Draft(val episodeTitle: String, val outline: String, val scenes: List<SceneEntity>)

    fun make(series: SeriesEntity, heroes: List<CharacterEntity>, idea: String, episodeId: Long = 0): Draft {
        val first = heroes.firstOrNull()?.name ?: "Лисёнок Лучик"
        val second = heroes.drop(1).firstOrNull()?.name ?: "Мышонок Пип"
        val subject = idea.trim().ifBlank { "найти потерянную звёздочку" }
        val world = series.world.trim().ifBlank { "в добром сказочном городе" }
        val title = "Как $first и $second решили задачу"
        val outline = "Добрая оригинальная история о том, как $first и $second учатся дружить, " +
            "договариваться и вместе решать задачу: $subject."
        val scenes = listOf(
            SceneEntity(episodeId = episodeId, position = 0, title = "Знакомство", durationSec = 5,
                action = "$world. $first замечает необычную подсказку. Яркое утро.",
                dialogue = "$first: Сегодня нас ждёт приключение!", camera = "Медленный наезд"),
            SceneEntity(episodeId = episodeId, position = 1, title = "Задача", durationSec = 6,
                action = "$second приходит на помощь. Герои решают: $subject.",
                dialogue = "$second: Попробуем вместе!", camera = "Панорама слева направо"),
            SceneEntity(episodeId = episodeId, position = 2, title = "Совместное решение", durationSec = 6,
                action = "$first предлагает идею, а $second замечает важную деталь. Вместе они находят решение.",
                dialogue = "$first: У нас получилось, потому что мы слушали друг друга!", camera = "Плавное приближение"),
            SceneEntity(episodeId = episodeId, position = 3, title = "Счастливый финал", durationSec = 5,
                action = "Герои радуются, делятся открытием и возвращаются домой.",
                dialogue = "$second: Вместе всегда интереснее!", camera = "Медленное отдаление")
        )
        return Draft(title, outline, scenes)
    }
}

/** Contract for a future approved provider, not a fictional live integration. */
interface RemoteGenerationProvider {
    val id: String
    suspend fun generateStoryboard(prompt: String, references: List<String>): List<String>
    suspend fun generateVideo(scenePrompt: String, referenceUris: List<String>): String
    suspend fun estimateCost(scenePrompt: String): Double?
}
