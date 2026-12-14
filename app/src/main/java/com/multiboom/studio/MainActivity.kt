package com.multiboom.studio

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.multiboom.studio.data.*
import com.multiboom.studio.media.SpeechManager
import kotlinx.coroutines.launch

private val Night = Color(0xFF121121)
private val SurfaceDark = Color(0xFF232039)
private val Orange = Color(0xFFFFC46D)
private val Lilac = Color(0xFFBBA3FF)
private val Mint = Color(0xFF8BE5C6)

class MainActivity : ComponentActivity() {
    private val vm: StudioViewModel by viewModels()
    private lateinit var speech: SpeechManager
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speech=SpeechManager(this)
        setContent { MultiBoomApp(vm,speech) }
    }
    override fun onDestroy() { speech.release();super.onDestroy() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiBoomApp(vm: StudioViewModel, speech: SpeechManager) {
    val ctx=LocalContext.current
    var light by remember { mutableStateOf(false) }
    val colors=if(light) lightColorScheme(primary=Color(0xFF6D42BE),secondary=Color(0xFFB36B20))
        else darkColorScheme(primary=Orange,secondary=Lilac,background=Night,surface=SurfaceDark,
            onSurface=Color(0xFFFCF6FF),onBackground=Color(0xFFFCF6FF))
    MaterialTheme(colorScheme=colors) {
        val series by vm.series.collectAsStateWithLifecycle()
        val characters by vm.characters.collectAsStateWithLifecycle()
        val episodes by vm.episodes.collectAsStateWithLifecycle()
        val scenes by vm.scenes.collectAsStateWithLifecycle()
        val jobs by vm.renderJobs.collectAsStateWithLifecycle()
        val activeSeries by vm.activeSeries.collectAsStateWithLifecycle()
        val activeEpisode by vm.activeEpisode.collectAsStateWithLifecycle()
        val busy by vm.busy.collectAsStateWithLifecycle()
        val progress by vm.renderPercent.collectAsStateWithLifecycle()
        val message by vm.message.collectAsStateWithLifecycle()
        val exported by vm.lastExport.collectAsStateWithLifecycle()
        val chosenSeries=series.firstOrNull { it.id==activeSeries }
        val chosenEpisode=episodes.firstOrNull { it.id==activeEpisode }
        val scope=rememberCoroutineScope()
        val drawer=rememberDrawerState(DrawerValue.Closed)
        var screen by remember { mutableStateOf("home") }
        var createSeries by remember { mutableStateOf(false) }
        var createCharacter by remember { mutableStateOf(false) }
        var createEpisode by remember { mutableStateOf(false) }
        var generateScript by remember { mutableStateOf(false) }
        var createScene by remember { mutableStateOf(false) }
        var editedScene by remember { mutableStateOf<SceneEntity?>(null) }
        var selectedPhotoScene by remember { mutableStateOf<SceneEntity?>(null) }
        var selectedPhotoCharacter by remember { mutableStateOf<CharacterEntity?>(null) }
        var newCharacterPhoto by remember { mutableStateOf<String?>(null) }
        val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if(uri!=null){
                try { ctx.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                catch (_:Exception) {}
                selectedPhotoScene?.let { vm.setSceneImage(it,uri) }
                selectedPhotoCharacter?.let { vm.changeCharacter(it.copy(referenceUri=uri.toString())) }
                if(selectedPhotoScene==null&&selectedPhotoCharacter==null)newCharacterPhoto=uri.toString()
            }
            selectedPhotoScene=null;selectedPhotoCharacter=null
        }
        val backupCreator=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if(uri!=null)vm.exportBackup(uri)
        }
        val backupReader=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if(uri!=null)vm.importBackup(uri)
        }
        val go:(String)->Unit={screen=it;scope.launch{drawer.close()} }

        LaunchedEffect(message) {
            if (message.isNotBlank()) { Toast.makeText(ctx,message,Toast.LENGTH_LONG).show();vm.resetMessage() }
        }

        ModalNavigationDrawer(drawerState=drawer,drawerContent={
            ModalDrawerSheet(drawerContainerColor=if(light) Color.White else SurfaceDark) {
                Spacer(Modifier.height(24.dp))
                Text("✦ MULTI BOOM",fontSize=24.sp,fontWeight=FontWeight.ExtraBold,color=Orange,
                    modifier=Modifier.padding(horizontal=20.dp))
                Text("Твоя мультстудия",fontSize=13.sp,modifier=Modifier.padding(horizontal=20.dp, vertical=6.dp))
                HorizontalDivider(Modifier.padding(vertical=12.dp))
                val menu=listOf(
                    Triple("home","Главная",Icons.Default.Home),
                    Triple("projects","Мои мультсериалы",Icons.Default.Movie),
                    Triple("characters","Персонажи",Icons.Default.Face),
                    Triple("episodes","Серии",Icons.Default.VideoLibrary),
                    Triple("scenes","Раскадровка и монтаж",Icons.Default.ViewCarousel),
                    Triple("renders","Экспорт и история",Icons.Default.Slideshow),
                    Triple("youtube","YouTube",Icons.Default.PlayCircle),
                    Triple("providers","ИИ-сервисы",Icons.Default.AutoAwesome),
                    Triple("backup","Резервные копии",Icons.Default.Save),
                    Triple("about","О приложении",Icons.Default.Info)
                )
                menu.forEach { (key,title,icon)->
                    NavigationDrawerItem(label={Text(title)},selected=screen==key,onClick={go.curry(key)},
                        icon={Icon(icon,null)},modifier=Modifier.padding(horizontal=10.dp, vertical=1.dp))
                }
                Spacer(Modifier.height(12.dp))
                TextButton(onClick={light=!light},modifier=Modifier.padding(horizontal=12.dp)){
                    Icon(if(light)Icons.Default.DarkMode else Icons.Default.LightMode,null)
                    Spacer(Modifier.width(10.dp));Text(if(light)"Тёмная тема" else "Светлая тема")
                }
            }
        }) {
            Scaffold(
                topBar={
                    TopAppBar(
                        title={ Column {
                            Text("MULTI BOOM",fontSize=18.sp,fontWeight=FontWeight.Black)
                            Text(chosenSeries?.title ?: "AI Studio · Local MVP",fontSize=11.sp)
                        } },
                        navigationIcon={IconButton(onClick={scope.launch{drawer.open()}}){
                            Icon(Icons.Default.Menu,"Открыть меню")
                        }},
                        actions={IconButton(onClick={go.curry("projects")}){Icon(Icons.Default.CollectionsBookmark,"Проекты")}}
                    )
                },
                bottomBar={
                    NavigationBar(containerColor=MaterialTheme.colorScheme.surface) {
                        listOf(
                            Triple("home","Главная",Icons.Default.Home),
                            Triple("projects","Сериалы",Icons.Default.Movie),
                            Triple("scenes","Монтаж",Icons.Default.ViewCarousel),
                            Triple("renders","Видео",Icons.Default.Slideshow)
                        ).forEach { (key,name,icon)->NavigationBarItem(
                            selected=screen==key,onClick=go.curry(key),icon={Icon(icon,name)},label={Text(name,fontSize=10.sp)}) }
                    }
                }
            ) { inset ->
                Box(Modifier.fillMaxSize().padding(inset)) {
                    when(screen){
                        "home"->HomeScreen(chosenSeries,series.size,jobs,{screen="projects"},{createSeries=true},
                            {screen="episodes"},{screen="scenes"})
                        "projects"->ProjectsScreen(series,{createSeries=true},{vm.selectSeries(it.id);screen="episodes"},
                            { vm.removeSeries(it.id) })
                        "characters"->CharactersScreen(chosenSeries,characters,{createCharacter=true},
                            {selectedPhotoCharacter=it;imagePicker.launch(arrayOf("image/*"))},{vm.removeCharacter(it)},
                            {screen="projects"})
                        "episodes"->EpisodesScreen(chosenSeries,episodes,{createEpisode=true},{generateScript=true},
                            {vm.selectEpisode(it.id);screen="scenes"},
                            { vm.selectEpisode(it.id);screen="scenes";vm.storyboardFromEpisode() },
                            {vm.removeEpisode(it)},{screen="projects"})
                        "scenes"->ScenesScreen(chosenSeries,chosenEpisode,episodes,scenes,
                            { vm.storyboardFromEpisode() },{createScene=true},
                            {editedScene=it},{selectedPhotoScene=it;imagePicker.launch(arrayOf("image/*"))},
                            {vm.removeScene(it)},{a,b->vm.swapScenes(a,b)},
                            { vm.exportEpisode(false);screen="renders" },
                            { if(!speech.speak(it))Toast.makeText(ctx,
                                "Озвучка недоступна. Проверьте голосовой движок Android и текст реплики.",
                                Toast.LENGTH_LONG).show() },
                            {screen="episodes"})
                        "renders"->RendersScreen(jobs,chosenEpisode,busy,progress,exported,
                            {vm.exportEpisode(false)},{vm.exportEpisode(true)})
                        "youtube"->YouTubeScreen(chosenEpisode,{screen="renders"})
                        "providers"->ProvidersScreen()
                        "backup"->BackupScreen({backupCreator.launch("MultiBoom-projects.json")},
                            {backupReader.launch(arrayOf("application/json"))})
                        else -> AboutScreen()
                    }
                }
            }
        }

        if(createSeries) NewSeriesDialog(onDismiss={createSeries=false},onSave={a,b,c,d,e->
            vm.createSeries(a,b,c,d,e);createSeries=false;screen="episodes" })
        if(createCharacter) NewCharacterDialog(newCharacterPhoto,onPickPhoto={
            selectedPhotoCharacter=null;selectedPhotoScene=null;imagePicker.launch(arrayOf("image/*"))
        },onDismiss={createCharacter=false},onSave={a,b,c,d->
            vm.addCharacter(a,b,c,d,newCharacterPhoto);newCharacterPhoto=null;createCharacter=false
        })
        if(createEpisode) NewEpisodeDialog(onDismiss={createEpisode=false},onSave={a,b,c,d->
            vm.addEpisode(a,b,c,d);createEpisode=false;screen="scenes"
        })
        if(generateScript) {
            var idea by remember { mutableStateOf("") }
            FormDialog("Офлайн-сценарий",onDismiss={generateScript=false},onSave={
                vm.createOfflineDraft(idea);generateScript=false;screen="scenes" }) {
                Text("Это локальный сценарный шаблон. Подключения к облачному ИИ ещё нет.",fontSize=13.sp)
                OutlinedTextField(idea,{idea=it},label={Text("Идея серии")},minLines=3)
            }
        }
        if(createScene) SceneDialog(null,onDismiss={createScene=false},onSave={title,action,line,duration->
            vm.addScene(title,action,line,duration);createScene=false
        })
        editedScene?.let { scene->SceneDialog(scene,onDismiss={editedScene=null},onSave={title,action,line,duration->
            vm.updateScene(scene.copy(title=title,action=action,dialogue=line,durationSec=duration));editedScene=null
        }) }
    }
}

