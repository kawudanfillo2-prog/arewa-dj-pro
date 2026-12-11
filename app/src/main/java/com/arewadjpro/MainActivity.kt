package com.arewadjpro

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import com.arewadjpro.audio.DualDeckAudioEngine
import kotlinx.coroutines.delay

private val bg=Color(0xFF05070D); private val panel=Color(0xFF111925)
private val blue=Color(0xFF00A8FF); private val red=Color(0xFFFF1744)
private val white=Color(0xFFF3F6FC); private val muted=Color(0xFF9AA8BA)

private data class AudioTrack(val uri:Uri,val name:String)

class MainActivity:ComponentActivity(){
 private lateinit var engine:DualDeckAudioEngine
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
  window.statusBarColor=android.graphics.Color.BLACK; window.navigationBarColor=android.graphics.Color.BLACK
  engine=DualDeckAudioEngine(this)
  setContent { Studio(engine) }
 }
 override fun onDestroy(){ if(::engine.isInitialized) engine.release(); super.onDestroy() }
}

@Composable private fun Studio(engine:DualDeckAudioEngine){
 val context= LocalContext.current
 var tracks by remember { mutableStateOf(loadSavedTracks(context)) }
 LaunchedEffect(tracks) { saveTracks(context, tracks) }
 var trackA by remember { mutableStateOf<AudioTrack?>(null) }
 var trackB by remember { mutableStateOf<AudioTrack?>(null) }
 var playingA by remember { mutableStateOf(false) }; var playingB by remember { mutableStateOf(false) }
 var sync by remember { mutableStateOf(false) }; var selected by remember { mutableStateOf("EQ") }
 var library by remember { mutableStateOf("Music Library") }
 var bpmA by remember { mutableFloatStateOf(120f) }; var bpmB by remember { mutableFloatStateOf(120f) }
 var positionA by remember { mutableLongStateOf(0L) }; var positionB by remember { mutableLongStateOf(0L) }
 var durationA by remember { mutableLongStateOf(0L) }; var durationB by remember { mutableLongStateOf(0L) }
 var crossfader by remember { mutableFloatStateOf(.5f) }
 var message by remember { mutableStateOf("") }
 val picker= rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){ uris->
  uris.forEach { uri->
   runCatching { context.contentResolver.takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
   val name=queryDisplayName(context,uri)
   if(tracks.none{it.uri==uri}) tracks=tracks+AudioTrack(uri,name)
  }
  if(uris.isNotEmpty()) message="${uris.size} file(s) added to Music Library"
 }
 LaunchedEffect(engine){
  engine.setCrossfader(crossfader)
  while(true){
   positionA=engine.deckA.currentPosition.coerceAtLeast(0L); positionB=engine.deckB.currentPosition.coerceAtLeast(0L)
   durationA=engine.deckA.duration.takeIf{it>0L}?:0L; durationB=engine.deckB.duration.takeIf{it>0L}?:0L
   playingA=engine.deckA.isPlaying; playingB=engine.deckB.isPlaying
   delay(250)
  }
 }
 fun load(deck:DualDeckAudioEngine.Deck,track:AudioTrack){
  engine.load(deck,track.uri)
  if(deck==DualDeckAudioEngine.Deck.A){trackA=track;positionA=0L;bpmA=120f}
  else {trackB=track;positionB=0L;bpmB=120f}
  sync=false; engine.disableSync()
  message="Loaded ${track.name} to Deck ${deck.name}"
 }
 Column(Modifier.fillMaxSize().background(bg).padding(5.dp), verticalArrangement=Arrangement.spacedBy(4.dp)){
  Row(Modifier.fillMaxWidth().height(35.dp).background(Color(0xFF090D16),RoundedCornerShape(5.dp)).padding(horizontal=9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
   Text("☰   🎧  Arewa DJ Pro",color=white,fontSize=17.sp,fontWeight=FontWeight.ExtraBold)
   Text("●  Professional DJ Studio",color=Color(0xFF40E879),fontSize=11.sp)
   Text("🔴 REC     ⚙     ᛒ     ⛶",color=white,fontSize=12.sp,fontWeight=FontWeight.Bold)
  }
  Row(Modifier.fillMaxWidth().height(31.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)){ Wave(blue,Modifier.weight(1f)); Wave(red,Modifier.weight(1f)) }
  Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
   Deck(DualDeckAudioEngine.Deck.A,engine,"DECK A",trackA?.name?:"Load a track",bpmA,blue,playingA,{if(trackA!=null){if(playingA)engine.pause(DualDeckAudioEngine.Deck.A) else engine.play(DualDeckAudioEngine.Deck.A)}else picker.launch(arrayOf("audio/*"))},positionA,durationA,{bpmA=it;engine.setBeatGrid(DualDeckAudioEngine.Deck.A,DualDeckAudioEngine.BeatGrid(it.toDouble()))},Modifier.weight(1f))
   Mixer(selected,{selected=it},crossfader,{crossfader=it;engine.setCrossfader(it)},engine,Modifier.width(166.dp).fillMaxHeight())
   Deck(DualDeckAudioEngine.Deck.B,engine,"DECK B",trackB?.name?:"Load a track",bpmB,red,playingB,{if(trackB!=null){if(playingB)engine.pause(DualDeckAudioEngine.Deck.B) else engine.play(DualDeckAudioEngine.Deck.B)}else picker.launch(arrayOf("audio/*"))},positionB,durationB,{bpmB=it;engine.setBeatGrid(DualDeckAudioEngine.Deck.B,DualDeckAudioEngine.BeatGrid(it.toDouble()))},Modifier.weight(1f))
  }
  Row(Modifier.fillMaxWidth().height(47.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
   Tile("EFFECTS\nEcho  Reverb  Filter",Modifier.weight(1.05f))
   Tile("SAMPLER\nSiren  Horn  Clap  Laugh",Modifier.weight(1.15f))
   Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(if(sync) Color(0xFF07558A) else Color(0xFF06233B)).border(1.dp,blue,RoundedCornerShape(6.dp)).clickable{
    if(trackA==null||trackB==null){message="Load tracks into both decks first"}
    else {engine.setBeatGrid(DualDeckAudioEngine.Deck.A,DualDeckAudioEngine.BeatGrid(bpmA.toDouble()));engine.setBeatGrid(DualDeckAudioEngine.Deck.B,DualDeckAudioEngine.BeatGrid(bpmB.toDouble()));engine.setMaster(DualDeckAudioEngine.Deck.A);sync=engine.enableSync(!sync);message=if(sync)"Beat sync enabled (Deck A master)" else "Sync disabled"}
   },contentAlignment=Alignment.Center){Text(if(sync)"✓ SYNC ON" else "⇄  AUTO SYNC",color=white,fontSize=12.sp,fontWeight=FontWeight.Bold)}
   Tile("KEY LOCK\n🔒",Modifier.weight(.8f)); Tile("PITCH\n−   ━●━   +",Modifier.weight(1f))
  }
  Row(Modifier.weight(.72f).fillMaxWidth().background(Color(0xFF0B101A),RoundedCornerShape(6.dp)).padding(5.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)){
   Column(Modifier.width(92.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
    listOf("Music Library","Playlists","Folders","SD Card","Bluetooth","Settings").forEach{ val active=library==it; Text(it,color=if(active)blue else white,fontSize=10.sp,fontWeight=if(active)FontWeight.Bold else FontWeight.Normal,modifier=Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(if(active)Color(0xFF082D56) else Color.Transparent).clickable{library=it}.padding(4.dp)) }
    Text("+ ADD MUSIC",color=Color(0xFF4CDAFF),fontSize=10.sp,fontWeight=FontWeight.Bold,modifier=Modifier.clickable{picker.launch(arrayOf("audio/*"))}.padding(4.dp))
   }
   Column(Modifier.weight(1f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(2.dp)){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("♫   Title / file name",color=white,fontSize=10.sp,fontWeight=FontWeight.Bold);Text("ADD",color=muted,fontSize=9.sp)}
    if(tracks.isEmpty()) Box(Modifier.fillMaxSize().clickable{picker.launch(arrayOf("audio/*"))},contentAlignment=Alignment.Center){Text("Tap + ADD MUSIC to import audio files",color=muted,fontSize=11.sp)}
    else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(2.dp)){tracks.forEachIndexed{i,t->Row(Modifier.fillMaxWidth().background(if(i==0)Color(0xFF0759B8) else Color(0xFF111925),RoundedCornerShape(2.dp)).padding(horizontal=5.dp,vertical=3.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
     Text("♫",color=if(i==0)white else blue,fontSize=11.sp)
     Text(t.name,color=if(i==0)white else muted,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
     Text("A",color=white,fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.background(Color(0xFF0759B8),RoundedCornerShape(3.dp)).clickable{load(DualDeckAudioEngine.Deck.A,t)}.padding(horizontal=9.dp,vertical=4.dp))
     Text("B",color=white,fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.background(Color(0xFF9B1230),RoundedCornerShape(3.dp)).clickable{load(DualDeckAudioEngine.Deck.B,t)}.padding(horizontal=9.dp,vertical=4.dp))
    }}}
   }
   Box(Modifier.width(112.dp).fillMaxHeight().background(Color(0xFF310743),RoundedCornerShape(5.dp)),contentAlignment=Alignment.Center){Text("👑\nAREWA DJ PRO\nMix • Scratch • Enjoy",color=Color(0xFFFFD45A),fontSize=12.sp,fontWeight=FontWeight.ExtraBold)}
  }
  if(message.isNotBlank()) Text(message,color=Color(0xFF74D7FF),fontSize=9.sp,maxLines=1)
 }
}


private fun loadSavedTracks(context:Context):List<AudioTrack>{
 val prefs=context.getSharedPreferences("arewa_dj_library",Context.MODE_PRIVATE)
 return prefs.getStringSet("tracks", emptySet()).orEmpty().mapNotNull{entry->
  val split=entry.split("|",limit=2)
  if(split.size!=2) null else runCatching{AudioTrack(Uri.parse(split[0]),split[1])}.getOrNull()
 }
}
private fun saveTracks(context:Context,tracks:List<AudioTrack>){
 val values=tracks.map{"${it.uri}|"+it.name}.toSet()
 context.getSharedPreferences("arewa_dj_library",Context.MODE_PRIVATE).edit().putStringSet("tracks",values).apply()
}

private fun queryDisplayName(context:Context,uri:Uri):String{
 var name=uri.lastPathSegment?: "Audio track"
 context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{c->if(c.moveToFirst())name=c.getString(0)?:name}
 return name
}

@Composable private fun Wave(accent:Color,modifier:Modifier){Row(modifier.fillMaxHeight().background(Color(0xFF07101C),RoundedCornerShape(4.dp)).padding(horizontal=3.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(2.dp)){repeat(80){i->val h=listOf(7,15,22,11,26,17,9,23,13,19,8,27)[i%12];Box(Modifier.width(2.dp).height(h.dp).background(accent,RoundedCornerShape(2.dp)))}}}

@Composable private fun Deck(deck:DualDeckAudioEngine.Deck,engine:DualDeckAudioEngine,label:String,title:String,bpm:Float,accent:Color,playing:Boolean,onPlay:()->Unit,position:Long,duration:Long,onBpm:(Float)->Unit,modifier:Modifier){
 var pitch by remember(deck) { mutableFloatStateOf(0f) }; var keyLock by remember(deck) { mutableStateOf(false) }
 Column(modifier.fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(panel).border(1.dp,accent,RoundedCornerShape(7.dp)).padding(6.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text(label,color=accent,fontSize=9.sp,fontWeight=FontWeight.Bold);Text(title,color=white,fontSize=12.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)}
   Column(horizontalAlignment=Alignment.End){Text(String.format("%.1f",bpm),color=accent,fontSize=21.sp,fontWeight=FontWeight.ExtraBold);Text("BPM",color=white,fontSize=9.sp)}
  }
  Slider(value=bpm,onValueChange=onBpm,valueRange=60f..200f,modifier=Modifier.fillMaxWidth().height(19.dp),colors=SliderDefaults.colors(thumbColor=accent,activeTrackColor=accent,inactiveTrackColor=Color.DarkGray))
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
   Text("PITCH",color=muted,fontSize=8.sp)
   Slider(value=pitch,onValueChange={pitch=it;engine.setPitch(deck,it)},valueRange=-8f..8f,modifier=Modifier.weight(1f).height(19.dp),colors=SliderDefaults.colors(thumbColor=accent,activeTrackColor=accent))
   Text("%+.0f".format(pitch),color=white,fontSize=8.sp)
   Text(if(keyLock)"KEY LOCK ON" else "KEY LOCK",color=if(keyLock)Color(0xFF40E879) else white,fontSize=8.sp,fontWeight=FontWeight.Bold,modifier=Modifier.clip(RoundedCornerShape(3.dp)).background(Color(0xFF101D2B)).clickable{keyLock=!keyLock;engine.setKeyLock(deck,keyLock)}.padding(4.dp))
  }
  Text("${formatTime(position)} / ${formatTime(duration)}",color=white,fontSize=9.sp)
  LinearProgressIndicator(progress={if(duration>0)(position.toFloat()/duration).coerceIn(0f,1f) else 0f},modifier=Modifier.fillMaxWidth().height(4.dp),color=accent,trackColor=Color(0xFF273244))
  Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
   Column(Modifier.weight(.34f),verticalArrangement=Arrangement.spacedBy(3.dp)){
    Text("HOT CUE",color=white,fontSize=9.sp,fontWeight=FontWeight.Bold)
    repeat(2){r->Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){repeat(2){col->val slot=r*2+col+1;Small("$slot",accent,Modifier.weight(1f)){engine.tapHotCue(deck,slot)}}}}
    Text("LOOP",color=white,fontSize=9.sp)
    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)){Small("IN",accent,Modifier.weight(1f)){engine.setLoopIn(deck)};Small("OUT",accent,Modifier.weight(1f)){engine.setLoopOut(deck)}}
    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)){Small("LOOP",accent,Modifier.weight(1f)){engine.toggleLoop(deck)};Small("CLR",accent,Modifier.weight(1f)){engine.clearLoop(deck)}}
    Text("BEAT JUMP",color=white,fontSize=8.sp)
    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)){Small("−",accent,Modifier.weight(1f)){engine.seekRelative(deck,-500L)};Small("+",accent,Modifier.weight(1f)){engine.seekRelative(deck,500L)}}
   }
   Box(Modifier.weight(.66f).fillMaxHeight(),contentAlignment=Alignment.Center){Box(Modifier.fillMaxHeight(.95f).aspectRatio(1f).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFF30343D),Color(0xFF05070B),Color.Black))).border(6.dp,accent,CircleShape),contentAlignment=Alignment.Center){Text("🎧\nDJ",color=accent,fontSize=22.sp,fontWeight=FontWeight.ExtraBold)}}
  }
  Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){Small("CUE",accent,Modifier.weight(1f)){engine.returnToCue(deck)};Box(Modifier.weight(1f).height(27.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF07111E)).border(1.dp,accent,RoundedCornerShape(4.dp)).clickable{onPlay()},contentAlignment=Alignment.Center){Text(if(playing)"Ⅱ" else "▶",color=accent,fontSize=16.sp,fontWeight=FontWeight.Bold)}}
 }
}
private fun formatTime(ms:Long):String{val s=(ms.coerceAtLeast(0L)/1000).toInt();return "%02d:%02d".format(s/60,s%60)}

