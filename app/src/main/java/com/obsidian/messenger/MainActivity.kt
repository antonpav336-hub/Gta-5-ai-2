package com.obsidian.messenger

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import android.view.WindowManager
import android.media.MediaRecorder
import android.media.MediaPlayer
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import android.content.Intent
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.content.ContextCompat

private val Ink = Color(0xFF0D1116)
private val Base = Color(0xFF111820)
private val Surface = Color(0xFF19232D)
private val Elevated = Color(0xFF202C37)
private val Edge = Color(0xFF34414D)
private val Platinum = Color(0xFFC5CED6)
private val White = Color(0xFFF3F5F7)
private val Muted = Color(0xFF8996A2)
private val Accent = Color(0xFF9BB8C8)
private val Online = Color(0xFF79B99B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(13, 17, 22)
        window.navigationBarColor = android.graphics.Color.rgb(13, 17, 22)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.decorView.systemUiVisibility = 0
        setContent { ObsidianApp() }
    }
}

private data class ChatItem(val id:Int, val name:String, val preview:String, val time:String, val avatar:String, val unread:Int=0, val online:Boolean=false, val muted:Boolean=false)
private data class ContactItem(val name:String, val status:String, val avatar:String, val online:Boolean=false)
private data class MessageItem(val text:String, val mine:Boolean, val time:String, val mediaType:String="", val mediaPath:String="")