private fun <T> ((T)->Unit).curry(value:T):()->Unit = {this(value)}
@Composable
private fun StudioPanel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
    Surface(modifier=modifier,shape=RoundedCornerShape(22.dp),tonalElevation=3.dp) {
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}
@Composable private fun TitleBlock(title:String,subtitle:String){
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text(title,fontSize=25.sp,fontWeight=FontWeight.ExtraBold)
        Text(subtitle,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
    }
}
@Composable private fun Pill(text:String){
    Surface(color=MaterialTheme.colorScheme.primary.copy(alpha=.14f),shape=RoundedCornerShape(50.dp)){
        Text(text,Modifier.padding(horizontal=12.dp, vertical=6.dp),color=MaterialTheme.colorScheme.primary,fontSize=12.sp)
    }
}
@Composable
private fun MainScroll(content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(16.dp),content=content)
}

@Composable
private fun HomeScreen(project:SeriesEntity?,count:Int,jobs:List<RenderJobEntity>,projects:()->Unit,
                       create:()->Unit,episodes:()->Unit,editor:()->Unit){
    MainScroll {
        StudioPanel(Modifier.fillMaxWidth()) {
            Text("✦   ТВОЯ АНИМАЦИОННАЯ СТУДИЯ",color=Orange,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text("Истории, которые оживают",fontSize=29.sp,fontWeight=FontWeight.Black,lineHeight=34.sp)
            Text("От идеи и постоянных героев до собственного MP4. Сцены, рисунки и монтаж в одном месте.")
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Pill("$count сериалов");Pill("${jobs.count{it.status=="DONE"}} видео")
            }
            Button(create,modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Add,null);Spacer(Modifier.width(8.dp));Text("Новый мультсериал")}
        }
        TitleBlock("Твоя работа", "Пройди путь от персонажа до готовой серии")
        StudioPanel(Modifier.fillMaxWidth()) {
            Text("01 · Мир и герои",fontWeight=FontWeight.Bold,color=Lilac)
            Text("Зафиксируй внешность, характер и голоса героев.")
            OutlinedButton(projects){Text("Открыть мультсериалы")}
        }
        StudioPanel(Modifier.fillMaxWidth()) {
            Text("02 · Сценарий и сцены",fontWeight=FontWeight.Bold,color=Lilac)
            Text("Создай серии и раскадровку с локальным помощником.")
            OutlinedButton(episodes,enabled=project!=null){Text("Открыть серии")}
        }
        StudioPanel(Modifier.fillMaxWidth()) {
            Text("03 · Мультфильм",fontWeight=FontWeight.Bold,color=Mint)
            Text("Добавляй изображения сцен, движение камеры и экспортируй MP4.")
            OutlinedButton(editor,enabled=project!=null){Text("Перейти к монтажу")}
        }
        Text("Локальная версия. Облачная ИИ-генерация и YouTube API пока не подключены.",
            fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProjectsScreen(items:List<SeriesEntity>,onAdd:()->Unit,onOpen:(SeriesEntity)->Unit,
                           onDelete:(SeriesEntity)->Unit) {
    var deleting by remember { mutableStateOf<SeriesEntity?>(null) }
    MainScroll {
        TitleBlock("Мои мультсериалы","Отдельная вселенная, персонажи и сезоны для каждого проекта")
        Button(onAdd,modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Add,null);Spacer(Modifier.width(8.dp));Text("Создать мультсериал")}
        if(items.isEmpty())StudioPanel(Modifier.fillMaxWidth()){
            Text("Пока нет мультсериалов",fontWeight=FontWeight.Bold)
            Text("Создай первый проект. Всё будет храниться только на твоём телефоне.")
        }
        items.forEach { item->StudioPanel(Modifier.fillMaxWidth()){
            Row(verticalAlignment=Alignment.CenterVertically){
                Icon(Icons.Default.Movie,contentDescription=null,modifier=Modifier.size(44.dp),tint=Orange)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)){
                    Text(item.title,fontWeight=FontWeight.Bold,fontSize=19.sp)
                    Text(item.targetAge+" лет · "+item.artStyle,fontSize=12.sp)
                }
                IconButton({deleting=item}){Icon(Icons.Default.Delete,"Удалить")}
            }
            if(item.synopsis.isNotBlank())Text(item.synopsis,maxLines=3,overflow=TextOverflow.Ellipsis)
            if(item.world.isNotBlank())Text("Мир: ${item.world}",fontSize=12.sp)
            Button({onOpen(item)}){Text("Открыть проект");Icon(Icons.Default.ChevronRight,null)}
        }}
    }
    deleting?.let { item->AlertDialog(onDismissRequest={deleting=null},
        title={Text("Удалить сериал?")},text={Text("Будут удалены его герои, серии и сцены. Это необратимо.")},
        confirmButton={TextButton({onDelete(item);deleting=null}){Text("Удалить")}},
        dismissButton={TextButton({deleting=null}){Text("Отмена")}}) }
}

