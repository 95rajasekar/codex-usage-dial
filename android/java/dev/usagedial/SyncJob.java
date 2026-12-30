package dev.usagedial;
import android.app.job.*;
import android.content.*;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import org.json.*;
import javax.net.ssl.SSLException;

public class SyncJob extends JobService {
    static final ExecutorService queue=Executors.newSingleThreadExecutor();
    static final Handler ui=new Handler(Looper.getMainLooper());
    static final int ID=22318;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("usage",MODE_PRIVATE);}
    static void schedule(Context c){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(!prefs(c).contains("code")){js.cancel(ID);return;}
        if(js.getPendingJob(ID)==null)js.schedule(new JobInfo.Builder(ID,new ComponentName(c,SyncJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(900000L).build());
    }
    static String store(String s,SharedPreferences.Editor edit) throws Exception{
        JSONObject json=new JSONObject(s);
        if(json.has("error")){
            switch(json.optString("error")){
                case "limits":return "No 5-hour or weekly limit found. Check your ChatGPT plan.";
                case "timeout":return "Codex took too long. Try again.";
                case "cli":return "Check your Codex CLI installation on the computer.";
                default:return "Check the computer connection and run codex login.";
            }
        }
        JSONObject w=json.getJSONObject("windows");
        long stamp=json.getLong("at");
        if(Math.abs(System.currentTimeMillis()-stamp)>600000L) return "Check the date and time on both devices.";
        int count=0;
        for(int i=0;i<2;i++){
            JSONObject v=w.optJSONObject(i==0?"300":"10080");
            edit.remove("p"+i).remove("t"+i);
            if(v==null)continue;
            int left=v.getInt("left"); long reset=v.getLong("reset");
            if(left<0||left>100||reset<0||reset>=100000000000L) throw new JSONException("limits");
            edit.putInt("p"+i,left).putLong("t"+i,reset*1000L);count++;
        }
        if(count==0)return "No supported limits received.";
        edit.putLong("at",stamp).remove("problem");
        return null;
    }
    static void sync(Context context,String code,boolean pairing,Runnable complete){
        Context c=context.getApplicationContext();
        SharedPreferences p=prefs(c);
        long generation=p.getLong("generation",0);
        queue.execute(()->{
            SharedPreferences.Editor edit=p.edit();
            String issue;
            try{issue=store(new Link(code).request(),edit);}
            catch(SSLException e){issue="Certificate mismatch or expiry. Check your pairing code.";}
            catch(IllegalArgumentException e){issue="Paste the entire UD1 pairing code from your computer.";}
            catch(Exception e){issue="Computer unavailable. Check Wi-Fi, helper and pairing code.";}
            final String message=issue;
            ui.post(()->{
                if(generation==p.getLong("generation",0)){
                    if(message==null){
                        if(pairing)edit.putString("code",code).putLong("generation",generation+1);
                        edit.apply();schedule(c);
                    }else p.edit().putString("problem",message).apply();
                    Dial.update(c);
                }
                if(complete!=null)complete.run();
            });
        });
    }
    public boolean onStartJob(JobParameters args){
        String code=prefs(this).getString("code",null);
        if(code==null)return false;
        sync(this,code,false,()->jobFinished(args,false));return true;
    }
    public boolean onStopJob(JobParameters args){return false;}
}