@Composable
private fun ObsidianApp() {
    val appContext = LocalContext.current
    val startupPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }
    LaunchedEffect(Unit) {
        val requested = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        val missing = requested.filter {
            ContextCompat.checkSelfPermission(appContext, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
        if (missing.isNotEmpty()) startupPermissions.launch(missing)
    }
    var tab by remember { mutableStateOf("Чаты") }
    var selectedChat by remember { mutableStateOf<ChatItem?>(null) }
    var search by remember { mutableStateOf("") }
    var contactSearch by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("Ваше имя") }
    var nick by remember { mutableStateOf("@obsidian_user") }
    var about by remember { mutableStateOf("В Obsidian") }
    var showEdit by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var draftName by remember { mutableStateOf(name) }
    var draftNick by remember { mutableStateOf(nick) }
    var draftAbout by remember { mutableStateOf(about) }
    val chats = remember { mutableStateListOf(
        ChatItem(1,"Влад","А чёрный экран в начале видео — это…","01:58","В",57,true),
        ChatItem(2,"Nuar Chat","Не банит?","21:39","N",5038,false,true),
        ChatItem(3,"Zenin Internal Paid","Config / Конфиги, новости и чат","21:36","Z",4,false,true),
        ChatItem(4,"Чат поддержки","Новое сообщение в чате поддержки","12 нояб.","ЧП"),
        ChatItem(5,"Финнинг ботик","Тыловая камера","11 нояб.","ФБ"),
        ChatItem(6,"Королевский Министратор","Доставку жду","Вчера","КМ"),
        ChatItem(7,"Глеб","Привет!","Пн","Г",0,true)
    ) }
    val contacts = remember { listOf(
        ContactItem("Александр","в сети","А",true),
        ContactItem("Абдуллох","был(а) недавно","А"),
        ContactItem("Влад","был(а) сегодня в 20:16","В"),
        ContactItem("Глеб","был(а) недавно","Г"),
        ContactItem("Дмитрий","был(а) вчера в 14:20","Д"),
        ContactItem("Максим","был(а) 20 сент. в 03:07","М"),
        ContactItem("Никита","в сети","Н",true)
    ) }
    val messages = remember { mutableStateMapOf<Int, MutableList<MessageItem>>() }

    if (selectedChat != null) {
        val chat = selectedChat!!
        val thread = messages.getOrPut(chat.id) { mutableStateListOf(MessageItem(chat.preview,false,chat.time)) }
        var message by remember(chat.id) { mutableStateOf("") }
        var videoMode by remember(chat.id) { mutableStateOf(false) }
        var recording by remember(chat.id) { mutableStateOf(false) }
        var recorder by remember(chat.id) { mutableStateOf<MediaRecorder?>(null) }
        var voiceFile by remember(chat.id) { mutableStateOf<File?>(null) }
        val context = LocalContext.current
        val videoCapture = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                val uri = result.data?.data
                if (uri != null) thread.add(MessageItem("", true, "сейчас", "video", uri.toString()))
                else dialog = "Камера не вернула видеофайл"
            }
        }
        Column(Modifier.fillMaxSize().background(Base).imePadding()) {
            Row(Modifier.fillMaxWidth().background(Surface).padding(horizontal=8.dp, vertical=8.dp), verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick={selectedChat=null}) { Icon(Icons.Default.ArrowBack,null,tint=White) }
                Avatar(chat.avatar, Modifier.size(42.dp), chat.online)
                Column(Modifier.weight(1f).padding(start=12.dp)) {
                    Text(chat.name,color=White,fontSize=16.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(if(chat.online) "в сети" else "был(а) недавно",color=if(chat.online) Online else Muted,fontSize=12.sp)
                }
                IconButton(onClick={dialog="Звонки"}) { Icon(Icons.Default.Call,null,tint=Platinum) }
                IconButton(onClick={dialog="Информация о чате"}) { Icon(Icons.Default.MoreHoriz,null,tint=Platinum) }
            }
            val threadScroll = rememberScrollState()
            LaunchedEffect(thread.size) { threadScroll.animateScrollTo(threadScroll.maxValue) }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(threadScroll).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                if (thread.none { it.text.isNotBlank() }) {
                    Spacer(Modifier.height(110.dp))
                    Column(Modifier.fillMaxWidth().padding(horizontal=24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(58.dp).clip(CircleShape).background(Surface),contentAlignment=Alignment.Center) { Icon(Icons.Default.Forum,null,tint=Accent,modifier=Modifier.size(25.dp)) }
                        Text("Начните диалог",color=White,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                        Text("Напишите первое сообщение — оно появится здесь",color=Muted,fontSize=13.sp,textAlign=TextAlign.Center)
                    }
                } else {
                Text("СЕГОДНЯ",Modifier.align(Alignment.CenterHorizontally).clip(CircleShape).background(Surface).padding(horizontal=12.dp,vertical=6.dp),color=Muted,fontSize=10.sp,letterSpacing=1.sp)
                thread.filter { it.text.isNotBlank() }.forEach { item ->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=if(item.mine) Arrangement.End else Arrangement.Start) {
                        Column(
                            Modifier.widthIn(max=310.dp)
                                .clip(RoundedCornerShape(
                                    topStart=if(item.mine) 20.dp else 7.dp,
                                    topEnd=if(item.mine) 7.dp else 20.dp,
                                    bottomStart=20.dp,bottomEnd=20.dp
                                ))
                                .background(if(item.mine) Brush.linearGradient(listOf(Color(0xFF426FCB),Color(0xFF337FDC))) else Brush.linearGradient(listOf(Color(0xFF202C38),Color(0xFF1B2732))))
                                .border(1.dp,if(item.mine) Color(0xFF76A2F0).copy(alpha=.35f) else Edge.copy(alpha=.55f),RoundedCornerShape(20.dp))
                                .padding(horizontal=14.dp,vertical=10.dp)
                        ) {
                            when(item.mediaType) {
                                "audio" -> AudioMessageContent(item.mediaPath)
                                "video" -> VideoMessageContent(item.mediaPath) {
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(item.mediaPath), "video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                    } catch (_: Exception) { dialog = "Не удалось открыть видеосообщение" }
                                }
                                else -> Text(item.text,color=White,fontSize=15.sp,lineHeight=20.sp)
                            }
                            Row(Modifier.align(Alignment.End).padding(top=5.dp),verticalAlignment=Alignment.CenterVertically) {
                                Text(item.time,color=White.copy(alpha=.68f),fontSize=10.sp,fontFamily=FontFamily.Monospace)
                                if(item.mine) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.DoneAll,null,tint=Color(0xFFB8D9F5),modifier=Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }
                }
            }
            Row(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Surface, Base)))
                    .navigationBarsPadding()
                    .padding(horizontal=12.dp, vertical=9.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Elevated)
                    .border(1.dp, Edge.copy(alpha=.8f), RoundedCornerShape(28.dp))
                    .padding(horizontal=5.dp, vertical=4.dp),
                verticalAlignment=Alignment.CenterVertically
            ) {
                IconButton(onClick={dialog="Эмодзи"}) {
                    Icon(Icons.Default.EmojiEmotions,null,tint=Muted,modifier=Modifier.size(23.dp))
                }
                BasicTextField(
                    value=message,
                    onValueChange={message=it},
                    modifier=Modifier.weight(1f).padding(horizontal=5.dp, vertical=10.dp),
                    minLines=1,
                    maxLines=4,
                    textStyle=androidx.compose.ui.text.TextStyle(color=White,fontSize=15.sp,lineHeight=20.sp),
                    decorationBox={inner->if(message.isEmpty()) Text("Сообщение",color=Muted,fontSize=15.sp);inner()}
                )
                IconButton(onClick={dialog="Вложения"}) {
                    Icon(Icons.Default.AttachFile,null,tint=Muted,modifier=Modifier.size(23.dp))
                }
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .background(if(recording) Color(0xFFB94D55) else Color(0xFF2A9BD8))
                        .pointerInput(message, videoMode, recording) {
                            detectTapGestures(
                                onTap = {
                                    if (message.isNotBlank()) {
                                        thread.add(MessageItem(message, true, "сейчас"))
                                        message = ""
                                    } else videoMode = !videoMode
                                },
                                onLongPress = {
                                    if (message.isBlank()) {
                                        if (videoMode) {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                                val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE)
                                                intent.putExtra(MediaStore.EXTRA_DURATION_LIMIT, 60)
                                                videoCapture.launch(intent)
                                            } else dialog = "Разрешите доступ к камере в разделе Настройки → Разрешения устройства"
                                        } else {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                                try {
                                                    val file = File(context.cacheDir, "voice_" + System.currentTimeMillis() + ".m4a")
                                                    val media = if (android.os.Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
                                                    media.setAudioSource(MediaRecorder.AudioSource.MIC)
                                                    media.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                                    media.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                                    media.setAudioEncodingBitRate(96000)
                                                    media.setAudioSamplingRate(44100)
                                                    media.setOutputFile(file.absolutePath)
                                                    media.prepare()
                                                    media.start()
                                                    recorder = media
                                                    voiceFile = file
                                                    recording = true
                                                } catch (_: Exception) {
                                                    recorder?.release()
                                                    recorder = null
                                                    recording = false
                                                    dialog = "Не удалось начать запись. Проверьте доступ к микрофону."
                                                }
                                            } else dialog = "Разрешите доступ к микрофону в разделе Настройки → Разрешения устройства"
                                        }
                                    }
                                },
                                onPress = {
                                    tryAwaitRelease()
                                    if (recording) {
                                        try {
                                            recorder?.stop()
                                            voiceFile?.let { file ->
                                                if (file.exists() && file.length() > 0L) thread.add(MessageItem("", true, "сейчас", "audio", file.absolutePath))
                                            }
                                        } catch (_: Exception) {
                                            voiceFile?.delete()
                                            dialog = "Запись слишком короткая. Удерживайте кнопку немного дольше."
                                        } finally {
                                            recorder?.release()
                                            recorder = null
                                            voiceFile = null
                                            recording = false
                                        }
                                    }
                                }
                            )
                        },
                    contentAlignment=Alignment.Center
                ) {
                    Icon(when { message.isNotBlank() -> Icons.Default.Send; recording -> Icons.Default.Stop; videoMode -> Icons.Default.Videocam; else -> Icons.Default.Mic },
                        contentDescription=if(videoMode) "Видеокружок" else "Голосовое сообщение", tint=White, modifier=Modifier.size(22.dp))
                }
            }
        }
    } else {
        Scaffold(
            containerColor=Base,
            bottomBar={ PremiumNavigation(if(tab=="Разрешения") "Настройки" else tab){tab=it} }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Base).animateContentSize()) {
                when(tab) {
                    "Чаты" -> ChatsScreen(chats,search,{search=it},{selectedChat=it},{dialog=it})
                    "Контакты" -> ContactsScreen(contacts,contactSearch,{contactSearch=it},{ selectedChat=ChatItem(100+it.name.hashCode(),it.name,"","сейчас",it.avatar,0,it.online) },{dialog=it})
                    "Настройки" -> SettingsScreen { if(it=="Разрешения устройства") tab="Разрешения" else dialog=it }
                    "Разрешения" -> PermissionCenter { tab="Настройки" }
                    else -> ProfileScreen(name,nick,about,{draftName=name;draftNick=nick;draftAbout=about;showEdit=true},{dialog=it})
                }
            }
        }
    }

    if(showEdit) AlertDialog(
        onDismissRequest={showEdit=false},containerColor=Elevated,
        title={Text("Редактировать профиль",color=White)},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){InputField("Ваше имя",draftName){draftName=it};InputField("Obsidian ID / username",draftNick){draftNick=it};InputField("О себе",draftAbout){draftAbout=it}}},
        confirmButton={TextButton(onClick={name=draftName;nick=draftNick;about=draftAbout;showEdit=false}){Text("Сохранить",color=Accent)}},
        dismissButton={TextButton(onClick={showEdit=false}){Text("Отмена",color=Muted)}}
    )
    if(dialog!=null) AlertDialog(
        onDismissRequest={dialog=null},containerColor=Elevated,
        title={Text(dialog!!,color=White)},
        text={Text("Этот раздел подготовлен в интерфейсе. Для синхронизации и реальной работы функции потребуется серверная часть Obsidian.",color=Muted)},
        confirmButton={TextButton(onClick={dialog=null}){Text("Понятно",color=Accent)}}
    )
}

