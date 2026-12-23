package com.example.collegeschedule.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.collegeschedule.CollegeApp

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
      val app = context.applicationContext as? CollegeApp ?: return
      app.container.onDataChanged()
    }
  }
}
