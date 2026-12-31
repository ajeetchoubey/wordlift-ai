package `in`.wordlift.offline

import android.app.*
import android.content.Intent
import android.os.*

// Started only by the user's Download/Resume tap while the activity is visible.
class WriterService:Service(){
    private val main=Handler(Looper.getMainLooper())
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val channel="writer-data"
    private val notificationId=301
    private var last=""
    private var pack=-1
    private var start=0
    override fun onBind(intent:Intent?)=null
    private fun progress(done:Boolean):Notification{
        val open=PendingIntent.getActivity(this,1,Intent(this,Main::class.java)
            .putExtra("writer",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b=Notification.Builder(this,channel)
            .setSmallIcon(if(done)android.R.drawable.stat_sys_download_done else android.R.drawable.stat_sys_download)
            .setContentTitle(if(pack==2)"WordLift · Mend" else "WordLift · Qwen3 ${packs[pack].size}B").setContentText(Download.status)
            .setContentIntent(open).setOnlyAlertOnce(true).setAutoCancel(done).setOngoing(!done)
        if(!done){
            val pct=Download.percent
            b.setProgress(100,pct.coerceAtLeast(0),pct<0)
            val pause=PendingIntent.getService(this,2,Intent(this,WriterService::class.java).setAction("pause"),PendingIntent.FLAG_IMMUTABLE)
            b.addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,"Pause",pause).build())
            if(Build.VERSION.SDK_INT>=31)b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return b.build()
    }
    private val update=object:Runnable{
        override fun run(){
            if(Download.active<0){
                stopForeground(STOP_FOREGROUND_REMOVE)
                runCatching{notifications.notify(notificationId+1,progress(true))}
                stopSelfResult(start)
                return
            }
            if(last!=Download.status){
                last=Download.status
                runCatching{notifications.notify(notificationId,progress(false))}
            }
            main.postDelayed(this,1000)
        }
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        start=startId
        if(intent?.action=="pause"){
            Download.pause=true
            if(Download.active<0)stopSelfResult(startId)
            return START_NOT_STICKY
        }
        val i=intent?.getIntExtra("pack",-1)?:-1
        if(i !in groups.indices){stopSelfResult(startId);return START_NOT_STICKY}
        if(Download.active>=0)return START_NOT_STICKY
        pack=i
        try {
            notifications.createNotificationChannel(NotificationChannel(channel,"Model downloads",NotificationManager.IMPORTANCE_LOW))
            notifications.cancel(notificationId+1)
            Download.status="Connecting…"; Download.percent=-1
            startForeground(notificationId,progress(false))
            Download.start(applicationContext,i)
            main.removeCallbacks(update);main.post(update)
        }catch(e:Exception){
            Download.status="Could not start download. Open the app and retry."
            stopSelfResult(startId)
        }
        return START_NOT_STICKY
    }
    override fun onTimeout(startId:Int,fgsType:Int){
        Download.pause=true
        stopSelf()
    }
    override fun onDestroy(){
        main.removeCallbacks(update)
        if(Download.active>=0)Download.pause=true
        super.onDestroy()
    }
}