@Composable
private fun AudioMessageContent(path:String) {
    var playing by remember(path) { mutableStateOf(false) }
    val player = remember(path) { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(path) {
        onDispose { try { player.value?.stop() } catch (_: Exception) {}; player.value?.release(); player.value=null }
    }
    Row(Modifier.widthIn(min=190.dp,max=250.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        IconButton(onClick={
            try {
                if (playing) { player.value?.pause(); playing=false }
                else {
                    if (player.value == null) {
                        player.value = MediaPlayer().apply {
                            setDataSource(path)
                            setOnCompletionListener { playing=false; it.seekTo(0) }
                            prepare()
                        }
                    }
                    player.value?.start()
                    playing=true
                }
            } catch (_: Exception) { playing=false }
        },modifier=Modifier.size(38.dp).clip(CircleShape).background(Color.White)) {
            Icon(if(playing) Icons.Default.Pause else Icons.Default.PlayArrow,null,tint=Color(0xFF315FBD),modifier=Modifier.size(25.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("▁▃▅▂▆▃▇▂▅▃▁",color=Color.White.copy(alpha=.9f),fontSize=18.sp,letterSpacing=1.sp,maxLines=1)
            Text(if(playing) "Воспроизводится" else "Голосовое сообщение",color=White.copy(alpha=.78f),fontSize=10.sp)
        }
    }
}
@Composable
private fun VideoMessageContent(path:String,onPlay:()->Unit) {
    val context = LocalContext.current
    var frame by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(path) {
        frame = withContext(Dispatchers.IO) {
            try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, Uri.parse(path))
                val bitmap = retriever.getFrameAtTime(0)
                retriever.release()
                bitmap
            } catch (_: Exception) { null }
        }
    }
    Box(Modifier.size(154.dp).clip(CircleShape).background(Color(0xFF263746)).border(2.dp,Color.White.copy(alpha=.35f),CircleShape).clickable(onClick=onPlay),contentAlignment=Alignment.Center) {
        if (frame != null) androidx.compose.foundation.Image(frame!!.asImageBitmap(),contentDescription="Кадр видеосообщения",modifier=Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
        Box(Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha=.48f)),contentAlignment=Alignment.Center) {
            Icon(Icons.Default.PlayArrow,null,tint=White,modifier=Modifier.size(30.dp))
        }
    }
}
@Composable
private fun ChatsScreen(chats:List<ChatItem>,search:String,onSearch:(String)->Unit,onOpen:(ChatItem)->Unit,onAction:(String)->Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start=22.dp,end=14.dp,top=14.dp,bottom=12.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("OBSIDIAN",color=Muted,fontSize=10.sp,letterSpacing=3.sp,fontWeight=FontWeight.SemiBold)
                Text("Сообщения",color=White,fontSize=27.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.5).sp)
            }
            IconButton(onClick={onAction("Новое сообщение")}) { Icon(Icons.Default.EditNote,null,tint=Platinum,modifier=Modifier.size(25.dp)) }
            IconButton(onClick={onAction("Меню")}) { Icon(Icons.Default.MoreVert,null,tint=Platinum) }
        }
        SearchField(search,onSearch,"Поиск по диалогам",Modifier.padding(horizontal=18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=14.dp),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
            Text("Все",color=White,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            Text("Непрочитанные  4",color=Muted,fontSize=13.sp)
            Text("Личные",color=Muted,fontSize=13.sp)
            Text("Группы",color=Muted,fontSize=13.sp)
        }
        LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(start=18.dp,end=18.dp,top=4.dp,bottom=20.dp)) {
            item {
                Row(Modifier.fillMaxWidth().clickable{onAction("Архив")}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).clip(CircleShape).background(Elevated),contentAlignment=Alignment.Center){Icon(Icons.Default.Archive,null,tint=Platinum)}
                    Column(Modifier.weight(1f).padding(start=14.dp)) { Text("Архив",color=White,fontSize=16.sp,fontWeight=FontWeight.Medium);Text("Сохранённые диалоги",color=Muted,fontSize=12.sp) }
                    Text("03",color=Muted,fontSize=11.sp)
                }
                DividerLine()
            }
            items(chats.filter{it.name.contains(search,true)||it.preview.contains(search,true)},key={it.id}) { chat ->
                Row(Modifier.fillMaxWidth().clickable{onOpen(chat)}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                    Avatar(chat.avatar,Modifier.size(56.dp),chat.online)
                    Column(Modifier.weight(1f).padding(start=13.dp,end=8.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text(chat.name,color=White,fontSize=16.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f,fill=false))
                            if(chat.muted) { Spacer(Modifier.width(5.dp));Icon(Icons.Default.VolumeOff,null,tint=Muted,modifier=Modifier.size(13.dp)) }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(chat.preview,color=Muted,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    Column(horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(7.dp)) {
                        Text(chat.time,color=Muted,fontSize=11.sp,fontFamily=FontFamily.Monospace)
                        if(chat.unread>0) CountPill(chat.unread.toString())
                    }
                }
                DividerLine()
            }
        }
    }
}

