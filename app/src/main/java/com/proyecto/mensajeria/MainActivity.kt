package com.proyecto.mensajeria

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF09131F)
private val Panel = Color(0xFF142536)
private val CardBg = Color(0xFF1B3043)
private val Mint = Color(0xFF55E2BD)
private val Muted = Color(0xFFA9BACB)
private val Txt = Color(0xFFF4F8FC)

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  window.statusBarColor = android.graphics.Color.rgb(9,19,31)
  window.navigationBarColor = android.graphics.Color.rgb(9,19,31)
  setContent { MaterialTheme(colorScheme = darkColorScheme(primary=Mint,onPrimary=Bg,background=Bg,surface=Panel,onSurface=Txt,onBackground=Txt)) { MessengerApp() } }
 }
}
private data class Chat(val name:String,val preview:String,val time:String,val unread:Int=0,val group:Boolean=false)
private data class Msg(val text:String,val mine:Boolean)

@Composable private fun MessengerApp() {
 var logged by remember { mutableStateOf(false) }
 var name by remember { mutableStateOf("Juan") }
 var handle by remember { mutableStateOf("@juan_1985") }
 var mode by remember { mutableStateOf("Usuario privado") }
 var password by remember { mutableStateOf("") }
 var notice by remember { mutableStateOf("") }
 var tab by remember { mutableStateOf("Chats") }
 var opened by remember { mutableStateOf("") }
 var query by remember { mutableStateOf("") }
 var draft by remember { mutableStateOf("") }
 var newContact by remember { mutableStateOf("") }
 var showAdd by remember { mutableStateOf(false) }
 var aiText by remember { mutableStateOf("") }
 val chats= remember { mutableStateListOf(
  Chat("Lucía","¡Luego hablamos! 😊","19:42",2),
  Chat("Familia ❤️","Mamá: Llegamos en 10 minutos","19:18",3,true),
  Chat("Carlos","Te he enviado las fotos","18:56"),
  Chat("Notas personales","Tu espacio privado","Ayer"),
  Chat("Grupo amigos","Pedro: ¿Qué plan para el sábado?","Ayer",0,true)
 ) }
 val contacts=remember { mutableStateListOf("Lucía","Mamá","Papá","Carlos","Pedro","Ana") }
 val conversations=remember { mutableStateMapOf<String,MutableList<Msg>>() }
 val active=conversations.getOrPut(opened){mutableStateListOf()}
 if(!logged) {
  Box(Modifier.fillMaxSize().background(Bg).padding(24.dp),contentAlignment=Alignment.Center) {
   Column(horizontalAlignment=Alignment.CenterHorizontally) {
    Box(Modifier.size(88.dp).background(Mint.copy(alpha=.14f),RoundedCornerShape(26.dp)),contentAlignment=Alignment.Center){Icon(Icons.Default.Forum,null,tint=Mint,modifier=Modifier.size(45.dp))}
    Spacer(Modifier.height(22.dp))
    Text("CAJUMA",color=Mint,fontSize=15.sp,fontWeight=FontWeight.Bold,letterSpacing=3.sp)
    Text("Tu mundo. Tus mensajes.",fontSize=26.sp,fontWeight=FontWeight.Bold,color=Txt)
    Text("Comunicación a tu manera",color=Muted)
    Spacer(Modifier.height(28.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("Teléfono","Correo","Usuario privado").forEach{FilterChip(selected=mode==it,onClick={mode=it},label={Text(it,fontSize=10.sp)})}}
    OutlinedTextField(value=name,onValueChange={name=it},modifier=Modifier.fillMaxWidth(),label={Text("Tu nombre")},singleLine=true)
    OutlinedTextField(value=handle,onValueChange={handle=it},modifier=Modifier.fillMaxWidth(),label={Text(if(mode=="Teléfono")"Teléfono (demo)" else if(mode=="Correo")"Correo (demo)" else "Nombre de usuario")},singleLine=true)
    OutlinedTextField(value=password,onValueChange={password=it},modifier=Modifier.fillMaxWidth(),label={Text("Contraseña de prueba")},singleLine=true)
    Spacer(Modifier.height(16.dp))
    Button(onClick={if(name.isBlank()||handle.isBlank()||password.length<4)notice="Completa los datos y usa 4 caracteres como mínimo." else {logged=true;notice=""}},modifier=Modifier.fillMaxWidth().height(52.dp),colors=ButtonDefaults.buttonColors(containerColor=Mint,contentColor=Bg)){Text("Entrar en mi espacio",fontWeight=FontWeight.Bold)}
    if(notice.isNotBlank())Text(notice,color=Color.Red)
    Spacer(Modifier.height(15.dp))
    Text("PROTOTIPO INTERACTIVO · ACCESO LOCAL",color=Muted,fontSize=10.sp)
    Text("No se envían SMS ni correos. No hay cuentas reales.",color=Muted,fontSize=10.sp)
   }
  }
  return
 }
 if(opened.isNotBlank()) {
  Column(Modifier.fillMaxSize().background(Bg)) {
   Row(Modifier.fillMaxWidth().background(Panel).padding(8.dp),verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick={opened=""}){Icon(Icons.Default.ArrowBack,"Volver",tint=Txt)}
    Box(Modifier.size(38.dp).background(CardBg,CircleShape),contentAlignment=Alignment.Center){Text(opened.take(1).uppercase(),color=Mint,fontWeight=FontWeight.Bold)}
    Column(Modifier.weight(1f).padding(start=10.dp)){Text(opened,color=Txt,fontWeight=FontWeight.Bold);Text("Conversación de demostración",color=Muted,fontSize=10.sp)}
    IconButton(onClick={}){Icon(Icons.Default.Call,"Llamar",tint=Mint)}
    IconButton(onClick={}){Icon(Icons.Default.Videocam,"Vídeo",tint=Mint)}
   }
   if(active.isEmpty())Column(Modifier.weight(1f).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
    Icon(Icons.Default.Lock,null,tint=Mint,modifier=Modifier.size(36.dp));Text("Tu conversación",color=Txt,fontWeight=FontWeight.Bold);Text("Escribe el primer mensaje.",color=Muted,fontSize=12.sp)
    Text("Los mensajes solo se guardan durante esta sesión.",color=Muted,fontSize=10.sp)
   } else LazyColumn(Modifier.weight(1f).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
    items(active){m->Row(Modifier.fillMaxWidth(),horizontalArrangement=if(m.mine)Arrangement.End else Arrangement.Start){Text(m.text,color=Txt,modifier=Modifier.widthIn(max=290.dp).background(if(m.mine)Color(0xFF155B50) else CardBg,RoundedCornerShape(16.dp)).padding(13.dp))}}
   }
   Row(Modifier.fillMaxWidth().background(Panel).padding(8.dp),verticalAlignment=Alignment.CenterVertically){
    Icon(Icons.Default.Add,null,tint=Muted,modifier=Modifier.padding(8.dp))
    OutlinedTextField(value=draft,onValueChange={draft=it},modifier=Modifier.weight(1f),placeholder={Text("Escribe un mensaje…")},maxLines=3)
    IconButton(onClick={if(draft.isNotBlank()){conversations.getOrPut(opened){mutableStateListOf()}.add(Msg(draft.trim(),true));val i=chats.indexOfFirst{it.name==opened};if(i>=0)chats[i]=chats[i].copy(preview=draft.trim(),time="Ahora",unread=0);draft=""}}){Icon(Icons.Default.Send,"Enviar",tint=Mint)}
   }
  }
  return
 }
 Scaffold(containerColor=Bg,topBar={
  Column(Modifier.fillMaxWidth().background(Bg)){
   Row(Modifier.fillMaxWidth().padding(start=20.dp,end=12.dp,top=13.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically){
    Column(Modifier.weight(1f)){Text("CAJUMA",color=Mint,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp);Text(when(tab){"Chats"->"Tus conversaciones";"Contactos"->"Tu gente";"Llamadas"->"Llamadas";"IA"->"Asistente IA";else->"Mi perfil"},fontSize=25.sp,fontWeight=FontWeight.Bold,color=Txt)}
    IconButton(onClick={tab="Perfil"}){Box(Modifier.size(42.dp).background(Mint.copy(alpha=.15f),CircleShape),contentAlignment=Alignment.Center){Text(name.take(1).uppercase(),color=Mint,fontWeight=FontWeight.Bold)}}
   }
   if(tab=="Chats"||tab=="Contactos")Row(Modifier.fillMaxWidth().padding(horizontal=15.dp,vertical=4.dp).background(Panel,RoundedCornerShape(14.dp)).padding(12.dp),verticalAlignment=Alignment.CenterVertically){
    Icon(Icons.Default.Search,null,tint=Muted);Spacer(Modifier.width(8.dp))
    BasicTextField(value=query,onValueChange={query=it},modifier=Modifier.weight(1f),singleLine=true,textStyle=androidx.compose.ui.text.TextStyle(color=Txt,fontSize=14.sp),decorationBox={inner->if(query.isEmpty())Text("Buscar conversaciones o personas",color=Muted,fontSize=13.sp);inner()})
   }
  }
 },bottomBar={
  NavigationBar(containerColor=Panel){listOf("Chats" to Icons.Default.Chat,"Contactos" to Icons.Default.People,"Llamadas" to Icons.Default.Call,"IA" to Icons.Default.AutoAwesome).forEach{(label,ic)->NavigationBarItem(selected=tab==label,onClick={tab=label},icon={Icon(ic,null)},label={Text(label,fontSize=10.sp)},colors=NavigationBarItemDefaults.colors(selectedIconColor=Mint,selectedTextColor=Mint,indicatorColor=Mint.copy(alpha=.12f),unselectedIconColor=Muted,unselectedTextColor=Muted))}}
 },floatingActionButton={if(tab=="Chats"||tab=="Contactos")FloatingActionButton(onClick={showAdd=true},containerColor=Mint,contentColor=Bg){Icon(Icons.Default.Add,"Nuevo")}}
 ){pad->
  when(tab){
   "Chats"->LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal=15.dp)){
    item{
     Text("ESTADOS",color=Muted,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp,modifier=Modifier.padding(top=18.dp,bottom=10.dp))
     Row(horizontalArrangement=Arrangement.spacedBy(16.dp),modifier=Modifier.padding(bottom=18.dp)){listOf("Tu estado","Lucía","Mamá","Carlos").forEachIndexed{idx,s->Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.width(58.dp)){Box(Modifier.size(52.dp).background(if(idx==0)Mint.copy(alpha=.15f) else CardBg,CircleShape),contentAlignment=Alignment.Center){if(idx==0)Icon(Icons.Default.Add,null,tint=Mint)else Text(s.take(1),color=Mint,fontWeight=FontWeight.Bold)};Text(s,color=Muted,fontSize=10.sp)}}}
     Text("MENSAJES",color=Muted,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp,modifier=Modifier.padding(bottom=8.dp))
    }
    val filtered=chats.filter{it.name.contains(query,true)||it.preview.contains(query,true)}
    if(filtered.isEmpty())item{Empty("No hay conversaciones","Pulsa + para iniciar un chat.",Icons.Default.Chat)}
    items(filtered){c->Row(Modifier.fillMaxWidth().clickable{opened=c.name}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(51.dp).background(CardBg,CircleShape),contentAlignment=Alignment.Center){if(c.group)Icon(Icons.Default.Groups,null,tint=Mint)else Text(c.name.take(1).uppercase(),color=Mint,fontWeight=FontWeight.Bold,fontSize=19.sp)}
     Column(Modifier.weight(1f).padding(start=12.dp)){Text(c.name,color=Txt,fontWeight=FontWeight.SemiBold);Text(c.preview,color=Muted,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)}
     Column(horizontalAlignment=Alignment.End){Text(c.time,color=Muted,fontSize=10.sp);if(c.unread>0)Box(Modifier.padding(top=5.dp).background(Mint,CircleShape).padding(horizontal=7.dp,vertical=3.dp)){Text(c.unread.toString(),color=Bg,fontSize=10.sp,fontWeight=FontWeight.Bold)}}
    };HorizontalDivider(color=Txt.copy(alpha=.06f))}
   }
   "Contactos"->LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal=16.dp)){
    item{Text("CONTACTOS · "+contacts.size,color=Muted,fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=18.dp))}
    items(contacts.filter{it.contains(query,true)}){c->Row(Modifier.fillMaxWidth().clickable{if(chats.none{it.name==c})chats.add(0,Chat(c,"Nueva conversación","Ahora"));opened=c}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(45.dp).background(CardBg,CircleShape),contentAlignment=Alignment.Center){Text(c.take(1).uppercase(),color=Mint,fontWeight=FontWeight.Bold)};Column(Modifier.weight(1f).padding(start=12.dp)){Text(c,color=Txt,fontWeight=FontWeight.SemiBold);Text("Disponible",color=Muted,fontSize=11.sp)};Icon(Icons.Default.ChatBubbleOutline,null,tint=Mint)};HorizontalDivider(color=Txt.copy(alpha=.06f))}
    item{Card(Modifier.fillMaxWidth().padding(top=18.dp),colors=CardDefaults.cardColors(containerColor=Panel)){Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.QrCode2,null,tint=Mint,modifier=Modifier.size(32.dp));Column(Modifier.padding(start=12.dp)){Text("Añadir mediante QR",color=Txt,fontWeight=FontWeight.Bold);Text("Vista previa de la función QR.",color=Muted,fontSize=11.sp)}}}}
   }
   "Llamadas"->Column(Modifier.padding(pad).fillMaxSize().padding(18.dp)){
    Card(colors=CardDefaults.cardColors(containerColor=Panel)){Column(Modifier.padding(18.dp)){Icon(Icons.Default.VideoCall,null,tint=Mint,modifier=Modifier.size(36.dp));Text("Llamadas y videollamadas",color=Txt,fontSize=18.sp,fontWeight=FontWeight.Bold);Text("Interfaz preparada. El audio y vídeo reales necesitan conexión y servidor.",color=Muted,fontSize=12.sp)}}
    Text("RECIENTES",color=Muted,fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=18.dp))
    listOf("Lucía","Mamá","Carlos").forEach{Row(Modifier.fillMaxWidth().padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(42.dp).background(CardBg,CircleShape),contentAlignment=Alignment.Center){Text(it.take(1),color=Mint)};Column(Modifier.weight(1f).padding(start=12.dp)){Text(it,color=Txt,fontWeight=FontWeight.SemiBold);Text("Llamada de demostración · Ayer",color=Muted,fontSize=11.sp)};Icon(Icons.Default.Call,contentDescription=null,tint=Mint)}}
   }
   "IA"->Column(Modifier.padding(pad).fillMaxSize().padding(18.dp)){
    Card(colors=CardDefaults.cardColors(containerColor=Panel)){Column(Modifier.padding(18.dp)){Icon(Icons.Default.AutoAwesome,null,tint=Mint,modifier=Modifier.size(34.dp));Text("Tu asistente inteligente",color=Txt,fontSize=20.sp,fontWeight=FontWeight.Bold);Text("Ayuda para redactar, resumir y organizar tus conversaciones.",color=Muted,fontSize=12.sp)}}
    Text("¿QUÉ PUEDO HACER?",color=Muted,fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=16.dp))
    listOf("Mejorar un mensaje","Resumir una conversación","Traducir un texto","Proponer una respuesta").forEach{Card(Modifier.fillMaxWidth().padding(bottom=8.dp).clickable{aiText=it},colors=CardDefaults.cardColors(containerColor=CardBg)){Text("✦   "+it,color=Txt,modifier=Modifier.padding(15.dp))}}
    Spacer(Modifier.weight(1f));OutlinedTextField(value=aiText,onValueChange={aiText=it},modifier=Modifier.fillMaxWidth(),label={Text("Escribe qué necesitas…")})
    Text("La IA es una vista previa y todavía no está conectada.",color=Muted,fontSize=10.sp)
   }
   "Perfil"->Column(Modifier.padding(pad).fillMaxSize().padding(22.dp)){
    Text("Mi perfil",color=Txt,fontSize=23.sp,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(25.dp));Box(Modifier.align(Alignment.CenterHorizontally).size(85.dp).background(Mint.copy(alpha=.15f),CircleShape),contentAlignment=Alignment.Center){Text(name.take(1).uppercase(),color=Mint,fontSize=32.sp,fontWeight=FontWeight.Bold)}
    Text(name,color=Txt,fontSize=21.sp,fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.CenterHorizontally));Text(handle,color=Mint,modifier=Modifier.align(Alignment.CenterHorizontally))
    Spacer(Modifier.height(25.dp));ProfileRow(Icons.Default.QrCode2,"Mi código QR","Vista previa del identificador");ProfileRow(Icons.Default.Security,"Privacidad y seguridad","Controles de privacidad");ProfileRow(Icons.Default.Settings,"Ajustes","Notificaciones y apariencia");ProfileRow(Icons.Default.Backup,"Copias de seguridad","Próximamente")
    Spacer(Modifier.weight(1f));OutlinedButton(onClick={tab="Ajustes"},modifier=Modifier.fillMaxWidth()){Text("Abrir ajustes")};OutlinedButton(onClick={logged=false;opened=""},modifier=Modifier.fillMaxWidth()){Text("Cerrar sesión de demostración")}
   }
   "Ajustes"->Column(Modifier.padding(pad).padding(20.dp)){Text("Ajustes",color=Txt,fontSize=23.sp,fontWeight=FontWeight.Bold);ProfileRow(Icons.Default.Notifications,"Notificaciones","Próximamente");ProfileRow(Icons.Default.Palette,"Apariencia","Tema oscuro");ProfileRow(Icons.Default.Lock,"Bloqueo de aplicación","Próximamente");ProfileRow(Icons.Default.PrivacyTip,"Privacidad","Próximamente");ProfileRow(Icons.Default.Info,"Acerca de","Prototipo interactivo 0.3");TextButton(onClick={tab="Perfil"}){Text("Volver",color=Mint)}}
  }
 }
 if(showAdd)AlertDialog(onDismissRequest={showAdd=false},title={Text("Nueva conversación",color=Txt)},text={Column{Text("Introduce el nombre del contacto o usuario.",color=Muted,fontSize=12.sp);OutlinedTextField(value=newContact,onValueChange={newContact=it},label={Text("@usuario o nombre")})}},confirmButton={TextButton(onClick={val n=newContact.trim().removePrefix("@");if(n.isNotBlank()){val display=if(contacts.any{it.equals(n,true)})contacts.first{it.equals(n,true)}else "@$n";if(!contacts.contains(display))contacts.add(display);if(chats.none{it.name==display})chats.add(0,Chat(display,"Nueva conversación","Ahora"));opened=display};newContact="";showAdd=false}){Text("Crear",color=Mint)}},dismissButton={TextButton(onClick={showAdd=false}){Text("Cancelar")}},containerColor=Panel)
}

@Composable private fun ProfileRow(icon:androidx.compose.ui.graphics.vector.ImageVector,title:String,sub:String){
 Row(Modifier.fillMaxWidth().padding(vertical=13.dp),verticalAlignment=Alignment.CenterVertically){Icon(icon,null,tint=Mint,modifier=Modifier.size(25.dp));Column(Modifier.padding(start=14.dp)){Text(title,color=Txt,fontWeight=FontWeight.SemiBold);Text(sub,color=Muted,fontSize=11.sp)}}
 HorizontalDivider(color=Txt.copy(alpha=.06f))
}
@Composable private fun Empty(title:String,sub:String,icon:androidx.compose.ui.graphics.vector.ImageVector){
 Column(Modifier.fillMaxWidth().padding(35.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(icon,null,tint=Mint,modifier=Modifier.size(36.dp));Text(title,color=Txt,fontWeight=FontWeight.Bold);Text(sub,color=Muted,fontSize=12.sp)}
}