@Composable
private fun CharactersScreen(series:SeriesEntity?,items:List<CharacterEntity>,onAdd:()->Unit,
                             onPhoto:(CharacterEntity)->Unit,onDelete:(CharacterEntity)->Unit,onSelectProject:()->Unit){
    MainScroll {
        TitleBlock("Персонажи",series?.title ?: "Сначала выбери мультсериал")
        if(series==null) {Button(onSelectProject){Text("Выбрать проект")};return@MainScroll}
        Button(onAdd,Modifier.fillMaxWidth()){Text("＋ Создать персонажа")}
        items.forEach { ch->StudioPanel(Modifier.fillMaxWidth()){
            Row(verticalAlignment=Alignment.CenterVertically){
                if(ch.referenceUri!=null)AsyncImage(model=ch.referenceUri,contentDescription=ch.name,
                    contentScale=ContentScale.Crop,modifier=Modifier.size(88.dp).clip(RoundedCornerShape(12.dp)))
                else Icon(Icons.Default.Face,null,Modifier.size(70.dp),tint=Lilac)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)){
                    Text(ch.name,fontSize=20.sp,fontWeight=FontWeight.Bold)
                    Text(ch.appearance,fontSize=12.sp,maxLines=4,overflow=TextOverflow.Ellipsis)
                }
            }
            if(ch.personality.isNotBlank())Text("Характер: ${ch.personality}",fontSize=13.sp)
            Row {TextButton({onPhoto(ch)}){Text("Выбрать референс")}
                TextButton({onDelete(ch)}){Text("Удалить")}}
        }}
    }
}