@Composable
private fun ContactsScreen(contacts:List<ContactItem>,search:String,onSearch:(String)->Unit,onOpen:(ContactItem)->Unit,onAction:(String)->Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Контакты","ЛЮДИ И СВЯЗИ")
        SearchField(search,onSearch,"Найти контакт",Modifier.padding(horizontal=18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=14.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            QuickAction("＋","Пригласить друзей",Modifier.weight(1f)){onAction("Пригласить друзей")}
            QuickAction("↗","Недавние звонки",Modifier.weight(1f)){onAction("Недавние звонки")}
        }
        Text("КОНТАКТЫ  ·  ПО АЛФАВИТУ",Modifier.padding(start=22.dp,top=6.dp,bottom=8.dp),color=Muted,fontSize=10.sp,letterSpacing=1.5.sp,fontWeight=FontWeight.SemiBold)
        LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(start=20.dp,end=20.dp,top=4.dp,bottom=32.dp)) {
            items(contacts.filter{it.name.contains(search,true)},key={it.name}) { contact ->
                Row(Modifier.fillMaxWidth().clickable{onOpen(contact)}.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
                    Avatar(contact.avatar,Modifier.size(48.dp),contact.online)
                    Column(Modifier.weight(1f).padding(start=13.dp)) {
                        Text(contact.name,color=White,fontSize=15.sp,fontWeight=FontWeight.Medium)
                        Text(contact.status,color=if(contact.online)Online else Muted,fontSize=12.sp)
                    }
                    Icon(Icons.Default.ChevronRight,null,tint=Muted,modifier=Modifier.size(18.dp))
                }
                DividerLine()
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.End) {
            Text("＋  Добавить контакт",Modifier.clip(RoundedCornerShape(30.dp)).background(Elevated).clickable{onAction("Добавить контакт")}.padding(horizontal=18.dp,vertical=12.dp),color=White,fontSize=13.sp)
        }
    }
}

