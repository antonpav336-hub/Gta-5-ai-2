package com.obsidian.messenger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

private val Bg = Color(0xFF101113)
private val Panel = Color(0xFF191B1F)
private val Raised = Color(0xFF25282D)
private val Silver = Color(0xFFC9CDD3)
private val Muted = Color(0xFF858B94)
private val White = Color(0xFFF4F5F6)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(16,17,19)
        window.navigationBarColor = android.graphics.Color.rgb(25,27,31)
        setContent { ObsidianApp() }
    }
}

private data class Chat(val id: Int, val name: String, val preview: String, val time: String, val initials: String, val unread: Int = 0, val online: Boolean = false)
private data class Msg(val text: String, val mine: Boolean, val time: String)

@Composable
private fun ObsidianApp() {
    var tab by remember { mutableStateOf("Chats") }
    var selected by remember { mutableStateOf<Chat?>(null) }
    var query by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    val chats = remember { mutableStateListOf(
        Chat(1,"Alex Morgan","Sent you the photos","12:42","AM",2,true),
        Chat(2,"Design circle","Mila: this version feels right","11:18","DC",4),
        Chat(3,"Daniel","Voice message · 0:18","Yesterday","D",0,true),
        Chat(4,"Product team","You: approved. Let's ship it.","Yesterday","PT"),
        Chat(5,"Sofia Laurent","See you soon","Mon","SL")
    ) }
    val threads = remember { mutableStateMapOf<Int, MutableList<Msg>>() }
    if (selected != null) {
        val chat = selected!!
        val messages = threads.getOrPut(chat.id) { mutableStateListOf(Msg("Hey! How's your day going?",false,"12:38"), Msg(chat.preview,false,chat.time)) }
        Column(Modifier.fillMaxSize().background(Bg)) {
            Row(Modifier.fillMaxWidth().background(Panel).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selected = null }) { Icon(Icons.Default.ArrowBack,null,tint=Silver) }
                Avatar(chat.initials, Modifier.size(40.dp), chat.online)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(chat.name,color=White,fontWeight=FontWeight.SemiBold)
                    Text(if(chat.online) "online" else "last seen recently",color=Muted,fontSize=11.sp)
                }
                IconButton(onClick={}) { Icon(Icons.Default.Call,null,tint=Silver) }
                IconButton(onClick={}) { Icon(Icons.Default.MoreVert,null,tint=Silver) }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("TODAY",Modifier.align(Alignment.CenterHorizontally).padding(12.dp),color=Muted,fontSize=10.sp,letterSpacing=2.sp)
                messages.forEach { msg ->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=if(msg.mine) Arrangement.End else Arrangement.Start) {
                        Column(Modifier.widthIn(max=290.dp).clip(RoundedCornerShape(18.dp)).background(if(msg.mine) Raised else Panel).padding(horizontal=14.dp,vertical=10.dp)) {
                            Text(msg.text,color=White,fontSize=14.sp,lineHeight=20.sp)
                            Text(msg.time,color=Muted,fontSize=10.sp,modifier=Modifier.align(Alignment.End).padding(top=5.dp))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().background(Panel).padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick={}) { Icon(Icons.Default.Add,null,tint=Muted) }
                BasicTextField(draft,{draft=it},Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Raised).padding(horizontal=15.dp,vertical=13.dp),textStyle=androidx.compose.ui.text.TextStyle(color=White,fontSize=14.sp),decorationBox={ inner -> if(draft.isEmpty()) Text("Message",color=Muted); inner() })
                Spacer(Modifier.width(8.dp))
                IconButton(onClick={ if(draft.isNotBlank()){messages.add(Msg(draft.trim(),true,"Now"));draft=""} },modifier=Modifier.clip(CircleShape).background(Silver)) { Icon(Icons.Default.ArrowUpward,null,tint=Bg) }
            }
        }
    } else {
        Scaffold(containerColor=Bg,bottomBar={
            NavigationBar(containerColor=Panel) {
                listOf("Chats" to Icons.Default.ChatBubble,"Calls" to Icons.Default.Call,"Spaces" to Icons.Default.Groups,"Profile" to Icons.Default.Person).forEach { (name,icon) ->
                    NavigationBarItem(selected=tab==name,onClick={tab=name},icon={Icon(icon,null)},label={Text(name,fontSize=10.sp)},colors=NavigationBarItemDefaults.colors(selectedIconColor=Bg,selectedTextColor=White,indicatorColor=Silver,unselectedIconColor=Muted,unselectedTextColor=Muted))
                }
            }
        }) { pad ->
            Column(Modifier.fillMaxSize().padding(pad).background(Bg)) {
                when(tab) {
                    "Chats" -> {
                        Column(Modifier.padding(horizontal=22.dp)) {
                            Spacer(Modifier.height(20.dp))
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("OBSIDIAN",color=Muted,fontSize=10.sp,letterSpacing=3.sp,fontWeight=FontWeight.SemiBold)
                                    Text("Messages",color=White,fontSize=30.sp,fontWeight=FontWeight.SemiBold)
                                }
                                IconButton(onClick={tab="Profile"}) { Icon(Icons.Default.AccountCircle,null,tint=Silver,modifier=Modifier.size(28.dp)) }
                                IconButton(onClick={}) { Icon(Icons.Default.Edit,null,tint=Silver) }
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                                Icon(Icons.Default.Search,null,tint=Muted)
                                Spacer(Modifier.width(10.dp))
                                BasicTextField(query,{query=it},Modifier.weight(1f),singleLine=true,textStyle=androidx.compose.ui.text.TextStyle(color=White,fontSize=14.sp),decorationBox={inner -> if(query.isEmpty()) Text("Search messages or people",color=Muted,fontSize=14.sp);inner()})
                            }
                            Spacer(Modifier.height(22.dp))
                            Text("RECENT",color=Muted,fontSize=10.sp,letterSpacing=2.sp,fontWeight=FontWeight.Bold)
                        }
                        LazyColumn(contentPadding=PaddingValues(horizontal=16.dp,vertical=8.dp)) {
                            items(chats.filter { it.name.contains(query,true)||it.preview.contains(query,true) }) { chat ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable{selected=chat}.padding(horizontal=7.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                                    Avatar(chat.initials,Modifier.size(52.dp),chat.online)
                                    Spacer(Modifier.width(13.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(chat.name,color=White,fontSize=15.sp,fontWeight=FontWeight.SemiBold)
                                        Spacer(Modifier.height(4.dp))
                                        Text(chat.preview,color=Muted,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    }
                                    Column(horizontalAlignment=Alignment.End) {
                                        Text(chat.time,color=Muted,fontSize=11.sp)
                                        if(chat.unread>0) { Spacer(Modifier.height(7.dp)); Box(Modifier.clip(CircleShape).background(Silver).defaultMinSize(minWidth=20.dp,minHeight=20.dp),contentAlignment=Alignment.Center){Text(chat.unread.toString(),color=Bg,fontSize=10.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(horizontal=5.dp))} }
                                    }
                                }
                            }
                        }
                    }
                    "Calls" -> Placeholder("Calls","Your private conversations, all in one place.",Icons.Default.Call)
                    "Spaces" -> Placeholder("Spaces","Groups and communities will live here.",Icons.Default.Groups)
                    else -> Profile()
                }
            }
        }
    }
}

