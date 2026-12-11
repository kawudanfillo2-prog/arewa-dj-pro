package com.arewadjpro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

private val bg=Color(0xFF05070D); private val panel=Color(0xFF111925)
private val blue=Color(0xFF00A8FF); private val red=Color(0xFFFF1744)
private val white=Color(0xFFF3F6FC); private val muted=Color(0xFF9AA8BA)

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
  window.statusBarColor=android.graphics.Color.BLACK; window.navigationBarColor=android.graphics.Color.BLACK
  setContent { Studio() }
 }
}

@Composable private fun Studio(){
 var playingA by remember { mutableStateOf(false) }; var playingB by remember { mutableStateOf(false) }
 var sync by remember { mutableStateOf(false) }; var selected by remember { mutableStateOf("EQ") }
 var library by remember { mutableStateOf("Music Library") }
 Column(Modifier.fillMaxSize().background(bg).padding(5.dp), verticalArrangement=Arrangement.spacedBy(4.dp)){
  Row(Modifier.fillMaxWidth().height(35.dp).background(Color(0xFF090D16),RoundedCornerShape(5.dp)).padding(horizontal=9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
   Text("☰   🎧  Arewa DJ Pro",color=white,fontSize=17.sp,fontWeight=FontWeight.ExtraBold)
   Text("●  Professional DJ Studio",color=Color(0xFF40E879),fontSize=11.sp)
   Text("10:24     🔴 REC     ⚙     ᛒ     ⛶",color=white,fontSize=12.sp,fontWeight=FontWeight.Bold)
  }
  Row(Modifier.fillMaxWidth().height(31.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)){ Wave(blue,Modifier.weight(1f)); Wave(red,Modifier.weight(1f)) }
  Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
   Deck("DECK A","Auta MG Boy","Kece Ta Fari","140.0",blue,playingA,{playingA=!playingA},Modifier.weight(1f))
   Mixer(selected,{selected=it},Modifier.width(166.dp).fillMaxHeight())
   Deck("DECK B","Isah Ayagi","Nayi Gamo","140.0",red,playingB,{playingB=!playingB},Modifier.weight(1f))
  }
  Row(Modifier.fillMaxWidth().height(47.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
   Tile("EFFECTS\nEcho  Reverb  Filter",Modifier.weight(1.05f))
   Tile("SAMPLER\nSiren  Horn  Clap  Laugh",Modifier.weight(1.15f))
   Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(if(sync) Color(0xFF07558A) else Color(0xFF06233B)).border(1.dp,blue,RoundedCornerShape(6.dp)).clickable{sync=!sync},contentAlignment=Alignment.Center){Text(if(sync)"✓ SYNC ON" else "⇄  AUTO SYNC",color=white,fontSize=12.sp,fontWeight=FontWeight.Bold)}
   Tile("KEY LOCK\n🔒",Modifier.weight(.8f)); Tile("PITCH\n−   ━●━   +",Modifier.weight(1f))
  }
  Row(Modifier.weight(.65f).fillMaxWidth().background(Color(0xFF0B101A),RoundedCornerShape(6.dp)).padding(5.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)){
   Column(Modifier.width(92.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){ listOf("Music Library","Playlists","Folders","SD Card","Bluetooth","Settings").forEach{ val active=library==it; Text(it,color=if(active)blue else white,fontSize=10.sp,fontWeight=if(active)FontWeight.Bold else FontWeight.Normal,modifier=Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(if(active)Color(0xFF082D56) else Color.Transparent).clickable{library=it}.padding(4.dp)) } }
   Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
    Text("♫   Title                                      Artist                         BPM       Duration      Genre",color=white,fontSize=10.sp,fontWeight=FontWeight.Bold)
    listOf("Kece Ta Fari                         Auta MG Boy              140       05:45          Hausa","Nayi Gamo                           Isah Ayagi                  140       05:20          Hausa","Mai Son Zuciya                   Fadar Bege                138       05:12          Hausa","Dare Daya                            Kawu Dan Sarki          135       04:50          Hausa","Chakwai                               Auta MG Boy              142       05:30          Hausa").forEachIndexed{i,s->Text(s,color=if(i==0)white else muted,fontSize=9.sp,modifier=Modifier.fillMaxWidth().background(if(i==0)Color(0xFF0759B8) else Color(0xFF111925),RoundedCornerShape(2.dp)).padding(3.dp))}
   }
   Box(Modifier.width(112.dp).fillMaxHeight().background(Color(0xFF310743),RoundedCornerShape(5.dp)),contentAlignment=Alignment.Center){Text("👑\nAREWA DJ PRO\nMix • Scratch • Enjoy",color=Color(0xFFFFD45A),fontSize=12.sp,fontWeight=FontWeight.ExtraBold)}
  }
 }
}
@Composable private fun Wave(accent:Color,modifier:Modifier){ Row(modifier.fillMaxHeight().background(Color(0xFF07101C),RoundedCornerShape(4.dp)).padding(horizontal=3.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(2.dp)){repeat(80){i->val h=listOf(7,15,22,11,26,17,9,23,13,19,8,27)[i%12];Box(Modifier.width(2.dp).height(h.dp).background(accent,RoundedCornerShape(2.dp)))}} }
@Composable private fun Deck(label:String,artist:String,title:String,bpm:String,accent:Color,playing:Boolean,onPlay:()->Unit,modifier:Modifier){
 Column(modifier.fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(panel).border(1.dp,accent,RoundedCornerShape(7.dp)).padding(6.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text(label,color=accent,fontSize=9.sp,fontWeight=FontWeight.Bold);Text(artist,color=white,fontSize=13.sp,fontWeight=FontWeight.Bold);Text(title,color=accent,fontSize=12.sp,fontWeight=FontWeight.Bold)};Column(horizontalAlignment=Alignment.End){Text(bpm,color=accent,fontSize=21.sp,fontWeight=FontWeight.ExtraBold);Text("BPM",color=white,fontSize=9.sp)}}
  Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
   Column(Modifier.weight(.34f),verticalArrangement=Arrangement.spacedBy(4.dp)){Text("HOT CUE",color=white,fontSize=9.sp,fontWeight=FontWeight.Bold);repeat(2){r->Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){repeat(2){c->Small("${r*2+c+1}",accent,Modifier.weight(1f))}}};Spacer(Modifier.height(3.dp));Text("LOOP",color=white,fontSize=9.sp);Small("◀       ▶",accent);Small("IN      OUT",accent);Text("BEAT JUMP",color=white,fontSize=9.sp);Small("◀◀     ▶▶",accent)}
   Box(Modifier.weight(.66f).fillMaxHeight(),contentAlignment=Alignment.Center){Box(Modifier.fillMaxHeight(.95f).aspectRatio(1f).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFF30343D),Color(0xFF05070B),Color.Black))).border(6.dp,accent,CircleShape),contentAlignment=Alignment.Center){Text("🎧\nDJ",color=accent,fontSize=22.sp,fontWeight=FontWeight.ExtraBold)}}
  }
  Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){Small("CUE",accent,Modifier.weight(1f));Box(Modifier.weight(1f).height(27.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF07111E)).border(1.dp,accent,RoundedCornerShape(4.dp)).clickable{onPlay()},contentAlignment=Alignment.Center){Text(if(playing)"Ⅱ" else "▶",color=accent,fontSize=16.sp,fontWeight=FontWeight.Bold)}}
 }
}
@Composable private fun Mixer(selected:String,onSelect:(String)->Unit,modifier:Modifier){
 Column(modifier.clip(RoundedCornerShape(7.dp)).background(Color(0xFF151C29)).border(1.dp,Color(0xFF39465B),RoundedCornerShape(7.dp)).padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
  Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){listOf("EQ","MIXER","FX").forEach{Text(it,color=if(selected==it)white else muted,fontSize=10.sp,fontWeight=FontWeight.Bold,modifier=Modifier.clip(RoundedCornerShape(4.dp)).background(if(selected==it)Color(0xFF0759B8) else Color(0xFF263449)).clickable{onSelect(it)}.padding(horizontal=7.dp,vertical=7.dp))}}
  Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){Column(verticalArrangement=Arrangement.SpaceEvenly){listOf("HI","MID","LOW").forEach{Text("◉\n$it",color=white,fontSize=10.sp)}};Text("▮\n▮\n▮\n▮\n▮\n▮\n▮",color=Color(0xFF30E879),fontSize=14.sp,lineHeight=13.sp);Text("▮\n▮\n▮\n▮\n▮\n▮\n▮",color=Color(0xFFFFC247),fontSize=14.sp,lineHeight=13.sp);Column(verticalArrangement=Arrangement.SpaceEvenly){listOf("HI","MID","LOW").forEach{Text("◉\n$it",color=white,fontSize=10.sp)}}}
  Text("◀  ━━━━━●━━━━━  ▶",color=white,fontSize=12.sp,fontWeight=FontWeight.Bold)
 }
}
@Composable private fun Small(t:String,c:Color,m:Modifier=Modifier){Box(m.height(25.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF080D15)).border(1.dp,c,RoundedCornerShape(4.dp)),contentAlignment=Alignment.Center){Text(t,color=white,fontSize=10.sp,fontWeight=FontWeight.Bold)}}
@Composable private fun Tile(t:String,m:Modifier){Box(m.fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(panel).border(1.dp,Color(0xFF344257),RoundedCornerShape(6.dp)).padding(4.dp),contentAlignment=Alignment.Center){Text(t,color=white,fontSize=10.sp,fontWeight=FontWeight.Bold)}}