@Composable
private fun SettingsScreen(open:(String)->Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Настройки","ПАРАМЕТРЫ OBSIDIAN")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
            SettingsGroup("АККАУНТ") { SettingRow(Icons.Default.PersonOutline,"Аккаунт","Имя, номер, Obsidian ID",open) }
            SettingsGroup("ЧАТЫ И ВНЕШНИЙ ВИД") {
                SettingRow(Icons.Default.ChatBubbleOutline,"Настройки чатов","Темы, фон и поведение",open)
                SettingRow(Icons.Default.FolderOpen,"Папки и сортировка","Организация диалогов",open)
            }
            SettingsGroup("КОНФИДЕНЦИАЛЬНОСТЬ И БЕЗОПАСНОСТЬ") {
                SettingRow(Icons.Default.Shield,"Конфиденциальность","Видимость и доступ",open)
                SettingRow(Icons.Default.Key,"Ключи доступа","PIN и биометрия",open)
                SettingRow(Icons.Default.Devices,"Устройства и сеансы","Активные подключения",open)
            }
            SettingsGroup("УВЕДОМЛЕНИЯ И ФОКУС") { SettingRow(Icons.Default.NotificationsNone,"Уведомления","Звуки, вибрация и режим фокуса",open) }
            SettingsGroup("ДАННЫЕ И КЭШ") { SettingRow(Icons.Default.Storage,"Данные и память","Медиазагрузка и очистка кэша",open) }
            SettingsGroup("РАЗРЕШЕНИЯ УСТРОЙСТВА") {
                SettingRow(Icons.Default.Security,"Разрешения устройства","Камера, микрофон, контакты и геолокация",open)
            }
            SettingsGroup("ЯЗЫК") { SettingRow(Icons.Default.Language,"Язык приложения","Русский",open) }
            SettingsGroup("OBSIDIAN PRIVILEGE") { SettingRow(Icons.Default.AutoAwesome,"Obsidian Privilege","Расширенные возможности",open) }
            SettingsGroup("ПОДДЕРЖКА") {
                SettingRow(Icons.Default.SupportAgent,"Центр поддержки","Помощь и обратная связь",open)
                SettingRow(Icons.Default.Policy,"Документы и политика","Условия и конфиденциальность",open)
            }
            Text("OBSIDIAN  ·  0.3.0 PREVIEW",Modifier.fillMaxWidth().padding(vertical=14.dp),color=Muted,fontSize=10.sp,textAlign=TextAlign.Center,letterSpacing=1.4.sp)
        }
    }
}

