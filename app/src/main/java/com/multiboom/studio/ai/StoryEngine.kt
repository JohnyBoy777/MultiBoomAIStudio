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

    /**
     * A local practical-skills storyboard for an existing episode.
     * Scenes are concise and editable. This is a deterministic outline, not generated character animation.
     */
    fun forEpisode(series: SeriesEntity, heroes: List<CharacterEntity>, title: String, outline: String, episodeId: Long): Draft {
        val subject=(outline.ifBlank { title }).trim()
        val first=heroes.getOrNull(0)?.name ?: "Макс"
        val second=heroes.getOrNull(1)?.name ?: "Мила"
        val helper=heroes.getOrNull(2)?.name ?: "Бип"
        val dish=Regex("тарел|посуд|убир|кухн",RegexOption.IGNORE_CASE).containsMatchIn(subject+" "+title)
        val room=Regex("игруш|комнат|поряд",RegexOption.IGNORE_CASE).containsMatchIn(subject+" "+title)
        val objective=when {
            dish->"убрать за собой после еды"
            room->"навести порядок и разложить игрушки по местам"
            else->title.replace("?", "").lowercase().ifBlank { "помочь семье" }
        }
        val step1=when {
            dish->"Убрать остатки еды и поставить небьющуюся посуду в безопасное место"
            room->"Сначала убрать крупные игрушки в коробки"
            else->"Разобраться, что нужно сделать, и подготовить безопасные предметы"
        }
        val step2=when {
            dish->"Осторожно отнести свою небьющуюся тарелку к мойке"
            room->"Разложить книги, кубики и машинки по своим полкам"
            else->"Выполнить простые действия по очереди, вместе со взрослым"
        }
        val safe=if(dish)"Стекло, ножи и горячую воду трогают только взрослые."
                 else "Опасные и тяжёлые предметы оставляют взрослым."
        val actions=listOf(
            Triple("Привет, помощники!", "Светлая уютная кухня. $first и $second здороваются со зрителями. Показать обычный домашний день.", "$first: Привет! Сегодня научимся: $objective!"),
            Triple("Ой, что случилось?", "$first замечает беспорядок. $helper забавно удивляется и пытается придумать самый странный способ решения.", "$helper: А может, спрятать всё под диван?"),
            Triple("Нужен правильный план", "$second спокойно объясняет, почему беспорядок надо убрать по-настоящему. Показать предметы и порядок действий.", "$second: Лучше сделаем по шагам!"),
            Triple("Шаг первый", "$step1. Крупный план рук ребёнка, безопасное действие в спокойном темпе.", "$first: Сначала делаем вот так. Повтори за нами!"),
            Triple("Шаг второй", "$step2. Показывать действия ясно и медленно, без сложных движений.", "$second: Отлично! Теперь следующий шаг."),
            Triple("Правило безопасности", "В кадре заботливый взрослый помогает детям. $safe", "$helper: Запомнил! Сначала безопасность."),
            Triple("Весёлая проверка", "$helper смешно проверяет чистый стол и объявляет о выполненной миссии. Герои дружно радуются.", "$first: У нас получилось! Когда действуешь вместе, всё проще."),
            Triple("Твоя домашняя миссия", "Крупный план героев. На экране простое задание ребёнку: $objective. Завершить яркими титрами.", "$second: А теперь попробуй ты, только с разрешения взрослого!")
        )
        return Draft(title, subject, actions.mapIndexed { index, a ->
            SceneEntity(
                episodeId=episodeId, position=index,
                title=a.first, action=a.second, dialogue=a.third,
                camera=when(index%3) {0->"Плавное приближение";1->"Панорама";else->"Статичный кадр"},
                durationSec=7
            )
        })
    }

}

/** Contract for a future approved provider, not a fictional live integration. */
interface RemoteGenerationProvider {
    val id: String
    suspend fun generateStoryboard(prompt: String, references: List<String>): List<String>
    suspend fun generateVideo(scenePrompt: String, referenceUris: List<String>): String
    suspend fun estimateCost(scenePrompt: String): Double?
}