@Composable private fun Avatar(label:String,modifier:Modifier=Modifier.size(48.dp),online:Boolean=false) {
    Box(modifier.clip(CircleShape).background(Raised),contentAlignment=Alignment.Center) {
        Text(label,color=Silver,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
        if(online) Box(Modifier.align(Alignment.BottomEnd).padding(2.dp).size(10.dp).clip(CircleShape).background(Color(0xFFB7C6B9)).border(2.dp,Bg,CircleShape))
    }
}
@Composable private fun Placeholder(title:String,subtitle:String,icon:androidx.compose.ui.graphics.vector.ImageVector) {
    Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp).clip(RoundedCornerShape(24.dp)).background(Panel),contentAlignment=Alignment.Center){Icon(icon,null,tint=Silver,modifier=Modifier.size(30.dp))}
        Spacer(Modifier.height(20.dp));Text(title,color=White,fontSize=25.sp,fontWeight=FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp));Text(subtitle,color=Muted,fontSize=14.sp)
    }
}
@Composable private fun Profile() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp)) {
        Spacer(Modifier.height(18.dp));Text("YOUR SPACE",color=Muted,fontSize=10.sp,letterSpacing=3.sp);Text("Profile",color=White,fontSize=30.sp,fontWeight=FontWeight.SemiBold)
        Spacer(Modifier.height(26.dp));Row(verticalAlignment=Alignment.CenterVertically) {
            Avatar("Y",Modifier.size(68.dp));Spacer(Modifier.width(15.dp))
            Column { Text("Your name",color=White,fontSize=18.sp,fontWeight=FontWeight.SemiBold);Text("@yourhandle",color=Muted,fontSize=13.sp);Text("OBSIDIAN ID · 0000 0000",color=Muted,fontSize=10.sp) }
        }
        Spacer(Modifier.height(28.dp));Text("PREFERENCES",color=Muted,fontSize=10.sp,letterSpacing=2.sp)
        listOf(Icons.Default.Palette to ("Appearance" to "Graphite · Silver"),Icons.Default.Notifications to ("Notifications" to "Messages, calls and security"),Icons.Default.Lock to ("Privacy & security" to "Sessions, passcode and controls"),Icons.Default.Devices to ("Devices" to "Manage connected devices"),Icons.Default.Info to ("About Obsidian" to "Version 0.1.0 · Preview")).forEach { (icon,pair) ->
            Row(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Panel),contentAlignment=Alignment.Center){Icon(icon,null,tint=Silver)}
                Spacer(Modifier.width(13.dp));Column(Modifier.weight(1f)){Text(pair.first,color=White,fontSize=14.sp,fontWeight=FontWeight.Medium);Text(pair.second,color=Muted,fontSize=11.sp)}
                Icon(Icons.Default.ChevronRight,null,tint=Muted)
            }
        }
    }
}