@Composable
private fun ProfileScreen(name:String,nick:String,about:String,onEdit:()->Unit,onAction:(String)->Unit) {
    var section by remember { mutableStateOf("Публикации") }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Профиль","ЛИЧНОЕ ПРОСТРАНСТВО")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=18.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Spacer(Modifier.height(14.dp))
            Box(contentAlignment=Alignment.BottomEnd) {
                Box(Modifier.size(116.dp).clip(CircleShape).background(Elevated).border(1.dp,Edge,CircleShape),contentAlignment=Alignment.Center) {
                    Text(initials(name),color=Platinum,fontSize=34.sp,fontWeight=FontWeight.Light)
                }
                Box(Modifier.size(34.dp).clip(CircleShape).background(Accent).border(3.dp,Base,CircleShape).clickable{onAction("Фото профиля")},contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.CameraAlt,null,tint=Ink,modifier=Modifier.size(17.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(name,color=White,fontSize=23.sp,fontWeight=FontWeight.SemiBold)
            Text("OBSIDIAN ID  ·  0000 0000",Modifier.padding(top=5.dp),color=Muted,fontSize=10.sp,letterSpacing=1.3.sp)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                ProfileButton("Фото","Фото профиля",Modifier.weight(1f)){onAction("Фото профиля")}
                ProfileButton("Изменить","Редактировать",Modifier.weight(1f),onEdit)
                ProfileButton("Параметры","Настройки профиля",Modifier.weight(1f)){onAction("Настройки профиля")}
            }
            Spacer(Modifier.height(18.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Surface).border(1.dp,Edge.copy(alpha=.6f),RoundedCornerShape(20.dp)).padding(17.dp),verticalArrangement=Arrangement.spacedBy(15.dp)) {
                ProfileField("ВАШЕ ИМЯ",name)
                ProfileField("OBSIDIAN ID",nick)
                ProfileField("ТЕЛЕФОН","+7 (000) 000-00-00")
                ProfileField("О СЕБЕ",about)
                ProfileField("ДЕНЬ РОЖДЕНИЯ","Не указана")
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface).padding(4.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                listOf("Публикации","Архив","Подарки").forEach { item ->
                    val active = section==item
                    Text(item,Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if(active)Elevated else Color.Transparent).clickable{section=item}.padding(vertical=11.dp),color=if(active)White else Muted,fontSize=11.sp,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Normal,textAlign=TextAlign.Center,maxLines=1)
                }
            }
            Spacer(Modifier.height(26.dp))
            Icon(Icons.Default.CollectionsBookmark,null,tint=Muted,modifier=Modifier.size(30.dp))
            Spacer(Modifier.height(10.dp))
            Text(if(section=="Публикации")"Пока здесь тихо" else "Раздел пока пуст",color=White,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
            Text(if(section=="Публикации")"Ваши публикации появятся здесь" else "Содержимое появится после добавления",Modifier.padding(top=6.dp,bottom=10.dp),color=Muted,fontSize=12.sp,textAlign=TextAlign.Center)
            Text("＋  Добавить публикацию",Modifier.clip(RoundedCornerShape(30.dp)).background(Elevated).clickable{onAction("Добавить публикацию")}.padding(horizontal=18.dp,vertical=12.dp),color=White,fontSize=12.sp,fontWeight=FontWeight.Medium)
            Spacer(Modifier.height(28.dp))
        }
    }
}