@Composable private fun Mixer(selected:String,onSelect:(String)->Unit,crossfader:Float,onCrossfader:(Float)->Unit,engine:DualDeckAudioEngine,modifier:Modifier){
 var hiA by remember { mutableFloatStateOf(0f) }; var midA by remember { mutableFloatStateOf(0f) }; var lowA by remember { mutableFloatStateOf(0f) }
 var hiB by remember { mutableFloatStateOf(0f) }; var midB by remember { mutableFloatStateOf(0f) }; var lowB by remember { mutableFloatStateOf(0f) }
 var bass by remember { mutableStateOf(false) }; var wide by remember { mutableStateOf(false) }
 Column(modifier.clip(RoundedCornerShape(7.dp)).background(Color(0xFF151C29)).border(1.dp,Color(0xFF39465B),RoundedCornerShape(7.dp)).padding(5.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)){
  Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){listOf("EQ","MIXER","FX").forEach{Text(it,color=if(selected==it)white else muted,fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.clip(RoundedCornerShape(4.dp)).background(if(selected==it)Color(0xFF0759B8) else Color(0xFF263449)).clickable{onSelect(it)}.padding(horizontal=6.dp,vertical=6.dp))}}
  when(selected){
   "EQ" -> {
    Text("DECK A",color=blue,fontSize=8.sp,fontWeight=FontWeight.Bold)
    EqControl("HI",hiA,blue){v->hiA=v;engine.setEq(DualDeckAudioEngine.Deck.A,0,v)}
    EqControl("MID",midA,blue){v->midA=v;engine.setEq(DualDeckAudioEngine.Deck.A,1,v)}
    EqControl("LOW",lowA,blue){v->lowA=v;engine.setEq(DualDeckAudioEngine.Deck.A,2,v)}
    Divider(color=Color(0xFF46536A))
    Text("DECK B",color=red,fontSize=8.sp,fontWeight=FontWeight.Bold)
    EqControl("HI",hiB,red){v->hiB=v;engine.setEq(DualDeckAudioEngine.Deck.B,0,v)}
    EqControl("MID",midB,red){v->midB=v;engine.setEq(DualDeckAudioEngine.Deck.B,1,v)}
    EqControl("LOW",lowB,red){v->lowB=v;engine.setEq(DualDeckAudioEngine.Deck.B,2,v)}
   }
   "MIXER" -> {
    Text("MASTER MIX",color=white,fontSize=9.sp,fontWeight=FontWeight.Bold)
    Text("A  ▮ ▮ ▮ ▮     ▮ ▮ ▮ ▮  B",color=Color(0xFF38E879),fontSize=9.sp)
    Spacer(Modifier.weight(1f))
    Text("CROSSFADER",color=white,fontSize=8.sp,fontWeight=FontWeight.Bold)
    Slider(value=crossfader,onValueChange=onCrossfader,colors=SliderDefaults.colors(thumbColor=white,activeTrackColor=blue,inactiveTrackColor=red))
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){Text("A",color=blue,fontSize=10.sp);Text("◀",color=white,fontSize=10.sp);Text("▶",color=white,fontSize=10.sp);Text("B",color=red,fontSize=10.sp)}
   }
   else -> {
    Text("AUDIO FX",color=white,fontSize=9.sp,fontWeight=FontWeight.Bold)
    listOf("BASS BOOST","STEREO WIDE").forEachIndexed{i,label->
     val active=if(i==0)bass else wide
     Text((if(active)"● " else "○ ")+label,color=if(active)Color(0xFFFFC247) else white,fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color(0xFF0A111D)).clickable{
      if(i==0){bass=!bass;engine.setBassBoost(DualDeckAudioEngine.Deck.A,bass);engine.setBassBoost(DualDeckAudioEngine.Deck.B,bass)}
      else{wide=!wide;engine.setVirtualizer(DualDeckAudioEngine.Deck.A,wide);engine.setVirtualizer(DualDeckAudioEngine.Deck.B,wide)}
     }.padding(7.dp))
    }
    Text("FX are device audio effects",color=muted,fontSize=7.sp)
   }
  }
  if(selected!="MIXER"){Spacer(Modifier.weight(1f));Text("CROSS FADER",color=white,fontSize=8.sp);Slider(value=crossfader,onValueChange=onCrossfader,modifier=Modifier.height(23.dp),colors=SliderDefaults.colors(thumbColor=white,activeTrackColor=blue,inactiveTrackColor=red))}
 }
}
@Composable private fun EqControl(label:String,value:Float,accent:Color,onChange:(Float)->Unit){
 Row(verticalAlignment=Alignment.CenterVertically){
  Text(label,color=white,fontSize=8.sp,modifier=Modifier.width(27.dp))
  Slider(value=value,onValueChange=onChange,valueRange=-12f..12f,modifier=Modifier.weight(1f).height(19.dp),colors=SliderDefaults.colors(thumbColor=accent,activeTrackColor=accent))
 }
}
@Composable private fun Small(t:String,c:Color,m:Modifier=Modifier,onClick:()->Unit={}){Box(m.height(25.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF080D15)).border(1.dp,c,RoundedCornerShape(4.dp)).clickable{onClick()},contentAlignment=Alignment.Center){Text(t,color=white,fontSize=10.sp,fontWeight=FontWeight.Bold)}}
@Composable private fun Tile(t:String,m:Modifier){Box(m.fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(panel).border(1.dp,Color(0xFF344257),RoundedCornerShape(6.dp)).padding(4.dp),contentAlignment=Alignment.Center){Text(t,color=white,fontSize=10.sp,fontWeight=FontWeight.Bold)}}
