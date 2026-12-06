package com.chibicompanion
import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
class MikoGalleryActivity:Activity() {
 private lateinit var preview:ImageView
 private lateinit var label:TextView
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState); CompanionUi.applySystemBars(this)
  val root=CompanionUi.column(this,14).apply { setPadding(CompanionUi.dp(this@MikoGalleryActivity,16),CompanionUi.dp(this@MikoGalleryActivity,16),CompanionUi.dp(this@MikoGalleryActivity,16),CompanionUi.dp(this@MikoGalleryActivity,16)); setBackgroundColor(CompanionUi.bg) }
  root.addView(CompanionUi.heading(this,"Miko Gallery ▧",24f))
  root.addView(CompanionUi.text(this,"Choose a picture with Android's secure picker to view it here. Miko only sees the images you select.",12f,CompanionUi.muted))
  root.addView(CompanionUi.button(this,"Choose a picture",true) { chooseImage() })
  label=CompanionUi.text(this,"No picture selected yet.",12f,CompanionUi.muted); root.addView(label)
  preview=ImageView(this).apply { adjustViewBounds=true; scaleType=ImageView.ScaleType.FIT_CENTER; contentDescription="Selected gallery image" }
  root.addView(preview,LinearLayout.LayoutParams(-1,0,1f))
  root.addView(CompanionUi.button(this,"Choose another") { chooseImage() })
  setContentView(MikoHubNavigation.attach(this,root,"tools"))
 }
 private fun chooseImage() {
  val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="image/*"; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) }
  startActivityForResult(i,412)
 }
 @Deprecated("Android document picker callback")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode!=412||resultCode!=RESULT_OK||data?.data==null) return
  val uri:Uri=data.data!!
  runCatching {
   runCatching { contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
   val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
   contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,bounds) }
   require(bounds.outWidth>0&&bounds.outHeight>0) { "This image could not be read." }
   var sample=1
   while(bounds.outWidth/sample>1600||bounds.outHeight/sample>1600) sample*=2
   val bitmap=contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize=sample }) }
    ?: error("Could not open the selected image.")
   preview.setImageBitmap(bitmap); label.text=uri.lastPathSegment?.substringAfterLast('/') ?: "Selected picture"
  }.onFailure { Toast.makeText(this,it.message ?: "Couldn't open that picture.",Toast.LENGTH_LONG).show() }
 }
}