@Composable
private fun PermissionCenter(onBack:()->Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val contacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    fun granted(permission:String):Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    val cameraGranted = remember(refresh) { granted(Manifest.permission.CAMERA) }
    val microphoneGranted = remember(refresh) { granted(Manifest.permission.RECORD_AUDIO) }
    val contactsGranted = remember(refresh) { granted(Manifest.permission.READ_CONTACTS) }
    val locationGranted = remember(refresh) { granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION) }
    Column(Modifier.fillMaxSize().padding(horizontal=18.dp)) {
        Row(Modifier.fillMaxWidth().padding(top=16.dp,bottom=18.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack) { Icon(Icons.Default.ArrowBack,null,tint=White) }
            Column(Modifier.weight(1f)) {
                Text("ДОСТУПЫ УСТРОЙСТВА",color=Muted,fontSize=9.sp,letterSpacing=1.8.sp,fontWeight=FontWeight.SemiBold)
                Text("Разрешения",color=White,fontSize=25.sp,fontWeight=FontWeight.SemiBold)
            }
        }
        Text("Доступы запрашиваются только для соответствующих функций. Их можно изменить в настройках Android в любое время.",color=Muted,fontSize=13.sp,lineHeight=19.sp,modifier=Modifier.padding(bottom=18.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface).border(1.dp,Edge.copy(alpha=.6f),RoundedCornerShape(18.dp)).padding(horizontal=15.dp)) {
            PermissionRow(Icons.Default.CameraAlt,"Камера","Видеосообщения-кружки и фото",cameraGranted) { camera.launch(Manifest.permission.CAMERA) }
            DividerLine()
            PermissionRow(Icons.Default.Mic,"Микрофон","Голосовые и видеосообщения",microphoneGranted) { microphone.launch(Manifest.permission.RECORD_AUDIO) }
            DividerLine()
            PermissionRow(Icons.Default.Contacts,"Контакты","Поиск знакомых и синхронизация адресной книги",contactsGranted) { contacts.launch(Manifest.permission.READ_CONTACTS) }
            DividerLine()
            PermissionRow(Icons.Default.LocationOn,"Местоположение","Отправка геопозиции в чатах",locationGranted) {
                location.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Функции записи, отправки файлов и обмена геопозицией будут подключаться отдельными обновлениями. Само разрешение не означает, что приложение уже умеет отправлять эти данные.",color=Muted,fontSize=12.sp,lineHeight=18.sp)
    }
}
@Composable
private fun PermissionRow(icon:ImageVector,title:String,description:String,isGranted:Boolean,onRequest:()->Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick=onRequest).padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Elevated),contentAlignment=Alignment.Center) {
            Icon(icon,null,tint=Platinum,modifier=Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f).padding(start=12.dp,end=8.dp)) {
            Text(title,color=White,fontSize=14.sp,fontWeight=FontWeight.Medium)
            Text(description,color=Muted,fontSize=11.sp,lineHeight=15.sp)
        }
        Text(if(isGranted)"Разрешено" else "Разрешить",color=if(isGranted)Online else Accent,fontSize=11.sp,fontWeight=FontWeight.SemiBold)
    }
}

