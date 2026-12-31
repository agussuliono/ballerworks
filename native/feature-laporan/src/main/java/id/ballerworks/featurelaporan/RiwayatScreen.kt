package id.ballerworks.featurelaporan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ballerworks.coredata.EntriRiwayat
import id.ballerworks.coredata.PenyimpananRiwayat
import id.ballerworks.coredesignsystem.*
import id.ballerworks.coredomain.HitungProduksi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Private local reports, read-only until the user explicitly reuses one. */
@Composable fun RiwayatScreen(gelap:Boolean,draftAktif:Boolean,
 onTutup:()->Unit,onMuat:(EntriRiwayat)->Unit){
 val ctx=LocalContext.current
 val teks=SkyGlass.teks(gelap)
 val redup=SkyGlass.redup(gelap)
 var cari by remember{mutableStateOf("")}
 var daftar by remember{mutableStateOf<List<EntriRiwayat>>(emptyList())}
 var pilihan by remember{mutableStateOf<EntriRiwayat?>(null)}
 var konfirmasi by remember{mutableStateOf(false)}
 var pesanSalin by remember{mutableStateOf<String?>(null)}
 LaunchedEffect(pesanSalin){if(pesanSalin!=null){delay(1800);pesanSalin=null}}
 var memuat by remember{mutableStateOf(true)}
 var galat by remember{mutableStateOf(false)}
 var halaman by remember{mutableIntStateOf(0)}
 var revisi by remember{mutableIntStateOf(0)}
 var adaLagi by remember{mutableStateOf(false)}
 val toko=remember(ctx){PenyimpananRiwayat.dari(ctx)}
 LaunchedEffect(cari,halaman,revisi){
  memuat=true;galat=false
  try{
   if(halaman==0)delay(160)
   val batch=withContext(Dispatchers.IO){toko.cari(cari,halaman*50,51)}
   if(halaman==0)daftar=batch.take(50) else daftar=(daftar+batch.take(50)).distinctBy{it.id}
   adaLagi=batch.size>50
  }catch(e:CancellationException){throw e}
  catch(e:Exception){galat=true}
  finally{memuat=false}
 }
 BackHandler(pilihan!=null||konfirmasi){
  if(konfirmasi)konfirmasi=false else pilihan=null
 }
 val pilih=pilihan
 Box(Modifier.fillMaxSize().background(SkyGlass.permukaanLembar(gelap)).telanGestur()
  .semantics{paneTitle="Riwayat Laporan";isTraversalGroup=true}){
  Column(Modifier.fillMaxSize().padding(horizontal=16.dp)
   .statusBarsPadding().navigationBarsPadding().imePadding().padding(top=12.dp,bottom=12.dp)){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Text(if(pilih==null)"Riwayat Laporan" else "Laporan tersimpan",fontSize=20.sp,
     fontWeight=FontWeight.ExtraBold,color=teks,modifier=Modifier.weight(1f).semantics{heading()})
    TextButton(onClick={if(pilih!=null)pilihan=null else onTutup()},
     modifier=Modifier.heightIn(min=48.dp).semantics{contentDescription=if(pilih!=null)"Kembali ke riwayat" else "Tutup riwayat"}){
     Text(if(pilih!=null)"Kembali" else "Tutup",color=SkyGlass.aksen(gelap))}
   }
   if(pilih==null){
    Text("Disimpan di perangkat ini",fontSize=12.sp,color=redup)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(cari,{cari=it.take(120);halaman=0;daftar=emptyList()},
     modifier=Modifier.fillMaxWidth().testTag("cari-riwayat"),singleLine=true,
     placeholder={Text("Tanggal, mesin, atau shift",fontSize=13.sp)},
     label={Text("Cari laporan")},shape=RoundedCornerShape(14.dp))
    Spacer(Modifier.height(10.dp))
    LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("daftar-riwayat"),
     verticalArrangement=Arrangement.spacedBy(10.dp)){
     items(daftar,key={it.id}){r->
      Column(Modifier.fillMaxWidth().workspaceGlass(gelap,18.dp)
       .clickable{pilihan=r}.semantics{contentDescription="Laporan ${r.tanggalLokal}, ${r.draft.mesin}, Shift ${r.draft.shift}"}
       .padding(14.dp)){
       Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(r.draft.mesin+" · Shift "+r.draft.shift,color=teks,fontSize=16.sp,
         fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis)
        IkonChevron(SkyGlass.aksen(gelap),16.dp)}
       Text(r.tanggalLokal,color=redup,fontSize=12.sp)
       Spacer(Modifier.height(10.dp))
       Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Column(Modifier.weight(1f)){Text("Netto Pres",color=redup,fontSize=11.sp)
         Text(HitungProduksi.fmt(r.nettoPres),color=SkyGlass.warnaOutputKecil(gelap),fontSize=21.sp,fontWeight=FontWeight.ExtraBold)}
        Column(Modifier.weight(1f)){Text("Counter Case",color=redup,fontSize=11.sp)
         Text(HitungProduksi.fmt(r.counterCase),color=teks,fontSize=18.sp,fontWeight=FontWeight.Bold)}
       }
      }
     }
     if(memuat)item{Box(Modifier.fillMaxWidth().padding(16.dp),contentAlignment=Alignment.Center){CircularProgressIndicator(Modifier.size(24.dp),color=SkyGlass.aksen(gelap))}}
     if(galat)item{
      Text("Riwayat belum bisa dibuka.",color=SkyGlass.warn(gelap),fontSize=13.sp)
      TextButton(onClick={revisi++}){Text("Coba lagi")}
     }
     if(!memuat&&!galat&&daftar.isEmpty())item{
      Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally){
       Text(if(cari.isBlank())"Belum ada laporan tersimpan" else "Tidak ada hasil",color=teks,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
       Text(if(cari.isBlank())"Simpan laporan yang valid melalui Rincian Laporan." else "Coba tanggal, mesin, atau shift lain.",
        color=redup,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
      }
     }
     if(!memuat&&!galat&&adaLagi)item{TextButton(onClick={halaman++},modifier=Modifier.fillMaxWidth()){Text("Muat lebih banyak")}}
    }
   }else{
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
     Text("${pilih.tanggalLokal} · ${pilih.draft.mesin} · Shift ${pilih.draft.shift}",color=redup,fontSize=13.sp)
     Column(Modifier.workspaceGlass(gelap,20.dp,true).fillMaxWidth().padding(16.dp)){
      Text("Netto Hasil Produksi",color=redup,fontSize=13.sp)
      Text(HitungProduksi.fmt(pilih.nettoPack)+" Pack",color=SkyGlass.warnaOutputKecil(gelap),fontSize=26.sp,fontWeight=FontWeight.ExtraBold)
      Spacer(Modifier.height(8.dp))
      Text("Netto Pres ${HitungProduksi.fmt(pilih.nettoPres)}  ·  Counter Case ${HitungProduksi.fmt(pilih.counterCase)}",color=teks,fontSize=13.sp)
      Text("Flexlink: ${pilih.statusFlexlink}",color=redup,fontSize=12.sp)
     }
     Column(Modifier.workspaceGlass(gelap,18.dp).fillMaxWidth().padding(14.dp)){
      Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
       Text("Salinan laporan",fontSize=15.sp,color=teks,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
       TextButton(onClick={
        try{
         val clipboard=ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
         clipboard.setPrimaryClip(android.content.ClipData.newPlainText("BallerWorks",pilih.isiPesan))
         pesanSalin="Disalin"
        }catch(e:Exception){pesanSalin="Gagal menyalin"}
       },modifier=Modifier.heightIn(min=48.dp).testTag("salin-riwayat")){Text(pesanSalin?:"Salin",color=SkyGlass.aksen(gelap))}
      }
      Spacer(Modifier.height(7.dp))
      SelectionContainer{Text(pilih.isiPesan,color=teks,fontSize=14.sp,lineHeight=20.sp)}
     }
    }
    Spacer(Modifier.height(10.dp))
    Button(onClick={if(draftAktif)konfirmasi=true else onMuat(pilih)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("buka-draft-riwayat"),
     shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=SkyGlass.aksen(gelap),contentColor=SkyGlass.diAksen(gelap))){
     Text("Buka sebagai draft",fontWeight=FontWeight.Bold)}
    Text("Salinan asli tetap tersimpan. Toleransi mengikuti pengaturan saat ini.",fontSize=11.sp,color=redup,modifier=Modifier.padding(top=6.dp))
   }
  }
  if(konfirmasi&&pilih!=null)AlertDialog(
   onDismissRequest={konfirmasi=false},title={Text("Ganti draft aktif?")},
   text={Text("Angka dan catatan draft aktif akan diganti oleh salinan laporan ini. Batalkan jika draft saat ini masih diperlukan.")},
   confirmButton={TextButton(onClick={konfirmasi=false;onMuat(pilih)}){Text("Ganti draft")}},
   dismissButton={TextButton(onClick={konfirmasi=false}){Text("Batal")}})
 }
}
