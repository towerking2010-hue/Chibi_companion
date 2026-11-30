package com.chibicompanion
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
class MikoReaderActivity:Activity() {
 private var descriptor:ParcelFileDescriptor?=null
 private var renderer:PdfRenderer?=null
 private var page=0
 private lateinit var image:ImageView
 private lateinit var status:TextView
 private lateinit var previous:TextView
 private lateinit var next:TextView
 override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); CompanionUi.applySystemBars(this); build(); openPicker() }
 private fun build() {
  val root=CompanionUi.column(this,12).apply { setPadding(CompanionUi.dp(this@MikoReaderActivity,16),CompanionUi.dp(this@MikoReaderActivity,14),CompanionUi.dp(this@MikoReaderActivity,16),CompanionUi.dp(this@MikoReaderActivity,12)); setBackgroundColor(CompanionUi.bg) }
  root.addView(CompanionUi.heading(this,"Read with Miko",23f))
  root.addView(CompanionUi.button(this,"Choose a PDF",true) { openPicker() })
  status=CompanionUi.text(this,"Choose a PDF to read it inside Miko.",12f,CompanionUi.muted); root.addView(status)
  image=ImageView(this).apply { adjustViewBounds=true; scaleType=ImageView.ScaleType.FIT_CENTER; setBackgroundColor(Color.rgb(245,245,250)) }
  val scroll=ScrollView(this).apply { isFillViewport=true; addView(image) }
  root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  val controls=CompanionUi.row(this)
  previous=CompanionUi.button(this,"← Previous") { showPage(page-1) }
  next=CompanionUi.button(this,"Next →") { showPage(page+1) }
  controls.addView(previous,LinearLayout.LayoutParams(0,-2,1f)); controls.addView(next,LinearLayout.LayoutParams(0,-2,1f)); root.addView(controls)
  root.addView(CompanionUi.button(this,"Back to Miko") { finish() })
  setContentView(MikoHubNavigation.attach(this,root,"tools"))
 }
 private fun openPicker() {
  val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/pdf"; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) }
  startActivityForResult(intent,410)
 }
 @Deprecated("Android document picker callback")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode!=410||resultCode!=RESULT_OK||data?.data==null) return
  val uri=data.data!!
  runCatching {
   closeDocument()
   runCatching { contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
   descriptor=contentResolver.openFileDescriptor(uri,"r") ?: error("Could not open PDF")
   renderer=PdfRenderer(descriptor!!)
   page=0; showPage(0)
  }.onFailure { status.text="I couldn't open that PDF."; Toast.makeText(this,it.message ?: "PDF error",Toast.LENGTH_LONG).show() }
 }
 private fun showPage(index:Int) {
  val doc=renderer ?: return
  if(index !in 0 until doc.pageCount) return
  runCatching {
   val pdfPage=doc.openPage(index)
   val width=resources.displayMetrics.widthPixels.coerceAtMost(1200)
   val height=(width.toFloat()*pdfPage.height/pdfPage.width).toInt().coerceAtLeast(1)
   val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
   bitmap.eraseColor(Color.WHITE)
   pdfPage.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
   pdfPage.close()
   image.setImageBitmap(bitmap); page=index
   status.text="Page ${page+1} of ${doc.pageCount}"
   previous.isEnabled=page>0; next.isEnabled=page<doc.pageCount-1
  }.onFailure { Toast.makeText(this,"Couldn't render this page.",Toast.LENGTH_SHORT).show() }
 }
 private fun closeDocument() { runCatching { renderer?.close() }; renderer=null; runCatching { descriptor?.close() }; descriptor=null }
 override fun onDestroy() { closeDocument(); super.onDestroy() }
}