@Composable private fun PremiumNavigation(selected:String,onSelect:(String)->Unit) {
    val items=listOf(Triple("Чаты",Icons.Default.ChatBubbleOutline,"01"),Triple("Контакты",Icons.Default.PeopleOutline,""),Triple("Настройки",Icons.Default.Tune,""),Triple("Профиль",Icons.Default.AccountCircle,""))
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(start=14.dp,end=14.dp,top=8.dp,bottom=8.dp).clip(RoundedCornerShape(22.dp)).background(Surface).border(1.dp,Edge.copy(alpha=.65f),RoundedCornerShape(22.dp)).padding(horizontal=4.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically) {
        items.forEach { (label,icon,count) ->
            val active=selected==label
            val tint by animateColorAsState(if(active)White else Muted,label=label)
            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable{onSelect(label)}.background(if(active)Elevated else Color.Transparent).padding(vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Icon(icon,null,tint=tint,modifier=Modifier.size(21.dp))
                Text(label,color=tint,fontSize=10.sp,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable private fun ScreenHeader(title:String,kicker:String) {
    Column(Modifier.fillMaxWidth().padding(horizontal=22.dp,vertical=17.dp)) {
        Text(kicker,color=Muted,fontSize=9.sp,letterSpacing=2.sp,fontWeight=FontWeight.SemiBold)
        Text(title,color=White,fontSize=26.sp,fontWeight=FontWeight.SemiBold)
    }
}
@Composable private fun SearchField(value:String,onChange:(String)->Unit,hint:String,modifier:Modifier=Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface).border(1.dp,Edge.copy(alpha=.6f),RoundedCornerShape(16.dp)).padding(horizontal=15.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
        Icon(Icons.Default.Search,null,tint=Muted,modifier=Modifier.size(19.dp)); Spacer(Modifier.width(11.dp))
        BasicTextField(value,onChange,Modifier.weight(1f),singleLine=true,textStyle=androidx.compose.ui.text.TextStyle(color=White,fontSize=14.sp),decorationBox={inner->if(value.isEmpty())Text(hint,color=Muted,fontSize=14.sp);inner()})
    }
}
@Composable private fun Avatar(label:String,modifier:Modifier=Modifier.size(48.dp),online:Boolean=false) {
    Box(modifier.clip(CircleShape).background(Color(0xFF293743)).border(1.dp,Edge.copy(alpha=.65f),CircleShape),contentAlignment=Alignment.Center) {
        Text(label,color=Platinum,fontWeight=FontWeight.Medium,fontSize=if(label.length>1)14.sp else 20.sp)
        if(online) Box(Modifier.align(Alignment.BottomEnd).padding(1.dp).size(11.dp).clip(CircleShape).background(Online).border(2.dp,Base,CircleShape))
    }
}
@Composable private fun CountPill(value:String) { Text(value,Modifier.clip(RoundedCornerShape(8.dp)).background(Elevated).padding(horizontal=7.dp,vertical=3.dp),color=Platinum,fontSize=10.sp,fontFamily=FontFamily.Monospace) }
@Composable private fun DividerLine() { Box(Modifier.fillMaxWidth().padding(start=68.dp).height(.5.dp).background(Edge.copy(alpha=.55f))) }
@Composable private fun QuickAction(symbol:String,title:String,modifier:Modifier=Modifier,onClick:()->Unit) {
    Row(modifier.clip(RoundedCornerShape(15.dp)).background(Surface).border(1.dp,Edge.copy(alpha=.6f),RoundedCornerShape(15.dp)).clickable(onClick=onClick).padding(horizontal=12.dp,vertical=15.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(symbol,color=Platinum,fontSize=20.sp,fontWeight=FontWeight.Light); Text(title,Modifier.padding(start=9.dp),color=White,fontSize=12.sp,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
    }
}
@Composable private fun SettingsGroup(title:String,content:@Composable ColumnScope.()->Unit) {
    Column(verticalArrangement=Arrangement.spacedBy(0.dp)) {
        Text(title,Modifier.padding(start=4.dp,bottom=8.dp),color=Muted,fontSize=9.sp,letterSpacing=1.4.sp,fontWeight=FontWeight.SemiBold)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Surface).border(1.dp,Edge.copy(alpha=.55f),RoundedCornerShape(17.dp)).padding(horizontal=13.dp,vertical=4.dp),content=content)
    }
}
@Composable private fun SettingRow(icon:ImageVector,title:String,subtitle:String,onOpen:(String)->Unit) {
    Row(Modifier.fillMaxWidth().clickable{onOpen(title)}.padding(vertical=11.dp),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Elevated),contentAlignment=Alignment.Center){Icon(icon,null,tint=Platinum,modifier=Modifier.size(18.dp))}
        Column(Modifier.weight(1f).padding(start=12.dp)) { Text(title,color=White,fontSize=14.sp,fontWeight=FontWeight.Medium);Text(subtitle,color=Muted,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis) }
        Icon(Icons.Default.ChevronRight,null,tint=Muted,modifier=Modifier.size(17.dp))
    }
}
@Composable private fun ProfileButton(label:String,action:String,modifier:Modifier=Modifier,onClick:()->Unit) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Surface).border(1.dp,Edge.copy(alpha=.65f),RoundedCornerShape(14.dp)).clickable(onClick=onClick).padding(vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Text(label,color=White,fontSize=11.sp,fontWeight=FontWeight.Medium)
        Text(action,color=Muted,fontSize=9.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
@Composable private fun ProfileField(label:String,value:String) {
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(label,color=Muted,fontSize=9.sp,letterSpacing=1.2.sp,fontWeight=FontWeight.SemiBold)
        Text(value,color=White,fontSize=14.sp)
    }
}
@Composable private fun InputField(label:String,value:String,onChange:(String)->Unit) {
    Column {
        Text(label,color=Muted,fontSize=11.sp)
        OutlinedTextField(value,onChange,singleLine=true,modifier=Modifier.fillMaxWidth(),colors=OutlinedTextFieldDefaults.colors(focusedTextColor=White,unfocusedTextColor=White,focusedBorderColor=Accent,unfocusedBorderColor=Edge))
    }
}
private fun initials(value:String):String {
    val parts=value.trim().split(" ").filter{it.isNotBlank()}
    return when { parts.isEmpty() -> "O"; parts.size==1 -> parts[0].take(1).uppercase(); else -> parts.take(2).joinToString(""){it.take(1).uppercase()} }
}