@Composable
private fun EpisodesScreen(series:SeriesEntity?,items:List<EpisodeEntity>,add:()->Unit,
                           draft:()->Unit,open:(EpisodeEntity)->Unit,autodraft:(EpisodeEntity)->Unit,
                           delete:(EpisodeEntity)->Unit,select:()->Unit){
    MainScroll {
        TitleBlock("Сезоны и серии",series?.title ?: "Выбери проект")
        if(series==null){Button(select){Text("К мультсериалам")};return@MainScroll}
        Button(add,Modifier.fillMaxWidth()){Icon(Icons.Default.Add,null);Text("Новая серия")}
        OutlinedButton(draft,Modifier.fillMaxWidth()){Icon(Icons.Default.AutoStories,null);Spacer(Modifier.width(5.dp));Text("Создать сценарный черновик офлайн")}
        Text("Черновик пишется по шаблону и редактируется вручную. Подключённого ИИ пока нет.",fontSize=12.sp)
        items.forEach { item->StudioPanel(Modifier.fillMaxWidth()){
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Сезон ${item.season} · Серия ${item.number}",color=Orange,fontSize=12.sp,modifier=Modifier.weight(1f))
                IconButton({delete(item)}){Icon(Icons.Default.Delete,"Удалить серию")}
            }
            Text(item.title,fontWeight=FontWeight.Bold,fontSize=19.sp)
            Text(item.outline.ifBlank { "Сценарий ещё не добавлен" },maxLines=4,overflow=TextOverflow.Ellipsis)
            Button({open(item)}){Text("Редактировать сцены")}
            OutlinedButton({autodraft(item)},modifier=Modifier.fillMaxWidth()){
                Icon(Icons.Default.AutoAwesome,null);Spacer(Modifier.width(6.dp))
                Text("✨ Создать раскадровку по сюжету")
            }
        }}
    }
}

