package dev.usagedial;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.*;

public class Dial extends AppWidgetProvider {
    static final int[] gauges={R.id.dial0,R.id.dial1},timers={R.id.time0,R.id.time1},dates={R.id.date0,R.id.date1};
    static final int[] colors={0xff58f2c9,0xffb0a2ff};
    static final String FLIP="dev.usagedial.FLIP";
    static String fmt(long t,String pattern){return new SimpleDateFormat(pattern,Locale.UK).format(new Date(t));}
    static Bitmap gauge(int value,int hue){
        Bitmap image=Bitmap.createBitmap(344,268,Bitmap.Config.ARGB_8888);
        image.setDensity(Bitmap.DENSITY_NONE);
        Canvas c=new Canvas(image);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(172,145,143,(hue&0x00ffffff)|0x1a000000,Color.TRANSPARENT,Shader.TileMode.CLAMP));
        c.drawCircle(172,145,144,p);p.setShader(null);
        p.setStrokeWidth(6.4f);p.setStrokeCap(Paint.Cap.ROUND);
        int n=Math.round(value*.60f);
        for(int i=0;i<60;i++){
            c.save();c.rotate(-143+286f*i/59,172,150);
            p.setColor(i<n?hue:0xff38414e);
            if(i<n)p.setAlpha(145+110*(i+1)/n);
            c.drawLine(172,12,172,37,p);c.restore();
        }
        p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        p.setTextSize(value==100?68:78);p.setColor(0xfff6f8ff);
        c.drawText(value<0?"—":value+"%",172,178,p);
        return image;
    }
    static RemoteViews views(Context c){
        SharedPreferences p=SyncJob.prefs(c);
        boolean used=p.getBoolean("used",false);
        long now=System.currentTimeMillis(),stamp=p.getLong("at",0);
        RemoteViews r=new RemoteViews(c.getPackageName(),R.layout.widget);
        r.setTextViewText(R.id.toggle,used?"Used  ⇄":"Left  ⇄");
        r.setOnClickPendingIntent(R.id.base,PendingIntent.getActivity(c,0,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
        r.setOnClickPendingIntent(R.id.toggle,PendingIntent.getBroadcast(c,1,new Intent(c,Dial.class).setAction(FLIP),PendingIntent.FLAG_IMMUTABLE));
        boolean old=false;
        for(int i=0;i<2;i++){
            int left=p.getInt("p"+i,-1);long reset=p.getLong("t"+i,0);
            boolean expired=reset>0&&reset<=now;old|=expired;
            int v=left<0||expired?-1:used?100-left:left;
            r.setImageViewBitmap(gauges[i],gauge(v,colors[i]));
            r.setContentDescription(gauges[i],v<0?"No current reading":v+" percent "+(used?"used":"left"));
            boolean running=reset>now&&v>=0&&reset-now<86400000L;
            r.setViewVisibility(timers[i],running?View.VISIBLE:View.GONE);
            r.setViewVisibility(dates[i],running?View.GONE:View.VISIBLE);
            r.setChronometerCountDown(timers[i],true);
            r.setChronometer(timers[i],SystemClock.elapsedRealtime()+Math.max(0,reset-now),null,running);
            r.setContentDescription(timers[i],running?"Resets at "+fmt(reset,"EEE HH:mm"):"");
            r.setTextViewText(dates[i],expired?"Refresh due":v<0?(stamp==0?"Set up":"Unavailable"):reset==0?"No reset time":fmt(reset,"EEE d MMM · HH:mm"));
        }
        boolean stale=p.contains("problem")||old||(stamp>0&&now-stamp>3600000);
        String info=stamp==0?"Tap to connect":(p.contains("problem")?"Offline":old?"Refresh due":!p.contains("code")?"Manual":stale?"Last sync":"Synced")+"  ·  "+fmt(stamp,"d MMM, HH:mm");
        r.setTextViewText(R.id.status,info);r.setTextColor(R.id.status,stale?0xffffc984:0xffb4c0d3);
        return r;
    }
    static void scheduleExpiry(Context c){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        PendingIntent pi=PendingIntent.getBroadcast(c,2,new Intent(c,Dial.class).setAction("dev.usagedial.EXPIRE"),PendingIntent.FLAG_IMMUTABLE);
        SharedPreferences p=SyncJob.prefs(c);
        long now=System.currentTimeMillis(),next=Long.MAX_VALUE;
        for(int i=0;i<2;i++){
            long reset=p.getLong("t"+i,0);
            if(reset>now)next=Math.min(next,reset);
        }
        if(next==Long.MAX_VALUE)am.cancel(pi);
        else am.setAndAllowWhileIdle(AlarmManager.RTC,next,pi);
    }
    static void update(Context c){
        scheduleExpiry(c);
        AppWidgetManager a=AppWidgetManager.getInstance(c);
        int[] ids=a.getAppWidgetIds(new ComponentName(c,Dial.class));
        if(ids.length>0)a.updateAppWidget(ids,views(c));
    }
    static void flip(Context c){
        SharedPreferences p=SyncJob.prefs(c);p.edit().putBoolean("used",!p.getBoolean("used",false)).apply();update(c);
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){m.updateAppWidget(ids,views(c));SyncJob.schedule(c);scheduleExpiry(c);}
    @Override public void onReceive(Context c,Intent i){
        String a=i.getAction();
        if(FLIP.equals(a))flip(c);
        else if("dev.usagedial.EXPIRE".equals(a)||Intent.ACTION_BOOT_COMPLETED.equals(a)||Intent.ACTION_TIME_CHANGED.equals(a)||Intent.ACTION_TIMEZONE_CHANGED.equals(a)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)){update(c);SyncJob.schedule(c);}
        else super.onReceive(c,i);
    }
}