@Composable
private fun ScenesScreen(series:SeriesEntity?,episode:EpisodeEntity?,episodes:List<EpisodeEntity>,
                         items:List<SceneEntity>,autodraft:()->Unit,add:()->Unit,
                         edit:(SceneEntity)->Unit,photo:(SceneEntity)->Unit,
                         remove:(SceneEntity)->Unit,swap:(SceneEntity,SceneEntity)->Unit,
                         render:()->Unit,speak:(String)->Unit,chooseEpisode:()->Unit){
    MainScroll {
        TitleBlock("Раскадровка",episode?.title ?: "Выбери серию")
        if(episode==null){Button(chooseEpisode){Text("Перейти к сериям")};return@MainScroll}
        Text("${series?.title ?: "Мультсериал"} · Сезон ${episode.season} · Серия ${episode.number}",color=Orange)
        StudioPanel(Modifier.fillMaxWidth()) {
            Text("Монтажная линия",fontWeight=FontWeight.Bold,fontSize=17.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                items.sortedBy{it.position}.forEach { sc->Surface(
                    color=MaterialTheme.colorScheme.primary.copy(alpha=.14f),shape=RoundedCornerShape(10.dp)){
                    Column(Modifier.width(95.dp).padding(8.dp)){
                        Text("${sc.durationSec} сек",fontSize=11.sp,color=Orange)
                        Text(sc.title,maxLines=2,fontSize=12.sp)
                    }
                }}
            }
            Text("Общая длительность: ${items.sumOf{it.durationSec}} сек. Локальный экспорт до 90 сек.",fontSize=12.sp)
        }
        Button(onClick=autodraft,enabled=items.isEmpty(),modifier=Modifier.fillMaxWidth()){
            Icon(Icons.Default.AutoAwesome,null);Spacer(Modifier.width(8.dp))
            Text("✨ Создать раскадровку по сюжету")
        }
        Text(if(items.isEmpty())"Приложение создаст 8 редактируемых сцен по вашему сюжету. Это локальная раскадровка без генерации изображений и видео."
             else "Раскадровка уже создана. Чтобы её не потерять, автоматическая замена отключена.",
             fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Button(add,Modifier.fillMaxWidth()){Text("＋ Добавить сцену")}
        items.sortedWith(compareBy<SceneEntity>{it.position}.thenBy{it.id}).forEachIndexed { index,scene->
            StudioPanel(Modifier.fillMaxWidth()){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Pill("Сцена ${index+1}");Spacer(Modifier.weight(1f))
                    Text("${scene.durationSec} с",fontSize=12.sp)
                }
                Box(Modifier.fillMaxWidth().height(185.dp).clip(RoundedCornerShape(13.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF523083),Color(0xFF151936))))) {
                    if(scene.imageUri!=null)AsyncImage(model=scene.imageUri,
                        contentDescription="Изображение сцены",contentScale=ContentScale.Crop,
                        modifier=Modifier.fillMaxSize())
                    else Icon(Icons.Default.Image,null,Modifier.size(60.dp).align(Alignment.Center),tint=Orange)
                    Text(scene.title,Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Color.Black.copy(alpha=.72f)).padding(10.dp),fontWeight=FontWeight.Bold,
                        color=Color.White,textAlign=TextAlign.Center)
                }
                Text(scene.action.ifBlank { "Действие ещё не описано" },fontSize=13.sp)
                if(scene.dialogue.isNotBlank())Text("🎙 ${scene.dialogue}",color=Orange,fontSize=13.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
                    TextButton({edit(scene)}){Text("Редактировать")}
                    TextButton({photo(scene)}){Text("Картинка")}
                    TextButton(onClick={speak(scene.dialogue)},enabled=scene.dialogue.isNotBlank()){Text("Слушать")}
                    IconButton(onClick={if(index>0)swap(items.sortedBy{it.position}[index],items.sortedBy{it.position}[index-1])},enabled=index>0){Icon(Icons.Default.ArrowUpward,"Выше")}
                    IconButton(onClick={if(index<items.lastIndex)swap(items.sortedBy{it.position}[index],items.sortedBy{it.position}[index+1])},enabled=index<items.lastIndex){Icon(Icons.Default.ArrowDownward,"Ниже")}
                    IconButton({remove(scene)}){Icon(Icons.Default.Delete,"Удалить")}
                }
            }
        }
        if(items.isEmpty()) Text("Для экспорта сначала создайте сцены. Кнопка MP4 станет доступной после этого.",
            fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Button(render,enabled=items.isNotEmpty(),modifier=Modifier.fillMaxWidth()){
            Icon(Icons.Default.MovieCreation,null);Spacer(Modifier.width(8.dp));Text("Собрать MP4 (без звука)")
        }
        Text("Текущая анимация: плавное движение камеры по статичным сценам. Синхронизация губ и сложная ИИ-анимация пока не реализованы.",
            fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RendersScreen(jobs:List<RenderJobEntity>,episode:EpisodeEntity?,busy:Boolean,progress:Int,
                          exported:String?,onRender:()->Unit,onHd:()->Unit){
    val ctx=LocalContext.current
    val ready=exported ?: episode?.exportedUri
    MainScroll {
        TitleBlock("Видео и экспорт","Твои готовые ролики сохраняются в Movies/MultiBoom")
        StudioPanel(Modifier.fillMaxWidth()){
            Text("Локальный MP4",fontWeight=FontWeight.Bold,fontSize=20.sp)
            Text("Кадровая анимация с движением камеры · H.264 · пока без аудиодорожки",fontSize=13.sp)
            Text("Длительность до 90 секунд. Для длинного мультика нужен облачный рендер.",fontSize=12.sp)
            Button(onRender,enabled=!busy&&episode!=null,modifier=Modifier.fillMaxWidth()){
                Text("Экспорт MP4 · 640×360")
            }
            OutlinedButton(onHd,enabled=!busy&&episode!=null,modifier=Modifier.fillMaxWidth()){
                Text("Экспорт MP4 · 1280×720")
            }
            if(busy){LinearProgressIndicator(progress={progress/100f},modifier=Modifier.fillMaxWidth())
                Text("Рендер: $progress%")}
            if(ready!=null){
                Button(onClick={
                    val i=Intent(Intent.ACTION_SEND).apply{
                        type="video/mp4";putExtra(Intent.EXTRA_STREAM,Uri.parse(ready))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ctx.startActivity(Intent.createChooser(i,"Поделиться мультфильмом"))
                },modifier=Modifier.fillMaxWidth()){
                    Icon(Icons.Default.Share,null);Spacer(Modifier.width(8.dp));Text("Поделиться видео")
                }
                OutlinedButton(onClick={
                    val i=Intent(Intent.ACTION_VIEW).apply{
                        setDataAndType(Uri.parse(ready),"video/mp4")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ctx.startActivity(Intent.createChooser(i,"Открыть видео"))
                }){Text("Просмотреть MP4")}
            }
        }
        TitleBlock("История экспорта","Статус каждого задания хранится в базе")
        jobs.take(20).forEach { job->StudioPanel(Modifier.fillMaxWidth()){
            Text("Серия #${job.episodeId}",fontWeight=FontWeight.Bold)
            Text("${job.status} · ${job.progress}%",color=if(job.status=="DONE")Mint else Orange)
            if(job.error!=null)Text(job.error,fontSize=12.sp)
        }}
    }
}

@Composable
private fun YouTubeScreen(episode:EpisodeEntity?,goRenders:()->Unit){
    MainScroll {
        TitleBlock("YouTube","Подготовка публикаций и правила детского контента")
        StudioPanel(Modifier.fillMaxWidth()){
            Text("Публикация через YouTube API пока не подключена",fontWeight=FontWeight.Bold,color=Orange)
            Text("В первой версии экспортируй MP4, проверь его и загрузи через приложение YouTube вручную.")
            Button(goRenders){Text("Открыть экспорт")}
        }
        StudioPanel(Modifier.fillMaxWidth()){
            Text("Контрольный список перед публикацией",fontWeight=FontWeight.Bold)
            listOf("Оригинальные персонажи и музыка с правами",
                "Возрастная аудитория и отметка «Создано для детей»",
                "Проверка текста, изображения и озвучки",
                "Название, описание, обложка, плейлист сериала",
                "Просмотр итогового MP4 до публикации")
                .forEach {Text("✓  $it",fontSize=13.sp)}
        }
    }
}

@Composable
private fun BackupScreen(onExport:()->Unit,onImport:()->Unit){
    MainScroll {
        TitleBlock("Резервные копии","Сохрани свои миры, героев и сценарии")
        StudioPanel(Modifier.fillMaxWidth()){
            Text("Экспорт JSON",fontSize=19.sp,fontWeight=FontWeight.Bold)
            Text("Сохраняются названия сериалов, герои, серии и сцены.")
            Button(onExport,Modifier.fillMaxWidth()){
                Icon(Icons.Default.Save,null);Spacer(Modifier.width(6.dp));Text("Сохранить копию")
            }
        }
        StudioPanel(Modifier.fillMaxWidth()){
            Text("Восстановление",fontSize=19.sp,fontWeight=FontWeight.Bold)
            Text("Копия добавляется как новые проекты; существующие проекты не удаляются.")
            OutlinedButton(onImport,Modifier.fillMaxWidth()){
                Text("Импортировать JSON")
            }
        }
        Text("Важно: оригинальные фотографии и видео не входят в копию. Сохрани их отдельно. Ссылки на фото с другого телефона могут не открыться.",
            color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp)
    }
}

@Composable
private fun ProvidersScreen(){
    val ctx=LocalContext.current
    val choices=listOf(
        Triple("Сценарии и педагогическая проверка","Claude API или OpenAI API",
            "https://platform.openai.com/docs/overview"),
        Triple("Персонажи и фоны","Runway Image или GPT Image",
            "https://docs.dev.runwayml.com/guides/models/"),
        Triple("Анимация сцен","Runway Gen-4.5 / Gen-4 Turbo / Kling",
            "https://docs.dev.runwayml.com/guides/models/"),
        Triple("Русские голоса","TTS через отдельный лицензированный API",
            "https://docs.dev.runwayml.com/"),
        Triple("Публикация на YouTube","YouTube Data API + OAuth 2.0",
            "https://developers.google.com/youtube/v3")
    )
    MainScroll {
        TitleBlock("ИИ-модели для мультстудии","Выбираем инструменты под задачи. Реальные облачные интеграции ещё не подключены.")
        StudioPanel(Modifier.fillMaxWidth()){
            Text("✅ Работает сейчас",fontWeight=FontWeight.Bold,color=Mint)
            Text("Локальная раскадровка по сюжету, редактирование сцен, системный голосовой предпросмотр и экспорт видео из изображений.",fontSize=13.sp)
            Text("Облачные модели нельзя использовать только по подписке на приложение: нужен API-доступ и разрешение на расходы.",fontSize=12.sp)
        }
        choices.forEach { (kind,name,url)->
            StudioPanel(Modifier.fillMaxWidth()){
                Text(kind,fontWeight=FontWeight.Bold)
                Text(name,color=Orange,fontSize=15.sp)
                Pill("API пока не подключён")
                Text("Для подключения понадобится учётная запись разработчика и безопасное хранение ключа за пределами APK.",fontSize=12.sp)
                OutlinedButton(onClick={
                    try{ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}
                    catch(e:Exception){Toast.makeText(ctx,"Не удалось открыть ссылку",Toast.LENGTH_SHORT).show()}
                }){Text("Открыть документацию")}
            }
        }
        Text("Платные запросы не выполняются. Настройки будущих интеграций появятся после подключения API-провайдеров.",fontSize=12.sp,color=Orange)
    }
}

@Composable
private fun AboutScreen(){
    MainScroll {
        TitleBlock("О MULTI BOOM","Версия 0.1.0-alpha · локальный MVP")
        StudioPanel(Modifier.fillMaxWidth()){
            Text("Что реально работает",fontWeight=FontWeight.Bold,color=Mint)
            Text("Сериалы, герои, сезоны, сценарный шаблон, раскадровка, изображения сцен, монтажный порядок, голосовой предпросмотр Android TTS, локальный MP4 без звука, Android Share.")
        }
        StudioPanel(Modifier.fillMaxWidth()){
            Text("Что пока не реализовано",fontWeight=FontWeight.Bold,color=Orange)
            Text("Облачная ИИ-генерация, движение персонажей и губ, мультиголосовой экспорт с музыкой, YouTube OAuth/загрузка, автоматические субтитры, синхронизация между устройствами, резервные копии.")
        }
    }
}

@Composable
private fun FormDialog(title:String,onDismiss:()->Unit,onSave:()->Unit,
                       content:@Composable ColumnScope.()->Unit){
    AlertDialog(onDismissRequest=onDismiss,title={Text(title)},text={
        Column(Modifier.fillMaxWidth().heightIn(max=450.dp).verticalScroll(rememberScrollState()),
            verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    },confirmButton={TextButton(onSave){Text("Сохранить")}},
        dismissButton={TextButton(onDismiss){Text("Отмена")}})
}
@Composable
private fun NewSeriesDialog(onDismiss:()->Unit,onSave:(String,String,String,String,String)->Unit){
    var title by remember{mutableStateOf("")};var desc by remember{mutableStateOf("")}
    var age by remember{mutableStateOf("6–9")};var style by remember{mutableStateOf("2D-мультфильм")}
    var world by remember{mutableStateOf("")}
    FormDialog("Новый мультсериал",onDismiss,{onSave(title,desc,age,style,world)}){
        OutlinedTextField(title,{title=it},label={Text("Название *")},singleLine=true)
        OutlinedTextField(desc,{desc=it},label={Text("О чём сериал")},minLines=2)
        OutlinedTextField(age,{age=it},label={Text("Возрастная группа")},singleLine=true)
        OutlinedTextField(style,{style=it},label={Text("Стиль анимации")})
        OutlinedTextField(world,{world=it},label={Text("Мир и локации")},minLines=2)
    }
}
@Composable
private fun NewCharacterDialog(photo:String?,onPickPhoto:()->Unit,onDismiss:()->Unit,
                               onSave:(String,String,String,String)->Unit){
    var name by remember{mutableStateOf("")};var appearance by remember{mutableStateOf("")}
    var character by remember{mutableStateOf("")};var voice by remember{mutableStateOf("")}
    FormDialog("Паспорт персонажа",onDismiss,{onSave(name,appearance,character,voice)}){
        OutlinedTextField(name,{name=it},label={Text("Имя *")})
        OutlinedTextField(appearance,{appearance=it},label={Text("Внешность, одежда и цвет")},minLines=2)
        OutlinedTextField(character,{character=it},label={Text("Характер и привычки")},minLines=2)
        OutlinedTextField(voice,{voice=it},label={Text("Манера речи")})
        OutlinedButton(onPickPhoto){Text(if(photo==null)"Добавить референс" else "Референс выбран ✓")}
    }
}
@Composable
private fun NewEpisodeDialog(onDismiss:()->Unit,onSave:(String,String,Int,Int)->Unit){
    var title by remember{mutableStateOf("")};var outline by remember{mutableStateOf("")}
    var season by remember{mutableStateOf("1")};var number by remember{mutableStateOf("1")}
    FormDialog("Новая серия",onDismiss,{onSave(title,outline,season.toIntOrNull()?:1,number.toIntOrNull()?:1)}){
        OutlinedTextField(title,{title=it},label={Text("Название серии *")})
        OutlinedTextField(outline,{outline=it},label={Text("Краткий сюжет")},minLines=3)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedTextField(season,{season=it},modifier=Modifier.weight(1f),label={Text("Сезон")},
                keyboardOptions=KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number))
            OutlinedTextField(number,{number=it},modifier=Modifier.weight(1f),label={Text("Серия")},
                keyboardOptions=KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number))
        }
    }
}
@Composable
private fun SceneDialog(item:SceneEntity?,onDismiss:()->Unit,onSave:(String,String,String,Int)->Unit){
    var title by remember(item){mutableStateOf(item?.title ?: "")}
    var action by remember(item){mutableStateOf(item?.action ?: "")}
    var dialogue by remember(item){mutableStateOf(item?.dialogue ?: "")}
    var duration by remember(item){mutableStateOf((item?.durationSec ?: 4).toString())}
    FormDialog(if(item==null)"Новая сцена" else "Редактировать сцену",onDismiss,
        {onSave(title,action,dialogue,duration.toIntOrNull()?:4)}){
        OutlinedTextField(title,{title=it},label={Text("Название сцены")})
        OutlinedTextField(action,{action=it},label={Text("Что происходит в кадре")},minLines=3)
        OutlinedTextField(dialogue,{dialogue=it},label={Text("Реплика / текст")},minLines=2)
        OutlinedTextField(duration,{duration=it},label={Text("Длительность, секунд (1–30)")},
            keyboardOptions=KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number))
    }
}
